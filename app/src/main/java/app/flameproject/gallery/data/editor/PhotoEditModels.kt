package app.flameproject.gallery.data.editor

import kotlin.math.abs

private const val STATE_EPSILON = 1e-4f

enum class CropAspectPreset(val ratio: Float?) {
    FREE(null),
    ORIGINAL(null),
    SQUARE(1f),
    R_4_3(4f / 3f),
    R_3_4(3f / 4f),
    R_16_9(16f / 9f),
    R_9_16(9f / 16f),
    R_3_2(3f / 2f)
}

data class CropTransformState(
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val rotationQuarterTurns: Int = 0,
    val straightenDeg: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val aspectPreset: CropAspectPreset = CropAspectPreset.FREE
) {
    val normalizedQuarterTurns: Int
        get() = ((rotationQuarterTurns % 4) + 4) % 4

    val totalRotationDeg: Float
        get() = normalizedQuarterTurns * 90f + straightenDeg

    val isDefault: Boolean
        get() = abs(cropLeft) < STATE_EPSILON &&
            abs(cropTop) < STATE_EPSILON &&
            abs(cropRight - 1f) < STATE_EPSILON &&
            abs(cropBottom - 1f) < STATE_EPSILON &&
            normalizedQuarterTurns == 0 &&
            abs(straightenDeg) < STATE_EPSILON &&
            !flipHorizontal &&
            !flipVertical
}

data class ColorAdjustState(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val vignette: Float = 0f
) {
    val isDefault: Boolean
        get() = abs(brightness) < STATE_EPSILON &&
            abs(contrast) < STATE_EPSILON &&
            abs(saturation) < STATE_EPSILON &&
            abs(warmth) < STATE_EPSILON &&
            abs(tint) < STATE_EPSILON &&
            abs(highlights) < STATE_EPSILON &&
            abs(shadows) < STATE_EPSILON &&
            abs(vignette) < STATE_EPSILON
}

enum class PhotoFilterPreset {
    ORIGINAL,
    VIVID,
    WARM_FILM,
    COOL_FUJI,
    SOFT_AIRY,
    VINTAGE,
    MONO_CONTRAST,
    NOIR_SILVER,
    TEAL_ORANGE,
    CYBER
}

enum class EffectCategory {
    BLUR,
    DISTORT,
    NOISE,
    PIXELATE,
    SHARPEN,
    STYLIZE
}

enum class EffectType(
    val category: EffectCategory,
    val defaultPrimary: Float,
    val defaultSecondary: Float = 0.5f,
    val hasSecondary: Boolean = false,
    val hasToggle: Boolean = false
) {
    GAUSSIAN_BLUR(EffectCategory.BLUR, 0.35f),
    BOX_BLUR(EffectCategory.BLUR, 0.35f),
    MOTION_BLUR(EffectCategory.BLUR, 0.4f, defaultSecondary = 0f, hasSecondary = true),
    RADIAL_BLUR(EffectCategory.BLUR, 0.35f, hasToggle = true),
    TILT_SHIFT_BLUR(EffectCategory.BLUR, 0.45f, defaultSecondary = 0.5f, hasSecondary = true),

    TWIRL(EffectCategory.DISTORT, 0.45f, defaultSecondary = 0.6f, hasSecondary = true),
    SPHERIZE(EffectCategory.DISTORT, 0.72f),
    WAVE_RIPPLE(EffectCategory.DISTORT, 0.35f, defaultSecondary = 0.4f, hasSecondary = true),

    ADD_NOISE(EffectCategory.NOISE, 0.3f, hasToggle = true),
    MEDIAN_DENOISE(EffectCategory.NOISE, 0.35f),

    MOSAIC(EffectCategory.PIXELATE, 0.3f),
    HALFTONE(EffectCategory.PIXELATE, 0.35f),
    CRYSTALLIZE(EffectCategory.PIXELATE, 0.35f),

    UNSHARP_MASK(EffectCategory.SHARPEN, 0.45f, defaultSecondary = 0.35f, hasSecondary = true),
    CLARITY(EffectCategory.SHARPEN, 0.4f),

    EMBOSS(EffectCategory.STYLIZE, 0.5f, defaultSecondary = 0.125f, hasSecondary = true),
    FIND_EDGES(EffectCategory.STYLIZE, 0.6f),
    POSTERIZE(EffectCategory.STYLIZE, 0.4f),
    CHROMATIC_ABERRATION(EffectCategory.STYLIZE, 0.35f),
    BLOOM_GLOW(EffectCategory.STYLIZE, 0.4f, defaultSecondary = 0.4f, hasSecondary = true)
}

data class EffectLayer(
    val id: Long,
    val type: EffectType,
    val enabled: Boolean = true,
    val primaryParam: Float = type.defaultPrimary,
    val secondaryParam: Float = type.defaultSecondary,
    val toggleParam: Boolean = false
)

/**
 * Photoshop-style drop shadow parameters.
 * [angleDeg] uses Global Light angle convention (135° = top-left light, casting shadow bottom-right).
 */
data class DropShadowStyle(
    val enabled: Boolean = false,
    val colorArgb: Int = 0xFF000000.toInt(),
    val opacity: Float = 0.65f,
    val angleDeg: Float = 135f,
    val distancePx: Float = 14f,
    val spreadPercent: Float = 0f,
    val sizePx: Float = 18f
)

enum class BrushMode {
    PEN,
    HIGHLIGHTER,
    MOSAIC_BRUSH,
    BLUR_BRUSH,
    ERASER
}

data class NormalizedPoint(
    val x: Float,
    val y: Float
)

data class BrushStroke(
    val id: Long,
    val mode: BrushMode,
    val colorArgb: Int,
    val strokeWidthNorm: Float,
    val blockSizeNorm: Float = 0.025f,
    val points: List<NormalizedPoint>
)

enum class TextBackgroundStyle {
    NONE,
    PILL,
    OUTLINE
}

enum class ShapeKind {
    ARROW,
    RECTANGLE,
    OVAL,
    LINE
}

sealed interface OverlayLayer {
    val id: Long
    val centerX: Float
    val centerY: Float
    val rotationDeg: Float
    val opacity: Float
    val shadow: DropShadowStyle
}

data class TextLayer(
    override val id: Long,
    val text: String,
    override val centerX: Float = 0.5f,
    override val centerY: Float = 0.5f,
    val scale: Float = 1f,
    override val rotationDeg: Float = 0f,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val backgroundStyle: TextBackgroundStyle = TextBackgroundStyle.PILL,
    val bold: Boolean = true,
    override val opacity: Float = 1f,
    override val shadow: DropShadowStyle = DropShadowStyle()
) : OverlayLayer

data class StickerLayer(
    override val id: Long,
    val sourceUriString: String,
    val isAnimatedGif: Boolean = false,
    val aspectRatio: Float = 1f,
    override val centerX: Float = 0.5f,
    override val centerY: Float = 0.5f,
    val scale: Float = 0.32f,
    override val rotationDeg: Float = 0f,
    val flipHorizontal: Boolean = false,
    override val opacity: Float = 1f,
    override val shadow: DropShadowStyle = DropShadowStyle()
) : OverlayLayer

data class ShapeLayer(
    override val id: Long,
    val kind: ShapeKind,
    override val centerX: Float = 0.5f,
    override val centerY: Float = 0.5f,
    val widthNorm: Float = 0.28f,
    val heightNorm: Float = 0.20f,
    override val rotationDeg: Float = 0f,
    val colorArgb: Int = 0xFFFF5252.toInt(),
    val strokeWidthNorm: Float = 0.012f,
    val filled: Boolean = false,
    override val opacity: Float = 1f,
    override val shadow: DropShadowStyle = DropShadowStyle()
) : OverlayLayer

enum class ExportFormat {
    JPEG,
    PNG,
    GIF
}

data class PhotoSaveOptions(
    val saveAsCopy: Boolean = true,
    val format: ExportFormat = ExportFormat.JPEG,
    val stripExifPrivacy: Boolean = false
)

data class PhotoEditState(
    val crop: CropTransformState = CropTransformState(),
    val adjust: ColorAdjustState = ColorAdjustState(),
    val filter: PhotoFilterPreset = PhotoFilterPreset.ORIGINAL,
    val filterStrength: Float = 1f,
    val effects: List<EffectLayer> = emptyList(),
    val strokes: List<BrushStroke> = emptyList(),
    val overlays: List<OverlayLayer> = emptyList()
) {
    val hasAnimatedGifSticker: Boolean
        get() = overlays.any { it is StickerLayer && it.isAnimatedGif }

    val isModified: Boolean
        get() = !crop.isDefault ||
            !adjust.isDefault ||
            (filter != PhotoFilterPreset.ORIGINAL && filterStrength > STATE_EPSILON) ||
            effects.any { it.enabled } ||
            strokes.isNotEmpty() ||
            overlays.isNotEmpty()

    /**
     * Enforces non-destructive GIF copy export whenever any animated GIF sticker is active.
     */
    fun effectiveSaveOptions(requested: PhotoSaveOptions): PhotoSaveOptions {
        return if (hasAnimatedGifSticker) {
            requested.copy(
                saveAsCopy = true,
                format = ExportFormat.GIF
            )
        } else {
            requested
        }
    }
}

data class PhotoEditHistory(
    val current: PhotoEditState = PhotoEditState(),
    val undoStack: List<PhotoEditState> = emptyList(),
    val redoStack: List<PhotoEditState> = emptyList()
) {
    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = redoStack.isNotEmpty()

    fun push(next: PhotoEditState, maxDepth: Int = DEFAULT_MAX_HISTORY): PhotoEditHistory {
        if (next == current) return this
        val limit = maxDepth.coerceAtLeast(1)
        val nextUndo = (undoStack + current).let { stack ->
            if (stack.size > limit) stack.takeLast(limit) else stack
        }
        return PhotoEditHistory(
            current = next,
            undoStack = nextUndo,
            redoStack = emptyList()
        )
    }

    fun undo(): PhotoEditHistory {
        if (undoStack.isEmpty()) return this
        return PhotoEditHistory(
            current = undoStack.last(),
            undoStack = undoStack.dropLast(1),
            redoStack = redoStack + current
        )
    }

    fun redo(): PhotoEditHistory {
        if (redoStack.isEmpty()) return this
        return PhotoEditHistory(
            current = redoStack.last(),
            undoStack = undoStack + current,
            redoStack = redoStack.dropLast(1)
        )
    }

    /**
     * Resets edits to the default state.
     * When [clearHistory] is false, the reset is pushed onto the undo stack so it can be undone.
     */
    fun reset(clearHistory: Boolean = false): PhotoEditHistory {
        if (clearHistory) return PhotoEditHistory()
        val defaultState = PhotoEditState()
        return if (current == defaultState) this else push(defaultState)
    }

    companion object {
        const val DEFAULT_MAX_HISTORY = 50
    }
}
