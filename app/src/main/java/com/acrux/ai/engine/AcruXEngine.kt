package com.acrux.ai.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Process
import com.acrux.ai.data.model.AppSettings
import com.acrux.ai.data.model.ChatMessageRecord
import com.acrux.ai.data.model.EngineRecoveryAction
import com.acrux.ai.data.model.MessageRole
import com.acrux.ai.data.model.ModelDownloadManager
import com.acrux.ai.data.model.ModelRecord
import com.acrux.ai.data.model.ModelSlot
import com.acrux.ai.data.model.PerformanceProfile
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import net.ladenthin.llama.LlamaModel
import net.ladenthin.llama.args.FlashAttn
import net.ladenthin.llama.args.ModelFlag
import net.ladenthin.llama.args.ReasoningFormat
import net.ladenthin.llama.callback.LoadProgressCallback
import net.ladenthin.llama.kotlin.generateChatFlow
import net.ladenthin.llama.parameters.InferenceParameters
import net.ladenthin.llama.parameters.ModelParameters
import net.ladenthin.llama.value.ChatMessage

data class GenerationConfig(
  val contextSize: Int,
  val maxOutputTokens: Int,
  val temperature: Float,
  val topP: Float,
  val topK: Int,
  val repeatPenalty: Float,
  val profile: PerformanceProfile,
) {
  companion object {
    fun fromSettings(settings: AppSettings): GenerationConfig =
      GenerationConfig(
        contextSize = settings.contextSize,
        maxOutputTokens = settings.maxOutputTokens,
        temperature = settings.temperature,
        topP = settings.topP,
        topK = settings.topK,
        repeatPenalty = settings.repeatPenalty,
        profile = settings.resolvedProfile(),
      )
  }
}

data class LoadedModelInfo(
  val slot: ModelSlot = ModelSlot.PRIMARY,
  val architecture: String?,
  val modelName: String?,
  val trainContextSize: Int?,
  val parameterCount: Long?,
  val activeContextSize: Int,
  val threadsUsed: Int,
  val profile: PerformanceProfile = PerformanceProfile.BALANCED,
  val cpuAffinityMask: String? = null,
)

class EngineFailureException(
  override val message: String,
  val recoveryAction: EngineRecoveryAction = EngineRecoveryAction.None,
  cause: Throwable? = null,
) : Exception(message, cause)

interface AcruXEngine {
  val isLoaded: StateFlow<Boolean>
  val loadedInfo: StateFlow<LoadedModelInfo?>

  fun getTokenCounter(): Pair<TokenCounter, Boolean>

  suspend fun loadModel(
    contextSize: Int,
    profile: PerformanceProfile = PerformanceProfile.BALANCED,
    cpuThreadsOverride: Int = 0,
    onStatusChange: (String) -> Unit = {},
    onProgress: (Float) -> Unit = {},
  ): LoadedModelInfo

  suspend fun unloadModel()

  fun generate(
    systemPrompt: String,
    messages: List<ChatMessageRecord>,
    config: GenerationConfig,
  ): Flow<String>

  fun requestStop()

  fun availableRamBytes(): Long
}

/**
 * Production on-device single-model AcruX inference engine backed by `net.ladenthin:llama-android:6.0.0`
 * and `Qwen2.5-Coder-3B-Instruct (Q4_K_M)`.
 *
 * Tuned for smooth mobile responsiveness and lower thermal load using [PerformanceProfile]:
 * - [PerformanceProfile.COOL]: 2 big threads, batch 192 / ubatch 96, 1024 ctx cap.
 * - [PerformanceProfile.BALANCED] (default): up to 3 big threads, batch 256 / ubatch 128.
 * - [PerformanceProfile.FAST]: up to 4 big threads, batch 384 / ubatch 192.
 */
class LlamaAcruXEngine(
  private val context: Context,
  private val downloadManager: ModelDownloadManager,
  private val onModelMetaInspected: suspend (LoadedModelInfo) -> Unit = {},
) : AcruXEngine {

  private val singleThreadExecutor = Executors.newSingleThreadExecutor { runnable ->
    Thread({
      runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT) }
      runnable.run()
    }, "acrux-native-engine").apply { priority = Thread.NORM_PRIORITY + 1 }
  }
  private val engineDispatcher = singleThreadExecutor.asCoroutineDispatcher()

  @Volatile private var activeModel: LlamaModel? = null
  @Volatile private var loadedContextSize: Int = 0
  @Volatile private var loadedProfile: PerformanceProfile? = null
  @Volatile private var loadedThreadsOverride: Int = -1
  @Volatile private var activeThreads: Int = 3
  @Volatile private var activeCpuMask: String? = null

  private val stopFlag = AtomicBoolean(false)

  private val _isLoaded = MutableStateFlow(false)
  override val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

  private val _loadedInfo = MutableStateFlow<LoadedModelInfo?>(null)
  override val loadedInfo: StateFlow<LoadedModelInfo?> = _loadedInfo.asStateFlow()

  override fun getTokenCounter(): Pair<TokenCounter, Boolean> {
    val model = activeModel ?: return ConservativeTokenEstimator to false
    return TokenCounter { text ->
      try {
        if (text.isEmpty()) 0 else model.encode(text).size
      } catch (_: Throwable) {
        ConservativeTokenEstimator.countTokens(text)
      }
    } to true
  }

  override fun availableRamBytes(): Long {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
    val info = ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    return info.availMem
  }

  override suspend fun loadModel(
    contextSize: Int,
    profile: PerformanceProfile,
    cpuThreadsOverride: Int,
    onStatusChange: (String) -> Unit,
    onProgress: (Float) -> Unit,
  ): LoadedModelInfo =
    withContext(engineDispatcher) {
      if (!downloadManager.isModelFilePresent()) {
        throw EngineFailureException(
          message = "${downloadManager.descriptor.modelName} is not installed yet. Download it in Model Manager.",
          recoveryAction = EngineRecoveryAction.DownloadModel,
        )
      }

      val targetCtx =
        if (profile == PerformanceProfile.COOL) minOf(contextSize, profile.defaultContextSize)
        else contextSize

      val existing = activeModel
      if (
        existing != null &&
          loadedContextSize == targetCtx &&
          loadedProfile == profile &&
          loadedThreadsOverride == cpuThreadsOverride
      ) {
        return@withContext _loadedInfo.value
          ?: LoadedModelInfo(
            architecture = null,
            modelName = downloadManager.descriptor.modelName,
            trainContextSize = null,
            parameterCount = null,
            activeContextSize = targetCtx,
            threadsUsed = activeThreads,
            profile = profile,
            cpuAffinityMask = activeCpuMask,
          )
      }

      if (existing != null) {
        onStatusChange("Reloading ${downloadManager.descriptor.modelName}…")
        closeModelLocked()
        System.gc()
      } else {
        onStatusChange("Loading ${downloadManager.descriptor.modelName}…")
      }

      val cpuProfile = resolveCpuProfile(cpuThreadsOverride, profile)
      var memInfo = readMemoryInfo()
      if (memInfo.availMem in 1 until SOFT_RAM_BYTES || memInfo.lowMemory) {
        System.gc()
        runCatching { Thread.sleep(160L) }
        memInfo = readMemoryInfo()
      }

      if (memInfo.lowMemory && memInfo.availMem in 1 until CRITICAL_RAM_BYTES) {
        throw EngineFailureException(
          message = "Memory is critically low (${ModelDownloadManager.formatBytes(memInfo.availMem)} free). Close other apps and retry.",
          recoveryAction = EngineRecoveryAction.LowerContext,
        )
      }

      val initialCtx = chooseSafeContextSize(memInfo.availMem, memInfo.lowMemory, targetCtx)

      fun buildParams(ctx: Int): ModelParameters =
        ModelParameters()
          .setModel(downloadManager.installedModelFile.absolutePath)
          .setCtxSize(ctx)
          .setBatchSize(profile.batchSize)
          .setUbatchSize(profile.ubatchSize)
          .setThreads(cpuProfile.threads)
          .setThreadsBatch(cpuProfile.threads)
          .setPriority(if (profile == PerformanceProfile.FAST) 2 else 1)
          .setPriorityBatch(1)
          .setPoll(0)
          .setFlashAttn(FlashAttn.AUTO)
          .setGpuLayers(0)
          .setFlag(ModelFlag.LOG_DISABLE)
          .setOffline(true)
          .enableJinja()
          .setReasoningFormat(ReasoningFormat.NONE)
          .setReasoningBudget(0)
          .also { p ->
            if (cpuProfile.cpuMaskHex != null) {
              p.setCpuMask(cpuProfile.cpuMaskHex)
              p.setCpuMaskBatch(cpuProfile.cpuMaskHex)
            }
          }

      fun tryOpenModel(ctx: Int): LlamaModel =
        LlamaModel(
          buildParams(ctx),
          LoadProgressCallback { progress ->
            onProgress(progress.coerceIn(0f, 1f))
            true
          },
        )

      var effectiveCtx = initialCtx
      val model =
        try {
          tryOpenModel(effectiveCtx)
        } catch (firstError: Throwable) {
          val root = unwrapRootCause(firstError)
          val msg = "${firstError.message.orEmpty()} ${root.message.orEmpty()}"
          val isMemoryError =
            firstError is OutOfMemoryError ||
              root is OutOfMemoryError ||
              msg.contains("mem", ignoreCase = true) ||
              msg.contains("alloc", ignoreCase = true)
          if (isMemoryError && effectiveCtx > 1024) {
            onStatusChange("Retrying with 1024 context to fit available memory…")
            System.gc()
            runCatching { Thread.sleep(180L) }
            effectiveCtx = 1024
            try {
              tryOpenModel(effectiveCtx)
            } catch (retryError: Throwable) {
              val retryRoot = unwrapRootCause(retryError)
              val diag = sanitizeDiagnostic(retryRoot)
              throw EngineFailureException(
                message = "Not enough memory to load ${downloadManager.descriptor.modelName} ($diag). Close other apps and retry.",
                recoveryAction = EngineRecoveryAction.LowerContext,
                cause = retryError,
              )
            }
          } else {
            val diag = sanitizeDiagnostic(root)
            val (friendly, action) =
              when {
                root is UnsatisfiedLinkError || firstError is UnsatisfiedLinkError || firstError is LinkageError ->
                  "Native runtime failed to load on this device ($diag)." to EngineRecoveryAction.RetryLoad
                isMemoryError ->
                  "Not enough memory to load ${downloadManager.descriptor.modelName} ($diag). Close other apps and retry." to EngineRecoveryAction.LowerContext
                else ->
                  "Unable to initialize ${downloadManager.descriptor.modelName} ($diag). Retry or reinstall the model." to EngineRecoveryAction.RetryLoad
              }
            throw EngineFailureException(friendly, action, firstError)
          }
        }

      activeModel = model
      loadedContextSize = effectiveCtx
      loadedProfile = profile
      loadedThreadsOverride = cpuThreadsOverride
      activeThreads = cpuProfile.threads
      activeCpuMask = cpuProfile.cpuMaskHex
      _isLoaded.value = true

      val meta = runCatching { model.modelMeta }.getOrNull()
      val info =
        LoadedModelInfo(
          architecture = meta?.architecture,
          modelName = meta?.modelName ?: downloadManager.descriptor.modelName,
          trainContextSize = meta?.nCtxTrain,
          parameterCount = meta?.nParams,
          activeContextSize = effectiveCtx,
          threadsUsed = cpuProfile.threads,
          profile = profile,
          cpuAffinityMask = cpuProfile.cpuMaskHex,
        )
      _loadedInfo.value = info
      onModelMetaInspected(info)
      info
    }

  override suspend fun unloadModel() =
    withContext(engineDispatcher) {
      stopFlag.set(true)
      closeModelLocked()
    }

  override fun requestStop() {
    stopFlag.set(true)
  }

  override fun generate(
    systemPrompt: String,
    messages: List<ChatMessageRecord>,
    config: GenerationConfig,
  ): Flow<String> =
    flow {
      stopFlag.set(false)
      val model =
        activeModel
          ?: throw EngineFailureException(
            message = "AcruX is not loaded in memory yet.",
            recoveryAction = EngineRecoveryAction.RetryLoad,
          )

      val nativeMessages = buildList {
        add(ChatMessage(MessageRole.SYSTEM.wireRole, systemPrompt))
        messages.forEach { msg ->
          val role =
            when (msg.resolvedRole()) {
              MessageRole.SYSTEM -> MessageRole.SYSTEM.wireRole
              MessageRole.USER -> MessageRole.USER.wireRole
              MessageRole.ASSISTANT -> MessageRole.ASSISTANT.wireRole
            }
          add(ChatMessage(role, msg.content))
        }
      }

      val inferParams =
        InferenceParameters("")
          .withMessages(nativeMessages)
          .withNPredict(config.maxOutputTokens)
          .withTemperature(config.temperature)
          .withTopP(config.topP)
          .withTopK(config.topK)
          .withRepeatPenalty(config.repeatPenalty)
          .withCachePrompt(true)
          .withReasoningFormat(ReasoningFormat.NONE)
          .withReasoningBudgetTokens(0)

      try {
        model.generateChatFlow(inferParams).collect { output ->
          currentCoroutineContext().ensureActive()
          if (stopFlag.get()) {
            throw CancellationException("User stopped generation")
          }
          val text = output.text
          if (!text.isNullOrEmpty()) {
            emit(text)
          }
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (oom: OutOfMemoryError) {
        throw EngineFailureException(
          message = "Ran out of memory during generation. Switch to Cool profile or lower context size in Settings.",
          recoveryAction = EngineRecoveryAction.LowerContext,
          cause = oom,
        )
      } catch (t: Throwable) {
        throw EngineFailureException(
          message = "AcruX stopped unexpectedly while generating. Check free memory or retry your message.",
          recoveryAction = EngineRecoveryAction.RetryLoad,
          cause = t,
        )
      }
    }.flowOn(engineDispatcher)

  private fun closeModelLocked() {
    val existing = activeModel
    activeModel = null
    loadedContextSize = 0
    loadedProfile = null
    _isLoaded.value = false
    _loadedInfo.value = null
    runCatching { existing?.close() }
  }

  private data class CpuProfile(val threads: Int, val cpuMaskHex: String?)

  private fun resolveCpuProfile(overrideThreads: Int, profile: PerformanceProfile): CpuProfile {
    val totalCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
    if (overrideThreads > 0) {
      val clamped = overrideThreads.coerceIn(1, minOf(totalCores, 4))
      return CpuProfile(threads = clamped, cpuMaskHex = null)
    }

    val cap = minOf(profile.maxThreads, totalCores)
    val freqs =
      (0 until totalCores).mapNotNull { idx ->
        val raw =
          runCatching {
            File("/sys/devices/system/cpu/cpu$idx/cpufreq/cpuinfo_max_freq").readText().trim().toLongOrNull()
          }.getOrNull()
        raw?.let { idx to it }
      }

    if (freqs.size >= 4) {
      val maxFreq = freqs.maxOf { it.second }
      val fastCores =
        freqs.filter { it.second >= (maxFreq * 0.72).toLong() }
          .sortedByDescending { it.second }
          .take(cap)
      if (fastCores.size in 2..cap && fastCores.size < freqs.size) {
        var mask = 0L
        fastCores.forEach { (idx, _) -> if (idx < 63) mask = mask or (1L shl idx) }
        val hex = "0x" + java.lang.Long.toHexString(mask)
        return CpuProfile(threads = fastCores.size, cpuMaskHex = hex)
      }
    }

    return CpuProfile(threads = (totalCores / 2).coerceIn(2, cap), cpuMaskHex = null)
  }

  private fun unwrapRootCause(error: Throwable): Throwable {
    var current: Throwable = error
    var depth = 0
    while (current.cause != null && current.cause !== current && depth < 6) {
      current = current.cause!!
      depth++
    }
    return current
  }

  private fun sanitizeDiagnostic(error: Throwable): String {
    val type = error::class.simpleName ?: "Error"
    val raw = error.message.orEmpty()
      .replace(Regex("/(?:data|storage|sdcard|system|vendor)/\\S+"), "<file>")
      .replace(Regex("\\s+"), " ")
      .trim()
    return if (raw.isEmpty()) type else "$type: ${raw.take(110)}"
  }

  private fun readMemoryInfo(): ActivityManager.MemoryInfo {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val info = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(info)
    return info
  }

  companion object {
    const val CRITICAL_RAM_BYTES = 600L * 1024L * 1024L
    const val TIGHT_RAM_BYTES = 1_400L * 1024L * 1024L
    const val SOFT_RAM_BYTES = 1_800L * 1024L * 1024L
    const val COMFORTABLE_RAM_BYTES = 2_600L * 1024L * 1024L

    fun chooseSafeContextSize(
      availRamBytes: Long,
      isLowMemory: Boolean,
      requestedContext: Int,
    ): Int =
      when {
        isLowMemory || (availRamBytes in 1 until TIGHT_RAM_BYTES) -> minOf(requestedContext, 1024)
        availRamBytes in TIGHT_RAM_BYTES until COMFORTABLE_RAM_BYTES -> minOf(requestedContext, 2048)
        else -> requestedContext
      }
  }
}

fun ModelRecord.withLoadedInfo(info: LoadedModelInfo): ModelRecord =
  copy(
    modelArchitecture = info.architecture ?: modelArchitecture,
    trainContextSize = info.trainContextSize ?: trainContextSize,
    parameterCount = info.parameterCount ?: parameterCount,
  )
