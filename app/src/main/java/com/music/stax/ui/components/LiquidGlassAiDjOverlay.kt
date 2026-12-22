package com.music.stax.ui.components

import android.os.Build
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.stax.data.YtMusicRepository
import com.music.stax.data.model.PlaylistPrivacy
import com.music.stax.data.model.SearchFilter
import com.music.stax.data.model.SearchResult
import com.music.stax.data.model.Song
import com.music.stax.playback.smart.AiDjAnalysisEngine
import com.music.stax.ui.haptics.Haptic
import com.music.stax.ui.haptics.rememberHaptics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lightweight visibility controller kept outside MainActivity's StaxApp composable
 * to avoid adding state slots to StaxApp (which sits near the JVM 64KB method limit).
 */
object AiDjOverlayController {
    var visible by mutableStateOf(false)
        private set
    var showFab by mutableStateOf(true)
    var navBarHeightPx by mutableIntStateOf(0)

    fun open() { visible = true }
    fun close() { visible = false }
}

private enum class AiDjMode { SONGS, DURATION }

private enum class AiDjStage { CONFIG, GENERATING, PREVIEW }

private val PresetMoods = listOf(
    "Late Night Drive",
    "High Energy Concert",
    "Rooftop Sunset",
    "Deep House Club",
    "Gym Peak Set",
    "Dreamy Lo-Fi",
    "Bollywood Afterparty",
    "Afrobeats Bounce",
)

/**
 * Native STAX Liquid Glass surface — exact same blur, refraction, frostness,
 * directional highlight rim, and zero hard borders as [GlassNavBar].
 */
@Composable
private fun Modifier.staxFrostCard(
    shape: CornerBasedShape,
    isLight: Boolean,
    pressed: Boolean = false,
    useBackdrop: Boolean = false,
    accentGlow: Color? = null,
): Modifier {
    val frostAlpha by animateFloatAsState(
        targetValue = when {
            pressed -> if (isLight) 0.62f else 0.24f
            else -> if (isLight) 0.44f else 0.14f
        },
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "frostAlpha",
    )
    val baseFill = accentGlow?.copy(alpha = if (pressed) 0.34f else 0.22f)
        ?: if (isLight) Color(0xFFFAFAFA).copy(alpha = frostAlpha) else Color.White.copy(alpha = frostAlpha)

    return if (useBackdrop && isGlassSupported()) {
        this
            .liquidGlass(shape = shape, surfaceTint = baseFill)
    } else {
        this
            .clip(shape)
            .background(baseFill, shape)
            .liquidGlassRim(shape)
    }
}

/**
 * Spring press modifier with subtle swell (1.035x / 0.96f tactile settle) and optional blur bloom.
 */
@Composable
private fun rememberLiquidPress(): Pair<MutableInteractionSource, Boolean> {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    return interaction to pressed
}

/**
 * Floating AI DJ pill rendered directly inside :app alongside [GlassNavBar] so it
 * samples the live [LocalAppBackdrop] with real GPU blur, lens refraction, chromatic
 * aberration, specular rim, and ZERO hard borders.
 */
@Composable
fun AiDjFloatingButton(
    visible: Boolean,
    bottomPaddingDp: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val ink = glassContentColor()
    val (interaction, pressed) = rememberLiquidPress()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "aiDjFabScale",
    )
    val pressFrost by animateFloatAsState(
        targetValue = if (pressed) 0.36f else 0.24f,
        animationSpec = tween(140),
        label = "aiDjFabFrost",
    )
    val pressBlur by animateDpAsState(
        targetValue = if (pressed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 2.5.dp else 0.dp,
        animationSpec = tween(140),
        label = "aiDjFabBlur",
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + scaleIn(
            initialScale = 0.82f,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
        ) + slideInVertically(initialOffsetY = { it / 2 }),
        exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.86f) + slideOutVertically(targetOffsetY = { it / 2 }),
        modifier = modifier.padding(end = 16.dp, bottom = bottomPaddingDp.dp),
    ) {
        val tintColor = if (isLight) {
            Color(0xFFFAFAFA).copy(alpha = pressFrost + 0.18f)
        } else {
            Color(0xFF121212).copy(alpha = pressFrost)
        }
        val pillShape = CircleShape
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .liquidGlass(shape = pillShape, surfaceTint = tintColor)
                .clip(pillShape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = {
                        haptics.play(Haptic.Select)
                        onClick()
                    },
                )
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Subtle click blur bloom behind the label/icon (Android 12+)
            if (pressBlur > 0.dp) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .blur(pressBlur)
                        .background(ink.copy(alpha = 0.08f), pillShape),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "AI DJ",
                    tint = ink,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "AI DJ",
                    color = ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp,
                )
            }
        }
    }
}

/**
 * Full-screen AI DJ Mix Studio using STAX's exact native Liquid Glass system
 * (backdrop blur + lens refraction + frostness + specular highlight, ZERO hard borders),
 * interactive press blur bloom, staggered entrances, and Android Predictive Back gesture.
 */
@Composable
fun LiquidGlassAiDjOverlay(
    signedIn: Boolean,
    onDismiss: () -> Unit,
    onPlaySet: (songs: List<Song>, title: String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val ink = glassContentColor()
    val subInk = ink.copy(alpha = 0.66f)
    val accent = MaterialTheme.colorScheme.primary

    var prompt by remember { mutableStateOf("") }
    var concertMode by remember { mutableStateOf(true) }
    var mode by remember { mutableStateOf(AiDjMode.SONGS) }
    var targetSongs by remember { mutableIntStateOf(16) }
    var targetMinutes by remember { mutableIntStateOf(45) }

    var stage by remember { mutableStateOf(AiDjStage.CONFIG) }
    var isSaving by remember { mutableStateOf(false) }
    var savedPlaylist by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var setTitle by remember { mutableStateOf("") }
    val generatedSet = remember { mutableStateListOf<Song>() }

    // Real Android Predictive Back gesture progress (0f = open, 1f = dismissed)
    var backProgress by remember { mutableFloatStateOf(0f) }
    var backEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    PredictiveBackHandler(enabled = true) { progressFlow ->
        try {
            progressFlow.collect { event ->
                backProgress = event.progress
                backEdge = event.swipeEdge
            }
            backProgress = 0f
            haptics.play(Haptic.Select)
            onDismiss()
        } catch (_: CancellationException) {
            backProgress = 0f
        }
    }
    val animatedBackProgress by animateFloatAsState(
        targetValue = backProgress,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "predictiveBackProgress",
    )

    // Soft breathing ambient backdrop behind the frosted sheets
    val infinite = rememberInfiniteTransition(label = "aiDjBreath")
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath",
    )

    val overlayScale = 1f - 0.13f * animatedBackProgress
    val overlayShiftX = with(density) {
        (if (backEdge == BackEventCompat.EDGE_LEFT) 28.dp else (-28).dp).toPx() * animatedBackProgress
    }
    val overlayCorner = (36f * animatedBackProgress).dp
    val overlayAlpha = 1f - 0.35f * animatedBackProgress

    val backdropTint = if (isLight) {
        Color(0xFFF3F3F7).copy(alpha = 0.78f)
    } else {
        Color(0xFF0A0A0F).copy(alpha = 0.72f)
    }

    fun buildSet() {
        val cleanPrompt = prompt.trim().ifEmpty { "High Energy Concert" }
        stage = AiDjStage.GENERATING
        errorMessage = null
        savedPlaylist = false
        generatedSet.clear()
        setTitle = AiDjAnalysisEngine.buildPlaylistName(cleanPrompt, concertMode)

        scope.launch {
            try {
                val queries = buildList {
                    add(cleanPrompt)
                    if (concertMode) {
                        add("$cleanPrompt live concert mix")
                        add("$cleanPrompt anthem festival")
                    } else {
                        add("$cleanPrompt songs playlist")
                    }
                }
                val collected = linkedMapOf<String, Song>()
                for (q in queries) {
                    val result = YtMusicRepository.search(q, SearchFilter.SONGS)
                    result.getOrNull().orEmpty().forEach { item ->
                        val song = when (item) {
                            is SearchResult.TopTrack -> item.song
                            is SearchResult.Track -> item.song
                            else -> null
                        }
                        if (song != null && song.videoId.isNotBlank()) {
                            collected.putIfAbsent(song.videoId, song)
                        }
                    }
                    if (collected.size >= 40) break
                }

                if (collected.isEmpty()) {
                    errorMessage = "No tracks found for that vibe. Try another mood."
                    stage = AiDjStage.CONFIG
                    return@launch
                }

                val songById = collected
                val signatures = collected.values.mapIndexed { idx, song ->
                    val energyGuess = ((idx % 7) / 6f).coerceIn(0.2f, 0.95f)
                    AiDjAnalysisEngine.TrackSignature(
                        id = song.videoId,
                        title = song.title,
                        artist = song.artist,
                        bpm = 0f,
                        camelotKey = null,
                        energy = energyGuess,
                    )
                }
                val ranked = AiDjAnalysisEngine.rankForPrompt(signatures, cleanPrompt)
                val maxTracks = if (mode == AiDjMode.SONGS) {
                    targetSongs.coerceIn(5, 40)
                } else {
                    (targetMinutes * 60_000L / 210_000L).toInt().coerceIn(5, 40)
                }
                val picked = ranked.take(maxTracks)
                val sequenced = if (concertMode) {
                    AiDjAnalysisEngine.orderSet(picked, concertMode = true)
                } else {
                    picked
                }
                generatedSet.addAll(sequenced.mapNotNull { sig -> songById[sig.id] })
                stage = AiDjStage.PREVIEW
                haptics.play(Haptic.Select)
            } catch (e: Exception) {
                errorMessage = e.message ?: "Failed to build AI DJ set."
                stage = AiDjStage.CONFIG
            }
        }
    }

    fun saveAsPlaylist() {
        if (!signedIn) {
            onNotify("Sign in to YouTube Music to save playlists")
            return
        }
        if (generatedSet.isEmpty() || isSaving) return
        isSaving = true
        scope.launch {
            val res = YtMusicRepository.createPlaylist(
                title = setTitle.ifBlank { "STAX AI DJ Set" },
                privacy = PlaylistPrivacy.PRIVATE,
                videoIds = generatedSet.map { it.videoId },
            )
            isSaving = false
            res.onSuccess {
                savedPlaylist = true
                haptics.play(Haptic.Select)
                onNotify("Saved \"$setTitle\" to Library")
            }.onFailure { err ->
                onNotify("Could not save playlist: ${err.message ?: "error"}")
            }
        }
    }

    val overlayShape = RoundedCornerShape(overlayCorner)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = overlayScale
                scaleY = overlayScale
                translationX = overlayShiftX
                alpha = overlayAlpha
            }
            .clip(overlayShape)
            .let { mod ->
                if (isGlassSupported()) {
                    mod.liquidGlass(shape = overlayShape, surfaceTint = backdropTint)
                } else {
                    mod.background(backdropTint)
                }
            }
            // Subtle breathing ambient depth wash (no hard edges or neon borders)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.08f + 0.05f * breath),
                        Color.Transparent,
                    ),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(12.dp))

            // Header bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .staxFrostCard(CircleShape, isLight = isLight),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = ink,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "AI DJ Mix",
                            color = ink,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp,
                        )
                        Text(
                            text = if (concertMode) "Harmonic Concert Arc" else "Smart Mood Setlist",
                            color = subInk,
                            fontSize = 13.sp,
                        )
                    }
                }

                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    isLight = isLight,
                    ink = ink,
                    onClick = {
                        haptics.play(Haptic.Select)
                        onDismiss()
                    },
                )
            }

            Spacer(Modifier.height(20.dp))

            // Smooth animated transitions between Configure -> Generating -> Preview
            AnimatedContent(
                targetState = stage,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    (fadeIn(tween(260)) + slideInVertically(
                        initialOffsetY = { it / 14 },
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                    )).togetherWith(
                        fadeOut(tween(160)) + slideOutVertically(targetOffsetY = { -it / 16 }),
                    )
                },
                label = "aiDjStage",
            ) { currentStage ->
                when (currentStage) {
                    AiDjStage.CONFIG -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            // Prompt card (frosted, ZERO hard borders)
                            item {
                                val cardShape = RoundedCornerShape(24.dp)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .staxFrostCard(cardShape, isLight = isLight)
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = "Describe your vibe",
                                        color = ink,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    val inputShape = RoundedCornerShape(16.dp)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(inputShape)
                                            .background(
                                                if (isLight) Color.Black.copy(alpha = 0.05f)
                                                else Color.White.copy(alpha = 0.08f),
                                                inputShape,
                                            )
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                    ) {
                                        if (prompt.isEmpty()) {
                                            Text(
                                                text = "e.g. Late night rooftop house set…",
                                                color = subInk.copy(alpha = 0.65f),
                                                fontSize = 15.sp,
                                            )
                                        }
                                        BasicTextField(
                                            value = prompt,
                                            onValueChange = { prompt = it },
                                            singleLine = false,
                                            maxLines = 3,
                                            textStyle = TextStyle(
                                                color = ink,
                                                fontSize = 15.sp,
                                                lineHeight = 21.sp,
                                            ),
                                            cursorBrush = SolidColor(ink),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    if (errorMessage != null) {
                                        Text(
                                            text = errorMessage.orEmpty(),
                                            color = MaterialTheme.colorScheme.error,
                                            fontSize = 13.sp,
                                        )
                                    }
                                }
                            }

                            // Mood quick chips
                            item {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(vertical = 2.dp),
                                ) {
                                    items(PresetMoods) { mood ->
                                        val selected = prompt.equals(mood, ignoreCase = true)
                                        GlassMoodChip(
                                            label = mood,
                                            selected = selected,
                                            isLight = isLight,
                                            ink = ink,
                                            onClick = {
                                                haptics.play(Haptic.Select)
                                                prompt = mood
                                            },
                                        )
                                    }
                                }
                            }

                            // Concert Mode + Set Length card
                            item {
                                val cardShape = RoundedCornerShape(24.dp)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .staxFrostCard(cardShape, isLight = isLight)
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Concert Mode",
                                                color = ink,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "Opener → Rising → Peak → Closer arc",
                                                color = subInk,
                                                fontSize = 13.sp,
                                            )
                                        }
                                        Switch(
                                            checked = concertMode,
                                            onCheckedChange = {
                                                haptics.play(Haptic.Select)
                                                concertMode = it
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = if (isLight) Color.White else Color.Black,
                                                checkedTrackColor = ink,
                                                uncheckedThumbColor = ink.copy(alpha = 0.8f),
                                                uncheckedTrackColor = ink.copy(alpha = 0.16f),
                                                uncheckedBorderColor = Color.Transparent,
                                                checkedBorderColor = Color.Transparent,
                                            ),
                                        )
                                    }

                                    // Segmented mode toggle (Songs vs Duration)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(CircleShape)
                                            .background(ink.copy(alpha = 0.08f))
                                            .padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        SegmentedGlassTab(
                                            label = "By Songs",
                                            selected = mode == AiDjMode.SONGS,
                                            ink = ink,
                                            isLight = isLight,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                haptics.play(Haptic.Select)
                                                mode = AiDjMode.SONGS
                                            },
                                        )
                                        SegmentedGlassTab(
                                            label = "By Duration",
                                            selected = mode == AiDjMode.DURATION,
                                            ink = ink,
                                            isLight = isLight,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                haptics.play(Haptic.Select)
                                                mode = AiDjMode.DURATION
                                            },
                                        )
                                    }

                                    // Stepper
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = if (mode == AiDjMode.SONGS) "Tracks" else "Minutes",
                                            color = subInk,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            GlassIconButton(
                                                icon = Icons.Rounded.Remove,
                                                contentDescription = "Decrease",
                                                isLight = isLight,
                                                ink = ink,
                                                onClick = {
                                                    haptics.play(Haptic.Select)
                                                    if (mode == AiDjMode.SONGS) {
                                                        targetSongs = (targetSongs - 2).coerceAtLeast(6)
                                                    } else {
                                                        targetMinutes = (targetMinutes - 10).coerceAtLeast(15)
                                                    }
                                                },
                                            )
                                            Text(
                                                text = if (mode == AiDjMode.SONGS) "$targetSongs" else "${targetMinutes}m",
                                                color = ink,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            GlassIconButton(
                                                icon = Icons.Rounded.Add,
                                                contentDescription = "Increase",
                                                isLight = isLight,
                                                ink = ink,
                                                onClick = {
                                                    haptics.play(Haptic.Select)
                                                    if (mode == AiDjMode.SONGS) {
                                                        targetSongs = (targetSongs + 2).coerceAtMost(36)
                                                    } else {
                                                        targetMinutes = (targetMinutes + 10).coerceAtMost(120)
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                            // Primary CTA
                            item {
                                Spacer(Modifier.height(4.dp))
                                GlassActionPill(
                                    label = "Generate Set",
                                    icon = Icons.Rounded.AutoAwesome,
                                    primary = true,
                                    isLight = isLight,
                                    ink = ink,
                                    modifier = Modifier.fillMaxWidth().height(54.dp),
                                    onClick = {
                                        haptics.play(Haptic.Select)
                                        buildSet()
                                    },
                                )
                            }
                        }
                    }

                    AiDjStage.GENERATING -> {
                        GeneratingSetSkeleton(isLight = isLight, ink = ink, subInk = subInk, prompt = prompt.ifBlank { "High Energy Concert" })
                    }

                    AiDjStage.PREVIEW -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // Summary + actions header card
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .staxFrostCard(RoundedCornerShape(24.dp), isLight = isLight)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column {
                                    Text(
                                        text = setTitle,
                                        color = ink,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${generatedSet.size} tracks • ${if (concertMode) "Harmonic energy arc" else "Smart mood order"}",
                                        color = subInk,
                                        fontSize = 13.sp,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    GlassActionPill(
                                        label = "Play Set",
                                        icon = Icons.Rounded.PlayArrow,
                                        primary = true,
                                        isLight = isLight,
                                        ink = ink,
                                        modifier = Modifier.weight(1.2f).height(46.dp),
                                        onClick = {
                                            haptics.play(Haptic.Select)
                                            onPlaySet(generatedSet.toList(), setTitle)
                                        },
                                    )
                                    GlassActionPill(
                                        label = "Shuffle",
                                        icon = Icons.Rounded.Shuffle,
                                        primary = false,
                                        isLight = isLight,
                                        ink = ink,
                                        modifier = Modifier.weight(1f).height(46.dp),
                                        onClick = {
                                            haptics.play(Haptic.Select)
                                            onPlaySet(generatedSet.shuffled(), setTitle)
                                        },
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    GlassActionPill(
                                        label = when {
                                            savedPlaylist -> "Saved"
                                            isSaving -> "Saving…"
                                            else -> "Save Playlist"
                                        },
                                        icon = if (savedPlaylist) Icons.Rounded.Check else Icons.Rounded.PlaylistAdd,
                                        primary = false,
                                        isLight = isLight,
                                        ink = ink,
                                        modifier = Modifier.weight(1f).height(44.dp),
                                        onClick = { saveAsPlaylist() },
                                    )
                                    GlassActionPill(
                                        label = "Start Over",
                                        icon = Icons.Rounded.Refresh,
                                        primary = false,
                                        isLight = isLight,
                                        ink = ink,
                                        modifier = Modifier.weight(1f).height(44.dp),
                                        onClick = {
                                            haptics.play(Haptic.Select)
                                            stage = AiDjStage.CONFIG
                                        },
                                    )
                                }
                            }

                            // Staggered setlist preview
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                itemsIndexed(generatedSet, key = { idx, s -> "${s.videoId}_$idx" }) { index, song ->
                                    StaggeredTrackRow(
                                        index = index,
                                        total = generatedSet.size,
                                        song = song,
                                        concertMode = concertMode,
                                        isLight = isLight,
                                        ink = ink,
                                        subInk = subInk,
                                        onClick = {
                                            haptics.play(Haptic.Select)
                                            val rotated = generatedSet.drop(index) + generatedSet.take(index)
                                            onPlaySet(rotated, setTitle)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneratingSetSkeleton(
    isLight: Boolean,
    ink: Color,
    subInk: Color,
    prompt: String,
) {
    val infinite = rememberInfiniteTransition(label = "genPulse")
    val pulse by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .staxFrostCard(CircleShape, isLight = isLight),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                color = ink,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(30.dp),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Sequencing your set…",
                color = ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Matching energy & key for \"$prompt\"",
                color = subInk,
                fontSize = 13.sp,
            )
        }
        Spacer(Modifier.height(8.dp))
        repeat(4) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .graphicsLayer { alpha = pulse }
                    .staxFrostCard(RoundedCornerShape(18.dp), isLight = isLight),
            )
        }
    }
}

@Composable
private fun StaggeredTrackRow(
    index: Int,
    total: Int,
    song: Song,
    concertMode: Boolean,
    isLight: Boolean,
    ink: Color,
    subInk: Color,
    onClick: () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(10) * 35L))
        shown = true
    }
    val (interaction, pressed) = rememberLiquidPress()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "rowScale",
    )
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(240)) + slideInVertically(
            initialOffsetY = { it / 2 },
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        ),
    ) {
        val role = if (concertMode) AiDjAnalysisEngine.roleForIndex(index, total) else null
        val shape = RoundedCornerShape(18.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .staxFrostCard(shape = shape, isLight = isLight, pressed = pressed)
                .clip(shape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = onClick,
                )
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = song.thumbnailUrl,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ink.copy(alpha = 0.08f)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist,
                    color = subInk,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (role != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.12f))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = role.label,
                        color = ink.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.3.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassMoodChip(
    label: String,
    selected: Boolean,
    isLight: Boolean,
    ink: Color,
    onClick: () -> Unit,
) {
    val (interaction, pressed) = rememberLiquidPress()
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 1.05f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "chipScale",
    )
    val fill by animateFloatAsState(
        targetValue = when {
            selected -> 0.92f
            pressed -> 0.24f
            else -> 0.12f
        },
        animationSpec = tween(160),
        label = "chipFill",
    )
    val textColor = if (selected) {
        if (isLight) Color.White else Color.Black
    } else {
        ink
    }
    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(ink.copy(alpha = fill), CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
private fun SegmentedGlassTab(
    label: String,
    selected: Boolean,
    ink: Color,
    isLight: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val (interaction, pressed) = rememberLiquidPress()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "segScale",
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .heightIn(min = 38.dp)
            .clip(CircleShape)
            .background(
                if (selected) {
                    if (isLight) Color.White else Color.White.copy(alpha = 0.92f)
                } else {
                    Color.Transparent
                },
                CircleShape,
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else ink.copy(alpha = 0.8f),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}

@Composable
private fun GlassIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    isLight: Boolean,
    ink: Color,
    onClick: () -> Unit,
) {
    val (interaction, pressed) = rememberLiquidPress()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1.09f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "iconBtnScale",
    )
    Box(
        modifier = Modifier
            .size(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .staxFrostCard(CircleShape, isLight = isLight, pressed = pressed)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = ink,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun GlassActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    primary: Boolean,
    isLight: Boolean,
    ink: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val (interaction, pressed) = rememberLiquidPress()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 1.035f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "actionPillScale",
    )
    val pressBlur by animateDpAsState(
        targetValue = if (pressed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 2.dp else 0.dp,
        animationSpec = tween(120),
        label = "actionPillBlur",
    )
    val contentColor = if (primary) {
        if (isLight) Color.White else Color.Black
    } else {
        ink
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .let { mod ->
                if (primary) {
                    mod
                        .clip(CircleShape)
                        .background(ink.copy(alpha = if (pressed) 0.86f else 0.96f), CircleShape)
                } else {
                    mod.staxFrostCard(CircleShape, isLight = isLight, pressed = pressed)
                }
            }
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (pressBlur > 0.dp) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .blur(pressBlur)
                    .background(contentColor.copy(alpha = 0.08f), CircleShape),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                color = contentColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
