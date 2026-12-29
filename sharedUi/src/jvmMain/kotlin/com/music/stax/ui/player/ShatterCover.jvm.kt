package com.music.stax.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import coil3.Image as CoilImage

@Composable
internal actual fun ShatterArtworkTransition(
    trackKey: String,
    artworkImage: CoilImage?,
    direction: Int,
    cornerRadiusDp: Dp,
    reduceMotion: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier) {
        content()
    }
}
