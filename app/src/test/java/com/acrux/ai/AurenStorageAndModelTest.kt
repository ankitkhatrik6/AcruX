package com.acrux.ai

import com.acrux.ai.data.model.ACRUX_IDENTITY_PROMPT
import com.acrux.ai.data.model.AppSettings
import com.acrux.ai.data.model.AssistantMode
import com.acrux.ai.data.model.ChatMessageRecord
import com.acrux.ai.data.model.MessageRole
import com.acrux.ai.data.model.MessageStatus
import com.acrux.ai.data.model.ModelDescriptor
import com.acrux.ai.data.model.ModelIntegrityVerifier
import com.acrux.ai.data.model.ModelRecord
import com.acrux.ai.data.model.ModelSlot
import com.acrux.ai.data.model.PerformanceProfile
import com.acrux.ai.data.model.ThemePreference
import com.acrux.ai.data.storage.AtomicFileStore
import com.acrux.ai.data.storage.AurenRepository
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AurenStorageAndModelTest {

  private lateinit var tempRoot: File
  private lateinit var store: AtomicFileStore
  private lateinit var repo: AurenRepository

  @Before
  fun setup() {
    tempRoot = Files.createTempDirectory("acrux-test-").toFile()
    store = AtomicFileStore(tempRoot)
    repo = AurenRepository(store)
  }

  @Test
  fun `pinned Qwen2_5-Coder-3B-Instruct descriptor uses immutable Hugging Face revision and exact LFS metadata`() {
    val d = ModelDescriptor.DEFAULT_QWEN2_5_CODER_3B
    assertEquals(ModelSlot.PRIMARY, d.slot)
    assertEquals("Qwen/Qwen2.5-Coder-3B-Instruct-GGUF", d.repository)
    assertEquals("f74adce6aa16316c625447af059dbebe4983757c", d.revision)
    assertEquals("qwen2.5-coder-3b-instruct-q4_k_m.gguf", d.filename)
    assertEquals(2_104_932_800L, d.expectedBytes)
    assertEquals("724fb256bec1ff062b2f65e4569e871ad2e95ab2a3989723d1769c54294730b7", d.sha256)
    assertEquals("Qwen Research License", d.license)
    assertTrue(d.downloadUrl.contains("/resolve/f74adce6aa16316c625447af059dbebe4983757c/"))
    assertFalse(d.downloadUrl.contains("/resolve/main/"))
    assertEquals(1, ModelDescriptor.ALL_MODELS.size)
  }

  @Test
  fun `identity prompt grounds AcruX by Auren, Ankit Khatri KC, and Qwen2_5-Coder-3B-Instruct`() {
    assertTrue(ACRUX_IDENTITY_PROMPT.contains("AcruX by Auren"))
    assertTrue(ACRUX_IDENTITY_PROMPT.contains("Ankit Khatri KC"))
    assertTrue(ACRUX_IDENTITY_PROMPT.contains("Qwen2.5-Coder-3B-Instruct"))
    assertTrue(AssistantMode.GENERAL.systemInstruction.contains("AcruX by Auren"))
    assertTrue(AssistantMode.GENERAL.systemInstruction.contains("Qwen2.5-Coder-3B-Instruct"))
  }

  @Test
  fun `performance profiles balance thermal headroom and throughput`() {
    assertEquals(PerformanceProfile.BALANCED, AppSettings().resolvedProfile())
    assertTrue(PerformanceProfile.COOL.maxThreads < PerformanceProfile.BALANCED.maxThreads)
    assertTrue(PerformanceProfile.BALANCED.maxThreads <= PerformanceProfile.FAST.maxThreads)
    assertTrue(PerformanceProfile.COOL.batchSize < PerformanceProfile.BALANCED.batchSize)
    assertTrue(PerformanceProfile.BALANCED.batchSize < PerformanceProfile.FAST.batchSize)
    assertEquals(PerformanceProfile.FAST, PerformanceProfile.fromName("fast"))
    assertEquals(PerformanceProfile.BALANCED, PerformanceProfile.fromName("unknown"))
  }

  @Test
  fun `reasoning budget is zero so full token budget goes to final answer`() {
    val settings = AppSettings(thinkingModeEnabled = true, maxOutputTokens = 768)
    assertEquals(0, settings.cappedReasoningBudgetTokens(ModelSlot.PRIMARY))
  }

  @Test
  fun `sha256 verifier accepts exact match and rejects size or hash mismatch`() {
    val sample = File(tempRoot, "sample.gguf")
    val bytes = "AcruX-offline-integrity-check".toByteArray()
    sample.writeBytes(bytes)
    val expectedHex = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    assertTrue(ModelIntegrityVerifier.verify(sample, bytes.size.toLong(), expectedHex))
    assertFalse(ModelIntegrityVerifier.verify(sample, bytes.size.toLong() + 1L, expectedHex))
    assertFalse(ModelIntegrityVerifier.verify(sample, bytes.size.toLong(), "0".repeat(64)))
  }

  @Test(expected = IllegalArgumentException::class)
  fun `atomic file store rejects path traversal`() {
    store.writeTextAtomic("../escape.json", "{}")
  }

  @Test
  fun `settings persist atomically and recover from corrupt json`() = runTest {
    val custom =
      AppSettings(
        onboardingCompleted = true,
        themePreference = ThemePreference.LIGHT.name,
        performanceProfile = PerformanceProfile.COOL.name,
        contextSize = 1024,
        temperature = 0.45f,
      )
    repo.saveSettings(custom)
    assertEquals(custom, repo.loadSettings())

    File(tempRoot, AurenRepository.SETTINGS_PATH).writeText("{ broken json")
    val recovered = repo.loadSettings()
    assertEquals(AppSettings(), recovered)
    assertNotNull(repo.consumeRecoveryNotice())
    assertTrue(File(tempRoot, "quarantine").listFiles()?.isNotEmpty() == true)
  }

  @Test
  fun `legacy obsolete model metadata is cleaned up automatically`() = runTest {
    val d = ModelDescriptor.DEFAULT_QWEN2_5_CODER_3B
    val oldRecord =
      ModelRecord("Qwen3-1.7B", "Q4_K_M", "ggml-org/Qwen3-1.7B-GGUF", "old", "Qwen3-1.7B-Q4_K_M.gguf", 10L, "abc", "Apache 2.0", 1L, true)
    repo.saveModelRecord(oldRecord)
    store.writeTextAtomic(AurenRepository.LEGACY_MODEL_META_CODER_PATH, "{}")

    assertNull(repo.loadModelRecord())
    assertFalse(File(tempRoot, AurenRepository.LEGACY_MODEL_META_CODER_PATH).exists())

    val currentRec =
      ModelRecord(d.modelName, d.quantization, d.repository, d.revision, d.filename, d.expectedBytes, d.sha256, d.license, 2L, true)
    repo.saveModelRecord(currentRec)
    assertEquals(d.modelName, repo.loadModelRecord()?.modelName)
  }

  @Test
  fun `conversations pin, sort pinned first, and export markdown cleanly`() = runTest {
    val first = repo.createConversation(AssistantMode.GENERAL, ModelSlot.PRIMARY, "General chat")
    val second = repo.createConversation(AssistantMode.GENERAL, ModelSlot.PRIMARY, "Kotlin helper")
    val msgs =
      listOf(
        ChatMessageRecord("1", MessageRole.USER.name, "Explain Kotlin coroutines flow simply", 1000L),
        ChatMessageRecord("2", MessageRole.ASSISTANT.name, "A Flow emits values asynchronously.", 1001L, MessageStatus.COMPLETE.name, thinkingDurationMs = 1200L),
      )
    repo.saveMessages(second.id, msgs)

    repo.togglePinConversation(first.id)
    val list = repo.listConversations()
    assertEquals(first.id, list.first().id)
    assertTrue(list.first().isPinned)

    val loaded = repo.loadMessages(second.id)
    assertEquals(1200L, loaded[1].thinkingDurationMs)

    val md = repo.formatConversationExport(second.id, asMarkdown = true)
    assertTrue(md.contains("### You"))
    assertTrue(md.contains("### AcruX"))
  }

  @Test
  fun `corrupt JSONL line is skipped safely without losing valid messages`() = runTest {
    val conv = repo.createConversation(AssistantMode.GENERAL)
    val valid =
      """{"id":"m1","role":"USER","content":"Hello AcruX","timestampMs":10,"status":"COMPLETE"}"""
    File(tempRoot, "chats/${conv.id}.jsonl").writeText("$valid\n{corrupt_line}\n")

    val loaded = repo.loadMessages(conv.id)
    assertEquals(1, loaded.size)
    assertEquals("Hello AcruX", loaded.first().content)
    assertNotNull(repo.consumeRecoveryNotice())
  }

  @Test
  fun `pruneEmptyConversations removes zero-message entries and preserves active chats`() = runTest {
    val empty = repo.createConversation(AssistantMode.GENERAL, ModelSlot.PRIMARY, "Empty")
    val active = repo.createConversation(AssistantMode.GENERAL, ModelSlot.PRIMARY, "Real chat")
    repo.saveMessages(
      active.id,
      listOf(ChatMessageRecord("1", MessageRole.USER.name, "Hello", 10L)),
    )

    val pruned = repo.pruneEmptyConversations()
    assertEquals(1, pruned)
    val remaining = repo.listConversations()
    assertEquals(1, remaining.size)
    assertEquals(active.id, remaining.first().id)
    assertFalse(File(tempRoot, "chats/${empty.id}.jsonl").exists())
  }

  @Test
  fun `chooseSafeContextSize adapts smoothly under tight or low memory conditions for 3B model`() {
    val mb = 1024L * 1024L
    assertEquals(4096, com.acrux.ai.engine.LlamaAcruXEngine.chooseSafeContextSize(3_200L * mb, false, 4096))
    assertEquals(2048, com.acrux.ai.engine.LlamaAcruXEngine.chooseSafeContextSize(2_000L * mb, false, 4096))
    assertEquals(1024, com.acrux.ai.engine.LlamaAcruXEngine.chooseSafeContextSize(1_100L * mb, false, 4096))
    assertEquals(1024, com.acrux.ai.engine.LlamaAcruXEngine.chooseSafeContextSize(3_200L * mb, true, 4096))
    assertEquals(1024, com.acrux.ai.engine.LlamaAcruXEngine.chooseSafeContextSize(700L * mb, false, 1024))
  }
}
