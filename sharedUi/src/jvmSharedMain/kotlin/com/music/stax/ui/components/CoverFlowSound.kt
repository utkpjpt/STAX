package com.music.stax.ui.components

import androidx.compose.runtime.Composable

/** Returns a lightweight callback that triggers a mechanical shutter/wheel click sound + haptic. */
@Composable
internal expect fun rememberCoverFlowShutter(): () -> Unit
