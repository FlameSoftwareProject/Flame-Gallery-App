package app.flameproject.gallery.data.editor

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoEditModelsTest {

    @Test
    fun videoMetadata_accountsForQuarterRotations() {
        val landscape = VideoMetadata(durationMs = 5_000L, width = 1920, height = 1080, rotationDegrees = 0)
        assertEquals(1920, landscape.displayWidth)
        assertEquals(1080, landscape.displayHeight)
        assertEquals(16f / 9f, landscape.aspectRatio, 1e-4f)

        val portrait90 = VideoMetadata(durationMs = 5_000L, width = 1920, height = 1080, rotationDegrees = 90)
        assertEquals(1080, portrait90.displayWidth)
        assertEquals(1920, portrait90.displayHeight)
        assertEquals(9f / 16f, portrait90.aspectRatio, 1e-4f)

        val portrait270 = VideoMetadata(durationMs = 5_000L, width = 1920, height = 1080, rotationDegrees = -90)
        assertEquals(1080, portrait270.displayWidth)
        assertEquals(1920, portrait270.displayHeight)

        val upsideDown = VideoMetadata(durationMs = 5_000L, width = 1920, height = 1080, rotationDegrees = 180)
        assertEquals(1920, upsideDown.displayWidth)
        assertEquals(1080, upsideDown.displayHeight)
    }

    @Test
    fun trimClampingAndOutputDuration_respectMinSpanAndSpeed() {
        val defaultImplicitEnd = VideoEditState(sourceDurationMs = 10_000L)
        assertEquals(0L, defaultImplicitEnd.effectiveTrimStartMs)
        assertEquals(10_000L, defaultImplicitEnd.effectiveTrimEndMs)
        assertEquals(10_000L, defaultImplicitEnd.trimmedDurationMs)
        assertEquals(10_000L, defaultImplicitEnd.outputDurationMs)
        assertFalse(defaultImplicitEnd.isTrimmed)
        assertFalse(defaultImplicitEnd.isModified)

        val initial = VideoEditState.initialFor(10_000L)
        assertEquals(0L, initial.effectiveTrimStartMs)
        assertEquals(10_000L, initial.effectiveTrimEndMs)
        assertFalse(initial.isTrimmed)

        val trimmedFast = initial.copy(trimStartMs = 2_000L, trimEndMs = 8_000L, speed = 2f)
        assertTrue(trimmedFast.isTrimmed)
        assertTrue(trimmedFast.hasSpeedChange)
        assertEquals(6_000L, trimmedFast.trimmedDurationMs)
        assertEquals(3_000L, trimmedFast.outputDurationMs)

        val trimmedSlow = initial.copy(trimStartMs = 1_000L, trimEndMs = 3_000L, speed = 0.5f)
        assertEquals(2_000L, trimmedSlow.trimmedDurationMs)
        assertEquals(4_000L, trimmedSlow.outputDurationMs)

        val collapsedMid = initial.copy(trimStartMs = 5_000L, trimEndMs = 5_100L)
        assertEquals(VideoEditState.MIN_TRIM_SPAN_MS, collapsedMid.trimmedDurationMs)
        assertEquals(4_800L, collapsedMid.effectiveTrimStartMs)
        assertEquals(5_100L, collapsedMid.effectiveTrimEndMs)

        val collapsedStart = initial.copy(trimStartMs = 0L, trimEndMs = 100L)
        assertEquals(0L, collapsedStart.effectiveTrimStartMs)
        assertEquals(VideoEditState.MIN_TRIM_SPAN_MS, collapsedStart.effectiveTrimEndMs)
        assertEquals(VideoEditState.MIN_TRIM_SPAN_MS, collapsedStart.trimmedDurationMs)

        val collapsedEnd = initial.copy(trimStartMs = 9_950L, trimEndMs = 10_000L)
        assertEquals(9_700L, collapsedEnd.effectiveTrimStartMs)
        assertEquals(10_000L, collapsedEnd.effectiveTrimEndMs)
        assertEquals(VideoEditState.MIN_TRIM_SPAN_MS, collapsedEnd.trimmedDurationMs)

        val ultraShort = VideoEditState.initialFor(200L)
        assertEquals(0L, ultraShort.effectiveTrimStartMs)
        assertEquals(200L, ultraShort.effectiveTrimEndMs)
        assertEquals(200L, ultraShort.trimmedDurationMs)
        assertFalse(ultraShort.isTrimmed)
    }

    @Test
    fun canFastTransmux_reflectsPipelineRequirements() {
        val base = VideoEditState.initialFor(12_000L)
        val defaultMp4 = VideoSaveOptions()

        assertTrue(base.canFastTransmux(defaultMp4))
        assertTrue(base.copy(trimStartMs = 1_000L, trimEndMs = 9_000L).canFastTransmux(defaultMp4))

        assertFalse(base.canFastTransmux(defaultMp4.copy(format = VideoExportFormat.GIF)))
        assertFalse(base.canFastTransmux(defaultMp4.copy(resolutionCap = VideoResolutionCap.P1080)))
        assertFalse(base.canFastTransmux(defaultMp4.copy(resolutionCap = VideoResolutionCap.P720)))
        assertFalse(base.canFastTransmux(defaultMp4.copy(codec = VideoCodecPreference.H265)))

        assertFalse(base.copy(speed = 1.5f).canFastTransmux(defaultMp4))
        assertFalse(base.copy(muted = true).canFastTransmux(defaultMp4))
        assertFalse(base.copy(volume = 1.5f).canFastTransmux(defaultMp4))
        assertFalse(base.copy(brightness = 0.2f).canFastTransmux(defaultMp4))
        assertFalse(base.copy(filter = PhotoFilterPreset.VIVID).canFastTransmux(defaultMp4))
        assertFalse(
            base.copy(crop = CropTransformState(rotationQuarterTurns = 1)).canFastTransmux(defaultMp4)
        )
        assertFalse(
            base.copy(overlays = listOf(TextLayer(id = 1L, text = "Hello"))).canFastTransmux(defaultMp4)
        )
    }

    @Test
    fun effectiveSaveOptions_enforcesGifCopyAndClampsFps() {
        val state = VideoEditState.initialFor(8_000L)

        val gifRequested = VideoSaveOptions(
            overwriteOriginal = true,
            format = VideoExportFormat.GIF,
            gifFps = 30
        )
        val gifEffective = state.effectiveSaveOptions(gifRequested)
        assertFalse(gifEffective.overwriteOriginal)
        assertEquals(VideoExportFormat.GIF, gifEffective.format)
        assertEquals(VideoSaveOptions.MAX_GIF_FPS, gifEffective.gifFps)

        val gifLowFps = state.effectiveSaveOptions(gifRequested.copy(gifFps = 2))
        assertEquals(VideoSaveOptions.MIN_GIF_FPS, gifLowFps.gifFps)

        val mp4Requested = VideoSaveOptions(
            overwriteOriginal = true,
            format = VideoExportFormat.MP4,
            gifFps = 12
        )
        val mp4Effective = state.effectiveSaveOptions(mp4Requested)
        assertTrue(mp4Effective.overwriteOriginal)
        assertEquals(12, mp4Effective.gifFps)
    }

    @Test
    fun history_supportsUndoRedoResetAndMaxDepth() {
        val h0 = VideoEditHistory.initialFor(10_000L)
        assertFalse(h0.canUndo)
        assertFalse(h0.canRedo)

        val s1 = h0.current.copy(speed = 2f)
        val h1 = h0.push(s1)
        assertTrue(h1.canUndo)
        assertFalse(h1.canRedo)
        assertEquals(2f, h1.current.speed, 1e-4f)

        // Pushing the identical state is a no-op.
        assertEquals(h1, h1.push(s1))

        val s2 = s1.copy(muted = true)
        val h2 = h1.push(s2)
        assertTrue(h2.current.muted)

        val undone = h2.undo()
        assertEquals(s1, undone.current)
        assertTrue(undone.canUndo)
        assertTrue(undone.canRedo)

        val redone = undone.redo()
        assertEquals(s2, redone.current)
        assertFalse(redone.canRedo)

        // New edit after undo clears redo stack.
        val branched = undone.push(s1.copy(filter = PhotoFilterPreset.VINTAGE))
        assertFalse(branched.canRedo)
        assertEquals(PhotoFilterPreset.VINTAGE, branched.current.filter)

        // Soft reset preserves sourceDurationMs and remains undoable.
        val softReset = branched.reset(clearHistory = false)
        assertEquals(10_000L, softReset.current.sourceDurationMs)
        assertFalse(softReset.current.isModified)
        assertTrue(softReset.canUndo)
        assertEquals(PhotoFilterPreset.VINTAGE, softReset.undo().current.filter)

        // Hard reset clears history while preserving sourceDurationMs.
        val hardReset = branched.reset(clearHistory = true)
        assertEquals(10_000L, hardReset.current.sourceDurationMs)
        assertFalse(hardReset.canUndo)
        assertFalse(hardReset.canRedo)
    }

    @Test
    fun computeNormalizedCropNdc_mapsImageCoordinatesToMedia3Ndc() {
        val full = computeNormalizedCropNdc(CropTransformState())
        assertArrayEquals(floatArrayOf(-1f, 1f, -1f, 1f), full, 1e-5f)

        val topLeft = computeNormalizedCropNdc(
            CropTransformState(cropLeft = 0f, cropTop = 0f, cropRight = 0.5f, cropBottom = 0.5f)
        )
        assertArrayEquals(floatArrayOf(-1f, 0f, 0f, 1f), topLeft, 1e-5f)

        val bottomRight = computeNormalizedCropNdc(
            CropTransformState(cropLeft = 0.5f, cropTop = 0.5f, cropRight = 1f, cropBottom = 1f)
        )
        assertArrayEquals(floatArrayOf(0f, 1f, -1f, 0f), bottomRight, 1e-5f)

        val degenerate = computeNormalizedCropNdc(
            CropTransformState(cropLeft = 0.8f, cropTop = 0.8f, cropRight = 0.8f, cropBottom = 0.8f)
        )
        assertTrue(degenerate[1] > degenerate[0])
        assertTrue(degenerate[3] > degenerate[2])
    }

    @Test
    fun buildCombinedColorMatrix4x4_identityAndAdjustmentsMatchDspMath() {
        val identity = buildCombinedColorMatrix4x4(
            filter = PhotoFilterPreset.ORIGINAL,
            filterStrength = 1f,
            brightness = 0f,
            contrast = 0f,
            saturation = 0f
        )
        assertArrayEquals(
            floatArrayOf(
                1f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f,
                0f, 0f, 1f, 0f,
                0f, 0f, 0f, 1f
            ),
            identity,
            1e-6f
        )

        // Brightness increase lifts mid-gray matching PhotoEffectsDsp gain + offset.
        val brightMat = buildCombinedColorMatrix4x4(
            filter = PhotoFilterPreset.ORIGINAL,
            filterStrength = 1f,
            brightness = 0.5f,
            contrast = 0f,
            saturation = 0f
        )
        val brightOut = applyMat4(brightMat, 0.5f, 0.5f, 0.5f)
        val expectedBright = 0.5f * (1f + 0.5f * 0.25f) + (0.5f * 68f) / 255f
        assertEquals(expectedBright, brightOut[0], 1e-5f)
        assertEquals(expectedBright, brightOut[1], 1e-5f)
        assertEquals(expectedBright, brightOut[2], 1e-5f)
        assertTrue(brightOut[0] > 0.5f)

        // Grayscale saturation = -1 produces Rec.601 luminance across all channels.
        val grayMat = buildCombinedColorMatrix4x4(
            filter = PhotoFilterPreset.ORIGINAL,
            filterStrength = 1f,
            brightness = 0f,
            contrast = 0f,
            saturation = -1f
        )
        val grayRed = applyMat4(grayMat, 1f, 0f, 0f)
        assertEquals(0.299f, grayRed[0], 1e-5f)
        assertEquals(0.299f, grayRed[1], 1e-5f)
        assertEquals(0.299f, grayRed[2], 1e-5f)

        // Vivid filter boosts dominant channel and reduces secondary channels.
        val vividMat = buildCombinedColorMatrix4x4(
            filter = PhotoFilterPreset.VIVID,
            filterStrength = 1f,
            brightness = 0f,
            contrast = 0f,
            saturation = 0f
        )
        val vividSample = applyMat4(vividMat, 0.7f, 0.3f, 0.2f)
        val dspM20 = PhotoEffectsDsp.buildFilterColorMatrix(PhotoFilterPreset.VIVID, 1f)
        val expectedR = (dspM20[0] * 0.7f * 255f + dspM20[1] * 0.3f * 255f + dspM20[2] * 0.2f * 255f + dspM20[4]) / 255f
        val expectedG = (dspM20[5] * 0.7f * 255f + dspM20[6] * 0.3f * 255f + dspM20[7] * 0.2f * 255f + dspM20[9]) / 255f
        val expectedB = (dspM20[10] * 0.7f * 255f + dspM20[11] * 0.3f * 255f + dspM20[12] * 0.2f * 255f + dspM20[14]) / 255f
        assertEquals(expectedR, vividSample[0], 1e-5f)
        assertEquals(expectedG, vividSample[1], 1e-5f)
        assertEquals(expectedB, vividSample[2], 1e-5f)
        assertTrue(vividSample[0] - vividSample[1] > 0.7f - 0.3f)

        // Monochrome filter outputs equal RGB channels.
        val monoMat = buildCombinedColorMatrix4x4(
            filter = PhotoFilterPreset.MONO_CONTRAST,
            filterStrength = 1f,
            brightness = 0f,
            contrast = 0f,
            saturation = 0f
        )
        val monoSample = applyMat4(monoMat, 0.8f, 0.4f, 0.2f)
        assertEquals(monoSample[0], monoSample[1], 1e-5f)
        assertEquals(monoSample[1], monoSample[2], 1e-5f)

        // Combined pipeline matches sequential brightness -> contrast -> saturation -> filter.
        val combined = buildCombinedColorMatrix4x4(
            filter = PhotoFilterPreset.WARM_FILM,
            filterStrength = 0.75f,
            brightness = 0.2f,
            contrast = 0.3f,
            saturation = -0.25f
        )
        val combinedOut = applyMat4(combined, 0.6f, 0.45f, 0.3f)
        val step1 = applyMat4(
            buildCombinedColorMatrix4x4(PhotoFilterPreset.ORIGINAL, 1f, 0.2f, 0f, 0f),
            0.6f, 0.45f, 0.3f
        )
        val step2 = applyMat4(
            buildCombinedColorMatrix4x4(PhotoFilterPreset.ORIGINAL, 1f, 0f, 0.3f, 0f),
            step1[0], step1[1], step1[2]
        )
        val step3 = applyMat4(
            buildCombinedColorMatrix4x4(PhotoFilterPreset.ORIGINAL, 1f, 0f, 0f, -0.25f),
            step2[0], step2[1], step2[2]
        )
        val step4 = applyMat4(
            buildCombinedColorMatrix4x4(PhotoFilterPreset.WARM_FILM, 0.75f, 0f, 0f, 0f),
            step3[0], step3[1], step3[2]
        )
        assertArrayEquals(step4, combinedOut, 1e-5f)
    }

    @Test
    fun photoEditFrameConversionAndAnimatedGifDetection_preserveFields() {
        val sticker = StickerLayer(id = 10L, sourceUriString = "content://gif/1", isAnimatedGif = true)
        val state = VideoEditState.initialFor(5_000L).copy(
            brightness = 0.25f,
            contrast = -0.15f,
            saturation = 0.4f,
            filter = PhotoFilterPreset.COOL_FUJI,
            filterStrength = 0.8f,
            crop = CropTransformState(rotationQuarterTurns = 1, flipHorizontal = true),
            overlays = listOf(sticker)
        )
        assertTrue(state.hasAnimatedGifSticker)
        val photoState = state.toPhotoEditStateForFrame()
        assertEquals(0.25f, photoState.adjust.brightness, 1e-5f)
        assertEquals(-0.15f, photoState.adjust.contrast, 1e-5f)
        assertEquals(0.4f, photoState.adjust.saturation, 1e-5f)
        assertEquals(PhotoFilterPreset.COOL_FUJI, photoState.filter)
        assertEquals(0.8f, photoState.filterStrength, 1e-5f)
        assertEquals(state.crop, photoState.crop)
        assertEquals(1, photoState.overlays.size)
        assertTrue(photoState.hasAnimatedGifSticker)
    }

    @Test
    fun exportController_triggersCancelActionWhetherRegisteredBeforeOrAfterCancel() {
        val controller1 = VideoExportController()
        var cancelledCount1 = 0
        controller1.setCancelAction { cancelledCount1++ }
        controller1.cancel()
        controller1.cancel()
        assertTrue(controller1.isCancelled)
        assertEquals(1, cancelledCount1)

        val controller2 = VideoExportController()
        controller2.cancel()
        var cancelledCount2 = 0
        controller2.setCancelAction { cancelledCount2++ }
        assertTrue(controller2.isCancelled)
        assertEquals(1, cancelledCount2)
    }

    private fun applyMat4(m: FloatArray, r: Float, g: Float, b: Float): FloatArray {
        val outR = m[0] * r + m[4] * g + m[8] * b + m[12]
        val outG = m[1] * r + m[5] * g + m[9] * b + m[13]
        val outB = m[2] * r + m[6] * g + m[10] * b + m[14]
        return floatArrayOf(outR, outG, outB)
    }
}
