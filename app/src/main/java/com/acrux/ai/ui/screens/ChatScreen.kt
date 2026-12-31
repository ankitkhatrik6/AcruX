package com.acrux.ai.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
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
import com.acrux.ai.data.model.ChatMessageRecord
import com.acrux.ai.data.model.ContextBudgetResult
import com.acrux.ai.data.model.ConversationSummary
import com.acrux.ai.data.model.EngineState
import com.acrux.ai.data.model.ImportedDocument
import com.acrux.ai.data.model.MessageRole
import com.acrux.ai.data.model.MessageStatus
import com.acrux.ai.data.model.ModelDescriptor
import com.acrux.ai.ui.components.AcruXEmblem
import com.acrux.ai.ui.components.InlineErrorBanner
import com.acrux.ai.ui.components.MarkdownMessageContent
import com.acrux.ai.ui.theme.AurenThemeTokens
import com.acrux.ai.ui.theme.JetBrainsMonoFontFamily
import com.acrux.ai.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
  conversation: ConversationSummary?,
  messages: List<ChatMessageRecord>,
  documents: List<ImportedDocument>,
  engineState: EngineState,
  isGenerating: Boolean,
  isStopping: Boolean = false,
  isImportingDocument: Boolean,
  lastContextBudget: ContextBudgetResult?,
  bottomDockClearance: Boolean,
  pendingAttachedDocIds: List<String> = emptyList(),
  pendingComposerPrefill: String? = null,
  onConsumePrefill: () -> Unit = {},
  onOpenMenu: () -> Unit,
  onBack: () -> Unit,
  onNewChat: () -> Unit,
  onTogglePin: () -> Unit,
  onSend: (String) -> Unit,
  onStop: () -> Unit,
  onRegenerate: () -> Unit,
  onEditResend: (messageId: String, newText: String) -> Unit,
  onDeleteMessage: (String) -> Unit,
  onToggleAttachment: (String) -> Unit,
  onImportAndAttach: (Uri) -> Unit,
  onOpenDocuments: () -> Unit,
  onOpenModelManager: () -> Unit,
  onNotify: (String) -> Unit,
) {
  BackHandler { onBack() }

  val context = LocalContext.current
  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  val tokens = AurenThemeTokens.colors
  val imeVisible = WindowInsets.isImeVisible

  var draft by remember { mutableStateOf("") }
  var composerFocused by remember { mutableStateOf(false) }
  var showAttachSheet by remember { mutableStateOf(false) }
  var editingMessage by remember { mutableStateOf<ChatMessageRecord?>(null) }
  var editText by remember { mutableStateOf("") }

  LaunchedEffect(pendingComposerPrefill) {
    if (!pendingComposerPrefill.isNullOrBlank()) {
      draft = pendingComposerPrefill
      onConsumePrefill()
    }
  }

  // Sticky auto-scroll that yields smoothly when the user scrolls up
  var autoScrollPinned by remember { mutableStateOf(true) }

  LaunchedEffect(listState) {
    snapshotFlow {
      val info = listState.layoutInfo
      val total = info.totalItemsCount
      val lastVisibleItem = info.visibleItemsInfo.lastOrNull()
      val atBottom =
        total == 0 ||
          (lastVisibleItem != null &&
            lastVisibleItem.index >= total - 1 &&
            !listState.canScrollForward)
      listState.isScrollInProgress to atBottom
    }
      .distinctUntilChanged()
      .collect { (scrolling, atBottom) ->
        if (atBottom) autoScrollPinned = true
        else if (scrolling) autoScrollPinned = false
      }
  }

  val showScrollToBottom by remember {
    derivedStateOf { messages.isNotEmpty() && !autoScrollPinned && listState.canScrollForward }
  }

  val lastMsg = messages.lastOrNull()
  LaunchedEffect(
    messages.size,
    lastMsg?.content?.length,
    lastMsg?.isThinkingActive,
    autoScrollPinned,
  ) {
    if (messages.isNotEmpty() && autoScrollPinned) {
      val lastIndex = messages.lastIndex
      val lastHeight =
        listState.layoutInfo.visibleItemsInfo.lastOrNull { it.index == lastIndex }?.size ?: 0
      listState.scrollToItem(index = lastIndex, scrollOffset = maxOf(lastHeight, 20000))
    }
  }

  val inChatDocPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onImportAndAttach(uri)
    }

  val attachedIds = conversation?.attachedDocIds ?: pendingAttachedDocIds

  fun copyToClipboard(label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    onNotify("Copied to clipboard.")
  }

  Column(
    modifier =
      Modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding()
        .padding(bottom = if (bottomDockClearance && !imeVisible) 76.dp else 0.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Minimal monochrome top bar
    Row(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onOpenMenu, modifier = Modifier.testTag("chat_menu_button")) {
        Icon(
          painterResource(R.drawable.ic_menu),
          contentDescription = "Open menu",
          tint = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.size(21.dp),
        )
      }

      if (conversation != null) {
        Text(
          text = conversation.title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
        )
        IconButton(onClick = onTogglePin, modifier = Modifier.testTag("chat_pin_button")) {
          Icon(
            painterResource(if (conversation.isPinned) R.drawable.ic_pin_filled else R.drawable.ic_pin_outlined),
            contentDescription = if (conversation.isPinned) "Unpin chat" else "Pin chat",
            tint = if (conversation.isPinned) MaterialTheme.colorScheme.primary else tokens.mutedText,
            modifier = Modifier.size(18.dp),
          )
        }
      } else {
        Spacer(Modifier.weight(1f))
      }

      IconButton(onClick = onNewChat, modifier = Modifier.testTag("chat_new_button")) {
        Icon(
          Icons.Outlined.Add,
          contentDescription = "New conversation",
          tint = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.size(21.dp),
        )
      }
    }
    HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)

    // Inline model loading / install / error banner
    Column(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      when (engineState) {
        is EngineState.Loading -> {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = engineState.statusLabel ?: "Loading ${ModelDescriptor.DEFAULT_QWEN2_5_CODER_3B.modelName}…",
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinearProgressIndicator(
              progress = { engineState.progress.coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth().height(2.dp).clip(CircleShape),
              color = MaterialTheme.colorScheme.primary,
              trackColor = tokens.border,
            )
          }
        }
        is EngineState.ModelNotInstalled -> {
          Spacer(Modifier.height(4.dp))
          InlineErrorBanner(
            message = "${ModelDescriptor.DEFAULT_QWEN2_5_CODER_3B.modelName} is not installed yet.",
            actionLabel = "Install",
            onAction = onOpenModelManager,
          )
        }
        is EngineState.Error -> {
          Spacer(Modifier.height(4.dp))
          InlineErrorBanner(
            message = engineState.message,
            actionLabel = "Manage",
            onAction = onOpenModelManager,
          )
        }
        else -> Unit
      }
    }

    // Open editorial reading canvas
    Box(modifier = Modifier.weight(1f).widthIn(max = 720.dp).fillMaxWidth()) {
      if (messages.isEmpty()) {
        Column(
          modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          AcruXEmblem(size = 56.dp, tint = MaterialTheme.colorScheme.onBackground)
          Spacer(Modifier.height(16.dp))
          Text(
            text = "AcruX",
            style =
              MaterialTheme.typography.headlineMedium.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
              ),
            color = MaterialTheme.colorScheme.onBackground,
          )
          Spacer(Modifier.height(6.dp))
          Text(
            text = "Ask anything or paste code",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        LazyColumn(
          state = listState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
          verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
          itemsIndexed(messages, key = { _, msg -> msg.id }) { index, msg ->
            val isLastAssistant =
              index == messages.lastIndex && msg.resolvedRole() == MessageRole.ASSISTANT
            ChatMessageBubble(
              message = msg,
              isLastAssistant = isLastAssistant,
              isGenerating = isGenerating,
              onCopy = { copyToClipboard("AcruX response", msg.content) },
              onCopyCode = { code -> copyToClipboard("Code snippet", code) },
              onRegenerate = {
                autoScrollPinned = true
                onRegenerate()
              },
              onEdit = {
                editingMessage = msg
                editText = msg.content
              },
              onDelete = { onDeleteMessage(msg.id) },
            )
          }
        }
      }

      androidx.compose.animation.AnimatedVisibility(
        visible = showScrollToBottom,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
      ) {
        SmallFloatingActionButton(
          onClick = {
            autoScrollPinned = true
            scope.launch {
              if (messages.isNotEmpty()) {
                listState.animateScrollToItem(messages.lastIndex, scrollOffset = 20000)
              }
            }
          },
          shape = CircleShape,
          containerColor = tokens.dockSurface,
          contentColor = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.testTag("chat_scroll_bottom_button"),
        ) {
          Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Scroll to bottom")
        }
      }
    }

    // Bottom composer
    Column(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (attachedIds.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          attachedIds.forEach { id ->
            val doc = documents.firstOrNull { it.id == id }
            if (doc != null) {
              Surface(
                onClick = { onToggleAttachment(doc.id) },
                shape = CircleShape,
                color = tokens.cardSurfaceStrong,
              ) {
                Row(
                  modifier = Modifier.padding(start = 12.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    painter = painterResource(
                      if (doc.mimeType == "application/pdf") R.drawable.ic_picture_as_pdf
                      else R.drawable.ic_description
                    ),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = doc.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 160.dp),
                  )
                  Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Remove attachment",
                    tint = tokens.mutedText,
                    modifier = Modifier.size(13.dp),
                  )
                }
              }
            }
          }
        }
      }

      lastContextBudget?.summaryNoteOrNull()?.let { note ->
        Text(
          text = note,
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp),
          color = tokens.mutedText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 6.dp),
        )
      }

      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = tokens.cardSurface,
        border =
          BorderStroke(
            width = 1.dp,
            color =
              when {
                composerFocused -> MaterialTheme.colorScheme.primary
                draft.isNotBlank() -> tokens.userBubbleBorder
                else -> tokens.border
              },
          ),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
          verticalAlignment = Alignment.Bottom,
        ) {
          Box(contentAlignment = Alignment.Center) {
            IconButton(
              onClick = { showAttachSheet = true },
              modifier = Modifier.testTag("chat_attach_button"),
            ) {
              Icon(
                painter = painterResource(R.drawable.ic_attach_file),
                contentDescription = "Attach local document",
                tint =
                  if (attachedIds.isNotEmpty()) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
            }
            if (attachedIds.isNotEmpty()) {
              Box(
                modifier =
                  Modifier.align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
              )
            }
          }

          BasicTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp, max = 140.dp)
                .onFocusChanged { composerFocused = it.isFocused }
                .padding(horizontal = 4.dp, vertical = 12.dp)
                .testTag("chat_composer_input"),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onBackground),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            maxLines = 6,
            decorationBox = { innerTextField ->
              Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterStart,
              ) {
                if (draft.isEmpty()) {
                  Text(
                    text = "Message AcruX…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                innerTextField()
              }
            },
          )

          if (isGenerating) {
            IconButton(
              onClick = {
                if (!isStopping) {
                  onStop()
                }
              },
              enabled = !isStopping,
              modifier = Modifier.testTag("chat_stop_button"),
            ) {
              Surface(
                modifier = Modifier.size(34.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = if (isStopping) 0.45f else 1f),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    painter = painterResource(R.drawable.ic_stop),
                    contentDescription = if (isStopping) "Stopping generation" else "Stop generation",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(15.dp),
                  )
                }
              }
            }
          } else {
            val canSend = draft.isNotBlank()
            IconButton(
              onClick = {
                if (canSend) {
                  autoScrollPinned = true
                  val toSend = draft
                  draft = ""
                  onSend(toSend)
                }
              },
              enabled = canSend,
              modifier = Modifier.testTag("chat_send_button"),
            ) {
              Box(
                modifier =
                  Modifier.size(34.dp)
                    .clip(CircleShape)
                    .background(
                      if (canSend) MaterialTheme.colorScheme.primary
                      else tokens.cardSurfaceStrong
                    ),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Outlined.Send,
                  contentDescription = "Send message",
                  tint =
                    if (canSend) MaterialTheme.colorScheme.onPrimary
                    else tokens.mutedText,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }
      }
    }
  }

  // Opaque matte bottom sheet for local TXT/PDF attachments
  if (showAttachSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showAttachSheet = false },
      sheetState = sheetState,
      containerColor = tokens.dockSurface,
      scrimColor = Color.Black.copy(alpha = 0.65f),
      contentWindowInsets = { WindowInsets(0) },
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              "Attachments",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              "Private offline TXT or PDF extraction",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TextButton(
            onClick = {
              showAttachSheet = false
              onOpenDocuments()
            }
          ) {
            Text("Manage all", color = MaterialTheme.colorScheme.primary)
          }
        }

        Surface(
          onClick = {
            inChatDocPicker.launch(arrayOf("text/plain", "text/markdown", "application/pdf"))
          },
          enabled = !isImportingDocument,
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.fillMaxWidth().testTag("attach_import_button"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              Icons.Outlined.Add,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              if (isImportingDocument) "Extracting locally…" else "Import TXT or PDF",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onPrimary,
            )
          }
        }

        if (isImportingDocument) {
          LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(2.dp).clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = tokens.border,
          )
        }

        HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)

        if (documents.isEmpty()) {
          Text(
            "Imported files appear here so you can attach them to any chat. Excerpts are token-budgeted automatically.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp),
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            documents.take(6).forEach { doc ->
              val selected = attachedIds.contains(doc.id)
              val isPdf = doc.mimeType == "application/pdf"
              Surface(
                onClick = { onToggleAttachment(doc.id) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = if (selected) tokens.cardSurfaceStrong else Color.Transparent,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    painter = painterResource(
                      if (isPdf) R.drawable.ic_picture_as_pdf else R.drawable.ic_description
                    ),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      doc.displayName,
                      style = MaterialTheme.typography.titleSmall,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      "${doc.chunkCount} chunks · ~${doc.estimatedTokens} est. tokens",
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp),
                      color = tokens.mutedText,
                    )
                  }
                  if (selected) {
                    Icon(
                      Icons.Outlined.Check,
                      contentDescription = "Attached",
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }
        Spacer(Modifier.height(6.dp))
      }
    }
  }

  editingMessage?.let { target ->
    AlertDialog(
      onDismissRequest = { editingMessage = null },
      containerColor = tokens.dockSurface,
      title = { Text("Edit & resend") },
      text = {
        OutlinedTextField(
          value = editText,
          onValueChange = { editText = it },
          modifier = Modifier.fillMaxWidth(),
          minLines = 2,
          maxLines = 6,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            autoScrollPinned = true
            onEditResend(target.id, editText)
            editingMessage = null
          }
        ) {
          Text("Resend")
        }
      },
      dismissButton = {
        TextButton(onClick = { editingMessage = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun ChatMessageBubble(
  message: ChatMessageRecord,
  isLastAssistant: Boolean,
  isGenerating: Boolean,
  onCopy: () -> Unit,
  onCopyCode: (String) -> Unit,
  onRegenerate: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val isUser = message.resolvedRole() == MessageRole.USER
  val status = message.resolvedStatus()
  val tokens = AurenThemeTokens.colors

  if (isUser) {
    // Borderless soft-graphite prompt pill — unmistakably yours without heavy box edges
    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.End,
    ) {
      Surface(
        modifier = Modifier.widthIn(max = 520.dp),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
        color = tokens.userBubble,
      ) {
        Text(
          text = message.content,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
      }
      if (!isGenerating) {
        Row {
          IconButton(onClick = onEdit) {
            Icon(Icons.Outlined.Edit, contentDescription = "Edit and resend", modifier = Modifier.size(15.dp), tint = tokens.mutedText)
          }
          IconButton(onClick = onCopy) {
            Icon(painterResource(R.drawable.ic_content_copy), contentDescription = "Copy message", modifier = Modifier.size(15.dp), tint = tokens.mutedText)
          }
          IconButton(onClick = onDelete) {
            Icon(painterResource(R.drawable.ic_delete_outline), contentDescription = "Delete message", modifier = Modifier.size(15.dp), tint = tokens.mutedText)
          }
        }
      }
    }
  } else {
    // Unboxed editorial reading column — flows cleanly right on the canvas
    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.Start,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AcruXEmblem(
          size = 16.dp,
          pulse = status == MessageStatus.STREAMING,
          tint = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "AcruX",
          style =
            MaterialTheme.typography.labelMedium.copy(
              fontFamily = SpaceGroteskFontFamily,
              fontWeight = FontWeight.SemiBold,
              letterSpacing = 0.2.sp,
            ),
          color = MaterialTheme.colorScheme.onBackground,
        )
        if (status == MessageStatus.STOPPED) {
          Text("· Stopped", style = MaterialTheme.typography.labelSmall, color = tokens.warning)
        } else if (status == MessageStatus.ERROR) {
          Text("· Error", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
      }

      // Real-time elapsed timer ONLY — never displays or expands raw thinking text
      val showTimerPill =
        (message.isThinkingActive && status == MessageStatus.STREAMING) ||
          (message.thinkingDurationMs != null && message.thinkingDurationMs > 0L)
      if (showTimerPill) {
        ThinkingTimerLine(
          durationMs = message.thinkingDurationMs,
          isActive = message.isThinkingActive && status == MessageStatus.STREAMING,
        )
      }

      if (message.content.isNotEmpty()) {
        MarkdownMessageContent(
          text = message.content,
          onCopyCode = onCopyCode,
          isStreaming = status == MessageStatus.STREAMING,
        )
      }

      if (status != MessageStatus.STREAMING && !isGenerating) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = onCopy) {
            Icon(painterResource(R.drawable.ic_content_copy), contentDescription = "Copy response", modifier = Modifier.size(15.dp), tint = tokens.mutedText)
          }
          if (isLastAssistant) {
            IconButton(onClick = onRegenerate) {
              Icon(Icons.Outlined.Refresh, contentDescription = "Regenerate response", modifier = Modifier.size(15.dp), tint = tokens.mutedText)
            }
          }
          IconButton(onClick = onDelete) {
            Icon(painterResource(R.drawable.ic_delete_outline), contentDescription = "Delete response", modifier = Modifier.size(15.dp), tint = tokens.mutedText)
          }
          message.tokensPerSecond?.let { tps ->
            Spacer(Modifier.width(6.dp))
            Text(
              text = "%.1f tok/s".format(tps),
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp),
              color = tokens.mutedText,
            )
          }
        }
      }
    }
  }
}

/**
 * Minimal unboxed monochrome thinking-timer line:
 * - Ticks `Thinking · X.Xs` while waiting for the first visible answer token.
 * - Settles cleanly to non-clickable `Thought for X.Xs`.
 * - Never reveals, stores, or expands raw reasoning traces.
 */
@Composable
private fun ThinkingTimerLine(
  durationMs: Long?,
  isActive: Boolean,
) {
  val tokens = AurenThemeTokens.colors
  var liveElapsedMs by remember { mutableLongStateOf(durationMs ?: 0L) }

  LaunchedEffect(isActive) {
    if (isActive) {
      val startedAt = System.currentTimeMillis() - (durationMs ?: 0L)
      while (true) {
        liveElapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
        delay(100)
      }
    }
  }

  val displayMs = if (isActive) liveElapsedMs else (durationMs ?: 0L)
  val formattedSec = "%.1fs".format(displayMs / 1000.0)
  val label = if (isActive) "Thinking · $formattedSec" else "Thought for $formattedSec"

  Row(
    modifier = Modifier.padding(vertical = 2.dp).testTag("thinking_timer_pill"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      modifier =
        Modifier.size(5.dp)
          .clip(CircleShape)
          .background(if (isActive) MaterialTheme.colorScheme.primary else tokens.mutedText)
    )
    Text(
      text = label,
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Medium,
          letterSpacing = 0.2.sp,
        ),
      color = if (isActive) MaterialTheme.colorScheme.onSurface else tokens.mutedText,
    )
  }
}
