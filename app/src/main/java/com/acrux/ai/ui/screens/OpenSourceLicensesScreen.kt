package com.acrux.ai.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acrux.ai.R
import com.acrux.ai.data.model.LicenseCategory
import com.acrux.ai.data.model.OpenSourceLicensesRegistry
import com.acrux.ai.data.model.OpenSourceNotice
import com.acrux.ai.ui.theme.AurenThemeTokens
import com.acrux.ai.ui.theme.JetBrainsMonoFontFamily
import com.acrux.ai.ui.theme.SpaceGroteskFontFamily

/**
 * Pure monochrome interactive Open Source Licenses screen.
 * Displays searchable, grouped notices for AcruX, the Qwen model, llama.cpp, libraries, and fonts.
 * Tapping any row opens the complete readable license text with one-tap copy.
 */
@Composable
fun OpenSourceLicensesScreen(
  onBack: () -> Unit,
  onNotify: (String) -> Unit = {},
  notices: List<OpenSourceNotice> = OpenSourceLicensesRegistry.ALL_NOTICES,
) {
  var selectedNotice by remember { mutableStateOf<OpenSourceNotice?>(null) }
  var query by remember { mutableStateOf("") }
  val context = LocalContext.current
  val tokens = AurenThemeTokens.colors

  BackHandler {
    if (selectedNotice != null) selectedNotice = null
    else onBack()
  }

  val filteredNotices =
    remember(query, notices) {
      val q = query.trim().lowercase()
      if (q.isEmpty()) notices
      else {
        notices.filter {
          it.name.lowercase().contains(q) ||
            it.licenseName.lowercase().contains(q) ||
            it.copyright.lowercase().contains(q) ||
            it.category.label.lowercase().contains(q)
        }
      }
    }

  val grouped =
    remember(filteredNotices) {
      LicenseCategory.entries.mapNotNull { cat ->
        val items = filteredNotices.filter { it.category == cat }
        if (items.isEmpty()) null else cat to items
      }
    }

  fun copyLicense(notice: OpenSourceNotice) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val payload =
      buildString {
        appendLine("${notice.name} (${notice.version}) — ${notice.licenseName}")
        appendLine(notice.copyright)
        appendLine(notice.sourceUrl)
        appendLine()
        append(notice.fullLicenseText)
      }
    cm?.setPrimaryClip(ClipData.newPlainText("${notice.name} License", payload))
    onNotify("Copied ${notice.name} license notice.")
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .statusBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).navigationBarsPadding()) {
      // Header bar
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = {
            if (selectedNotice != null) selectedNotice = null
            else onBack()
          },
          modifier = Modifier.testTag("licenses_back_button"),
        ) {
          Icon(
            Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "Back",
            tint = MaterialTheme.colorScheme.onBackground,
          )
        }
        Text(
          text = selectedNotice?.name ?: "Open source licenses",
          style =
            MaterialTheme.typography.titleLarge.copy(
              fontFamily = SpaceGroteskFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = if (selectedNotice != null) 18.sp else 21.sp,
            ),
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        selectedNotice?.let { notice ->
          IconButton(
            onClick = { copyLicense(notice) },
            modifier = Modifier.testTag("license_copy_button"),
          ) {
            Icon(
              painter = painterResource(R.drawable.ic_content_copy),
              contentDescription = "Copy license notice",
              tint = MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }

      HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)

      val current = selectedNotice
      if (current != null) {
        // Full license text reading view
        Column(
          modifier =
            Modifier.fillMaxSize()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 24.dp, vertical = 20.dp)
              .testTag("license_detail_view"),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "${current.licenseName.uppercase()}  ·  ${current.version.uppercase()}",
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 10.5.sp,
                  letterSpacing = 1.2.sp,
                ),
              color = tokens.mutedText,
            )
            Text(
              text = current.copyright,
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = current.summary,
              style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = current.sourceUrl,
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontFamily = JetBrainsMonoFontFamily,
                  fontSize = 11.sp,
                ),
              color = tokens.mutedText,
            )
          }

          HorizontalDivider(color = tokens.border, thickness = 1.dp)

          Text(
            text = current.fullLicenseText,
            style =
              MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.5.sp,
                lineHeight = 18.sp,
              ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
          )

          Spacer(Modifier.height(16.dp))
        }
      } else {
        // Searchable hairline-ruled license index
        LazyColumn(
          contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
          verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
          item {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = tokens.cardSurface,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Search,
                  contentDescription = null,
                  tint = tokens.mutedText,
                  modifier = Modifier.size(18.dp),
                )
                BasicTextField(
                  value = query,
                  onValueChange = { query = it },
                  singleLine = true,
                  textStyle =
                    MaterialTheme.typography.bodyMedium.copy(
                      color = MaterialTheme.colorScheme.onBackground,
                    ),
                  cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                  modifier = Modifier.weight(1f).padding(vertical = 12.dp).testTag("licenses_search_input"),
                  decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                      if (query.isEmpty()) {
                        Text(
                          text = "Filter by library or license…",
                          style = MaterialTheme.typography.bodyMedium,
                          color = tokens.mutedText,
                        )
                      }
                      inner()
                    }
                  },
                )
                if (query.isNotEmpty()) {
                  IconButton(onClick = { query = "" }) {
                    Icon(
                      imageVector = Icons.Outlined.Close,
                      contentDescription = "Clear search",
                      tint = tokens.mutedText,
                      modifier = Modifier.size(17.dp),
                    )
                  }
                }
              }
            }
          }

          if (grouped.isEmpty()) {
            item {
              Text(
                text = "No matching licenses found.",
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.mutedText,
                modifier = Modifier.padding(vertical = 24.dp),
              )
            }
          } else {
            grouped.forEach { (category, items) ->
              item(key = "header_${category.name}") {
                Column(modifier = Modifier.fillMaxWidth()) {
                  Text(
                    text = category.label.uppercase(),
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
                  items.forEachIndexed { idx, notice ->
                    Row(
                      modifier =
                        Modifier.fillMaxWidth()
                          .clickable { selectedNotice = notice }
                          .testTag("license_row_${notice.id}")
                          .padding(vertical = 14.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                          text = notice.name,
                          style =
                            MaterialTheme.typography.bodyLarge.copy(
                              fontWeight = FontWeight.Medium,
                              fontSize = 15.sp,
                            ),
                          color = MaterialTheme.colorScheme.onSurface,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                          text = notice.copyright,
                          style = MaterialTheme.typography.bodySmall,
                          color = tokens.mutedText,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      Text(
                        text = notice.licenseName,
                        style =
                          MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                          ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                      Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = tokens.mutedText,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    if (idx < items.lastIndex) {
                      HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
                    }
                  }
                  HorizontalDivider(color = tokens.border, thickness = 1.dp)
                }
              }
            }
          }
        }
      }
    }
  }
}
