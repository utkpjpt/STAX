package com.music.stax.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.music.stax.R
import com.music.stax.data.settings.AppFont
import com.music.stax.data.settings.DarkShade
import com.music.stax.data.settings.LightShade
import kotlinx.coroutines.flow.MutableStateFlow

object DynamicThemeState {
    val seedColor = MutableStateFlow<Color?>(null)
}

// Apple Music's signature red. No longer the primary accent, but kept for the
// spots (Replay's rank badge) that want that specific red regardless of theme.
val AccentRed = Color(0xFFFA2D48)

private val DarkColors = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF0D0D0F),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1C1C1E),
    onSurfaceVariant = Color(0xFF8E8E93),
    outline = Color(0xFF2C2C2E),
)

private val LightColors = lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.White,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color(0xFFF7F7F9),
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFF2F2F7),
    onSurfaceVariant = Color(0xFF6E6E73),
    outline = Color(0xFFE5E5EA),
)

/**
 * SF Pro Display, the face Apple Music itself is set in, drawn one weight
 * lighter than it is asked for.
 *
 * Measured against Apple Music's own screens, every weight here came out a
 * cut heavier than the same text there: its titles are Semibold where these
 * asked for Bold, its metadata Medium where these asked for Semibold. The
 * shift is made once, in the family, so it reaches the type scale and every
 * weight set in place alike and keeps the steps between them: Heavy draws
 * Bold, Bold draws Semibold, Semibold draws Medium, Medium draws Regular.
 * Regular stays Regular — no lighter cut is bundled, and Apple's body text is
 * Regular too. A FontWeight in this app therefore names the step it sits at in
 * the scale, not the cut it draws.
 *
 * Compose synthesises nothing, so a weight outside these falls back to the
 * nearest one listed.
 */
val SFProDisplay = FontFamily(
    Font(R.font.sf_pro_display_regular, FontWeight.W400),
    Font(R.font.sf_pro_display_regular, FontWeight.W500),
    Font(R.font.sf_pro_display_medium, FontWeight.W600),
    Font(R.font.sf_pro_display_semibold, FontWeight.W700),
    Font(R.font.sf_pro_display_bold, FontWeight.W800),
)

/*
 * Letter spacing measured off Apple Music's own screens: the spacing the
 * bundled Display cut needs, at the weight it draws, to set a line to the
 * width Apple sets it. Apple sets text under 20pt in SF Pro Text, which is
 * spaced looser than Display, so the small sizes open up — about +0.25 to
 * +0.4 at 12 to 14 — and the spacing closes as the size grows, to just under
 * nothing for semibold titles at 18 to 24. The large titles had nothing to
 * measure against and follow the same trend.
 */
private val StaxTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 34.sp, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 24.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 21.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 18.sp, letterSpacing = 0.02.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 18.sp, letterSpacing = 0.15.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 16.sp, letterSpacing = 0.2.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 13.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 12.sp, letterSpacing = 0.25.sp),
).withFamily(SFProDisplay)

/**
 * SF Pro Display as the app first shipped it, before [SFProDisplay] moved every
 * weight a cut lighter: each weight draws its own cut, Heavy included. Kept for
 * [AppFont.LEGACY].
 */
val SFProDisplayLegacy = FontFamily(
    Font(R.font.sf_pro_display_regular, FontWeight.W400),
    Font(R.font.sf_pro_display_medium, FontWeight.W500),
    Font(R.font.sf_pro_display_semibold, FontWeight.W600),
    Font(R.font.sf_pro_display_bold, FontWeight.W700),
    Font(R.font.sf_pro_display_heavy, FontWeight.W800),
)

// Heavy, tight typography — the original scale [AppFont.LEGACY] restores.
private val LegacyTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 34.sp, letterSpacing = (-0.8).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp, letterSpacing = (-0.7).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 24.sp, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 21.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 18.sp, letterSpacing = (-0.15).sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 18.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 16.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 13.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 12.sp),
).withFamily(SFProDisplayLegacy)

/** Applies [family] to every style in the scale, so nothing is left on Roboto. */
private fun Typography.withFamily(family: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
)

private fun darkSchemeFor(shade: DarkShade) = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    background = Color(shade.bgHex),
    onBackground = Color.White,
    surface = Color(shade.surfaceHex),
    onSurface = Color.White,
    surfaceVariant = Color(shade.variantHex),
    onSurfaceVariant = Color(0xFFA8A8B0),
    outline = Color(shade.outlineHex),
)

private fun lightSchemeFor(shade: LightShade) = lightColorScheme(
    primary = Color(0xFF141416),
    onPrimary = Color.White,
    background = Color(shade.bgHex),
    onBackground = Color(0xFF141416),
    surface = Color(shade.surfaceHex),
    onSurface = Color(0xFF141416),
    surfaceVariant = Color(shade.variantHex),
    onSurfaceVariant = Color(0xFF5C5C62),
    outline = Color(shade.outlineHex),
)

@Composable
fun StaxTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    font: AppFont = AppFont.DEFAULT,
    lightShade: LightShade = LightShade.IVORY,
    darkShade: DarkShade = DarkShade.PANTHER,
    dynamicSeedColor: Color? = null,
    expressiveDynamic: Boolean = false,
    content: @Composable () -> Unit,
) {
    val targetScheme = if (dynamicSeedColor != null) {
        buildDynamicColorScheme(darkTheme, dynamicSeedColor, expressiveDynamic)
    } else {
        if (darkTheme) darkSchemeFor(darkShade) else lightSchemeFor(lightShade)
    }
    val animSpec = tween<Color>(durationMillis = 450)
    val primary by animateColorAsState(targetScheme.primary, animSpec, label = "primary")
    val onPrimary by animateColorAsState(targetScheme.onPrimary, animSpec, label = "onPrimary")
    val secondary by animateColorAsState(targetScheme.secondary, animSpec, label = "secondary")
    val background by animateColorAsState(targetScheme.background, animSpec, label = "background")
    val surface by animateColorAsState(targetScheme.surface, animSpec, label = "surface")
    val surfaceVariant by animateColorAsState(targetScheme.surfaceVariant, animSpec, label = "surfaceVariant")

    val animatedScheme = targetScheme.copy(
        primary = primary,
        onPrimary = onPrimary,
        secondary = secondary,
        background = background,
        surface = surface,
        surfaceVariant = surfaceVariant,
    )

    MaterialTheme(
        colorScheme = animatedScheme,
        typography = when (font) {
            AppFont.DEFAULT -> StaxTypography
            AppFont.LEGACY -> LegacyTypography
        },
        content = content,
    )
}

private fun buildDynamicColorScheme(
    darkTheme: Boolean,
    seed: Color,
    expressive: Boolean,
): ColorScheme {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed.toArgb(), hsl)
    val hue = hsl[0]
    val sat = hsl[1].coerceIn(0.25f, 1f)

    return if (darkTheme) {
        val primaryColor = Color(ColorUtils.HSLToColor(floatArrayOf(hue, if (expressive) (sat * 1.15f).coerceAtMost(0.95f) else (sat * 0.75f).coerceAtMost(0.75f), if (expressive) 0.72f else 0.78f)))
        val secondaryColor = Color(ColorUtils.HSLToColor(floatArrayOf((hue + 35f) % 360f, if (expressive) 0.85f else 0.55f, 0.70f)))
        val bgColor = Color(ColorUtils.HSLToColor(floatArrayOf(hue, if (expressive) 0.32f else 0.14f, if (expressive) 0.07f else 0.04f)))
        val surfaceColor = Color(ColorUtils.HSLToColor(floatArrayOf(hue, if (expressive) 0.34f else 0.16f, if (expressive) 0.11f else 0.07f)))
        val variantColor = Color(ColorUtils.HSLToColor(floatArrayOf(hue, if (expressive) 0.36f else 0.18f, if (expressive) 0.17f else 0.12f)))
        val outlineColor = Color(ColorUtils.HSLToColor(floatArrayOf(hue, if (expressive) 0.28f else 0.14f, 0.24f)))
        darkColorScheme(
            primary = primaryColor,
            onPrimary = if (primaryColor.luminance() > 0.5f) Color.Black else Color.White,
            secondary = secondaryColor,
            background = bgColor,
            onBackground = Color.White,
            surface = surfaceColor,
            onSurface = Color.White,
            surfaceVariant = variantColor,
            onSurfaceVariant = Color(0xFFB8B8C2),
            outline = outlineColor,
        )
    } else {
        val primaryColor = Color(ColorUtils.HSLToColor(floatArrayOf(hue, if (expressive) (sat * 1.1f).coerceAtMost(0.92f) else (sat * 0.75f).coerceAtMost(0.75f), if (expressive) 0.42f else 0.38f)))
        val secondaryColor = Color(ColorUtils.HSLToColor(floatArrayOf((hue + 35f) % 360f, if (expressive) 0.75f else 0.50f, 0.46f)))
        val bgColor = Color(ColorUtils.HSLToColor(floatArrayOf(hue, if (expressive) 0.35f else 0.14f, if (expressive) 0.96f else 0.98f)))
        val surfaceColor = Color(ColorUtils.HSLToColor(floatArrayOf(hue, if (expressive) 0.32f else 0.14f, if (expressive) 0.93f else 0.96f)))
        val variantColor = Color(ColorUtils.HSLToColor(floatArrayOf(hue, if (expressive) 0.36f else 0.16f, if (expressive) 0.88f else 0.92f)))
        val outlineColor = Color(ColorUtils.HSLToColor(floatArrayOf(hue, if (expressive) 0.25f else 0.12f, 0.82f)))
        lightColorScheme(
            primary = primaryColor,
            onPrimary = if (primaryColor.luminance() > 0.5f) Color.Black else Color.White,
            secondary = secondaryColor,
            background = bgColor,
            onBackground = Color.Black,
            surface = surfaceColor,
            onSurface = Color.Black,
            surfaceVariant = variantColor,
            onSurfaceVariant = Color(0xFF55555E),
            outline = outlineColor,
        )
    }
}

/**
 * Draws the status and navigation bar glyphs dark or light.
 *
 * `enableEdgeToEdge()` decides this from the *system* dark-mode setting, which
 * is the wrong input the moment the in-app theme disagrees with it: Light theme
 * on a phone in dark mode left white icons on a white bar, invisible. The bars
 * have to follow the content the app is actually painting. The player supplies
 * its own stable light-icon value and paints contrast behind it; every other
 * surface follows the theme. Hence a parameter rather than reading it here.
 */
@Composable
fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = findWindow(view) ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = dark
            isAppearanceLightNavigationBars = dark
        }
    }
}

