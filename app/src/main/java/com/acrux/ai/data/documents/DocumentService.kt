package com.acrux.ai.data.documents

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.acrux.ai.data.model.DocumentChunk
import com.acrux.ai.data.model.ImportedDocument
import com.acrux.ai.engine.ConservativeTokenEstimator
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class DocumentImportResult {
  data class Success(val document: ImportedDocument, val chunks: List<DocumentChunk>) : DocumentImportResult()
  data class Failure(val message: String) : DocumentImportResult()
}

/**
 * Splits extracted document text into paragraph-aware chunks with estimated token counts.
 * Extracted as an object so chunking behavior is deterministically unit-testable on JVM.
 */
object DocumentChunker {
  const val DEFAULT_MAX_CHUNK_CHARS = 1600
  const val MAX_TOTAL_CHARS = 180_000

  fun chunkText(text: String, maxChunkChars: Int = DEFAULT_MAX_CHUNK_CHARS): List<DocumentChunk> {
    val normalized = text.replace("\r\n", "\n").replace('\r', '\n').trim()
    if (normalized.isEmpty()) return emptyList()

    val paragraphs = normalized.split(Regex("\\n{2,}")).map { it.trim() }.filter { it.isNotEmpty() }
    val chunks = mutableListOf<DocumentChunk>()
    val current = StringBuilder()

    fun flush() {
      val content = current.toString().trim()
      if (content.isNotEmpty()) {
        chunks.add(
          DocumentChunk(
            index = chunks.size,
            text = content,
            charCount = content.length,
            estimatedTokens = ConservativeTokenEstimator.countTokens(content),
          )
        )
      }
      current.clear()
    }

    for (paragraph in paragraphs) {
      if (paragraph.length > maxChunkChars) {
        flush()
        var start = 0
        while (start < paragraph.length) {
          val end = (start + maxChunkChars).coerceAtMost(paragraph.length)
          val slice =
            if (end < paragraph.length) {
              val lastSpace = paragraph.lastIndexOf(' ', end)
              if (lastSpace > start + (maxChunkChars / 2)) lastSpace else end
            } else {
              end
            }
          val part = paragraph.substring(start, slice).trim()
          if (part.isNotEmpty()) {
            chunks.add(
              DocumentChunk(
                index = chunks.size,
                text = part,
                charCount = part.length,
                estimatedTokens = ConservativeTokenEstimator.countTokens(part),
              )
            )
          }
          start = if (slice <= start) end else slice
        }
      } else if (current.isEmpty()) {
        current.append(paragraph)
      } else if (current.length + 2 + paragraph.length <= maxChunkChars) {
        current.append("\n\n").append(paragraph)
      } else {
        flush()
        current.append(paragraph)
      }
    }
    flush()
    return chunks
  }
}

class DocumentService(private val context: Context) {

  private var pdfBoxInitialized = false

  private fun ensurePdfBox() {
    if (!pdfBoxInitialized) {
      PDFBoxResourceLoader.init(context.applicationContext)
      pdfBoxInitialized = true
    }
  }

  suspend fun importFromUri(uri: Uri): DocumentImportResult =
    withContext(Dispatchers.IO) {
      val resolver = context.contentResolver
      val displayName = resolveDisplayName(uri) ?: "Imported document"
      val mimeType = resolver.getType(uri) ?: inferMimeType(displayName)
      val lowerName = displayName.lowercase()

      val isPdf = mimeType == "application/pdf" || lowerName.endsWith(".pdf")
      val isTxt =
        mimeType.startsWith("text/") ||
          lowerName.endsWith(".txt") ||
          lowerName.endsWith(".md") ||
          lowerName.endsWith(".csv")

      if (!isPdf && !isTxt) {
        return@withContext DocumentImportResult.Failure(
          "Unsupported file type. Import a local TXT, Markdown, or PDF file."
        )
      }

      val docId = UUID.randomUUID().toString()
      val privateDir = File(context.filesDir, "docs/$docId").apply { mkdirs() }
      val tempSource = File(privateDir, if (isPdf) "source.pdf" else "source.txt")

      try {
        val copiedBytes =
          resolver.openInputStream(uri)?.use { input ->
            tempSource.outputStream().use { out ->
              input.copyTo(out)
            }
          } ?: return@withContext DocumentImportResult.Failure(
            "Permission denied or file could not be opened."
          )

        if (copiedBytes == 0L) {
          privateDir.deleteRecursively()
          return@withContext DocumentImportResult.Failure("The selected document is empty.")
        }

        if (copiedBytes > MAX_SOURCE_FILE_BYTES) {
          privateDir.deleteRecursively()
          return@withContext DocumentImportResult.Failure(
            "This file exceeds the 25 MB local import limit."
          )
        }

        val extracted: Pair<String, Int?> =
          if (isPdf) {
            extractPdfText(tempSource)
          } else {
            val txt =
              BufferedReader(InputStreamReader(tempSource.inputStream(), StandardCharsets.UTF_8)).use {
                it.readText()
              }
            txt to null
          }

        val rawText = extracted.first.trim()
        val pageCount = extracted.second

        if (rawText.isEmpty()) {
          privateDir.deleteRecursively()
          val msg =
            if (isPdf) {
              "No selectable text was found in this PDF. Scanned image PDFs require OCR, which is not included in this release."
            } else {
              "The selected text file does not contain any readable text."
            }
          return@withContext DocumentImportResult.Failure(msg)
        }

        val warning =
          if (rawText.length > DocumentChunker.MAX_TOTAL_CHARS) {
            "Document exceeded ${DocumentChunker.MAX_TOTAL_CHARS / 1000}k characters; only the first portion was indexed locally."
          } else {
            null
          }

        val boundedText = rawText.take(DocumentChunker.MAX_TOTAL_CHARS)
        val chunks = DocumentChunker.chunkText(boundedText)
        if (chunks.isEmpty()) {
          privateDir.deleteRecursively()
          return@withContext DocumentImportResult.Failure("No usable text chunks could be extracted.")
        }

        val doc =
          ImportedDocument(
            id = docId,
            displayName = displayName,
            mimeType = if (isPdf) "application/pdf" else "text/plain",
            sizeBytes = copiedBytes,
            charCount = boundedText.length,
            estimatedTokens = chunks.sumOf { it.estimatedTokens },
            pageCount = pageCount,
            chunkCount = chunks.size,
            importedAtMs = System.currentTimeMillis(),
            extractionWarning = warning,
          )
        DocumentImportResult.Success(doc, chunks)
      } catch (_: Exception) {
        privateDir.deleteRecursively()
        DocumentImportResult.Failure(
          if (isPdf) "Could not extract text from this PDF. It may be encrypted or corrupted."
          else "Could not read this text file. Ensure it uses UTF-8 encoding."
        )
      }
    }

  private fun extractPdfText(file: File): Pair<String, Int> {
    ensurePdfBox()
    PDDocument.load(file).use { pdf ->
      val pages = pdf.numberOfPages
      val stripper = PDFTextStripper().apply { sortByPosition = true }
      val text = stripper.getText(pdf) ?: ""
      return text to pages
    }
  }

  private fun resolveDisplayName(uri: Uri): String? {
    return runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
      }
    }.getOrNull()
  }

  private fun inferMimeType(name: String): String =
    when {
      name.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
      name.endsWith(".txt", ignoreCase = true) || name.endsWith(".md", ignoreCase = true) -> "text/plain"
      else -> "application/octet-stream"
    }

  companion object {
    const val MAX_SOURCE_FILE_BYTES = 25L * 1024L * 1024L
  }
}
