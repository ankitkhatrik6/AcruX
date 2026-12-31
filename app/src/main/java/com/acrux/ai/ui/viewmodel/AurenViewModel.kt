package com.acrux.ai.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.acrux.ai.data.documents.DocumentImportResult
import com.acrux.ai.data.model.AppSettings
import com.acrux.ai.data.model.AssistantMode
import com.acrux.ai.data.model.ChatMessageRecord
import com.acrux.ai.data.model.ContextBudgetResult
import com.acrux.ai.data.model.ConversationSummary
import com.acrux.ai.data.model.DocumentChunk
import com.acrux.ai.data.model.EngineRecoveryAction
import com.acrux.ai.data.model.EngineState
import com.acrux.ai.data.model.ImportedDocument
import com.acrux.ai.data.model.MessageRole
import com.acrux.ai.data.model.MessageStatus
import com.acrux.ai.data.model.ModelDownloadResult
import com.acrux.ai.data.model.ModelRecord
import com.acrux.ai.data.model.ModelSlot
import com.acrux.ai.data.model.SlotModelUiState
import com.acrux.ai.data.model.StorageInfo
import com.acrux.ai.di.AppContainer
import com.acrux.ai.engine.AttachedDocumentPayload
import com.acrux.ai.engine.EngineFailureException
import com.acrux.ai.engine.GenerationConfig
import com.acrux.ai.engine.StreamingThinkParser
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AurenUiState(
  val initialized: Boolean = false,
  val settings: AppSettings = AppSettings(),
  val modelState: SlotModelUiState = SlotModelUiState(),
  val isModelLoaded: Boolean = false,
  val availableRamBytes: Long = 0L,
  val isOnline: Boolean = false,
  val conversations: List<ConversationSummary> = emptyList(),
  val activeConversation: ConversationSummary? = null,
  val pendingDraftDocIds: List<String> = emptyList(),
  val activeMessages: List<ChatMessageRecord> = emptyList(),
  val lastContextBudget: ContextBudgetResult? = null,
  val documents: List<ImportedDocument> = emptyList(),
  val selectedDocumentChunks: List<DocumentChunk> = emptyList(),
  val activeDocumentId: String? = null,
  val isImportingDocument: Boolean = false,
  val snackbarMessage: String? = null,
  val isGenerating: Boolean = false,
  val isStopping: Boolean = false,
  val pendingComposerPrefill: String? = null,
) {
  val engineState: EngineState
    get() = modelState.engineState

  val pinnedConversations: List<ConversationSummary>
    get() = conversations.filter { it.isPinned }

  val unpinnedConversations: List<ConversationSummary>
    get() = conversations.filterNot { it.isPinned }

  val storageInfo: StorageInfo?
    get() = modelState.storageInfo
}

class AurenViewModel(private val container: AppContainer) : ViewModel() {

  private val _state = MutableStateFlow(AurenUiState())
  val state: StateFlow<AurenUiState> = _state.asStateFlow()

  private var downloadJob: Job? = null
  private var generationJob: Job? = null

  init {
    bootstrap()
  }

  private fun bootstrap() {
    viewModelScope.launch {
      val dm = container.downloadManager
      dm.cleanupLegacyModels()
      val settings = container.repository.loadSettings()
      container.repository.pruneEmptyConversations()
      val conversations = container.repository.listConversations()
      val documents = container.repository.listDocuments()
      val recoveryNotice = container.repository.consumeRecoveryNotice()
      val online = dm.isOnline()
      val availRam = container.acruXEngine.availableRamBytes()
      val loaded = container.acruXEngine.isLoaded.value
      val record = container.repository.loadModelRecord()
      val storage = dm.getStorageInfo()

      val initialEngine =
        when {
          dm.isModelFilePresent() && record?.verified == true ->
            EngineState.Ready(loaded = loaded)
          dm.hasPartialDownload() ->
            EngineState.Downloading(
              bytesDownloaded = dm.partialBytes(),
              totalBytes = dm.descriptor.expectedBytes,
              bytesPerSecond = 0L,
              paused = true,
            )
          else -> EngineState.ModelNotInstalled
        }

      _state.update {
        it.copy(
          initialized = true,
          settings = settings,
          modelState =
            SlotModelUiState(
              slot = ModelSlot.PRIMARY,
              descriptor = dm.descriptor,
              engineState = initialEngine,
              record = record,
              storageInfo = storage,
            ),
          isModelLoaded = loaded,
          availableRamBytes = availRam,
          isOnline = online,
          conversations = conversations,
          documents = documents,
          snackbarMessage = recoveryNotice,
        )
      }

      if (
        settings.autoLoadModelOnLaunch &&
          dm.isModelFilePresent() &&
          record?.verified == true &&
          !loaded &&
          availRam >= MIN_AUTOLOAD_FREE_RAM_BYTES
      ) {
        loadModelIntoMemory(quiet = true)
      }
    }
  }

  private fun updateModelState(transform: (SlotModelUiState) -> SlotModelUiState) {
    _state.update { state -> state.copy(modelState = transform(state.modelState)) }
  }

  fun refreshSystemStatus() {
    viewModelScope.launch {
      val dm = container.downloadManager
      val online = dm.isOnline()
      val availRam = container.acruXEngine.availableRamBytes()
      val loaded = container.acruXEngine.isLoaded.value
      _state.update { state ->
        state.copy(
          modelState = state.modelState.copy(storageInfo = dm.getStorageInfo()),
          isModelLoaded = loaded,
          isOnline = online,
          availableRamBytes = availRam,
        )
      }
    }
  }

  fun clearSnackbar() {
    _state.update { it.copy(snackbarMessage = null) }
  }

  fun showMessage(message: String) {
    _state.update { it.copy(snackbarMessage = message) }
  }

  // region Onboarding & Settings

  fun completeOnboarding() {
    updateSettings { it.copy(onboardingCompleted = true) }
  }

  fun updateSettings(transform: (AppSettings) -> AppSettings) {
    val next = transform(_state.value.settings)
    _state.update { it.copy(settings = next) }
    viewModelScope.launch { container.repository.saveSettings(next) }
  }

  // endregion

  // region Model Lifecycle (Single Qwen2.5-Coder-3B-Instruct Q4_K_M)

  fun startOrResumeDownload() {
    if (downloadJob?.isActive == true) return
    refreshSystemStatus()
    val dm = container.downloadManager
    downloadJob =
      viewModelScope.launch {
        val desc = dm.descriptor
        updateModelState {
          it.copy(
            engineState =
              EngineState.Downloading(
                bytesDownloaded = dm.partialBytes(),
                totalBytes = desc.expectedBytes,
                bytesPerSecond = 0L,
                paused = false,
              )
          )
        }

        val result =
          dm.downloadAndVerify(
            onDownloading = { bytes, total, speed ->
              updateModelState {
                it.copy(engineState = EngineState.Downloading(bytes, total, speed, paused = false))
              }
            },
            onVerifying = { progress ->
              updateModelState { it.copy(engineState = EngineState.Verifying(progress)) }
            },
            onInstalling = {
              updateModelState { it.copy(engineState = EngineState.Installing) }
            },
          )

        when (result) {
          is ModelDownloadResult.Installed -> {
            val record =
              ModelRecord(
                modelName = desc.modelName,
                quantization = desc.quantization,
                repository = desc.repository,
                revision = desc.revision,
                filename = desc.filename,
                sizeBytes = result.sizeBytes,
                sha256 = result.sha256,
                license = desc.license,
                installedAtMs = System.currentTimeMillis(),
                verified = true,
              )
            container.repository.saveModelRecord(record)
            updateModelState {
              it.copy(
                record = record,
                engineState = EngineState.Ready(loaded = false),
                storageInfo = dm.getStorageInfo(),
              )
            }
            showMessage("${desc.modelName} (${desc.quantization}) verified and ready.")
          }
          is ModelDownloadResult.Paused -> {
            updateModelState {
              it.copy(
                engineState =
                  EngineState.Downloading(
                    bytesDownloaded = result.bytesDownloaded,
                    totalBytes = result.totalBytes,
                    bytesPerSecond = 0L,
                    paused = true,
                  ),
                storageInfo = dm.getStorageInfo(),
              )
            }
          }
          is ModelDownloadResult.Failed -> {
            updateModelState {
              it.copy(
                engineState = EngineState.Error(result.message, result.recovery),
                storageInfo = dm.getStorageInfo(),
              )
            }
          }
        }
      }
  }

  fun pauseDownload() {
    container.downloadManager.requestPause()
  }

  fun cancelDownload() {
    downloadJob?.cancel()
    val dm = container.downloadManager
    dm.cancelAndClearPartial()
    updateModelState {
      it.copy(
        engineState = EngineState.ModelNotInstalled,
        storageInfo = dm.getStorageInfo(),
      )
    }
  }

  fun loadModelIntoMemory(quiet: Boolean = false) {
    val dm = container.downloadManager
    if (!dm.isModelFilePresent()) {
      updateModelState { it.copy(engineState = EngineState.ModelNotInstalled) }
      return
    }
    if (container.acruXEngine.isLoaded.value) return
    viewModelScope.launch {
      stopGeneration()
      val settings = _state.value.settings
      val profile = settings.resolvedProfile()
      updateModelState {
        it.copy(engineState = EngineState.Loading(progress = 0f, statusLabel = "Loading ${dm.descriptor.modelName}…"))
      }
      try {
        val info =
          container.acruXEngine.loadModel(
            contextSize = settings.contextSize,
            profile = profile,
            cpuThreadsOverride = settings.cpuThreads,
            onStatusChange = { label ->
              updateModelState { st ->
                val prog = (st.engineState as? EngineState.Loading)?.progress ?: 0f
                st.copy(engineState = EngineState.Loading(prog, label))
              }
            },
            onProgress = { progress ->
              updateModelState { st ->
                val label = (st.engineState as? EngineState.Loading)?.statusLabel
                st.copy(engineState = EngineState.Loading(progress, label))
              }
            },
          )
        syncLoadedState(loaded = true, activeCtx = info.activeContextSize, threadsUsed = info.threadsUsed)
        val refreshed = container.repository.loadModelRecord()
        updateModelState { it.copy(record = refreshed ?: it.record) }
        if (!quiet) {
          showMessage("Loaded · ${profile.label} · ${info.activeContextSize} ctx · ${info.threadsUsed}T")
        }
      } catch (ef: EngineFailureException) {
        if (quiet) {
          // On quiet launch warm-up, leave model ready on disk so the user can retry explicitly.
          syncLoadedState(loaded = false, activeCtx = null, threadsUsed = null)
        } else {
          updateModelState { it.copy(engineState = EngineState.Error(ef.message, ef.recoveryAction)) }
        }
      } catch (_: Throwable) {
        if (quiet) {
          syncLoadedState(loaded = false, activeCtx = null, threadsUsed = null)
        }
      }
    }
  }

  fun unloadModelFromMemory() {
    viewModelScope.launch {
      stopGeneration()
      container.acruXEngine.unloadModel()
      syncLoadedState(loaded = false, activeCtx = null, threadsUsed = null)
      showMessage("Model unloaded from RAM.")
    }
  }

  fun deleteModel() {
    viewModelScope.launch {
      if (container.acruXEngine.isLoaded.value) {
        stopGeneration()
        container.acruXEngine.unloadModel()
      }
      downloadJob?.cancel()
      val dm = container.downloadManager
      dm.deleteInstalledModel()
      container.repository.saveModelRecord(null)
      _state.update {
        it.copy(
          modelState =
            it.modelState.copy(
              record = null,
              engineState = EngineState.ModelNotInstalled,
              storageInfo = dm.getStorageInfo(),
            ),
          isModelLoaded = false,
          availableRamBytes = container.acruXEngine.availableRamBytes(),
          snackbarMessage = "${dm.descriptor.modelName} removed from storage.",
        )
      }
    }
  }

  private fun syncLoadedState(loaded: Boolean, activeCtx: Int?, threadsUsed: Int?) {
    val availRam = container.acruXEngine.availableRamBytes()
    _state.update { state ->
      val current = state.modelState
      val installed =
        container.downloadManager.isModelFilePresent() && current.record?.verified == true
      val nextEngine =
        when {
          loaded -> EngineState.Ready(loaded = true, activeContextSize = activeCtx, threadsUsed = threadsUsed)
          installed && (current.engineState is EngineState.Ready ||
            current.engineState is EngineState.Loading ||
            current.engineState is EngineState.Generating) -> EngineState.Ready(loaded = false)
          else -> current.engineState
        }
      state.copy(
        modelState = current.copy(engineState = nextEngine),
        isModelLoaded = loaded,
        availableRamBytes = availRam,
      )
    }
  }

  // endregion

  // region Conversations & History

  fun refreshConversations() {
    viewModelScope.launch {
      val list = container.repository.listConversations()
      _state.update { it.copy(conversations = list) }
    }
  }

  /**
   * Resets to a clean unsaved in-memory draft without creating an empty history entry.
   * A conversation is persisted to disk only when the user sends their first message.
   */
  fun startNewConversation(
    initialAttachedDocIds: List<String> = emptyList(),
    prefillDraft: String? = null,
    onReady: () -> Unit = {},
  ) {
    if (_state.value.isGenerating) {
      stopGeneration()
    }
    _state.update {
      it.copy(
        activeConversation = null,
        pendingDraftDocIds = initialAttachedDocIds,
        activeMessages = emptyList(),
        lastContextBudget = null,
        pendingComposerPrefill = prefillDraft,
      )
    }
    onReady()
  }

  fun consumeComposerPrefill() {
    _state.update { it.copy(pendingComposerPrefill = null) }
  }

  fun launchStarterPrompt(prompt: String, onNavigateToChat: () -> Unit) {
    val clean = prompt.trim()
    if (clean.isEmpty()) return
    val dm = container.downloadManager
    val readyToSend = dm.isModelFilePresent() && _state.value.modelState.record?.verified == true
    startNewConversation(
      prefillDraft = if (readyToSend) null else clean,
      onReady = {
        onNavigateToChat()
        if (readyToSend) {
          sendMessage(clean)
        }
      },
    )
  }

  fun openConversation(conversationId: String) {
    if (_state.value.activeConversation?.id == conversationId) return
    if (_state.value.isGenerating) {
      stopGeneration()
    }
    viewModelScope.launch {
      val summary = container.repository.getConversation(conversationId) ?: return@launch
      val messages = container.repository.loadMessages(conversationId)
      _state.update {
        it.copy(
          activeConversation = summary,
          pendingDraftDocIds = summary.attachedDocIds,
          activeMessages = messages,
          lastContextBudget = null,
          pendingComposerPrefill = null,
        )
      }
    }
  }

  fun togglePinConversation(conversationId: String) {
    viewModelScope.launch {
      val updated = container.repository.togglePinConversation(conversationId) ?: return@launch
      val list = container.repository.listConversations()
      _state.update { state ->
        state.copy(
          conversations = list,
          activeConversation =
            if (state.activeConversation?.id == conversationId) updated else state.activeConversation,
          snackbarMessage = if (updated.isPinned) "Pinned conversation." else "Unpinned conversation.",
        )
      }
    }
  }

  fun toggleAttachedDocument(docId: String) {
    val active = _state.value.activeConversation
    if (active == null) {
      _state.update { state ->
        val next =
          if (state.pendingDraftDocIds.contains(docId)) state.pendingDraftDocIds - docId
          else state.pendingDraftDocIds + docId
        state.copy(pendingDraftDocIds = next)
      }
      return
    }
    val current = active.attachedDocIds
    val next = if (current.contains(docId)) current - docId else current + docId
    val updated = active.copy(attachedDocIds = next)
    _state.update { it.copy(activeConversation = updated) }
    viewModelScope.launch {
      container.repository.updateConversation(updated)
      _state.update { it.copy(conversations = container.repository.listConversations()) }
    }
  }

  fun renameConversation(id: String, newTitle: String) {
    viewModelScope.launch {
      container.repository.renameConversation(id, newTitle)
      val list = container.repository.listConversations()
      val updatedActive =
        if (_state.value.activeConversation?.id == id) list.firstOrNull { it.id == id }
        else _state.value.activeConversation
      _state.update { it.copy(conversations = list, activeConversation = updatedActive) }
    }
  }

  fun deleteConversation(id: String) {
    viewModelScope.launch {
      if (_state.value.activeConversation?.id == id) {
        stopGeneration()
      }
      container.repository.deleteConversation(id)
      val list = container.repository.listConversations()
      _state.update {
        it.copy(
          conversations = list,
          activeConversation = if (it.activeConversation?.id == id) null else it.activeConversation,
          activeMessages = if (it.activeConversation?.id == id) emptyList() else it.activeMessages,
        )
      }
    }
  }

  fun clearAllConversations() {
    viewModelScope.launch {
      stopGeneration()
      container.repository.clearAllConversations()
      _state.update {
        it.copy(
          conversations = emptyList(),
          activeConversation = null,
          activeMessages = emptyList(),
          lastContextBudget = null,
          snackbarMessage = "All conversations cleared.",
        )
      }
    }
  }

  suspend fun exportConversationText(conversationId: String, asMarkdown: Boolean): String =
    container.repository.formatConversationExport(conversationId, asMarkdown)

  // endregion

  // region Chat Generation

  fun sendMessage(rawPrompt: String) {
    val prompt = rawPrompt.trim()
    if (prompt.isEmpty()) return
    if (_state.value.isGenerating) return

    val snapshot = _state.value
    val existingActive = snapshot.activeConversation
    val attachedDocIds = existingActive?.attachedDocIds ?: snapshot.pendingDraftDocIds
    val currentMessages = snapshot.activeMessages
    val dm = container.downloadManager

    val userMessage =
      ChatMessageRecord(
        id = UUID.randomUUID().toString(),
        role = MessageRole.USER.name,
        content = prompt,
        timestampMs = System.currentTimeMillis(),
        status = MessageStatus.COMPLETE.name,
      )

    if (!dm.isModelFilePresent() || snapshot.modelState.record?.verified != true) {
      updateModelState { it.copy(engineState = EngineState.ModelNotInstalled) }
      _state.update {
        it.copy(snackbarMessage = "Install ${dm.descriptor.modelName} first to chat offline.")
      }
      return
    }

    if (existingActive != null) {
      runGenerationForHistory(existingActive, currentMessages + userMessage)
    } else {
      viewModelScope.launch {
        val created =
          container.repository.createConversation(
            mode = AssistantMode.GENERAL,
            slot = ModelSlot.PRIMARY,
            attachedDocIds = attachedDocIds,
          )
        _state.update {
          it.copy(
            activeConversation = created,
            pendingDraftDocIds = emptyList(),
          )
        }
        runGenerationForHistory(created, currentMessages + userMessage)
      }
    }
  }

  fun regenerateLastResponse() {
    if (_state.value.isGenerating) return
    val active = _state.value.activeConversation ?: return
    val msgs = _state.value.activeMessages
    val trimmed =
      if (msgs.lastOrNull()?.resolvedRole() == MessageRole.ASSISTANT) msgs.dropLast(1) else msgs
    if (trimmed.isEmpty() || trimmed.last().resolvedRole() != MessageRole.USER) return
    runGenerationForHistory(active, trimmed)
  }

  fun editAndResendUserMessage(messageId: String, newText: String) {
    val cleaned = newText.trim()
    if (cleaned.isEmpty() || _state.value.isGenerating) return
    val active = _state.value.activeConversation ?: return
    val msgs = _state.value.activeMessages
    val idx = msgs.indexOfFirst { it.id == messageId && it.resolvedRole() == MessageRole.USER }
    if (idx < 0) return
    val edited = msgs[idx].copy(content = cleaned, timestampMs = System.currentTimeMillis())
    runGenerationForHistory(active, msgs.take(idx) + edited)
  }

  fun deleteMessage(messageId: String) {
    if (_state.value.isGenerating) return
    val active = _state.value.activeConversation ?: return
    val next = _state.value.activeMessages.filterNot { it.id == messageId }
    _state.update { it.copy(activeMessages = next) }
    viewModelScope.launch {
      container.repository.saveMessages(active.id, next)
      _state.update { it.copy(conversations = container.repository.listConversations()) }
    }
  }

  fun stopGeneration() {
    val activeJob = generationJob
    if (!_state.value.isGenerating && activeJob?.isActive != true) return
    container.acruXEngine.requestStop()
    // Optimistically freeze the live streaming indicator & timer so Stop feels immediate
    _state.update { st ->
      val updatedMessages =
        st.activeMessages.mapIndexed { idx, msg ->
          if (idx == st.activeMessages.lastIndex &&
            msg.resolvedRole() == MessageRole.ASSISTANT &&
            msg.resolvedStatus() == MessageStatus.STREAMING
          ) {
            msg.copy(
              status = MessageStatus.STOPPED.name,
              isThinkingActive = false,
            )
          } else {
            msg
          }
        }
      st.copy(
        isStopping = true,
        activeMessages = updatedMessages,
      )
    }
    activeJob?.cancel()
  }

  private fun runGenerationForHistory(
    conversation: ConversationSummary,
    historyWithPrompt: List<ChatMessageRecord>,
  ) {
    val settings = _state.value.settings
    val profile = settings.resolvedProfile()
    val genConfig = GenerationConfig.fromSettings(settings)
    val showTimer = settings.thinkingModeEnabled
    val assistantId = UUID.randomUUID().toString()
    val placeholder =
      ChatMessageRecord(
        id = assistantId,
        role = MessageRole.ASSISTANT.name,
        content = "",
        timestampMs = System.currentTimeMillis(),
        status = MessageStatus.STREAMING.name,
        thinkingContent = null,
        isThinkingActive = showTimer,
      )

    _state.update {
      it.copy(
        activeMessages = historyWithPrompt + placeholder,
        isGenerating = true,
        isStopping = false,
      )
    }

    lateinit var thisJob: Job
    thisJob =
      viewModelScope.launch {
        val answerBuffer = StringBuilder()
        // Always discard raw <think> text: AcruX displays only the real-time elapsed timer
        val thinkParser = StreamingThinkParser(captureThinking = false)
        var finalStatus = MessageStatus.COMPLETE
        var contextNote: String? = null
        var errorMessage: String? = null
        var errorRecovery: EngineRecoveryAction = EngineRecoveryAction.None
        var measuredTokensPerSecond: Float? = null
        val generationStartNs = System.nanoTime()
        var thinkDurationMs: Long? = null
        var isThinkingActive = showTimer

        try {
          container.repository.saveMessages(conversation.id, historyWithPrompt)

          if (!container.acruXEngine.isLoaded.value) {
            val statusMsg = "Loading ${container.downloadManager.descriptor.modelName}…"
            updateModelState { it.copy(engineState = EngineState.Loading(0f, statusMsg)) }
            val info =
              container.acruXEngine.loadModel(
                contextSize = settings.contextSize,
                profile = profile,
                cpuThreadsOverride = settings.cpuThreads,
                onStatusChange = { label ->
                  updateModelState { st ->
                    val prog = (st.engineState as? EngineState.Loading)?.progress ?: 0f
                    st.copy(engineState = EngineState.Loading(prog, label))
                  }
                },
                onProgress = { progress ->
                  updateModelState { st ->
                    val label = (st.engineState as? EngineState.Loading)?.statusLabel ?: statusMsg
                    st.copy(engineState = EngineState.Loading(progress, label))
                  }
                },
              )
            syncLoadedState(loaded = true, activeCtx = info.activeContextSize, threadsUsed = info.threadsUsed)
            val refreshed = container.repository.loadModelRecord()
            updateModelState {
              it.copy(
                record = refreshed ?: it.record,
                engineState = EngineState.Generating(conversation.id),
              )
            }
            if (info.activeContextSize < settings.contextSize) {
              showMessage("Loaded with ${info.activeContextSize} ctx window to protect free memory.")
            }
          } else {
            updateModelState { it.copy(engineState = EngineState.Generating(conversation.id)) }
          }

          val docPayloads =
            conversation.attachedDocIds.mapNotNull { docId ->
              val doc = _state.value.documents.firstOrNull { it.id == docId } ?: return@mapNotNull null
              val chunks = container.repository.loadDocumentChunks(docId)
              if (chunks.isEmpty()) null
              else AttachedDocumentPayload(doc.id, doc.displayName, doc.charCount, chunks)
            }

          val (counter, isExact) = container.acruXEngine.getTokenCounter()
          val activeCtx = container.acruXEngine.loadedInfo.value?.activeContextSize ?: settings.contextSize
          val budget =
            container.contextBudgetManager.buildContext(
              systemInstruction = settings.effectiveSystemInstruction(),
              conversationHistory = historyWithPrompt,
              attachedDocuments = docPayloads,
              contextSize = activeCtx,
              maxOutputTokens = settings.maxOutputTokens,
              tokenCounter = counter,
              isExactTokenCount = isExact,
            )
          contextNote = budget.summaryNoteOrNull()
          _state.update { it.copy(lastContextBudget = budget) }

          var lastUiFlushNs = 0L
          var firstTokenNs = 0L
          var emittedChunks = 0

          fun pushUiSnapshot(nowNs: Long, force: Boolean = false) {
            // ~65ms (~15fps) keeps live Markdown streaming fluid while lowering CPU/GPU heat
            if (!force && nowNs - lastUiFlushNs < 65_000_000L) return
            lastUiFlushNs = nowNs
            val ansSnap = answerBuffer.toString()
            val durSnap =
              if (showTimer) {
                if (isThinkingActive) (nowNs - generationStartNs) / 1_000_000L
                else thinkDurationMs
              } else null
            val activeThinkSnap = showTimer && isThinkingActive
            _state.update { state ->
              state.copy(
                activeMessages =
                  state.activeMessages.map { msg ->
                    if (msg.id == assistantId) {
                      msg.copy(
                        content = ansSnap,
                        contextNote = contextNote,
                        thinkingContent = null,
                        thinkingDurationMs = durSnap,
                        isThinkingActive = activeThinkSnap,
                      )
                    } else {
                      msg
                    }
                  }
              )
            }
          }

          container.acruXEngine
            .generate(
              systemPrompt = budget.systemPrompt,
              messages = budget.includedMessages,
              config = genConfig.copy(contextSize = activeCtx),
            )
            .collect { rawToken ->
              val nowNs = System.nanoTime()
              if (firstTokenNs == 0L) firstTokenNs = nowNs
              emittedChunks++

              val parsed = thinkParser.consume(rawToken)
              val wasWaitingForAnswer = isThinkingActive

              if (parsed.answerDelta.isNotEmpty()) {
                if (showTimer && thinkDurationMs == null) {
                  thinkDurationMs = ((nowNs - generationStartNs) / 1_000_000L).coerceAtLeast(100L)
                }
                isThinkingActive = false
                answerBuffer.append(parsed.answerDelta)
              }

              pushUiSnapshot(nowNs, force = wasWaitingForAnswer && !isThinkingActive)
            }

          val tail = thinkParser.flush()
          if (tail.answerDelta.isNotEmpty()) answerBuffer.append(tail.answerDelta)
          if (showTimer && thinkDurationMs == null) {
            thinkDurationMs = ((System.nanoTime() - generationStartNs) / 1_000_000L).coerceAtLeast(100L)
          }
          isThinkingActive = false

          val totalText = answerBuffer.toString()
          val elapsedSec =
            if (firstTokenNs > 0L) ((System.nanoTime() - firstTokenNs) / 1_000_000_000.0) else 0.0
          measuredTokensPerSecond =
            if (emittedChunks >= 2 && elapsedSec >= 0.05) {
              val tokenCount =
                runCatching { counter.countTokens(totalText) }.getOrDefault(emittedChunks).coerceAtLeast(1)
              (tokenCount / elapsedSec).toFloat()
            } else null
        } catch (_: CancellationException) {
          finalStatus = MessageStatus.STOPPED
          isThinkingActive = false
          val tail = thinkParser.flush()
          if (tail.answerDelta.isNotEmpty()) answerBuffer.append(tail.answerDelta)
          if (showTimer && thinkDurationMs == null) {
            thinkDurationMs = ((System.nanoTime() - generationStartNs) / 1_000_000L).coerceAtLeast(100L)
          }
        } catch (ef: EngineFailureException) {
          finalStatus = MessageStatus.ERROR
          isThinkingActive = false
          errorMessage = ef.message
          errorRecovery = ef.recoveryAction
          if (answerBuffer.isEmpty()) answerBuffer.append(ef.message)
        } catch (_: Throwable) {
          finalStatus = MessageStatus.ERROR
          isThinkingActive = false
          errorMessage = "Generation stopped unexpectedly. Retry or switch to Cool profile in Settings."
          errorRecovery = EngineRecoveryAction.RetryLoad
          if (answerBuffer.isEmpty()) answerBuffer.append(errorMessage)
        } finally {
          // Run final persistence & state reset in NonCancellable so stopping never drops
          // partial replies or leaves isGenerating/isStopping stuck.
          withContext(NonCancellable) {
            val finalized =
              placeholder.copy(
                content =
                  answerBuffer.toString().ifBlank {
                    if (finalStatus == MessageStatus.STOPPED) "(Stopped before any output was produced)" else ""
                  },
                status = finalStatus.name,
                contextNote = contextNote,
                tokensPerSecond = measuredTokensPerSecond,
                thinkingContent = null,
                thinkingDurationMs = if (showTimer) thinkDurationMs else null,
                isThinkingActive = false,
              )
            val persisted = historyWithPrompt + finalized
            container.repository.saveMessages(conversation.id, persisted)
            val updatedList = container.repository.listConversations()
            val refreshedActive = updatedList.firstOrNull { it.id == conversation.id } ?: conversation

            val loaded = container.acruXEngine.isLoaded.value
            val info = container.acruXEngine.loadedInfo.value
            val isLatestJob = generationJob === thisJob
            if (isLatestJob) {
              if (errorMessage != null) {
                updateModelState { it.copy(engineState = EngineState.Error(errorMessage, errorRecovery)) }
              } else {
                syncLoadedState(loaded, info?.activeContextSize, info?.threadsUsed)
              }
            }

            _state.update { st ->
              val stillViewingSame = st.activeConversation?.id == conversation.id
              st.copy(
                activeMessages = if (stillViewingSame) persisted else st.activeMessages,
                activeConversation = if (stillViewingSame) refreshedActive else st.activeConversation,
                conversations = updatedList,
                isGenerating = if (isLatestJob) false else st.isGenerating,
                isStopping = if (isLatestJob) false else st.isStopping,
                isModelLoaded = loaded,
              )
            }
          }
        }
      }
    generationJob = thisJob
  }

  // endregion

  // region Documents

  fun importDocument(uri: Uri, attachToActiveChat: Boolean = false) {
    if (_state.value.isImportingDocument) return
    viewModelScope.launch {
      _state.update { it.copy(isImportingDocument = true) }
      when (val result = container.documentService.importFromUri(uri)) {
        is DocumentImportResult.Success -> {
          container.repository.saveDocument(result.document, result.chunks)
          val docs = container.repository.listDocuments()
          var updatedActive = _state.value.activeConversation
          var updatedConvs = _state.value.conversations
          var updatedDraftDocs = _state.value.pendingDraftDocIds
          if (attachToActiveChat) {
            if (updatedActive != null && !updatedActive.attachedDocIds.contains(result.document.id)) {
              updatedActive = updatedActive.copy(attachedDocIds = updatedActive.attachedDocIds + result.document.id)
              container.repository.updateConversation(updatedActive)
              updatedConvs = container.repository.listConversations()
            } else if (updatedActive == null && !updatedDraftDocs.contains(result.document.id)) {
              updatedDraftDocs = updatedDraftDocs + result.document.id
            }
          }
          _state.update {
            it.copy(
              isImportingDocument = false,
              documents = docs,
              activeConversation = updatedActive,
              pendingDraftDocIds = updatedDraftDocs,
              conversations = updatedConvs,
              snackbarMessage =
                if (attachToActiveChat) "Attached ${result.document.displayName} (${result.document.chunkCount} chunks)."
                else "Imported ${result.document.displayName} (${result.document.chunkCount} chunks).",
            )
          }
        }
        is DocumentImportResult.Failure -> {
          _state.update {
            it.copy(
              isImportingDocument = false,
              snackbarMessage = result.message,
            )
          }
        }
      }
    }
  }

  fun openDocumentDetail(documentId: String) {
    viewModelScope.launch {
      val chunks = container.repository.loadDocumentChunks(documentId)
      _state.update { it.copy(activeDocumentId = documentId, selectedDocumentChunks = chunks) }
    }
  }

  fun deleteDocument(documentId: String) {
    viewModelScope.launch {
      container.repository.deleteDocument(documentId)
      val docs = container.repository.listDocuments()
      _state.update {
        it.copy(
          documents = docs,
          activeDocumentId = if (it.activeDocumentId == documentId) null else it.activeDocumentId,
          selectedDocumentChunks =
            if (it.activeDocumentId == documentId) emptyList() else it.selectedDocumentChunks,
          snackbarMessage = "Document removed from local storage.",
        )
      }
    }
  }

  fun clearAllDocuments() {
    viewModelScope.launch {
      container.repository.clearAllDocuments()
      _state.update {
        it.copy(
          documents = emptyList(),
          activeDocumentId = null,
          selectedDocumentChunks = emptyList(),
          snackbarMessage = "All imported documents deleted.",
        )
      }
    }
  }

  // endregion

  companion object {
    /** Avoid quiet startup warm-up when free device RAM is critically low. */
    private const val MIN_AUTOLOAD_FREE_RAM_BYTES = 2_600_000_000L
  }

  class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(AurenViewModel::class.java))
      return AurenViewModel(container) as T
    }
  }
}
