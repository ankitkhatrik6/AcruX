package com.acrux.ai.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acrux.ai.R
import com.acrux.ai.data.model.EngineState
import com.acrux.ai.data.model.ModelSlot
import com.acrux.ai.ui.theme.AurenThemeTokens
import com.acrux.ai.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

/**
 * Sharp monochrome geometric AcruX diamond & 8-point star emblem drawn in Compose Canvas,
 * matching the Android adaptive launcher icon identically.
 */
@Composable
fun AcruXEmblem(
  modifier: Modifier = Modifier,
  size: Dp = 32.dp,
  pulse: Boolean = false,
  tint: Color = MaterialTheme.colorScheme.onBackground,
) {
  val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant
  val alpha =
    if (pulse) {
      val transition = rememberInfiniteTransition(label = "acrux_pulse")
      val value by
        transition.animateFloat(
          initialValue = 0.45f,
          targetValue = 1.0f,
          animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
          label = "acrux_alpha",
        )
      value
    } else {
      1f
    }

  Canvas(
    modifier = modifier.size(size).semantics { contentDescription = "AcruX emblem" }
  ) {
    val w = this.size.width
    val h = this.size.height
    val cx = w / 2f
    val cy = h / 2f
    val r = minOf(w, h) * 0.44f

    val diamond =
      Path().apply {
        moveTo(cx, cy - r)
        lineTo(cx + r, cy)
        lineTo(cx, cy + r)
        lineTo(cx - r, cy)
        close()
      }
    drawPath(
      path = diamond,
      color = tint.copy(alpha = 0.94f * alpha),
      style = Stroke(width = w * 0.062f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    val innerR = r * 0.56f
    val starColor = tint.copy(alpha = alpha)
    drawLine(starColor, Offset(cx, cy - innerR), Offset(cx, cy + innerR), strokeWidth = w * 0.054f, cap = StrokeCap.Round)
    drawLine(starColor, Offset(cx - innerR, cy), Offset(cx + innerR, cy), strokeWidth = w * 0.054f, cap = StrokeCap.Round)
    val diag = innerR * 0.58f
    drawLine(
      secondaryColor.copy(alpha = 0.72f * alpha),
      Offset(cx - diag, cy - diag),
      Offset(cx + diag, cy + diag),
      strokeWidth = w * 0.038f,
      cap = StrokeCap.Round,
    )
    drawLine(
      secondaryColor.copy(alpha = 0.72f * alpha),
      Offset(cx + diag, cy - diag),
      Offset(cx - diag, cy + diag),
      strokeWidth = w * 0.038f,
      cap = StrokeCap.Round,
    )
    drawCircle(color = tint.copy(alpha = alpha), radius = w * 0.068f, center = Offset(cx, cy))
  }
}

/**
 * Choreographed cold-launch AcruX emblem animation:
 * 1. Outer diamond draws cleanly with PathMeasure stroke trace.
 * 2. Star rays expand outward with spring easing.
 * 3. Center dot locks in and subtle scale pulse brings the emblem to rest.
 */
@Composable
fun AcruXAnimatedEmblem(
  modifier: Modifier = Modifier,
  size: Dp = 88.dp,
  playTrigger: Any = Unit,
  onAnimationFinished: () -> Unit = {},
) {
  val strokeColor = MaterialTheme.colorScheme.onBackground
  val secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant

  val diamondProgress = remember(playTrigger) { Animatable(0f) }
  val raysProgress = remember(playTrigger) { Animatable(0f) }
  val centerDot = remember(playTrigger) { Animatable(0f) }
  val scaleAnim = remember(playTrigger) { Animatable(0.9f) }

  LaunchedEffect(playTrigger) {
    val drawJob = launch {
      diamondProgress.animateTo(1f, tween(durationMillis = 520, easing = FastOutSlowInEasing))
    }
    val scaleJob = launch {
      scaleAnim.animateTo(
        1.04f,
        tween(durationMillis = 480, easing = FastOutSlowInEasing),
      )
      scaleAnim.animateTo(
        1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
      )
    }
    val raysJob = launch {
      kotlinx.coroutines.delay(220)
      raysProgress.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))
    }
    val dotJob = launch {
      kotlinx.coroutines.delay(340)
      centerDot.animateTo(1f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
    }
    drawJob.join()
    raysJob.join()
    dotJob.join()
    scaleJob.join()
    onAnimationFinished()
  }

  val pathMeasure = remember { PathMeasure() }
  val segmentPath = remember { Path() }

  Canvas(
    modifier =
      modifier
        .size(size)
        .graphicsLayer {
          scaleX = scaleAnim.value
          scaleY = scaleAnim.value
        }
        .semantics { contentDescription = "AcruX animated logo" }
  ) {
    val w = this.size.width
    val h = this.size.height
    val cx = w / 2f
    val cy = h / 2f
    val r = minOf(w, h) * 0.44f

    val diamond =
      Path().apply {
        moveTo(cx, cy - r)
        lineTo(cx + r, cy)
        lineTo(cx, cy + r)
        lineTo(cx - r, cy)
        close()
      }

    pathMeasure.setPath(diamond, forceClosed = true)
    segmentPath.reset()
    pathMeasure.getSegment(0f, pathMeasure.length * diamondProgress.value.coerceIn(0f, 1f), segmentPath, true)
    drawPath(
      path = segmentPath,
      color = strokeColor,
      style = Stroke(width = w * 0.05f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    val rayFrac = raysProgress.value.coerceIn(0f, 1.15f)
    if (rayFrac > 0.01f) {
      val innerR = r * 0.56f * rayFrac
      drawLine(
        color = strokeColor.copy(alpha = rayFrac.coerceIn(0f, 1f)),
        start = Offset(cx, cy - innerR),
        end = Offset(cx, cy + innerR),
        strokeWidth = w * 0.044f,
        cap = StrokeCap.Round,
      )
      drawLine(
        color = strokeColor.copy(alpha = rayFrac.coerceIn(0f, 1f)),
        start = Offset(cx - innerR, cy),
        end = Offset(cx + innerR, cy),
        strokeWidth = w * 0.044f,
        cap = StrokeCap.Round,
      )
      val diag = r * 0.56f * 0.58f * rayFrac
      val diagAlpha = (rayFrac * 0.72f).coerceIn(0f, 0.72f)
      drawLine(
        color = secondaryColor.copy(alpha = diagAlpha),
        start = Offset(cx - diag, cy - diag),
        end = Offset(cx + diag, cy + diag),
        strokeWidth = w * 0.03f,
        cap = StrokeCap.Round,
      )
      drawLine(
        color = secondaryColor.copy(alpha = diagAlpha),
        start = Offset(cx + diag, cy - diag),
        end = Offset(cx - diag, cy + diag),
        strokeWidth = w * 0.03f,
        cap = StrokeCap.Round,
      )
    }

    if (centerDot.value > 0.01f) {
      drawCircle(
        color = strokeColor.copy(alpha = centerDot.value),
        radius = w * 0.062f * centerDot.value,
        center = Offset(cx, cy),
      )
    }
  }
}

@Composable
fun ModelStatusPill(
  isLoaded: Boolean,
  engineState: EngineState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = AurenThemeTokens.colors
  val (label, dotColor) =
    when {
      isLoaded -> "Loaded · RAM" to tokens.success
      engineState is EngineState.Loading -> "Loading…" to MaterialTheme.colorScheme.primary
      engineState is EngineState.Downloading -> "${(engineState.progress * 100).toInt()}%" to tokens.warning
      engineState is EngineState.Ready -> "Ready · Offline" to tokens.success
      else -> "Install model" to tokens.warning
    }

  Surface(
    onClick = onClick,
    modifier = modifier.testTag("model_status_pill"),
    shape = RoundedCornerShape(100.dp),
    color = tokens.cardSurface,
    border = BorderStroke(1.dp, tokens.border),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      Box(modifier = Modifier.size(6.5.dp).clip(CircleShape).background(dotColor))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun SlotBadge(
  slot: ModelSlot,
  modifier: Modifier = Modifier,
) {
  val tokens = AurenThemeTokens.colors
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(6.dp),
    color = tokens.cardSurfaceStrong,
    border = BorderStroke(0.75.dp, tokens.border),
  ) {
    Text(
      text = slot.shortLabel,
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontFamily = JetBrainsMonoFontFamily,
          fontSize = 10.sp,
          fontWeight = FontWeight.Medium,
        ),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
      maxLines = 1,
    )
  }
}

@Composable
fun OfflinePrivacyBadge(modifier: Modifier = Modifier) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Icon(
      painter = painterResource(R.drawable.ic_cloud_off),
      contentDescription = null,
      modifier = Modifier.size(13.dp),
      tint = AurenThemeTokens.colors.mutedText,
    )
    Text(
      text = "On-device only · Zero cloud · No account",
      style = MaterialTheme.typography.labelSmall,
      color = AurenThemeTokens.colors.mutedText,
    )
  }
}

@Composable
fun EmptyStatePanel(
  @DrawableRes iconRes: Int,
  title: String,
  body: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val tokens = AurenThemeTokens.colors
  Column(
    modifier = modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 40.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      modifier = Modifier.size(28.dp),
      tint = tokens.mutedText,
    )
    Spacer(Modifier.height(16.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(6.dp))
    Text(
      text = body,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    if (actionLabel != null && onAction != null) {
      Spacer(Modifier.height(20.dp))
      Button(
        onClick = onAction,
        shape = RoundedCornerShape(10.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
      ) {
        Text(actionLabel)
      }
    }
  }
}

@Composable
fun InlineErrorBanner(
  message: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.error.copy(alpha = 0.08f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.32f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        painter = painterResource(R.drawable.ic_error_outline),
        contentDescription = "Error",
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
      )
      if (actionLabel != null && onAction != null) {
        TextButton(onClick = onAction) {
          Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
  Text(
    text = title.uppercase(),
    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp, fontWeight = FontWeight.SemiBold),
    color = AurenThemeTokens.colors.mutedText,
    modifier = modifier.padding(start = 2.dp, bottom = 8.dp),
  )
}

@Composable
fun ConfirmActionDialog(
  title: String,
  message: String,
  confirmLabel: String,
  isDestructive: Boolean = false,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val tokens = AurenThemeTokens.colors
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = tokens.dockSurface,
    shape = RoundedCornerShape(16.dp),
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = { Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
    confirmButton = {
      TextButton(onClick = onConfirm) {
        Text(
          text = confirmLabel,
          color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.SemiBold,
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    },
  )
}

@Composable
fun LocalHardwareNote(text: String, modifier: Modifier = Modifier) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      painter = painterResource(R.drawable.ic_memory),
      contentDescription = null,
      modifier = Modifier.size(16.dp),
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.width(0.dp))
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
