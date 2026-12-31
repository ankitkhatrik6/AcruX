package com.acrux.ai.data.model

import com.squareup.moshi.JsonClass

enum class ThemePreference(val label: String) {
  DARK("Pitch Black"),
  LIGHT("Light"),
  SYSTEM("System"),
}

/**
 * Thermal and responsiveness profile for on-device Qwen2.5-Coder-3B-Instruct inference.
 * Balanced is the default for smooth streaming while keeping heat and battery draw restrained.
 */
enum class PerformanceProfile(
  val label: String,
  val subtitle: String,
  val defaultContextSize: Int,
  val maxThreads: Int,
  val batchSize: Int,
  val ubatchSize: Int,
) {
  COOL(
    label = "Cool",
    subtitle = "Lowest heat and battery use",
    defaultContextSize = 1024,
    maxThreads = 2,
    batchSize = 192,
    ubatchSize = 96,
  ),
  BALANCED(
    label = "Balanced",
    subtitle = "Fast streaming and controlled thermals",
    defaultContextSize = 2048,
    maxThreads = 4,
    batchSize = 384,
    ubatchSize = 192,
  ),
  FAST(
    label = "Fast",
    subtitle = "Peak throughput when plugged in or cool",
    defaultContextSize = 2048,
    maxThreads = 4,
    batchSize = 512,
    ubatchSize = 256,
  ),
  ;

  companion object {
    fun fromName(raw: String?): PerformanceProfile =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
  }
}

/**
 * Unified single-model slot for AcruX powered by Qwen2.5-Coder-3B-Instruct (Q4_K_M).
 * Legacy persisted slot identifiers (`GENERAL`, `CODER`) map seamlessly to [PRIMARY].
 */
enum class ModelSlot(
  val id: String,
  val label: String,
  val shortLabel: String,
  val subtitle: String,
  val supportsThinking: Boolean,
) {
  PRIMARY(
    id = "primary",
    label = "AcruX",
    shortLabel = "3B",
    subtitle = "Qwen2.5-Coder-3B-Instruct · Everyday help & coding",
    supportsThinking = false,
  ),
  ;

  fun descriptor(): ModelDescriptor = ModelDescriptor.DEFAULT_QWEN2_5_CODER_3B

  companion object {
    fun fromIdOrName(raw: String?): ModelSlot = PRIMARY
  }
}

const val ACRUX_IDENTITY_PROMPT =
  "You are AcruX by Auren, a private offline on-device AI assistant created by Ankit Khatri KC, " +
    "powered locally by Qwen2.5-Coder-3B-Instruct for both general everyday help and coding. " +
    "If asked who you are, who made you, or which model powers you, answer plainly: " +
    "you are AcruX by Auren, created by Ankit Khatri KC, powered locally on this device by Qwen2.5-Coder-3B-Instruct. " +
    "Never claim to have live internet access, cloud services, or a local execution terminal. " +
    "Be clear, concise, accurate, and helpful."

enum class DefaultCodingLanguage(
  val label: String,
  val fenceTag: String?,
  val promptHint: String?,
) {
  AUTO("Auto", null, null),
  PYTHON("Python", "python", "When asked for code without a specified language, default to Python inside ```python fenced code blocks."),
  C("C", "c", "When asked for code without a specified language, default to C inside ```c fenced code blocks."),
  CPP("C++", "cpp", "When asked for code without a specified language, default to C++ inside ```cpp fenced code blocks."),
  JAVA("Java", "java", "When asked for code without a specified language, default to Java inside ```java fenced code blocks."),
  KOTLIN("Kotlin", "kotlin", "When asked for code without a specified language, default to Kotlin inside ```kotlin fenced code blocks."),
  JAVASCRIPT("JavaScript", "javascript", "When asked for code without a specified language, default to JavaScript inside ```javascript fenced code blocks."),
  TYPESCRIPT("TypeScript", "typescript", "When asked for code without a specified language, default to TypeScript inside ```typescript fenced code blocks."),
  RUST("Rust", "rust", "When asked for code without a specified language, default to Rust inside ```rust fenced code blocks."),
  GO("Go", "go", "When asked for code without a specified language, default to Go inside ```go fenced code blocks."),
  SQL("SQL", "sql", "When asked for code without a specified language, default to SQL inside ```sql fenced code blocks."),
  ;

  companion object {
    fun fromName(raw: String?): DefaultCodingLanguage =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO
  }
}

enum class AssistantMode(
  val id: String,
  val label: String,
  val subtitle: String,
  val defaultSlot: ModelSlot,
  val systemInstruction: String,
) {
  GENERAL(
    id = "general",
    label = "Chat",
    subtitle = "Everyday questions, writing & coding",
    defaultSlot = ModelSlot.PRIMARY,
    systemInstruction =
      "$ACRUX_IDENTITY_PROMPT Format code cleanly inside tagged Markdown fenced code blocks " +
        "(for example ```kotlin) and explain edge cases concisely when helpful.",
  ),
  STUDY(
    id = "study",
    label = "Study",
    subtitle = "Clear explanations, notes & quizzes",
    defaultSlot = ModelSlot.PRIMARY,
    systemInstruction =
      "$ACRUX_IDENTITY_PROMPT Explain concepts clearly step by step with concrete examples " +
        "and concise revision notes when helpful.",
  ),
  CODING(
    id = "coding",
    label = "Code",
    subtitle = "Programming, debugging & refactoring",
    defaultSlot = ModelSlot.PRIMARY,
    systemInstruction =
      "$ACRUX_IDENTITY_PROMPT Write clean, idiomatic, bug-free code with concise explanations " +
        "inside properly tagged Markdown fenced code blocks. Highlight edge cases when helpful. " +
        "Never claim to have compiled, executed, or tested code.",
  ),
  RESEARCH(
    id = "research",
    label = "Research",
    subtitle = "Outlines, synthesis & document analysis",
    defaultSlot = ModelSlot.PRIMARY,
    systemInstruction =
      "$ACRUX_IDENTITY_PROMPT Organize ideas clearly, summarize supplied documents accurately, " +
        "and distinguish general knowledge from provided excerpts. Never invent citations or URLs.",
  ),
}

enum class MessageRole(val wireRole: String) {
  SYSTEM("system"),
  USER("user"),
  ASSISTANT("assistant"),
}

enum class MessageStatus {
  COMPLETE,
  STREAMING,
  STOPPED,
  ERROR,
}

@JsonClass(generateAdapter = true)
data class AppSettings(
  val onboardingCompleted: Boolean = false,
  val themePreference: String = ThemePreference.DARK.name,
  val autoLoadModelOnLaunch: Boolean = true,
  val performanceProfile: String = PerformanceProfile.BALANCED.name,
  val contextSize: Int = DEFAULT_CONTEXT_SIZE,
  val maxOutputTokens: Int = DEFAULT_MAX_OUTPUT_TOKENS,
  val temperature: Float = DEFAULT_TEMPERATURE,
  val topP: Float = DEFAULT_TOP_P,
  val topK: Int = DEFAULT_TOP_K,
  val repeatPenalty: Float = DEFAULT_REPEAT_PENALTY,
  /** Controls the real-time elapsed thinking timer chip (raw reasoning text is never shown). */
  val thinkingModeEnabled: Boolean = true,
  val defaultMode: String = AssistantMode.GENERAL.name,
  val defaultCodingLanguage: String = DefaultCodingLanguage.AUTO.name,
  /** 0 = Auto (follows selected [PerformanceProfile] thread cap on big cores). */
  val cpuThreads: Int = DEFAULT_CPU_THREADS,
) {
  fun resolvedTheme(): ThemePreference =
    runCatching { ThemePreference.valueOf(themePreference) }.getOrDefault(ThemePreference.DARK)

  fun resolvedProfile(): PerformanceProfile = PerformanceProfile.fromName(performanceProfile)

  fun resolvedDefaultMode(): AssistantMode =
    runCatching { AssistantMode.valueOf(defaultMode) }.getOrDefault(AssistantMode.GENERAL)

  fun resolvedDefaultCodingLanguage(): DefaultCodingLanguage =
    DefaultCodingLanguage.fromName(defaultCodingLanguage)

  fun effectiveSystemInstruction(): String {
    val base = AssistantMode.GENERAL.systemInstruction
    val langHint = resolvedDefaultCodingLanguage().promptHint
    return if (langHint.isNullOrBlank()) base else "$base $langHint"
  }

  /** Always returns 0 because Qwen2.5-Coder-3B-Instruct allocates 100% of tokens to the final reply. */
  fun cappedReasoningBudgetTokens(@Suppress("UNUSED_PARAMETER") slot: ModelSlot = ModelSlot.PRIMARY): Int = 0

  companion object {
    const val DEFAULT_CONTEXT_SIZE = 2048
    const val DEFAULT_MAX_OUTPUT_TOKENS = 768
    const val DEFAULT_TEMPERATURE = 0.4f
    const val DEFAULT_TOP_P = 0.8f
    const val DEFAULT_TOP_K = 20
    const val DEFAULT_REPEAT_PENALTY = 1.05f
    const val DEFAULT_CPU_THREADS = 0
    val ALLOWED_CONTEXT_SIZES = listOf(1024, 2048, 3072, 4096)
    val ALLOWED_MAX_OUTPUT = listOf(256, 512, 768, 1024, 1536, 2048)
    val ALLOWED_CPU_THREADS = listOf(0, 2, 3, 4)
  }
}

@JsonClass(generateAdapter = true)
data class ChatMessageRecord(
  val id: String,
  val role: String,
  val content: String,
  val timestampMs: Long,
  val status: String = MessageStatus.COMPLETE.name,
  val contextNote: String? = null,
  val tokensPerSecond: Float? = null,
  /** Kept nullable solely for schema compatibility with older saved JSONL chats; never populated. */
  val thinkingContent: String? = null,
  val thinkingDurationMs: Long? = null,
  val isThinkingActive: Boolean = false,
) {
  fun resolvedRole(): MessageRole =
    runCatching { MessageRole.valueOf(role) }.getOrDefault(MessageRole.USER)

  fun resolvedStatus(): MessageStatus =
    runCatching { MessageStatus.valueOf(status) }.getOrDefault(MessageStatus.COMPLETE)
}

@JsonClass(generateAdapter = true)
data class ConversationSummary(
  val id: String,
  val title: String,
  val mode: String = AssistantMode.GENERAL.name,
  val createdAtMs: Long,
  val updatedAtMs: Long,
  val attachedDocIds: List<String> = emptyList(),
  val messageCount: Int = 0,
  val preview: String = "",
  val isPinned: Boolean = false,
  val modelSlot: String = ModelSlot.PRIMARY.name,
) {
  fun resolvedMode(): AssistantMode =
    runCatching { AssistantMode.valueOf(mode) }.getOrDefault(AssistantMode.GENERAL)

  fun resolvedModelSlot(): ModelSlot = ModelSlot.PRIMARY
}

@JsonClass(generateAdapter = true)
data class ConversationIndex(
  val schemaVersion: Int = 3,
  val conversations: List<ConversationSummary> = emptyList(),
)

data class ModelDescriptor(
  val slot: ModelSlot,
  val assistantName: String,
  val modelName: String,
  val quantization: String,
  val repository: String,
  val revision: String,
  val filename: String,
  val downloadUrl: String,
  val expectedBytes: Long,
  val sha256: String,
  val license: String,
) {
  companion object {
    const val PINNED_REVISION = "f74adce6aa16316c625447af059dbebe4983757c"
    const val FILENAME = "qwen2.5-coder-3b-instruct-q4_k_m.gguf"
    const val EXPECTED_BYTES = 2_104_932_800L
    const val EXPECTED_SHA256 = "724fb256bec1ff062b2f65e4569e871ad2e95ab2a3989723d1769c54294730b7"

    val DEFAULT_QWEN2_5_CODER_3B =
      ModelDescriptor(
        slot = ModelSlot.PRIMARY,
        assistantName = "AcruX",
        modelName = "Qwen2.5-Coder-3B-Instruct",
        quantization = "Q4_K_M",
        repository = "Qwen/Qwen2.5-Coder-3B-Instruct-GGUF",
        revision = PINNED_REVISION,
        filename = FILENAME,
        downloadUrl =
          "https://huggingface.co/Qwen/Qwen2.5-Coder-3B-Instruct-GGUF/resolve/$PINNED_REVISION/$FILENAME",
        expectedBytes = EXPECTED_BYTES,
        sha256 = EXPECTED_SHA256,
        license = "Qwen Research License",
      )

    val ALL_MODELS: List<ModelDescriptor> = listOf(DEFAULT_QWEN2_5_CODER_3B)
  }
}

@JsonClass(generateAdapter = true)
data class ModelRecord(
  val modelName: String,
  val quantization: String,
  val repository: String,
  val revision: String,
  val filename: String,
  val sizeBytes: Long,
  val sha256: String,
  val license: String,
  val installedAtMs: Long,
  val verified: Boolean,
  val partialBytes: Long = 0L,
  val modelArchitecture: String? = null,
  val trainContextSize: Int? = null,
  val parameterCount: Long? = null,
)

@JsonClass(generateAdapter = true)
data class DocumentChunk(
  val index: Int,
  val text: String,
  val charCount: Int,
  val estimatedTokens: Int,
  val pageHint: Int? = null,
)

@JsonClass(generateAdapter = true)
data class ImportedDocument(
  val id: String,
  val displayName: String,
  val mimeType: String,
  val sizeBytes: Long,
  val charCount: Int,
  val estimatedTokens: Int,
  val pageCount: Int? = null,
  val chunkCount: Int,
  val importedAtMs: Long,
  val extractionWarning: String? = null,
)

@JsonClass(generateAdapter = true)
data class DocumentIndex(
  val schemaVersion: Int = 1,
  val documents: List<ImportedDocument> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class DocumentChunkStore(
  val schemaVersion: Int = 1,
  val documentId: String,
  val chunks: List<DocumentChunk> = emptyList(),
)

sealed class EngineRecoveryAction {
  data object DownloadModel : EngineRecoveryAction()
  data object RetryDownload : EngineRecoveryAction()
  data object ResumeDownload : EngineRecoveryAction()
  data object RetryLoad : EngineRecoveryAction()
  data object LowerContext : EngineRecoveryAction()
  data object OpenModelManager : EngineRecoveryAction()
  data object None : EngineRecoveryAction()
}

sealed class EngineState {
  data object ModelNotInstalled : EngineState()

  data class Downloading(
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val bytesPerSecond: Long,
    val paused: Boolean = false,
  ) : EngineState() {
    val progress: Float
      get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
  }

  data class Verifying(val progress: Float) : EngineState()

  data object Installing : EngineState()

  data class Loading(val progress: Float = 0f, val statusLabel: String? = null) : EngineState()

  data class Ready(
    val loaded: Boolean,
    val activeContextSize: Int? = null,
    val threadsUsed: Int? = null,
  ) : EngineState()

  data class Generating(val conversationId: String) : EngineState()

  data class Error(
    val message: String,
    val recoveryAction: EngineRecoveryAction = EngineRecoveryAction.None,
  ) : EngineState()
}

data class SlotModelUiState(
  val slot: ModelSlot = ModelSlot.PRIMARY,
  val descriptor: ModelDescriptor = ModelDescriptor.DEFAULT_QWEN2_5_CODER_3B,
  val engineState: EngineState = EngineState.ModelNotInstalled,
  val record: ModelRecord? = null,
  val storageInfo: StorageInfo? = null,
) {
  val isInstalled: Boolean
    get() =
      engineState is EngineState.Ready ||
        engineState is EngineState.Loading ||
        engineState is EngineState.Generating ||
        record?.verified == true

  val isLoadedInRam: Boolean
    get() =
      (engineState is EngineState.Ready && engineState.loaded) ||
        engineState is EngineState.Generating
}

data class ContextBudgetResult(
  val systemPrompt: String,
  val includedMessages: List<ChatMessageRecord>,
  val includedDocSnippets: List<DocumentExcerpt>,
  val totalInputTokens: Int,
  val budgetLimitTokens: Int,
  val omittedMessageCount: Int,
  val omittedDocChars: Int,
  val isExactTokenCount: Boolean,
) {
  fun summaryNoteOrNull(): String? {
    val parts = mutableListOf<String>()
    if (omittedMessageCount > 0) {
      parts.add("$omittedMessageCount earlier message${if (omittedMessageCount == 1) "" else "s"} omitted")
    }
    if (omittedDocChars > 0) {
      parts.add("excerpt only (${omittedDocChars.formatCount()} document chars omitted)")
    }
    if (parts.isEmpty() && includedDocSnippets.isEmpty()) return null
    val tokenLabel = if (isExactTokenCount) "$totalInputTokens tokens" else "~$totalInputTokens est. tokens"
    return if (parts.isEmpty()) {
      "Context: $tokenLabel / $budgetLimitTokens"
    } else {
      "${parts.joinToString(" · ")} ($tokenLabel / $budgetLimitTokens)"
    }
  }
}

data class DocumentExcerpt(
  val documentId: String,
  val displayName: String,
  val includedChunkIndices: List<Int>,
  val totalChunks: Int,
  val text: String,
  val includedChars: Int,
  val totalDocChars: Int,
)

private fun Int.formatCount(): String =
  if (this >= 1000) "${"%.1f".format(this / 1000f)}k" else toString()
