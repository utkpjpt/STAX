package com.music.stax.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.music.stax.data.model.ShelfItem
import com.music.stax.data.model.artworkAt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Liquid Glass Cassette-Case CoverFlow (exact `useplanes.com/r/cover-flow.json` physics):
 * - Tactile square-ish cassette/jewel-case frame with crisp glass corners + specular sheen.
 * - Adaptive Liquid Glass surface tuned to look radiant in **Light Mode** (frosted translucent
 *   white/ice glass + dark crisp text) and sleek in **Dark Mode** (frosted charcoal glass + white text).
 * - Continuous spring physics (`stiffness = 150`, `dampingRatio = 0.88`), infinite wrap-around
 *   scrolling (7 visible slots `[-3..+3]`) for locked 90-120 fps.
 * - Full HD 1080×1080 artwork + single custom trigger sound (`SoundPool`) & sharp `EFFECT_TICK` haptic.
 */
@Composable
fun CoverFlowCarousel(
    items: List<ShelfItem>,
    onItemClick: (ShelfItem) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    cardFraction: Float = 0.68f,
) {
    val covers = remember(items) {
        items
            .filter { !it.thumbnailUrl.isNullOrBlank() }
            .distinctBy { it.thumbnailUrl }
            .take(24)
            .map { item -> item to (item.thumbnailUrl?.artworkAt(1080) ?: item.thumbnailUrl) }
    }
    if (covers.isEmpty()) return

    val count = covers.size
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val playDial = rememberCoverFlowShutter()
    val isLight = MaterialTheme.colorScheme.background.luminance() >= 0.5f

    val scrollIndex = remember { Animatable(0f) }
    val centerSlot by remember { derivedStateOf { scrollIndex.value.roundToInt() } }

    LaunchedEffect(scrollIndex) {
        snapshotFlow { scrollIndex.value.roundToInt() }
            .distinctUntilChanged()
            .drop(1)
            .collect { playDial() }
    }

    // Cassette jewel-case square-ish proportions
    val cardWidth = if (cardFraction >= 0.65f) 198.dp else 176.dp
    val footerHeight = 56.dp
    val cardHeight = cardWidth + footerHeight
    val centerGapPx = with(density) { (if (cardFraction >= 0.65f) 132.dp else 116.dp).toPx() }
    val stackSpacingPx = with(density) { (if (cardFraction >= 0.65f) 46.dp else 40.dp).toPx() }
    val dragDivisorPx = centerGapPx * 0.85f
    val maxRotationDeg = 46f

    // Tight crisp cassette jewel-case corners
    val cardShape = RoundedCornerShape(10.dp)
    val artShape = RoundedCornerShape(6.dp)

    // Adaptive Liquid Glass palette (radiant on Light Mode, crisp on Dark Mode)
    val glassFill = if (isLight) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.82f),
                Color(0xFFEAF3FC).copy(alpha = 0.68f),
                Color.White.copy(alpha = 0.78f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF4C4C54).copy(alpha = 0.62f),
                Color(0xFF222228).copy(alpha = 0.76f),
                Color(0xFF32323A).copy(alpha = 0.68f),
            ),
        )
    }
    val glassRim = if (isLight) Color.White.copy(alpha = 0.94f) else Color.White.copy(alpha = 0.34f)
    val glassHairline = if (isLight) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.12f)
    val titleColor = if (isLight) Color(0xFF111827) else Color.White
    val subtitleColor = if (isLight) Color(0xFF4B5563) else Color.White.copy(alpha = 0.76f)
    val sheenBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isLight) 0.48f else 0.22f),
            Color.Transparent,
            Color.White.copy(alpha = if (isLight) 0.18f else 0.06f),
        ),
        start = Offset.Zero,
        end = Offset(400f, 400f),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(cardHeight + 30.dp)
                .pointerInput(count) {
                    if (count <= 1) return@pointerInput
                    val velocityTracker = VelocityTracker()
                    detectHorizontalDragGestures(
                        onDragStart = { velocityTracker.resetTracking() },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val deltaCards = -dragAmount / dragDivisorPx
                            scope.launch {
                                scrollIndex.snapTo(scrollIndex.value + deltaCards)
                            }
                        },
                        onDragEnd = {
                            val vx = velocityTracker.calculateVelocity().x
                            val projected = scrollIndex.value - (vx * 0.00018f)
                            val target = projected.roundToInt().toFloat()
                            scope.launch {
                                scrollIndex.animateTo(
                                    targetValue = target,
                                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 150f),
                                )
                            }
                        },
                        onDragCancel = {
                            val target = scrollIndex.value.roundToInt().toFloat()
                            scope.launch {
                                scrollIndex.animateTo(
                                    targetValue = target,
                                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 150f),
                                )
                            }
                        },
                    )
                },
        ) {
            val slots = if (count == 1) listOf(0) else (-3..3).toList()
            slots.forEach { relSlot ->
                val virtualIndex = centerSlot + relSlot
                val realIndex = ((virtualIndex % count) + count) % count
                val (item, hdUrl) = covers[realIndex]
                val pos = virtualIndex - scrollIndex.value
                val absPos = abs(pos)

                // Exact useplanes.com CoverFlow transforms
                val rotY = if (absPos < 0.5f) {
                    -pos * (maxRotationDeg * 2f)
                } else if (pos < 0f) {
                    maxRotationDeg
                } else {
                    -maxRotationDeg
                }
                val tx = if (absPos < 1f) {
                    pos * centerGapPx
                } else if (pos < 0f) {
                    -centerGapPx - (absPos - 1f) * stackSpacingPx
                } else {
                    centerGapPx + (absPos - 1f) * stackSpacingPx
                }
                val depthScale = (1f - (if (absPos > 0.5f) 0.16f + (absPos - 0.5f) * 0.09f else absPos * 0.32f))
                    .coerceIn(0.58f, 1f)
                val zOrder = 1000f - absPos * 10f
                val cardAlpha = (1f - ((absPos - 2.1f).coerceAtLeast(0f) * 0.85f)).coerceIn(0f, 1f)
                val dimOverlay = if (absPos < 0.5f) absPos * (if (isLight) 0.12f else 0.28f) else {
                    if (isLight) 0.14f + (absPos - 0.5f) * 0.06f else (0.28f + (absPos - 0.5f) * 0.12f)
                }.coerceIn(0f, if (isLight) 0.26f else 0.48f)

                // Liquid Glass Cassette Jewel-Case Frame
                Box(
                    modifier = Modifier
                        .width(cardWidth)
                        .height(cardHeight)
                        .zIndex(zOrder)
                        .graphicsLayer {
                            translationX = tx
                            rotationY = rotY
                            cameraDistance = 12f * this.density
                            scaleX = depthScale
                            scaleY = depthScale
                            alpha = cardAlpha
                        }
                        .shadow(
                            elevation = if (isLight) 16.dp else 20.dp,
                            shape = cardShape,
                            ambientColor = Color.Black.copy(alpha = if (isLight) 0.18f else 0.48f),
                            spotColor = Color.Black.copy(alpha = if (isLight) 0.20f else 0.48f),
                        )
                        .clip(cardShape)
                        .background(glassFill)
                        .border(1.25.dp, glassRim, cardShape)
                        .clickable {
                            if (absPos < 0.35f) {
                                onItemClick(item)
                            } else {
                                scope.launch {
                                    scrollIndex.animateTo(
                                        targetValue = virtualIndex.toFloat(),
                                        animationSpec = spring(dampingRatio = 0.88f, stiffness = 150f),
                                    )
                                }
                            }
                        },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Recessed square artwork well with specular glass highlight sheen
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(artShape)
                                .background(if (isLight) Color(0xFFE5E7EB) else Color.Black)
                                .border(0.75.dp, glassHairline, artShape),
                        ) {
                            AsyncImage(
                                model = hdUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            // Diagonal jewel-case glass sheen
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(sheenBrush),
                            )
                        }

                        // Cassette bottom label plate (Title + Artist)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 6.dp),
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = titleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                            item.subtitle.takeIf { it.isNotBlank() }?.let { sub ->
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = subtitleColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    if (dimOverlay > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    if (isLight) Color(0xFF94A3B8).copy(alpha = dimOverlay)
                                    else Color.Black.copy(alpha = dimOverlay),
                                ),
                        )
                    }
                }
            }
        }
    }
}
