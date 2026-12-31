package com.acrux.ai.data.storage

import com.acrux.ai.data.model.AppSettings
import com.acrux.ai.data.model.AssistantMode
import com.acrux.ai.data.model.ChatMessageRecord
import com.acrux.ai.data.model.ConversationIndex
import com.acrux.ai.data.model.ConversationSummary
import com.acrux.ai.data.model.DocumentChunk
import com.acrux.ai.data.model.DocumentChunkStore
import com.acrux.ai.data.model.DocumentIndex
import com.acrux.ai.data.model.ImportedDocument
import com.acrux.ai.data.model.MessageRole
import com.acrux.ai.data.model.MessageStatus
import com.acrux.ai.data.model.ModelRecord
import com.acrux.ai.data.model.ModelSlot
import com.squareup.moshi.Moshi
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class AurenRepository(
  private val store: AtomicFileStore,
  moshi: Moshi = Moshi.Builder().build(),
) {
  private val settingsAdapter = moshi.adapter(AppSettings::class.java).indent("  ")
  private val indexAdapter = moshi.adapter(ConversationIndex::class.java).indent("  ")
  private val messageAdapter = moshi.adapter(ChatMessageRecord::class.java)
  private val modelRecordAdapter = moshi.adapter(ModelRecord::class.java).indent("  ")
  private val docIndexAdapter = moshi.adapter(DocumentIndex::class.java).indent("  ")
  private val docChunksAdapter = moshi.adapter(DocumentChunkStore::class.java)

  private val mutex = Mutex()

  var lastRecoveryNotice: String? = null
    private set

  fun consumeRecoveryNotice(): String? {
    val note = lastRecoveryNotice
    lastRecoveryNotice = null
    return note
  }

  // region Settings

  suspend fun loadSettings(): AppSettings =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val raw = store.readTextOrNull(SETTINGS_PATH) ?: return@withLock AppSettings()
        try {
          settingsAdapter.fromJson(raw) ?: AppSettings()
        } catch (_: Exception) {
          store.quarantineCorrupt(SETTINGS_PATH)
          lastRecoveryNotice = "Settings file was corrupted and reset safely."
          AppSettings()
        }
      }
    }

  suspend fun saveSettings(settings: AppSettings) =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        store.writeTextAtomic(SETTINGS_PATH, settingsAdapter.toJson(settings))
      }
    }

  // endregion

  // region Model Metadata (single unified Qwen2.5-Coder-3B-Instruct model)

  suspend fun loadModelRecord(): ModelRecord? =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        store.delete(LEGACY_MODEL_META_CODER_PATH)
        val raw = store.readTextOrNull(MODEL_META_PATH) ?: return@withLock null
        try {
          val record = modelRecordAdapter.fromJson(raw)
          if (record != null && record.filename != com.acrux.ai.data.model.ModelDescriptor.FILENAME) {
            // Obsolete model metadata from earlier versions; drop cleanly so user installs 3B model
            store.delete(MODEL_META_PATH)
            null
          } else {
            record
          }
        } catch (_: Exception) {
          store.quarantineCorrupt(MODEL_META_PATH)
          null
        }
      }
    }

  suspend fun saveModelRecord(record: ModelRecord?) =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        if (record == null) {
          store.delete(MODEL_META_PATH)
        } else {
          store.writeTextAtomic(MODEL_META_PATH, modelRecordAdapter.toJson(record))
        }
      }
    }

  // endregion

  // region Conversations

  suspend fun listConversations(): List<ConversationSummary> =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        readConversationIndexLocked().conversations
          .sortedWith(compareByDescending<ConversationSummary> { it.isPinned }.thenByDescending { it.updatedAtMs })
      }
    }

  suspend fun listBySlot(slot: ModelSlot): List<ConversationSummary> =
    listConversations().filter { it.resolvedModelSlot() == slot }

  suspend fun createConversation(
    mode: AssistantMode = AssistantMode.GENERAL,
    slot: ModelSlot = ModelSlot.PRIMARY,
    initialTitle: String = "New conversation",
    attachedDocIds: List<String> = emptyList(),
  ): ConversationSummary =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val now = System.currentTimeMillis()
        val summary =
          ConversationSummary(
            id = UUID.randomUUID().toString(),
            title = initialTitle.trim().ifEmpty { "New conversation" },
            mode = mode.name,
            createdAtMs = now,
            updatedAtMs = now,
            attachedDocIds = attachedDocIds,
            messageCount = 0,
            preview = "",
            isPinned = false,
            modelSlot = slot.name,
          )
        val current = readConversationIndexLocked()
        writeConversationIndexLocked(current.copy(conversations = listOf(summary) + current.conversations))
        store.writeTextAtomic(messagesPath(summary.id), "")
        summary
      }
    }

  suspend fun getConversation(id: String): ConversationSummary? =
    withContext(Dispatchers.IO) {
      mutex.withLock { readConversationIndexLocked().conversations.firstOrNull { it.id == id } }
    }

  suspend fun updateConversation(updated: ConversationSummary) =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val current = readConversationIndexLocked()
        val next = current.conversations.map { if (it.id == updated.id) updated else it }
        writeConversationIndexLocked(current.copy(conversations = next))
      }
    }

  suspend fun togglePinConversation(id: String): ConversationSummary? =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val current = readConversationIndexLocked()
        var toggled: ConversationSummary? = null
        val next =
          current.conversations.map {
            if (it.id == id) {
              it.copy(isPinned = !it.isPinned).also { updated -> toggled = updated }
            } else {
              it
            }
          }
        writeConversationIndexLocked(current.copy(conversations = next))
        toggled
      }
    }

  suspend fun renameConversation(id: String, newTitle: String) =
    withContext(Dispatchers.IO) {
      val trimmed = newTitle.trim().take(80)
      if (trimmed.isEmpty()) return@withContext
      mutex.withLock {
        val current = readConversationIndexLocked()
        val next =
          current.conversations.map {
            if (it.id == id) it.copy(title = trimmed, updatedAtMs = System.currentTimeMillis()) else it
          }
        writeConversationIndexLocked(current.copy(conversations = next))
      }
    }

  suspend fun deleteConversation(id: String) =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val current = readConversationIndexLocked()
        val next = current.conversations.filterNot { it.id == id }
        writeConversationIndexLocked(current.copy(conversations = next))
        store.delete(messagesPath(id))
      }
    }

  suspend fun clearAllConversations() =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        writeConversationIndexLocked(ConversationIndex())
        store.delete(CHATS_DIR)
        File(store.rootDir, CHATS_DIR).mkdirs()
        writeConversationIndexLocked(ConversationIndex())
      }
    }

  suspend fun pruneEmptyConversations(): Int =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val current = readConversationIndexLocked()
        val (empty, nonEmpty) = current.conversations.partition { it.messageCount <= 0 && it.preview.isBlank() }
        if (empty.isEmpty()) return@withLock 0
        empty.forEach { store.delete(messagesPath(it.id)) }
        writeConversationIndexLocked(current.copy(conversations = nonEmpty))
        empty.size
      }
    }

  suspend fun loadMessages(conversationId: String): List<ChatMessageRecord> =
    withContext(Dispatchers.IO) {
      mutex.withLock { readMessagesLocked(conversationId) }
    }

  suspend fun saveMessages(conversationId: String, messages: List<ChatMessageRecord>) =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val jsonl = buildString {
          messages.forEach { msg ->
            append(messageAdapter.toJson(msg))
            append('\n')
          }
        }
        store.writeTextAtomic(messagesPath(conversationId), jsonl)

        val current = readConversationIndexLocked()
        val lastContent =
          messages.lastOrNull { it.content.isNotBlank() }?.content?.replace('\n', ' ')?.trim()?.take(120) ?: ""
        val existing = current.conversations.firstOrNull { it.id == conversationId }
        if (existing != null) {
          val maybeAutoTitle =
            if (existing.title == "New conversation") {
              val firstUser =
                messages.firstOrNull { it.resolvedRole() == MessageRole.USER }?.content?.trim()
              if (!firstUser.isNullOrBlank()) deriveTitle(firstUser) else existing.title
            } else {
              existing.title
            }
          val updated =
            existing.copy(
              title = maybeAutoTitle,
              updatedAtMs = System.currentTimeMillis(),
              messageCount = messages.size,
              preview = lastContent,
            )
          writeConversationIndexLocked(
            current.copy(conversations = current.conversations.map { if (it.id == conversationId) updated else it })
          )
        }
      }
    }

  suspend fun searchConversations(query: String): List<ConversationSummary> =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim().lowercase()
      mutex.withLock {
        val all =
          readConversationIndexLocked().conversations
            .sortedWith(compareByDescending<ConversationSummary> { it.isPinned }.thenByDescending { it.updatedAtMs })
        if (trimmed.isEmpty()) return@withLock all
        all.filter { summary ->
          summary.title.lowercase().contains(trimmed) ||
            summary.preview.lowercase().contains(trimmed) ||
            readMessagesLocked(summary.id).any { it.content.lowercase().contains(trimmed) }
        }
      }
    }

  suspend fun formatConversationExport(conversationId: String, asMarkdown: Boolean): String =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val summary = readConversationIndexLocked().conversations.firstOrNull { it.id == conversationId }
        val messages = readMessagesLocked(conversationId)
        val title = summary?.title ?: "AcruX Conversation"
        val modeLabel = summary?.resolvedMode()?.label ?: "Chat"
        buildString {
          if (asMarkdown) {
            appendLine("# $title")
            appendLine()
            appendLine("_Exported locally from AcruX ($modeLabel)_")
            appendLine()
            messages.forEach { msg ->
              val speaker = if (msg.resolvedRole() == MessageRole.USER) "You" else "AcruX"
              appendLine("### $speaker")
              appendLine(msg.content)
              if (msg.resolvedStatus() == MessageStatus.STOPPED) {
                appendLine()
                appendLine("*(Generation stopped)*")
              }
              appendLine()
            }
          } else {
            appendLine(title)
            appendLine("Exported locally from AcruX ($modeLabel)")
            appendLine("=".repeat(48))
            appendLine()
            messages.forEach { msg ->
              val speaker = if (msg.resolvedRole() == MessageRole.USER) "YOU" else "ACRUX"
              appendLine("[$speaker]")
              appendLine(msg.content)
              if (msg.resolvedStatus() == MessageStatus.STOPPED) {
                appendLine("(Generation stopped)")
              }
              appendLine()
            }
          }
        }
      }
    }

  // endregion

  // region Documents

  suspend fun listDocuments(): List<ImportedDocument> =
    withContext(Dispatchers.IO) {
      mutex.withLock { readDocumentIndexLocked().documents.sortedByDescending { it.importedAtMs } }
    }

  suspend fun saveDocument(document: ImportedDocument, chunks: List<DocumentChunk>) =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val chunksStore = DocumentChunkStore(documentId = document.id, chunks = chunks)
        store.writeTextAtomic(documentChunksPath(document.id), docChunksAdapter.toJson(chunksStore))
        val current = readDocumentIndexLocked()
        val updated = listOf(document) + current.documents.filterNot { it.id == document.id }
        writeDocumentIndexLocked(current.copy(documents = updated))
      }
    }

  suspend fun loadDocumentChunks(documentId: String): List<DocumentChunk> =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val raw = store.readTextOrNull(documentChunksPath(documentId)) ?: return@withLock emptyList()
        try {
          docChunksAdapter.fromJson(raw)?.chunks ?: emptyList()
        } catch (_: Exception) {
          store.quarantineCorrupt(documentChunksPath(documentId))
          emptyList()
        }
      }
    }

  suspend fun deleteDocument(documentId: String) =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        val current = readDocumentIndexLocked()
        writeDocumentIndexLocked(current.copy(documents = current.documents.filterNot { it.id == documentId }))
        store.delete("$DOCS_DIR/$documentId")
      }
    }

  suspend fun clearAllDocuments() =
    withContext(Dispatchers.IO) {
      mutex.withLock {
        store.delete(DOCS_DIR)
        File(store.rootDir, DOCS_DIR).mkdirs()
        writeDocumentIndexLocked(DocumentIndex())
      }
    }

  // endregion

  private fun readConversationIndexLocked(): ConversationIndex {
    val raw = store.readTextOrNull(CHATS_INDEX_PATH) ?: return ConversationIndex()
    return try {
      indexAdapter.fromJson(raw) ?: ConversationIndex()
    } catch (_: Exception) {
      store.quarantineCorrupt(CHATS_INDEX_PATH)
      lastRecoveryNotice = "Conversation index was corrupted and recovered."
      ConversationIndex()
    }
  }

  private fun writeConversationIndexLocked(index: ConversationIndex) {
    store.writeTextAtomic(CHATS_INDEX_PATH, indexAdapter.toJson(index))
  }

  private fun readMessagesLocked(conversationId: String): List<ChatMessageRecord> {
    val raw = store.readTextOrNull(messagesPath(conversationId)) ?: return emptyList()
    val parsed = mutableListOf<ChatMessageRecord>()
    var corruptLines = 0
    raw.lineSequence().forEach { line ->
      val trimmed = line.trim()
      if (trimmed.isNotEmpty()) {
        try {
          messageAdapter.fromJson(trimmed)?.let(parsed::add)
        } catch (_: Exception) {
          corruptLines++
        }
      }
    }
    if (corruptLines > 0) {
      lastRecoveryNotice = "Recovered conversation after skipping $corruptLines unreadable line(s)."
    }
    return parsed
  }

  private fun readDocumentIndexLocked(): DocumentIndex {
    val raw = store.readTextOrNull(DOCS_INDEX_PATH) ?: return DocumentIndex()
    return try {
      docIndexAdapter.fromJson(raw) ?: DocumentIndex()
    } catch (_: Exception) {
      store.quarantineCorrupt(DOCS_INDEX_PATH)
      lastRecoveryNotice = "Document index was corrupted and reset safely."
      DocumentIndex()
    }
  }

  private fun writeDocumentIndexLocked(index: DocumentIndex) {
    store.writeTextAtomic(DOCS_INDEX_PATH, docIndexAdapter.toJson(index))
  }

  private fun messagesPath(conversationId: String): String = "$CHATS_DIR/$conversationId.jsonl"
  private fun documentChunksPath(documentId: String): String = "$DOCS_DIR/$documentId/chunks.json"

  private fun deriveTitle(firstPrompt: String): String {
    val clean = firstPrompt.replace(Regex("\\s+"), " ").trim()
    return if (clean.length <= 42) clean else clean.take(42).substringBeforeLast(' ').ifEmpty { clean.take(42) } + "…"
  }

  companion object {
    const val SETTINGS_PATH = "config.json"
    const val MODEL_META_PATH = "model_meta.json"
    const val LEGACY_MODEL_META_CODER_PATH = "model_meta_coder.json"
    const val CHATS_DIR = "chats"
    const val CHATS_INDEX_PATH = "chats/index.json"
    const val DOCS_DIR = "docs"
    const val DOCS_INDEX_PATH = "docs/index.json"
  }
}
