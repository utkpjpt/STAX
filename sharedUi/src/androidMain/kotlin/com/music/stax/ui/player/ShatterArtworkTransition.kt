package com.music.stax.ui.player

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import coil3.BitmapImage
import coil3.Image as CoilImage
import com.music.stax.ui.theme.MotionTokens
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * 3D Shatter Wave album artwork transition ported from Baobei and tuned for
 * locked 90-120 fps (>=60 Hz) on Android:
 * - Grid capped to 24..38 cells per axis (~1.1k-2.8k triangles) so each frame
 *   projects & draws in ~2-4ms even on mid-range GPUs.
 * - Zero per-frame allocations (reusable FloatArrays, Matrix, Paint, Path).
 * - Direct hardware `Canvas.drawVertices` with 32 depth-sliced interleaved bands.
 * - Graceful passthrough for HARDWARE-backed or recycled bitmaps.
 */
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
    val currentBitmap = remember(artworkImage) {
        (artworkImage as? BitmapImage)?.bitmap?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
    }

    var lastTrackKey by remember { mutableStateOf(trackKey) }
    var lastBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var outBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var inBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var activeDirection by remember { mutableIntStateOf(1) }
    var waveNonce by remember { mutableLongStateOf(0L) }
    var animating by remember { mutableStateOf(false) }

    val progress = remember { Animatable(1f) }
    val buffers = remember { ShatterMeshBuffers() }
    val matrixA = remember { Matrix() }
    val matrixB = remember { Matrix() }
    val paint = remember { AndroidPaint(0) }

    val outShader = remember(outBitmap) {
        outBitmap?.takeIf { !it.isRecycled }?.let {
            runCatching { BitmapShader(it, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }.getOrNull()
        }
    }
    val inShader = remember(inBitmap) {
        inBitmap?.takeIf { !it.isRecycled }?.let {
            runCatching { BitmapShader(it, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }.getOrNull()
        }
    }

    LaunchedEffect(trackKey, currentBitmap, reduceMotion, enabled) {
        if (!enabled) {
            // Strictly disabled when full-screen album cover is on.
            animating = false
            outBitmap = null
            inBitmap = null
            if (currentBitmap != null) lastBitmap = currentBitmap
            lastTrackKey = trackKey
            return@LaunchedEffect
        }
        val prevKey = lastTrackKey
        val prevBmp = lastBitmap
        if (currentBitmap != null && prevBmp != null && trackKey != prevKey) {
            outBitmap = prevBmp
            inBitmap = currentBitmap
            activeDirection = if (direction < 0) -1 else 1
            waveNonce++
            animating = true
            lastTrackKey = trackKey
            lastBitmap = currentBitmap
            progress.snapTo(0f)
            if (reduceMotion) {
                // Rule (Reduced Motion): drop 3D travel, keep a crisp 120ms opacity handoff.
                progress.animateTo(targetValue = 1f, animationSpec = MotionTokens.reducedSpec())
            } else {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = ShatterWaveMath.DURATION_MS,
                        easing = LinearEasing,
                    ),
                )
            }
            animating = false
            outBitmap = null
            inBitmap = null
        } else {
            if (currentBitmap != null) {
                lastBitmap = currentBitmap
            }
            if (trackKey != prevKey) {
                lastTrackKey = trackKey
            }
        }
    }

    val cornerRadiusPx = with(LocalDensity.current) { cornerRadiusDp.toPx() }
    val showWave = enabled && animating &&
        outBitmap != null && inBitmap != null &&
        outShader != null && inShader != null &&
        outBitmap?.isRecycled == false && inBitmap?.isRecycled == false

    Box(modifier) {
        if (!showWave) {
            content()
        } else if (reduceMotion) {
            // Reduced-motion opacity-only handoff (no 3D shatter travel).
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress.value }) {
                content()
            }
        } else {
            // Keep content mounted (alpha=0) during the wave so Coil/layout never reload or overdraw.
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0f }) {
                content()
            }
            ComposeCanvas(Modifier.fillMaxSize()) {
                val p = progress.value
                val oBmp = outBitmap ?: return@ComposeCanvas
                val iBmp = inBitmap ?: return@ComposeCanvas
                val oSh = outShader ?: return@ComposeCanvas
                val iSh = inShader ?: return@ComposeCanvas
                drawShatterWaveTransition(
                    w = size.width,
                    h = size.height,
                    progress = p,
                    direction = activeDirection,
                    outColB = oBmp,
                    inColB = iBmp,
                    outColorShader = oSh,
                    inColorShader = iSh,
                    matrixA = matrixA,
                    matrixB = matrixB,
                    paint = paint,
                    buffers = buffers,
                    cornerRadiusPx = cornerRadiusPx,
                    waveNonce = waveNonce,
                )
            }
        }
    }
}

private enum class ShatterDirection {
    RIGHT_TO_LEFT,
    LEFT_TO_RIGHT;

    companion object {
        fun fromTransitionDirection(direction: Int): ShatterDirection =
            if (direction < 0) LEFT_TO_RIGHT else RIGHT_TO_LEFT
    }
}

private object ShatterWaveMath {
    const val MIN_DURATION = 0.8f
    const val MAX_DURATION = 1.2f
    const val MAX_DELAY_PRIMARY = 0.9f
    const val MAX_DELAY_CROSS = 0.125f
    const val STRETCH = 0.145f
    const val TOTAL_DURATION = MAX_DURATION + MAX_DELAY_PRIMARY + MAX_DELAY_CROSS + (STRETCH * MAX_DURATION)
    const val SETTLE_PHASE_FRACTION = 0.96f
    // Snappy 1.15s wave for responsive skipping while preserving full 3D shatter arc.
    const val DURATION_MS = 1150
    const val CAMERA_Z_FACTOR = 0.65f

    fun easeInOutCubic(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return if (x < 0.5f) {
            4f * x * x * x
        } else {
            val f = -2f * x + 2f
            1f - (f * f * f) * 0.5f
        }
    }

    fun cubicBezier(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
        val u = 1f - t
        val uu = u * u
        val tt = t * t
        return (uu * u * p0) + (3f * uu * t * p1) + (3f * u * tt * p2) + (tt * t * p3)
    }

    fun mapLinear(x: Float, a1: Float, a2: Float, b1: Float, b2: Float): Float {
        val span = a2 - a1
        if (abs(span) < 1e-6f) return b1
        return b1 + (x - a1) * (b2 - b1) / span
    }

    fun baseTriangleDelay(
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        direction: ShatterDirection,
        isIncoming: Boolean,
    ): Float {
        val safeHalfW = halfW.coerceAtLeast(1e-3f)
        val safeHalfH = halfH.coerceAtLeast(1e-3f)
        val delayPrimary = when (direction) {
            ShatterDirection.RIGHT_TO_LEFT -> mapLinear(cx, +safeHalfW, -safeHalfW, 0f, MAX_DELAY_PRIMARY)
            ShatterDirection.LEFT_TO_RIGHT -> mapLinear(cx, -safeHalfW, +safeHalfW, 0f, MAX_DELAY_PRIMARY)
        }.coerceIn(0f, MAX_DELAY_PRIMARY)

        val delayCross = if (isIncoming) {
            mapLinear(abs(cy), 0f, safeHalfH, 0f, MAX_DELAY_CROSS)
        } else {
            mapLinear(abs(cy), 0f, safeHalfH, MAX_DELAY_CROSS, 0f)
        }.coerceIn(0f, MAX_DELAY_CROSS)

        return (delayPrimary + delayCross).coerceAtLeast(0f)
    }
}

private class FastRng(private var state: Int) {
    fun nextFloat(): Float {
        state += 0x6D2B79F5
        var t = state
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + (t xor (t ushr 7)) * (t or 61))
        val unsigned = (t xor (t ushr 14)).toLong() and 0xFFFFFFFFL
        return unsigned.toFloat() / 4294967296f
    }

    fun range(minVal: Float, maxVal: Float): Float = minVal + (maxVal - minVal) * nextFloat()

    fun spread(span: Float): Float = (nextFloat() - 0.5f) * span
}

private class SlideProjectionBuffers {
    companion object {
        const val Z_SLICES = 32
        const val FLAT_SLICE = 16
        const val HALF_SLICES = 16
    }

    var verts = FloatArray(0)
    var texs = FloatArray(0)
    var avgZ = FloatArray(0)
    var sliceOf = IntArray(0)
    val sliceHeads = IntArray(Z_SLICES + 1)
    var nextInSlice = IntArray(0)

    fun ensureCapacity(maxTriangles: Int) {
        if (avgZ.size < maxTriangles) {
            verts = FloatArray(maxTriangles * 6)
            texs = FloatArray(maxTriangles * 6)
            avgZ = FloatArray(maxTriangles)
            sliceOf = IntArray(maxTriangles)
            nextInSlice = IntArray(maxTriangles)
        }
    }

    fun resetSlices() {
        for (i in sliceHeads.indices) sliceHeads[i] = -1
    }
}

private class ShatterMeshBuffers {
    companion object {
        const val MAX_TRIS_PER_DRAW = 6_000
    }

    var builtW = -1f
        private set
    var builtH = -1f
        private set
    private var previousProgress = 1f
    private var previousWaveNonce = 0L

    private var builtCols = -1
    private var builtRows = -1
    var builtCornerRadius = -1f
        private set
    private var builtDirection: ShatterDirection? = null

    private val flatClipPath = AndroidPath()
    private var flatPathW = -1f
    private var flatPathH = -1f
    private var flatPathRx = -1f
    private var flatPathRy = -1f

    var triangleCount: Int = 0
        private set

    private var triCx = FloatArray(0)
    private var triCy = FloatArray(0)
    private var localVx = FloatArray(0)
    private var localVy = FloatArray(0)

    private var outDelay0 = FloatArray(0)
    private var outDelay1 = FloatArray(0)
    private var outDelay2 = FloatArray(0)
    private var outDuration = FloatArray(0)
    private var outC0x = FloatArray(0)
    private var outC0y = FloatArray(0)
    private var outC0z = FloatArray(0)
    private var outC1x = FloatArray(0)
    private var outC1y = FloatArray(0)
    private var outC1z = FloatArray(0)
    private var outBaseTex = FloatArray(0)

    private var inDelay0 = FloatArray(0)
    private var inDelay1 = FloatArray(0)
    private var inDelay2 = FloatArray(0)
    private var inDuration = FloatArray(0)
    private var inC0x = FloatArray(0)
    private var inC0y = FloatArray(0)
    private var inC0z = FloatArray(0)
    private var inC1x = FloatArray(0)
    private var inC1y = FloatArray(0)
    private var inC1z = FloatArray(0)
    private var inBaseTex = FloatArray(0)

    val outProj = SlideProjectionBuffers()
    val inProj = SlideProjectionBuffers()

    private var emitVerts = FloatArray(0)
    private var emitTexs = FloatArray(0)

    fun beginFrame(
        w: Float,
        h: Float,
        direction: ShatterDirection,
        radius: Float,
        progress: Float,
        waveNonce: Long,
    ): Boolean {
        val newWave = builtDirection != direction || previousWaveNonce != waveNonce || builtW < 0f
        if (newWave) ensureBuilt(w, h, direction, radius)
        val needsProjection = newWave || progress != previousProgress
        previousProgress = progress
        previousWaveNonce = waveNonce
        return needsProjection
    }

    fun updateFlatClipPath(meshW: Float, meshH: Float, rx: Float, ry: Float): AndroidPath {
        if (abs(meshW - flatPathW) > 0.25f ||
            abs(meshH - flatPathH) > 0.25f ||
            abs(rx - flatPathRx) > 0.25f ||
            abs(ry - flatPathRy) > 0.25f
        ) {
            flatClipPath.rewind()
            flatClipPath.addRoundRect(0f, 0f, meshW, meshH, rx, ry, AndroidPath.Direction.CW)
            flatPathW = meshW
            flatPathH = meshH
            flatPathRx = rx
            flatPathRy = ry
        }
        return flatClipPath
    }

    private fun ensureBuilt(
        width: Float,
        height: Float,
        direction: ShatterDirection,
        cornerRadiusPx: Float,
    ) {
        val minDim = min(width, height)
        // High-FPS tuning: 24..38 grid cells per axis (~1.1k-2.8k tris) keeps frame times <4ms on 90/120Hz panels.
        val gridDim = (minDim / 18f).toInt().coerceIn(24, 38)
        val cols = if (width >= height) gridDim else max(12, (gridDim * (width / height)).toInt())
        val rows = if (height >= width) gridDim else max(12, (gridDim * (height / width)).toInt())
        val clampedRadius = cornerRadiusPx.coerceIn(0f, minDim * 0.5f)

        if (abs(width - builtW) < 1f &&
            abs(height - builtH) < 1f &&
            cols == builtCols &&
            rows == builtRows &&
            abs(clampedRadius - builtCornerRadius) < 1f &&
            direction == builtDirection
        ) {
            return
        }

        builtW = width
        builtH = height
        builtCols = cols
        builtRows = rows
        builtCornerRadius = clampedRadius
        builtDirection = direction

        val maxCount = cols * rows * 2
        if (triCx.size < maxCount) {
            triCx = FloatArray(maxCount)
            triCy = FloatArray(maxCount)
            localVx = FloatArray(maxCount * 3)
            localVy = FloatArray(maxCount * 3)

            outDelay0 = FloatArray(maxCount)
            outDelay1 = FloatArray(maxCount)
            outDelay2 = FloatArray(maxCount)
            outDuration = FloatArray(maxCount)
            outC0x = FloatArray(maxCount)
            outC0y = FloatArray(maxCount)
            outC0z = FloatArray(maxCount)
            outC1x = FloatArray(maxCount)
            outC1y = FloatArray(maxCount)
            outC1z = FloatArray(maxCount)
            outBaseTex = FloatArray(maxCount * 6)

            inDelay0 = FloatArray(maxCount)
            inDelay1 = FloatArray(maxCount)
            inDelay2 = FloatArray(maxCount)
            inDuration = FloatArray(maxCount)
            inC0x = FloatArray(maxCount)
            inC0y = FloatArray(maxCount)
            inC0z = FloatArray(maxCount)
            inC1x = FloatArray(maxCount)
            inC1y = FloatArray(maxCount)
            inC1z = FloatArray(maxCount)
            inBaseTex = FloatArray(maxCount * 6)

            outProj.ensureCapacity(maxCount)
            inProj.ensureCapacity(maxCount)
            if (emitVerts.size < MAX_TRIS_PER_DRAW * 6) {
                emitVerts = FloatArray(MAX_TRIS_PER_DRAW * 6)
                emitTexs = FloatArray(MAX_TRIS_PER_DRAW * 6)
            }
        }

        val halfW = width * 0.5f
        val halfH = height * 0.5f
        val cellW = width / cols.toFloat()
        val cellH = height / rows.toFloat()
        val innerW = (halfW - clampedRadius).coerceAtLeast(0f)
        val innerH = (halfH - clampedRadius).coerceAtLeast(0f)

        val outRng = FastRng(0x51A77E11)
        val inRng = FastRng(0x3B9ACA07)

        var triIdx = 0
        for (r in 0 until rows) {
            val y0 = -halfH + r * cellH
            val y1 = y0 + cellH
            for (c in 0 until cols) {
                val x0 = -halfW + c * cellW
                val x1 = x0 + cellW

                triIdx = tryAddTriangle(
                    triIdx, x0, y0, x0, y1, x1, y0,
                    width, height, halfW, halfH, minDim, clampedRadius, innerW, innerH, direction, outRng, inRng,
                )
                triIdx = tryAddTriangle(
                    triIdx, x0, y1, x1, y1, x1, y0,
                    width, height, halfW, halfH, minDim, clampedRadius, innerW, innerH, direction, outRng, inRng,
                )
            }
        }
        triangleCount = triIdx
    }

    private fun tryAddTriangle(
        idx: Int,
        rawAx: Float,
        rawAy: Float,
        rawBx: Float,
        rawBy: Float,
        rawCx: Float,
        rawCy: Float,
        w: Float,
        h: Float,
        halfW: Float,
        halfH: Float,
        minDim: Float,
        radius: Float,
        innerW: Float,
        innerH: Float,
        direction: ShatterDirection,
        outRng: FastRng,
        inRng: FastRng,
    ): Int {
        var ax = rawAx
        var ay = rawAy
        var bx = rawBx
        var by = rawBy
        var cx = rawCx
        var cy = rawCy

        if (radius > 1f) {
            val outA = isOutsideCorner(ax, ay, innerW, innerH, radius)
            val outB = isOutsideCorner(bx, by, innerW, innerH, radius)
            val outC = isOutsideCorner(cx, cy, innerW, innerH, radius)
            if (outA && outB && outC) return idx
            if (outA) {
                val nx = clampCornerX(ax, ay, innerW, innerH, radius)
                val ny = clampCornerY(ax, ay, innerW, innerH, radius)
                ax = nx
                ay = ny
            }
            if (outB) {
                val nx = clampCornerX(bx, by, innerW, innerH, radius)
                val ny = clampCornerY(bx, by, innerW, innerH, radius)
                bx = nx
                by = ny
            }
            if (outC) {
                val nx = clampCornerX(cx, cy, innerW, innerH, radius)
                val ny = clampCornerY(cx, cy, innerW, innerH, radius)
                cx = nx
                cy = ny
            }
        }

        val centX = (ax + bx + cx) / 3f
        val centY = (ay + by + cy) / 3f
        triCx[idx] = centX
        triCy[idx] = centY

        val vBase = idx * 3
        localVx[vBase] = ax - centX
        localVy[vBase] = ay - centY
        localVx[vBase + 1] = bx - centX
        localVy[vBase + 1] = by - centY
        localVx[vBase + 2] = cx - centX
        localVy[vBase + 2] = cy - centY

        val tBase = idx * 6
        outBaseTex[tBase] = ax + halfW
        outBaseTex[tBase + 1] = ay + halfH
        outBaseTex[tBase + 2] = bx + halfW
        outBaseTex[tBase + 3] = by + halfH
        outBaseTex[tBase + 4] = cx + halfW
        outBaseTex[tBase + 5] = cy + halfH

        System.arraycopy(outBaseTex, tBase, inBaseTex, tBase, 6)

        val outDur = outRng.range(ShatterWaveMath.MIN_DURATION, ShatterWaveMath.MAX_DURATION)
        val outBaseDelay = ShatterWaveMath.baseTriangleDelay(centX, centY, halfW, halfH, direction, isIncoming = false)
        outDuration[idx] = outDur
        outDelay0[idx] = outBaseDelay + outRng.nextFloat() * ShatterWaveMath.STRETCH * outDur
        outDelay1[idx] = outBaseDelay + outRng.nextFloat() * ShatterWaveMath.STRETCH * outDur
        outDelay2[idx] = outBaseDelay + outRng.nextFloat() * ShatterWaveMath.STRETCH * outDur
        populateControlVectors(
            idx, centY, w, h, minDim, direction, +1f, outRng,
            outC0x, outC0y, outC0z, outC1x, outC1y, outC1z,
        )

        val inDur = inRng.range(ShatterWaveMath.MIN_DURATION, ShatterWaveMath.MAX_DURATION)
        val inBaseDelay = ShatterWaveMath.baseTriangleDelay(centX, centY, halfW, halfH, direction, isIncoming = true)
        inDuration[idx] = inDur
        inDelay0[idx] = inBaseDelay + inRng.nextFloat() * ShatterWaveMath.STRETCH * inDur
        inDelay1[idx] = inBaseDelay + inRng.nextFloat() * ShatterWaveMath.STRETCH * inDur
        inDelay2[idx] = inBaseDelay + inRng.nextFloat() * ShatterWaveMath.STRETCH * inDur
        populateControlVectors(
            idx, centY, w, h, minDim, direction, -1f, inRng,
            inC0x, inC0y, inC0z, inC1x, inC1y, inC1z,
        )
        return idx + 1
    }

    private fun isOutsideCorner(x: Float, y: Float, innerW: Float, innerH: Float, r: Float): Boolean {
        val ax = abs(x)
        val ay = abs(y)
        if (ax <= innerW || ay <= innerH) return false
        val dx = (ax - innerW) / r
        val dy = (ay - innerH) / r
        return (dx * dx + dy * dy) > 1f
    }

    private fun clampCornerX(x: Float, y: Float, innerW: Float, innerH: Float, r: Float): Float {
        val dx = (abs(x) - innerW) / r
        val dy = (abs(y) - innerH) / r
        val dist = hypot(dx, dy).coerceAtLeast(1e-4f)
        return (if (x >= 0f) 1f else -1f) * (innerW + (dx / dist) * r)
    }

    private fun clampCornerY(x: Float, y: Float, innerW: Float, innerH: Float, r: Float): Float {
        val dx = (abs(x) - innerW) / r
        val dy = (abs(y) - innerH) / r
        val dist = hypot(dx, dy).coerceAtLeast(1e-4f)
        return (if (y >= 0f) 1f else -1f) * (innerH + (dy / dist) * r)
    }

    private fun populateControlVectors(
        idx: Int,
        centY: Float,
        w: Float,
        h: Float,
        minDim: Float,
        direction: ShatterDirection,
        sign: Float,
        rng: FastRng,
        c0xArr: FloatArray,
        c0yArr: FloatArray,
        c0zArr: FloatArray,
        c1xArr: FloatArray,
        c1yArr: FloatArray,
        c1zArr: FloatArray,
    ) {
        val maxDim = max(w, h)
        val zAmp = 0.22f * maxDim
        val xSign = if (direction == ShatterDirection.RIGHT_TO_LEFT) -sign else sign
        val sy = if (centY >= 0f) 1f else -1f

        c0xArr[idx] = xSign * rng.range(0.1f, 0.3f) * 0.50f * w
        c0yArr[idx] = sign * sy * rng.range(0.1f, 0.3f) * 1.167f * minDim
        c0zArr[idx] = sign * rng.spread(zAmp)

        c1xArr[idx] = xSign * rng.range(0.3f, 0.6f) * 0.50f * w
        c1yArr[idx] = sign * (-sy) * rng.range(0.3f, 0.6f) * 1.167f * minDim
        c1zArr[idx] = sign * rng.spread(zAmp)
    }

    fun projectSlide(
        isIncoming: Boolean,
        uTime: Float,
        halfW: Float,
        halfH: Float,
        camZ: Float,
        zRange: Float,
    ) {
        val target = if (isIncoming) inProj else outProj
        target.resetSlices()

        val d0Arr = if (isIncoming) inDelay0 else outDelay0
        val d1Arr = if (isIncoming) inDelay1 else outDelay1
        val d2Arr = if (isIncoming) inDelay2 else outDelay2
        val durArr = if (isIncoming) inDuration else outDuration
        val c0xArr = if (isIncoming) inC0x else outC0x
        val c0yArr = if (isIncoming) inC0y else outC0y
        val c0zArr = if (isIncoming) inC0z else outC0z
        val c1xArr = if (isIncoming) inC1x else outC1x
        val c1yArr = if (isIncoming) inC1y else outC1y
        val c1zArr = if (isIncoming) inC1z else outC1z
        val texSrc = if (isIncoming) inBaseTex else outBaseTex

        val projVerts = target.verts
        val projTexs = target.texs
        val projZ = target.avgZ
        val projSlice = target.sliceOf
        val sliceHeads = target.sliceHeads
        val nextInSlice = target.nextInSlice

        val safeZRange = zRange.coerceAtLeast(1f)
        val minPerspZ = camZ * 0.25f

        var activeCount = 0
        for (i in 0 until triangleCount) {
            val dur = durArr[i]
            val td0 = d0Arr[i]
            val td1 = d1Arr[i]
            val td2 = d2Arr[i]

            val minD = min(td0, min(td1, td2))
            val maxD = max(td0, max(td1, td2))

            if (uTime <= minD && isIncoming) continue
            if (uTime >= maxD + dur && !isIncoming) continue

            if (uTime <= minD || uTime >= maxD + dur) {
                val outVBase = activeCount * 6
                val inTBase = i * 6
                System.arraycopy(texSrc, inTBase, projVerts, outVBase, 6)
                System.arraycopy(texSrc, inTBase, projTexs, outVBase, 6)
                projZ[activeCount] = 0f
                val slice = SlideProjectionBuffers.FLAT_SLICE
                projSlice[activeCount] = slice
                nextInSlice[activeCount] = sliceHeads[slice]
                sliceHeads[slice] = activeCount
                activeCount++
                continue
            }

            val tp0 = ShatterWaveMath.easeInOutCubic((uTime - td0).coerceIn(0f, dur) / dur)
            val tp1 = ShatterWaveMath.easeInOutCubic((uTime - td1).coerceIn(0f, dur) / dur)
            val tp2 = ShatterWaveMath.easeInOutCubic((uTime - td2).coerceIn(0f, dur) / dur)

            val sc0 = if (isIncoming) tp0 else (1f - tp0)
            val sc1 = if (isIncoming) tp1 else (1f - tp1)
            val sc2 = if (isIncoming) tp2 else (1f - tp2)
            if (sc0 + sc1 + sc2 <= 0.005f) continue

            val cx0 = triCx[i]
            val cy0 = triCy[i]
            val p1x = cx0 + c0xArr[i]
            val p1y = cy0 + c0yArr[i]
            val p1z = c0zArr[i]
            val p2x = cx0 + c1xArr[i]
            val p2y = cy0 + c1yArr[i]
            val p2z = c1zArr[i]

            val vBase = i * 3
            val outVBase = activeCount * 6
            val inTBase = i * 6

            val bx0 = ShatterWaveMath.cubicBezier(cx0, p1x, p2x, cx0, tp0)
            val by0 = ShatterWaveMath.cubicBezier(cy0, p1y, p2y, cy0, tp0)
            val bz0 = ShatterWaveMath.cubicBezier(0f, p1z, p2z, 0f, tp0)
            val persp0 = camZ / (camZ - bz0).coerceAtLeast(minPerspZ)
            projVerts[outVBase] = halfW + (bx0 + localVx[vBase] * sc0) * persp0
            projVerts[outVBase + 1] = halfH + (by0 + localVy[vBase] * sc0) * persp0

            val bx1 = ShatterWaveMath.cubicBezier(cx0, p1x, p2x, cx0, tp1)
            val by1 = ShatterWaveMath.cubicBezier(cy0, p1y, p2y, cy0, tp1)
            val bz1 = ShatterWaveMath.cubicBezier(0f, p1z, p2z, 0f, tp1)
            val persp1 = camZ / (camZ - bz1).coerceAtLeast(minPerspZ)
            projVerts[outVBase + 2] = halfW + (bx1 + localVx[vBase + 1] * sc1) * persp1
            projVerts[outVBase + 3] = halfH + (by1 + localVy[vBase + 1] * sc1) * persp1

            val bx2 = ShatterWaveMath.cubicBezier(cx0, p1x, p2x, cx0, tp2)
            val by2 = ShatterWaveMath.cubicBezier(cy0, p1y, p2y, cy0, tp2)
            val bz2 = ShatterWaveMath.cubicBezier(0f, p1z, p2z, 0f, tp2)
            val persp2 = camZ / (camZ - bz2).coerceAtLeast(minPerspZ)
            projVerts[outVBase + 4] = halfW + (bx2 + localVx[vBase + 2] * sc2) * persp2
            projVerts[outVBase + 5] = halfH + (by2 + localVy[vBase + 2] * sc2) * persp2

            System.arraycopy(texSrc, inTBase, projTexs, outVBase, 6)

            val zMean = (bz0 + bz1 + bz2) / 3f
            projZ[activeCount] = zMean
            val slice = if (zMean < 0f) {
                val n = ((zMean + safeZRange) / safeZRange).coerceIn(0f, 0.999f)
                (n * SlideProjectionBuffers.HALF_SLICES).toInt().coerceIn(0, SlideProjectionBuffers.HALF_SLICES - 1)
            } else {
                val n = (zMean / safeZRange).coerceIn(0f, 0.999f)
                (SlideProjectionBuffers.FLAT_SLICE + 1) +
                    (n * SlideProjectionBuffers.HALF_SLICES).toInt().coerceIn(0, SlideProjectionBuffers.HALF_SLICES - 1)
            }
            projSlice[activeCount] = slice
            nextInSlice[activeCount] = sliceHeads[slice]
            sliceHeads[slice] = activeCount
            activeCount++
        }
    }

    fun drawSlice(
        nativeCanvas: Canvas,
        slide: SlideProjectionBuffers,
        slice: Int,
        paint: AndroidPaint,
    ) {
        var idx = slide.sliceHeads[slice]
        if (idx == -1) return

        val srcVerts = slide.verts
        val srcTexs = slide.texs
        val nextInSlice = slide.nextInSlice

        while (idx != -1) {
            var emitTris = 0
            while (idx != -1 && emitTris < MAX_TRIS_PER_DRAW) {
                val src = idx * 6
                val dst = emitTris * 6
                System.arraycopy(srcVerts, src, emitVerts, dst, 6)
                System.arraycopy(srcTexs, src, emitTexs, dst, 6)
                emitTris++
                idx = nextInSlice[idx]
            }
            if (emitTris > 0) {
                nativeCanvas.drawVertices(
                    Canvas.VertexMode.TRIANGLES,
                    emitTris * 6,
                    emitVerts,
                    0,
                    emitTexs,
                    0,
                    null,
                    0,
                    null,
                    0,
                    0,
                    paint,
                )
            }
        }
    }
}

private fun DrawScope.drawShatterWaveTransition(
    w: Float,
    h: Float,
    progress: Float,
    direction: Int,
    outColB: Bitmap,
    inColB: Bitmap,
    outColorShader: BitmapShader,
    inColorShader: BitmapShader,
    matrixA: Matrix,
    matrixB: Matrix,
    paint: AndroidPaint,
    buffers: ShatterMeshBuffers,
    cornerRadiusPx: Float = 0f,
    waveNonce: Long = 0L,
) {
    if (w <= 1f || h <= 1f || outColB.isRecycled || inColB.isRecycled ||
        outColB.width <= 0 || outColB.height <= 0 || inColB.width <= 0 || inColB.height <= 0
    ) return

    val shatterDir = ShatterDirection.fromTransitionDirection(direction)
    val effectiveRadius = cornerRadiusPx.coerceIn(0f, min(w, h) * 0.5f)
    val needsProjection = buffers.beginFrame(w, h, shatterDir, effectiveRadius, progress, waveNonce)
    val meshW = buffers.builtW
    val meshH = buffers.builtH
    val clipRx = if (effectiveRadius > 0.5f) effectiveRadius * (meshW / w) else 0f
    val clipRy = if (effectiveRadius > 0.5f) effectiveRadius * (meshH / h) else 0f

    val p = progress.coerceIn(0f, 1f)
    val waveP = (p / ShatterWaveMath.SETTLE_PHASE_FRACTION).coerceIn(0f, 1f)
    val uTime = waveP * ShatterWaveMath.TOTAL_DURATION
    val halfW = meshW * 0.5f
    val halfH = meshH * 0.5f
    val maxDim = max(meshW, meshH)
    val camZ = maxDim * ShatterWaveMath.CAMERA_Z_FACTOR
    val zRange = 0.22f * maxDim

    updateCropShaderMatrix(matrixA, outColB.width, outColB.height, w, h)
    matrixA.postScale(meshW / w, meshH / h)
    outColorShader.setLocalMatrix(matrixA)

    updateCropShaderMatrix(matrixB, inColB.width, inColB.height, w, h)
    matrixB.postScale(meshW / w, meshH / h)
    inColorShader.setLocalMatrix(matrixB)

    if (needsProjection) {
        buffers.projectSlide(isIncoming = false, uTime = uTime, halfW = halfW, halfH = halfH, camZ = camZ, zRange = zRange)
        buffers.projectSlide(isIncoming = true, uTime = uTime, halfW = halfW, halfH = halfH, camZ = camZ, zRange = zRange)
    }

    val flatClipPath = if (effectiveRadius > 0.5f) buffers.updateFlatClipPath(meshW, meshH, clipRx, clipRy) else null
    val native = drawContext.canvas.nativeCanvas
    val prevAA = paint.isAntiAlias
    paint.isAntiAlias = false
    paint.alpha = 255

    val meshSave = native.save()
    try {
        native.scale(w / meshW, h / meshH)
        for (slice in 0..SlideProjectionBuffers.Z_SLICES) {
            val clipFlat = slice == SlideProjectionBuffers.FLAT_SLICE &&
                flatClipPath != null &&
                (buffers.outProj.sliceHeads[slice] != -1 || buffers.inProj.sliceHeads[slice] != -1)
            val sliceSave = if (clipFlat) {
                native.save().also { native.clipPath(flatClipPath) }
            } else {
                -1
            }
            try {
                if (slice == SlideProjectionBuffers.FLAT_SLICE || (slice and 1) == 0) {
                    paint.shader = outColorShader
                    buffers.drawSlice(native, buffers.outProj, slice, paint)
                    paint.shader = inColorShader
                    buffers.drawSlice(native, buffers.inProj, slice, paint)
                } else {
                    paint.shader = inColorShader
                    buffers.drawSlice(native, buffers.inProj, slice, paint)
                    paint.shader = outColorShader
                    buffers.drawSlice(native, buffers.outProj, slice, paint)
                }
            } finally {
                if (sliceSave >= 0) native.restoreToCount(sliceSave)
            }
        }
    } finally {
        paint.shader = null
        paint.isAntiAlias = prevAA
        native.restoreToCount(meshSave)
    }
}

private fun updateCropShaderMatrix(
    matrix: Matrix,
    bmpW: Int,
    bmpH: Int,
    viewW: Float,
    viewH: Float,
) {
    val safeW = bmpW.coerceAtLeast(1).toFloat()
    val safeH = bmpH.coerceAtLeast(1).toFloat()
    val scale = max(viewW / safeW, viewH / safeH)
    val drawW = safeW * scale
    val drawH = safeH * scale
    matrix.reset()
    matrix.setScale(scale, scale)
    matrix.postTranslate((viewW - drawW) * 0.5f, (viewH - drawH) * 0.5f)
}
