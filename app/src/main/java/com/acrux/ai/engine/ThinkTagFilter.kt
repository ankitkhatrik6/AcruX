package com.acrux.ai.engine

data class ParsedThinkChunk(
  val answerDelta: String = "",
  val thinkingDelta: String = "",
  val isInsideThink: Boolean = false,
) {
  val isEmpty: Boolean
    get() = answerDelta.isEmpty() && thinkingDelta.isEmpty()
}

/**
 * Separates inline `<think>...</think>` reasoning traces from the visible answer during streaming.
 * - Handles tags split across arbitrary token boundaries (`<th` + `ink>`).
 * - When [captureThinking] is false, thinking spans are silently discarded.
 * - When [captureThinking] is true, thinking tokens go to [ParsedThinkChunk.thinkingDelta] while
 *   answer tokens go to [ParsedThinkChunk.answerDelta], keeping the main reply completely clean.
 */
class StreamingThinkParser(private val captureThinking: Boolean) {
  private val buffer = StringBuilder()
  var isInsideThink: Boolean = false
    private set

  fun consume(chunk: String): ParsedThinkChunk {
    if (chunk.isEmpty()) return ParsedThinkChunk(isInsideThink = isInsideThink)
    buffer.append(chunk)
    return drain(final = false)
  }

  fun flush(): ParsedThinkChunk = drain(final = true)

  private fun drain(final: Boolean): ParsedThinkChunk {
    val answerOut = StringBuilder()
    val thinkOut = StringBuilder()

    while (true) {
      if (isInsideThink) {
        val closeIdx = buffer.indexOf(CLOSE_TAG)
        if (closeIdx >= 0) {
          if (captureThinking && closeIdx > 0) {
            thinkOut.append(buffer.substring(0, closeIdx))
          }
          buffer.delete(0, closeIdx + CLOSE_TAG.length)
          isInsideThink = false
          // Trim leading blank newlines right after closing tag
          while (buffer.isNotEmpty() && (buffer[0] == '\n' || buffer[0] == '\r')) {
            buffer.deleteCharAt(0)
          }
        } else {
          if (final) {
            if (captureThinking && buffer.isNotEmpty()) {
              thinkOut.append(buffer)
            }
            buffer.clear()
            break
          }
          val holdBack = partialPrefixLength(buffer, CLOSE_TAG)
          val safeEnd = buffer.length - holdBack
          if (safeEnd > 0) {
            if (captureThinking) {
              thinkOut.append(buffer.substring(0, safeEnd))
            }
            buffer.delete(0, safeEnd)
          }
          break
        }
      } else {
        val openIdx = buffer.indexOf(OPEN_TAG)
        if (openIdx >= 0) {
          if (openIdx > 0) {
            answerOut.append(buffer.substring(0, openIdx))
          }
          buffer.delete(0, openIdx + OPEN_TAG.length)
          isInsideThink = true
        } else {
          if (final) {
            if (buffer.isNotEmpty()) {
              answerOut.append(buffer)
              buffer.clear()
            }
            break
          }
          val holdBack = partialPrefixLength(buffer, OPEN_TAG)
          val safeEnd = buffer.length - holdBack
          if (safeEnd > 0) {
            answerOut.append(buffer.substring(0, safeEnd))
            buffer.delete(0, safeEnd)
          }
          break
        }
      }
    }

    return ParsedThinkChunk(
      answerDelta = answerOut.toString(),
      thinkingDelta = thinkOut.toString(),
      isInsideThink = isInsideThink,
    )
  }

  private fun partialPrefixLength(text: CharSequence, tag: String): Int {
    val maxCheck = minOf(text.length, tag.length - 1)
    for (len in maxCheck downTo 1) {
      var match = true
      for (i in 0 until len) {
        if (text[text.length - len + i] != tag[i]) {
          match = false
          break
        }
      }
      if (match) return len
    }
    return 0
  }

  companion object {
    const val OPEN_TAG = "<think>"
    const val CLOSE_TAG = "</think>"
  }
}

/**
 * Strips inline `<think>...</think>` reasoning spans during streaming or final persistence
 * when Thinking Mode is disabled, including tags split across token boundaries.
 */
class StreamingThinkFilter(private val stripThinking: Boolean) {
  private val parser = StreamingThinkParser(captureThinking = false)

  fun consume(chunk: String): String {
    if (!stripThinking) return chunk
    return parser.consume(chunk).answerDelta
  }

  fun flush(): String {
    if (!stripThinking) return ""
    return parser.flush().answerDelta
  }

  companion object {
    const val OPEN_TAG = "<think>"
    const val CLOSE_TAG = "</think>"

    fun stripAll(text: String): String {
      val filter = StreamingThinkFilter(stripThinking = true)
      return (filter.consume(text) + filter.flush()).trim()
    }
  }
}
