package com.acrux.ai.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acrux.ai.data.model.AppSettings
import com.acrux.ai.data.model.EngineState
import com.acrux.ai.data.model.ModelDownloadManager
import com.acrux.ai.data.model.SlotModelUiState
import com.acrux.ai.ui.components.ConfirmActionDialog
import com.acrux.ai.ui.components.InlineErrorBanner
import com.acrux.ai.ui.theme.AurenThemeTokens
import com.acrux.ai.ui.theme.JetBrainsMonoFontFamily
import com.acrux.ai.ui.theme.SpaceGroteskFontFamily

/**
 * Open pure monochrome hairline-ruled Model Manager specification sheet.
 */
@Composable
fun ModelManagerScreen(
  modelState: SlotModelUiState,
  isModelLoaded: Boolean,
  availableRamBytes: Long,
  isOnline: Boolean,
  settings: AppSettings,
  onBack: () -> Unit,
  onDownloadOrResume: () -> Unit,
  onPauseDownload: () -> Unit,
  onCancelDownload: () -> Unit,
  onLoadModel: () -> Unit,
  onUnloadModel: () -> Unit,
  onDeleteModel: () -> Unit,
) {
  BackHandler { onBack() }
  val tokens = AurenThemeTokens.colors
  val desc = modelState.descriptor
  var confirmDelete by remember { mutableStateOf(false) }

  Box(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).navigationBarsPadding()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("model_back_button")) {
          Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
        }
        Text(
          "Model manager",
          style = MaterialTheme.typography.titleLarge.copy(fontFamily = SpaceGroteskFontFamily, fontWeight = FontWeight.SemiBold),
        )
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(30.dp),
      ) {
        item {
          Column(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = "ACTIVE MODEL",
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 10.5.sp,
                  letterSpacing = 1.4.sp,
                  fontWeight = FontWeight.Medium,
                ),
              color = tokens.mutedText,
              modifier = Modifier.padding(bottom = 10.dp),
            )
            HorizontalDivider(color = tokens.border, thickness = 1.dp)
            Column(
              modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Text(
                    text = desc.modelName,
                    style =
                      MaterialTheme.typography.titleLarge.copy(
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        letterSpacing = (-0.3).sp,
                      ),
                    color = MaterialTheme.colorScheme.onBackground,
                  )
                  Text(
                    text = "${desc.quantization} · ${ModelDownloadManager.formatBytes(desc.expectedBytes)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = tokens.mutedText,
                  )
                }
                if (availableRamBytes > 0L) {
                  Text(
                    text = "${ModelDownloadManager.formatBytes(availableRamBytes)} free",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = tokens.mutedText,
                  )
                }
              }

              Text(
                text = "Unified local model for both general chat and coding. Runs offline on your device after a single verified download.",
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )

              HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)

              when (val engineState = modelState.engineState) {
                is EngineState.ModelNotInstalled -> {
                  StatusRow("Status", "Not installed", tokens.warning)
                  if (!isOnline) {
                    Text(
                      "Connect to the internet once to download this model.",
                      style = MaterialTheme.typography.bodySmall,
                      color = tokens.warning,
                    )
                  }
                  Spacer(Modifier.height(4.dp))
                  Button(
                    onClick = onDownloadOrResume,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("model_download_primary"),
                    shape = CircleShape,
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                      ),
                  ) {
                    Text(
                      "Download (${ModelDownloadManager.formatBytes(desc.expectedBytes)})",
                      style = MaterialTheme.typography.labelLarge.copy(fontFamily = SpaceGroteskFontFamily, fontWeight = FontWeight.SemiBold),
                    )
                  }
                }

                is EngineState.Downloading -> {
                  StatusRow(
                    "Status",
                    if (engineState.paused) "Paused" else "Downloading",
                    if (engineState.paused) tokens.warning else MaterialTheme.colorScheme.primary,
                  )
                  LinearProgressIndicator(
                    progress = { engineState.progress },
                    modifier = Modifier.fillMaxWidth().height(2.dp).clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = tokens.border,
                  )
                  val speedLabel =
                    if (!engineState.paused && engineState.bytesPerSecond > 0L) {
                      " · ${ModelDownloadManager.formatBytes(engineState.bytesPerSecond)}/s"
                    } else ""
                  Text(
                    text = "${ModelDownloadManager.formatBytes(engineState.bytesDownloaded)} / ${ModelDownloadManager.formatBytes(engineState.totalBytes)} (${(engineState.progress * 100).toInt()}%)$speedLabel",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                      onClick = if (engineState.paused) onDownloadOrResume else onPauseDownload,
                      modifier = Modifier.weight(1f),
                      shape = CircleShape,
                      colors =
                        ButtonDefaults.buttonColors(
                          containerColor = MaterialTheme.colorScheme.primary,
                          contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                      Text(if (engineState.paused) "Resume" else "Pause")
                    }
                    OutlinedButton(
                      onClick = onCancelDownload,
                      modifier = Modifier.weight(1f),
                      shape = CircleShape,
                      border = BorderStroke(1.dp, tokens.border),
                    ) {
                      Text("Cancel", color = MaterialTheme.colorScheme.onSurface)
                    }
                  }
                }

                is EngineState.Verifying -> {
                  StatusRow("Status", "Verifying checksum", MaterialTheme.colorScheme.primary)
                  LinearProgressIndicator(
                    progress = { engineState.progress },
                    modifier = Modifier.fillMaxWidth().height(2.dp).clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = tokens.border,
                  )
                }

                is EngineState.Installing -> {
                  StatusRow("Status", "Installing", MaterialTheme.colorScheme.primary)
                  LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.dp).clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = tokens.border,
                  )
                }

                is EngineState.Loading -> {
                  StatusRow("Status", engineState.statusLabel ?: "Loading", MaterialTheme.colorScheme.primary)
                  LinearProgressIndicator(
                    progress = { engineState.progress },
                    modifier = Modifier.fillMaxWidth().height(2.dp).clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = tokens.border,
                  )
                }

                is EngineState.Generating -> {
                  StatusRow("Status", "Generating", tokens.success)
                }

                is EngineState.Ready -> {
                  StatusRow(
                    "Status",
                    if (isModelLoaded) "Loaded in RAM" else "Ready offline",
                    tokens.success,
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isModelLoaded) {
                      TextButton(
                        onClick = onUnloadModel,
                        modifier = Modifier.testTag("model_unload_primary"),
                      ) {
                        Text("Unload", color = MaterialTheme.colorScheme.onSurface)
                      }
                    } else {
                      TextButton(
                        onClick = onLoadModel,
                        modifier = Modifier.testTag("model_load_primary"),
                      ) {
                        Text("Load", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                      }
                    }
                    TextButton(
                      onClick = { confirmDelete = true },
                      modifier = Modifier.testTag("model_delete_primary"),
                    ) {
                      Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                  }
                }

                is EngineState.Error -> {
                  InlineErrorBanner(
                    message = engineState.message,
                    actionLabel = if (modelState.record?.verified == true) "Retry" else "Download",
                    onAction = {
                      if (modelState.record?.verified == true) onLoadModel() else onDownloadOrResume()
                    },
                  )
                  if (modelState.record?.verified == true) {
                    TextButton(onClick = { confirmDelete = true }) {
                      Text("Delete and reinstall", color = MaterialTheme.colorScheme.error)
                    }
                  }
                }
              }
            }
            HorizontalDivider(color = tokens.border, thickness = 1.dp)
          }
        }

        item {
          Column(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = "RUNTIME",
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 10.5.sp,
                  letterSpacing = 1.4.sp,
                  fontWeight = FontWeight.Medium,
                ),
              color = tokens.mutedText,
              modifier = Modifier.padding(bottom = 10.dp),
            )
            HorizontalDivider(color = tokens.border, thickness = 1.dp)
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
              MetaRow("Profile", settings.resolvedProfile().label)
              HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
              MetaRow("Context window", "${settings.contextSize} tokens")
              HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
              MetaRow("Max output", "${settings.maxOutputTokens} tokens")
              HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
              MetaRow(
                "CPU threads",
                if (settings.cpuThreads == 0) "Auto (up to ${settings.resolvedProfile().maxThreads})" else "${settings.cpuThreads}",
              )
              HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
              MetaRow("License", desc.license)
              modelState.storageInfo?.let { info ->
                HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
                MetaRow("Free storage", ModelDownloadManager.formatBytes(info.availableBytes))
              }
            }
            HorizontalDivider(color = tokens.border, thickness = 1.dp)
          }
        }
      }
    }
  }

  if (confirmDelete) {
    ConfirmActionDialog(
      title = "Delete ${desc.modelName}?",
      message = "The ${ModelDownloadManager.formatBytes(desc.expectedBytes)} model file will be removed. Your chats remain intact.",
      confirmLabel = "Delete",
      isDestructive = true,
      onConfirm = {
        onDeleteModel()
        confirmDelete = false
      },
      onDismiss = { confirmDelete = false },
    )
  }
}

@Composable
private fun StatusRow(label: String, value: String, valueColor: Color) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Medium), color = valueColor)
  }
}

@Composable
private fun MetaRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = AurenThemeTokens.colors.mutedText,
      modifier = Modifier.padding(end = 12.dp),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
