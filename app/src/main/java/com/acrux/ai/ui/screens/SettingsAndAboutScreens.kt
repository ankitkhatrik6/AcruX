package com.acrux.ai.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acrux.ai.BuildConfig
import com.acrux.ai.R
import com.acrux.ai.data.model.AppSettings
import com.acrux.ai.data.model.DefaultCodingLanguage
import com.acrux.ai.data.model.ModelDescriptor
import com.acrux.ai.data.model.ModelDownloadManager
import com.acrux.ai.data.model.OpenSourceLicensesRegistry
import com.acrux.ai.data.model.PerformanceProfile
import com.acrux.ai.data.model.ThemePreference
import com.acrux.ai.ui.components.AcruXEmblem
import com.acrux.ai.ui.components.ConfirmActionDialog
import com.acrux.ai.ui.theme.AurenThemeTokens
import com.acrux.ai.ui.theme.JetBrainsMonoFontFamily
import com.acrux.ai.ui.theme.SpaceGroteskFontFamily

/**
 * Open pure monochrome editorial Settings screen.
 * Full-width hairline-ruled sections directly on the flat canvas — zero nested boxes,
 * zero blue/indigo accents, crisp high-contrast B&W segmented pickers.
 */
@Composable
fun SettingsScreen(
  settings: AppSettings,
  modelInstalled: Boolean,
  isModelLoaded: Boolean,
  onOpenMenu: () -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
  onOpenModelManager: () -> Unit,
  onOpenDocuments: () -> Unit,
  onOpenAbout: () -> Unit,
  onClearConversations: () -> Unit,
  onClearDocuments: () -> Unit,
  onDeleteModel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = AurenThemeTokens.colors
  var confirmAction by remember { mutableStateOf<String?>(null) }
  var tuningExpanded by remember { mutableStateOf(false) }

  val modelStatusLabel =
    when {
      isModelLoaded -> "Loaded"
      modelInstalled -> "Ready"
      else -> "Not installed"
    }

  val desc = ModelDescriptor.DEFAULT_QWEN2_5_CODER_3B

  Box(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
      contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 118.dp),
      verticalArrangement = Arrangement.spacedBy(30.dp),
    ) {
      // Minimal header
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          IconButton(onClick = onOpenMenu, modifier = Modifier.testTag("settings_menu_button")) {
            Icon(
              painterResource(R.drawable.ic_menu),
              contentDescription = "Open menu",
              tint = MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.size(22.dp),
            )
          }
          Text(
            text = "Settings",
            style =
              MaterialTheme.typography.headlineSmall.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
                letterSpacing = (-0.4).sp,
              ),
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
      }

      // 1. Appearance
      item {
        SettingsGroup(title = "Appearance") {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              SettingsLeadingIcon(iconRes = R.drawable.ic_palette)
              Text(
                text = "Theme",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            SegmentedOptionRow(
              options = ThemePreference.entries,
              selected = settings.resolvedTheme(),
              labelOf = { it.label },
              testTagOf = { "theme_chip_${it.name.lowercase()}" },
              onSelect = { pref -> onUpdateSettings { it.copy(themePreference = pref.name) } },
            )
          }
        }
      }

      // 2. Assistant & Model
      item {
        SettingsGroup(title = "Assistant & Model") {
          SettingsLinkRow(
            iconRes = R.drawable.ic_memory,
            title = "Model manager",
            subtitle = desc.modelName,
            trailingValue = modelStatusLabel,
            onClick = onOpenModelManager,
            testTag = "settings_model_manager_row",
          )
          GroupDivider()
          SettingsToggleRow(
            iconRes = R.drawable.ic_speed,
            title = "Auto-load model on launch",
            subtitle = "Warm up the 3B model quietly when installed",
            checked = settings.autoLoadModelOnLaunch,
            onCheckedChange = { enabled -> onUpdateSettings { it.copy(autoLoadModelOnLaunch = enabled) } },
            testTag = "settings_autoload_switch",
          )
          GroupDivider()
          SettingsToggleRow(
            iconRes = R.drawable.ic_timer,
            title = "Thinking timer",
            subtitle = "Show elapsed timer while responding",
            checked = settings.thinkingModeEnabled,
            onCheckedChange = { enabled -> onUpdateSettings { it.copy(thinkingModeEnabled = enabled) } },
            testTag = "settings_thinking_timer_switch",
          )
          GroupDivider()
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              SettingsLeadingIcon(iconRes = R.drawable.ic_speed)
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Performance profile",
                  style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = settings.resolvedProfile().subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = tokens.mutedText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            SegmentedOptionRow(
              options = PerformanceProfile.entries,
              selected = settings.resolvedProfile(),
              labelOf = { it.label },
              testTagOf = { "profile_chip_${it.name.lowercase()}" },
              onSelect = { profile ->
                onUpdateSettings {
                  it.copy(
                    performanceProfile = profile.name,
                    contextSize = profile.defaultContextSize,
                    cpuThreads = 0,
                  )
                }
              },
            )
          }
          GroupDivider()
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              SettingsLeadingIcon(iconRes = R.drawable.ic_code)
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Default coding language",
                  style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    if (settings.resolvedDefaultCodingLanguage() == DefaultCodingLanguage.AUTO)
                      "Auto-detect per prompt"
                    else "Default to ${settings.resolvedDefaultCodingLanguage().label} unless specified",
                  style = MaterialTheme.typography.bodySmall,
                  color = tokens.mutedText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              DefaultCodingLanguage.entries.forEach { lang ->
                val isSelected = settings.resolvedDefaultCodingLanguage() == lang
                Surface(
                  onClick = { onUpdateSettings { it.copy(defaultCodingLanguage = lang.name) } },
                  shape = CircleShape,
                  color = if (isSelected) MaterialTheme.colorScheme.primary else tokens.cardSurfaceStrong,
                  modifier = Modifier.testTag("coding_lang_chip_${lang.name.lowercase()}"),
                ) {
                  Text(
                    text = lang.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium),
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                  )
                }
              }
            }
          }
        }
      }

      // 3. Collapsible Tuning
      item {
        SettingsGroup(title = "Tuning") {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clickable { tuningExpanded = !tuningExpanded }
                .padding(vertical = 15.dp)
                .testTag("settings_advanced_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            SettingsLeadingIcon(iconRes = R.drawable.ic_tune)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Generation controls",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = if (tuningExpanded) "Hide sliders and limits" else "Context, threads, temperature, sampling",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.mutedText,
              )
            }
            Icon(
              painter = painterResource(if (tuningExpanded) R.drawable.ic_chevron_up else R.drawable.ic_chevron_down),
              contentDescription = if (tuningExpanded) "Collapse tuning" else "Expand tuning",
              tint = tokens.mutedText,
              modifier = Modifier.size(18.dp),
            )
          }

          AnimatedVisibility(
            visible = tuningExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              GroupDivider()
              Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
              ) {
                OptionChipSection(
                  label = "Context window",
                  options = AppSettings.ALLOWED_CONTEXT_SIZES,
                  selected = settings.contextSize,
                  labelOf = { "$it" },
                  onSelect = { ctx -> onUpdateSettings { it.copy(contextSize = ctx) } },
                )

                OptionChipSection(
                  label = "Max reply length",
                  options = listOf(256, 512, 768, 1024, 2048),
                  selected = settings.maxOutputTokens,
                  labelOf = { "$it" },
                  onSelect = { maxTok -> onUpdateSettings { it.copy(maxOutputTokens = maxTok) } },
                )

                OptionChipSection(
                  label = if (settings.cpuThreads == 0) "CPU threads (Auto)" else "CPU threads (${settings.cpuThreads})",
                  options = AppSettings.ALLOWED_CPU_THREADS,
                  selected = settings.cpuThreads,
                  labelOf = { if (it == 0) "Auto" else "$it" },
                  testTagOf = { "cpu_threads_chip_$it" },
                  onSelect = { count -> onUpdateSettings { it.copy(cpuThreads = count) } },
                )

                SettingSliderRow(
                  label = "Temperature",
                  valueText = "%.2f".format(settings.temperature),
                  value = settings.temperature,
                  range = 0.0f..1.5f,
                  onValueChange = { v -> onUpdateSettings { it.copy(temperature = v) } },
                )
                SettingSliderRow(
                  label = "Top-P",
                  valueText = "%.2f".format(settings.topP),
                  value = settings.topP,
                  range = 0.1f..1.0f,
                  onValueChange = { v -> onUpdateSettings { it.copy(topP = v) } },
                )
                SettingSliderRow(
                  label = "Top-K",
                  valueText = "${settings.topK}",
                  value = settings.topK.toFloat(),
                  range = 1f..80f,
                  onValueChange = { v -> onUpdateSettings { it.copy(topK = v.toInt()) } },
                )
                SettingSliderRow(
                  label = "Repeat penalty",
                  valueText = "%.2f".format(settings.repeatPenalty),
                  value = settings.repeatPenalty,
                  range = 1.0f..1.35f,
                  onValueChange = { v -> onUpdateSettings { it.copy(repeatPenalty = v) } },
                )
              }
            }
          }
        }
      }

      // 4. Data & Privacy
      item {
        SettingsGroup(title = "Data & Privacy") {
          SettingsLinkRow(
            iconRes = R.drawable.ic_description,
            title = "Attachments library",
            subtitle = "Imported TXT and PDF files",
            onClick = onOpenDocuments,
          )
          GroupDivider()
          SettingsLinkRow(
            iconRes = R.drawable.ic_delete_outline,
            title = "Clear chat history",
            subtitle = "Remove all saved chats and pins",
            isDestructive = true,
            onClick = { confirmAction = "chats" },
          )
          GroupDivider()
          SettingsLinkRow(
            iconRes = R.drawable.ic_delete_outline,
            title = "Delete all attachments",
            subtitle = "Remove extracted local files",
            isDestructive = true,
            onClick = { confirmAction = "docs" },
          )
          if (modelInstalled) {
            GroupDivider()
            SettingsLinkRow(
              iconRes = R.drawable.ic_delete_outline,
              title = "Remove model",
              subtitle = "Free ${ModelDownloadManager.formatBytes(desc.expectedBytes)} of storage",
              isDestructive = true,
              onClick = { confirmAction = "model" },
            )
          }
        }
      }

      // 5. About
      item {
        SettingsGroup(title = "About") {
          SettingsLinkRow(
            iconVector = Icons.Outlined.Info,
            title = "About AcruX",
            subtitle = "By Auren · Ankit Khatri KC",
            trailingValue = "v${BuildConfig.VERSION_NAME}",
            onClick = onOpenAbout,
            testTag = "settings_about_row",
          )
        }
      }
    }
  }

  when (confirmAction) {
    "chats" ->
      ConfirmActionDialog(
        title = "Clear chat history?",
        message = "This permanently removes all saved conversations and pins.",
        confirmLabel = "Clear",
        isDestructive = true,
        onConfirm = {
          onClearConversations()
          confirmAction = null
        },
        onDismiss = { confirmAction = null },
      )
    "docs" ->
      ConfirmActionDialog(
        title = "Delete all attachments?",
        message = "All imported TXT and PDF files will be deleted.",
        confirmLabel = "Delete",
        isDestructive = true,
        onConfirm = {
          onClearDocuments()
          confirmAction = null
        },
        onDismiss = { confirmAction = null },
      )
    "model" ->
      ConfirmActionDialog(
        title = "Remove ${desc.modelName}?",
        message = "Removes the ${ModelDownloadManager.formatBytes(desc.expectedBytes)} model file. You can download it again anytime.",
        confirmLabel = "Remove",
        isDestructive = true,
        onConfirm = {
          onDeleteModel()
          confirmAction = null
        },
        onDismiss = { confirmAction = null },
      )
  }
}

@Composable
fun AboutScreen(
  onBack: () -> Unit,
  onOpenLicenses: () -> Unit = {},
) {
  BackHandler { onBack() }
  val tokens = AurenThemeTokens.colors
  val model = ModelDescriptor.DEFAULT_QWEN2_5_CODER_3B

  Box(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).navigationBarsPadding()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack) {
          Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
        }
        Text(
          "About",
          style = MaterialTheme.typography.titleLarge.copy(fontFamily = SpaceGroteskFontFamily, fontWeight = FontWeight.SemiBold),
        )
      }

      HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)

      LazyColumn(
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
      ) {
        item {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            AcruXEmblem(size = 56.dp, tint = MaterialTheme.colorScheme.onBackground)
            Text(
              "AcruX",
              style =
                MaterialTheme.typography.headlineMedium.copy(
                  fontFamily = SpaceGroteskFontFamily,
                  fontWeight = FontWeight.SemiBold,
                  letterSpacing = 1.sp,
                ),
            )
            Surface(
              shape = CircleShape,
              color = tokens.cardSurfaceStrong,
            ) {
              Text(
                text = "v${BuildConfig.VERSION_NAME}",
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp,
                  ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
              )
            }
            Text(
              "Created by Ankit Khatri KC · @ankitkhatrik6",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              "Private offline AI by Auren",
              style = MaterialTheme.typography.bodySmall,
              color = tokens.mutedText,
            )
          }
        }

        item {
          SettingsGroup(title = "Details") {
            AboutMetaRow(label = "Version", value = "v${BuildConfig.VERSION_NAME}")
            HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
            AboutMetaRow(label = "Package", value = BuildConfig.APPLICATION_ID)
            HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
            AboutMetaRow(label = "App license", value = "Apache License 2.0")
            HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
            AboutMetaRow(label = "Creator", value = "Ankit Khatri KC")
            HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
            AboutMetaRow(label = "GitHub", value = "@ankitkhatrik6")
          }
        }

        item {
          SettingsGroup(title = "On-device model") {
            Column(
              modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                "${model.modelName} (${model.quantization})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                "Powers everyday chat, math, and coding locally via llama.cpp on ARM64 CPUs. Weights are downloaded on demand from ${model.repository} under the ${model.license}.",
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                color = tokens.mutedText,
              )
            }
            HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
            AboutMetaRow(label = "Model size", value = ModelDownloadManager.formatBytes(model.expectedBytes))
            HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
            AboutMetaRow(label = "Pinned revision", value = model.revision.take(8))
            HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
            AboutMetaRow(label = "Model license", value = model.license)
          }
        }

        item {
          SettingsGroup(title = "Privacy") {
            Column(
              modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                "Private by design",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                "No servers, no cloud inference APIs, no accounts, no analytics, and no ads. Network access is used strictly for optional one-time model downloads.",
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                color = tokens.mutedText,
              )
            }
          }
        }

        item {
          SettingsGroup(title = "Legal & licenses") {
            SettingsLinkRow(
              iconRes = R.drawable.ic_description,
              title = "Open source licenses",
              subtitle = "Full license texts for AcruX, model & libraries",
              trailingValue = "${OpenSourceLicensesRegistry.ALL_NOTICES.size}",
              onClick = onOpenLicenses,
              testTag = "about_licenses_row",
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AboutMetaRow(label: String, value: String) {
  val tokens = AurenThemeTokens.colors
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
      color = tokens.mutedText,
      modifier = Modifier.padding(end = 12.dp),
    )
    Text(
      text = value,
      style =
        MaterialTheme.typography.bodySmall.copy(
          fontFamily = JetBrainsMonoFontFamily,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
        ),
      color = MaterialTheme.colorScheme.onBackground,
    )
  }
}

@Composable
private fun SettingsGroup(
  title: String,
  content: @Composable ColumnScope.() -> Unit,
) {
  val tokens = AurenThemeTokens.colors
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = title.uppercase(),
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
    Column(modifier = Modifier.fillMaxWidth(), content = content)
    HorizontalDivider(color = tokens.border, thickness = 1.dp)
  }
}

@Composable
private fun GroupDivider() {
  HorizontalDivider(
    color = AurenThemeTokens.colors.borderSubtle,
    thickness = 1.dp,
    modifier = Modifier.padding(start = 38.dp),
  )
}

@Composable
private fun SettingsLeadingIcon(
  @DrawableRes iconRes: Int? = null,
  iconVector: ImageVector? = null,
  tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
  Box(
    modifier = Modifier.size(26.dp),
    contentAlignment = Alignment.Center,
  ) {
    if (iconRes != null) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(20.dp),
      )
    } else if (iconVector != null) {
      Icon(
        imageVector = iconVector,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
private fun <T> SegmentedOptionRow(
  options: List<T>,
  selected: T,
  labelOf: (T) -> String,
  onSelect: (T) -> Unit,
  testTagOf: ((T) -> String)? = null,
) {
  val tokens = AurenThemeTokens.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(tokens.cardSurface)
        .padding(3.dp),
    horizontalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    options.forEach { option ->
      val isSelected = option == selected
      Surface(
        onClick = { onSelect(option) },
        modifier =
          Modifier.weight(1f)
            .let { mod -> if (testTagOf != null) mod.testTag(testTagOf(option)) else mod },
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
      ) {
        Box(
          modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = labelOf(option),
            style =
              MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
              ),
            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun <T> OptionChipSection(
  label: String,
  options: List<T>,
  selected: T,
  labelOf: (T) -> String,
  onSelect: (T) -> Unit,
  testTagOf: ((T) -> String)? = null,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
      color = MaterialTheme.colorScheme.onSurface,
    )
    SegmentedOptionRow(
      options = options,
      selected = selected,
      labelOf = labelOf,
      onSelect = onSelect,
      testTagOf = testTagOf,
    )
  }
}

@Composable
private fun SettingsToggleRow(
  @DrawableRes iconRes: Int,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String? = null,
) {
  val tokens = AurenThemeTokens.colors
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SettingsLeadingIcon(iconRes = iconRes)
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = tokens.mutedText,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
          checkedTrackColor = MaterialTheme.colorScheme.primary,
          uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
          uncheckedTrackColor = tokens.cardSurfaceStrong,
          uncheckedBorderColor = tokens.border,
        ),
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
  }
}

@Composable
private fun SettingsLinkRow(
  @DrawableRes iconRes: Int? = null,
  iconVector: ImageVector? = null,
  title: String,
  subtitle: String,
  trailingValue: String? = null,
  isDestructive: Boolean = false,
  testTag: String? = null,
  onClick: () -> Unit,
) {
  val tokens = AurenThemeTokens.colors
  val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .let { mod -> if (testTag != null) mod.testTag(testTag) else mod }
        .padding(vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SettingsLeadingIcon(iconRes = iconRes, iconVector = iconVector, tint = tint)
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
        color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = tokens.mutedText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (trailingValue != null) {
      Text(
        text = trailingValue,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Icon(
      imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
      contentDescription = null,
      tint = tokens.mutedText,
      modifier = Modifier.size(18.dp),
    )
  }
}

@Composable
private fun SettingSliderRow(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
) {
  val tokens = AurenThemeTokens.colors
  Column {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
      Text(
        valueText,
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Slider(
      value = value,
      onValueChange = onValueChange,
      valueRange = range,
      colors =
        SliderDefaults.colors(
          thumbColor = MaterialTheme.colorScheme.primary,
          activeTrackColor = MaterialTheme.colorScheme.primary,
          inactiveTrackColor = tokens.border,
        ),
    )
  }
}
