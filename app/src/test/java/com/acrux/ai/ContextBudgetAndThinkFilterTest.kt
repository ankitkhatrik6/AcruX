package com.acrux.ai

import com.acrux.ai.data.documents.DocumentChunker
import com.acrux.ai.data.model.ChatMessageRecord
import com.acrux.ai.data.model.MessageRole
import com.acrux.ai.engine.AttachedDocumentPayload
import com.acrux.ai.engine.ContextBudgetManager
import com.acrux.ai.engine.StreamingThinkFilter
import com.acrux.ai.engine.StreamingThinkParser
import com.acrux.ai.engine.TokenCounter
import com.acrux.ai.ui.components.MarkdownBlock
import com.acrux.ai.ui.components.parseMarkdownBlocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextBudgetAndThinkFilterTest {

  @Test
  fun `streaming think filter removes reasoning spans split across chunk boundaries`() {
    val filter = StreamingThinkFilter(stripThinking = true)
    val chunks = listOf("Hel", "lo <thi", "nk>internal", " reasoning</th", "ink>\n\nWorld!")
    val output = buildString {
      chunks.forEach { append(filter.consume(it)) }
      append(filter.flush())
    }
    assertEquals("Hello World!", output)
  }

  @Test
  fun `streaming think filter passes content untouched when thinking mode is enabled`() {
    val filter = StreamingThinkFilter(stripThinking = false)
    val raw = "<think>step 1</think>Answer"
    assertEquals(raw, filter.consume(raw) + filter.flush())
  }

  @Test
  fun `streaming think parser separates thinking trace and answer across split tags`() {
    val parser = StreamingThinkParser(captureThinking = true)
    val chunks = listOf("<th", "ink>First check x", " = 2</t", "hink>\n\nResult is **4**.")
    val thinkOut = StringBuilder()
    val ansOut = StringBuilder()
    var sawInsideThink = false

    chunks.forEach { chunk ->
      val parsed = parser.consume(chunk)
      if (parsed.isInsideThink) sawInsideThink = true
      thinkOut.append(parsed.thinkingDelta)
      ansOut.append(parsed.answerDelta)
    }
    val tail = parser.flush()
    thinkOut.append(tail.thinkingDelta)
    ansOut.append(tail.answerDelta)

    assertTrue(sawInsideThink)
    assertFalse(parser.isInsideThink)
    assertEquals("First check x = 2", thinkOut.toString())
    assertEquals("Result is **4**.", ansOut.toString())
  }

  @Test
  fun `streaming think parser handles unclosed think block cleanly on flush`() {
    val parser = StreamingThinkParser(captureThinking = true)
    val c1 = parser.consume("<think>still reasoning")
    val c2 = parser.flush()
    assertTrue(parser.isInsideThink)
    assertEquals("still reasoning", c1.thinkingDelta + c2.thinkingDelta)
    assertEquals("", c1.answerDelta + c2.answerDelta)
  }

  @Test
  fun `context budget trims older turns first while keeping system prompt and latest user message`() {
    val wordCounter = TokenCounter { text -> text.split(Regex("\\s+")).count { it.isNotBlank() } }
    val manager = ContextBudgetManager(templateOverheadTokens = 20, perMessageOverheadTokens = 2)

    val history =
      (1..12).map { i ->
        ChatMessageRecord(
          id = "m$i",
          role = if (i % 2 == 1) MessageRole.USER.name else MessageRole.ASSISTANT.name,
          content = "turn$i " + List(35) { "word" }.joinToString(" "),
          timestampMs = i.toLong(),
        )
      }

    val result =
      manager.buildContext(
        systemInstruction = "System instruction concise.",
        conversationHistory = history,
        attachedDocuments = emptyList(),
        contextSize = 512,
        maxOutputTokens = 128,
        tokenCounter = wordCounter,
        isExactTokenCount = true,
      )

    assertTrue(result.omittedMessageCount > 0)
    assertEquals("m12", result.includedMessages.last().id)
    assertTrue(result.totalInputTokens <= result.budgetLimitTokens)
    assertNotNull(result.summaryNoteOrNull())
    assertTrue(result.summaryNoteOrNull()!!.contains("omitted"))
  }

  @Test
  fun `context budget clips large attached document honestly and reports omitted chars`() {
    val wordCounter = TokenCounter { text -> text.length / 4 + 1 }
    val manager = ContextBudgetManager(templateOverheadTokens = 16, perMessageOverheadTokens = 4)

    val longParagraphs = (1..10).joinToString("\n\n") { "Paragraph $it: " + "alpha ".repeat(80) }
    val chunks = DocumentChunker.chunkText(longParagraphs, maxChunkChars = 500)
    val payload = AttachedDocumentPayload("d1", "notes.txt", longParagraphs.length, chunks)

    val result =
      manager.buildContext(
        systemInstruction = "Summarize attached notes.",
        conversationHistory = listOf(ChatMessageRecord("u1", MessageRole.USER.name, "Summarize this", 1L)),
        attachedDocuments = listOf(payload),
        contextSize = 1024,
        maxOutputTokens = 256,
        tokenCounter = wordCounter,
        isExactTokenCount = false,
      )

    assertTrue(result.omittedDocChars > 0)
    assertFalse(result.isExactTokenCount)
    assertTrue(result.systemPrompt.contains("notes.txt"))
    assertTrue(result.summaryNoteOrNull()!!.contains("excerpt only"))
  }

  @Test
  fun `markdown parser handles headings, code blocks, lists, and tables`() {
    val sample =
      """
      # Title
      Intro paragraph.

      - One
      - Two

      ```kotlin
      val x = 1
      ```

      | Col | Val |
      | --- | --- |
      | A | 1 |
      """.trimIndent()

    val blocks = parseMarkdownBlocks(sample)
    assertTrue(blocks.any { it is MarkdownBlock.Heading })
    assertTrue(blocks.any { it is MarkdownBlock.BulletList })
    assertTrue(blocks.any { it is MarkdownBlock.CodeBlock && it.language == "kotlin" && !it.isUnclosed })
    assertTrue(blocks.any { it is MarkdownBlock.Table })
  }

  @Test
  fun `markdown parser formats unclosed code fence live during streaming`() {
    val partial =
      """
      Here is the helper:

      ```python
      def add(a, b):
          return a + b
      """.trimIndent()

    val blocks = parseMarkdownBlocks(partial)
    val codeBlock = blocks.filterIsInstance<MarkdownBlock.CodeBlock>().single()
    assertEquals("python", codeBlock.language)
    assertTrue(codeBlock.isUnclosed)
    assertTrue(codeBlock.code.contains("def add(a, b):"))
  }
}
