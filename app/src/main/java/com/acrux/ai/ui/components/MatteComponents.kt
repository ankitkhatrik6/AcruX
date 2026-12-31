package com.acrux.ai.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acrux.ai.ui.theme.AurenThemeTokens

/**
 * Clean flat opaque matte surface with crisp 1.dp hairline border (Linear-style).
 * Zero transparency, zero glass blur, zero prism gradients.
 */
@Composable
fun MatteCard(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 14.dp,
  backgroundColor: Color = AurenThemeTokens.colors.cardSurface,
  borderColor: Color = AurenThemeTokens.colors.border,
  borderWidth: Dp = 1.dp,
  onClick: (() -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  val shape = RoundedCornerShape(cornerRadius)
  if (onClick != null) {
    Surface(
      onClick = onClick,
      modifier = modifier,
      shape = shape,
      color = backgroundColor,
      border = BorderStroke(borderWidth, borderColor),
    ) {
      content()
    }
  } else {
    Surface(
      modifier = modifier,
      shape = shape,
      color = backgroundColor,
      border = BorderStroke(borderWidth, borderColor),
    ) {
      content()
    }
  }
}

data class MinimalDockItem(
  val route: String,
  val label: String,
  @DrawableRes val selectedRes: Int? = null,
  @DrawableRes val unselectedRes: Int? = null,
  val selectedIcon: ImageVector? = null,
  val unselectedIcon: ImageVector? = null,
  val testTag: String,
)

/**
 * Solid opaque matte floating navigation pill (NOT liquid glass).
 * Features a crisp 1.dp hairline border, soft elevation shadow, and subtle monochrome active capsule.
 */
@Composable
fun MinimalFloatingDock(
  items: List<MinimalDockItem>,
  selectedIndex: Int,
  onSelect: (MinimalDockItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = AurenThemeTokens.colors
  val dockShape = RoundedCornerShape(28.dp)

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.navigationBars)
        .padding(horizontal = 16.dp, vertical = 12.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier =
        Modifier
          .widthIn(max = 420.dp)
          .fillMaxWidth()
          .shadow(
            elevation = if (tokens.isDark) 14.dp else 10.dp,
            shape = dockShape,
            ambientColor = Color.Black.copy(alpha = if (tokens.isDark) 0.7f else 0.14f),
            spotColor = Color.Black.copy(alpha = if (tokens.isDark) 0.7f else 0.14f),
          ),
      shape = dockShape,
      color = tokens.dockSurface,
      border = BorderStroke(1.dp, tokens.border),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        items.forEachIndexed { index, item ->
          val selected = index == selectedIndex
          val pillBg by
            animateColorAsState(
              targetValue =
                if (selected) tokens.cardSurfaceStrong
                else Color.Transparent,
              animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
              label = "dock_pill_bg",
            )
          val tintColor by
            animateColorAsState(
              targetValue =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
              animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
              label = "dock_tint",
            )
          val interaction = remember { MutableInteractionSource() }

          Column(
            modifier =
              Modifier
                .weight(1f)
                .height(50.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(pillBg)
                .clickable(
                  interactionSource = interaction,
                  indication = null,
                  onClick = { onSelect(item) },
                )
                .testTag(item.testTag),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            val res = if (selected) item.selectedRes else item.unselectedRes
            val vec = if (selected) item.selectedIcon else item.unselectedIcon
            if (res != null) {
              Icon(
                painter = painterResource(res),
                contentDescription = item.label,
                tint = tintColor,
                modifier = Modifier.size(20.dp),
              )
            } else if (vec != null) {
              Icon(
                imageVector = vec,
                contentDescription = item.label,
                tint = tintColor,
                modifier = Modifier.size(20.dp),
              )
            }
            Text(
              text = item.label,
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontSize = 10.5.sp,
                  fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                  letterSpacing = 0.1.sp,
                ),
              color = tintColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(top = 2.dp),
            )
          }
        }
      }
    }
  }
}
