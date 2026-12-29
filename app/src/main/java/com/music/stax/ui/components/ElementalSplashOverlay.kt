package com.music.stax.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.music.stax.R
import com.music.stax.ui.theme.MotionTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Elemental launch intro replacing the flat static splash icon:
 * - Soft breathing teal/mint/cyan aurora glow behind the Stax mark
 * - Expanding water/air ripple rings with zero per-frame allocations
 * - Smooth spring-like entrance + clean fast fade-out into the live app
 * - Honors [reduceMotion] with a crisp 160ms fade
 */
@Composable
fun ElementalSplashOverlay(
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    var visible by remember { mutableStateOf(true) }
    if (!visible) return

    val enter = remember { Animatable(0f) }
    val ripple = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }
    val bgColor = MaterialTheme.colorScheme.background

    LaunchedEffect(Unit) {
        if (reduceMotion) {
            enter.snapTo(1f)
            delay(180)
            exitAlpha.animateTo(0f, MotionTokens.reducedSpec())
        } else {
            launch {
                enter.animateTo(1f, tween(durationMillis = 480, easing = MotionTokens.EaseOutStrong))
            }
            launch {
                ripple.animateTo(1f, tween(durationMillis = 820, easing = LinearEasing))
            }
            delay(760)
            exitAlpha.animateTo(0f, tween(durationMillis = 260, easing = MotionTokens.EaseInExit))
        }
        visible = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .background(bgColor),
        contentAlignment = Alignment.Center,
    ) {
        if (!reduceMotion) {
            Canvas(Modifier.fillMaxSize()) {
                val e = enter.value
                val r = ripple.value
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val baseRadius = size.minDimension * 0.24f

                // Elemental ambient glow behind the shards
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF00BFA5).copy(alpha = 0.24f * e * (1f - r * 0.35f)),
                            Color(0xFF34D399).copy(alpha = 0.12f * e * (1f - r * 0.45f)),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = baseRadius * (1.8f + r * 0.6f),
                    ),
                    radius = baseRadius * (1.8f + r * 0.6f),
                    center = center,
                )

                // Two staggered expanding elemental ripple rings
                for (i in 0..1) {
                    val phase = (r - i * 0.22f).coerceIn(0f, 1f)
                    if (phase > 0f && phase < 1f) {
                        val ringRadius = baseRadius * (0.65f + phase * 1.45f)
                        val ringAlpha = (1f - phase) * (1f - phase) * 0.36f
                        drawCircle(
                            color = if (i == 0) Color(0xFF2DD4BF).copy(alpha = ringAlpha)
                            else Color(0xFF67E8F9).copy(alpha = ringAlpha),
                            radius = ringRadius,
                            center = center,
                            style = Stroke(width = 2.5.dp.toPx() * (1f - phase * 0.5f)),
                        )
                    }
                }
            }
        }

        Image(
            painter = painterResource(R.drawable.stax_launcher_fg),
            contentDescription = null,
            modifier = Modifier
                .size(136.dp)
                .graphicsLayer {
                    val e = enter.value
                    val s = if (reduceMotion) 1f else 0.86f + 0.14f * e
                    scaleX = s
                    scaleY = s
                    alpha = e
                    translationY = if (reduceMotion) 0f else (1f - e) * 18.dp.toPx()
                },
        )
    }
}
