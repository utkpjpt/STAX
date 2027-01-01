package com.music.stax.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * Unified design tokens informed by `open-ui` references (`1650402480`, `1648729689`,
 * `1506067874`, `1889105194`) and Refactoring UI / Laws of UX principles:
 * - Constrained spacing scale (4, 8, 12, 16, 20, 24, 32, 48dp)
 * - Consistent corner radii (tight cassette frames, smooth pills, sheets)
 * - Adaptive Liquid Glass surface tokens for both Light Mode & Dark Mode
 */
object StaxSpacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 20.dp
    val Section = 24.dp
    val Hero = 32.dp
    val TouchTarget = 48.dp
}

object StaxRadii {
    val ArtInner = 6.dp
    val Cassette = 10.dp
    val Card = 16.dp
    val Sheet = 26.dp
    val Pill = 999.dp

    val CassetteShape = RoundedCornerShape(Cassette)
    val ArtInnerShape = RoundedCornerShape(ArtInner)
    val CardShape = RoundedCornerShape(Card)
    val SheetShape = RoundedCornerShape(topStart = Sheet, topEnd = Sheet)
    val PillShape = RoundedCornerShape(Pill)
}

@Immutable
data class GlassSurfaceTokens(
    val isLight: Boolean,
    val fill: Brush,
    val rim: Color,
    val hairline: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val shadowAmbient: Color,
    val shadowSpot: Color,
    val depthDim: Color,
    val sheen: Brush,
)

@Composable
fun rememberGlassTokens(): GlassSurfaceTokens {
    val isLight = MaterialTheme.colorScheme.background.luminance() >= 0.5f
    return if (isLight) {
        GlassSurfaceTokens(
            isLight = true,
            fill = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.86f),
                    Color(0xFFEAF3FC).copy(alpha = 0.72f),
                    Color.White.copy(alpha = 0.82f),
                ),
            ),
            rim = Color.White.copy(alpha = 0.95f),
            hairline = Color(0xFF0F172A).copy(alpha = 0.08f),
            primaryText = Color(0xFF0F172A),
            secondaryText = Color(0xFF475569),
            shadowAmbient = Color(0xFF0F172A).copy(alpha = 0.14f),
            shadowSpot = Color(0xFF0F172A).copy(alpha = 0.18f),
            depthDim = Color(0xFF94A3B8),
            sheen = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.50f),
                    Color.Transparent,
                    Color.White.copy(alpha = 0.16f),
                ),
            ),
        )
    } else {
        GlassSurfaceTokens(
            isLight = false,
            fill = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF44444D).copy(alpha = 0.62f),
                    Color(0xFF1F1F26).copy(alpha = 0.78f),
                    Color(0xFF2D2D36).copy(alpha = 0.70f),
                ),
            ),
            rim = Color.White.copy(alpha = 0.30f),
            hairline = Color.White.copy(alpha = 0.10f),
            primaryText = Color(0xFFF8FAFC),
            secondaryText = Color(0xFFCBD5E1).copy(alpha = 0.80f),
            shadowAmbient = Color.Black.copy(alpha = 0.45f),
            shadowSpot = Color.Black.copy(alpha = 0.52f),
            depthDim = Color.Black,
            sheen = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.20f),
                    Color.Transparent,
                    Color.White.copy(alpha = 0.05f),
                ),
            ),
        )
    }
}
