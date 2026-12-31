package com.acrux.ai.data.model

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.StatFs
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

sealed class ModelDownloadResult {
  data class Installed(val file: File, val sha256: String, val sizeBytes: Long) : ModelDownloadResult()
  data class Paused(val bytesDownloaded: Long, val totalBytes: Long) : ModelDownloadResult()
  data class Failed(val message: String, val recovery: EngineRecoveryAction) : ModelDownloadResult()
}

data class StorageInfo(
  val availableBytes: Long,
  val totalBytes: Long,
  val requiredBytes: Long,
  val installedModelBytes: Long,
  val partialModelBytes: Long,
) {
  val hasEnoughSpace: Boolean
    get() = availableBytes + partialModelBytes >= requiredBytes
}

/**
 * Verifies exact byte length and SHA-256 digest of a GGUF file before installation.
 * Exposed separately for deterministic JVM unit testing.
 */
object ModelIntegrityVerifier {
  fun sha256Hex(file: File, onProgress: (Float) -> Unit = {}): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val total = file.length().coerceAtLeast(1L)
    var readTotal = 0L
    val buffer = ByteArray(1024 * 128)
    FileInputStream(file).use { input ->
      while (true) {
        val read = input.read(buffer)
        if (read <= 0) break
        digest.update(buffer, 0, read)
        readTotal += read
        onProgress((readTotal.toFloat() / total).coerceIn(0f, 1f))
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }

  fun verify(
    file: File,
    expectedBytes: Long,
    expectedSha256: String,
    onProgress: (Float) -> Unit = {},
  ): Boolean {
    if (!file.exists() || !file.isFile) return false
    if (file.length() != expectedBytes) return false
    val actual = sha256Hex(file, onProgress)
    return actual.equals(expectedSha256, ignoreCase = true)
  }
}

class ModelDownloadManager(
  private val context: Context,
  val descriptor: ModelDescriptor = ModelDescriptor.DEFAULT_QWEN2_5_CODER_3B,
) {
  val modelsDir: File = File(context.filesDir, "models").apply { mkdirs() }
  val installedModelFile: File = File(modelsDir, descriptor.filename)
  val partialModelFile: File = File(modelsDir, "${descriptor.filename}.part")

  private val client =
    OkHttpClient.Builder()
      .connectTimeout(25, TimeUnit.SECONDS)
      .readTimeout(45, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()

  private val pauseRequested = AtomicBoolean(false)

  /**
   * Deletes obsolete GGUF files from earlier AcruX versions (Qwen3-1.7B, Qwen2.5-Coder-1.5B)
   * so user storage is reclaimed automatically after upgrading to the unified 3B model.
   */
  fun cleanupLegacyModels(): Int {
    val allowed = setOf(descriptor.filename, "${descriptor.filename}.part")
    val files = modelsDir.listFiles() ?: return 0
    var removed = 0
    files.forEach { file ->
      if (file.isFile && file.name !in allowed && (file.name.endsWith(".gguf") || file.name.endsWith(".gguf.part"))) {
        if (file.delete()) removed++
      }
    }
    return removed
  }

  fun isModelFilePresent(): Boolean =
    installedModelFile.exists() && installedModelFile.length() == descriptor.expectedBytes

  fun hasPartialDownload(): Boolean =
    partialModelFile.exists() && partialModelFile.length() > 0L

  fun partialBytes(): Long = if (partialModelFile.exists()) partialModelFile.length() else 0L

  fun getStorageInfo(): StorageInfo {
    val stat = StatFs(context.filesDir.absolutePath)
    val safetyMargin = 350L * 1024L * 1024L
    return StorageInfo(
      availableBytes = stat.availableBytes,
      totalBytes = stat.totalBytes,
      requiredBytes = descriptor.expectedBytes + safetyMargin,
      installedModelBytes = if (installedModelFile.exists()) installedModelFile.length() else 0L,
      partialModelBytes = partialBytes(),
    )
  }

  fun isOnline(): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  fun requestPause() {
    pauseRequested.set(true)
  }

  fun cancelAndClearPartial() {
    pauseRequested.set(true)
    if (partialModelFile.exists()) partialModelFile.delete()
  }

  fun deleteInstalledModel(): Boolean {
    pauseRequested.set(true)
    partialModelFile.delete()
    return if (installedModelFile.exists()) installedModelFile.delete() else true
  }

  suspend fun downloadAndVerify(
    onDownloading: (bytes: Long, total: Long, bytesPerSecond: Long) -> Unit,
    onVerifying: (progress: Float) -> Unit,
    onInstalling: () -> Unit,
  ): ModelDownloadResult =
    withContext(Dispatchers.IO) {
      pauseRequested.set(false)
      if (!isOnline()) {
        return@withContext ModelDownloadResult.Failed(
          message = "You appear to be offline. Connect to download AcruX once; afterward it runs in airplane mode.",
          recovery = EngineRecoveryAction.RetryDownload,
        )
      }

      val storage = getStorageInfo()
      if (!storage.hasEnoughSpace) {
        return@withContext ModelDownloadResult.Failed(
          message = "Insufficient storage. Free at least ${formatBytes(storage.requiredBytes)} before installing AcruX.",
          recovery = EngineRecoveryAction.OpenModelManager,
        )
      }

      modelsDir.mkdirs()
      var existingBytes = if (partialModelFile.exists()) partialModelFile.length() else 0L
      if (existingBytes > descriptor.expectedBytes) {
        partialModelFile.delete()
        existingBytes = 0L
      }

      if (existingBytes < descriptor.expectedBytes) {
        try {
          val requestBuilder =
            Request.Builder()
              .url(descriptor.downloadUrl)
              .header("Accept-Encoding", "identity")
          if (existingBytes > 0L) {
            requestBuilder.header("Range", "bytes=$existingBytes-")
          }

          val call = client.newCall(requestBuilder.build())
          call.execute().use { response ->
            val supportsResume = response.code == 206
            if (!response.isSuccessful && response.code != 206) {
              if (response.code == 416) {
                partialModelFile.delete()
                return@withContext ModelDownloadResult.Failed(
                  message = "Previous partial download did not match the pinned model file. Please retry.",
                  recovery = EngineRecoveryAction.RetryDownload,
                )
              }
              return@withContext ModelDownloadResult.Failed(
                message = "Download server returned HTTP ${response.code}. Please try again.",
                recovery = EngineRecoveryAction.RetryDownload,
              )
            }

            val body = response.body ?: return@withContext ModelDownloadResult.Failed(
              message = "Empty response received while downloading the model.",
              recovery = EngineRecoveryAction.RetryDownload,
            )

            var downloaded = if (supportsResume) existingBytes else 0L
            val contentLen = body.contentLength()
            val expectedTotal =
              when {
                supportsResume && contentLen > 0L -> existingBytes + contentLen
                !supportsResume && contentLen > 0L -> contentLen
                else -> descriptor.expectedBytes
              }

            if (expectedTotal != descriptor.expectedBytes) {
              partialModelFile.delete()
              return@withContext ModelDownloadResult.Failed(
                message = "Remote model size ($expectedTotal bytes) does not match pinned ${descriptor.modelName} size.",
                recovery = EngineRecoveryAction.RetryDownload,
              )
            }

            val outStream =
              if (supportsResume && partialModelFile.exists()) {
                val raf = RandomAccessFile(partialModelFile, "rw")
                raf.seek(downloaded)
                raf.close()
                FileOutputStream(partialModelFile, true)
              } else {
                FileOutputStream(partialModelFile, false)
              }

            val buffer = ByteArray(1024 * 64)
            var lastTickMs = System.currentTimeMillis()
            var bytesSinceTick = 0L

            outStream.use { out ->
              body.byteStream().use { input ->
                while (true) {
                  if (pauseRequested.get()) {
                    out.flush()
                    out.fd.sync()
                    return@withContext ModelDownloadResult.Paused(downloaded, descriptor.expectedBytes)
                  }
                  val read = input.read(buffer)
                  if (read == -1) break
                  out.write(buffer, 0, read)
                  downloaded += read
                  bytesSinceTick += read
                  val now = System.currentTimeMillis()
                  val elapsed = now - lastTickMs
                  if (elapsed >= 250L) {
                    val speed = (bytesSinceTick * 1000L) / elapsed.coerceAtLeast(1L)
                    onDownloading(downloaded, descriptor.expectedBytes, speed)
                    lastTickMs = now
                    bytesSinceTick = 0L
                  }
                }
                out.flush()
                out.fd.sync()
              }
            }
            onDownloading(downloaded, descriptor.expectedBytes, 0L)
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (_: Exception) {
          return@withContext ModelDownloadResult.Failed(
            message = "Download interrupted. Your progress is saved—tap Resume to continue.",
            recovery = if (hasPartialDownload()) EngineRecoveryAction.ResumeDownload else EngineRecoveryAction.RetryDownload,
          )
        }
      }

      if (partialModelFile.length() != descriptor.expectedBytes) {
        partialModelFile.delete()
        return@withContext ModelDownloadResult.Failed(
          message = "Downloaded file size mismatch. Partial file removed; please retry.",
          recovery = EngineRecoveryAction.RetryDownload,
        )
      }

      onVerifying(0f)
      val valid =
        try {
          ModelIntegrityVerifier.verify(
            file = partialModelFile,
            expectedBytes = descriptor.expectedBytes,
            expectedSha256 = descriptor.sha256,
            onProgress = onVerifying,
          )
        } catch (_: Exception) {
          false
        }

      if (!valid) {
        partialModelFile.delete()
        return@withContext ModelDownloadResult.Failed(
          message = "SHA-256 verification failed. Corrupt file deleted; please retry the download.",
          recovery = EngineRecoveryAction.RetryDownload,
        )
      }

      onInstalling()
      if (installedModelFile.exists()) installedModelFile.delete()
      if (!partialModelFile.renameTo(installedModelFile)) {
        return@withContext ModelDownloadResult.Failed(
          message = "Could not finalize model installation inside private storage.",
          recovery = EngineRecoveryAction.RetryDownload,
        )
      }

      ModelDownloadResult.Installed(
        file = installedModelFile,
        sha256 = descriptor.sha256,
        sizeBytes = installedModelFile.length(),
      )
    }

  companion object {
    fun formatBytes(bytes: Long): String {
      if (bytes <= 0L) return "0 B"
      val gb = bytes / (1000.0 * 1000.0 * 1000.0)
      if (gb >= 1.0) return "%.2f GB".format(gb)
      val mb = bytes / (1000.0 * 1000.0)
      if (mb >= 1.0) return "%.1f MB".format(mb)
      val kb = bytes / 1000.0
      return "%.0f KB".format(kb)
    }
  }
}
