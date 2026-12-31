package app.flameproject.gallery.data.editor

import android.graphics.Bitmap
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class ShadowPixelResult(
    val pixels: IntArray,
    val width: Int,
    val height: Int,
    val offsetX: Float,
    val offsetY: Float,
    val padPx: Int
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ShadowPixelResult) return false
        return width == other.width &&
            height == other.height &&
            offsetX == other.offsetX &&
            offsetY == other.offsetY &&
            padPx == other.padPx &&
            pixels.contentEquals(other.pixels)
    }

    override fun hashCode(): Int {
        var result = pixels.contentHashCode()
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + offsetX.hashCode()
        result = 31 * result + offsetY.hashCode()
        result = 31 * result + padPx
        return result
    }
}

data class BitmapShadowResult(
    val bitmap: Bitmap,
    val offsetX: Float,
    val offsetY: Float,
    val padPx: Int
)

/**
 * Multi-core pixel DSP engine for photo adjustments, color filters, effects,
 * auto-enhance histogram analysis, and Photoshop-style drop shadows.
 */
object PhotoEffectsDsp {

    private const val PARAM_EPSILON = 1e-3f
    private const val MAX_WORKERS = 8

    private val IDENTITY_COLOR_MATRIX = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    // -------------------------------------------------------------------------
    // Public pure-Kotlin pixel APIs (100% JVM unit-testable)
    // -------------------------------------------------------------------------

    fun buildFilterColorMatrix(preset: PhotoFilterPreset, strength: Float): FloatArray {
        val s = strength.coerceIn(0f, 1f)
        if (preset == PhotoFilterPreset.ORIGINAL || s <= 1e-4f) {
            return IDENTITY_COLOR_MATRIX.copyOf()
        }
        val target = when (preset) {
            PhotoFilterPreset.ORIGINAL -> IDENTITY_COLOR_MATRIX
            PhotoFilterPreset.VIVID -> floatArrayOf(
                1.24f, -0.10f, -0.06f, 0f, -4f,
                -0.06f, 1.22f, -0.08f, 0f, -4f,
                -0.08f, -0.10f, 1.26f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilterPreset.WARM_FILM -> floatArrayOf(
                1.12f, 0.04f, -0.04f, 0f, 8f,
                0.02f, 1.04f, -0.02f, 0f, 4f,
                -0.04f, -0.02f, 0.90f, 0f, -4f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilterPreset.COOL_FUJI -> floatArrayOf(
                0.92f, 0.02f, 0.04f, 0f, -4f,
                -0.02f, 1.05f, 0.04f, 0f, 2f,
                0.02f, 0.06f, 1.12f, 0f, 8f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilterPreset.SOFT_AIRY -> floatArrayOf(
                0.94f, 0.04f, 0.02f, 0f, 14f,
                0.03f, 0.94f, 0.03f, 0f, 14f,
                0.03f, 0.04f, 0.92f, 0f, 16f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilterPreset.VINTAGE -> floatArrayOf(
                0.86f, 0.22f, 0.08f, 0f, 16f,
                0.10f, 0.84f, 0.08f, 0f, 10f,
                0.06f, 0.14f, 0.68f, 0f, 6f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilterPreset.MONO_CONTRAST -> floatArrayOf(
                0.41f, 0.74f, 0.10f, 0f, -24f,
                0.41f, 0.74f, 0.10f, 0f, -24f,
                0.41f, 0.74f, 0.10f, 0f, -24f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilterPreset.NOIR_SILVER -> floatArrayOf(
                0.31f, 0.99f, 0.11f, 0f, -38f,
                0.31f, 0.99f, 0.11f, 0f, -38f,
                0.31f, 0.99f, 0.11f, 0f, -38f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilterPreset.TEAL_ORANGE -> floatArrayOf(
                1.18f, 0.06f, -0.14f, 0f, 6f,
                -0.04f, 1.02f, 0.08f, 0f, 2f,
                -0.12f, 0.14f, 1.08f, 0f, 6f,
                0f, 0f, 0f, 1f, 0f
            )
            PhotoFilterPreset.CYBER -> floatArrayOf(
                1.26f, -0.16f, 0.18f, 0f, -8f,
                -0.10f, 1.04f, 0.16f, 0f, -4f,
                0.14f, 0.08f, 1.24f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
        }
        return FloatArray(20) { i ->
            IDENTITY_COLOR_MATRIX[i] + (target[i] - IDENTITY_COLOR_MATRIX[i]) * s
        }
    }

    suspend fun applyAdjustmentsToPixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        adjust: ColorAdjustState,
        filter: PhotoFilterPreset = PhotoFilterPreset.ORIGINAL,
        filterStrength: Float = 1f
    ) {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return
        val effectiveFilterStrength = filterStrength.coerceIn(0f, 1f)
        val hasFilter = filter != PhotoFilterPreset.ORIGINAL && effectiveFilterStrength > 1e-4f
        if (adjust.isDefault && !hasFilter) return

        val matrix = if (hasFilter) buildFilterColorMatrix(filter, effectiveFilterStrength) else null

        val brightOffset = adjust.brightness.coerceIn(-1f, 1f) * 68f
        val brightGain = 1f + adjust.brightness.coerceIn(-1f, 1f) * 0.25f
        val contrastClamped = adjust.contrast.coerceIn(-1f, 1f)
        val contrastScale = if (contrastClamped >= 0f) {
            1f + contrastClamped * 0.85f
        } else {
            1f + contrastClamped * 0.65f
        }
        val satScale = (1f + adjust.saturation.coerceIn(-1f, 1f)).coerceIn(0f, 2f)
        val warmShift = adjust.warmth.coerceIn(-1f, 1f) * 34f
        val tintClamped = adjust.tint.coerceIn(-1f, 1f)
        val tintG = -tintClamped * 28f
        val tintRB = tintClamped * 14f
        val highlights = adjust.highlights.coerceIn(-1f, 1f) * 65f
        val shadows = adjust.shadows.coerceIn(-1f, 1f) * 65f
        val hasHighlightsOrShadows = abs(highlights) > 1e-3f || abs(shadows) > 1e-3f
        val vignette = adjust.vignette.coerceIn(0f, 1f)
        val hasVignette = vignette > 1e-4f

        val cx = (width - 1) * 0.5f
        val cy = (height - 1) * 0.5f
        val invCx = 1f / max(1f, cx)
        val invCy = 1f / max(1f, cy)

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                val dy = if (hasVignette) (y - cy) * invCy else 0f
                val dy2 = dy * dy
                for (x in 0 until width) {
                    val idx = rowOff + x
                    val argb = pixels[idx]
                    val a = argb ushr 24
                    var r = ((argb ushr 16) and 0xFF).toFloat()
                    var g = ((argb ushr 8) and 0xFF).toFloat()
                    var b = (argb and 0xFF).toFloat()

                    r = r * brightGain + brightOffset + warmShift + tintRB
                    g = g * brightGain + brightOffset + tintG
                    b = b * brightGain + brightOffset - warmShift + tintRB

                    if (hasHighlightsOrShadows) {
                        val luma = ((0.299f * r + 0.587f * g + 0.114f * b) / 255f).coerceIn(0f, 1f)
                        val invLuma = 1f - luma
                        val toneDelta = shadows * (invLuma * invLuma) + highlights * (luma * luma)
                        r += toneDelta
                        g += toneDelta
                        b += toneDelta
                    }

                    if (abs(contrastScale - 1f) > 1e-4f) {
                        r = (r - 128f) * contrastScale + 128f
                        g = (g - 128f) * contrastScale + 128f
                        b = (b - 128f) * contrastScale + 128f
                    }

                    if (abs(satScale - 1f) > 1e-4f) {
                        val luma = 0.299f * r + 0.587f * g + 0.114f * b
                        r = luma + (r - luma) * satScale
                        g = luma + (g - luma) * satScale
                        b = luma + (b - luma) * satScale
                    }

                    if (matrix != null) {
                        val nr = matrix[0] * r + matrix[1] * g + matrix[2] * b + matrix[4]
                        val ng = matrix[5] * r + matrix[6] * g + matrix[7] * b + matrix[9]
                        val nb = matrix[10] * r + matrix[11] * g + matrix[12] * b + matrix[14]
                        r = nr
                        g = ng
                        b = nb
                    }

                    if (hasVignette) {
                        val dx = (x - cx) * invCx
                        val d2 = dx * dx + dy2
                        val falloff = smoothstep(0.25f, 1.55f, d2)
                        val vigMul = (1f - vignette * 0.72f * falloff).coerceIn(0.12f, 1f)
                        r *= vigMul
                        g *= vigMul
                        b *= vigMul
                    }

                    pixels[idx] = packArgb(a, clampByte(r), clampByte(g), clampByte(b))
                }
            }
        }
    }

    fun computeAutoEnhance(pixels: IntArray, width: Int, height: Int): ColorAdjustState {
        if (width <= 0 || height <= 0 || pixels.size < width * height) {
            return ColorAdjustState()
        }
        val total = width * height
        val stride = max(1, sqrt(total.toDouble() / 16384.0).roundToInt())
        val hist = IntArray(256)
        var samples = 0
        var sumSat = 0.0
        var sumR = 0.0
        var sumB = 0.0

        var y = 0
        while (y < height) {
            val rowOff = y * width
            var x = 0
            while (x < width) {
                val argb = pixels[rowOff + x]
                val a = (argb ushr 24) and 0xFF
                if (a > 16) {
                    val r = (argb ushr 16) and 0xFF
                    val g = (argb ushr 8) and 0xFF
                    val b = argb and 0xFF
                    val luma = ((77 * r + 150 * g + 29 * b) shr 8).coerceIn(0, 255)
                    hist[luma]++
                    val maxC = max(r, max(g, b))
                    val minC = min(r, min(g, b))
                    val sat = if (maxC > 0) (maxC - minC).toDouble() / maxC.toDouble() else 0.0
                    sumSat += sat
                    sumR += r
                    sumB += b
                    samples++
                }
                x += stride
            }
            y += stride
        }

        if (samples == 0) return ColorAdjustState()

        val p02 = histogramPercentile(hist, samples, 0.02f)
        val p50 = histogramPercentile(hist, samples, 0.50f)
        val p98 = histogramPercentile(hist, samples, 0.98f)
        val meanSat = (sumSat / samples).toFloat()
        val span = (p98 - p02).coerceAtLeast(1)

        val brightness = when {
            p50 < 114 -> ((126f - p50) / 220f).coerceIn(0f, 0.34f)
            p50 > 152 -> ((138f - p50) / 240f).coerceIn(-0.26f, 0f)
            else -> 0f
        }

        val contrast = if (span < 198) {
            ((206f - span) / 260f).coerceIn(0f, 0.30f)
        } else {
            0.05f
        }

        val shadows = if (p02 < 14 && p50 < 110) {
            ((110f - p50) / 240f).coerceIn(0.08f, 0.26f)
        } else {
            0f
        }

        val highlights = if (p98 > 246 && p50 > 135) {
            (-((p98 - 240f) / 80f)).coerceIn(-0.22f, -0.06f)
        } else {
            0f
        }

        val saturation = if (meanSat < 0.34f) {
            ((0.36f - meanSat) * 0.72f).coerceIn(0.04f, 0.24f)
        } else {
            0f
        }

        val rbDiff = ((sumB - sumR) / samples).toFloat()
        val warmth = if (abs(rbDiff) > 22f) {
            (rbDiff / 240f).coerceIn(-0.10f, 0.10f)
        } else {
            0f
        }

        return ColorAdjustState(
            brightness = roundTwoDecimals(brightness),
            contrast = roundTwoDecimals(contrast),
            saturation = roundTwoDecimals(saturation),
            warmth = roundTwoDecimals(warmth),
            highlights = roundTwoDecimals(highlights),
            shadows = roundTwoDecimals(shadows)
        )
    }

    suspend fun applyEffectsToPixels(
        src: IntArray,
        width: Int,
        height: Int,
        effects: List<EffectLayer>
    ): IntArray {
        if (width <= 0 || height <= 0 || src.size < width * height) {
            return src.copyOf()
        }
        val active = effects.filter { it.enabled }
        if (active.isEmpty()) return src.copyOf()

        var current = src
        for (layer in active) {
            current = applyEffectToPixels(current, width, height, layer)
        }
        return if (current === src) src.copyOf() else current
    }

    suspend fun applyEffectToPixels(
        src: IntArray,
        width: Int,
        height: Int,
        layer: EffectLayer
    ): IntArray {
        if (!layer.enabled || width <= 0 || height <= 0 || src.size < width * height) {
            return src.copyOf()
        }
        val p = layer.primaryParam.coerceIn(0f, 1f)
        val s = layer.secondaryParam.coerceIn(0f, 1f)
        val t = layer.toggleParam

        return when (layer.type) {
            EffectType.GAUSSIAN_BLUR -> applyGaussianBlur(src, width, height, p)
            EffectType.BOX_BLUR -> applyBoxBlur(src, width, height, p)
            EffectType.MOTION_BLUR -> applyMotionBlur(src, width, height, p, s)
            EffectType.RADIAL_BLUR -> applyRadialBlur(src, width, height, p, t)
            EffectType.TILT_SHIFT_BLUR -> applyTiltShiftBlur(src, width, height, p, s)

            EffectType.TWIRL -> applyTwirl(src, width, height, p, s)
            EffectType.SPHERIZE -> applySpherize(src, width, height, p)
            EffectType.WAVE_RIPPLE -> applyWaveRipple(src, width, height, p, s)

            EffectType.ADD_NOISE -> applyAddNoise(src, width, height, p, t)
            EffectType.MEDIAN_DENOISE -> applyMedianDenoise(src, width, height, p)

            EffectType.MOSAIC -> applyMosaic(src, width, height, p)
            EffectType.HALFTONE -> applyHalftone(src, width, height, p)
            EffectType.CRYSTALLIZE -> applyCrystallize(src, width, height, p)

            EffectType.UNSHARP_MASK -> applyUnsharpMask(src, width, height, p, s)
            EffectType.CLARITY -> applyClarity(src, width, height, p)

            EffectType.EMBOSS -> applyEmboss(src, width, height, p, s)
            EffectType.FIND_EDGES -> applyFindEdges(src, width, height, p)
            EffectType.POSTERIZE -> applyPosterize(src, width, height, p)
            EffectType.CHROMATIC_ABERRATION -> applyChromaticAberration(src, width, height, p)
            EffectType.BLOOM_GLOW -> applyBloomGlow(src, width, height, p, s)
        }
    }

    /**
     * Renders a Photoshop-grade drop shadow onto a padded alpha mask:
     * 1. Pads canvas so outer blur never clips.
     * 2. Applies Spread via O(W*H) separable sliding-window morphological max dilation.
     * 3. Applies Size via 3-pass sliding-window Gaussian-approximated box blur.
     * 4. Tints by [DropShadowStyle.colorArgb] and [DropShadowStyle.opacity], computing
     *    Global Light shadow offset (135° casts bottom-right).
     */
    fun renderDropShadowPixels(
        srcArgb: IntArray,
        width: Int,
        height: Int,
        shadow: DropShadowStyle,
        scaleFactor: Float = 1f
    ): ShadowPixelResult {
        if (width <= 0 || height <= 0 || srcArgb.size < width * height) {
            return ShadowPixelResult(IntArray(0), 0, 0, 0f, 0f, 0)
        }
        val scale = scaleFactor.coerceAtLeast(0.01f)
        val scaledSize = shadow.sizePx.coerceAtLeast(0f) * scale
        val scaledDist = shadow.distancePx.coerceAtLeast(0f) * scale
        val spread = shadow.spreadPercent.coerceIn(0f, 100f)
        val opacity = shadow.opacity.coerceIn(0f, 1f)

        val padPx = ceil(scaledSize * 1.4f + 4f).toInt().coerceAtLeast(4)
        val outW = width + padPx * 2
        val outH = height + padPx * 2

        val angleRad = Math.toRadians(shadow.angleDeg.toDouble())
        val offsetX = (-cos(angleRad) * scaledDist).toFloat()
        val offsetY = (sin(angleRad) * scaledDist).toFloat()

        if (!shadow.enabled || opacity <= 1e-4f) {
            return ShadowPixelResult(IntArray(outW * outH), outW, outH, offsetX, offsetY, padPx)
        }

        val alpha = IntArray(outW * outH)
        for (y in 0 until height) {
            val srcOff = y * width
            val dstOff = (y + padPx) * outW + padPx
            for (x in 0 until width) {
                alpha[dstOff + x] = (srcArgb[srcOff + x] ushr 24) and 0xFF
            }
        }

        val dilateRadius = (scaledSize * (spread / 100f)).roundToInt().coerceAtLeast(0)
        val blurRadius = (scaledSize * (1f - (spread / 100f) * 0.85f)).roundToInt().coerceAtLeast(0)

        val scratch = IntArray(outW * outH)
        if (dilateRadius > 0) {
            dilateAlphaSeparable(alpha, scratch, outW, outH, dilateRadius)
        }

        if (blurRadius > 0) {
            val sigma = (blurRadius * 0.5f).coerceAtLeast(0.75f)
            val radii = boxesForGaussRadii(sigma, passes = 3)
            for (r in radii) {
                if (r > 0) {
                    boxBlurAlphaZeroBoundary(alpha, scratch, outW, outH, r)
                }
            }
        }

        val rgb = shadow.colorArgb and 0x00FFFFFF
        val colorAlpha = ((shadow.colorArgb ushr 24) and 0xFF) / 255f
        val effectiveOpacity = (opacity * colorAlpha).coerceIn(0f, 1f)
        val outPixels = IntArray(outW * outH)
        for (i in outPixels.indices) {
            val a = (alpha[i] * effectiveOpacity + 0.5f).toInt().coerceIn(0, 255)
            outPixels[i] = if (a == 0) 0 else (a shl 24) or rgb
        }

        return ShadowPixelResult(
            pixels = outPixels,
            width = outW,
            height = outH,
            offsetX = offsetX,
            offsetY = offsetY,
            padPx = padPx
        )
    }

    // -------------------------------------------------------------------------
    // Android Bitmap convenience wrappers
    // -------------------------------------------------------------------------

    suspend fun applyEffects(source: Bitmap, effects: List<EffectLayer>): Bitmap {
        val active = effects.filter { it.enabled }
        val (argbBitmap, ownedCopy) = ensureSoftwareArgb(source)
        try {
            if (active.isEmpty()) {
                return argbBitmap.copy(Bitmap.Config.ARGB_8888, true)
            }
            val w = argbBitmap.width
            val h = argbBitmap.height
            val pixels = IntArray(w * h)
            argbBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val result = applyEffectsToPixels(pixels, w, h, active)
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            out.setPixels(result, 0, w, 0, 0, w, h)
            return out
        } finally {
            if (ownedCopy) argbBitmap.recycle()
        }
    }

    suspend fun applyAdjustAndFilter(
        source: Bitmap,
        adjust: ColorAdjustState,
        filter: PhotoFilterPreset = PhotoFilterPreset.ORIGINAL,
        filterStrength: Float = 1f
    ): Bitmap {
        val (argbBitmap, ownedCopy) = ensureSoftwareArgb(source)
        try {
            val w = argbBitmap.width
            val h = argbBitmap.height
            val pixels = IntArray(w * h)
            argbBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            applyAdjustmentsToPixels(pixels, w, h, adjust, filter, filterStrength)
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            out.setPixels(pixels, 0, w, 0, 0, w, h)
            return out
        } finally {
            if (ownedCopy) argbBitmap.recycle()
        }
    }

    suspend fun applyAdjustFilterAndEffects(
        source: Bitmap,
        adjust: ColorAdjustState,
        filter: PhotoFilterPreset = PhotoFilterPreset.ORIGINAL,
        filterStrength: Float = 1f,
        effects: List<EffectLayer> = emptyList()
    ): Bitmap {
        val (argbBitmap, ownedCopy) = ensureSoftwareArgb(source)
        try {
            val w = argbBitmap.width
            val h = argbBitmap.height
            val pixels = IntArray(w * h)
            argbBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            applyAdjustmentsToPixels(pixels, w, h, adjust, filter, filterStrength)
            val finalPixels = applyEffectsToPixels(pixels, w, h, effects)
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            out.setPixels(finalPixels, 0, w, 0, 0, w, h)
            return out
        } finally {
            if (ownedCopy) argbBitmap.recycle()
        }
    }

    fun renderDropShadowBitmap(
        source: Bitmap,
        shadow: DropShadowStyle,
        scaleFactor: Float = 1f
    ): BitmapShadowResult {
        val (argbBitmap, ownedCopy) = ensureSoftwareArgb(source)
        try {
            val w = argbBitmap.width
            val h = argbBitmap.height
            val pixels = IntArray(w * h)
            argbBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            val rendered = renderDropShadowPixels(pixels, w, h, shadow, scaleFactor)
            val out = Bitmap.createBitmap(
                max(1, rendered.width),
                max(1, rendered.height),
                Bitmap.Config.ARGB_8888
            )
            if (rendered.width > 0 && rendered.height > 0) {
                out.setPixels(rendered.pixels, 0, rendered.width, 0, 0, rendered.width, rendered.height)
            }
            return BitmapShadowResult(
                bitmap = out,
                offsetX = rendered.offsetX,
                offsetY = rendered.offsetY,
                padPx = rendered.padPx
            )
        } finally {
            if (ownedCopy) argbBitmap.recycle()
        }
    }

    fun computeAutoEnhanceBitmap(bitmap: Bitmap): ColorAdjustState {
        val (argbBitmap, ownedCopy) = ensureSoftwareArgb(bitmap)
        try {
            val w = argbBitmap.width
            val h = argbBitmap.height
            val pixels = IntArray(w * h)
            argbBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            return computeAutoEnhance(pixels, w, h)
        } finally {
            if (ownedCopy) argbBitmap.recycle()
        }
    }

    private fun ensureSoftwareArgb(source: Bitmap): Pair<Bitmap, Boolean> {
        return if (source.config == Bitmap.Config.ARGB_8888) {
            source to false
        } else {
            source.copy(Bitmap.Config.ARGB_8888, false) to true
        }
    }

    // -------------------------------------------------------------------------
    // Category 1: BLUR
    // -------------------------------------------------------------------------

    private suspend fun applyGaussianBlur(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val maxSigma = (max(width, height) * 0.045f).coerceAtLeast(3f)
        val sigma = (primary * primary * 0.65f + primary * 0.35f) * maxSigma
        return gaussianBlurArgb(src, width, height, sigma)
    }

    private suspend fun applyBoxBlur(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val maxRadius = (max(width, height) * 0.055f).roundToInt().coerceAtLeast(3)
        val radius = (primary * maxRadius).roundToInt().coerceAtLeast(1)
        val tmp = IntArray(width * height)
        val dst = IntArray(width * height)
        boxBlurArgbPass(src, tmp, dst, width, height, radius)
        return dst
    }

    private suspend fun applyMotionBlur(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float,
        secondary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val maxDist = (max(width, height) * 0.08f).coerceAtLeast(4f)
        val distance = primary * maxDist
        val angleRad = secondary * 2.0 * PI
        val dirX = cos(angleRad).toFloat()
        val dirY = sin(angleRad).toFloat()
        val samples = (distance * 1.5f).roundToInt().coerceIn(5, 33)
        val step = distance / (samples - 1)
        val half = distance * 0.5f

        val offsetsX = FloatArray(samples) { i -> (i * step - half) * dirX }
        val offsetsY = FloatArray(samples) { i -> (i * step - half) * dirY }
        val invSamples = 1f / samples
        val dst = IntArray(width * height)

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                for (x in 0 until width) {
                    var sumA = 0f
                    var sumR = 0f
                    var sumG = 0f
                    var sumB = 0f
                    for (k in 0 until samples) {
                        val c = sampleBilinear(src, width, height, x + offsetsX[k], y + offsetsY[k])
                        sumA += (c ushr 24) and 0xFF
                        sumR += (c ushr 16) and 0xFF
                        sumG += (c ushr 8) and 0xFF
                        sumB += c and 0xFF
                    }
                    dst[rowOff + x] = packArgb(
                        clampByte(sumA * invSamples),
                        clampByte(sumR * invSamples),
                        clampByte(sumG * invSamples),
                        clampByte(sumB * invSamples)
                    )
                }
            }
        }
        return dst
    }

    private suspend fun applyRadialBlur(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float,
        spinMode: Boolean
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val cx = (width - 1) * 0.5f
        val cy = (height - 1) * 0.5f
        val samples = (7 + (primary * 17f).roundToInt()).coerceIn(7, 25)
        val invSamples = 1f / samples
        val dst = IntArray(width * height)

        if (spinMode) {
            val maxAngle = primary * 0.36f
            val cosTable = FloatArray(samples)
            val sinTable = FloatArray(samples)
            for (k in 0 until samples) {
                val t = (k.toFloat() / (samples - 1)) * 2f - 1f
                val a = (t * maxAngle).toDouble()
                cosTable[k] = cos(a).toFloat()
                sinTable[k] = sin(a).toFloat()
            }
            parallelForRows(height) { startY, endY ->
                for (y in startY until endY) {
                    val rowOff = y * width
                    val vy = y - cy
                    for (x in 0 until width) {
                        val vx = x - cx
                        var sumA = 0f
                        var sumR = 0f
                        var sumG = 0f
                        var sumB = 0f
                        for (k in 0 until samples) {
                            val sx = cx + vx * cosTable[k] - vy * sinTable[k]
                            val sy = cy + vx * sinTable[k] + vy * cosTable[k]
                            val c = sampleBilinear(src, width, height, sx, sy)
                            sumA += (c ushr 24) and 0xFF
                            sumR += (c ushr 16) and 0xFF
                            sumG += (c ushr 8) and 0xFF
                            sumB += c and 0xFF
                        }
                        dst[rowOff + x] = packArgb(
                            clampByte(sumA * invSamples),
                            clampByte(sumR * invSamples),
                            clampByte(sumG * invSamples),
                            clampByte(sumB * invSamples)
                        )
                    }
                }
            }
        } else {
            val strength = primary * 0.28f
            val scaleTable = FloatArray(samples) { k ->
                1f - (k.toFloat() / (samples - 1)) * strength
            }
            parallelForRows(height) { startY, endY ->
                for (y in startY until endY) {
                    val rowOff = y * width
                    val vy = y - cy
                    for (x in 0 until width) {
                        val vx = x - cx
                        var sumA = 0f
                        var sumR = 0f
                        var sumG = 0f
                        var sumB = 0f
                        for (k in 0 until samples) {
                            val sc = scaleTable[k]
                            val c = sampleBilinear(src, width, height, cx + vx * sc, cy + vy * sc)
                            sumA += (c ushr 24) and 0xFF
                            sumR += (c ushr 16) and 0xFF
                            sumG += (c ushr 8) and 0xFF
                            sumB += c and 0xFF
                        }
                        dst[rowOff + x] = packArgb(
                            clampByte(sumA * invSamples),
                            clampByte(sumR * invSamples),
                            clampByte(sumG * invSamples),
                            clampByte(sumB * invSamples)
                        )
                    }
                }
            }
        }
        return dst
    }

    private suspend fun applyTiltShiftBlur(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float,
        focusCenterY: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val sigma = (primary * max(width, height) * 0.036f).coerceAtLeast(1.5f)
        val blurred = gaussianBlurArgb(src, width, height, sigma)
        val dst = IntArray(width * height)
        val invH = 1f / max(1, height - 1).toFloat()
        val focusHalf = 0.14f
        val feather = 0.22f

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                val ny = y * invH
                val blend = smoothstep(focusHalf, focusHalf + feather, abs(ny - focusCenterY))
                if (blend <= 1e-4f) {
                    System.arraycopy(src, rowOff, dst, rowOff, width)
                } else if (blend >= 1f - 1e-4f) {
                    System.arraycopy(blurred, rowOff, dst, rowOff, width)
                } else {
                    val invBlend = 1f - blend
                    for (x in 0 until width) {
                        val idx = rowOff + x
                        dst[idx] = lerpArgb(src[idx], blurred[idx], invBlend, blend)
                    }
                }
            }
        }
        return dst
    }

    // -------------------------------------------------------------------------
    // Category 2: DISTORT
    // -------------------------------------------------------------------------

    private suspend fun applyTwirl(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float,
        secondary: Float
    ): IntArray {
        val signed = (primary - 0.5f) * 2f
        if (abs(signed) < 0.002f) return src.copyOf()
        val cx = (width - 1) * 0.5f
        val cy = (height - 1) * 0.5f
        val radiusFrac = 0.15f + secondary * 0.85f
        val maxR = min(width, height) * 0.5f * radiusFrac
        if (maxR < 1f) return src.copyOf()
        val maxR2 = maxR * maxR
        val invMaxR = 1f / maxR
        val maxAngle = signed * (2.5 * PI).toFloat()
        val dst = IntArray(width * height)

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                val dy = y - cy
                val dy2 = dy * dy
                for (x in 0 until width) {
                    val dx = x - cx
                    val dist2 = dx * dx + dy2
                    if (dist2 < maxR2 && dist2 > 0f) {
                        val dist = sqrt(dist2)
                        val falloff = 1f - dist * invMaxR
                        val angle = (falloff * falloff * maxAngle).toDouble()
                        val ca = cos(angle).toFloat()
                        val sa = sin(angle).toFloat()
                        val sx = cx + dx * ca - dy * sa
                        val sy = cy + dx * sa + dy * ca
                        dst[rowOff + x] = sampleBilinear(src, width, height, sx, sy)
                    } else {
                        dst[rowOff + x] = src[rowOff + x]
                    }
                }
            }
        }
        return dst
    }

    private suspend fun applySpherize(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float
    ): IntArray {
        val amount = (primary - 0.5f) * 2f
        if (abs(amount) < 0.002f) return src.copyOf()
        val cx = (width - 1) * 0.5f
        val cy = (height - 1) * 0.5f
        val rx = max(1f, width * 0.5f)
        val ry = max(1f, height * 0.5f)
        val invRx = 1f / rx
        val invRy = 1f / ry
        val exponent = if (amount > 0f) {
            1f + amount * 1.15f
        } else {
            1f / (1f + (-amount) * 1.15f)
        }
        val dst = IntArray(width * height)

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                val ny = (y - cy) * invRy
                val ny2 = ny * ny
                for (x in 0 until width) {
                    val nx = (x - cx) * invRx
                    val r2 = nx * nx + ny2
                    if (r2 > 0f && r2 < 1f) {
                        val r = sqrt(r2)
                        val rMapped = r.pow(exponent)
                        val scale = rMapped / r
                        val sx = cx + nx * scale * rx
                        val sy = cy + ny * scale * ry
                        dst[rowOff + x] = sampleBilinear(src, width, height, sx, sy)
                    } else {
                        dst[rowOff + x] = src[rowOff + x]
                    }
                }
            }
        }
        return dst
    }

    private suspend fun applyWaveRipple(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float,
        secondary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val dim = min(width, height).coerceAtLeast(1).toFloat()
        val amplitude = primary * dim * 0.045f
        val wavelength = (dim * (0.04f + secondary * 0.24f)).coerceAtLeast(4f)
        val freq = (2.0 * PI / wavelength).toFloat()
        val dst = IntArray(width * height)

        val sinY = FloatArray(height) { y -> amplitude * sin((y * freq).toDouble()).toFloat() }
        val cosX = FloatArray(width) { x -> amplitude * cos((x * freq).toDouble()).toFloat() }

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                val dx = sinY[y]
                for (x in 0 until width) {
                    val sx = x + dx
                    val sy = y + cosX[x]
                    dst[rowOff + x] = sampleBilinear(src, width, height, sx, sy)
                }
            }
        }
        return dst
    }

    // -------------------------------------------------------------------------
    // Category 3: NOISE
    // -------------------------------------------------------------------------

    private suspend fun applyAddNoise(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float,
        monochrome: Boolean
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val strength = primary * 90f
        val dst = IntArray(width * height)

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                for (x in 0 until width) {
                    val idx = rowOff + x
                    val argb = src[idx]
                    val a = argb ushr 24
                    val r = (argb ushr 16) and 0xFF
                    val g = (argb ushr 8) and 0xFF
                    val b = argb and 0xFF
                    if (monochrome) {
                        val n = triangularNoise(x, y, 0x243F6A88) * strength
                        dst[idx] = packArgb(
                            a,
                            clampByte(r + n),
                            clampByte(g + n),
                            clampByte(b + n)
                        )
                    } else {
                        val nr = triangularNoise(x, y, 0x243F6A88) * strength
                        val ng = triangularNoise(x, y, 0x5B2E9D17) * strength
                        val nb = triangularNoise(x, y, 0x7C4A1F63) * strength
                        dst[idx] = packArgb(
                            a,
                            clampByte(r + nr),
                            clampByte(g + ng),
                            clampByte(b + nb)
                        )
                    }
                }
            }
        }
        return dst
    }

    private suspend fun applyMedianDenoise(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val medianBuf = IntArray(width * height)

        parallelForRows(height) { startY, endY ->
            val rWin = IntArray(9)
            val gWin = IntArray(9)
            val bWin = IntArray(9)
            for (y in startY until endY) {
                val ym1 = max(0, y - 1) * width
                val y0 = y * width
                val yp1 = min(height - 1, y + 1) * width
                for (x in 0 until width) {
                    val xm1 = max(0, x - 1)
                    val xp1 = min(width - 1, x + 1)
                    val p0 = src[ym1 + xm1]
                    val p1 = src[ym1 + x]
                    val p2 = src[ym1 + xp1]
                    val p3 = src[y0 + xm1]
                    val p4 = src[y0 + x]
                    val p5 = src[y0 + xp1]
                    val p6 = src[yp1 + xm1]
                    val p7 = src[yp1 + x]
                    val p8 = src[yp1 + xp1]

                    rWin[0] = (p0 ushr 16) and 0xFF; rWin[1] = (p1 ushr 16) and 0xFF; rWin[2] = (p2 ushr 16) and 0xFF
                    rWin[3] = (p3 ushr 16) and 0xFF; rWin[4] = (p4 ushr 16) and 0xFF; rWin[5] = (p5 ushr 16) and 0xFF
                    rWin[6] = (p6 ushr 16) and 0xFF; rWin[7] = (p7 ushr 16) and 0xFF; rWin[8] = (p8 ushr 16) and 0xFF

                    gWin[0] = (p0 ushr 8) and 0xFF; gWin[1] = (p1 ushr 8) and 0xFF; gWin[2] = (p2 ushr 8) and 0xFF
                    gWin[3] = (p3 ushr 8) and 0xFF; gWin[4] = (p4 ushr 8) and 0xFF; gWin[5] = (p5 ushr 8) and 0xFF
                    gWin[6] = (p6 ushr 8) and 0xFF; gWin[7] = (p7 ushr 8) and 0xFF; gWin[8] = (p8 ushr 8) and 0xFF

                    bWin[0] = p0 and 0xFF; bWin[1] = p1 and 0xFF; bWin[2] = p2 and 0xFF
                    bWin[3] = p3 and 0xFF; bWin[4] = p4 and 0xFF; bWin[5] = p5 and 0xFF
                    bWin[6] = p6 and 0xFF; bWin[7] = p7 and 0xFF; bWin[8] = p8 and 0xFF

                    val a = p4 ushr 24
                    medianBuf[y0 + x] = packArgb(a, median9(rWin), median9(gWin), median9(bWin))
                }
            }
        }

        if (primary <= 0.35f) {
            val blend = (primary / 0.35f).coerceIn(0f, 1f)
            if (blend >= 0.999f) return medianBuf
            val invBlend = 1f - blend
            parallelForRows(height) { startY, endY ->
                for (y in startY until endY) {
                    val rowOff = y * width
                    for (x in 0 until width) {
                        val idx = rowOff + x
                        medianBuf[idx] = lerpArgb(src[idx], medianBuf[idx], invBlend, blend)
                    }
                }
            }
            return medianBuf
        }

        val extra = ((primary - 0.35f) / 0.65f).coerceIn(0f, 1f)
        val radius = (1 + (extra * 4f).roundToInt()).coerceIn(1, 5)
        val rangeSigma = 18f + extra * 52f
        val invTwoSigmaR2 = 1f / (2f * rangeSigma * rangeSigma)
        val invTwoSigmaS2 = 1f / (2f * radius * radius)
        val spatialWeights = FloatArray(radius + 1) { d ->
            exp(-(d * d) * invTwoSigmaS2)
        }

        val horiz = IntArray(width * height)
        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                for (x in 0 until width) {
                    val center = medianBuf[rowOff + x]
                    val ca = center ushr 24
                    val cr = (center ushr 16) and 0xFF
                    val cg = (center ushr 8) and 0xFF
                    val cb = center and 0xFF
                    val cLuma = 0.299f * cr + 0.587f * cg + 0.114f * cb

                    var wSum = 1f
                    var sumR = cr.toFloat()
                    var sumG = cg.toFloat()
                    var sumB = cb.toFloat()
                    for (d in 1..radius) {
                        val sw = spatialWeights[d]
                        val lx = max(0, x - d)
                        val rx = min(width - 1, x + d)
                        val lp = medianBuf[rowOff + lx]
                        val lr = (lp ushr 16) and 0xFF
                        val lg = (lp ushr 8) and 0xFF
                        val lb = lp and 0xFF
                        val ld = (0.299f * lr + 0.587f * lg + 0.114f * lb) - cLuma
                        val lw = sw * exp(-(ld * ld) * invTwoSigmaR2)
                        sumR += lr * lw
                        sumG += lg * lw
                        sumB += lb * lw
                        wSum += lw

                        val rp = medianBuf[rowOff + rx]
                        val rr = (rp ushr 16) and 0xFF
                        val rg = (rp ushr 8) and 0xFF
                        val rb = rp and 0xFF
                        val rd = (0.299f * rr + 0.587f * rg + 0.114f * rb) - cLuma
                        val rw = sw * exp(-(rd * rd) * invTwoSigmaR2)
                        sumR += rr * rw
                        sumG += rg * rw
                        sumB += rb * rw
                        wSum += rw
                    }
                    val invW = 1f / wSum
                    horiz[rowOff + x] = packArgb(ca, clampByte(sumR * invW), clampByte(sumG * invW), clampByte(sumB * invW))
                }
            }
        }

        val dst = IntArray(width * height)
        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                for (x in 0 until width) {
                    val center = horiz[rowOff + x]
                    val ca = center ushr 24
                    val cr = (center ushr 16) and 0xFF
                    val cg = (center ushr 8) and 0xFF
                    val cb = center and 0xFF
                    val cLuma = 0.299f * cr + 0.587f * cg + 0.114f * cb

                    var wSum = 1f
                    var sumR = cr.toFloat()
                    var sumG = cg.toFloat()
                    var sumB = cb.toFloat()
                    for (d in 1..radius) {
                        val sw = spatialWeights[d]
                        val uy = max(0, y - d) * width + x
                        val dy = min(height - 1, y + d) * width + x

                        val up = horiz[uy]
                        val ur = (up ushr 16) and 0xFF
                        val ug = (up ushr 8) and 0xFF
                        val ub = up and 0xFF
                        val ud = (0.299f * ur + 0.587f * ug + 0.114f * ub) - cLuma
                        val uw = sw * exp(-(ud * ud) * invTwoSigmaR2)
                        sumR += ur * uw
                        sumG += ug * uw
                        sumB += ub * uw
                        wSum += uw

                        val dp = horiz[dy]
                        val dr = (dp ushr 16) and 0xFF
                        val dg = (dp ushr 8) and 0xFF
                        val db = dp and 0xFF
                        val dd = (0.299f * dr + 0.587f * dg + 0.114f * db) - cLuma
                        val dw = sw * exp(-(dd * dd) * invTwoSigmaR2)
                        sumR += dr * dw
                        sumG += dg * dw
                        sumB += db * dw
                        wSum += dw
                    }
                    val invW = 1f / wSum
                    dst[rowOff + x] = packArgb(ca, clampByte(sumR * invW), clampByte(sumG * invW), clampByte(sumB * invW))
                }
            }
        }
        return dst
    }

    // -------------------------------------------------------------------------
    // Category 4: PIXELATE
    // -------------------------------------------------------------------------

    private suspend fun applyMosaic(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val dim = min(width, height).coerceAtLeast(1)
        val maxBlock = (dim * 0.14f).roundToInt().coerceAtLeast(4)
        val blockSize = (2 + (primary * (maxBlock - 2)).roundToInt()).coerceAtLeast(2)
        val dst = IntArray(width * height)
        val blockRows = (height + blockSize - 1) / blockSize

        parallelForRange(blockRows, minItemsForParallel = 16) { startBR, endBR ->
            for (br in startBR until endBR) {
                val y0 = br * blockSize
                val y1 = min(height, y0 + blockSize)
                var x0 = 0
                while (x0 < width) {
                    val x1 = min(width, x0 + blockSize)
                    var sumA = 0L
                    var sumR = 0L
                    var sumG = 0L
                    var sumB = 0L
                    val count = ((y1 - y0) * (x1 - x0)).toLong()
                    for (y in y0 until y1) {
                        val rowOff = y * width
                        for (x in x0 until x1) {
                            val c = src[rowOff + x]
                            sumA += (c ushr 24) and 0xFF
                            sumR += (c ushr 16) and 0xFF
                            sumG += (c ushr 8) and 0xFF
                            sumB += c and 0xFF
                        }
                    }
                    val half = count ushr 1
                    val avg = packArgb(
                        ((sumA + half) / count).toInt(),
                        ((sumR + half) / count).toInt(),
                        ((sumG + half) / count).toInt(),
                        ((sumB + half) / count).toInt()
                    )
                    for (y in y0 until y1) {
                        val rowOff = y * width
                        for (x in x0 until x1) {
                            dst[rowOff + x] = avg
                        }
                    }
                    x0 = x1
                }
            }
        }
        return dst
    }

    private suspend fun applyHalftone(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val dim = min(width, height).coerceAtLeast(1)
        val cellSize = (4 + (primary * (dim * 0.055f).coerceAtLeast(5f)).roundToInt()).coerceAtLeast(4)
        val dst = IntArray(width * height)
        val cellRows = (height + cellSize - 1) / cellSize
        val bgR = 248f
        val bgG = 245f
        val bgB = 240f

        parallelForRange(cellRows, minItemsForParallel = 16) { startCR, endCR ->
            for (cr in startCR until endCR) {
                val y0 = cr * cellSize
                val y1 = min(height, y0 + cellSize)
                val cy = y0 + (y1 - y0 - 1) * 0.5f
                var x0 = 0
                while (x0 < width) {
                    val x1 = min(width, x0 + cellSize)
                    val cx = x0 + (x1 - x0 - 1) * 0.5f
                    var sumA = 0L
                    var sumR = 0L
                    var sumG = 0L
                    var sumB = 0L
                    val count = ((y1 - y0) * (x1 - x0)).toFloat()
                    for (y in y0 until y1) {
                        val rowOff = y * width
                        for (x in x0 until x1) {
                            val c = src[rowOff + x]
                            sumA += (c ushr 24) and 0xFF
                            sumR += (c ushr 16) and 0xFF
                            sumG += (c ushr 8) and 0xFF
                            sumB += c and 0xFF
                        }
                    }
                    val avgA = (sumA / count).roundToInt().coerceIn(0, 255)
                    val avgR = sumR / count
                    val avgG = sumG / count
                    val avgB = sumB / count
                    val luma = (0.299f * avgR + 0.587f * avgG + 0.114f * avgB) / 255f
                    val darkness = (1f - luma).coerceIn(0f, 1f)
                    val dotRadius = sqrt(darkness) * (cellSize * 0.52f)
                    val inkR = avgR * 0.68f
                    val inkG = avgG * 0.68f
                    val inkB = avgB * 0.68f

                    for (y in y0 until y1) {
                        val rowOff = y * width
                        val dy = y - cy
                        val dy2 = dy * dy
                        for (x in x0 until x1) {
                            val dx = x - cx
                            val dist = sqrt(dx * dx + dy2)
                            val cov = (dotRadius - dist + 0.5f).coerceIn(0f, 1f)
                            val invCov = 1f - cov
                            dst[rowOff + x] = packArgb(
                                avgA,
                                clampByte(bgR * invCov + inkR * cov),
                                clampByte(bgG * invCov + inkG * cov),
                                clampByte(bgB * invCov + inkB * cov)
                            )
                        }
                    }
                    x0 = x1
                }
            }
        }
        return dst
    }

    private suspend fun applyCrystallize(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val dim = min(width, height).coerceAtLeast(1)
        val cellSize = (4 + (primary * (dim * 0.08f).coerceAtLeast(6f)).roundToInt()).coerceAtLeast(4)
        val cols = (width + cellSize - 1) / cellSize
        val rows = (height + cellSize - 1) / cellSize
        val totalCells = cols * rows

        val seedX = FloatArray(totalCells)
        val seedY = FloatArray(totalCells)
        for (gy in 0 until rows) {
            val rowBase = gy * cols
            for (gx in 0 until cols) {
                val idx = rowBase + gx
                val h1 = hash2D(gx, gy, 0x1A2B3C4D)
                val h2 = hash2D(gx, gy, 0x5E6F7A8B)
                val jx = 0.15f + ((h1 ushr 8) and 0xFFFFFF) * (0.70f / 16777215f)
                val jy = 0.15f + ((h2 ushr 8) and 0xFFFFFF) * (0.70f / 16777215f)
                seedX[idx] = (gx + jx) * cellSize
                seedY[idx] = (gy + jy) * cellSize
            }
        }

        val owner = IntArray(width * height)
        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                val gy = (y / cellSize).coerceIn(0, rows - 1)
                val gyMin = max(0, gy - 1)
                val gyMax = min(rows - 1, gy + 1)
                for (x in 0 until width) {
                    val gx = (x / cellSize).coerceIn(0, cols - 1)
                    val gxMin = max(0, gx - 1)
                    val gxMax = min(cols - 1, gx + 1)
                    var bestCell = gy * cols + gx
                    var bestDist2 = Float.MAX_VALUE
                    val fx = x.toFloat()
                    val fy = y.toFloat()
                    for (ny in gyMin..gyMax) {
                        val nRowBase = ny * cols
                        for (nx in gxMin..gxMax) {
                            val cIdx = nRowBase + nx
                            val dx = fx - seedX[cIdx]
                            val dy = fy - seedY[cIdx]
                            val d2 = dx * dx + dy * dy
                            if (d2 < bestDist2) {
                                bestDist2 = d2
                                bestCell = cIdx
                            }
                        }
                    }
                    owner[rowOff + x] = bestCell
                }
            }
        }

        val sumA = LongArray(totalCells)
        val sumR = LongArray(totalCells)
        val sumG = LongArray(totalCells)
        val sumB = LongArray(totalCells)
        val counts = IntArray(totalCells)

        for (i in 0 until width * height) {
            val cIdx = owner[i]
            val argb = src[i]
            sumA[cIdx] += (argb ushr 24) and 0xFF
            sumR[cIdx] += (argb ushr 16) and 0xFF
            sumG[cIdx] += (argb ushr 8) and 0xFF
            sumB[cIdx] += argb and 0xFF
            counts[cIdx]++
        }

        val cellColor = IntArray(totalCells)
        for (c in 0 until totalCells) {
            val cnt = counts[c].toLong()
            if (cnt > 0L) {
                val half = cnt ushr 1
                cellColor[c] = packArgb(
                    ((sumA[c] + half) / cnt).toInt(),
                    ((sumR[c] + half) / cnt).toInt(),
                    ((sumG[c] + half) / cnt).toInt(),
                    ((sumB[c] + half) / cnt).toInt()
                )
            }
        }

        val dst = IntArray(width * height)
        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                for (x in 0 until width) {
                    val idx = rowOff + x
                    dst[idx] = cellColor[owner[idx]]
                }
            }
        }
        return dst
    }

    // -------------------------------------------------------------------------
    // Category 5: SHARPEN
    // -------------------------------------------------------------------------

    private suspend fun applyUnsharpMask(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float,
        secondary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val maxSigma = (max(width, height) * 0.012f).coerceAtLeast(1.8f)
        val sigma = 0.6f + secondary * maxSigma
        val blurred = gaussianBlurArgb(src, width, height, sigma)
        val amount = primary * 2.6f
        val dst = IntArray(width * height)

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                for (x in 0 until width) {
                    val idx = rowOff + x
                    val orig = src[idx]
                    val blur = blurred[idx]
                    val a = orig ushr 24
                    val rO = (orig ushr 16) and 0xFF
                    val gO = (orig ushr 8) and 0xFF
                    val bO = orig and 0xFF
                    val rB = (blur ushr 16) and 0xFF
                    val gB = (blur ushr 8) and 0xFF
                    val bB = blur and 0xFF
                    dst[idx] = packArgb(
                        a,
                        clampByte(rO + amount * (rO - rB)),
                        clampByte(gO + amount * (gO - gB)),
                        clampByte(bO + amount * (bO - bB))
                    )
                }
            }
        }
        return dst
    }

    private suspend fun applyClarity(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val sigma = (max(width, height) * 0.035f).coerceAtLeast(3f)
        val blurred = gaussianBlurArgb(src, width, height, sigma)
        val strength = primary * 1.35f
        val dst = IntArray(width * height)

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                for (x in 0 until width) {
                    val idx = rowOff + x
                    val orig = src[idx]
                    val blur = blurred[idx]
                    val a = orig ushr 24
                    val rO = (orig ushr 16) and 0xFF
                    val gO = (orig ushr 8) and 0xFF
                    val bO = orig and 0xFF
                    val rB = (blur ushr 16) and 0xFF
                    val gB = (blur ushr 8) and 0xFF
                    val bB = blur and 0xFF
                    val luma = (0.299f * rO + 0.587f * gO + 0.114f * bO) / 255f
                    val midWeight = 0.35f + 0.65f * (4f * luma * (1f - luma))
                    val gain = strength * midWeight
                    dst[idx] = packArgb(
                        a,
                        clampByte(rO + (rO - rB) * gain),
                        clampByte(gO + (gO - gB) * gain),
                        clampByte(bO + (bO - bB) * gain)
                    )
                }
            }
        }
        return dst
    }

    // -------------------------------------------------------------------------
    // Category 6: STYLIZE
    // -------------------------------------------------------------------------

    private suspend fun applyEmboss(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float,
        secondary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val angleRad = secondary * 2.0 * PI
        val step = (max(width, height) * 0.002f).coerceIn(1f, 3f)
        val dx = cos(angleRad).toFloat() * step
        val dy = sin(angleRad).toFloat() * step
        val gain = 1.0f + primary * 2.4f
        val dst = IntArray(width * height)

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                for (x in 0 until width) {
                    val idx = rowOff + x
                    val a = src[idx] ushr 24
                    val pPos = sampleBilinear(src, width, height, x + dx, y + dy)
                    val pNeg = sampleBilinear(src, width, height, x - dx, y - dy)
                    val lPos = argbLuma(pPos)
                    val lNeg = argbLuma(pNeg)
                    val v = clampByte(128f + (lPos - lNeg) * gain)
                    dst[idx] = packArgb(a, v, v, v)
                }
            }
        }
        return dst
    }

    private suspend fun applyFindEdges(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val gain = 0.35f + primary * 1.45f
        val dst = IntArray(width * height)

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val ym1 = max(0, y - 1) * width
                val y0 = y * width
                val yp1 = min(height - 1, y + 1) * width
                for (x in 0 until width) {
                    val xm1 = max(0, x - 1)
                    val xp1 = min(width - 1, x + 1)
                    val tl = argbLuma(src[ym1 + xm1])
                    val tc = argbLuma(src[ym1 + x])
                    val tr = argbLuma(src[ym1 + xp1])
                    val ml = argbLuma(src[y0 + xm1])
                    val mr = argbLuma(src[y0 + xp1])
                    val bl = argbLuma(src[yp1 + xm1])
                    val bc = argbLuma(src[yp1 + x])
                    val br = argbLuma(src[yp1 + xp1])

                    val gx = -tl - 2f * ml - bl + tr + 2f * mr + br
                    val gy = -tl - 2f * tc - tr + bl + 2f * bc + br
                    val mag = sqrt(gx * gx + gy * gy) * 0.25f * gain
                    val edge = clampByte(mag)
                    val a = src[y0 + x] ushr 24
                    dst[y0 + x] = packArgb(a, edge, edge, edge)
                }
            }
        }
        return dst
    }

    private suspend fun applyPosterize(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val levels = (14 - (primary * 12f).roundToInt()).coerceIn(2, 14)
        val step = 255f / (levels - 1)
        val lut = IntArray(256) { c ->
            (round(c / step) * step).roundToInt().coerceIn(0, 255)
        }
        val dst = IntArray(width * height)

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                for (x in 0 until width) {
                    val idx = rowOff + x
                    val argb = src[idx]
                    val a = argb ushr 24
                    val r = lut[(argb ushr 16) and 0xFF]
                    val g = lut[(argb ushr 8) and 0xFF]
                    val b = lut[argb and 0xFF]
                    dst[idx] = packArgb(a, r, g, b)
                }
            }
        }
        return dst
    }

    private suspend fun applyChromaticAberration(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val maxShift = (max(width, height) * 0.022f * primary).coerceAtLeast(primary * 3f)
        val cx = (width - 1) * 0.5f
        val cy = (height - 1) * 0.5f
        val invCx = 1f / max(1f, cx)
        val invCy = 1f / max(1f, cy)
        val dst = IntArray(width * height)

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                val ny = (y - cy) * invCy
                val syOffset = ny * 0.75f * maxShift
                for (x in 0 until width) {
                    val nx = (x - cx) * invCx
                    val sxOffset = (nx * 0.75f + 0.25f) * maxShift
                    val center = src[rowOff + x]
                    val a = center ushr 24
                    val g = (center ushr 8) and 0xFF
                    val rSample = sampleBilinear(src, width, height, x + sxOffset, y + syOffset)
                    val bSample = sampleBilinear(src, width, height, x - sxOffset, y - syOffset)
                    val r = (rSample ushr 16) and 0xFF
                    val b = bSample and 0xFF
                    dst[rowOff + x] = packArgb(a, r, g, b)
                }
            }
        }
        return dst
    }

    private suspend fun applyBloomGlow(
        src: IntArray,
        width: Int,
        height: Int,
        primary: Float,
        secondary: Float
    ): IntArray {
        if (primary <= PARAM_EPSILON) return src.copyOf()
        val threshold = 175f - primary * 35f
        val invSpan = 1f / max(1f, 255f - threshold)
        val bright = IntArray(width * height)

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                for (x in 0 until width) {
                    val idx = rowOff + x
                    val argb = src[idx]
                    val r = (argb ushr 16) and 0xFF
                    val g = (argb ushr 8) and 0xFF
                    val b = argb and 0xFF
                    val luma = 0.299f * r + 0.587f * g + 0.114f * b
                    val t = ((luma - threshold) * invSpan).coerceIn(0f, 1f)
                    val weight = t * t
                    bright[idx] = packArgb(
                        255,
                        clampByte(r * weight),
                        clampByte(g * weight),
                        clampByte(b * weight)
                    )
                }
            }
        }

        val sigma = (1.5f + secondary * max(width, height) * 0.035f).coerceAtLeast(1.5f)
        val glow = gaussianBlurArgb(bright, width, height, sigma)
        val gain = primary * 1.15f
        val dst = IntArray(width * height)

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                for (x in 0 until width) {
                    val idx = rowOff + x
                    val base = src[idx]
                    val gPix = glow[idx]
                    val a = base ushr 24
                    val br = ((base ushr 16) and 0xFF) / 255f
                    val bg = ((base ushr 8) and 0xFF) / 255f
                    val bb = (base and 0xFF) / 255f
                    val gr = (((gPix ushr 16) and 0xFF) / 255f * gain).coerceIn(0f, 1f)
                    val gg = (((gPix ushr 8) and 0xFF) / 255f * gain).coerceIn(0f, 1f)
                    val gb = ((gPix and 0xFF) / 255f * gain).coerceIn(0f, 1f)

                    val outR = (1f - (1f - br) * (1f - gr)) * 255f
                    val outG = (1f - (1f - bg) * (1f - gg)) * 255f
                    val outB = (1f - (1f - bb) * (1f - gb)) * 255f
                    dst[idx] = packArgb(a, clampByte(outR), clampByte(outG), clampByte(outB))
                }
            }
        }
        return dst
    }

    // -------------------------------------------------------------------------
    // Core O(W*H) separable blur & dilation primitives
    // -------------------------------------------------------------------------

    private suspend fun gaussianBlurArgb(
        src: IntArray,
        width: Int,
        height: Int,
        sigma: Float
    ): IntArray {
        val radii = boxesForGaussRadii(sigma, passes = 3)
        if (radii.all { it <= 0 }) return src.copyOf()
        var current = src
        val tmp = IntArray(width * height)
        var dst: IntArray? = null

        for (r in radii) {
            if (r <= 0) continue
            val target = dst ?: IntArray(width * height)
            boxBlurArgbPass(current, tmp, target, width, height, r)
            dst = if (current === src) null else current
            current = target
        }
        return current
    }

    /**
     * Exact O(W*H) separable sliding-window box blur with clamped edge replication.
     */
    private suspend fun boxBlurArgbPass(
        src: IntArray,
        tmp: IntArray,
        dst: IntArray,
        width: Int,
        height: Int,
        radius: Int
    ) {
        val win = radius * 2 + 1
        val half = win ushr 1
        val maxX = width - 1
        val maxY = height - 1

        parallelForRows(height) { startY, endY ->
            for (y in startY until endY) {
                val rowOff = y * width
                val first = src[rowOff]
                var sumA = ((first ushr 24) and 0xFF) * (radius + 1)
                var sumR = ((first ushr 16) and 0xFF) * (radius + 1)
                var sumG = ((first ushr 8) and 0xFF) * (radius + 1)
                var sumB = (first and 0xFF) * (radius + 1)
                for (dx in 1..radius) {
                    val c = src[rowOff + min(maxX, dx)]
                    sumA += (c ushr 24) and 0xFF
                    sumR += (c ushr 16) and 0xFF
                    sumG += (c ushr 8) and 0xFF
                    sumB += c and 0xFF
                }
                for (x in 0 until width) {
                    tmp[rowOff + x] = packArgb(
                        (sumA + half) / win,
                        (sumR + half) / win,
                        (sumG + half) / win,
                        (sumB + half) / win
                    )
                    val addC = src[rowOff + min(maxX, x + radius + 1)]
                    val subC = src[rowOff + max(0, x - radius)]
                    sumA += ((addC ushr 24) and 0xFF) - ((subC ushr 24) and 0xFF)
                    sumR += ((addC ushr 16) and 0xFF) - ((subC ushr 16) and 0xFF)
                    sumG += ((addC ushr 8) and 0xFF) - ((subC ushr 8) and 0xFF)
                    sumB += (addC and 0xFF) - (subC and 0xFF)
                }
            }
        }

        // Row-major sequential vertical pass across disjoint column stripes for L1 cache locality.
        parallelForRange(width, minItemsForParallel = 64) { startX, endX ->
            val segW = endX - startX
            val sumA = IntArray(segW)
            val sumR = IntArray(segW)
            val sumG = IntArray(segW)
            val sumB = IntArray(segW)

            for (i in 0 until segW) {
                val c = tmp[startX + i]
                sumA[i] = ((c ushr 24) and 0xFF) * (radius + 1)
                sumR[i] = ((c ushr 16) and 0xFF) * (radius + 1)
                sumG[i] = ((c ushr 8) and 0xFF) * (radius + 1)
                sumB[i] = (c and 0xFF) * (radius + 1)
            }
            for (dy in 1..radius) {
                val rowOff = min(maxY, dy) * width + startX
                for (i in 0 until segW) {
                    val c = tmp[rowOff + i]
                    sumA[i] += (c ushr 24) and 0xFF
                    sumR[i] += (c ushr 16) and 0xFF
                    sumG[i] += (c ushr 8) and 0xFF
                    sumB[i] += c and 0xFF
                }
            }
            for (y in 0 until height) {
                val dstOff = y * width + startX
                val addOff = min(maxY, y + radius + 1) * width + startX
                val subOff = max(0, y - radius) * width + startX
                for (i in 0 until segW) {
                    dst[dstOff + i] = packArgb(
                        (sumA[i] + half) / win,
                        (sumR[i] + half) / win,
                        (sumG[i] + half) / win,
                        (sumB[i] + half) / win
                    )
                    val addC = tmp[addOff + i]
                    val subC = tmp[subOff + i]
                    sumA[i] += ((addC ushr 24) and 0xFF) - ((subC ushr 24) and 0xFF)
                    sumR[i] += ((addC ushr 16) and 0xFF) - ((subC ushr 16) and 0xFF)
                    sumG[i] += ((addC ushr 8) and 0xFF) - ((subC ushr 8) and 0xFF)
                    sumB[i] += (addC and 0xFF) - (subC and 0xFF)
                }
            }
        }
    }

    /**
     * Exact O(W*H) separable 1D monotonic-deque max-filter dilation on an alpha buffer.
     * Writes final dilated result back into [alpha].
     */
    private fun dilateAlphaSeparable(
        alpha: IntArray,
        scratch: IntArray,
        width: Int,
        height: Int,
        radius: Int
    ) {
        val deque = IntArray(max(width, height))

        // Horizontal pass: alpha -> scratch
        for (y in 0 until height) {
            val rowOff = y * width
            var head = 0
            var tail = 0
            val preloadEnd = min(width - 1, radius)
            for (k in 0..preloadEnd) {
                val v = alpha[rowOff + k]
                while (tail > head && alpha[rowOff + deque[tail - 1]] <= v) {
                    tail--
                }
                deque[tail++] = k
            }
            for (x in 0 until width) {
                if (head < tail && deque[head] < x - radius) {
                    head++
                }
                scratch[rowOff + x] = alpha[rowOff + deque[head]]
                val right = x + radius + 1
                if (right < width) {
                    val v = alpha[rowOff + right]
                    while (tail > head && alpha[rowOff + deque[tail - 1]] <= v) {
                        tail--
                    }
                    deque[tail++] = right
                }
            }
        }

        // Vertical pass: scratch -> alpha
        for (x in 0 until width) {
            var head = 0
            var tail = 0
            val preloadEnd = min(height - 1, radius)
            for (k in 0..preloadEnd) {
                val v = scratch[k * width + x]
                while (tail > head && scratch[deque[tail - 1] * width + x] <= v) {
                    tail--
                }
                deque[tail++] = k
            }
            for (y in 0 until height) {
                if (head < tail && deque[head] < y - radius) {
                    head++
                }
                alpha[y * width + x] = scratch[deque[head] * width + x]
                val bottom = y + radius + 1
                if (bottom < height) {
                    val v = scratch[bottom * width + x]
                    while (tail > head && scratch[deque[tail - 1] * width + x] <= v) {
                        tail--
                    }
                    deque[tail++] = bottom
                }
            }
        }
    }

    /**
     * Exact O(W*H) separable box blur on a single-channel alpha mask with zero outside bounds.
     * Writes final blurred result back into [alpha].
     */
    private fun boxBlurAlphaZeroBoundary(
        alpha: IntArray,
        scratch: IntArray,
        width: Int,
        height: Int,
        radius: Int
    ) {
        val win = radius * 2 + 1
        val half = win ushr 1

        // Horizontal pass: alpha -> scratch
        for (y in 0 until height) {
            val rowOff = y * width
            var sum = 0
            val initEnd = min(width - 1, radius)
            for (dx in 0..initEnd) {
                sum += alpha[rowOff + dx]
            }
            for (x in 0 until width) {
                scratch[rowOff + x] = (sum + half) / win
                val addIdx = x + radius + 1
                if (addIdx < width) sum += alpha[rowOff + addIdx]
                val subIdx = x - radius
                if (subIdx >= 0) sum -= alpha[rowOff + subIdx]
            }
        }

        // Vertical pass: scratch -> alpha (row-major sums for cache locality)
        val colSum = IntArray(width)
        val initEndY = min(height - 1, radius)
        for (dy in 0..initEndY) {
            val rowOff = dy * width
            for (x in 0 until width) {
                colSum[x] += scratch[rowOff + x]
            }
        }
        for (y in 0 until height) {
            val dstOff = y * width
            for (x in 0 until width) {
                alpha[dstOff + x] = (colSum[x] + half) / win
            }
            val addY = y + radius + 1
            if (addY < height) {
                val addOff = addY * width
                for (x in 0 until width) {
                    colSum[x] += scratch[addOff + x]
                }
            }
            val subY = y - radius
            if (subY >= 0) {
                val subOff = subY * width
                for (x in 0 until width) {
                    colSum[x] -= scratch[subOff + x]
                }
            }
        }
    }

    /**
     * Kovesi's box-blur widths approximating a Gaussian of standard deviation [sigma].
     */
    private fun boxesForGaussRadii(sigma: Float, passes: Int): IntArray {
        if (sigma <= 0.05f || passes <= 0) return IntArray(passes)
        val s2 = sigma.toDouble() * sigma.toDouble()
        val wIdeal = sqrt((12.0 * s2 / passes) + 1.0)
        var wl = floor(wIdeal).toInt()
        if (wl % 2 == 0) wl--
        wl = wl.coerceAtLeast(1)
        val wu = wl + 2
        val mIdeal = (12.0 * s2 - passes * wl * wl - 4.0 * passes * wl - 3.0 * passes) /
            (-4.0 * wl - 4.0)
        val m = round(mIdeal).toInt().coerceIn(0, passes)
        val radii = IntArray(passes) { i ->
            ((if (i < m) wl else wu) - 1) / 2
        }
        if (radii.all { it == 0 } && sigma > 0.1f) {
            radii[0] = 1
        }
        return radii
    }

    // -------------------------------------------------------------------------
    // Parallel execution & math utilities
    // -------------------------------------------------------------------------

    private suspend inline fun parallelForRows(
        height: Int,
        minRowsForParallel: Int = 64,
        crossinline block: (startY: Int, endY: Int) -> Unit
    ) {
        parallelForRange(height, minRowsForParallel, block)
    }

    private suspend inline fun parallelForRange(
        count: Int,
        minItemsForParallel: Int = 64,
        crossinline block: (start: Int, end: Int) -> Unit
    ) {
        if (count <= 0) return
        val workers = Runtime.getRuntime().availableProcessors().coerceIn(1, MAX_WORKERS)
        if (workers <= 1 || count < minItemsForParallel) {
            block(0, count)
            return
        }
        coroutineScope {
            val chunk = (count + workers - 1) / workers
            val jobs = ArrayList<Deferred<Unit>>(workers)
            var index = 0
            while (index < count) {
                val start = index
                val end = min(count, index + chunk)
                jobs.add(async(Dispatchers.Default) { block(start, end) })
                index = end
            }
            jobs.awaitAll()
        }
    }

    private fun sampleBilinear(
        src: IntArray,
        width: Int,
        height: Int,
        fx: Float,
        fy: Float
    ): Int {
        val maxX = width - 1
        val maxY = height - 1
        val cx = fx.coerceIn(0f, maxX.toFloat())
        val cy = fy.coerceIn(0f, maxY.toFloat())
        val x0 = cx.toInt()
        val y0 = cy.toInt()
        val x1 = min(x0 + 1, maxX)
        val y1 = min(y0 + 1, maxY)
        val tx = cx - x0
        val ty = cy - y0
        val itx = 1f - tx
        val ity = 1f - ty

        val w00 = itx * ity
        val w10 = tx * ity
        val w01 = itx * ty
        val w11 = tx * ty

        val row0 = y0 * width
        val row1 = y1 * width
        val p00 = src[row0 + x0]
        val p10 = src[row0 + x1]
        val p01 = src[row1 + x0]
        val p11 = src[row1 + x1]

        val a = ((p00 ushr 24) and 0xFF) * w00 +
            ((p10 ushr 24) and 0xFF) * w10 +
            ((p01 ushr 24) and 0xFF) * w01 +
            ((p11 ushr 24) and 0xFF) * w11
        val r = ((p00 ushr 16) and 0xFF) * w00 +
            ((p10 ushr 16) and 0xFF) * w10 +
            ((p01 ushr 16) and 0xFF) * w01 +
            ((p11 ushr 16) and 0xFF) * w11
        val g = ((p00 ushr 8) and 0xFF) * w00 +
            ((p10 ushr 8) and 0xFF) * w10 +
            ((p01 ushr 8) and 0xFF) * w01 +
            ((p11 ushr 8) and 0xFF) * w11
        val b = (p00 and 0xFF) * w00 +
            (p10 and 0xFF) * w10 +
            (p01 and 0xFF) * w01 +
            (p11 and 0xFF) * w11

        return packArgb(clampByte(a), clampByte(r), clampByte(g), clampByte(b))
    }

    private fun lerpArgb(c0: Int, c1: Int, w0: Float, w1: Float): Int {
        val a = ((c0 ushr 24) and 0xFF) * w0 + ((c1 ushr 24) and 0xFF) * w1
        val r = ((c0 ushr 16) and 0xFF) * w0 + ((c1 ushr 16) and 0xFF) * w1
        val g = ((c0 ushr 8) and 0xFF) * w0 + ((c1 ushr 8) and 0xFF) * w1
        val b = (c0 and 0xFF) * w0 + (c1 and 0xFF) * w1
        return packArgb(clampByte(a), clampByte(r), clampByte(g), clampByte(b))
    }

    private fun argbLuma(argb: Int): Float {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    private fun median9(buf: IntArray): Int {
        for (i in 1 until 9) {
            val key = buf[i]
            var j = i - 1
            while (j >= 0 && buf[j] > key) {
                buf[j + 1] = buf[j]
                j--
            }
            buf[j + 1] = key
        }
        return buf[4]
    }

    private fun hash2D(x: Int, y: Int, seed: Int): Int {
        var h = x * 0x27D4EB2D xor y * 0x165667B1 xor seed
        h = (h xor (h ushr 15)) * 0x85EBCA6B.toInt()
        h = (h xor (h ushr 13)) * 0xC2B2AE35.toInt()
        return h xor (h ushr 16)
    }

    private fun triangularNoise(x: Int, y: Int, seed: Int): Float {
        val h1 = hash2D(x, y, seed)
        val h2 = hash2D(x, y, seed xor 0x6C8E9CF5)
        val u1 = ((h1 ushr 8) and 0xFFFFFF) / 16777215f
        val u2 = ((h2 ushr 8) and 0xFFFFFF) / 16777215f
        return u1 + u2 - 1f
    }

    private fun histogramPercentile(hist: IntArray, total: Int, fraction: Float): Int {
        val target = (total * fraction).roundToInt().coerceIn(0, total)
        var acc = 0
        for (i in hist.indices) {
            acc += hist[i]
            if (acc >= target) return i
        }
        return 255
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun roundTwoDecimals(value: Float): Float {
        return (value * 100f).roundToInt() / 100f
    }

    private fun clampByte(value: Float): Int {
        return when {
            value <= 0f || value.isNaN() -> 0
            value >= 255f -> 255
            else -> (value + 0.5f).toInt()
        }
    }

    private fun packArgb(a: Int, r: Int, g: Int, b: Int): Int {
        return ((a and 0xFF) shl 24) or
            ((r and 0xFF) shl 16) or
            ((g and 0xFF) shl 8) or
            (b and 0xFF)
    }
}
