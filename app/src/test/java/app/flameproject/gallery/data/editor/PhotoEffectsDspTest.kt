package app.flameproject.gallery.data.editor

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

class PhotoEffectsDspTest {

    // -------------------------------------------------------------------------
    // PhotoEditModels & History tests
    // -------------------------------------------------------------------------

    @Test
    fun effectiveSaveOptions_enforcesGifCopyWhenAnimatedGifStickerPresent() {
        val animatedSticker = StickerLayer(
            id = 1L,
            sourceUriString = "content://media/external/images/media/42",
            isAnimatedGif = true
        )
        val staticSticker = StickerLayer(
            id = 2L,
            sourceUriString = "content://media/external/images/media/43",
            isAnimatedGif = false
        )
        val overwriteJpeg = PhotoSaveOptions(
            saveAsCopy = false,
            format = ExportFormat.JPEG,
            stripExifPrivacy = true
        )

        val staticState = PhotoEditState(overlays = listOf(staticSticker))
        assertFalse(staticState.hasAnimatedGifSticker)
        assertEquals(overwriteJpeg, staticState.effectiveSaveOptions(overwriteJpeg))

        val animatedState = PhotoEditState(overlays = listOf(staticSticker, animatedSticker))
        assertTrue(animatedState.hasAnimatedGifSticker)
        val effective = animatedState.effectiveSaveOptions(overwriteJpeg)
        assertTrue(effective.saveAsCopy)
        assertEquals(ExportFormat.GIF, effective.format)
        assertTrue(effective.stripExifPrivacy)
    }

    @Test
    fun photoEditState_tracksModificationAndDefaultTransforms() {
        val clean = PhotoEditState()
        assertFalse(clean.isModified)
        assertTrue(CropTransformState(rotationQuarterTurns = 4).isDefault)
        assertTrue(CropTransformState(rotationQuarterTurns = -4).isDefault)
        assertFalse(CropTransformState(rotationQuarterTurns = 1).isDefault)

        val disabledEffect = PhotoEditState(
            effects = listOf(EffectLayer(id = 1L, type = EffectType.GAUSSIAN_BLUR, enabled = false))
        )
        assertFalse(disabledEffect.isModified)

        val enabledEffect = PhotoEditState(
            effects = listOf(EffectLayer(id = 1L, type = EffectType.GAUSSIAN_BLUR, enabled = true))
        )
        assertTrue(enabledEffect.isModified)
    }

    @Test
    fun photoEditHistory_supportsPushUndoRedoResetAndMaxDepth() {
        var history = PhotoEditHistory()
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)

        val s1 = PhotoEditState(adjust = ColorAdjustState(brightness = 0.25f))
        val s2 = s1.copy(filter = PhotoFilterPreset.VIVID)
        val s3 = s2.copy(effects = listOf(EffectLayer(id = 10L, type = EffectType.CLARITY)))

        history = history.push(s1)
        assertEquals(history, history.push(s1))
        history = history.push(s2).push(s3)
        assertTrue(history.canUndo)
        assertFalse(history.canRedo)
        assertEquals(s3, history.current)

        history = history.undo()
        assertEquals(s2, history.current)
        assertTrue(history.canRedo)

        history = history.undo()
        assertEquals(s1, history.current)

        history = history.redo()
        assertEquals(s2, history.current)

        // Pushing a new branch clears redo stack.
        val branch = s2.copy(adjust = ColorAdjustState(contrast = 0.4f))
        history = history.push(branch)
        assertFalse(history.canRedo)
        assertEquals(branch, history.current)

        // Undoable reset returns to clean state while allowing undo back to branch.
        history = history.reset()
        assertEquals(PhotoEditState(), history.current)
        assertTrue(history.canUndo)
        assertEquals(branch, history.undo().current)

        // Hard reset clears both stacks.
        val cleared = history.reset(clearHistory = true)
        assertEquals(PhotoEditState(), cleared.current)
        assertFalse(cleared.canUndo)
        assertFalse(cleared.canRedo)

        // Max depth caps undo history length.
        var capped = PhotoEditHistory()
        for (i in 1..10) {
            capped = capped.push(
                PhotoEditState(adjust = ColorAdjustState(brightness = i * 0.05f)),
                maxDepth = 3
            )
        }
        assertEquals(3, capped.undoStack.size)
    }

    // -------------------------------------------------------------------------
    // PhotoEffectsDsp pixel kernel tests
    // -------------------------------------------------------------------------

    @Test
    fun gaussianBlur_softensSharpStepEdge() = runBlocking {
        val w = 64
        val h = 64
        val src = createVerticalStepImage(w, h, leftGray = 20, rightGray = 235)
        val out = PhotoEffectsDsp.applyEffectToPixels(
            src,
            w,
            h,
            EffectLayer(id = 1L, type = EffectType.GAUSSIAN_BLUR, primaryParam = 0.55f)
        )

        val midY = h / 2
        val leftBeforeEdge = red(out[midY * w + (w / 2 - 1)])
        val rightAtEdge = red(out[midY * w + (w / 2)])
        val farLeft = red(out[midY * w + 1])
        val farRight = red(out[midY * w + (w - 2)])

        assertTrue("Expected left side of edge to lighten from 20, got $leftBeforeEdge", leftBeforeEdge > 45)
        assertTrue("Expected right side of edge to darken from 235, got $rightAtEdge", rightAtEdge < 210)
        assertTrue("Expected blur to soften step jump", abs(rightAtEdge - leftBeforeEdge) < 160)
        assertTrue("Far left should stay near original dark", farLeft < 40)
        assertTrue("Far right should stay near original bright", farRight > 215)
    }

    @Test
    fun mosaic_producesUniformColorBlocks() = runBlocking {
        val w = 64
        val h = 64
        val src = createGradientImage(w, h)
        val out = PhotoEffectsDsp.applyEffectToPixels(
            src,
            w,
            h,
            EffectLayer(id = 2L, type = EffectType.MOSAIC, primaryParam = 0.6f)
        )

        // Top-left 4x4 region must lie strictly inside the first mosaic block (>= 6px for 64x64 at 0.6).
        val firstBlockColor = out[0]
        for (y in 0 until 4) {
            for (x in 0 until 4) {
                assertEquals("Pixel ($x,$y) should match block color", firstBlockColor, out[y * w + x])
            }
        }
        assertNotEquals("Different tiles across gradient should differ", out[0], out[(h - 1) * w + (w - 1)])
    }

    @Test
    fun unsharpMask_increasesEdgeContrast() = runBlocking {
        val w = 64
        val h = 64
        val src = createVerticalStepImage(w, h, leftGray = 80, rightGray = 180)
        val out = PhotoEffectsDsp.applyEffectToPixels(
            src,
            w,
            h,
            EffectLayer(id = 3L, type = EffectType.UNSHARP_MASK, primaryParam = 0.7f, secondaryParam = 0.35f)
        )

        val midY = h / 2
        val origDiff = red(src[midY * w + w / 2]) - red(src[midY * w + w / 2 - 1])
        val sharpLeft = red(out[midY * w + w / 2 - 1])
        val sharpRight = red(out[midY * w + w / 2])
        val sharpDiff = sharpRight - sharpLeft

        assertTrue("Expected dark side of edge to darken (<80), got $sharpLeft", sharpLeft < 80)
        assertTrue("Expected bright side of edge to brighten (>180), got $sharpRight", sharpRight > 180)
        assertTrue("Expected contrast increase ($sharpDiff > $origDiff)", sharpDiff > origDiff)
    }

    @Test
    fun posterize_reducesUniqueChannelLevels() = runBlocking {
        val w = 64
        val h = 32
        val src = createGradientImage(w, h)

        val strong = PhotoEffectsDsp.applyEffectToPixels(
            src,
            w,
            h,
            EffectLayer(id = 4L, type = EffectType.POSTERIZE, primaryParam = 1.0f)
        )
        val strongRedLevels = strong.map { red(it) }.toSet()
        assertTrue("Expected <= 2 unique red values at max posterize, got $strongRedLevels", strongRedLevels.size <= 2)

        val medium = PhotoEffectsDsp.applyEffectToPixels(
            src,
            w,
            h,
            EffectLayer(id = 5L, type = EffectType.POSTERIZE, primaryParam = 0.5f)
        )
        val mediumRedLevels = medium.map { red(it) }.toSet()
        assertTrue("Expected <= 8 unique red values at 0.5 posterize, got ${mediumRedLevels.size}", mediumRedLevels.size <= 8)
    }

    @Test
    fun findEdges_highlightsStepBoundaryAndSuppressesFlatRegions() = runBlocking {
        val w = 64
        val h = 64
        val src = createVerticalStepImage(w, h, leftGray = 20, rightGray = 235)
        val out = PhotoEffectsDsp.applyEffectToPixels(
            src,
            w,
            h,
            EffectLayer(id = 6L, type = EffectType.FIND_EDGES, primaryParam = 0.7f)
        )

        val midY = h / 2
        val flatLeft = red(out[midY * w + 4])
        val flatRight = red(out[midY * w + w - 5])
        val boundary = red(out[midY * w + w / 2])

        assertEquals(0, flatLeft)
        assertEquals(0, flatRight)
        assertTrue("Expected bright detected edge at step boundary, got $boundary", boundary > 180)
    }

    @Test
    fun distortEffects_preserveBoundsAndTransformPixelsCleanly() = runBlocking {
        val w = 48
        val h = 48
        val src = createCheckerboardImage(w, h, tile = 6)

        val twirl = PhotoEffectsDsp.applyEffectToPixels(
            src,
            w,
            h,
            EffectLayer(id = 7L, type = EffectType.TWIRL, primaryParam = 0.85f, secondaryParam = 0.7f)
        )
        val bulge = PhotoEffectsDsp.applyEffectToPixels(
            src,
            w,
            h,
            EffectLayer(id = 8L, type = EffectType.SPHERIZE, primaryParam = 0.85f)
        )
        val pinch = PhotoEffectsDsp.applyEffectToPixels(
            src,
            w,
            h,
            EffectLayer(id = 9L, type = EffectType.SPHERIZE, primaryParam = 0.15f)
        )
        val wave = PhotoEffectsDsp.applyEffectToPixels(
            src,
            w,
            h,
            EffectLayer(id = 10L, type = EffectType.WAVE_RIPPLE, primaryParam = 0.5f, secondaryParam = 0.4f)
        )

        for (buf in listOf(twirl, bulge, pinch, wave)) {
            assertEquals(w * h, buf.size)
            assertFalse("Distort output should differ from source checkerboard", buf.contentEquals(src))
            assertTrue("Alpha channel should remain opaque", buf.all { alpha(it) == 255 })
        }
    }

    @Test
    fun addNoise_isDeterministicAndHonorsMonochromeToggle() = runBlocking {
        val w = 32
        val h = 32
        val gray = argb(255, 128, 128, 128)
        val src = IntArray(w * h) { gray }

        val monoLayer = EffectLayer(id = 11L, type = EffectType.ADD_NOISE, primaryParam = 0.5f, toggleParam = true)
        val run1 = PhotoEffectsDsp.applyEffectToPixels(src, w, h, monoLayer)
        val run2 = PhotoEffectsDsp.applyEffectToPixels(src, w, h, monoLayer)

        assertArrayEquals("Deterministic noise should match across runs", run1, run2)
        assertFalse("Noise should modify flat gray buffer", run1.contentEquals(src))
        assertTrue(
            "Monochrome grain on gray must keep R == G == B",
            run1.all { p -> red(p) == green(p) && green(p) == blue(p) }
        )

        val colorLayer = EffectLayer(id = 12L, type = EffectType.ADD_NOISE, primaryParam = 0.5f, toggleParam = false)
        val colorOut = PhotoEffectsDsp.applyEffectToPixels(src, w, h, colorLayer)
        assertTrue(
            "Color grain should diverge RGB channels on neutral gray",
            colorOut.any { p -> red(p) != green(p) || green(p) != blue(p) }
        )
    }

    @Test
    fun medianDenoise_suppressesImpulseOutlier() = runBlocking {
        val w = 24
        val h = 24
        val base = argb(255, 100, 100, 100)
        val src = IntArray(w * h) { base }
        src[(h / 2) * w + (w / 2)] = argb(255, 255, 255, 255)

        val out = PhotoEffectsDsp.applyEffectToPixels(
            src,
            w,
            h,
            EffectLayer(id = 13L, type = EffectType.MEDIAN_DENOISE, primaryParam = 0.4f)
        )
        val centerRed = red(out[(h / 2) * w + (w / 2)])
        assertEquals("Isolated white salt impulse should collapse to surrounding 100", 100, centerRed)
    }

    @Test
    fun allTwentyEffects_executeCleanlyOnTestBuffer() = runBlocking {
        assertEquals(20, EffectType.entries.size)
        val w = 40
        val h = 36
        val src = createGradientImage(w, h)

        for ((index, type) in EffectType.entries.withIndex()) {
            val layer = EffectLayer(
                id = index.toLong() + 1L,
                type = type,
                enabled = true,
                primaryParam = type.defaultPrimary,
                secondaryParam = type.defaultSecondary,
                toggleParam = false
            )
            val out = PhotoEffectsDsp.applyEffectToPixels(src, w, h, layer)
            assertEquals("Unexpected buffer size for $type", w * h, out.size)
            assertTrue("Alpha must stay opaque for $type", out.all { alpha(it) == 255 })

            if (type.hasToggle) {
                val toggled = PhotoEffectsDsp.applyEffectToPixels(src, w, h, layer.copy(toggleParam = true))
                assertEquals("Unexpected buffer size for toggled $type", w * h, toggled.size)
                assertTrue("Alpha must stay opaque for toggled $type", toggled.all { alpha(it) == 255 })
            }
        }
    }

    // -------------------------------------------------------------------------
    // Color adjustments, filters & Auto-Enhance tests
    // -------------------------------------------------------------------------

    @Test
    fun colorAdjustmentsAndFilters_applyExpectedTransforms() = runBlocking {
        val identity = PhotoEffectsDsp.buildFilterColorMatrix(PhotoFilterPreset.ORIGINAL, 1f)
        val zeroStrength = PhotoEffectsDsp.buildFilterColorMatrix(PhotoFilterPreset.CYBER, 0f)
        assertArrayEquals(identity, zeroStrength, 1e-5f)

        for (preset in PhotoFilterPreset.entries) {
            assertEquals(20, PhotoEffectsDsp.buildFilterColorMatrix(preset, 0.75f).size)
        }

        val w = 32
        val h = 32
        val pixels = IntArray(w * h) { argb(255, 180, 90, 60) }
        PhotoEffectsDsp.applyAdjustmentsToPixels(
            pixels = pixels,
            width = w,
            height = h,
            adjust = ColorAdjustState(vignette = 0.8f),
            filter = PhotoFilterPreset.MONO_CONTRAST,
            filterStrength = 1f
        )

        val center = pixels[(h / 2) * w + (w / 2)]
        val corner = pixels[0]
        assertEquals("Mono filter should neutralize RGB", red(center), green(center))
        assertEquals("Mono filter should neutralize RGB", green(center), blue(center))
        assertTrue(
            "Vignette should darken corners relative to center (${red(corner)} < ${red(center)})",
            red(corner) < red(center)
        )
    }

    @Test
    fun computeAutoEnhance_liftsDarkLowContrastImage() {
        val w = 32
        val h = 32
        val darkFlat = IntArray(w * h) { i ->
            val v = 35 + (i % 15)
            argb(255, v, v, v)
        }
        val proposal = PhotoEffectsDsp.computeAutoEnhance(darkFlat, w, h)
        assertTrue("Expected positive brightness lift, got ${proposal.brightness}", proposal.brightness > 0.1f)
        assertTrue("Expected positive contrast boost, got ${proposal.contrast}", proposal.contrast > 0.1f)
        assertTrue(PhotoEffectsDsp.computeAutoEnhance(IntArray(0), 0, 0).isDefault)
    }

    // -------------------------------------------------------------------------
    // Photoshop Drop Shadow tests
    // -------------------------------------------------------------------------

    @Test
    fun renderDropShadow_spreadDilatesOpaqueMaskOutward() {
        val w = 32
        val h = 32
        val src = IntArray(w * h) { argb(255, 255, 255, 255) }

        val noSpread = PhotoEffectsDsp.renderDropShadowPixels(
            srcArgb = src,
            width = w,
            height = h,
            shadow = DropShadowStyle(
                enabled = true,
                colorArgb = 0xFF000000.toInt(),
                opacity = 1f,
                angleDeg = 135f,
                distancePx = 10f,
                spreadPercent = 0f,
                sizePx = 16f
            ),
            scaleFactor = 1f
        )
        val highSpread = PhotoEffectsDsp.renderDropShadowPixels(
            srcArgb = src,
            width = w,
            height = h,
            shadow = DropShadowStyle(
                enabled = true,
                colorArgb = 0xFF000000.toInt(),
                opacity = 1f,
                angleDeg = 135f,
                distancePx = 10f,
                spreadPercent = 80f,
                sizePx = 16f
            ),
            scaleFactor = 1f
        )

        assertEquals(noSpread.width, highSpread.width)
        assertEquals(noSpread.height, highSpread.height)

        val denseCountNoSpread = noSpread.pixels.count { alpha(it) >= 200 }
        val denseCountHighSpread = highSpread.pixels.count { alpha(it) >= 200 }
        assertTrue(
            "Spread=80% should dilate opaque core much wider than spread=0% ($denseCountHighSpread > $denseCountNoSpread)",
            denseCountHighSpread > denseCountNoSpread + 500
        )

        // Probe 6px outside the right edge of the original square along its vertical center.
        val probeY = noSpread.padPx + h / 2
        val probeX = noSpread.padPx + w + 6
        val alphaNoSpread = alpha(noSpread.pixels[probeY * noSpread.width + probeX])
        val alphaHighSpread = alpha(highSpread.pixels[probeY * highSpread.width + probeX])
        assertTrue(
            "6px outside silhouette should be far denser with 80% spread ($alphaHighSpread > $alphaNoSpread)",
            alphaHighSpread > alphaNoSpread + 100
        )
    }

    @Test
    fun renderDropShadow_sizeCreatesSmoothFeatheredEdgesWithoutClipping() {
        val w = 48
        val h = 48
        val src = IntArray(w * h) { argb(255, 255, 255, 255) }
        val shadow = DropShadowStyle(
            enabled = true,
            colorArgb = 0xFF1A2B3C.toInt(),
            opacity = 0.8f,
            angleDeg = 135f,
            distancePx = 12f,
            spreadPercent = 0f,
            sizePx = 14f
        )

        val result = PhotoEffectsDsp.renderDropShadowPixels(src, w, h, shadow, scaleFactor = 1f)
        assertEquals(w + result.padPx * 2, result.width)
        assertEquals(h + result.padPx * 2, result.height)

        val featheredCount = result.pixels.count { p -> alpha(p) in 10..190 }
        assertTrue("Expected smooth feathered alpha pixels around silhouette, got $featheredCount", featheredCount > 200)

        // Outer border pixels must stay zero (no canvas clipping).
        for (x in 0 until result.width) {
            assertEquals(0, alpha(result.pixels[x]))
            assertEquals(0, alpha(result.pixels[(result.height - 1) * result.width + x]))
        }
        for (y in 0 until result.height) {
            assertEquals(0, alpha(result.pixels[y * result.width]))
            assertEquals(0, alpha(result.pixels[y * result.width + (result.width - 1)]))
        }

        // Interior shadow core should match requested opacity (~204) and carry requested RGB tint.
        val maxAlpha = result.pixels.maxOf { alpha(it) }
        assertTrue("Max shadow alpha ($maxAlpha) should respect 0.8 opacity (~204)", maxAlpha in 198..206)
        val coloredPixel = result.pixels.first { alpha(it) > 100 }
        assertEquals(0x1A, red(coloredPixel))
        assertEquals(0x2B, green(coloredPixel))
        assertEquals(0x3C, blue(coloredPixel))
    }

    @Test
    fun renderDropShadow_angleAndDistanceComputeAccurateOffsets() {
        val src = IntArray(16) { argb(255, 255, 255, 255) }

        // Photoshop Global Light 135° (top-left light) casts shadow bottom-right (+x, +y).
        val diag = PhotoEffectsDsp.renderDropShadowPixels(
            src,
            4,
            4,
            DropShadowStyle(enabled = true, angleDeg = 135f, distancePx = 10f, sizePx = 4f),
            scaleFactor = 2f
        )
        val expectedDiag = (20.0 / sqrt(2.0)).toFloat()
        assertEquals(expectedDiag, diag.offsetX, 0.05f)
        assertEquals(expectedDiag, diag.offsetY, 0.05f)
        assertEquals(20f, hypot(diag.offsetX, diag.offsetY), 0.05f)

        // 90° (top light) casts straight down (0, +dist).
        val down = PhotoEffectsDsp.renderDropShadowPixels(
            src,
            4,
            4,
            DropShadowStyle(enabled = true, angleDeg = 90f, distancePx = 15f, sizePx = 4f),
            scaleFactor = 1f
        )
        assertEquals(0f, down.offsetX, 0.05f)
        assertEquals(15f, down.offsetY, 0.05f)

        // 0° (right light) casts left (-dist, 0).
        val left = PhotoEffectsDsp.renderDropShadowPixels(
            src,
            4,
            4,
            DropShadowStyle(enabled = true, angleDeg = 0f, distancePx = 12f, sizePx = 4f),
            scaleFactor = 1f
        )
        assertEquals(-12f, left.offsetX, 0.05f)
        assertEquals(0f, left.offsetY, 0.05f)

        // Disabled shadow yields fully transparent buffer without throwing.
        val disabled = PhotoEffectsDsp.renderDropShadowPixels(
            src,
            4,
            4,
            DropShadowStyle(enabled = false, distancePx = 10f, sizePx = 8f)
        )
        assertTrue(disabled.pixels.all { it == 0 })
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private fun createVerticalStepImage(w: Int, h: Int, leftGray: Int, rightGray: Int): IntArray {
        val leftColor = argb(255, leftGray, leftGray, leftGray)
        val rightColor = argb(255, rightGray, rightGray, rightGray)
        return IntArray(w * h) { idx ->
            val x = idx % w
            if (x < w / 2) leftColor else rightColor
        }
    }

    private fun createGradientImage(w: Int, h: Int): IntArray {
        return IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            val r = (x * 255) / (w - 1).coerceAtLeast(1)
            val g = (y * 255) / (h - 1).coerceAtLeast(1)
            val b = ((x + y) * 255) / (w + h - 2).coerceAtLeast(1)
            argb(255, r, g, b)
        }
    }

    private fun createCheckerboardImage(w: Int, h: Int, tile: Int): IntArray {
        val dark = argb(255, 30, 40, 50)
        val light = argb(255, 230, 220, 210)
        return IntArray(w * h) { idx ->
            val x = (idx % w) / tile
            val y = (idx / w) / tile
            if ((x + y) % 2 == 0) dark else light
        }
    }

    private fun argb(a: Int, r: Int, g: Int, b: Int): Int {
        return ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
    }

    private fun alpha(c: Int): Int = (c ushr 24) and 0xFF
    private fun red(c: Int): Int = (c ushr 16) and 0xFF
    private fun green(c: Int): Int = (c ushr 8) and 0xFF
    private fun blue(c: Int): Int = c and 0xFF
}
