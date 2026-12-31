package app.flameproject.gallery.data.editor

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.math.abs

class AnimatedGifCodecTest {

    @Test
    fun isGifStream_detectsGif89aGif87aAndRejectsNonGif() {
        assertTrue(AnimatedGifCodec.isGifStream("GIF89a\u0001\u0000".toByteArray(Charsets.US_ASCII)))
        assertTrue(AnimatedGifCodec.isGifStream("GIF87a\u0001\u0000".toByteArray(Charsets.US_ASCII)))
        assertFalse(AnimatedGifCodec.isGifStream("GIF88a\u0001\u0000".toByteArray(Charsets.US_ASCII)))
        assertFalse(AnimatedGifCodec.isGifStream(byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0x0D, 0x0A)))
        assertFalse(AnimatedGifCodec.isGifStream(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10)))
        assertFalse(AnimatedGifCodec.isGifStream("GIF89".toByteArray(Charsets.US_ASCII)))
        assertFalse(AnimatedGifCodec.isGifStream(ByteArray(0)))
    }

    @Test
    fun encodeAndDecodeRoundTrip_fourFrameAnimatedSyntheticImage() {
        val width = 64
        val height = 48
        val delays = listOf(60, 100, 120, 80)

        val inputFrames = delays.mapIndexed { frameIdx, delay ->
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val color = when {
                        // Top-left solid red patch.
                        x in 2..15 && y in 2..13 -> argb(255, 220, 30, 30)
                        // Top-right solid green patch.
                        x in 46..61 && y in 2..13 -> argb(255, 24, 196, 68)
                        // Bottom-left solid blue patch.
                        x in 2..15 && y in 34..45 -> argb(255, 32, 92, 232)
                        // Moving warm gold square per frame.
                        x in (18 + frameIdx * 7)..(27 + frameIdx * 7) && y in 18..29 ->
                            argb(255, 245, 185, 20)
                        // Smooth 2D gradient background shifted slightly by frame.
                        else -> {
                            val r = ((x * 255) / (width - 1)).coerceIn(0, 255)
                            val g = ((y * 255) / (height - 1)).coerceIn(0, 255)
                            val b = (40 + frameIdx * 55).coerceIn(0, 255)
                            argb(255, r, g, b)
                        }
                    }
                    pixels[y * width + x] = color
                }
            }
            RawGifFrame(width, height, pixels, delay)
        }

        val progressEvents = mutableListOf<Pair<Int, Int>>()
        val encodedStream = ByteArrayOutputStream()
        AnimatedGifCodec.encodeRaw(
            frames = inputFrames,
            output = encodedStream,
            loopCount = 0,
            onFrameEncoded = { current, total -> progressEvents.add(current to total) }
        )

        val encodedBytes = encodedStream.toByteArray()
        assertEquals(listOf(1 to 4, 2 to 4, 3 to 4, 4 to 4), progressEvents)
        assertTrue(AnimatedGifCodec.isGifStream(encodedBytes))
        assertEquals("GIF89a", String(encodedBytes, 0, 6, Charsets.US_ASCII))
        assertTrue(containsAscii(encodedBytes, "NETSCAPE2.0"))
        assertEquals(0x3B.toByte(), encodedBytes.last())

        val decoded = AnimatedGifCodec.decodeRaw(ByteArrayInputStream(encodedBytes))
        assertEquals(width, decoded.width)
        assertEquals(height, decoded.height)
        assertEquals(4, decoded.frames.size)
        assertTrue(decoded.isAnimated)
        assertEquals(360L, decoded.totalDurationMs)
        assertEquals(delays, decoded.frames.map { it.delayMs })

        val sampleCoords = listOf(
            8 to 7,   // Solid red patch
            54 to 7,  // Solid green patch
            8 to 39,  // Solid blue patch
            32 to 24, // Center region
            50 to 38  // Gradient region
        )

        for (frameIdx in inputFrames.indices) {
            val expected = inputFrames[frameIdx].argbPixels
            val actual = decoded.frames[frameIdx].argbPixels
            val movingX = 22 + frameIdx * 7
            val pointsToCheck = sampleCoords + listOf(movingX to 23)

            for ((x, y) in pointsToCheck) {
                val idx = y * width + x
                val exp = expected[idx]
                val act = actual[idx]
                assertEquals("Opaque alpha expected at frame=$frameIdx ($x,$y)", 255, (act ushr 24) and 0xFF)
                assertChannelWithinTolerance("R frame=$frameIdx ($x,$y)", (exp ushr 16) and 0xFF, (act ushr 16) and 0xFF, 12)
                assertChannelWithinTolerance("G frame=$frameIdx ($x,$y)", (exp ushr 8) and 0xFF, (act ushr 8) and 0xFF, 12)
                assertChannelWithinTolerance("B frame=$frameIdx ($x,$y)", exp and 0xFF, act and 0xFF, 12)
            }
        }
    }

    @Test
    fun decodeRaw_preservesTransparencyAndDisposeBackground() {
        val gct = intArrayOf(
            argb(255, 0, 0, 0),     // 0: transparent index
            argb(255, 255, 0, 0),   // 1: red
            argb(255, 0, 255, 0),   // 2: green
            argb(255, 0, 0, 255)    // 3: blue
        )

        // Frame 0: 2x2 sub-frame at (0,0), pixel (1,1) is transparent, DISPOSE_BACKGROUND, 50ms delay.
        val frame0Indices = byteArrayOf(1, 1, 1, 0)
        // Frame 1: 2x2 sub-frame at (2,2), pixel (0,0) is transparent, DISPOSE_BACKGROUND, 0cs -> defaults to 100ms.
        val frame1Indices = byteArrayOf(0, 2, 2, 2)

        val gifBytes = buildHandCraftedGif(
            width = 4,
            height = 4,
            globalColorTable = gct,
            frames = listOf(
                HandCraftedFrame(
                    left = 0, top = 0, width = 2, height = 2,
                    indices = frame0Indices,
                    delayCs = 5,
                    disposal = 2,
                    transparentIndex = 0
                ),
                HandCraftedFrame(
                    left = 2, top = 2, width = 2, height = 2,
                    indices = frame1Indices,
                    delayCs = 0,
                    disposal = 2,
                    transparentIndex = 0
                )
            )
        )

        val decoded = AnimatedGifCodec.decodeRaw(ByteArrayInputStream(gifBytes))
        assertEquals(4, decoded.width)
        assertEquals(4, decoded.height)
        assertEquals(2, decoded.frames.size)
        assertTrue(decoded.isAnimated)
        assertEquals(50, decoded.frames[0].delayMs)
        assertEquals(100, decoded.frames[1].delayMs)

        val f0 = decoded.frames[0].argbPixels
        assertEquals(argb(255, 255, 0, 0), f0[0 * 4 + 0])
        assertEquals(argb(255, 255, 0, 0), f0[0 * 4 + 1])
        assertEquals(argb(255, 255, 0, 0), f0[1 * 4 + 0])
        assertEquals(0x00000000, f0[1 * 4 + 1])
        assertEquals(0x00000000, f0[3 * 4 + 3])

        val f1 = decoded.frames[1].argbPixels
        // Frame 0 area must be cleared to transparent because of DISPOSE_BACKGROUND.
        assertEquals(0x00000000, f1[0 * 4 + 0])
        assertEquals(0x00000000, f1[0 * 4 + 1])
        assertEquals(0x00000000, f1[1 * 4 + 0])
        // Frame 1 area must preserve transparent pixel at (2,2) and opaque green on the rest.
        assertEquals(0x00000000, f1[2 * 4 + 2])
        assertEquals(argb(255, 0, 255, 0), f1[2 * 4 + 3])
        assertEquals(argb(255, 0, 255, 0), f1[3 * 4 + 2])
        assertEquals(argb(255, 0, 255, 0), f1[3 * 4 + 3])
    }

    @Test
    fun decodeRaw_honorsDisposePreviousAndClampsMinimumDelay() {
        val gct = intArrayOf(
            argb(255, 0, 0, 0),     // 0: transparent
            argb(255, 255, 0, 0),   // 1: red
            argb(255, 0, 255, 0),   // 2: green
            argb(255, 0, 0, 255)    // 3: blue
        )

        val gifBytes = buildHandCraftedGif(
            width = 2,
            height = 2,
            globalColorTable = gct,
            frames = listOf(
                // Frame 0: solid blue, DISPOSE_NONE, delayCs = 1 (10ms -> clamped to 20ms).
                HandCraftedFrame(
                    left = 0, top = 0, width = 2, height = 2,
                    indices = byteArrayOf(3, 3, 3, 3),
                    delayCs = 1,
                    disposal = 1,
                    transparentIndex = null
                ),
                // Frame 1: red pixel at (0,0), DISPOSE_PREVIOUS.
                HandCraftedFrame(
                    left = 0, top = 0, width = 1, height = 1,
                    indices = byteArrayOf(1),
                    delayCs = 4,
                    disposal = 3,
                    transparentIndex = null
                ),
                // Frame 2: green pixel at (1,1), DISPOSE_NONE.
                HandCraftedFrame(
                    left = 1, top = 1, width = 1, height = 1,
                    indices = byteArrayOf(2),
                    delayCs = 6,
                    disposal = 1,
                    transparentIndex = null
                )
            )
        )

        val decoded = AnimatedGifCodec.decodeRaw(ByteArrayInputStream(gifBytes))
        assertEquals(3, decoded.frames.size)
        assertEquals(20, decoded.frames[0].delayMs)
        assertEquals(40, decoded.frames[1].delayMs)
        assertEquals(60, decoded.frames[2].delayMs)

        // Frame 1 shows red at (0,0) over blue.
        assertEquals(argb(255, 255, 0, 0), decoded.frames[1].argbPixels[0])
        assertEquals(argb(255, 0, 0, 255), decoded.frames[1].argbPixels[3])

        // Frame 2 must have (0,0) restored to blue from before Frame 1, plus green at (1,1).
        assertEquals(argb(255, 0, 0, 255), decoded.frames[2].argbPixels[0])
        assertEquals(argb(255, 0, 255, 0), decoded.frames[2].argbPixels[3])
    }

    @Test
    fun decodeRaw_deinterlacesFourPassImageAccurately() {
        val gct = intArrayOf(
            argb(255, 10, 10, 10),
            argb(255, 220, 20, 20),
            argb(255, 20, 220, 20),
            argb(255, 20, 20, 220)
        )

        // Logical rows 0..8 map to interlace pass order: 0, 8, 4, 2, 6, 1, 3, 5, 7.
        val expectedColorPerRow = intArrayOf(1, 2, 3, 0, 1, 2, 3, 0, 2)
        val passRowOrder = intArrayOf(0, 8, 4, 2, 6, 1, 3, 5, 7)
        val width = 3
        val height = 9
        val interlacedIndices = ByteArray(width * height)
        for (srcRow in passRowOrder.indices) {
            val logicalY = passRowOrder[srcRow]
            val colorIdx = expectedColorPerRow[logicalY].toByte()
            for (x in 0 until width) {
                interlacedIndices[srcRow * width + x] = colorIdx
            }
        }

        val gifBytes = buildHandCraftedGif(
            width = width,
            height = height,
            globalColorTable = gct,
            frames = listOf(
                HandCraftedFrame(
                    left = 0, top = 0, width = width, height = height,
                    indices = interlacedIndices,
                    delayCs = 10,
                    disposal = 1,
                    transparentIndex = null,
                    interlaced = true
                )
            )
        )

        val decoded = AnimatedGifCodec.decodeRaw(ByteArrayInputStream(gifBytes))
        assertEquals(1, decoded.frames.size)
        assertFalse(decoded.isAnimated)
        val pixels = decoded.frames[0].argbPixels
        for (y in 0 until height) {
            val expectedColor = gct[expectedColorPerRow[y]]
            for (x in 0 until width) {
                assertEquals("Row $y col $x mismatch", expectedColor, pixels[y * width + x])
            }
        }
    }

    @Test
    fun encodeAndDecode_handlesHighEntropyLzwResetDownscalingAndMaxFrames() {
        val width = 160
        val height = 120
        val paletteLevels = intArrayOf(0, 51, 102, 153, 204, 255)
        // 6x6x6 = 216 distinct colors randomized over 19,200 pixels forces multiple 9..12-bit LZW
        // table fills and clear-code resets while allowing exact bit-for-bit pixel verification.
        val frames = List(3) { f ->
            val pixels = IntArray(width * height)
            var state = 0x1234567 + f * 7919
            for (i in pixels.indices) {
                state = state * 1664525 + 1013904223
                val r = paletteLevels[((state ushr 24) and 0xFF) % 6]
                val g = paletteLevels[((state ushr 16) and 0xFF) % 6]
                val b = paletteLevels[((state ushr 8) and 0xFF) % 6]
                pixels[i] = argb(255, r, g, b)
            }
            RawGifFrame(width, height, pixels, 70)
        }

        val out = ByteArrayOutputStream()
        AnimatedGifCodec.encodeRaw(frames, out)
        val bytes = out.toByteArray()

        val decodedFull = AnimatedGifCodec.decodeRaw(ByteArrayInputStream(bytes))
        assertEquals(width, decodedFull.width)
        assertEquals(height, decodedFull.height)
        assertEquals(3, decodedFull.frames.size)
        for (f in frames.indices) {
            assertArrayEquals(
                "Exact pixel match expected after LZW multi-reset round-trip (frame $f)",
                frames[f].argbPixels,
                decodedFull.frames[f].argbPixels
            )
        }

        val decodedScaled = AnimatedGifCodec.decodeRaw(
            input = ByteArrayInputStream(bytes),
            maxFrames = 2,
            maxDimension = 80
        )
        assertEquals(80, decodedScaled.width)
        assertEquals(60, decodedScaled.height)
        assertEquals(2, decodedScaled.frames.size)
    }

    @Test
    fun encodeAndDecode_handlesLarge720pxRichColorFrameWithMedianCut() {
        val width = 720
        val height = 480
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val g = (y * 255) / (height - 1)
            val row = y * width
            for (x in 0 until width) {
                val r = (x * 255) / (width - 1)
                val b = (((x + y) * 255) / (width + height - 2))
                pixels[row + x] = argb(255, r, g, b)
            }
        }

        val out = ByteArrayOutputStream()
        AnimatedGifCodec.encodeRaw(listOf(RawGifFrame(width, height, pixels, 100)), out)
        val decoded = AnimatedGifCodec.decodeRaw(ByteArrayInputStream(out.toByteArray()), maxDimension = 720)

        assertEquals(width, decoded.width)
        assertEquals(height, decoded.height)
        assertEquals(1, decoded.frames.size)
        assertFalse(decoded.isAnimated)

        val actual = decoded.frames[0].argbPixels
        for (y in 16 until height step 64) {
            for (x in 16 until width step 64) {
                val idx = y * width + x
                val exp = pixels[idx]
                val act = actual[idx]
                assertChannelWithinTolerance("R ($x,$y)", (exp ushr 16) and 0xFF, (act ushr 16) and 0xFF, 16)
                assertChannelWithinTolerance("G ($x,$y)", (exp ushr 8) and 0xFF, (act ushr 8) and 0xFF, 16)
                assertChannelWithinTolerance("B ($x,$y)", exp and 0xFF, act and 0xFF, 16)
            }
        }
    }

    @Test
    fun encodeAndDecode_preservesTransparentPixelsRoundTrip() {
        val width = 16
        val height = 16
        val f0Pixels = IntArray(width * height) { 0x00000000 }
        val f1Pixels = IntArray(width * height) { 0x00000000 }
        for (y in 2..6) {
            for (x in 2..6) {
                f0Pixels[y * width + x] = argb(255, 240, 40, 80)
            }
        }
        for (y in 9..13) {
            for (x in 9..13) {
                f1Pixels[y * width + x] = argb(255, 40, 210, 130)
            }
        }

        val out = ByteArrayOutputStream()
        AnimatedGifCodec.encodeRaw(
            listOf(
                RawGifFrame(width, height, f0Pixels, 90),
                RawGifFrame(width, height, f1Pixels, 90)
            ),
            out
        )

        val decoded = AnimatedGifCodec.decodeRaw(ByteArrayInputStream(out.toByteArray()))
        assertEquals(2, decoded.frames.size)
        assertEquals(0x00000000, decoded.frames[0].argbPixels[0])
        assertEquals(argb(255, 240, 40, 80), decoded.frames[0].argbPixels[4 * width + 4])
        assertEquals(0x00000000, decoded.frames[1].argbPixels[4 * width + 4])
        assertEquals(argb(255, 40, 210, 130), decoded.frames[1].argbPixels[11 * width + 11])
    }

    @Test
    fun encodeRaw_decodesCleanlyWithJvmImageIoGifReader() {
        val width = 48
        val height = 36
        val colors = intArrayOf(
            argb(255, 224, 36, 48),
            argb(255, 36, 192, 84),
            argb(255, 42, 104, 228)
        )
        val frames = colors.mapIndexed { idx, color ->
            RawGifFrame(width, height, IntArray(width * height) { color }, 80 + idx * 20)
        }

        val out = ByteArrayOutputStream()
        AnimatedGifCodec.encodeRaw(frames, out)

        val reader = ImageIO.getImageReadersByFormatName("gif").next()
        try {
            ImageIO.createImageInputStream(ByteArrayInputStream(out.toByteArray())).use { iis ->
                reader.input = iis
                assertEquals(3, reader.getNumImages(true))
                for (i in 0 until 3) {
                    val img = reader.read(i)
                    assertEquals(width, img.width)
                    assertEquals(height, img.height)
                    val rgb = img.getRGB(width / 2, height / 2)
                    assertEquals(colors[i], rgb)
                }
            }
        } finally {
            reader.dispose()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun decodeRaw_throwsOnInvalidHeader() {
        AnimatedGifCodec.decodeRaw(ByteArrayInputStream("NOT_A_GIF_FILE".toByteArray(Charsets.US_ASCII)))
    }

    private data class HandCraftedFrame(
        val left: Int,
        val top: Int,
        val width: Int,
        val height: Int,
        val indices: ByteArray,
        val delayCs: Int,
        val disposal: Int,
        val transparentIndex: Int?,
        val interlaced: Boolean = false
    )

    /**
     * Builds a minimal standards-compliant GIF89a using uncompressed literal LZW codes so the
     * decoder is tested independently of the encoder implementation.
     */
    private fun buildHandCraftedGif(
        width: Int,
        height: Int,
        globalColorTable: IntArray,
        frames: List<HandCraftedFrame>
    ): ByteArray {
        val out = ByteArrayOutputStream()
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeU16(out, width)
        writeU16(out, height)
        // GCT flag = 1, 4 entries -> size bits = 1 (2^(1+1) = 4).
        out.write(0x81)
        out.write(0x00)
        out.write(0x00)

        for (i in 0 until 4) {
            val c = globalColorTable[i]
            out.write((c ushr 16) and 0xFF)
            out.write((c ushr 8) and 0xFF)
            out.write(c and 0xFF)
        }

        for (frame in frames) {
            // Graphic Control Extension.
            out.write(0x21)
            out.write(0xF9)
            out.write(4)
            val packed = ((frame.disposal and 0x07) shl 2) or if (frame.transparentIndex != null) 1 else 0
            out.write(packed)
            writeU16(out, frame.delayCs)
            out.write(frame.transparentIndex ?: 0)
            out.write(0)

            // Image Descriptor.
            out.write(0x2C)
            writeU16(out, frame.left)
            writeU16(out, frame.top)
            writeU16(out, frame.width)
            writeU16(out, frame.height)
            out.write(if (frame.interlaced) 0x40 else 0x00)

            // Emit literal 3-bit LZW stream (minCodeSize = 2, clear = 4, EOI = 5) with clear codes
            // inserted before the code width would expand past 3 bits.
            out.write(2)
            val bitOut = ByteArrayOutputStream()
            var bitBuf = 0
            var bitCount = 0
            fun emit3(code: Int) {
                bitBuf = bitBuf or (code shl bitCount)
                bitCount += 3
                while (bitCount >= 8) {
                    bitOut.write(bitBuf and 0xFF)
                    bitBuf = bitBuf ushr 8
                    bitCount -= 8
                }
            }
            emit3(4) // Clear
            var sinceClear = 0
            for (b in frame.indices) {
                if (sinceClear == 2) {
                    emit3(4)
                    sinceClear = 0
                }
                emit3(b.toInt() and 0x03)
                sinceClear++
            }
            emit3(5) // EOI
            if (bitCount > 0) {
                bitOut.write(bitBuf and 0xFF)
            }
            val lzwBytes = bitOut.toByteArray()
            out.write(lzwBytes.size)
            out.write(lzwBytes)
            out.write(0)
        }

        out.write(0x3B)
        return out.toByteArray()
    }

    private fun writeU16(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    private fun argb(a: Int, r: Int, g: Int, b: Int): Int {
        return ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
    }

    private fun assertChannelWithinTolerance(label: String, expected: Int, actual: Int, maxDelta: Int) {
        val delta = abs(expected - actual)
        assertTrue("$label expected=$expected actual=$actual delta=$delta > $maxDelta", delta <= maxDelta)
    }

    private fun containsAscii(bytes: ByteArray, needle: String): Boolean {
        val pattern = needle.toByteArray(Charsets.US_ASCII)
        if (pattern.isEmpty() || bytes.size < pattern.size) return false
        outer@ for (i in 0..(bytes.size - pattern.size)) {
            for (j in pattern.indices) {
                if (bytes[i + j] != pattern[j]) continue@outer
            }
            return true
        }
        return false
    }
}
