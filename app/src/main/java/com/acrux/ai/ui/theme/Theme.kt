package com.acrux.ai.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.acrux.ai.data.model.ThemePreference

@Immutable
data class AurenExtendedColors(
  val background: Color,
  val surfaceElevated: Color,
  val cardSurface: Color,
  val cardSurfaceStrong: Color,
  val dockSurface: Color,
  val border: Color,
  val borderSubtle: Color,
  val userBubble: Color,
  val userBubbleBorder: Color,
  val accentSoft: Color,
  val accentGlow: Color,
  val mutedText: Color,
  val success: Color,
  val warning: Color,
  val codeAccent: Color,
  val codeBackground: Color,
  val codeHeader: Color,
  val codeKeyword: Color,
  val codePreprocessor: Color,
  val codeType: Color,
  val codeFunction: Color,
  val codeString: Color,
  val codeHeaderInclude: Color,
  val codeComment: Color,
  val codeNumber: Color,
  val isDark: Boolean,
)

private val DarkExtended =
  AurenExtendedColors(
    background = MatteBlackBackground,
    surfaceElevated = MatteElevatedDark,
    cardSurface = MatteCardDark,
    cardSurfaceStrong = MatteSurfaceHighDark,
    dockSurface = MatteDockDark,
    border = MatteBorderDark,
    borderSubtle = MatteBorderSubtleDark,
    userBubble = UserBubbleDark,
    userBubbleBorder = UserBubbleBorderDark,
    accentSoft = InkContainerDark,
    accentGlow = Color.Transparent,
    mutedText = MutedDark,
    success = StatusReadyDark,
    warning = AmberDark,
    codeAccent = CodeAccentDark,
    codeBackground = CodeBgDark,
    codeHeader = CodeHeaderDark,
    codeKeyword = CodeKeywordDark,
    codePreprocessor = CodePreprocessorDark,
    codeType = CodeTypeDark,
    codeFunction = CodeFunctionDark,
    codeString = CodeStringDark,
    codeHeaderInclude = CodeHeaderIncludeDark,
    codeComment = CodeCommentDark,
    codeNumber = CodeNumberDark,
    isDark = true,
  )

private val LightExtended =
  AurenExtendedColors(
    background = MatteLightBackground,
    surfaceElevated = MatteElevatedLight,
    cardSurface = MatteCardLight,
    cardSurfaceStrong = MatteSurfaceHighLight,
    dockSurface = MatteDockLight,
    border = MatteBorderLight,
    borderSubtle = MatteBorderSubtleLight,
    userBubble = UserBubbleLight,
    userBubbleBorder = UserBubbleBorderLight,
    accentSoft = InkContainerLight,
    accentGlow = Color.Transparent,
    mutedText = MutedLight,
    success = StatusReadyLight,
    warning = AmberLight,
    codeAccent = CodeAccentLight,
    codeBackground = CodeBgLight,
    codeHeader = CodeHeaderLight,
    codeKeyword = CodeKeywordLight,
    codePreprocessor = CodePreprocessorLight,
    codeType = CodeTypeLight,
    codeFunction = CodeFunctionLight,
    codeString = CodeStringLight,
    codeHeaderInclude = CodeHeaderIncludeLight,
    codeComment = CodeCommentLight,
    codeNumber = CodeNumberLight,
    isDark = false,
  )

val LocalAurenColors = staticCompositionLocalOf { DarkExtended }

private val AurenDarkScheme =
  darkColorScheme(
    primary = InkPrimaryDark,
    onPrimary = OnInkDark,
    primaryContainer = InkContainerDark,
    onPrimaryContainer = PearlPrimaryDark,
    secondary = NeutralSecondaryDark,
    onSecondary = MatteBlackBackground,
    secondaryContainer = MatteSurfaceHighDark,
    onSecondaryContainer = PearlPrimaryDark,
    tertiary = StatusReadyDark,
    onTertiary = MatteBlackBackground,
    background = MatteBlackBackground,
    onBackground = PearlPrimaryDark,
    surface = MatteElevatedDark,
    onSurface = PearlPrimaryDark,
    surfaceVariant = MatteCardDark,
    onSurfaceVariant = NeutralSecondaryDark,
    surfaceContainerLowest = MatteBlackBackground,
    surfaceContainerLow = MatteElevatedDark,
    surfaceContainer = MatteCardDark,
    surfaceContainerHigh = MatteDockDark,
    surfaceContainerHighest = MatteSurfaceHighDark,
    outline = MatteBorderDark,
    outlineVariant = MatteBorderSubtleDark,
    error = RoseDark,
    onError = MatteBlackBackground,
  )

private val AurenLightScheme =
  lightColorScheme(
    primary = InkPrimaryLight,
    onPrimary = OnInkLight,
    primaryContainer = InkContainerLight,
    onPrimaryContainer = GraphitePrimaryLight,
    secondary = NeutralSecondaryLight,
    onSecondary = MatteLightBackground,
    secondaryContainer = MatteSurfaceHighLight,
    onSecondaryContainer = GraphitePrimaryLight,
    tertiary = StatusReadyLight,
    onTertiary = MatteLightBackground,
    background = MatteLightBackground,
    onBackground = GraphitePrimaryLight,
    surface = MatteElevatedLight,
    onSurface = GraphitePrimaryLight,
    surfaceVariant = MatteSurfaceHighLight,
    onSurfaceVariant = NeutralSecondaryLight,
    surfaceContainerLowest = MatteLightBackground,
    surfaceContainerLow = MatteElevatedLight,
    surfaceContainer = MatteCardLight,
    surfaceContainerHigh = MatteSurfaceHighLight,
    surfaceContainerHighest = MatteSurfaceHighLight,
    outline = MatteBorderLight,
    outlineVariant = MatteBorderSubtleLight,
    error = RoseLight,
    onError = MatteLightBackground,
  )

val AurenShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
  )

@Composable
fun AurenTheme(
  themePreference: ThemePreference = ThemePreference.DARK,
  content: @Composable () -> Unit,
) {
  val useDark =
    when (themePreference) {
      ThemePreference.DARK -> true
      ThemePreference.LIGHT -> false
      ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
  val scheme = if (useDark) AurenDarkScheme else AurenLightScheme
  val extended = if (useDark) DarkExtended else LightExtended

  CompositionLocalProvider(LocalAurenColors provides extended) {
    MaterialTheme(
      colorScheme = scheme,
      typography = AurenTypography,
      shapes = AurenShapes,
      content = content,
    )
  }
}

object AurenThemeTokens {
  val colors: AurenExtendedColors
    @Composable get() = LocalAurenColors.current
}
