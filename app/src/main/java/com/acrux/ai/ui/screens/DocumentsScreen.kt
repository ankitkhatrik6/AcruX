package com.acrux.ai.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acrux.ai.R
import com.acrux.ai.data.model.DocumentChunk
import com.acrux.ai.data.model.ImportedDocument
import com.acrux.ai.data.model.ModelDownloadManager
import com.acrux.ai.data.model.ModelSlot
import com.acrux.ai.ui.components.ConfirmActionDialog
import com.acrux.ai.ui.components.EmptyStatePanel
import com.acrux.ai.ui.theme.AurenThemeTokens
import com.acrux.ai.ui.theme.JetBrainsMonoFontFamily

@Composable
fun DocumentsScreen(
  documents: List<ImportedDocument>,
  selectedDocumentId: String?,
  selectedChunks: List<DocumentChunk>,
  isImporting: Boolean,
  onBack: () -> Unit,
  onImportUri: (android.net.Uri) -> Unit,
  onSelectDocument: (String) -> Unit,
  onDeleteDocument: (String) -> Unit,
  onAskAboutDocument: (docId: String) -> Unit,
) {
  BackHandler { onBack() }
  val tokens = AurenThemeTokens.colors
  var deleteTarget by remember { mutableStateOf<ImportedDocument?>(null) }

  val picker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onImportUri(uri)
    }

  val activeDoc = documents.firstOrNull { it.id == selectedDocumentId }

  Box(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().widthIn(max = 700.dp).navigationBarsPadding(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("docs_back_button")) {
          Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
        }
        Text(
          text = "Attachments",
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
          modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        TextButton(
          onClick = { picker.launch(arrayOf("text/plain", "text/markdown", "application/pdf")) },
          enabled = !isImporting,
          modifier = Modifier.testTag("docs_import_button"),
        ) {
          Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(17.dp))
          Text("Import")
        }
      }
      HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)

      if (isImporting) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
      }

      if (documents.isEmpty()) {
        EmptyStatePanel(
          iconRes = R.drawable.ic_description,
          title = "No attachments yet",
          body = "Import TXT or PDF files using Android's document picker. Everything stays private on your phone.",
          actionLabel = "Import TXT or PDF",
          onAction = { picker.launch(arrayOf("text/plain", "text/markdown", "application/pdf")) },
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        ) {
          items(documents, key = { it.id }) { doc ->
            val isPdf = doc.mimeType == "application/pdf"
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { onSelectDocument(doc.id) }
                  .padding(vertical = 14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  painter = painterResource(if (isPdf) R.drawable.ic_picture_as_pdf else R.drawable.ic_description),
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = doc.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = buildString {
                      append(ModelDownloadManager.formatBytes(doc.sizeBytes))
                      if (doc.pageCount != null) append(" · ${doc.pageCount} pages")
                      append(" · ${doc.chunkCount} chunks")
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = tokens.mutedText,
                  )
                }
                IconButton(onClick = { deleteTarget = doc }) {
                  Icon(
                    painterResource(R.drawable.ic_delete_outline),
                    contentDescription = "Delete document",
                    tint = tokens.mutedText,
                    modifier = Modifier.size(19.dp),
                  )
                }
              }

              doc.extractionWarning?.let { warning ->
                Text(warning, style = MaterialTheme.typography.labelSmall, color = tokens.warning)
              }

              Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                TextButton(onClick = { onAskAboutDocument(doc.id) }) {
                  Text("Ask in chat", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
              }
            }
            HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
          }

          if (activeDoc != null && selectedChunks.isNotEmpty()) {
            item {
              Spacer(Modifier.height(18.dp))
              Text(
                text = "Preview: ${activeDoc.displayName}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
              )
              Spacer(Modifier.height(10.dp))
            }
            items(selectedChunks.take(5), key = { "${activeDoc.id}_${it.index}" }) { chunk ->
              Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = "Chunk ${chunk.index + 1} of ${activeDoc.chunkCount}",
                  style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                  color = tokens.mutedText,
                )
                Text(
                  text = chunk.text.take(420) + if (chunk.text.length > 420) "..." else "",
                  style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
            }
          }
        }
      }
    }
  }

  deleteTarget?.let { doc ->
    ConfirmActionDialog(
      title = "Delete attachment?",
      message = "\"${doc.displayName}\" will be removed from private storage.",
      confirmLabel = "Delete",
      isDestructive = true,
      onConfirm = {
        onDeleteDocument(doc.id)
        deleteTarget = null
      },
      onDismiss = { deleteTarget = null },
    )
  }
}
