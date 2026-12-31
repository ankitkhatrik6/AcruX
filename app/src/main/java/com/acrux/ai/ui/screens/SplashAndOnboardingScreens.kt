package com.acrux.ai.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acrux.ai.data.model.EngineState
import com.acrux.ai.data.model.ModelDownloadManager
import com.acrux.ai.data.model.SlotModelUiState
import com.acrux.ai.ui.components.AcruXAnimatedEmblem
import com.acrux.ai.ui.components.AcruXEmblem
import com.acrux.ai.ui.theme.AurenThemeTokens
import com.acrux.ai.ui.theme.JetBrainsMonoFontFamily
import com.acrux.ai.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pure monochrome editorial launch screen featuring the restored stroke-trace
 * geometric diamond-and-star emblem on a flat gallery canvas.
 */
@Composable
fun SplashScreen(
  initialized: Boolean,
  onReady: () -> Unit,
) {
  val tokens = AurenThemeTokens.colors
  var animationDone by remember { mutableStateOf(false) }
  val wordmarkAlpha = remember { Animatable(0f) }
  val wordmarkOffset = remember { Animatable(12f) }

  LaunchedEffect(Unit) {
    delay(440)
    launch { wordmarkAlpha.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
    launch { wordmarkOffset.animateTo(0f, tween(380, easing = FastOutSlowInEasing)) }
  }

  LaunchedEffect(initialized, animationDone) {
    if (initialized && animationDone) {
      delay(220)
      onReady()
    }
  }

  Box(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
      AcruXAnimatedEmblem(
        size = 90.dp,
        onAnimationFinished = { animationDone = true },
      )
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
          Modifier.graphicsLayer {
            alpha = wordmarkAlpha.value
            translationY = wordmarkOffset.value
          },
      ) {
        Text(
          text = "AcruX",
          style =
            MaterialTheme.typography.displaySmall.copy(
              fontFamily = SpaceGroteskFontFamily,
              letterSpacing = 4.sp,
              fontWeight = FontWeight.SemiBold,
            ),
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "PRIVATE ON-DEVICE INTELLIGENCE",
          style =
            MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 10.sp,
              letterSpacing = 1.6.sp,
            ),
          color = tokens.mutedText,
        )
      }
    }
  }
}

/**
 * 3-slide pure monochrome editorial Onboarding on an open canvas with architectural line art,
 * oversized mono indices, crisp hairline rules, and zero nested boxes or gradient glows.
 */
@Composable
fun OnboardingScreen(
  modelState: SlotModelUiState,
  isOnline: Boolean,
  onDownload: () -> Unit,
  onPauseDownload: () -> Unit,
  onFinish: () -> Unit,
  onSkip: () -> Unit,
) {
  val tokens = AurenThemeTokens.colors
  val pageCount = 3
  val pagerState = rememberPagerState(pageCount = { pageCount })
  val scope = rememberCoroutineScope()
  val isLastPage = pagerState.currentPage == pageCount - 1

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .statusBarsPadding()
        .navigationBarsPadding(),
    contentAlignment = Alignment.Center,
  ) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 560.dp)) {
      // Minimal header bar with matched logo size & Skip
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          AcruXEmblem(size = 24.dp, tint = MaterialTheme.colorScheme.onBackground)
          Text(
            text = "AcruX",
            style =
              MaterialTheme.typography.titleLarge.copy(
                fontFamily = SpaceGroteskFontFamily,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.SemiBold,
              ),
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
        TextButton(
          onClick = onSkip,
          modifier = Modifier.testTag("onboarding_skip_button"),
        ) {
          Text(
            text = "Skip",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Razor-thin hairline step indicator
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        repeat(pageCount) { index ->
          val active = index == pagerState.currentPage
          val passed = index < pagerState.currentPage
          val barWidth by
            animateDpAsState(
              targetValue = if (active) 36.dp else 14.dp,
              animationSpec = tween(260, easing = FastOutSlowInEasing),
              label = "onboard_bar_w",
            )
          Box(
            modifier =
              Modifier.height(2.dp)
                .width(barWidth)
                .clip(CircleShape)
                .background(
                  when {
                    active -> MaterialTheme.colorScheme.primary
                    passed -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> tokens.border
                  }
                )
          )
        }
        Spacer(Modifier.weight(1f))
        Text(
          text = "0${pagerState.currentPage + 1} / 0$pageCount",
          style =
            MaterialTheme.typography.labelSmall.copy(
              fontFamily = JetBrainsMonoFontFamily,
              letterSpacing = 0.8.sp,
            ),
          color = tokens.mutedText,
        )
      }

      HorizontalPager(
        state = pagerState,
        pageSpacing = 28.dp,
        modifier = Modifier.weight(1f).fillMaxWidth(),
      ) { page ->
        when (page) {
          0 -> IntroSlide()
          1 -> PrivacySlide()
          else ->
            ModelSetupSlide(
              modelState = modelState,
              isOnline = isOnline,
              onDownload = onDownload,
              onPause = onPauseDownload,
            )
        }
      }

      // Open bottom action bar separated only by a quiet top hairline
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = {
            if (isLastPage) onFinish()
            else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
          },
          modifier =
            Modifier.fillMaxWidth()
              .height(52.dp)
              .testTag(if (isLastPage) "onboarding_enter_button" else "onboarding_next_button"),
          shape = CircleShape,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
          Text(
            text =
              when {
                !isLastPage -> "Next"
                modelState.isInstalled -> "Get started"
                else -> "Continue"
              },
            style =
              MaterialTheme.typography.titleSmall.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                letterSpacing = 0.2.sp,
              ),
          )
        }

        if (pagerState.currentPage > 0) {
          Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(
              onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
            ) {
              Text(
                text = "Back",
                style = MaterialTheme.typography.labelLarge,
                color = tokens.mutedText,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun IntroSlide() {
  val tokens = AurenThemeTokens.colors
  Column(
    modifier =
      Modifier.fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    // Open architectural line-art canvas — no surrounding box, no gradient wash
    Box(
      modifier = Modifier.fillMaxWidth().height(210.dp),
      contentAlignment = Alignment.Center,
    ) {
      OrbitEmblemArtwork()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text(
        text = "01  —  ON-DEVICE",
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.6.sp,
          ),
        color = tokens.mutedText,
      )
      Text(
        text = "Private intelligence that lives on your phone.",
        style =
          MaterialTheme.typography.headlineLarge.copy(
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 31.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.9).sp,
          ),
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = "One unified workspace for everyday questions, writing, local documents, and coding — running completely offline with no accounts or waiting queues.",
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 23.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    HorizontalDivider(color = tokens.border, thickness = 1.dp)

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "UNIFIED CHAT & CODE",
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            letterSpacing = 1.sp,
          ),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text("·", color = tokens.mutedText)
      Text(
        text = "COOL / BALANCED / FAST",
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            letterSpacing = 1.sp,
          ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun PrivacySlide() {
  val tokens = AurenThemeTokens.colors
  Column(
    modifier =
      Modifier.fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(22.dp),
  ) {
    Box(
      modifier = Modifier.fillMaxWidth().height(200.dp),
      contentAlignment = Alignment.Center,
    ) {
      PrivacyVaultArtwork()
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(
        text = "02  —  PRIVACY",
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.6.sp,
          ),
        color = tokens.mutedText,
      )
      Text(
        text = "Nothing leaves your device.",
        style =
          MaterialTheme.typography.headlineLarge.copy(
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 31.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.9).sp,
          ),
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = "Every conversation, pinned thread, and attached file stays strictly inside app-private storage.",
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 23.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    // Unboxed hairline-ruled editorial rows directly on the open canvas
    Column(modifier = Modifier.fillMaxWidth()) {
      HorizontalDivider(color = tokens.border, thickness = 1.dp)
      PrivacyPointRow("01", "No cloud servers or inference APIs")
      HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
      PrivacyPointRow("02", "No accounts, tracking, or analytics")
      HorizontalDivider(color = tokens.borderSubtle, thickness = 1.dp)
      PrivacyPointRow("03", "AcruX by Auren · Crafted by Ankit Khatri KC")
      HorizontalDivider(color = tokens.border, thickness = 1.dp)
    }
  }
}

@Composable
private fun ModelSetupSlide(
  modelState: SlotModelUiState,
  isOnline: Boolean,
  onDownload: () -> Unit,
  onPause: () -> Unit,
) {
  val tokens = AurenThemeTokens.colors
  val desc = modelState.descriptor
  Column(
    modifier =
      Modifier.fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    Box(
      modifier = Modifier.fillMaxWidth().height(186.dp),
      contentAlignment = Alignment.Center,
    ) {
      NeuralCoreArtwork()
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = "03  —  LOCAL MODEL",
        style =
          MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.6.sp,
          ),
        color = tokens.mutedText,
      )
      Text(
        text = "Set up your local model.",
        style =
          MaterialTheme.typography.headlineLarge.copy(
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 31.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.9).sp,
          ),
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = "Download once now, or skip and install anytime from Settings.",
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    if (!isOnline) {
      Text(
        text = "Offline — connect once when ready to download.",
        style = MaterialTheme.typography.bodySmall,
        color = tokens.warning,
      )
    }

    // Open hairline-ruled model spec strip — no enclosing card box
    Column(modifier = Modifier.fillMaxWidth()) {
      HorizontalDivider(color = tokens.border, thickness = 1.dp)
      Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = desc.modelName,
            style =
              MaterialTheme.typography.titleLarge.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 19.sp,
                letterSpacing = (-0.2).sp,
              ),
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "${desc.quantization} · ${ModelDownloadManager.formatBytes(desc.expectedBytes)}",
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Text(
          text = "Unified model for everyday questions, writing, documents, and coding.",
          style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
          color = tokens.mutedText,
        )

        when (val st = modelState.engineState) {
          is EngineState.Downloading -> {
            LinearProgressIndicator(
              progress = { st.progress },
              modifier = Modifier.fillMaxWidth().height(2.dp).clip(CircleShape),
              color = MaterialTheme.colorScheme.primary,
              trackColor = tokens.border,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "${ModelDownloadManager.formatBytes(st.bytesDownloaded)} of ${ModelDownloadManager.formatBytes(st.totalBytes)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = tokens.mutedText,
              )
              TextButton(onClick = if (st.paused) onDownload else onPause) {
                Text(
                  text = if (st.paused) "Resume" else "Pause",
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
          is EngineState.Verifying -> {
            LinearProgressIndicator(
              progress = { st.progress },
              modifier = Modifier.fillMaxWidth().height(2.dp).clip(CircleShape),
              color = MaterialTheme.colorScheme.primary,
              trackColor = tokens.border,
            )
            Text("Verifying file integrity", style = MaterialTheme.typography.labelSmall, color = tokens.mutedText)
          }
          is EngineState.Installing -> {
            LinearProgressIndicator(
              modifier = Modifier.fillMaxWidth().height(2.dp).clip(CircleShape),
              color = MaterialTheme.colorScheme.primary,
              trackColor = tokens.border,
            )
            Text("Finishing setup", style = MaterialTheme.typography.labelSmall, color = tokens.mutedText)
          }
          is EngineState.Ready -> {
            Text(
              text = "Installed and ready offline",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = tokens.success,
            )
          }
          is EngineState.Error -> {
            Text(st.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = onDownload) {
              Text("Retry", color = MaterialTheme.colorScheme.primary)
            }
          }
          else -> {
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
              onClick = onDownload,
              shape = CircleShape,
              border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("onboarding_download_model"),
            ) {
              Text(
                text = "Download (${ModelDownloadManager.formatBytes(desc.expectedBytes)})",
                style =
                  MaterialTheme.typography.labelLarge.copy(
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                  ),
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
      HorizontalDivider(color = tokens.border, thickness = 1.dp)
    }
  }
}

/**
 * Slide 01 architectural line art: open-canvas crosshair, registration ticks,
 * dashed diamond orbit, and restored geometric AcruX mark.
 */
@Composable
private fun OrbitEmblemArtwork() {
  val ink = MaterialTheme.colorScheme.onBackground
  val secondary = MaterialTheme.colorScheme.onSurfaceVariant
  val rule = AurenThemeTokens.colors.border

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width / 2f
      val cy = size.height / 2f

      // Minimal registration grid ticks spanning open canvas
      val halfSpanX = minOf(size.width * 0.46f, 165.dp.toPx())
      val halfSpanY = minOf(size.height * 0.44f, 88.dp.toPx())
      drawLine(rule, Offset(cx - halfSpanX, cy), Offset(cx + halfSpanX, cy), 1.dp.toPx())
      drawLine(rule, Offset(cx, cy - halfSpanY), Offset(cx, cy + halfSpanY), 1.dp.toPx())

      // Outer dashed diamond orbit
      val outerR = 78.dp.toPx()
      val outerDiamond =
        Path().apply {
          moveTo(cx, cy - outerR)
          lineTo(cx + outerR, cy)
          lineTo(cx, cy + outerR)
          lineTo(cx - outerR, cy)
          close()
        }
      drawPath(
        outerDiamond,
        color = secondary.copy(alpha = 0.45f),
        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 9f))),
      )

      // Inner crisp architectural diamond frame
      val innerR = 54.dp.toPx()
      val innerDiamond =
        Path().apply {
          moveTo(cx, cy - innerR)
          lineTo(cx + innerR, cy)
          lineTo(cx, cy + innerR)
          lineTo(cx - innerR, cy)
          close()
        }
      drawPath(innerDiamond, color = ink.copy(alpha = 0.8f), style = Stroke(width = 1.2.dp.toPx()))

      // Cardinal drafting ticks
      val tick = 4.dp.toPx()
      drawLine(ink, Offset(cx, cy - outerR - tick), Offset(cx, cy - outerR + tick), 1.2.dp.toPx())
      drawLine(ink, Offset(cx, cy + outerR - tick), Offset(cx, cy + outerR + tick), 1.2.dp.toPx())
      drawLine(ink, Offset(cx - outerR - tick, cy), Offset(cx - outerR + tick, cy), 1.2.dp.toPx())
      drawLine(ink, Offset(cx + outerR - tick, cy), Offset(cx + outerR + tick, cy), 1.2.dp.toPx())
    }
    AcruXEmblem(size = 50.dp, tint = ink)
  }
}

/**
 * Slide 02 architectural line art: pure monochrome containment shield & minimal padlock
 * suspended inside disconnected dashed perimeter rings.
 */
@Composable
private fun PrivacyVaultArtwork() {
  val ink = MaterialTheme.colorScheme.onBackground
  val secondary = MaterialTheme.colorScheme.onSurfaceVariant
  val rule = AurenThemeTokens.colors.border

  Canvas(modifier = Modifier.fillMaxSize()) {
    val cx = size.width / 2f
    val cy = size.height / 2f

    // Full-width subtle architectural datum line
    val spanX = minOf(size.width * 0.46f, 165.dp.toPx())
    drawLine(rule, Offset(cx - spanX, cy), Offset(cx + spanX, cy), 1.dp.toPx())

    // Disconnected outer dashed boundary ring
    drawCircle(
      color = secondary.copy(alpha = 0.5f),
      radius = 80.dp.toPx(),
      center = Offset(cx, cy),
      style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))),
    )
    drawCircle(
      color = rule,
      radius = 62.dp.toPx(),
      center = Offset(cx, cy),
      style = Stroke(width = 1.dp.toPx()),
    )

    // Geometric shield outline (pure stroke — no tinted fill)
    val sw = 38.dp.toPx()
    val sh = 46.dp.toPx()
    val shield =
      Path().apply {
        moveTo(cx, cy - sh)
        lineTo(cx + sw, cy - sh * 0.62f)
        lineTo(cx + sw * 0.86f, cy + sh * 0.22f)
        quadraticTo(cx + sw * 0.5f, cy + sh * 0.72f, cx, cy + sh)
        quadraticTo(cx - sw * 0.5f, cy + sh * 0.72f, cx - sw * 0.86f, cy + sh * 0.22f)
        lineTo(cx - sw, cy - sh * 0.62f)
        close()
      }
    drawPath(
      shield,
      color = ink,
      style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // Minimal geometric lock
    val bodyW = 24.dp.toPx()
    val bodyH = 18.dp.toPx()
    drawRoundRect(
      color = ink,
      topLeft = Offset(cx - bodyW / 2f, cy - 2.dp.toPx()),
      size = Size(bodyW, bodyH),
      cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
      style = Stroke(width = 1.5.dp.toPx()),
    )
    val shackleR = 7.dp.toPx()
    drawArc(
      color = ink,
      startAngle = 180f,
      sweepAngle = 180f,
      useCenter = false,
      topLeft = Offset(cx - shackleR, cy - 11.dp.toPx()),
      size = Size(shackleR * 2f, shackleR * 2f),
      style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
    )
    drawCircle(ink, radius = 2.dp.toPx(), center = Offset(cx, cy + 7.dp.toPx()))
  }
}

/**
 * Slide 03 architectural line art: stacked isometric wafer planes rendered strictly
 * with crisp monochrome hairlines and a single solid core point.
 */
@Composable
private fun NeuralCoreArtwork() {
  val ink = MaterialTheme.colorScheme.onBackground
  val secondary = MaterialTheme.colorScheme.onSurfaceVariant
  val rule = AurenThemeTokens.colors.border
  val surfaceBg = MaterialTheme.colorScheme.background

  Canvas(modifier = Modifier.fillMaxSize()) {
    val cx = size.width / 2f
    val cy = size.height / 2f + 4.dp.toPx()
    val halfW = 68.dp.toPx()
    val halfH = 26.dp.toPx()
    val gap = 20.dp.toPx()

    // Base horizon line
    val spanX = minOf(size.width * 0.46f, 165.dp.toPx())
    drawLine(rule, Offset(cx - spanX, cy + gap), Offset(cx + spanX, cy + gap), 1.dp.toPx())

    // Draw 3 crisp stacked diamond wafer layers from bottom to top
    for (layer in 0..2) {
      val oy = cy + (1 - layer) * gap
      val isTop = layer == 2
      val plate =
        Path().apply {
          moveTo(cx, oy - halfH)
          lineTo(cx + halfW, oy)
          lineTo(cx, oy + halfH)
          lineTo(cx - halfW, oy)
          close()
        }
      drawPath(plate, color = surfaceBg)
      drawPath(
        plate,
        color = if (isTop) ink else secondary.copy(alpha = if (layer == 1) 0.65f else 0.35f),
        style = Stroke(width = if (isTop) 1.5.dp.toPx() else 1.1.dp.toPx(), join = StrokeJoin.Round),
      )
    }

    // Center core point + hairline ring on top wafer
    val topY = cy - gap
    drawCircle(ink, radius = 3.5.dp.toPx(), center = Offset(cx, topY))
    drawCircle(
      secondary.copy(alpha = 0.55f),
      radius = 12.dp.toPx(),
      center = Offset(cx, topY),
      style = Stroke(width = 1.dp.toPx()),
    )

    // Fine vertical corner interconnects
    drawLine(rule, Offset(cx - halfW, cy - gap), Offset(cx - halfW, cy + gap), 1.dp.toPx())
    drawLine(rule, Offset(cx + halfW, cy - gap), Offset(cx + halfW, cy + gap), 1.dp.toPx())
  }
}

@Composable
private fun PrivacyPointRow(index: String, text: String) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 15.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = index,
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Medium,
        ),
      color = AurenThemeTokens.colors.mutedText,
    )
    Text(
      text = text,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onBackground,
    )
  }
}
