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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.music.stax.data.model.ShelfItem
import com.music.stax.data.model.artworkAt
import com.music.stax.ui.player.PlayerSettings
import com.music.stax.ui.theme.StaxRadii
import com.music.stax.ui.theme.StaxSpacing
import com.music.stax.ui.theme.rememberGlassTokens
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Reconstructed Liquid Glass Cassette CoverFlow grounded in:
 * - `open-ui` `1650402480` (Retro Music Player iPod Scroll: centered focus, reduced-motion
 *   flat alternative, accessible next/previous step controls)
 * - `useplanes.com/r/cover-flow.json` continuous spring physics (`stiffness=150`, `dampingRatio=0.88`)
 * - Adaptive [rememberGlassTokens] for radiant Light Mode & sleek Dark Mode glass frames
 * - Silent `EFFECT_TICK` detent haptic (zero audio playback)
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
    val triggerHaptic = rememberCoverFlowShutter()
    val glass = rememberGlassTokens()
    val reduceMotion by PlayerSettings.reduceAnimation.collectAsState()

    val scrollIndex = remember { Animatable(0f) }
    val centerSlot by remember { derivedStateOf { scrollIndex.value.roundToInt() } }

    LaunchedEffect(scrollIndex) {
        snapshotFlow { scrollIndex.value.roundToInt() }
            .distinctUntilChanged()
            .drop(1)
            .collect { triggerHaptic() }
    }

    val stepBy: (Int) -> Unit = { delta ->
        if (count > 1) {
            scope.launch {
                scrollIndex.animateTo(
                    targetValue = (scrollIndex.value.roundToInt() + delta).toFloat(),
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 150f),
                )
            }
        }
    }

    val cardWidth = if (cardFraction >= 0.65f) 198.dp else 174.dp
    val footerHeight = 56.dp
    val cardHeight = cardWidth + footerHeight
    val centerGapPx = with(density) { (if (cardFraction >= 0.65f) 132.dp else 116.dp).toPx() }
    val stackSpacingPx = with(density) { (if (cardFraction >= 0.65f) 46.dp else 40.dp).toPx() }
    val dragDivisorPx = centerGapPx * 0.85f
    val maxRotationDeg = if (reduceMotion) 0f else 46f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = StaxSpacing.Sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Section header with accessible Previous / Next step buttons (open-ui 1650402480 check)
        if (!title.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = StaxSpacing.Xl, end = StaxSpacing.Sm, bottom = StaxSpacing.Sm),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (count > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = { stepBy(-1) },
                            modifier = Modifier
                                .size(StaxSpacing.TouchTarget)
                                .clip(CircleShape),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronLeft,
                                contentDescription = "Previous album",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { stepBy(1) },
                            modifier = Modifier
                                .size(StaxSpacing.TouchTarget)
                                .clip(CircleShape),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Next album",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(cardHeight + 28.dp)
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

                val rotY = if (reduceMotion) 0f else if (absPos < 0.5f) {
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
                val depthScale = if (reduceMotion) {
                    1f
                } else {
                    (1f - (if (absPos > 0.5f) 0.16f + (absPos - 0.5f) * 0.09f else absPos * 0.32f))
                        .coerceIn(0.58f, 1f)
                }
                val zOrder = 1000f - absPos * 10f
                val cardAlpha = (1f - ((absPos - 2.1f).coerceAtLeast(0f) * 0.85f)).coerceIn(0f, 1f)
                val dimOverlay = if (absPos < 0.5f) {
                    absPos * (if (glass.isLight) 0.10f else 0.28f)
                } else {
                    (if (glass.isLight) 0.12f + (absPos - 0.5f) * 0.06f else 0.28f + (absPos - 0.5f) * 0.12f)
                        .coerceIn(0f, if (glass.isLight) 0.24f else 0.48f)
                }

                // Liquid Glass Cassette Jewel-Case Card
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
                            elevation = if (glass.isLight) 16.dp else 20.dp,
                            shape = StaxRadii.CassetteShape,
                            ambientColor = glass.shadowAmbient,
                            spotColor = glass.shadowSpot,
                        )
                        .clip(StaxRadii.CassetteShape)
                        .background(glass.fill)
                        .border(1.25.dp, glass.rim, StaxRadii.CassetteShape)
                        .semantics { contentDescription = "${item.title}, ${item.subtitle}" }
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
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(StaxRadii.ArtInnerShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(0.75.dp, glass.hairline, StaxRadii.ArtInnerShape),
                        ) {
                            AsyncImage(
                                model = hdUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(glass.sheen),
                            )
                        }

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
                                color = glass.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                            item.subtitle.takeIf { it.isNotBlank() }?.let { sub ->
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.secondaryText,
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
                                .background(glass.depthDim.copy(alpha = dimOverlay)),
                        )
                    }
                }
            }
        }
    }
}
