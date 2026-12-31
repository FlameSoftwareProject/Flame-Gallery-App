package app.flameproject.gallery.data.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

sealed interface LoadedStickerAsset {
    val width: Int
    val height: Int
    val aspectRatio: Float
    fun frameAt(elapsedMs: Long): Bitmap
    fun recycle()

    data class Static(val bitmap: Bitmap) : LoadedStickerAsset {
        override val width: Int
            get() = bitmap.width

        override val height: Int
            get() = bitmap.height

        override val aspectRatio: Float
            get() = if (height > 0) width.toFloat() / height.toFloat() else 1f

        override fun frameAt(elapsedMs: Long): Bitmap = bitmap

        override fun recycle() {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    data class AnimatedGif(val gif: DecodedGifBitmaps) : LoadedStickerAsset {
        override val width: Int
            get() = gif.width

        override val height: Int
            get() = gif.height

        override val aspectRatio: Float
            get() = if (height > 0) width.toFloat() / height.toFloat() else 1f

        override fun frameAt(elapsedMs: Long): Bitmap = gif.frameAt(elapsedMs)

        override fun recycle() {
            gif.recycle()
        }
    }
}

suspend fun loadStickerAsset(
    context: Context,
    uri: Uri,
    maxDimension: Int = 720
): LoadedStickerAsset? = withContext(Dispatchers.IO) {
    val safeMax = maxDimension.coerceAtLeast(64)
    if (isGifStreamOrMime(context, uri)) {
        val decodedGif = AnimatedGifCodec.decodeBitmaps(
            context = context,
            uri = uri,
            maxFrames = 72,
            maxDimension = safeMax
        )
        if (decodedGif != null && decodedGif.frames.isNotEmpty()) {
            return@withContext if (decodedGif.isAnimated) {
                LoadedStickerAsset.AnimatedGif(decodedGif)
            } else {
                LoadedStickerAsset.Static(decodedGif.frames.first().bitmap)
            }
        }
    }

    val bitmap = PhotoEditRenderer.decodeUprightBitmap(context, uri, safeMax)
        ?: return@withContext null
    LoadedStickerAsset.Static(bitmap)
}

private fun isGifStreamOrMime(context: Context, uri: Uri): Boolean {
    val header = ByteArray(6)
    val bytesRead = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            var offset = 0
            while (offset < header.size) {
                val read = stream.read(header, offset, header.size - offset)
                if (read <= 0) break
                offset += read
            }
            offset
        } ?: 0
    }.getOrDefault(0)
    if (bytesRead >= 6 && AnimatedGifCodec.isGifStream(header)) {
        return true
    }
    val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
    return mimeType.equals("image/gif", ignoreCase = true)
}

/**
 * Software rendering pipeline for cropping, DSP adjustments/effects, brush strokes,
 * and layered text/sticker/shape overlays with Photoshop-style drop shadows.
 */
object PhotoEditRenderer {

    private const val STRAIGHTEN_EPSILON_DEG = 0.05f
    private const val MIN_CROP_PX = 16
    private const val HIGHLIGHTER_ALPHA = 0x72
    private const val BLUR_BRUSH_MAX_DIM = 720
    private const val BLUR_BRUSH_PRIMARY = 0.72f
    private const val STATE_EPSILON = 1e-4f

    fun decodeUprightBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int
    ): Bitmap? {
        val safeMax = maxDimension.coerceAtLeast(64)
        val resolver = context.contentResolver
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val openedBoundsStream = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
                true
            } ?: false
            if (!openedBoundsStream || bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@runCatching null
            }

            var sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, safeMax)
            var decoded: Bitmap? = null
            for (attempt in 0 until 2) {
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inPremultiplied = true
                }
                try {
                    decoded = resolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, options)
                    }
                    if (decoded != null) break
                } catch (_: OutOfMemoryError) {
                    sampleSize *= 2
                }
            }
            val rawBitmap = decoded ?: return@runCatching null

            val exifOrientation = runCatching {
                resolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            orientAndScaleToArgb(rawBitmap, exifOrientation, safeMax)
        }.getOrNull()
    }

    /**
     * Returns the minimum uniform center-scale factor that keeps all four corners of a
     * [width]x[height] frame covered after rotating by [straightenDeg].
     */
    fun computeStraightenInscribedScale(
        width: Int,
        height: Int,
        straightenDeg: Float
    ): Float {
        if (width <= 0 || height <= 0 || abs(straightenDeg) <= STRAIGHTEN_EPSILON_DEG) {
            return 1f
        }
        val rad = Math.toRadians(abs(straightenDeg).toDouble())
        val cosA = abs(cos(rad)).toFloat()
        val sinA = abs(sin(rad)).toFloat()
        val aspectMax = max(width.toFloat() / height.toFloat(), height.toFloat() / width.toFloat())
        return (cosA + aspectMax * sinA) * 1.001f
    }

    fun computeStickerBoundsPx(
        layer: StickerLayer,
        canvasWidth: Int,
        canvasHeight: Int,
        aspectRatioOverride: Float? = null
    ): Pair<Float, Float> {
        val minDim = min(canvasWidth, canvasHeight).toFloat().coerceAtLeast(1f)
        val ratio = (aspectRatioOverride ?: layer.aspectRatio).coerceIn(0.05f, 20f)
        val longest = (layer.scale.coerceIn(0.04f, 3f) * minDim).coerceAtLeast(4f)
        return if (ratio >= 1f) {
            longest to (longest / ratio).coerceAtLeast(4f)
        } else {
            (longest * ratio).coerceAtLeast(4f) to longest
        }
    }

    fun applyCropAndTransform(
        source: Bitmap,
        crop: CropTransformState
    ): Bitmap {
        if (crop.isDefault) {
            return source.copy(Bitmap.Config.ARGB_8888, true)
        }

        var current = source
        var ownsCurrent = false

        try {
            // Step 1: 90-degree quarter turns and H/V flip.
            val quarterTurns = crop.normalizedQuarterTurns
            if (quarterTurns != 0 || crop.flipHorizontal || crop.flipVertical) {
                val matrix = Matrix()
                if (quarterTurns != 0) {
                    matrix.postRotate(quarterTurns * 90f)
                }
                if (crop.flipHorizontal || crop.flipVertical) {
                    matrix.postScale(
                        if (crop.flipHorizontal) -1f else 1f,
                        if (crop.flipVertical) -1f else 1f
                    )
                }
                val rotated = Bitmap.createBitmap(
                    current,
                    0,
                    0,
                    current.width,
                    current.height,
                    matrix,
                    true
                )
                if (rotated !== current) {
                    if (ownsCurrent && !current.isRecycled) current.recycle()
                    current = rotated
                    ownsCurrent = true
                }
            }

            // Step 2: Horizon straightening with inscribed auto-scale.
            if (abs(crop.straightenDeg) > STRAIGHTEN_EPSILON_DEG) {
                val w = current.width
                val h = current.height
                val inscribedScale = computeStraightenInscribedScale(w, h, crop.straightenDeg)
                val straightened = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(straightened)
                val matrix = Matrix().apply {
                    postTranslate(-w * 0.5f, -h * 0.5f)
                    postRotate(crop.straightenDeg)
                    postScale(inscribedScale, inscribedScale)
                    postTranslate(w * 0.5f, h * 0.5f)
                }
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(current, matrix, paint)
                if (ownsCurrent && !current.isRecycled) current.recycle()
                current = straightened
                ownsCurrent = true
            }

            // Step 3: Normalized crop rectangle clamped to valid pixel bounds.
            val w = current.width
            val h = current.height
            val minCropW = min(MIN_CROP_PX, w).coerceAtLeast(1)
            val minCropH = min(MIN_CROP_PX, h).coerceAtLeast(1)

            val normLeft = crop.cropLeft.coerceIn(0f, 1f)
            val normTop = crop.cropTop.coerceIn(0f, 1f)
            val normRight = crop.cropRight.coerceIn(0f, 1f)
            val normBottom = crop.cropBottom.coerceIn(0f, 1f)

            val rawLeft = min(normLeft, normRight)
            val rawRight = max(normLeft, normRight)
            val rawTop = min(normTop, normBottom)
            val rawBottom = max(normTop, normBottom)

            val leftPx = (rawLeft * w).roundToInt().coerceIn(0, (w - minCropW).coerceAtLeast(0))
            val topPx = (rawTop * h).roundToInt().coerceIn(0, (h - minCropH).coerceAtLeast(0))
            val rightPx = (rawRight * w).roundToInt().coerceIn(leftPx + minCropW, w)
            val bottomPx = (rawBottom * h).roundToInt().coerceIn(topPx + minCropH, h)

            val cropW = rightPx - leftPx
            val cropH = bottomPx - topPx

            val finalBitmap = if (leftPx == 0 && topPx == 0 && cropW == w && cropH == h) {
                if (ownsCurrent && current.config == Bitmap.Config.ARGB_8888 && current.isMutable) {
                    ownsCurrent = false
                    current
                } else {
                    current.copy(Bitmap.Config.ARGB_8888, true)
                }
            } else {
                val cropped = Bitmap.createBitmap(current, leftPx, topPx, cropW, cropH)
                if (cropped.config == Bitmap.Config.ARGB_8888 && cropped.isMutable) {
                    cropped
                } else {
                    val copy = cropped.copy(Bitmap.Config.ARGB_8888, true)
                    if (cropped !== current && !cropped.isRecycled) cropped.recycle()
                    copy
                }
            }
            return finalBitmap
        } finally {
            if (ownsCurrent && !current.isRecycled) {
                current.recycle()
            }
        }
    }

    suspend fun renderPhotoBase(
        source: Bitmap,
        editState: PhotoEditState
    ): Bitmap = withContext(Dispatchers.Default) {
        currentCoroutineContext().ensureActive()
        val cropped = applyCropAndTransform(source, editState.crop)
        val hasFilter = editState.filter != PhotoFilterPreset.ORIGINAL &&
            editState.filterStrength > STATE_EPSILON
        val hasEffects = editState.effects.any { it.enabled }
        if (editState.adjust.isDefault && !hasFilter && !hasEffects) {
            return@withContext cropped
        }
        try {
            currentCoroutineContext().ensureActive()
            PhotoEffectsDsp.applyAdjustFilterAndEffects(
                source = cropped,
                adjust = editState.adjust,
                filter = editState.filter,
                filterStrength = editState.filterStrength,
                effects = editState.effects
            )
        } finally {
            if (!cropped.isRecycled) {
                cropped.recycle()
            }
        }
    }

    suspend fun renderFilterThumbnail(
        smallSource: Bitmap,
        preset: PhotoFilterPreset
    ): Bitmap = withContext(Dispatchers.Default) {
        if (preset == PhotoFilterPreset.ORIGINAL) {
            return@withContext smallSource.copy(Bitmap.Config.ARGB_8888, false)
        }
        PhotoEffectsDsp.applyAdjustAndFilter(
            source = smallSource,
            adjust = ColorAdjustState(),
            filter = preset,
            filterStrength = 1f
        )
    }

    fun renderStrokesOnto(
        baseBitmap: Bitmap,
        strokes: List<BrushStroke>
    ): Bitmap {
        val result = baseBitmap.copy(Bitmap.Config.ARGB_8888, true)
        if (strokes.isEmpty()) return result

        val cleanSource = if (baseBitmap.config == Bitmap.Config.ARGB_8888) {
            baseBitmap
        } else {
            result.copy(Bitmap.Config.ARGB_8888, false)
        }
        val ownsCleanSource = cleanSource !== baseBitmap

        val w = result.width
        val h = result.height
        val minDim = min(w, h).toFloat().coerceAtLeast(1f)
        val canvas = Canvas(result)

        val mosaicCache = HashMap<Int, Bitmap>()
        val mosaicShaders = HashMap<Int, BitmapShader>()
        var blurBitmap: Bitmap? = null
        var blurShader: BitmapShader? = null
        var eraserShader: BitmapShader? = null

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        try {
            for (stroke in strokes) {
                if (stroke.points.isEmpty()) continue

                strokePaint.shader = null
                strokePaint.xfermode = null
                strokePaint.isFilterBitmap = false
                dotPaint.shader = null
                dotPaint.xfermode = null
                dotPaint.isFilterBitmap = false

                val widthPx: Float
                when (stroke.mode) {
                    BrushMode.PEN -> {
                        widthPx = (stroke.strokeWidthNorm.coerceAtLeast(0.002f) * minDim)
                            .coerceAtLeast(1.5f)
                        strokePaint.color = stroke.colorArgb
                        dotPaint.color = stroke.colorArgb
                    }

                    BrushMode.HIGHLIGHTER -> {
                        widthPx = (stroke.strokeWidthNorm.coerceAtLeast(0.002f) * 1.8f * minDim)
                            .coerceAtLeast(2.5f)
                        val translucent = (stroke.colorArgb and 0x00FFFFFF) or (HIGHLIGHTER_ALPHA shl 24)
                        strokePaint.color = translucent
                        dotPaint.color = translucent
                    }

                    BrushMode.MOSAIC_BRUSH -> {
                        widthPx = (stroke.strokeWidthNorm.coerceAtLeast(0.005f) * minDim)
                            .coerceAtLeast(4f)
                        val blockPx = (stroke.blockSizeNorm.coerceIn(0.006f, 0.12f) * minDim)
                            .roundToInt()
                            .coerceAtLeast(4)
                        val shader = mosaicShaders.getOrPut(blockPx) {
                            val mosaicBmp = mosaicCache.getOrPut(blockPx) {
                                createMosaicBitmap(cleanSource, blockPx)
                            }
                            BitmapShader(mosaicBmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                        }
                        strokePaint.color = 0xFFFFFFFF.toInt()
                        strokePaint.shader = shader
                        dotPaint.color = 0xFFFFFFFF.toInt()
                        dotPaint.shader = shader
                    }

                    BrushMode.BLUR_BRUSH -> {
                        widthPx = (stroke.strokeWidthNorm.coerceAtLeast(0.005f) * minDim)
                            .coerceAtLeast(4f)
                        val shader = blurShader ?: run {
                            val blurred = createPrivacyBlurBitmap(cleanSource)
                            blurBitmap = blurred
                            BitmapShader(blurred, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                                if (blurred.width != w || blurred.height != h) {
                                    val m = Matrix().apply {
                                        setScale(
                                            w.toFloat() / blurred.width.toFloat(),
                                            h.toFloat() / blurred.height.toFloat()
                                        )
                                    }
                                    setLocalMatrix(m)
                                }
                            }.also { blurShader = it }
                        }
                        strokePaint.color = 0xFFFFFFFF.toInt()
                        strokePaint.shader = shader
                        strokePaint.isFilterBitmap = true
                        dotPaint.color = 0xFFFFFFFF.toInt()
                        dotPaint.shader = shader
                        dotPaint.isFilterBitmap = true
                    }

                    BrushMode.ERASER -> {
                        widthPx = (stroke.strokeWidthNorm.coerceAtLeast(0.004f) * minDim)
                            .coerceAtLeast(3f)
                        val shader = eraserShader ?: BitmapShader(
                            cleanSource,
                            Shader.TileMode.CLAMP,
                            Shader.TileMode.CLAMP
                        ).also { eraserShader = it }
                        val xfer = if (cleanSource.hasAlpha()) {
                            PorterDuffXfermode(PorterDuff.Mode.SRC)
                        } else {
                            null
                        }
                        strokePaint.color = 0xFFFFFFFF.toInt()
                        strokePaint.shader = shader
                        strokePaint.xfermode = xfer
                        dotPaint.color = 0xFFFFFFFF.toInt()
                        dotPaint.shader = shader
                        dotPaint.xfermode = xfer
                    }
                }

                strokePaint.strokeWidth = widthPx
                if (stroke.points.size == 1) {
                    val pt = stroke.points[0]
                    canvas.drawCircle(pt.x * w, pt.y * h, widthPx * 0.5f, dotPaint)
                } else {
                    val path = buildSmoothStrokePath(stroke.points, w, h)
                    canvas.drawPath(path, strokePaint)
                }
            }
        } finally {
            for (bmp in mosaicCache.values) {
                if (!bmp.isRecycled) bmp.recycle()
            }
            blurBitmap?.let { if (!it.isRecycled) it.recycle() }
            if (ownsCleanSource && !cleanSource.isRecycled) {
                cleanSource.recycle()
            }
        }

        return result
    }

    suspend fun renderBaseWithStrokes(
        source: Bitmap,
        editState: PhotoEditState
    ): Bitmap = withContext(Dispatchers.Default) {
        val base = renderPhotoBase(source, editState)
        if (editState.strokes.isEmpty()) {
            return@withContext base
        }
        try {
            currentCoroutineContext().ensureActive()
            renderStrokesOnto(base, editState.strokes)
        } finally {
            if (!base.isRecycled) {
                base.recycle()
            }
        }
    }

    fun renderOverlayLayerOnto(
        canvas: Canvas,
        canvasWidth: Int,
        canvasHeight: Int,
        layer: OverlayLayer,
        stickerAssets: Map<String, LoadedStickerAsset>,
        frameTimeMs: Long
    ) {
        if (canvasWidth <= 0 || canvasHeight <= 0) return
        val opacity = layer.opacity.coerceIn(0f, 1f)
        if (opacity <= STATE_EPSILON) return

        val cx = layer.centerX * canvasWidth.toFloat()
        val cy = layer.centerY * canvasHeight.toFloat()
        val minDim = min(canvasWidth, canvasHeight).toFloat().coerceAtLeast(1f)
        val scaleFactor = minDim / 1000f
        val alphaInt = (opacity * 255f).roundToInt().coerceIn(0, 255)

        // Fast path for shadowless stickers: draw directly without intermediate bitmap allocation.
        if (layer is StickerLayer && !layer.shadow.enabled) {
            val asset = stickerAssets[layer.sourceUriString] ?: return
            val frame = asset.frameAt(frameTimeMs)
            if (frame.isRecycled || frame.width <= 0 || frame.height <= 0) return
            val (targetW, targetH) = computeStickerBoundsPx(
                layer = layer,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                aspectRatioOverride = asset.aspectRatio
            )
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = alphaInt
            }
            val dstRect = RectF(-targetW * 0.5f, -targetH * 0.5f, targetW * 0.5f, targetH * 0.5f)
            canvas.save()
            canvas.translate(cx, cy)
            if (abs(layer.rotationDeg) > 1e-3f) {
                canvas.rotate(layer.rotationDeg)
            }
            if (layer.flipHorizontal) {
                canvas.scale(-1f, 1f)
            }
            canvas.drawBitmap(frame, null, dstRect, paint)
            canvas.restore()
            return
        }

        val elementBitmap = when (layer) {
            is TextLayer -> buildTextLayerBitmap(layer, canvasWidth, minDim)
            is StickerLayer -> buildStickerLayerBitmap(
                layer = layer,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                stickerAssets = stickerAssets,
                frameTimeMs = frameTimeMs
            )
            is ShapeLayer -> buildShapeLayerBitmap(layer, canvasWidth, canvasHeight, minDim, scaleFactor)
        } ?: return

        var shadowResult: BitmapShadowResult? = null
        try {
            val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = alphaInt
            }

            if (layer.shadow.enabled && layer.shadow.opacity > STATE_EPSILON) {
                val shadow = PhotoEffectsDsp.renderDropShadowBitmap(
                    source = elementBitmap,
                    shadow = layer.shadow,
                    scaleFactor = scaleFactor
                )
                shadowResult = shadow
                // Apply global light offset in canvas coordinates before rotating the silhouette.
                canvas.save()
                canvas.translate(cx + shadow.offsetX, cy + shadow.offsetY)
                if (abs(layer.rotationDeg) > 1e-3f) {
                    canvas.rotate(layer.rotationDeg)
                }
                canvas.drawBitmap(
                    shadow.bitmap,
                    -shadow.bitmap.width * 0.5f,
                    -shadow.bitmap.height * 0.5f,
                    drawPaint
                )
                canvas.restore()
            }

            canvas.save()
            canvas.translate(cx, cy)
            if (abs(layer.rotationDeg) > 1e-3f) {
                canvas.rotate(layer.rotationDeg)
            }
            canvas.drawBitmap(
                elementBitmap,
                -elementBitmap.width * 0.5f,
                -elementBitmap.height * 0.5f,
                drawPaint
            )
            canvas.restore()
        } finally {
            shadowResult?.bitmap?.let { if (!it.isRecycled) it.recycle() }
            if (!elementBitmap.isRecycled) {
                elementBitmap.recycle()
            }
        }
    }

    fun renderOverlaysOnly(
        baseWithStrokes: Bitmap,
        overlays: List<OverlayLayer>,
        stickerAssets: Map<String, LoadedStickerAsset>,
        frameTimeMs: Long = 0L
    ): Bitmap {
        val out = baseWithStrokes.copy(Bitmap.Config.ARGB_8888, true)
        if (overlays.isEmpty()) return out
        val canvas = Canvas(out)
        val w = out.width
        val h = out.height
        for (layer in overlays) {
            renderOverlayLayerOnto(
                canvas = canvas,
                canvasWidth = w,
                canvasHeight = h,
                layer = layer,
                stickerAssets = stickerAssets,
                frameTimeMs = frameTimeMs
            )
        }
        return out
    }

    fun renderOverlaysTransparent(
        width: Int,
        height: Int,
        overlays: List<OverlayLayer>,
        stickerAssets: Map<String, LoadedStickerAsset>,
        frameTimeMs: Long = 0L
    ): Bitmap {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        val out = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        if (overlays.isEmpty()) return out
        val canvas = Canvas(out)
        for (layer in overlays) {
            renderOverlayLayerOnto(
                canvas = canvas,
                canvasWidth = safeW,
                canvasHeight = safeH,
                layer = layer,
                stickerAssets = stickerAssets,
                frameTimeMs = frameTimeMs
            )
        }
        return out
    }

    suspend fun renderComposite(
        source: Bitmap,
        editState: PhotoEditState,
        stickerAssets: Map<String, LoadedStickerAsset>,
        frameTimeMs: Long = 0L
    ): Bitmap = withContext(Dispatchers.Default) {
        val withStrokes = renderBaseWithStrokes(source, editState)
        if (editState.overlays.isEmpty()) {
            return@withContext withStrokes
        }
        try {
            currentCoroutineContext().ensureActive()
            renderOverlaysOnly(
                baseWithStrokes = withStrokes,
                overlays = editState.overlays,
                stickerAssets = stickerAssets,
                frameTimeMs = frameTimeMs
            )
        } finally {
            if (!withStrokes.isRecycled) {
                withStrokes.recycle()
            }
        }
    }

    private fun buildTextLayerBitmap(
        layer: TextLayer,
        canvasWidth: Int,
        minDim: Float
    ): Bitmap? {
        if (layer.text.isEmpty()) return null

        val textSizePx = (minDim * 0.065f * layer.scale.coerceIn(0.25f, 5f))
            .coerceIn(10f, minDim * 0.45f)

        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = layer.colorArgb
            textSize = textSizePx
            typeface = if (layer.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            textAlign = Paint.Align.LEFT
        }

        val maxLayoutWidth = (canvasWidth * 0.88f).roundToInt().coerceAtLeast(ceil(textSizePx * 3f).toInt())
        val rawMaxLineWidth = layer.text
            .split('\n')
            .maxOfOrNull { line -> fillPaint.measureText(line) }
            ?: textSizePx
        val initialWidth = min(ceil(rawMaxLineWidth).toInt().coerceAtLeast(1), maxLayoutWidth)

        var layout = createCenteredStaticLayout(layer.text, fillPaint, initialWidth)
        var actualMaxLine = 0f
        for (i in 0 until layout.lineCount) {
            actualMaxLine = max(actualMaxLine, layout.getLineWidth(i))
        }
        val tightWidth = ceil(actualMaxLine).toInt().coerceIn(1, maxLayoutWidth)
        if (tightWidth < initialWidth) {
            layout = createCenteredStaticLayout(layer.text, fillPaint, tightWidth)
        }

        val textW = layout.width
        val textH = layout.height.coerceAtLeast(1)

        val outlineStrokePx = (textSizePx * 0.12f).coerceAtLeast(2f)
        val padX: Int
        val padY: Int
        when (layer.backgroundStyle) {
            TextBackgroundStyle.NONE -> {
                padX = ceil(textSizePx * 0.14f).toInt().coerceAtLeast(4)
                padY = ceil(textSizePx * 0.10f).toInt().coerceAtLeast(4)
            }
            TextBackgroundStyle.PILL -> {
                padX = ceil(textSizePx * 0.48f).toInt().coerceAtLeast(10)
                padY = ceil(textSizePx * 0.26f).toInt().coerceAtLeast(6)
            }
            TextBackgroundStyle.OUTLINE -> {
                padX = ceil(outlineStrokePx + textSizePx * 0.12f).toInt().coerceAtLeast(6)
                padY = ceil(outlineStrokePx + textSizePx * 0.10f).toInt().coerceAtLeast(6)
            }
        }

        val outW = (textW + padX * 2).coerceAtLeast(1)
        val outH = (textH + padY * 2).coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val r = (layer.colorArgb ushr 16) and 0xFF
        val g = (layer.colorArgb ushr 8) and 0xFF
        val b = layer.colorArgb and 0xFF
        val isLightText = (0.299f * r + 0.587f * g + 0.114f * b) >= 128f

        when (layer.backgroundStyle) {
            TextBackgroundStyle.PILL -> {
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = if (isLightText) 0xCC121216.toInt() else 0xD9FFFFFF.toInt()
                }
                val cornerRadius = min(outH * 0.5f, textSizePx * 0.55f)
                canvas.drawRoundRect(
                    RectF(0f, 0f, outW.toFloat(), outH.toFloat()),
                    cornerRadius,
                    cornerRadius,
                    pillPaint
                )
            }
            TextBackgroundStyle.OUTLINE -> {
                val outlinePaint = TextPaint(fillPaint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = outlineStrokePx
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                    color = if (isLightText) 0xE6000000.toInt() else 0xE6FFFFFF.toInt()
                }
                val outlineLayout = createCenteredStaticLayout(layer.text, outlinePaint, layout.width)
                canvas.save()
                canvas.translate(padX.toFloat(), padY.toFloat())
                outlineLayout.draw(canvas)
                canvas.restore()
            }
            TextBackgroundStyle.NONE -> Unit
        }

        canvas.save()
        canvas.translate(padX.toFloat(), padY.toFloat())
        layout.draw(canvas)
        canvas.restore()

        return bitmap
    }

    private fun createCenteredStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int
    ): StaticLayout {
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.12f)
            .setIncludePad(true)
            .build()
    }

    private fun buildStickerLayerBitmap(
        layer: StickerLayer,
        canvasWidth: Int,
        canvasHeight: Int,
        stickerAssets: Map<String, LoadedStickerAsset>,
        frameTimeMs: Long
    ): Bitmap? {
        val asset = stickerAssets[layer.sourceUriString] ?: return null
        val frame = asset.frameAt(frameTimeMs)
        if (frame.isRecycled || frame.width <= 0 || frame.height <= 0) return null

        val (targetW, targetH) = computeStickerBoundsPx(
            layer = layer,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            aspectRatioOverride = asset.aspectRatio
        )
        val outW = targetW.roundToInt().coerceAtLeast(1)
        val outH = targetH.roundToInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        canvas.save()
        if (layer.flipHorizontal) {
            canvas.scale(-1f, 1f, outW * 0.5f, outH * 0.5f)
        }
        canvas.drawBitmap(frame, null, Rect(0, 0, outW, outH), paint)
        canvas.restore()
        return out
    }

    private fun buildShapeLayerBitmap(
        layer: ShapeLayer,
        canvasWidth: Int,
        canvasHeight: Int,
        minDim: Float,
        scaleFactor: Float
    ): Bitmap {
        val shapeW = (layer.widthNorm.coerceIn(0.02f, 2f) * canvasWidth).coerceAtLeast(8f)
        val shapeH = (layer.heightNorm.coerceIn(0.02f, 2f) * canvasHeight).coerceAtLeast(8f)
        val strokeW = (layer.strokeWidthNorm.coerceIn(0.002f, 0.08f) * minDim).coerceAtLeast(2f)
        val pad = ceil(strokeW).toInt() + 4

        val outW = ceil(shapeW + pad * 2f).toInt().coerceAtLeast(1)
        val outH = ceil(shapeH + pad * 2f).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val rect = RectF(pad.toFloat(), pad.toFloat(), pad + shapeW, pad + shapeH)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layer.colorArgb
            strokeWidth = strokeW
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        when (layer.kind) {
            ShapeKind.RECTANGLE -> {
                paint.style = if (layer.filled) Paint.Style.FILL else Paint.Style.STROKE
                val radius = min(shapeW, shapeH).let { minSide ->
                    (minSide * 0.14f).coerceIn(4f * scaleFactor, 24f * scaleFactor)
                }
                canvas.drawRoundRect(rect, radius, radius, paint)
            }

            ShapeKind.OVAL -> {
                paint.style = if (layer.filled) Paint.Style.FILL else Paint.Style.STROKE
                canvas.drawOval(rect, paint)
            }

            ShapeKind.LINE -> {
                paint.style = Paint.Style.STROKE
                val midY = rect.centerY()
                canvas.drawLine(rect.left, midY, rect.right, midY, paint)
            }

            ShapeKind.ARROW -> {
                val midY = rect.centerY()
                val headLength = min(shapeW * 0.42f, max(strokeW * 3.8f, shapeH * 0.55f))
                    .coerceIn(min(shapeW * 0.48f, strokeW * 2.2f), shapeW * 0.55f)
                val headHalfW = (headLength * 0.62f)
                    .coerceAtMost(shapeH * 0.48f)
                    .coerceAtLeast(strokeW * 1.4f)

                if (layer.filled) {
                    val shaftHalfH = (headHalfW * 0.34f).coerceAtLeast(strokeW * 0.55f)
                    val neckX = (rect.right - headLength).coerceAtLeast(rect.left)
                    val arrowPath = Path().apply {
                        moveTo(rect.left, midY - shaftHalfH)
                        lineTo(neckX, midY - shaftHalfH)
                        lineTo(neckX, midY - headHalfW)
                        lineTo(rect.right, midY)
                        lineTo(neckX, midY + headHalfW)
                        lineTo(neckX, midY + shaftHalfH)
                        lineTo(rect.left, midY + shaftHalfH)
                        close()
                    }
                    paint.style = Paint.Style.FILL
                    canvas.drawPath(arrowPath, paint)
                } else {
                    val shaftEndX = (rect.right - headLength * 0.85f).coerceAtLeast(rect.left)
                    paint.style = Paint.Style.STROKE
                    canvas.drawLine(rect.left, midY, shaftEndX, midY, paint)

                    val headPath = Path().apply {
                        moveTo(rect.right, midY)
                        lineTo(rect.right - headLength, midY - headHalfW)
                        lineTo(rect.right - headLength, midY + headHalfW)
                        close()
                    }
                    paint.style = Paint.Style.FILL
                    canvas.drawPath(headPath, paint)
                }
            }
        }

        return bitmap
    }

    private fun buildSmoothStrokePath(
        points: List<NormalizedPoint>,
        width: Int,
        height: Int
    ): Path {
        val path = Path()
        val w = width.toFloat()
        val h = height.toFloat()
        val x0 = points[0].x * w
        val y0 = points[0].y * h
        path.moveTo(x0, y0)
        if (points.size == 2) {
            path.lineTo(points[1].x * w, points[1].y * h)
            return path
        }
        var prevX = x0
        var prevY = y0
        for (i in 1 until points.size - 1) {
            val cx = points[i].x * w
            val cy = points[i].y * h
            val midX = (prevX + cx) * 0.5f
            val midY = (prevY + cy) * 0.5f
            if (i == 1) {
                path.lineTo(midX, midY)
            } else {
                path.quadTo(prevX, prevY, midX, midY)
            }
            prevX = cx
            prevY = cy
        }
        val last = points.last()
        path.quadTo(prevX, prevY, last.x * w, last.y * h)
        return path
    }

    private fun createMosaicBitmap(source: Bitmap, blockPx: Int): Bitmap {
        val w = source.width
        val h = source.height
        val smallW = ((w + blockPx - 1) / blockPx).coerceAtLeast(1)
        val smallH = ((h + blockPx - 1) / blockPx).coerceAtLeast(1)
        val downscaled = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        return try {
            val mosaic = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(mosaic)
            val nearestPaint = Paint().apply {
                isFilterBitmap = false
                isAntiAlias = false
            }
            canvas.drawBitmap(downscaled, null, Rect(0, 0, w, h), nearestPaint)
            mosaic
        } finally {
            if (downscaled !== source && !downscaled.isRecycled) {
                downscaled.recycle()
            }
        }
    }

    private fun createPrivacyBlurBitmap(source: Bitmap): Bitmap {
        val longest = max(source.width, source.height)
        val workBitmap: Bitmap
        val ownsWork: Boolean
        if (longest > BLUR_BRUSH_MAX_DIM) {
            val scale = BLUR_BRUSH_MAX_DIM.toFloat() / longest.toFloat()
            val sw = (source.width * scale).roundToInt().coerceAtLeast(1)
            val sh = (source.height * scale).roundToInt().coerceAtLeast(1)
            workBitmap = Bitmap.createScaledBitmap(source, sw, sh, true)
            ownsWork = workBitmap !== source
        } else {
            workBitmap = source
            ownsWork = false
        }
        return try {
            val blurLayer = EffectLayer(
                id = -1L,
                type = EffectType.GAUSSIAN_BLUR,
                enabled = true,
                primaryParam = BLUR_BRUSH_PRIMARY
            )
            runBlocking {
                PhotoEffectsDsp.applyEffects(workBitmap, listOf(blurLayer))
            }
        } finally {
            if (ownsWork && !workBitmap.isRecycled) {
                workBitmap.recycle()
            }
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var inSampleSize = 1
        var longestSide = max(width, height)
        while (longestSide / 2 >= maxDimension) {
            inSampleSize *= 2
            longestSide /= 2
        }
        return inSampleSize
    }

    private fun orientAndScaleToArgb(
        source: Bitmap,
        orientation: Int,
        maxDimension: Int
    ): Bitmap {
        val matrix = Matrix()
        var needsTransform = true
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            else -> needsTransform = false
        }

        val longest = max(source.width, source.height)
        if (longest > maxDimension) {
            val scale = maxDimension.toFloat() / longest.toFloat()
            matrix.postScale(scale, scale)
            needsTransform = true
        }

        val oriented = if (needsTransform) {
            val transformed = Bitmap.createBitmap(
                source,
                0,
                0,
                source.width,
                source.height,
                matrix,
                true
            )
            if (transformed !== source && !source.isRecycled) {
                source.recycle()
            }
            transformed
        } else {
            source
        }

        if (oriented.config == Bitmap.Config.ARGB_8888) {
            return oriented
        }
        val argbCopy = oriented.copy(Bitmap.Config.ARGB_8888, false)
        if (argbCopy !== oriented && !oriented.isRecycled) {
            oriented.recycle()
        }
        return argbCopy
    }
}
