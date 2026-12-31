package com.acrux.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acrux.ai.BuildConfig
import com.acrux.ai.R
import com.acrux.ai.data.model.ConversationSummary
import com.acrux.ai.data.model.PerformanceProfile
import com.acrux.ai.ui.components.AcruXEmblem
import com.acrux.ai.ui.theme.AurenThemeTokens
import com.acrux.ai.ui.theme.JetBrainsMonoFontFamily
import com.acrux.ai.ui.theme.SpaceGroteskFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Pure monochrome editorial Home screen on an open canvas:
 * - Zero gradients, zero nested card walls, crisp 1dp hairline rhythm
 * - Enlarged AcruX geometric emblem matched to the AcruX wordmark (no RAM status pill)
 * - Direct time-aware greeting + solid monochrome Start chat pill
 * - Comprehensive hairline-ruled AcruX information index (Model & Engine, Privacy & Storage,
 *   Capabilities & Tips, and explicit AI accuracy notice)
 * - Auren & creator credit with live app version
 */
@Composable
fun HomeScreen(
  documentCount: Int,
  performanceProfile: PerformanceProfile,
  onOpenMenu: () -> Unit,
  onStartChat: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = AurenThemeTokens.colors
  val greeting = remember { timeBasedGreeting() }
  val dateLabel = remember {
    SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date()).uppercase(Locale.getDefault())
  }
  val fileSummary =
    if (documentCount > 0) {
      "$documentCount file${if (documentCount == 1) "" else "s"} ready · TXT / PDF"
    } else {
      "Attach TXT or PDF files offline inside any chat"
    }

  Box(
    modifier =
      modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .statusBarsPadding(),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().widthIn(max = 640.dp).align(Alignment.TopCenter),
    ) {
      // Minimal top bar: menu + enlarged geometric AcruX mark matched to wordmark
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onOpenMenu,
          modifier = Modifier.testTag("home_menu_button"),
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_menu),
            contentDescription = "Open menu",
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(22.dp),
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.padding(start = 4.dp),
        ) {
          AcruXEmblem(size = 26.dp, tint = MaterialTheme.colorScheme.onBackground)
          Text(
            text = "AcruX",
            style =
              MaterialTheme.typography.headlineSmall.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
              ),
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
      }

      Column(
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(32.dp),
      ) {
        // 1. Editorial Hero & Solid Monochrome Start CTA
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "OVERVIEW  ·  $dateLabel",
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.5.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Medium,
              ),
            color = tokens.mutedText,
          )
          Text(
            text = greeting,
            style =
              MaterialTheme.typography.displaySmall.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 36.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-1.0).sp,
              ),
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "A private, offline-first workspace for reasoning, writing, math, and code — running entirely on your device.",
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 23.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(4.dp))
          Button(
            onClick = onStartChat,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("home_start_chat_button"),
            shape = CircleShape,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
          ) {
            Text(
              text = "Start chat",
              style =
                MaterialTheme.typography.titleSmall.copy(
                  fontFamily = SpaceGroteskFontFamily,
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 15.sp,
                  letterSpacing = 0.2.sp,
                ),
            )
          }
        }

        // 2. Model & Engine Specifications
        Column(modifier = Modifier.fillMaxWidth().testTag("home_section_model")) {
          SectionEyebrow("01 · MODEL & ENGINE")
          HorizontalDivider(color = tokens.border, thickness = 1.dp)
          SpecRow(label = "Model", value = "Qwen2.5-Coder-3B-Instruct")
          HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
          SpecRow(label = "Quantization", value = "Q4_K_M · ~1.96 GB")
          HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
          SpecRow(label = "Inference engine", value = "llama.cpp (on-device)")
          HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
          SpecRow(label = "Active profile", value = performanceProfile.label)
          HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
          SpecRow(label = "Architecture", value = "ARM64 local CPU execution")
          HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
          SpecRow(label = "Model license", value = "Qwen Research License")
          HorizontalDivider(color = tokens.border, thickness = 1.dp)
        }

        // 3. Privacy & Local Storage
        Column(modifier = Modifier.fillMaxWidth().testTag("home_section_privacy")) {
          SectionEyebrow("02 · PRIVACY & STORAGE")
          HorizontalDivider(color = tokens.border, thickness = 1.dp)
          InfoEntryRow(
            index = "01",
            title = "Zero cloud inference",
            detail = "Prompts, code, and documents are processed locally on your phone and never sent to external servers.",
          )
          HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
          InfoEntryRow(
            index = "02",
            title = "No accounts or telemetry",
            detail = "No sign-in, no ads, and no analytics tracking. Internet is only used if you choose to download the model.",
          )
          HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
          InfoEntryRow(
            index = "03",
            title = "Local document context",
            detail = fileSummary,
          )
          HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
          InfoEntryRow(
            index = "04",
            title = "Full data ownership",
            detail = "Conversations stay in private app storage until you export, clear, or uninstall them.",
          )
          HorizontalDivider(color = tokens.border, thickness = 1.dp)
        }

        // 4. Capabilities & Usage Tips
        Column(modifier = Modifier.fillMaxWidth().testTag("home_section_capabilities")) {
          SectionEyebrow("03 · CAPABILITIES & TIPS")
          HorizontalDivider(color = tokens.border, thickness = 1.dp)
          InfoEntryRow(
            index = "01",
            title = "Unified chat, math, and code",
            detail = "Ask everyday questions, render visual equations and fractions, and view language-aware syntax-highlighted code in one thread.",
          )
          HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
          InfoEntryRow(
            index = "02",
            title = "Live background replies",
            detail = "Move freely between Home, Chat, and Settings — active generation keeps running smoothly.",
          )
          HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
          InfoEntryRow(
            index = "03",
            title = "Tune speed and thermals",
            detail = "Currently on ${performanceProfile.label}. Switch to Cool in Settings on battery or during long sessions.",
          )
          HorizontalDivider(color = tokens.border, thickness = 1.dp)
        }

        // 5. Important Notice / Limitations
        Column(modifier = Modifier.fillMaxWidth().testTag("home_section_notice")) {
          SectionEyebrow("04 · IMPORTANT NOTICE")
          HorizontalDivider(color = tokens.border, thickness = 1.dp)
          InfoEntryRow(
            index = "!",
            title = "AcruX can make mistakes",
            detail =
              "As a compact 3B on-device model, AcruX may occasionally produce inaccurate facts, flawed math steps, or buggy code. Always double-check and test important outputs.",
          )
          HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
          InfoEntryRow(
            index = "!",
            title = "Verify critical decisions",
            detail = "Do not rely solely on AI responses for medical, legal, financial, or safety-critical matters.",
          )
          HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
          InfoEntryRow(
            index = "!",
            title = "Memory & context limits",
            detail = "Very long chats or large PDF files are automatically trimmed to stay within your device's available memory.",
          )
          HorizontalDivider(color = tokens.border, thickness = 1.dp)
        }

        // Footer Credit + Live Version
        Column(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "AcruX by Auren · Crafted by Ankit Khatri KC",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.4.sp),
            color = tokens.mutedText,
            textAlign = TextAlign.Center,
          )
          Text(
            text = "v${BuildConfig.VERSION_NAME}",
            style =
              MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.5.sp,
                letterSpacing = 0.8.sp,
              ),
            color = tokens.mutedText,
            textAlign = TextAlign.Center,
          )
        }
      }
    }
  }
}

@Composable
private fun SectionEyebrow(label: String) {
  val tokens = AurenThemeTokens.colors
  Text(
    text = label,
    style =
      MaterialTheme.typography.labelSmall.copy(
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 10.5.sp,
        letterSpacing = 1.4.sp,
        fontWeight = FontWeight.Medium,
      ),
    color = tokens.mutedText,
    modifier = Modifier.padding(bottom = 12.dp),
  )
}

@Composable
private fun SpecRow(label: String, value: String) {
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
      textAlign = TextAlign.End,
    )
  }
}

@Composable
private fun InfoEntryRow(
  index: String,
  title: String,
  detail: String,
) {
  val tokens = AurenThemeTokens.colors
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Text(
      text = index,
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontFamily = JetBrainsMonoFontFamily,
          fontSize = 11.sp,
          fontWeight = FontWeight.Medium,
        ),
      color = tokens.mutedText,
      modifier = Modifier.width(22.dp).padding(top = 2.dp),
    )
    Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = detail,
        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

private fun timeBasedGreeting(): String {
  val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
  return when (hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Quiet hours"
  }
}

/**
 * Clean flat conversation list row used on ChatsScreen.
 */
@Composable
fun ConversationSummaryRow(
  summary: ConversationSummary,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  trailingContent: @Composable (() -> Unit)? = null,
) {
  val tokens = AurenThemeTokens.colors
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clickable(onClick = onClick)
          .padding(horizontal = 4.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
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
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (summary.preview.isNotBlank()) {
          Text(
            text = summary.preview,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text = formatShortDate(summary.updatedAtMs),
          style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp),
          color = tokens.mutedText,
        )
      }
      trailingContent?.invoke()
    }
    HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
  }
}

private fun formatShortDate(timestampMs: Long): String =
  SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMs))
