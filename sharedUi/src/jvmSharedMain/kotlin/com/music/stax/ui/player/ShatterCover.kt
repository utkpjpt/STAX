package com.music.stax.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import coil3.Image as CoilImage

/**
 * Renders [content] normally when idle, and runs the 3D shatter wave album artwork
 * transition whenever [trackKey] changes and both outgoing & incoming decoded bitmaps
 * are available. Tuned for 90-120 fps (zero per-frame allocations, hardware drawVertices).
 */
@Composable
internal expect fun ShatterArtworkTransition(
    trackKey: String,
    artworkImage: CoilImage?,
    direction: Int,
    cornerRadiusDp: Dp,
    reduceMotion: Boolean,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
)
