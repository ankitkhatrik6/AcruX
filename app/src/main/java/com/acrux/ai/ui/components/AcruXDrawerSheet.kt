package com.acrux.ai.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acrux.ai.R
import com.acrux.ai.data.model.ConversationSummary
import com.acrux.ai.ui.theme.AurenThemeTokens
import com.acrux.ai.ui.theme.JetBrainsMonoFontFamily
import com.acrux.ai.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.launch

/**
 * Pure monochrome editorial side drawer:
 * - Clean solid `+ New chat` action pill
 * - Unboxed hairline-ruled synchronous local search input (zero typing lag)
 * - Strictly two sections: Pinned & Chat history
 */
@Composable
fun AcruXDrawerSheet(
  conversations: List<ConversationSummary>,
  activeConversationId: String?,
  onNewChat: () -> Unit,
  onOpenConversation: (String) -> Unit,
  onTogglePin: (String) -> Unit,
  onRenameConversation: (String, String) -> Unit,
  onDeleteConversation: (String) -> Unit,
  onExportText: suspend (String, Boolean) -> String,
  onCloseDrawer: () -> Unit,
  onNotify: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val tokens = AurenThemeTokens.colors

  // Synchronous local Compose state prevents async disk-I/O races that split/duplicate IME characters
  var localQuery by remember { mutableStateOf("") }
  var renameTarget by remember { mutableStateOf<ConversationSummary?>(null) }
  var renameValue by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<ConversationSummary?>(null) }
  var pendingExport by remember { mutableStateOf<Pair<ConversationSummary, Boolean>?>(null) }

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
  val pinned = remember(filtered) { filtered.filter { it.isPinned } }
  val history = remember(filtered) { filtered.filterNot { it.isPinned } }

  ModalDrawerSheet(
    drawerContainerColor = tokens.surfaceElevated,
    drawerContentColor = MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.width(304.dp).fillMaxHeight(),
  ) {
    Column(
      modifier =
        Modifier.fillMaxHeight()
          .statusBarsPadding()
          .navigationBarsPadding(),
    ) {
      // Minimal monochrome header
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          AcruXEmblem(size = 20.dp, tint = MaterialTheme.colorScheme.onBackground)
          Text(
            text = "AcruX",
            style =
              MaterialTheme.typography.titleMedium.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
              ),
          )
        }
        IconButton(onClick = onCloseDrawer, modifier = Modifier.testTag("drawer_close_button")) {
          Icon(
            Icons.Outlined.Close,
            contentDescription = "Close menu",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
        }
      }

      // Clean solid monochrome + New chat pill
      Surface(
        onClick = {
          onCloseDrawer()
          onNewChat()
        },
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp)
            .testTag("drawer_new_chat_button"),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = "New chat",
            style =
              MaterialTheme.typography.titleSmall.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
              ),
            color = MaterialTheme.colorScheme.onPrimary,
          )
        }
      }

      Spacer(Modifier.height(10.dp))

      // Unboxed hairline search line (zero box border, synchronous IME state)
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          Icons.Outlined.Search,
          contentDescription = null,
          tint = tokens.mutedText,
          modifier = Modifier.size(17.dp),
        )
        BasicTextField(
          value = localQuery,
          onValueChange = { localQuery = it },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
          cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
          modifier = Modifier.weight(1f).padding(vertical = 13.dp).testTag("drawer_search_input"),
          decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
              if (localQuery.isEmpty()) {
                Text("Search history", style = MaterialTheme.typography.bodyMedium, color = tokens.mutedText)
              }
              inner()
            }
          },
        )
        if (localQuery.isNotEmpty()) {
          IconButton(
            onClick = { localQuery = "" },
            modifier = Modifier.testTag("drawer_search_clear_button"),
          ) {
            Icon(
              Icons.Outlined.Close,
              contentDescription = "Clear search",
              tint = tokens.mutedText,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }
      HorizontalDivider(color = tokens.border, thickness = 1.dp, modifier = Modifier.padding(horizontal = 20.dp))

      // Strictly two sections: Pinned & Chat history
      LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        item(key = "header_pinned") {
          DrawerSectionTitle("Pinned")
        }
        if (pinned.isEmpty()) {
          item(key = "empty_pinned") {
            Text(
              text = if (localQuery.isBlank()) "No pinned chats." else "No matching pins.",
              style = MaterialTheme.typography.bodySmall,
              color = tokens.mutedText,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            )
          }
        } else {
          items(pinned, key = { "pin_${it.id}" }) { summary ->
            DrawerChatRow(
              summary = summary,
              active = summary.id == activeConversationId,
              onClick = {
                onCloseDrawer()
                onOpenConversation(summary.id)
              },
              onTogglePin = { onTogglePin(summary.id) },
              onRename = {
                renameValue = summary.title
                renameTarget = summary
              },
              onExportMd = {
                pendingExport = summary to true
                exportLauncher.launch("${sanitizeDrawerFileName(summary.title)}.md")
              },
              onDelete = { deleteTarget = summary },
            )
          }
        }

        item(key = "spacer_history") {
          Spacer(Modifier.height(24.dp))
          DrawerSectionTitle("Chat history")
        }

        if (history.isEmpty()) {
          item(key = "empty_history") {
            Text(
              text = if (localQuery.isBlank()) "No conversations yet." else "No matching chats.",
              style = MaterialTheme.typography.bodySmall,
              color = tokens.mutedText,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            )
          }
        } else {
          items(history, key = { "hist_${it.id}" }) { summary ->
            DrawerChatRow(
              summary = summary,
              active = summary.id == activeConversationId,
              onClick = {
                onCloseDrawer()
                onOpenConversation(summary.id)
              },
              onTogglePin = { onTogglePin(summary.id) },
              onRename = {
                renameValue = summary.title
                renameTarget = summary
              },
              onExportMd = {
                pendingExport = summary to true
                exportLauncher.launch("${sanitizeDrawerFileName(summary.title)}.md")
              },
              onDelete = { deleteTarget = summary },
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
      title = { Text("Rename chat") },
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
}

@Composable
private fun DrawerSectionTitle(title: String) {
  Text(
    text = title.uppercase(),
    style =
      MaterialTheme.typography.labelSmall.copy(
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 10.sp,
        letterSpacing = 1.4.sp,
        fontWeight = FontWeight.Medium,
      ),
    color = AurenThemeTokens.colors.mutedText,
    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
  )
}

@Composable
private fun DrawerChatRow(
  summary: ConversationSummary,
  active: Boolean,
  onClick: () -> Unit,
  onTogglePin: () -> Unit,
  onRename: () -> Unit,
  onExportMd: () -> Unit,
  onDelete: () -> Unit,
) {
  val tokens = AurenThemeTokens.colors
  var menuOpen by remember { mutableStateOf(false) }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(8.dp),
    color = if (active) tokens.cardSurfaceStrong else Color.Transparent,
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clickable(onClick = onClick)
          .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (summary.isPinned) {
        Icon(
          painterResource(R.drawable.ic_pin_filled),
          contentDescription = "Pinned",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(13.dp),
        )
      }
      Text(
        text = summary.title,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Box {
        IconButton(onClick = { menuOpen = true }) {
          Icon(
            Icons.Outlined.MoreVert,
            contentDescription = "Chat options",
            tint = tokens.mutedText,
            modifier = Modifier.size(16.dp),
          )
        }
        DropdownMenu(
          expanded = menuOpen,
          onDismissRequest = { menuOpen = false },
          containerColor = tokens.dockSurface,
          border = BorderStroke(1.dp, tokens.border),
        ) {
          DropdownMenuItem(
            text = { Text(if (summary.isPinned) "Unpin" else "Pin chat") },
            onClick = {
              menuOpen = false
              onTogglePin()
            },
          )
          DropdownMenuItem(
            text = { Text("Rename") },
            onClick = {
              menuOpen = false
              onRename()
            },
          )
          DropdownMenuItem(
            text = { Text("Export Markdown") },
            onClick = {
              menuOpen = false
              onExportMd()
            },
          )
          DropdownMenuItem(
            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
            onClick = {
              menuOpen = false
              onDelete()
            },
          )
        }
      }
    }
  }
}

private fun sanitizeDrawerFileName(raw: String): String =
  raw.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "acrux_chat" }.take(40)
