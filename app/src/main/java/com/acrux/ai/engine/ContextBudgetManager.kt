package com.acrux.ai.engine

import com.acrux.ai.data.model.ChatMessageRecord
import com.acrux.ai.data.model.ContextBudgetResult
import com.acrux.ai.data.model.DocumentChunk
import com.acrux.ai.data.model.DocumentExcerpt
import com.acrux.ai.data.model.MessageRole
import kotlin.math.ceil

fun interface TokenCounter {
  fun countTokens(text: String): Int
}

object ConservativeTokenEstimator : TokenCounter {
  override fun countTokens(text: String): Int {
    if (text.isEmpty()) return 0
    // Conservative estimate (~3.5 chars/token plus safety overhead) so context never silently overflows
    return ceil(text.length / 3.5).toInt() + 1
  }
}

data class AttachedDocumentPayload(
  val documentId: String,
  val displayName: String,
  val totalDocChars: Int,
  val chunks: List<DocumentChunk>,
)

/**
 * Token-aware context budgeter that respects the active llama.cpp context window (`n_ctx`).
 * Priority order:
 * 1. System instruction for the active mode
 * 2. Latest user message (never dropped; clipped only if larger than the entire prompt budget)
 * 3. Attached local document chunk(s), capped so documents cannot starve conversation turns
 * 4. Most recent multi-turn conversation history walking backward until budget is reached
 */
class ContextBudgetManager(
  private val templateOverheadTokens: Int = DEFAULT_TEMPLATE_OVERHEAD_TOKENS,
  private val perMessageOverheadTokens: Int = DEFAULT_PER_MESSAGE_OVERHEAD_TOKENS,
) {

  fun buildContext(
    systemInstruction: String,
    conversationHistory: List<ChatMessageRecord>,
    attachedDocuments: List<AttachedDocumentPayload>,
    contextSize: Int,
    maxOutputTokens: Int,
    tokenCounter: TokenCounter,
    isExactTokenCount: Boolean,
  ): ContextBudgetResult {
    val safeOutputReserve = maxOutputTokens.coerceIn(128, (contextSize * 0.5f).toInt().coerceAtLeast(128))
    val promptBudget = (contextSize - safeOutputReserve - templateOverheadTokens).coerceAtLeast(256)

    val systemTokens = tokenCounter.countTokens(systemInstruction) + perMessageOverheadTokens
    var usedTokens = systemTokens

    // Always reserve room for the most recent user message
    val nonEmptyHistory =
      conversationHistory.filter { it.content.isNotBlank() && it.resolvedRole() != MessageRole.SYSTEM }
    val latestMessage = nonEmptyHistory.lastOrNull()
    val latestMessageTokens =
      if (latestMessage != null) {
        (tokenCounter.countTokens(latestMessage.content) + perMessageOverheadTokens)
      } else {
        0
      }

    // Determine remaining space for attached documents (capped at 55% of remaining budget)
    val budgetAfterSystemAndLatest = (promptBudget - usedTokens - latestMessageTokens).coerceAtLeast(0)
    val docBudget =
      if (attachedDocuments.isNotEmpty()) {
        (budgetAfterSystemAndLatest * 0.55f).toInt().coerceAtLeast(minOf(220, budgetAfterSystemAndLatest))
      } else {
        0
      }

    var docTokensRemaining = docBudget
    var omittedDocChars = 0
    val includedSnippets = mutableListOf<DocumentExcerpt>()

    for (doc in attachedDocuments) {
      val chosenChunks = mutableListOf<DocumentChunk>()
      val snippetBuilder = StringBuilder()
      val header = "Reference document: ${doc.displayName}\n"
      val headerTokens = tokenCounter.countTokens(header) + 6

      if (docTokensRemaining > headerTokens + 24) {
        docTokensRemaining -= headerTokens
        for (chunk in doc.chunks) {
          val separator = if (snippetBuilder.isEmpty()) "" else "\n\n"
          val candidate = separator + chunk.text
          val needed = tokenCounter.countTokens(candidate)
          if (needed <= docTokensRemaining) {
            snippetBuilder.append(candidate)
            chosenChunks.add(chunk)
            docTokensRemaining -= needed
          } else {
            break
          }
        }
      }

      if (chosenChunks.isNotEmpty()) {
        val includedChars = chosenChunks.sumOf { it.charCount }
        omittedDocChars += (doc.totalDocChars - includedChars).coerceAtLeast(0)
        val fullText = header + snippetBuilder.toString()
        usedTokens += tokenCounter.countTokens(fullText) + 6
        includedSnippets.add(
          DocumentExcerpt(
            documentId = doc.documentId,
            displayName = doc.displayName,
            includedChunkIndices = chosenChunks.map { it.index },
            totalChunks = doc.chunks.size,
            text = fullText,
            includedChars = includedChars,
            totalDocChars = doc.totalDocChars,
          )
        )
      } else if (doc.totalDocChars > 0) {
        omittedDocChars += doc.totalDocChars
      }
    }

    // Build prior turns walking backward from the second-to-last message
    val chosenPrior = mutableListOf<ChatMessageRecord>()
    val priorPool = if (nonEmptyHistory.size > 1) nonEmptyHistory.dropLast(1) else emptyList()

    var remainingForMessages = (promptBudget - usedTokens - latestMessageTokens).coerceAtLeast(0)
    for (msg in priorPool.asReversed()) {
      val cost = tokenCounter.countTokens(msg.content) + perMessageOverheadTokens
      if (cost <= remainingForMessages) {
        chosenPrior.add(msg)
        remainingForMessages -= cost
        usedTokens += cost
      } else {
        break
      }
    }
    chosenPrior.reverse()

    val includedMessages = buildList {
      addAll(chosenPrior)
      if (latestMessage != null) {
        val adjustedLatest =
          if (latestMessageTokens <= promptBudget - usedTokens) {
            usedTokens += latestMessageTokens
            latestMessage
          } else {
            // Hard clip only if a single user prompt exceeds the entire model context window
            val allowedChars = ((promptBudget - usedTokens).coerceAtLeast(64) * 3)
            val clipped = latestMessage.content.take(allowedChars)
            usedTokens += tokenCounter.countTokens(clipped) + perMessageOverheadTokens
            latestMessage.copy(content = clipped)
          }
        add(adjustedLatest)
      }
    }

    val omittedCount = (nonEmptyHistory.size - includedMessages.size).coerceAtLeast(0)

    val composedSystem =
      if (includedSnippets.isEmpty()) {
        systemInstruction
      } else {
        buildString {
          appendLine(systemInstruction)
          appendLine()
          appendLine("The user attached local document excerpts below. Answer strictly based on what is provided when referencing these files, and clearly note that only the included excerpts are visible if content was omitted:")
          includedSnippets.forEach { snippet ->
            appendLine()
            appendLine("--- ${snippet.displayName} (chunks ${snippet.includedChunkIndices.first() + 1}-${snippet.includedChunkIndices.last() + 1} of ${snippet.totalChunks}) ---")
            appendLine(snippet.text.removePrefix("Reference document: ${snippet.displayName}\n"))
          }
        }.trim()
      }

    return ContextBudgetResult(
      systemPrompt = composedSystem,
      includedMessages = includedMessages,
      includedDocSnippets = includedSnippets,
      totalInputTokens = usedTokens.coerceAtLeast(0),
      budgetLimitTokens = promptBudget,
      omittedMessageCount = omittedCount,
      omittedDocChars = omittedDocChars,
      isExactTokenCount = isExactTokenCount,
    )
  }

  companion object {
    const val DEFAULT_TEMPLATE_OVERHEAD_TOKENS = 96
    const val DEFAULT_PER_MESSAGE_OVERHEAD_TOKENS = 8
  }
}
