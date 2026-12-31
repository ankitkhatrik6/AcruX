package com.acrux.ai.data.storage

import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Crash-safe atomic file writer and reader for app-private JSON/JSONL persistence.
 * Writes always go to a sibling temp file, fsync to storage, and atomically rename into place.
 * Corrupted files are quarantined rather than silently crashing the app.
 */
class AtomicFileStore(val rootDir: File) {

  init {
    rootDir.mkdirs()
  }

  fun writeTextAtomic(relativePath: String, content: String) {
    val target = resolveSafe(relativePath)
    target.parentFile?.mkdirs()
    val tmp = File(target.parentFile, ".${target.name}.${System.nanoTime()}.tmp")
    try {
      FileOutputStream(tmp).use { out ->
        out.write(content.toByteArray(StandardCharsets.UTF_8))
        out.flush()
        out.fd.sync()
      }
      moveAtomic(tmp, target)
    } catch (e: Exception) {
      tmp.delete()
      throw e
    }
  }

  fun readTextOrNull(relativePath: String): String? {
    val target = resolveSafe(relativePath)
    if (!target.exists() || !target.isFile) return null
    return target.readText(StandardCharsets.UTF_8)
  }

  fun exists(relativePath: String): Boolean = resolveSafe(relativePath).exists()

  fun delete(relativePath: String): Boolean {
    val target = resolveSafe(relativePath)
    return if (target.exists()) target.deleteRecursively() else false
  }

  fun quarantineCorrupt(relativePath: String): File? {
    val target = resolveSafe(relativePath)
    if (!target.exists()) return null
    val quarantineDir = File(rootDir, "quarantine").apply { mkdirs() }
    val dest = File(quarantineDir, "${target.name}.${System.currentTimeMillis()}.corrupt")
    return if (target.renameTo(dest)) dest else null
  }

  fun resolveSafe(relativePath: String): File {
    require(!relativePath.contains("..")) { "Invalid relative path" }
    val normalized = relativePath.trimStart('/')
    val resolved = File(rootDir, normalized).canonicalFile
    val rootCanonical = rootDir.canonicalFile
    require(resolved.path == rootCanonical.path || resolved.path.startsWith(rootCanonical.path + File.separator)) {
      "Path escapes app storage root"
    }
    return resolved
  }

  private fun moveAtomic(source: File, target: File) {
    try {
      Files.move(
        source.toPath(),
        target.toPath(),
        StandardCopyOption.REPLACE_EXISTING,
        StandardCopyOption.ATOMIC_MOVE,
      )
    } catch (_: Exception) {
      Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
  }
}
