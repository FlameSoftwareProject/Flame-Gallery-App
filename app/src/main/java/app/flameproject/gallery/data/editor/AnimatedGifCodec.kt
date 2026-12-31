package app.flameproject.gallery.data.editor

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import java.io.BufferedOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.PriorityQueue
import kotlin.math.roundToInt

data class RawGifFrame(
    val width: Int,
    val height: Int,
    val argbPixels: IntArray,
    val delayMs: Int
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RawGifFrame) return false
        return width == other.width &&
            height == other.height &&
            delayMs == other.delayMs &&
            argbPixels.contentEquals(other.argbPixels)
    }

    override fun hashCode(): Int {
        var result = width
        result = 31 * result + height
        result = 31 * result + argbPixels.contentHashCode()
        result = 31 * result + delayMs
        return result
    }
}

data class DecodedRawGif(
    val width: Int,
    val height: Int,
    val frames: List<RawGifFrame>
) {
    val totalDurationMs: Long = frames.sumOf { it.delayMs.toLong() }
    val isAnimated: Boolean = frames.size > 1
}

data class DecodedGifBitmapFrame(
    val bitmap: Bitmap,
    val delayMs: Int
)

data class DecodedGifBitmaps(
    val width: Int,
    val height: Int,
    val frames: List<DecodedGifBitmapFrame>
) {
    val totalDurationMs: Long = frames.sumOf { it.delayMs.toLong() }
    val isAnimated: Boolean = frames.size > 1

    fun frameAt(elapsedMs: Long): Bitmap {
        if (frames.size <= 1 || totalDurationMs <= 0L) {
            return frames.first().bitmap
        }
        val wrapped = ((elapsedMs % totalDurationMs) + totalDurationMs) % totalDurationMs
        var accumulated = 0L
        for (frame in frames) {
            accumulated += frame.delayMs.toLong()
            if (wrapped < accumulated) {
                return frame.bitmap
            }
        }
        return frames.last().bitmap
    }

    fun recycle() {
        for (frame in frames) {
            if (!frame.bitmap.isRecycled) {
                frame.bitmap.recycle()
            }
        }
    }
}

object AnimatedGifCodec {

    private const val BLOCK_EXTENSION = 0x21
    private const val BLOCK_IMAGE_DESCRIPTOR = 0x2C
    private const val BLOCK_TRAILER = 0x3B

    private const val EXT_GRAPHIC_CONTROL = 0xF9
    private const val EXT_APPLICATION = 0xFF

    private const val DISPOSAL_NONE = 1
    private const val DISPOSAL_BACKGROUND = 2
    private const val DISPOSAL_PREVIOUS = 3

    private const val DEFAULT_DELAY_MS = 100
    private const val MIN_DELAY_MS = 20

    private const val MAX_LZW_TABLE_SIZE = 4096
    private const val LZW_HASH_SIZE = 5003
    private const val MAX_LOGICAL_PIXELS = 64_000_000L
    private const val TRANSPARENT_PALETTE_INDEX = 255

    private val INTERLACE_STARTS = intArrayOf(0, 4, 2, 1)
    private val INTERLACE_STEPS = intArrayOf(8, 8, 4, 2)

    private val GIF89A_HEADER = byteArrayOf(
        'G'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(),
        '8'.code.toByte(), '9'.code.toByte(), 'a'.code.toByte()
    )

    private val NETSCAPE_APP_ID = byteArrayOf(
        'N'.code.toByte(), 'E'.code.toByte(), 'T'.code.toByte(),
        'S'.code.toByte(), 'C'.code.toByte(), 'A'.code.toByte(),
        'P'.code.toByte(), 'E'.code.toByte(), '2'.code.toByte(),
        '.'.code.toByte(), '0'.code.toByte()
    )

    fun isGifStream(bytes: ByteArray): Boolean {
        if (bytes.size < 6) return false
        return bytes[0] == 'G'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == '8'.code.toByte() &&
            (bytes[4] == '7'.code.toByte() || bytes[4] == '9'.code.toByte()) &&
            bytes[5] == 'a'.code.toByte()
    }

    fun decodeRaw(
        input: InputStream,
        maxFrames: Int = 90,
        maxDimension: Int = 720
    ): DecodedRawGif {
        val frameLimit = maxFrames.coerceAtLeast(1)
        val reader = GifByteReader(input)

        val header = ByteArray(6)
        if (!reader.readFully(header, 0, 6) || !isGifStream(header)) {
            throw IllegalArgumentException("Invalid GIF header")
        }

        val logicalWidth = reader.readU16()
        val logicalHeight = reader.readU16()
        val lsdPacked = reader.readByte()
        if (logicalWidth <= 0 || logicalHeight <= 0 || lsdPacked < 0) {
            throw IllegalArgumentException("Invalid GIF logical screen descriptor")
        }
        // Skip background color index and pixel aspect ratio.
        if (reader.readByte() < 0 || reader.readByte() < 0) {
            throw IllegalArgumentException("Truncated GIF logical screen descriptor")
        }

        val totalLogicalPixels = logicalWidth.toLong() * logicalHeight.toLong()
        if (totalLogicalPixels > MAX_LOGICAL_PIXELS) {
            throw IllegalArgumentException("GIF dimensions exceed safe memory limit")
        }

        val hasGct = (lsdPacked and 0x80) != 0
        val gctSize = 1 shl ((lsdPacked and 0x07) + 1)
        val globalColorTable = if (hasGct) {
            readColorTable(reader, gctSize)
        } else {
            null
        }

        val (outWidth, outHeight) = computeOutputDimensions(logicalWidth, logicalHeight, maxDimension)
        val needsScale = outWidth != logicalWidth || outHeight != logicalHeight

        val canvas = IntArray(logicalWidth * logicalHeight)
        var previousCanvas: IntArray? = null
        val decodedFrames = ArrayList<RawGifFrame>()

        // Graphic Control Extension state applies only to the next image block.
        var disposalMethod = 0
        var hasTransparency = false
        var transparentIndex = -1
        var delayMs = DEFAULT_DELAY_MS

        val lzwDecoder = LzwDecoder(reader)
        val fallbackColorTable by lazy { IntArray(256) { 0xFF000000.toInt() } }

        while (true) {
            val introducer = reader.readByte()
            if (introducer < 0 || introducer == BLOCK_TRAILER) {
                break
            }

            when (introducer) {
                BLOCK_EXTENSION -> {
                    val label = reader.readByte()
                    if (label < 0) break
                    if (label == EXT_GRAPHIC_CONTROL) {
                        val blockSize = reader.readByte()
                        if (blockSize < 0) break
                        if (blockSize >= 4) {
                            val gcePacked = reader.readByte()
                            val delayCs = reader.readU16()
                            val transIdx = reader.readByte()
                            if (gcePacked < 0 || delayCs < 0 || transIdx < 0) break

                            disposalMethod = (gcePacked ushr 2) and 0x07
                            hasTransparency = (gcePacked and 0x01) != 0
                            transparentIndex = transIdx
                            delayMs = if (delayCs <= 0) {
                                DEFAULT_DELAY_MS
                            } else {
                                (delayCs * 10).coerceAtLeast(MIN_DELAY_MS)
                            }
                            if (blockSize > 4) {
                                reader.skipBytes(blockSize - 4)
                            }
                        } else if (blockSize > 0) {
                            reader.skipBytes(blockSize)
                        }
                        reader.skipSubBlocks()
                    } else {
                        reader.skipSubBlocks()
                    }
                }

                BLOCK_IMAGE_DESCRIPTOR -> {
                    if (decodedFrames.size >= frameLimit) {
                        break
                    }

                    val frameLeft = reader.readU16()
                    val frameTop = reader.readU16()
                    val frameWidth = reader.readU16()
                    val frameHeight = reader.readU16()
                    val imgPacked = reader.readByte()
                    if (frameLeft < 0 || frameTop < 0 || frameWidth < 0 || frameHeight < 0 || imgPacked < 0) {
                        break
                    }

                    val hasLct = (imgPacked and 0x80) != 0
                    val interlaced = (imgPacked and 0x40) != 0
                    val lctSize = 1 shl ((imgPacked and 0x07) + 1)
                    val activeColorTable = if (hasLct) {
                        readColorTable(reader, lctSize)
                    } else {
                        globalColorTable ?: fallbackColorTable
                    }

                    val minCodeSize = reader.readByte()
                    if (minCodeSize < 0) break

                    val framePixelCountLong = frameWidth.toLong() * frameHeight.toLong()
                    if (frameWidth == 0 || frameHeight == 0 ||
                        framePixelCountLong > MAX_LOGICAL_PIXELS ||
                        minCodeSize < 2 || minCodeSize > 11
                    ) {
                        reader.skipSubBlocks()
                        disposalMethod = 0
                        hasTransparency = false
                        transparentIndex = -1
                        delayMs = DEFAULT_DELAY_MS
                        continue
                    }

                    val framePixelCount = framePixelCountLong.toInt()
                    val indices = lzwDecoder.decode(minCodeSize, framePixelCount)

                    if (disposalMethod == DISPOSAL_PREVIOUS) {
                        val backup = previousCanvas
                        if (backup != null && backup.size == canvas.size) {
                            System.arraycopy(canvas, 0, backup, 0, canvas.size)
                        } else {
                            previousCanvas = canvas.copyOf()
                        }
                    }

                    compositeFrame(
                        canvas = canvas,
                        logicalWidth = logicalWidth,
                        logicalHeight = logicalHeight,
                        indices = indices,
                        frameLeft = frameLeft,
                        frameTop = frameTop,
                        frameWidth = frameWidth,
                        frameHeight = frameHeight,
                        interlaced = interlaced,
                        colorTable = activeColorTable,
                        hasTransparency = hasTransparency,
                        transparentIndex = transparentIndex
                    )

                    val framePixels = if (needsScale) {
                        downscaleArgbPremultiplied(canvas, logicalWidth, logicalHeight, outWidth, outHeight)
                    } else {
                        canvas.copyOf()
                    }
                    decodedFrames.add(RawGifFrame(outWidth, outHeight, framePixels, delayMs))

                    when (disposalMethod) {
                        DISPOSAL_BACKGROUND -> {
                            val yStart = frameTop.coerceIn(0, logicalHeight)
                            val yEnd = (frameTop + frameHeight).coerceIn(0, logicalHeight)
                            val xStart = frameLeft.coerceIn(0, logicalWidth)
                            val xEnd = (frameLeft + frameWidth).coerceIn(0, logicalWidth)
                            for (y in yStart until yEnd) {
                                val rowOffset = y * logicalWidth
                                canvas.fill(0, rowOffset + xStart, rowOffset + xEnd)
                            }
                        }

                        DISPOSAL_PREVIOUS -> {
                            val backup = previousCanvas
                            if (backup != null) {
                                System.arraycopy(backup, 0, canvas, 0, canvas.size)
                            }
                        }
                    }

                    disposalMethod = 0
                    hasTransparency = false
                    transparentIndex = -1
                    delayMs = DEFAULT_DELAY_MS
                }

                0x00 -> {
                    // Ignore stray zero-padding bytes between blocks.
                }

                else -> {
                    // Unknown block introducer: stop parsing gracefully.
                    break
                }
            }
        }

        return DecodedRawGif(outWidth, outHeight, decodedFrames)
    }

    fun decodeBitmaps(
        context: Context,
        uri: Uri,
        maxFrames: Int = 90,
        maxDimension: Int = 720
    ): DecodedGifBitmaps? {
        val created = ArrayList<DecodedGifBitmapFrame>()
        return try {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                decodeRaw(stream, maxFrames = maxFrames, maxDimension = maxDimension)
            } ?: return null

            if (raw.frames.isEmpty()) return null

            for (frame in raw.frames) {
                val bitmap = Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888)
                bitmap.setPixels(frame.argbPixels, 0, frame.width, 0, 0, frame.width, frame.height)
                created.add(DecodedGifBitmapFrame(bitmap, frame.delayMs))
            }
            DecodedGifBitmaps(raw.width, raw.height, created)
        } catch (_: Throwable) {
            for (frame in created) {
                if (!frame.bitmap.isRecycled) {
                    frame.bitmap.recycle()
                }
            }
            null
        }
    }

    fun encodeRaw(
        frames: List<RawGifFrame>,
        output: OutputStream,
        loopCount: Int = 0,
        onFrameEncoded: (Int, Int) -> Unit = { _, _ -> }
    ) {
        require(frames.isNotEmpty()) { "Cannot encode an empty GIF frame list" }
        val width = frames[0].width
        val height = frames[0].height
        require(width in 1..65535 && height in 1..65535) {
            "GIF dimensions must be within 1..65535"
        }

        val buffered = BufferedOutputStream(output, 16384)
        writeGifHeaderAndLoop(buffered, width, height, loopCount)

        val workspace = EncodeWorkspace(width, height)
        val total = frames.size
        for (i in 0 until total) {
            val frame = frames[i]
            require(frame.width == width && frame.height == height) {
                "All GIF frames must share the same dimensions ($width x $height)"
            }
            require(frame.argbPixels.size >= width * height) {
                "Frame pixel buffer is smaller than $width x $height"
            }
            encodeSingleFrame(
                out = buffered,
                argbPixels = frame.argbPixels,
                delayMs = frame.delayMs,
                workspace = workspace
            )
            onFrameEncoded(i + 1, total)
        }

        buffered.write(BLOCK_TRAILER)
        buffered.flush()
    }

    fun encodeBitmaps(
        frames: List<Pair<Bitmap, Int>>,
        output: OutputStream,
        loopCount: Int = 0,
        onFrameEncoded: (Int, Int) -> Unit = { _, _ -> }
    ) {
        require(frames.isNotEmpty()) { "Cannot encode an empty bitmap frame list" }
        val width = frames[0].first.width
        val height = frames[0].first.height
        require(width in 1..65535 && height in 1..65535) {
            "GIF dimensions must be within 1..65535"
        }

        val buffered = BufferedOutputStream(output, 16384)
        writeGifHeaderAndLoop(buffered, width, height, loopCount)

        val pixelBuffer = IntArray(width * height)
        val workspace = EncodeWorkspace(width, height)
        val total = frames.size

        for (i in 0 until total) {
            val (bitmap, delayMs) = frames[i]
            require(bitmap.width == width && bitmap.height == height) {
                "All bitmap frames must share the same dimensions ($width x $height)"
            }
            val softwareBitmap = if (bitmap.config == Bitmap.Config.HARDWARE) {
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                null
            }
            try {
                (softwareBitmap ?: bitmap).getPixels(pixelBuffer, 0, width, 0, 0, width, height)
            } finally {
                softwareBitmap?.recycle()
            }
            encodeSingleFrame(
                out = buffered,
                argbPixels = pixelBuffer,
                delayMs = delayMs,
                workspace = workspace
            )
            onFrameEncoded(i + 1, total)
        }

        buffered.write(BLOCK_TRAILER)
        buffered.flush()
    }

    private fun writeGifHeaderAndLoop(
        out: OutputStream,
        width: Int,
        height: Int,
        loopCount: Int
    ) {
        out.write(GIF89A_HEADER)

        // Logical Screen Descriptor: no global color table; each frame writes an optimal 256-color LCT.
        writeU16(out, width)
        writeU16(out, height)
        out.write(0x70)
        out.write(0x00)
        out.write(0x00)

        // Netscape 2.0 Application Extension for looping playback (0 = infinite).
        out.write(BLOCK_EXTENSION)
        out.write(EXT_APPLICATION)
        out.write(11)
        out.write(NETSCAPE_APP_ID)
        out.write(3)
        out.write(1)
        writeU16(out, loopCount.coerceIn(0, 65535))
        out.write(0)
    }

    private fun encodeSingleFrame(
        out: OutputStream,
        argbPixels: IntArray,
        delayMs: Int,
        workspace: EncodeWorkspace
    ) {
        val width = workspace.width
        val height = workspace.height
        val pixelCount = width * height

        var hasTransparency = false
        for (i in 0 until pixelCount) {
            if ((argbPixels[i] ushr 24) < 128) {
                hasTransparency = true
                break
            }
        }

        val maxPaletteColors = if (hasTransparency) 255 else 256
        val paletteCount = buildMedianCutPalette(
            argbPixels = argbPixels,
            pixelCount = pixelCount,
            width = width,
            hasTransparency = hasTransparency,
            maxColors = maxPaletteColors,
            ws = workspace
        )

        val indices = workspace.indexBuffer
        val cache = workspace.rgb555Cache
        cache.fill(-1)

        val palR = workspace.paletteR
        val palG = workspace.paletteG
        val palB = workspace.paletteB

        for (i in 0 until pixelCount) {
            val px = argbPixels[i]
            if (hasTransparency && (px ushr 24) < 128) {
                indices[i] = TRANSPARENT_PALETTE_INDEX.toByte()
            } else {
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                val key = ((r and 0xF8) shl 7) or ((g and 0xF8) shl 2) or (b ushr 3)
                var idx = cache[key]
                if (idx < 0) {
                    idx = findNearestColor(r, g, b, palR, palG, palB, paletteCount)
                    cache[key] = idx
                }
                indices[i] = idx.toByte()
            }
        }

        // Graphic Control Extension.
        val delayCs = (delayMs / 10).coerceIn(2, 65535)
        val gcePacked = if (hasTransparency) {
            (DISPOSAL_BACKGROUND shl 2) or 0x01
        } else {
            (DISPOSAL_NONE shl 2)
        }
        out.write(BLOCK_EXTENSION)
        out.write(EXT_GRAPHIC_CONTROL)
        out.write(4)
        out.write(gcePacked)
        writeU16(out, delayCs)
        out.write(if (hasTransparency) TRANSPARENT_PALETTE_INDEX else 0)
        out.write(0)

        // Image Descriptor with 256-entry Local Color Table.
        out.write(BLOCK_IMAGE_DESCRIPTOR)
        writeU16(out, 0)
        writeU16(out, 0)
        writeU16(out, width)
        writeU16(out, height)
        out.write(0x87)

        // Local Color Table (256 RGB triples = 768 bytes).
        val lctBytes = workspace.lctBytes
        for (i in 0 until 256) {
            val base = i * 3
            if (i < paletteCount) {
                lctBytes[base] = palR[i].toByte()
                lctBytes[base + 1] = palG[i].toByte()
                lctBytes[base + 2] = palB[i].toByte()
            } else {
                lctBytes[base] = 0
                lctBytes[base + 1] = 0
                lctBytes[base + 2] = 0
            }
        }
        out.write(lctBytes, 0, 768)

        // LZW compressed pixel indices (minimum code size = 8).
        writeLzwImageData(out, indices, pixelCount, workspace)
    }

    private fun buildMedianCutPalette(
        argbPixels: IntArray,
        pixelCount: Int,
        width: Int,
        hasTransparency: Boolean,
        maxColors: Int,
        ws: EncodeWorkspace
    ): Int {
        val hist = ws.hist
        val sumR = ws.sumR
        val sumG = ws.sumG
        val sumB = ws.sumB
        val uniqueColors = ws.uniqueColors
        hist.fill(0)

        val step = computeSampleStep(pixelCount, width)
        var uniqueCount = 0
        var i = 0
        while (i < pixelCount) {
            val px = argbPixels[i]
            if (!hasTransparency || (px ushr 24) >= 128) {
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                val key = ((r and 0xF8) shl 7) or ((g and 0xF8) shl 2) or (b ushr 3)
                val prev = hist[key]
                if (prev == 0) {
                    hist[key] = 1
                    sumR[key] = r
                    sumG[key] = g
                    sumB[key] = b
                    uniqueColors[uniqueCount++] = key
                } else {
                    hist[key] = prev + 1
                    sumR[key] += r
                    sumG[key] += g
                    sumB[key] += b
                }
            }
            i += step
        }

        val palR = ws.paletteR
        val palG = ws.paletteG
        val palB = ws.paletteB

        if (uniqueCount == 0) {
            palR[0] = 0
            palG[0] = 0
            palB[0] = 0
            return 1
        }

        if (uniqueCount <= maxColors) {
            for (k in 0 until uniqueCount) {
                val key = uniqueColors[k]
                val c = hist[key]
                palR[k] = (sumR[key] + c / 2) / c
                palG[k] = (sumG[key] + c / 2) / c
                palB[k] = (sumB[key] + c / 2) / c
            }
            return uniqueCount
        }

        val queue = PriorityQueue<ColorBox>(maxColors, compareByDescending { it.priority })
        val completed = ArrayList<ColorBox>(maxColors)
        queue.add(createColorBox(uniqueColors, hist, 0, uniqueCount))

        while (queue.isNotEmpty() && queue.size + completed.size < maxColors) {
            val box = queue.poll() ?: break
            if (!box.canSplit) {
                completed.add(box)
                continue
            }
            val splitIndex = splitColorBox(box, uniqueColors, hist, ws)
            if (splitIndex <= box.start || splitIndex >= box.end) {
                completed.add(box)
                continue
            }
            queue.add(createColorBox(uniqueColors, hist, box.start, splitIndex))
            queue.add(createColorBox(uniqueColors, hist, splitIndex, box.end))
        }

        completed.addAll(queue)

        val count = completed.size.coerceAtMost(maxColors)
        for (p in 0 until count) {
            val box = completed[p]
            var totalR = 0L
            var totalG = 0L
            var totalB = 0L
            var totalW = 0L
            for (idx in box.start until box.end) {
                val key = uniqueColors[idx]
                totalR += sumR[key]
                totalG += sumG[key]
                totalB += sumB[key]
                totalW += hist[key]
            }
            if (totalW > 0L) {
                palR[p] = ((totalR + totalW / 2) / totalW).toInt().coerceIn(0, 255)
                palG[p] = ((totalG + totalW / 2) / totalW).toInt().coerceIn(0, 255)
                palB[p] = ((totalB + totalW / 2) / totalW).toInt().coerceIn(0, 255)
            } else {
                palR[p] = 0
                palG[p] = 0
                palB[p] = 0
            }
        }
        return count
    }

    private fun createColorBox(
        uniqueColors: IntArray,
        hist: IntArray,
        start: Int,
        end: Int
    ): ColorBox {
        var minR = 31
        var maxR = 0
        var minG = 31
        var maxG = 0
        var minB = 31
        var maxB = 0
        var totalWeight = 0

        for (i in start until end) {
            val key = uniqueColors[i]
            val r = (key ushr 10) and 0x1F
            val g = (key ushr 5) and 0x1F
            val b = key and 0x1F
            if (r < minR) minR = r
            if (r > maxR) maxR = r
            if (g < minG) minG = g
            if (g > maxG) maxG = g
            if (b < minB) minB = b
            if (b > maxB) maxB = b
            totalWeight += hist[key]
        }

        return ColorBox(
            start = start,
            end = end,
            rRange = maxR - minR,
            gRange = maxG - minG,
            bRange = maxB - minB,
            totalWeight = totalWeight
        )
    }

    /**
     * Sorts the box slice along its widest RGB555 channel via 32-bucket counting sort and splits
     * at the bucket boundary nearest the weighted median so both child boxes stay non-empty.
     */
    private fun splitColorBox(
        box: ColorBox,
        uniqueColors: IntArray,
        hist: IntArray,
        ws: EncodeWorkspace
    ): Int {
        val shift = when (box.longestAxis) {
            0 -> 10
            1 -> 5
            else -> 0
        }

        val counts = ws.bucketCounts
        val weights = ws.bucketWeights
        val offsets = ws.bucketOffsets
        counts.fill(0)
        weights.fill(0)

        for (i in box.start until box.end) {
            val key = uniqueColors[i]
            val bucket = (key ushr shift) and 0x1F
            counts[bucket]++
            weights[bucket] += hist[key]
        }

        var firstBucket = -1
        var lastBucket = -1
        var offset = 0
        for (b in 0 until 32) {
            offsets[b] = offset
            val c = counts[b]
            if (c > 0) {
                if (firstBucket < 0) firstBucket = b
                lastBucket = b
                offset += c
            }
        }

        val scratch = ws.sortScratch
        for (i in box.start until box.end) {
            val key = uniqueColors[i]
            val bucket = (key ushr shift) and 0x1F
            scratch[offsets[bucket]++] = key
        }
        System.arraycopy(scratch, 0, uniqueColors, box.start, box.end - box.start)

        if (firstBucket < 0 || firstBucket >= lastBucket) {
            return (box.start + box.end) ushr 1
        }

        val halfWeight = box.totalWeight ushr 1
        var accWeight = 0
        var accKeys = 0
        var splitKeys = counts[firstBucket]

        for (b in firstBucket until lastBucket) {
            val c = counts[b]
            if (c == 0) continue
            accKeys += c
            accWeight += weights[b]
            splitKeys = accKeys
            if (accWeight >= halfWeight) {
                break
            }
        }

        return box.start + splitKeys
    }

    private fun computeSampleStep(pixelCount: Int, width: Int): Int {
        if (pixelCount <= 65536) return 1
        var step = pixelCount / 49152
        if (step <= 1) return 1
        while (width > 1 && width % step == 0) {
            step++
        }
        return step
    }

    private fun findNearestColor(
        r: Int,
        g: Int,
        b: Int,
        palR: IntArray,
        palG: IntArray,
        palB: IntArray,
        paletteCount: Int
    ): Int {
        var bestIdx = 0
        var bestDist = Int.MAX_VALUE
        for (i in 0 until paletteCount) {
            val dr = r - palR[i]
            val dg = g - palG[i]
            val db = b - palB[i]
            val dist = dr * dr + dg * dg + db * db
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = i
                if (dist == 0) break
            }
        }
        return bestIdx
    }

    private fun writeLzwImageData(
        out: OutputStream,
        indices: ByteArray,
        pixelCount: Int,
        ws: EncodeWorkspace
    ) {
        val minCodeSize = 8
        val clearCode = 1 shl minCodeSize
        val eoiCode = clearCode + 1

        out.write(minCodeSize)

        val hashKeys = ws.lzwHashKeys
        val hashCodes = ws.lzwHashCodes
        val subBlock = ws.subBlock
        hashKeys.fill(-1)

        var subBlockLen = 0
        var bitBuf = 0
        var bitCount = 0

        fun emitCode(code: Int, codeSize: Int) {
            bitBuf = bitBuf or (code shl bitCount)
            bitCount += codeSize
            while (bitCount >= 8) {
                subBlock[subBlockLen++] = (bitBuf and 0xFF).toByte()
                bitBuf = bitBuf ushr 8
                bitCount -= 8
                if (subBlockLen == 255) {
                    out.write(255)
                    out.write(subBlock, 0, 255)
                    subBlockLen = 0
                }
            }
        }

        var codeSize = minCodeSize + 1
        var maxCode = (1 shl codeSize) - 1
        var nextCode = eoiCode + 1

        emitCode(clearCode, codeSize)

        if (pixelCount > 0) {
            var prefix = indices[0].toInt() and 0xFF
            for (i in 1 until pixelCount) {
                val pixel = indices[i].toInt() and 0xFF
                val combinedKey = (prefix shl 8) or pixel
                var slot = (pixel shl 4) xor prefix
                val stride = if (slot == 0) 1 else LZW_HASH_SIZE - slot

                var foundCode = -1
                while (true) {
                    val existing = hashKeys[slot]
                    if (existing == combinedKey) {
                        foundCode = hashCodes[slot]
                        break
                    }
                    if (existing == -1) {
                        break
                    }
                    slot -= stride
                    if (slot < 0) slot += LZW_HASH_SIZE
                }

                if (foundCode >= 0) {
                    prefix = foundCode
                } else {
                    emitCode(prefix, codeSize)
                    if (nextCode < MAX_LZW_TABLE_SIZE) {
                        hashKeys[slot] = combinedKey
                        hashCodes[slot] = nextCode
                        if (nextCode > maxCode) {
                            codeSize++
                            maxCode = (1 shl codeSize) - 1
                        }
                        nextCode++
                    } else {
                        emitCode(clearCode, codeSize)
                        hashKeys.fill(-1)
                        nextCode = eoiCode + 1
                        codeSize = minCodeSize + 1
                        maxCode = (1 shl codeSize) - 1
                    }
                    prefix = pixel
                }
            }
            emitCode(prefix, codeSize)
            if (nextCode > maxCode && nextCode < MAX_LZW_TABLE_SIZE) {
                codeSize++
            }
        }

        emitCode(eoiCode, codeSize)

        if (bitCount > 0) {
            subBlock[subBlockLen++] = (bitBuf and 0xFF).toByte()
        }
        if (subBlockLen > 0) {
            out.write(subBlockLen)
            out.write(subBlock, 0, subBlockLen)
        }
        out.write(0)
    }

    private fun readColorTable(reader: GifByteReader, entryCount: Int): IntArray {
        val raw = ByteArray(entryCount * 3)
        reader.readFully(raw, 0, raw.size)
        val table = IntArray(256) { 0xFF000000.toInt() }
        val limit = entryCount.coerceAtMost(256)
        for (i in 0 until limit) {
            val base = i * 3
            val r = raw[base].toInt() and 0xFF
            val g = raw[base + 1].toInt() and 0xFF
            val b = raw[base + 2].toInt() and 0xFF
            table[i] = 0xFF000000.toInt() or (r shl 16) or (g shl 8) or b
        }
        return table
    }

    private fun compositeFrame(
        canvas: IntArray,
        logicalWidth: Int,
        logicalHeight: Int,
        indices: ByteArray,
        frameLeft: Int,
        frameTop: Int,
        frameWidth: Int,
        frameHeight: Int,
        interlaced: Boolean,
        colorTable: IntArray,
        hasTransparency: Boolean,
        transparentIndex: Int
    ) {
        fun drawRow(srcRow: Int, destFrameY: Int) {
            val canvasY = frameTop + destFrameY
            if (canvasY !in 0 until logicalHeight) return
            val canvasRow = canvasY * logicalWidth
            val srcOffset = srcRow * frameWidth
            for (x in 0 until frameWidth) {
                val canvasX = frameLeft + x
                if (canvasX in 0 until logicalWidth) {
                    val colorIdx = indices[srcOffset + x].toInt() and 0xFF
                    if (!hasTransparency || colorIdx != transparentIndex) {
                        canvas[canvasRow + canvasX] = colorTable[colorIdx]
                    }
                }
            }
        }

        if (!interlaced) {
            for (y in 0 until frameHeight) {
                drawRow(srcRow = y, destFrameY = y)
            }
        } else {
            var srcRow = 0
            for (pass in 0 until 4) {
                var y = INTERLACE_STARTS[pass]
                val step = INTERLACE_STEPS[pass]
                while (y < frameHeight && srcRow < frameHeight) {
                    drawRow(srcRow = srcRow, destFrameY = y)
                    srcRow++
                    y += step
                }
            }
        }
    }

    private fun computeOutputDimensions(
        width: Int,
        height: Int,
        maxDimension: Int
    ): Pair<Int, Int> {
        if (maxDimension <= 0 || (width <= maxDimension && height <= maxDimension)) {
            return width to height
        }
        val scale = maxDimension.toFloat() / maxOf(width, height).toFloat()
        val outW = (width * scale).roundToInt().coerceAtLeast(1)
        val outH = (height * scale).roundToInt().coerceAtLeast(1)
        return outW to outH
    }

    private fun downscaleArgbPremultiplied(
        src: IntArray,
        srcW: Int,
        srcH: Int,
        dstW: Int,
        dstH: Int
    ): IntArray {
        val dst = IntArray(dstW * dstH)
        for (dy in 0 until dstH) {
            val sy0 = (dy * srcH) / dstH
            val sy1 = (((dy + 1) * srcH) / dstH).coerceAtLeast(sy0 + 1).coerceAtMost(srcH)
            val dstRow = dy * dstW
            for (dx in 0 until dstW) {
                val sx0 = (dx * srcW) / dstW
                val sx1 = (((dx + 1) * srcW) / dstW).coerceAtLeast(sx0 + 1).coerceAtMost(srcW)
                var sumA = 0L
                var sumR = 0L
                var sumG = 0L
                var sumB = 0L
                var count = 0
                for (sy in sy0 until sy1) {
                    val srcRow = sy * srcW
                    for (sx in sx0 until sx1) {
                        val px = src[srcRow + sx]
                        val a = (px ushr 24) and 0xFF
                        if (a > 0) {
                            sumA += a
                            sumR += ((px ushr 16) and 0xFF) * a
                            sumG += ((px ushr 8) and 0xFF) * a
                            sumB += (px and 0xFF) * a
                        }
                        count++
                    }
                }
                val outA = ((sumA + count / 2) / count).toInt().coerceIn(0, 255)
                dst[dstRow + dx] = if (outA == 0 || sumA == 0L) {
                    0
                } else {
                    val outR = ((sumR + sumA / 2) / sumA).toInt().coerceIn(0, 255)
                    val outG = ((sumG + sumA / 2) / sumA).toInt().coerceIn(0, 255)
                    val outB = ((sumB + sumA / 2) / sumA).toInt().coerceIn(0, 255)
                    (outA shl 24) or (outR shl 16) or (outG shl 8) or outB
                }
            }
        }
        return dst
    }

    private fun writeU16(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    private class ColorBox(
        val start: Int,
        val end: Int,
        val rRange: Int,
        val gRange: Int,
        val bRange: Int,
        val totalWeight: Int
    ) {
        val canSplit: Boolean
            get() = end - start > 1 && (rRange > 0 || gRange > 0 || bRange > 0)

        val longestAxis: Int
            get() = when {
                rRange >= gRange && rRange >= bRange -> 0
                gRange >= bRange -> 1
                else -> 2
            }

        val priority: Long
            get() {
                val maxRange = maxOf(rRange, gRange, bRange).toLong()
                val volume = (rRange + 1L) * (gRange + 1L) * (bRange + 1L)
                val clampedWeight = totalWeight.coerceIn(0, 0xFFFF).toLong()
                return (maxRange shl 32) or (volume shl 16) or clampedWeight
            }
    }

    private class EncodeWorkspace(val width: Int, val height: Int) {
        val hist = IntArray(32768)
        val sumR = IntArray(32768)
        val sumG = IntArray(32768)
        val sumB = IntArray(32768)
        val uniqueColors = IntArray(32768)
        val sortScratch = IntArray(32768)
        val bucketCounts = IntArray(32)
        val bucketWeights = IntArray(32)
        val bucketOffsets = IntArray(32)
        val paletteR = IntArray(256)
        val paletteG = IntArray(256)
        val paletteB = IntArray(256)
        val lctBytes = ByteArray(768)
        val rgb555Cache = IntArray(32768)
        val indexBuffer = ByteArray(width * height)
        val lzwHashKeys = IntArray(LZW_HASH_SIZE)
        val lzwHashCodes = IntArray(LZW_HASH_SIZE)
        val subBlock = ByteArray(255)
    }

    private class GifByteReader(private val input: InputStream) {
        private val buffer = ByteArray(8192)
        private var pos = 0
        private var limit = 0

        fun readByte(): Int {
            if (pos >= limit) {
                limit = input.read(buffer, 0, buffer.size)
                pos = 0
                if (limit <= 0) return -1
            }
            return buffer[pos++].toInt() and 0xFF
        }

        fun readU16(): Int {
            val lo = readByte()
            val hi = readByte()
            if (lo < 0 || hi < 0) return -1
            return lo or (hi shl 8)
        }

        fun readFully(dst: ByteArray, offset: Int, length: Int): Boolean {
            var remaining = length
            var dstPos = offset
            while (remaining > 0) {
                if (pos >= limit) {
                    limit = input.read(buffer, 0, buffer.size)
                    pos = 0
                    if (limit <= 0) return false
                }
                val chunk = minOf(remaining, limit - pos)
                System.arraycopy(buffer, pos, dst, dstPos, chunk)
                pos += chunk
                dstPos += chunk
                remaining -= chunk
            }
            return true
        }

        fun skipBytes(count: Int) {
            var remaining = count
            while (remaining > 0) {
                if (pos >= limit) {
                    limit = input.read(buffer, 0, buffer.size)
                    pos = 0
                    if (limit <= 0) return
                }
                val chunk = minOf(remaining, limit - pos)
                pos += chunk
                remaining -= chunk
            }
        }

        fun skipSubBlocks() {
            while (true) {
                val blockSize = readByte()
                if (blockSize <= 0) return
                skipBytes(blockSize)
            }
        }
    }

    private class LzwDecoder(private val reader: GifByteReader) {
        private val prefix = IntArray(MAX_LZW_TABLE_SIZE)
        private val suffix = ByteArray(MAX_LZW_TABLE_SIZE)
        private val pixelStack = ByteArray(MAX_LZW_TABLE_SIZE + 1)
        private val subBlock = ByteArray(256)

        fun decode(minCodeSize: Int, pixelCount: Int): ByteArray {
            val out = ByteArray(pixelCount)
            val clearCode = 1 shl minCodeSize
            val eoiCode = clearCode + 1

            for (i in 0 until clearCode) {
                prefix[i] = 0
                suffix[i] = i.toByte()
            }

            var available = eoiCode + 1
            var codeSize = minCodeSize + 1
            var codeMask = (1 shl codeSize) - 1

            var subBlockCount = 0
            var subBlockPos = 0
            var reachedTerminator = false

            var datum = 0
            var bits = 0
            var oldCode = -1
            var first = 0
            var top = 0
            var outPos = 0

            while (outPos < pixelCount) {
                if (top == 0) {
                    while (bits < codeSize) {
                        if (subBlockPos >= subBlockCount) {
                            val nextSize = reader.readByte()
                            if (nextSize <= 0) {
                                reachedTerminator = true
                                break
                            }
                            if (!reader.readFully(subBlock, 0, nextSize)) {
                                reachedTerminator = true
                                break
                            }
                            subBlockCount = nextSize
                            subBlockPos = 0
                        }
                        datum = datum or ((subBlock[subBlockPos++].toInt() and 0xFF) shl bits)
                        bits += 8
                    }
                    if (bits < codeSize) break

                    var code = datum and codeMask
                    datum = datum ushr codeSize
                    bits -= codeSize

                    if (code == clearCode) {
                        codeSize = minCodeSize + 1
                        codeMask = (1 shl codeSize) - 1
                        available = eoiCode + 1
                        oldCode = -1
                        continue
                    }
                    if (code == eoiCode || code > available) {
                        break
                    }
                    if (oldCode == -1) {
                        if (code >= clearCode) break
                        pixelStack[top++] = suffix[code]
                        oldCode = code
                        first = code
                        continue
                    }

                    val inCode = code
                    if (code == available) {
                        pixelStack[top++] = first.toByte()
                        code = oldCode
                    }
                    while (code >= clearCode) {
                        if (top >= MAX_LZW_TABLE_SIZE) break
                        pixelStack[top++] = suffix[code]
                        code = prefix[code]
                    }
                    if (code >= clearCode) break

                    first = suffix[code].toInt() and 0xFF
                    pixelStack[top++] = first.toByte()

                    if (available < MAX_LZW_TABLE_SIZE) {
                        prefix[available] = oldCode
                        suffix[available] = first.toByte()
                        available++
                        if ((available and codeMask) == 0 && available < MAX_LZW_TABLE_SIZE) {
                            codeSize++
                            codeMask = (1 shl codeSize) - 1
                        }
                    }
                    oldCode = inCode
                }

                out[outPos++] = pixelStack[--top]
            }

            if (!reachedTerminator) {
                reader.skipSubBlocks()
            }
            return out
        }
    }
}
