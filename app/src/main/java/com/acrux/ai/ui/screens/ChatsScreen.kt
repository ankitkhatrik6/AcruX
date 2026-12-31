package com.acrux.ai.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.acrux.ai.R
import com.acrux.ai.data.model.ConversationSummary
import com.acrux.ai.ui.components.ConfirmActionDialog
import com.acrux.ai.ui.components.EmptyStatePanel
import com.acrux.ai.ui.theme.AurenThemeTokens
import kotlinx.coroutines.launch

@Composable
fun ChatsScreen(
  conversations: List<ConversationSummary>,
  onNewChat: () -> Unit,
  onOpenConversation: (String) -> Unit,
  onTogglePin: (String) -> Unit,
  onRenameConversation: (String, String) -> Unit,
  onDeleteConversation: (String) -> Unit,
  onClearAll: () -> Unit,
  onExportText: suspend (conversationId: String, asMarkdown: Boolean) -> String,
  onNotify: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val tokens = AurenThemeTokens.colors

  var localQuery by remember { mutableStateOf("") }
  var renameTarget by remember { mutableStateOf<ConversationSummary?>(null) }
  var renameValue by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<ConversationSummary?>(null) }
  var confirmClearAll by remember { mutableStateOf(false) }
  var pendingExport by remember { mutableStateOf<Pair<ConversationSummary, Boolean>?>(null) }

  val filtered =
    remember(conversations, localQuery) {
      val q = localQuery.trim()
      if (q.isEmpty()) conversations
      else {
        conversations.filter {
          it.title.contains(q, ignoreCase = true) || it.preview.contains(q, ignoreCase = true)
        }
      }
    }

  val exportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
      val req = pendingExport
      pendingExport = null
      if (uri != null && req != null) {
        scope.launch {
          runCatching {
            val content = onExportText(req.first.id, req.second)
            context.contentResolver.openOutputStream(uri)?.use { out ->
              out.write(content.toByteArray(Charsets.UTF_8))
            }
          }.onSuccess {
            onNotify("Exported ${req.first.title}.")
          }.onFailure {
            onNotify("Could not export conversation.")
          }
        }
      }
    }

  Box(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).padding(horizontal = 20.dp),
    ) {
      Spacer(Modifier.height(10.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Chats",
          style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onBackground,
        )
        Row {
          if (conversations.isNotEmpty()) {
            IconButton(
              onClick = { confirmClearAll = true },
              modifier = Modifier.testTag("chats_clear_all_button"),
            ) {
              Icon(
                painter = painterResource(R.drawable.ic_delete_outline),
                contentDescription = "Clear all conversations",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          IconButton(
            onClick = onNewChat,
            modifier = Modifier.testTag("chats_new_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Add,
              contentDescription = "New chat",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = tokens.mutedText, modifier = Modifier.size(18.dp))
        BasicTextField(
          value = localQuery,
          onValueChange = { localQuery = it },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
          cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
          modifier = Modifier.weight(1f).testTag("chats_search_input"),
          decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
              if (localQuery.isEmpty()) {
                Text("Search titles and previews", style = MaterialTheme.typography.bodyMedium, color = tokens.mutedText)
              }
              inner()
            }
          },
        )
        if (localQuery.isNotEmpty()) {
          IconButton(onClick = { localQuery = "" }) {
            Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = tokens.mutedText, modifier = Modifier.size(16.dp))
          }
        }
      }
      HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)

      if (filtered.isEmpty()) {
        EmptyStatePanel(
          iconRes = R.drawable.ic_chat_outlined,
          title = if (localQuery.isBlank()) "No saved conversations" else "No matching chats",
          body =
            if (localQuery.isBlank()) "Sent conversations appear here and stay available offline."
            else "Try a different keyword.",
          actionLabel = if (localQuery.isBlank()) "Start a chat" else null,
          onAction = if (localQuery.isBlank()) onNewChat else null,
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 108.dp),
        ) {
          items(filtered, key = { it.id }) { summary ->
            var menuExpanded by remember { mutableStateOf(false) }
            ConversationSummaryRow(
              summary = summary,
              onClick = { onOpenConversation(summary.id) },
              trailingContent = {
                Box {
                  IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                      imageVector = Icons.Outlined.MoreVert,
                      contentDescription = "Conversation options",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(19.dp),
                    )
                  }
                  DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = tokens.dockSurface,
                    border = BorderStroke(1.dp, tokens.border),
                  ) {
                    DropdownMenuItem(
                      text = { Text(if (summary.isPinned) "Unpin" else "Pin chat") },
                      onClick = {
                        menuExpanded = false
                        onTogglePin(summary.id)
                      },
                    )
                    DropdownMenuItem(
                      text = { Text("Rename") },
                      onClick = {
                        menuExpanded = false
                        renameValue = summary.title
                        renameTarget = summary
                      },
                    )
                    DropdownMenuItem(
                      text = { Text("Export Markdown") },
                      onClick = {
                        menuExpanded = false
                        pendingExport = summary to true
                        exportLauncher.launch("${sanitizeFileName(summary.title)}.md")
                      },
                    )
                    DropdownMenuItem(
                      text = { Text("Export TXT") },
                      onClick = {
                        menuExpanded = false
                        pendingExport = summary to false
                        exportLauncher.launch("${sanitizeFileName(summary.title)}.txt")
                      },
                    )
                    DropdownMenuItem(
                      text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                      onClick = {
                        menuExpanded = false
                        deleteTarget = summary
                      },
                    )
                  }
                }
              },
            )
          }
        }
      }
    }
  }

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      containerColor = tokens.dockSurface,
      title = { Text("Rename conversation") },
      text = {
        OutlinedTextField(
          value = renameValue,
          onValueChange = { renameValue = it },
          singleLine = true,
          label = { Text("Title") },
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onRenameConversation(target.id, renameValue)
            renameTarget = null
          }
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
      },
    )
  }

  deleteTarget?.let { target ->
    ConfirmActionDialog(
      title = "Delete conversation?",
      message = "\"${target.title}\" will be permanently removed.",
      confirmLabel = "Delete",
      isDestructive = true,
      onConfirm = {
        onDeleteConversation(target.id)
        deleteTarget = null
      },
      onDismiss = { deleteTarget = null },
    )
  }

  if (confirmClearAll) {
    ConfirmActionDialog(
      title = "Clear all conversations?",
      message = "Every saved conversation on this device will be permanently deleted.",
      confirmLabel = "Clear all",
      isDestructive = true,
      onConfirm = {
        onClearAll()
        confirmClearAll = false
      },
      onDismiss = { confirmClearAll = false },
    )
  }
}

private fun sanitizeFileName(raw: String): String =
  raw.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "acrux_chat" }.take(40)
