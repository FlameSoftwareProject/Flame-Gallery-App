package app.flameproject.gallery.ui.screens.editor

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.flameproject.gallery.R
import app.flameproject.gallery.data.editor.BrushMode
import app.flameproject.gallery.data.editor.BrushStroke
import app.flameproject.gallery.data.editor.ColorAdjustState
import app.flameproject.gallery.data.editor.CropAspectPreset
import app.flameproject.gallery.data.editor.CropTransformState
import app.flameproject.gallery.data.editor.EffectCategory
import app.flameproject.gallery.data.editor.EffectLayer
import app.flameproject.gallery.data.editor.ExportFormat
import app.flameproject.gallery.data.editor.LoadedStickerAsset
import app.flameproject.gallery.data.editor.NormalizedPoint
import app.flameproject.gallery.data.editor.OverlayLayer
import app.flameproject.gallery.data.editor.PhotoEditExporter
import app.flameproject.gallery.data.editor.PhotoEditHistory
import app.flameproject.gallery.data.editor.PhotoEditRenderer
import app.flameproject.gallery.data.editor.PhotoEditState
import app.flameproject.gallery.data.editor.PhotoEffectsDsp
import app.flameproject.gallery.data.editor.PhotoExportResult
import app.flameproject.gallery.data.editor.PhotoFilterPreset
import app.flameproject.gallery.data.editor.PhotoSaveOptions
import app.flameproject.gallery.data.editor.ShapeKind
import app.flameproject.gallery.data.editor.ShapeLayer
import app.flameproject.gallery.data.editor.StickerLayer
import app.flameproject.gallery.data.editor.TextLayer
import app.flameproject.gallery.data.editor.loadStickerAsset
import app.flameproject.gallery.data.media.MediaItem
import app.flameproject.gallery.ui.motion.AppMotion
import app.flameproject.gallery.ui.motion.bounceClickable
import app.flameproject.gallery.ui.theme.AppShapes
import app.flameproject.gallery.ui.theme.animatedUniformShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val PREVIEW_MAX_DIMENSION = 1280
private const val SCRUB_MAX_DIMENSION = 640
private const val FILTER_THUMB_DIMENSION = 160
private const val MIN_CROP_NORM = 0.12f
private const val GIF_PREVIEW_TICK_MS = 66L

private data class BaseRenderRequest(
    val source: Bitmap,
    val state: PhotoEditState,
    val straightenDeg: Float,
    val quarterTurns: Int,
    val flipHorizontal: Boolean,
    val flipVertical: Boolean
)

private data class StageTransformAnimEvent(
    val nonce: Long,
    val startRotZ: Float = 0f,
    val startFlipY: Float = 0f,
    val startFlipX: Float = 0f,
    val swappedOrientation: Boolean = false
)

private data class OverlayRenderRequest(
    val base: Bitmap,
    val overlays: List<OverlayLayer>,
    val selectedOverlayId: Long?,
    val assets: Map<String, LoadedStickerAsset>,
    val frameTimeMs: Long,
    val fastProxy: Boolean
)

private data class PreparedOverlayLayers(
    val belowBitmap: Bitmap,
    val selectedLayerId: Long?,
    val selectedLayerOrigin: OverlayLayer?,
    val selectedBitmap: Bitmap?,
    val aboveBitmap: Bitmap?
)

private data class LiveOverlayTransform(
    val layerId: Long,
    val originLayer: OverlayLayer,
    val currentLayer: OverlayLayer,
    val dxNorm: Float = 0f,
    val dyNorm: Float = 0f,
    val zoomFactor: Float = 1f,
    val rotationDeltaDeg: Float = 0f,
    val awaitingCommitBake: Boolean = false
)

private enum class EditorDrawerState {
    COLLAPSED,
    COMPACT,
    EXPANDED
}

private enum class CropDragHandle {
    NONE,
    MOVE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT,
    RIGHT,
    TOP,
    BOTTOM
}

@Composable
fun PhotoEditorScreen(
    item: MediaItem,
    onDismiss: () -> Unit,
    onSaved: (PhotoExportResult.Success) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val activity = remember(view, context) {
        view.context.findActivity() ?: context.findActivity()
    }
    val snackbarHostState = remember { SnackbarHostState() }

    DisposableEffect(activity, view) {
        val window = activity?.window
        val controller = if (window != null && !view.isInEditMode) {
            WindowCompat.getInsetsController(window, view)
        } else {
            null
        }
        val prevLightStatus = controller?.isAppearanceLightStatusBars
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (controller != null && prevLightStatus != null && prevLightNav != null) {
                controller.isAppearanceLightStatusBars = prevLightStatus
                controller.isAppearanceLightNavigationBars = prevLightNav
            }
        }
    }

    val baseScheme = MaterialTheme.colorScheme
    val editorScheme = remember(baseScheme) { buildEditorDarkColorScheme(baseScheme) }

    // Core edit history & live preview draft
    var history by remember(item.id) { mutableStateOf(PhotoEditHistory()) }
    var draftState by remember(item.id) { mutableStateOf<PhotoEditState?>(null) }
    val activeState = draftState ?: history.current

    var nextId by remember(item.id) { mutableLongStateOf(1L) }
    fun allocateId(): Long {
        val id = nextId
        nextId += 1L
        return id
    }

    fun previewEdit(next: PhotoEditState) {
        draftState = next
    }

    fun commitEdit(next: PhotoEditState) {
        draftState = null
        history = history.push(next)
    }

    // Tool & inspector UI state
    var activeTab by remember(item.id) { mutableStateOf(EditorToolTab.ADJUST) }
    var drawerState by remember(item.id) { mutableStateOf(EditorDrawerState.COMPACT) }
    var selectedAdjustParam by remember(item.id) { mutableStateOf(AdjustParam.BRIGHTNESS) }
    var selectedEffectCategory by remember(item.id) { mutableStateOf(EffectCategory.BLUR) }
    var selectedEffectId by remember(item.id) { mutableStateOf<Long?>(null) }
    var markupSubMode by remember(item.id) { mutableStateOf(MarkupSubMode.BRUSH) }
    var brushMode by remember(item.id) { mutableStateOf(BrushMode.PEN) }
    var brushColorArgb by remember(item.id) { mutableIntStateOf(0xFFFF5252.toInt()) }
    var brushWidthNorm by remember(item.id) { mutableFloatStateOf(0.016f) }
    var mosaicBlockSizeNorm by remember(item.id) { mutableFloatStateOf(0.025f) }
    var selectedOverlayId by remember(item.id) { mutableStateOf<Long?>(null) }
    var showShadowInspector by remember(item.id) { mutableStateOf(false) }
    var comparingOriginal by remember(item.id) { mutableStateOf(false) }

    // Dialogs & save sheet state
    var showTextDialog by remember { mutableStateOf(false) }
    var editingTextLayer by remember { mutableStateOf<TextLayer?>(null) }
    var showSaveSheet by remember { mutableStateOf(false) }
    var lastSaveOptions by remember { mutableStateOf(PhotoSaveOptions()) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showResetAllDialog by remember { mutableStateOf(false) }

    // Export progress & scoped storage consent
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var exportIsGif by remember { mutableStateOf(false) }
    var pendingExportOptions by remember { mutableStateOf<PhotoSaveOptions?>(null) }

    // Decoded source bitmaps, scrub proxy, thumbnails, sticker assets, and current render outputs
    var isLoadingSource by remember(item.id) { mutableStateOf(true) }
    var loadFailed by remember(item.id) { mutableStateOf(false) }
    var previewSourceBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    var scrubSourceBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    var filterThumbSource by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    val filterThumbnails = remember(item.id) { mutableStateMapOf<PhotoFilterPreset, Bitmap>() }
    val stickerAssets = remember(item.id) { mutableStateMapOf<String, LoadedStickerAsset>() }
    var stickerAssetsVersion by remember(item.id) { mutableIntStateOf(0) }

    var baseWithStrokesBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    var baseRenderedStraightenDeg by remember(item.id) { mutableFloatStateOf(0f) }
    var stageTransformAnim by remember(item.id) { mutableStateOf<StageTransformAnimEvent?>(null) }
    var preparedOverlays by remember(item.id) { mutableStateOf<PreparedOverlayLayers?>(null) }

    // GPU-driven live transform states for zero-lag straighten and overlay manipulation
    var liveStraightenDeg by remember(item.id) { mutableStateOf<Float?>(null) }
    var liveStraightenAwaitingBake by remember(item.id) { mutableStateOf(false) }
    var liveOverlayTransform by remember(item.id) { mutableStateOf<LiveOverlayTransform?>(null) }

    val baseRenderChannel = remember(item.id) { Channel<BaseRenderRequest>(Channel.CONFLATED) }
    val overlayRenderChannel = remember(item.id) { Channel<OverlayRenderRequest>(Channel.CONFLATED) }

    // Drop bitmap references on dispose; NativeAllocationRegistry frees native buffers safely once
    // Compose RenderThread and any in-flight background renders release their local references.
    DisposableEffect(item.id) {
        onDispose {
            baseRenderChannel.close()
            overlayRenderChannel.close()
            previewSourceBitmap = null
            scrubSourceBitmap = null
            filterThumbSource = null
            baseWithStrokesBitmap = null
            preparedOverlays = null
            filterThumbnails.clear()
            stickerAssets.clear()
        }
    }

    // Keep selection coherent after Undo / Redo / Reset
    LaunchedEffect(activeState.overlays) {
        if (selectedOverlayId != null && activeState.overlays.none { it.id == selectedOverlayId }) {
            selectedOverlayId = null
            showShadowInspector = false
            liveOverlayTransform = null
        }
    }
    LaunchedEffect(activeState.effects) {
        if (selectedEffectId != null && activeState.effects.none { it.id == selectedEffectId }) {
            selectedEffectId = activeState.effects.lastOrNull()?.id
        }
    }
    LaunchedEffect(activeTab, selectedOverlayId) {
        if (activeTab !in setOf(EditorToolTab.MARKUP, EditorToolTab.STICKERS, EditorToolTab.TEXT)) {
            showShadowInspector = false
        }
    }

    // Decode upright preview, fast scrub proxy, and filter thumbnail source
    LaunchedEffect(item.id, item.uri) {
        isLoadingSource = true
        loadFailed = false
        val triple = withContext(Dispatchers.IO) {
            val preview = PhotoEditRenderer.decodeUprightBitmap(context, item.uri, PREVIEW_MAX_DIMENSION)
            if (preview == null) {
                Triple(null, null, null)
            } else {
                val scrub = scaleDownForProxy(preview, SCRUB_MAX_DIMENSION)
                val thumb = scaleDownForProxy(scrub, FILTER_THUMB_DIMENSION)
                Triple(preview, scrub, thumb)
            }
        }
        previewSourceBitmap = triple.first
        scrubSourceBitmap = triple.second
        filterThumbSource = triple.third
        loadFailed = triple.first == null
        isLoadingSource = false
    }

    // Generate real filter preview thumbnails once small source is available
    LaunchedEffect(filterThumbSource) {
        val small = filterThumbSource ?: return@LaunchedEffect
        for (preset in PhotoFilterPreset.entries) {
            if (!isActive || small.isRecycled) break
            val rendered = PhotoEditRenderer.renderFilterThumbnail(small, preset)
            filterThumbnails[preset] = rendered
        }
    }

    // Persistent conflated worker for base + strokes rendering (never cancels in-flight frames)
    LaunchedEffect(item.id) {
        var lastTurns: Int? = null
        var lastFlipH: Boolean? = null
        var lastFlipV: Boolean? = null
        var animNonce = 0L

        for (req in baseRenderChannel) {
            if (req.source.isRecycled) continue
            try {
                val rendered = PhotoEditRenderer.renderBaseWithStrokes(req.source, req.state)
                val prevTurns = lastTurns
                val prevFlipH = lastFlipH
                val prevFlipV = lastFlipV

                var nextAnim: StageTransformAnimEvent? = null
                if (prevTurns != null && prevFlipH != null && prevFlipV != null) {
                    val deltaTurns = req.quarterTurns - prevTurns
                    val flipHChanged = req.flipHorizontal != prevFlipH
                    val flipVChanged = req.flipVertical != prevFlipV
                    if (deltaTurns != 0 || flipHChanged || flipVChanged) {
                        val wrappedTurns = ((deltaTurns % 4) + 6) % 4 - 2
                        val flipParity = if (req.flipHorizontal xor req.flipVertical) -1f else 1f
                        val startRotZ = if (wrappedTurns != 0) {
                            -wrappedTurns * 90f * flipParity
                        } else {
                            0f
                        }
                        val startFlipY = if (flipHChanged) {
                            if (req.flipHorizontal) -180f else 180f
                        } else {
                            0f
                        }
                        val startFlipX = if (flipVChanged) {
                            if (req.flipVertical) 180f else -180f
                        } else {
                            0f
                        }
                        animNonce += 1L
                        nextAnim = StageTransformAnimEvent(
                            nonce = animNonce,
                            startRotZ = startRotZ,
                            startFlipY = startFlipY,
                            startFlipX = startFlipX,
                            swappedOrientation = (abs(deltaTurns) % 2) == 1
                        )
                    }
                }
                lastTurns = req.quarterTurns
                lastFlipH = req.flipHorizontal
                lastFlipV = req.flipVertical

                if (nextAnim != null) {
                    stageTransformAnim = nextAnim
                }
                baseWithStrokesBitmap = rendered
                baseRenderedStraightenDeg = req.straightenDeg
                if (liveStraightenAwaitingBake &&
                    abs(req.straightenDeg - (liveStraightenDeg ?: req.straightenDeg)) < 0.05f
                ) {
                    liveStraightenDeg = null
                    liveStraightenAwaitingBake = false
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Keep last valid preview frame on transient render errors.
            }
        }
    }

    // Persistent conflated worker for layered overlay compositing (isolates selected layer for GPU drag)
    LaunchedEffect(item.id) {
        for (req in overlayRenderChannel) {
            if (req.base.isRecycled) continue
            try {
                val prepared = withContext(Dispatchers.Default) {
                    buildPreparedOverlayLayers(req)
                }
                if (prepared != null) {
                    preparedOverlays = prepared
                    val live = liveOverlayTransform
                    if (live != null && live.awaitingCommitBake &&
                        (prepared.selectedLayerId != live.layerId ||
                            prepared.selectedLayerOrigin == live.currentLayer)
                    ) {
                        liveOverlayTransform = null
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Keep last valid overlay composite on transient render errors.
            }
        }
    }

    // Enqueue base + strokes render (uses 640px proxy during slider drags, crisp 1280px when idle)
    val isCropMode = activeTab == EditorToolTab.CROP
    val effectiveCropForBase = remember(activeState.crop, isCropMode) {
        if (isCropMode) {
            activeState.crop.copy(
                cropLeft = 0f,
                cropTop = 0f,
                cropRight = 1f,
                cropBottom = 1f
            )
        } else {
            activeState.crop
        }
    }
    val effectiveStrokesForBase = remember(activeState.strokes, isCropMode) {
        if (isCropMode) emptyList() else activeState.strokes
    }
    val isDraggingBaseDraft = draftState != null &&
        (draftState?.adjust != history.current.adjust ||
            draftState?.filterStrength != history.current.filterStrength ||
            draftState?.effects != history.current.effects ||
            draftState?.crop != history.current.crop)
    val isDraggingOverlayDraft = draftState != null &&
        draftState?.overlays != history.current.overlays

    LaunchedEffect(
        previewSourceBitmap,
        scrubSourceBitmap,
        effectiveCropForBase,
        activeState.adjust,
        activeState.filter,
        activeState.filterStrength,
        activeState.effects,
        effectiveStrokesForBase,
        isDraggingBaseDraft
    ) {
        val source = if (isDraggingBaseDraft) {
            scrubSourceBitmap ?: previewSourceBitmap
        } else {
            previewSourceBitmap
        } ?: return@LaunchedEffect
        if (source.isRecycled) return@LaunchedEffect
        val stateForBase = PhotoEditState(
            crop = effectiveCropForBase,
            adjust = activeState.adjust,
            filter = activeState.filter,
            filterStrength = activeState.filterStrength,
            effects = activeState.effects,
            strokes = effectiveStrokesForBase,
            overlays = emptyList()
        )
        baseRenderChannel.trySend(
            BaseRenderRequest(
                source = source,
                state = stateForBase,
                straightenDeg = effectiveCropForBase.straightenDeg,
                quarterTurns = effectiveCropForBase.rotationQuarterTurns,
                flipHorizontal = effectiveCropForBase.flipHorizontal,
                flipVertical = effectiveCropForBase.flipVertical
            )
        )
    }

    // Enqueue overlay preparation & animated GIF playback loop (~15 fps)
    LaunchedEffect(
        baseWithStrokesBitmap,
        activeState.overlays,
        selectedOverlayId,
        stickerAssetsVersion,
        isCropMode,
        comparingOriginal,
        isDraggingOverlayDraft
    ) {
        val base = baseWithStrokesBitmap
        val overlays = activeState.overlays
        if (base == null || base.isRecycled || isCropMode || comparingOriginal || overlays.isEmpty()) {
            preparedOverlays = null
            if (overlays.isEmpty() || isCropMode || comparingOriginal) {
                liveOverlayTransform = null
            }
            return@LaunchedEffect
        }
        val hasAnimatedGif = overlays.any { it is StickerLayer && it.isAnimatedGif }
        val assetsSnapshot = stickerAssets.toMap()
        val startMs = SystemClock.uptimeMillis()

        while (isActive) {
            val elapsedMs = if (hasAnimatedGif) SystemClock.uptimeMillis() - startMs else 0L
            overlayRenderChannel.trySend(
                OverlayRenderRequest(
                    base = base,
                    overlays = overlays,
                    selectedOverlayId = selectedOverlayId,
                    assets = assetsSnapshot,
                    frameTimeMs = elapsedMs,
                    fastProxy = isDraggingOverlayDraft
                )
            )
            if (!hasAnimatedGif) break
            delay(GIF_PREVIEW_TICK_MS)
        }
    }

    // SAF image/GIF sticker importer
    val stickerPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = loadStickerAsset(context, uri)
            if (loaded == null) {
                snackbarHostState.showSnackbar(
                    context.getString(R.string.editor_sticker_load_failed)
                )
                return@launch
            }
            val key = uri.toString()
            stickerAssets[key] = loaded
            stickerAssetsVersion += 1
            val newId = allocateId()
            val layer = StickerLayer(
                id = newId,
                sourceUriString = key,
                isAnimatedGif = loaded is LoadedStickerAsset.AnimatedGif,
                aspectRatio = loaded.aspectRatio
            )
            commitEdit(activeState.copy(overlays = activeState.overlays + layer))
            selectedOverlayId = newId
            showShadowInspector = false
        }
    }

    // Export runner + MediaStore write-consent retry
    var consentRetryTrigger by remember { mutableIntStateOf(0) }
    val writeConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && pendingExportOptions != null) {
            consentRetryTrigger += 1
        } else {
            pendingExportOptions = null
            isExporting = false
        }
    }

    fun startExport(options: PhotoSaveOptions) {
        pendingExportOptions = options
        val effective = activeState.effectiveSaveOptions(options)
        exportIsGif = effective.format == ExportFormat.GIF
        exportProgress = 0.02f
        isExporting = true
        val stateSnapshot = activeState
        val assetsSnapshot = stickerAssets.toMap()

        scope.launch {
            val exportResult = PhotoEditExporter.export(
                context = context,
                sourceItem = item,
                editState = stateSnapshot,
                stickerAssets = assetsSnapshot,
                requestedOptions = options,
                onProgress = { progress -> exportProgress = progress.coerceIn(0f, 1f) }
            )
            when (exportResult) {
                is PhotoExportResult.Success -> {
                    pendingExportOptions = null
                    isExporting = false
                    onSaved(exportResult)
                }

                is PhotoExportResult.NeedsWriteConsent -> {
                    isExporting = false
                    runCatching {
                        writeConsentLauncher.launch(
                            IntentSenderRequest.Builder(exportResult.intentSender).build()
                        )
                    }.onFailure { err ->
                        pendingExportOptions = null
                        snackbarHostState.showSnackbar(
                            context.getString(
                                R.string.editor_save_failed,
                                err.message ?: context.getString(R.string.msg_operation_failed_generic)
                            )
                        )
                    }
                }

                is PhotoExportResult.Failure -> {
                    pendingExportOptions = null
                    isExporting = false
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.editor_save_failed, exportResult.message)
                    )
                }
            }
        }
    }

    LaunchedEffect(consentRetryTrigger) {
        if (consentRetryTrigger <= 0) return@LaunchedEffect
        val pending = pendingExportOptions ?: return@LaunchedEffect
        startExport(pending)
    }

    fun requestClose() {
        if (isExporting) return
        if (activeState.isModified) {
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    BackHandler {
        when {
            isExporting -> Unit
            showSaveSheet -> showSaveSheet = false
            showTextDialog -> showTextDialog = false
            showShadowInspector -> showShadowInspector = false
            else -> requestClose()
        }
    }

    // Helper lambdas for selected overlay management
    val selectedOverlay = remember(activeState.overlays, selectedOverlayId) {
        activeState.overlays.firstOrNull { it.id == selectedOverlayId }
    }
    val selectedOverlayForPanel = remember(selectedOverlay, liveOverlayTransform) {
        val live = liveOverlayTransform
        if (live != null && live.layerId == selectedOverlay?.id) {
            live.currentLayer
        } else {
            selectedOverlay
        }
    }

    fun replaceOverlay(layer: OverlayLayer, commit: Boolean) {
        val prepared = preparedOverlays
        val origin = prepared?.selectedLayerOrigin
        if (!commit && origin != null &&
            prepared.selectedLayerId == layer.id &&
            canPreviewOverlayViaGpu(origin, layer)
        ) {
            liveOverlayTransform = computeLiveTransformForLayer(
                origin = origin,
                target = layer,
                awaitingCommitBake = false
            )
            return
        }
        val updated = activeState.overlays.map { if (it.id == layer.id) layer else it }
        val next = activeState.copy(overlays = updated)
        if (commit) {
            val live = liveOverlayTransform
            if (live != null && live.layerId == layer.id && origin != null &&
                canPreviewOverlayViaGpu(origin, layer)
            ) {
                liveOverlayTransform = computeLiveTransformForLayer(
                    origin = origin,
                    target = layer,
                    awaitingCommitBake = true
                )
            } else {
                liveOverlayTransform = null
            }
            commitEdit(next)
        } else {
            liveOverlayTransform = null
            previewEdit(next)
        }
    }

    fun moveSelectedOverlayBy(delta: Int) {
        val id = selectedOverlayId ?: return
        val list = activeState.overlays
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return
        val target = (idx + delta).coerceIn(0, list.lastIndex)
        if (target == idx) return
        val mutable = list.toMutableList()
        val moved = mutable.removeAt(idx)
        mutable.add(target, moved)
        commitEdit(activeState.copy(overlays = mutable))
    }

    fun duplicateSelectedOverlay() {
        val current = selectedOverlay ?: return
        val newId = allocateId()
        val offsetX = (current.centerX + 0.05f).coerceIn(0.08f, 0.92f)
        val offsetY = (current.centerY + 0.05f).coerceIn(0.08f, 0.92f)
        val copy: OverlayLayer = when (current) {
            is TextLayer -> current.copy(id = newId, centerX = offsetX, centerY = offsetY)
            is StickerLayer -> current.copy(id = newId, centerX = offsetX, centerY = offsetY)
            is ShapeLayer -> current.copy(id = newId, centerX = offsetX, centerY = offsetY)
        }
        commitEdit(activeState.copy(overlays = activeState.overlays + copy))
        selectedOverlayId = newId
    }

    fun deleteSelectedOverlay() {
        val id = selectedOverlayId ?: return
        val next = activeState.overlays.filterNot { it.id == id }
        selectedOverlayId = null
        showShadowInspector = false
        commitEdit(activeState.copy(overlays = next))
    }

    MaterialTheme(colorScheme = editorScheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EditorCanvasBackground)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                EditorTopBar(
                    canUndo = history.canUndo,
                    canRedo = history.canRedo,
                    isModified = activeState.isModified,
                    canSave = previewSourceBitmap != null && !isExporting,
                    onClose = { requestClose() },
                    onUndo = {
                        draftState = null
                        liveStraightenDeg = null
                        liveStraightenAwaitingBake = false
                        liveOverlayTransform = null
                        history = history.undo()
                    },
                    onRedo = {
                        draftState = null
                        liveStraightenDeg = null
                        liveStraightenAwaitingBake = false
                        liveOverlayTransform = null
                        history = history.redo()
                    },
                    onCompareChanged = { comparingOriginal = it },
                    onResetAll = { showResetAllDialog = true },
                    onSave = { showSaveSheet = true }
                )

                // Interactive photo stage
                val stageBaseBitmap = when {
                    comparingOriginal -> previewSourceBitmap
                    isCropMode -> baseWithStrokesBitmap ?: previewSourceBitmap
                    else -> preparedOverlays?.belowBitmap ?: baseWithStrokesBitmap ?: previewSourceBitmap
                }
                val liveStraightenDeltaDeg = if (isCropMode && !comparingOriginal && liveStraightenDeg != null) {
                    liveStraightenDeg!! - baseRenderedStraightenDeg
                } else {
                    0f
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isLoadingSource -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                LoadingIndicator()
                                Text(
                                    text = stringResource(R.string.editor_loading),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        loadFailed || stageBaseBitmap == null || stageBaseBitmap.isRecycled -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = stringResource(R.string.editor_load_failed),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        else -> {
                            EditorCanvasStage(
                                bitmap = stageBaseBitmap,
                                preparedOverlays = if (!comparingOriginal && !isCropMode) {
                                    preparedOverlays
                                } else {
                                    null
                                },
                                liveOverlayTransform = if (!comparingOriginal && !isCropMode) {
                                    liveOverlayTransform
                                } else {
                                    null
                                },
                                liveStraightenDeltaDeg = liveStraightenDeltaDeg,
                                transformAnimEvent = if (!comparingOriginal) stageTransformAnim else null,
                                isCropMode = isCropMode && !comparingOriginal,
                                isBrushMode = activeTab == EditorToolTab.MARKUP &&
                                    markupSubMode == MarkupSubMode.BRUSH &&
                                    !comparingOriginal,
                                isOverlayInteractive = !comparingOriginal && !isCropMode &&
                                    !(activeTab == EditorToolTab.MARKUP && markupSubMode == MarkupSubMode.BRUSH),
                                crop = activeState.crop,
                                brushMode = brushMode,
                                brushColorArgb = brushColorArgb,
                                brushWidthNorm = brushWidthNorm,
                                mosaicBlockSizeNorm = mosaicBlockSizeNorm,
                                overlays = activeState.overlays,
                                selectedOverlayId = selectedOverlayId,
                                stickerAssets = stickerAssets,
                                onCropCommit = { nextCrop ->
                                    commitEdit(activeState.copy(crop = nextCrop))
                                },
                                onCommitBrushStroke = { points ->
                                    if (points.isNotEmpty()) {
                                        val stroke = BrushStroke(
                                            id = allocateId(),
                                            mode = brushMode,
                                            colorArgb = brushColorArgb,
                                            strokeWidthNorm = brushWidthNorm,
                                            blockSizeNorm = mosaicBlockSizeNorm,
                                            points = points
                                        )
                                        commitEdit(
                                            activeState.copy(strokes = activeState.strokes + stroke)
                                        )
                                    }
                                },
                                onSelectOverlay = { layer ->
                                    liveOverlayTransform = null
                                    selectedOverlayId = layer?.id
                                    if (layer == null) {
                                        showShadowInspector = false
                                    } else {
                                        when (layer) {
                                            is TextLayer -> activeTab = EditorToolTab.TEXT
                                            is StickerLayer -> activeTab = EditorToolTab.STICKERS
                                            is ShapeLayer -> {
                                                activeTab = EditorToolTab.MARKUP
                                                markupSubMode = MarkupSubMode.SHAPES
                                            }
                                        }
                                    }
                                },
                                onLiveOverlayTransformChange = { transform ->
                                    liveOverlayTransform = transform
                                },
                                onOverlayTransformCommit = { updated ->
                                    replaceOverlay(updated, commit = true)
                                }
                            )
                        }
                    }

                    // Comparing Original badge
                    androidx.compose.animation.AnimatedVisibility(
                        visible = comparingOriginal,
                        enter = fadeIn(AppMotion.fastSpec()),
                        exit = fadeOut(AppMotion.fastSpec()),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp)
                    ) {
                        Surface(
                            shape = AppShapes.Pill,
                            color = Color.Black.copy(alpha = 0.72f)
                        ) {
                            Text(
                                text = stringResource(R.string.editor_compare_badge),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Subtle canvas interaction hint for brush / selected overlay
                    val canvasHintRes = when {
                        comparingOriginal || isLoadingSource || loadFailed -> null
                        activeTab == EditorToolTab.MARKUP &&
                            markupSubMode == MarkupSubMode.BRUSH &&
                            activeState.strokes.isEmpty() -> R.string.editor_tap_canvas_to_draw
                        selectedOverlay != null -> R.string.editor_drag_overlay_hint
                        else -> null
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = canvasHintRes != null,
                        enter = fadeIn(AppMotion.fastSpec()),
                        exit = fadeOut(AppMotion.fastSpec()),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 6.dp)
                    ) {
                        if (canvasHintRes != null) {
                            Surface(
                                shape = AppShapes.Pill,
                                color = Color.Black.copy(alpha = 0.62f)
                            ) {
                                Text(
                                    text = stringResource(canvasHintRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Direct-drag Pull-up / Pull-down Collapsible Tool Drawer + Non-Scrolling 7-Tab Dock
                // Isolated into its own Composable so drawer height animation never recomposes the stage.
                LaunchedEffect(showShadowInspector) {
                    if (showShadowInspector && drawerState != EditorDrawerState.EXPANDED) {
                        drawerState = EditorDrawerState.EXPANDED
                    }
                }

                EditorBottomDrawerContainer(
                    itemId = item.id,
                    drawerState = drawerState,
                    onDrawerStateChange = { drawerState = it },
                    activeTab = activeTab,
                    activeState = activeState,
                    onSelectTab = { nextTab ->
                        if (drawerState == EditorDrawerState.COLLAPSED) {
                            drawerState = EditorDrawerState.COMPACT
                        }
                        if (nextTab == activeTab) return@EditorBottomDrawerContainer
                        activeTab = nextTab
                        showShadowInspector = false
                        when (nextTab) {
                            EditorToolTab.STICKERS -> {
                                if (selectedOverlay !is StickerLayer) {
                                    selectedOverlayId = activeState.overlays
                                        .lastOrNull { it is StickerLayer }?.id
                                }
                            }
                            EditorToolTab.TEXT -> {
                                if (selectedOverlay !is TextLayer) {
                                    selectedOverlayId = activeState.overlays
                                        .lastOrNull { it is TextLayer }?.id
                                }
                            }
                            EditorToolTab.MARKUP -> {
                                if (markupSubMode == MarkupSubMode.SHAPES && selectedOverlay !is ShapeLayer) {
                                    selectedOverlayId = activeState.overlays
                                        .lastOrNull { it is ShapeLayer }?.id
                                }
                            }
                            else -> Unit
                        }
                    }
                ) { isDrawerExpanded ->
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = editorHorizontalSlideSpec { init, target ->
                            target.ordinal - init.ordinal
                        },
                        label = "EditorTabPanelSwitch"
                    ) { tab ->
                        when (tab) {
                            EditorToolTab.CROP -> {
                                val bmp = baseWithStrokesBitmap ?: previewSourceBitmap
                                val imgAspect = if (bmp != null && bmp.height > 0) {
                                    bmp.width.toFloat() / bmp.height.toFloat()
                                } else {
                                    1f
                                }
                                CropToolPanel(
                                    crop = if (liveStraightenDeg != null) {
                                        activeState.crop.copy(straightenDeg = liveStraightenDeg!!)
                                    } else {
                                        activeState.crop
                                    },
                                    isExpanded = isDrawerExpanded,
                                        onSelectAspect = { preset ->
                                            liveStraightenDeg = null
                                            liveStraightenAwaitingBake = false
                                            val updated = applyAspectPresetToCrop(
                                                crop = activeState.crop,
                                                preset = preset,
                                                imageAspect = imgAspect
                                            )
                                            commitEdit(activeState.copy(crop = updated))
                                        },
                                        onRotateLeft = {
                                            liveStraightenDeg = null
                                            liveStraightenAwaitingBake = false
                                            val rotated = activeState.crop.copy(
                                                rotationQuarterTurns = activeState.crop.rotationQuarterTurns - 1
                                            )
                                            val next = if (rotated.aspectPreset != CropAspectPreset.FREE) {
                                                applyAspectPresetToCrop(
                                                    crop = rotated,
                                                    preset = rotated.aspectPreset,
                                                    imageAspect = 1f / imgAspect.coerceAtLeast(0.05f)
                                                )
                                            } else {
                                                rotated
                                            }
                                            commitEdit(activeState.copy(crop = next))
                                        },
                                        onRotateRight = {
                                            liveStraightenDeg = null
                                            liveStraightenAwaitingBake = false
                                            val rotated = activeState.crop.copy(
                                                rotationQuarterTurns = activeState.crop.rotationQuarterTurns + 1
                                            )
                                            val next = if (rotated.aspectPreset != CropAspectPreset.FREE) {
                                                applyAspectPresetToCrop(
                                                    crop = rotated,
                                                    preset = rotated.aspectPreset,
                                                    imageAspect = 1f / imgAspect.coerceAtLeast(0.05f)
                                                )
                                            } else {
                                                rotated
                                            }
                                            commitEdit(activeState.copy(crop = next))
                                        },
                                        onFlipHorizontal = {
                                            liveStraightenDeg = null
                                            liveStraightenAwaitingBake = false
                                            val next = activeState.crop.copy(
                                                flipHorizontal = !activeState.crop.flipHorizontal
                                            )
                                            commitEdit(activeState.copy(crop = next))
                                        },
                                        onFlipVertical = {
                                            liveStraightenDeg = null
                                            liveStraightenAwaitingBake = false
                                            val next = activeState.crop.copy(
                                                flipVertical = !activeState.crop.flipVertical
                                            )
                                            commitEdit(activeState.copy(crop = next))
                                        },
                                        onStraightenPreview = { deg ->
                                            liveStraightenAwaitingBake = false
                                            liveStraightenDeg = deg
                                        },
                                        onStraightenCommit = { deg ->
                                            liveStraightenDeg = deg
                                            liveStraightenAwaitingBake = true
                                            commitEdit(
                                                activeState.copy(
                                                    crop = activeState.crop.copy(straightenDeg = deg)
                                                )
                                            )
                                        }
                                    )
                                }

                                EditorToolTab.ADJUST -> {
                                    AdjustToolPanel(
                                        adjust = activeState.adjust,
                                        selectedParam = selectedAdjustParam,
                                        isExpanded = isDrawerExpanded,
                                        onSelectParam = { selectedAdjustParam = it },
                                        onAutoEnhance = {
                                            val src = previewSourceBitmap ?: return@AdjustToolPanel
                                            if (src.isRecycled) return@AdjustToolPanel
                                            scope.launch {
                                                val auto = withContext(Dispatchers.Default) {
                                                    PhotoEffectsDsp.computeAutoEnhanceBitmap(src)
                                                }
                                                commitEdit(activeState.copy(adjust = auto))
                                            }
                                        },
                                        onParamPreview = { param, value ->
                                            previewEdit(
                                                activeState.copy(
                                                    adjust = activeState.adjust.withValue(param, value)
                                                )
                                            )
                                        },
                                        onParamCommit = { param, value ->
                                            commitEdit(
                                                activeState.copy(
                                                    adjust = activeState.adjust.withValue(param, value)
                                                )
                                            )
                                        }
                                    )
                                }

                                EditorToolTab.FILTERS -> {
                                    FiltersToolPanel(
                                        selectedFilter = activeState.filter,
                                        filterStrength = activeState.filterStrength,
                                        thumbnails = filterThumbnails,
                                        isExpanded = isDrawerExpanded,
                                        onSelectFilter = { preset ->
                                            val nextStrength = if (preset == PhotoFilterPreset.ORIGINAL) {
                                                1f
                                            } else if (activeState.filter == PhotoFilterPreset.ORIGINAL) {
                                                1f
                                            } else {
                                                activeState.filterStrength
                                            }
                                            commitEdit(
                                                activeState.copy(
                                                    filter = preset,
                                                    filterStrength = nextStrength
                                                )
                                            )
                                        },
                                        onStrengthPreview = { s ->
                                            previewEdit(activeState.copy(filterStrength = s))
                                        },
                                        onStrengthCommit = { s ->
                                            commitEdit(activeState.copy(filterStrength = s))
                                        }
                                    )
                                }

                                EditorToolTab.EFFECTS -> {
                                    EffectsToolPanel(
                                        selectedCategory = selectedEffectCategory,
                                        effects = activeState.effects,
                                        selectedEffectId = selectedEffectId,
                                        onSelectCategory = { selectedEffectCategory = it },
                                        onAddOrSelectEffect = { type ->
                                            val existing = activeState.effects.firstOrNull { it.type == type }
                                            if (existing != null) {
                                                selectedEffectId = existing.id
                                                if (!existing.enabled) {
                                                    val updated = activeState.effects.map {
                                                        if (it.id == existing.id) it.copy(enabled = true) else it
                                                    }
                                                    commitEdit(activeState.copy(effects = updated))
                                                }
                                            } else {
                                                val newId = allocateId()
                                                val layer = EffectLayer(id = newId, type = type)
                                                selectedEffectId = newId
                                                commitEdit(
                                                    activeState.copy(effects = activeState.effects + layer)
                                                )
                                            }
                                        },
                                        onSelectEffectLayer = { id -> selectedEffectId = id },
                                        onToggleEffectEnabled = { id ->
                                            val updated = activeState.effects.map {
                                                if (it.id == id) it.copy(enabled = !it.enabled) else it
                                            }
                                            commitEdit(activeState.copy(effects = updated))
                                        },
                                        onRemoveEffect = { id ->
                                            val updated = activeState.effects.filterNot { it.id == id }
                                            if (selectedEffectId == id) {
                                                selectedEffectId = updated.lastOrNull()?.id
                                            }
                                            commitEdit(activeState.copy(effects = updated))
                                        },
                                        onUpdateEffectPreview = { layer ->
                                            val updated = activeState.effects.map {
                                                if (it.id == layer.id) layer else it
                                            }
                                            previewEdit(activeState.copy(effects = updated))
                                        },
                                        onUpdateEffectCommit = { layer ->
                                            val updated = activeState.effects.map {
                                                if (it.id == layer.id) layer else it
                                            }
                                            commitEdit(activeState.copy(effects = updated))
                                        }
                                    )
                                }

                                EditorToolTab.MARKUP -> {
                                    MarkupAndShapesPanel(
                                        subMode = markupSubMode,
                                        onSubModeChange = { nextMode ->
                                            markupSubMode = nextMode
                                            if (nextMode == MarkupSubMode.BRUSH) {
                                                showShadowInspector = false
                                            }
                                        },
                                        brushMode = brushMode,
                                        brushColorArgb = brushColorArgb,
                                        brushWidthNorm = brushWidthNorm,
                                        mosaicBlockSizeNorm = mosaicBlockSizeNorm,
                                        strokeCount = activeState.strokes.size,
                                        onBrushModeChange = { brushMode = it },
                                        onBrushColorChange = { brushColorArgb = it },
                                        onBrushWidthChange = { brushWidthNorm = it },
                                        onMosaicBlockSizeChange = { mosaicBlockSizeNorm = it },
                                        onUndoLastStroke = {
                                            if (activeState.strokes.isNotEmpty()) {
                                                commitEdit(
                                                    activeState.copy(
                                                        strokes = activeState.strokes.dropLast(1)
                                                    )
                                                )
                                            }
                                        },
                                        onClearAllStrokes = {
                                            if (activeState.strokes.isNotEmpty()) {
                                                commitEdit(activeState.copy(strokes = emptyList()))
                                            }
                                        },
                                        selectedShape = selectedOverlayForPanel as? ShapeLayer,
                                        showShadowInspector = showShadowInspector,
                                        onToggleShadowInspector = { showShadowInspector = it },
                                        onAddShape = { kind ->
                                            val newId = allocateId()
                                            val shape = ShapeLayer(
                                                id = newId,
                                                kind = kind,
                                                colorArgb = brushColorArgb,
                                                widthNorm = if (kind == ShapeKind.LINE || kind == ShapeKind.ARROW) 0.34f else 0.28f,
                                                heightNorm = if (kind == ShapeKind.LINE) 0.12f else 0.20f
                                            )
                                            commitEdit(
                                                activeState.copy(overlays = activeState.overlays + shape)
                                            )
                                            selectedOverlayId = newId
                                            showShadowInspector = false
                                        },
                                        onUpdateShapePreview = { replaceOverlay(it, commit = false) },
                                        onUpdateShapeCommit = { replaceOverlay(it, commit = true) },
                                        onLayerUp = { moveSelectedOverlayBy(+1) },
                                        onLayerDown = { moveSelectedOverlayBy(-1) },
                                        onDuplicateLayer = { duplicateSelectedOverlay() },
                                        onDeleteLayer = { deleteSelectedOverlay() }
                                    )
                                }

                                EditorToolTab.STICKERS -> {
                                    StickersToolPanel(
                                        selectedSticker = selectedOverlayForPanel as? StickerLayer,
                                        hasAnimatedGifSticker = activeState.hasAnimatedGifSticker,
                                        showShadowInspector = showShadowInspector,
                                        onToggleShadowInspector = { showShadowInspector = it },
                                        onImportSticker = {
                                            stickerPickerLauncher.launch(arrayOf("image/*"))
                                        },
                                        onUpdateStickerPreview = { replaceOverlay(it, commit = false) },
                                        onUpdateStickerCommit = { replaceOverlay(it, commit = true) },
                                        onLayerUp = { moveSelectedOverlayBy(+1) },
                                        onLayerDown = { moveSelectedOverlayBy(-1) },
                                        onDuplicateLayer = { duplicateSelectedOverlay() },
                                        onDeleteLayer = { deleteSelectedOverlay() }
                                    )
                                }

                                EditorToolTab.TEXT -> {
                                    TextToolPanel(
                                        selectedText = selectedOverlayForPanel as? TextLayer,
                                        showShadowInspector = showShadowInspector,
                                        onToggleShadowInspector = { showShadowInspector = it },
                                        onAddText = {
                                            editingTextLayer = null
                                            showTextDialog = true
                                        },
                                        onEditText = { layer ->
                                            editingTextLayer = layer
                                            showTextDialog = true
                                        },
                                        onUpdateTextPreview = { replaceOverlay(it, commit = false) },
                                        onUpdateTextCommit = { replaceOverlay(it, commit = true) },
                                        onLayerUp = { moveSelectedOverlayBy(+1) },
                                        onLayerDown = { moveSelectedOverlayBy(-1) },
                                        onDuplicateLayer = { duplicateSelectedOverlay() },
                                        onDeleteLayer = { deleteSelectedOverlay() }
                                    )
                                }
                            }
                        }
                }
            }

            // In-editor Snackbar
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )

            // Centered translucent saving / GIF encoding progress overlay
            AnimatedVisibility(
                visible = isExporting,
                enter = fadeIn(AppMotion.fastSpec()),
                exit = fadeOut(AppMotion.fastSpec()),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.64f))
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = AppShapes.Card,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 40.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            LoadingIndicator()
                            Text(
                                text = stringResource(
                                    if (exportIsGif) {
                                        R.string.editor_saving_gif
                                    } else {
                                        R.string.editor_saving
                                    }
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LinearProgressIndicator(
                                progress = { exportProgress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(AppShapes.Pill)
                            )
                            Text(
                                text = stringResource(
                                    R.string.editor_percent_format,
                                    (exportProgress * 100f).roundToInt().coerceIn(0, 100)
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Dialogs & Save Bottom Sheet inside Editor Dark Theme
        if (showTextDialog) {
            val target = editingTextLayer
            TextInputDialog(
                initialText = target?.text.orEmpty(),
                isEditing = target != null,
                onDismiss = {
                    showTextDialog = false
                    editingTextLayer = null
                },
                onConfirm = { newText ->
                    if (target != null) {
                        replaceOverlay(target.copy(text = newText), commit = true)
                    } else {
                        val newId = allocateId()
                        val layer = TextLayer(id = newId, text = newText)
                        commitEdit(activeState.copy(overlays = activeState.overlays + layer))
                        selectedOverlayId = newId
                    }
                    showTextDialog = false
                    editingTextLayer = null
                }
            )
        }

        if (showSaveSheet) {
            PhotoSaveSheet(
                hasAnimatedGifSticker = activeState.hasAnimatedGifSticker,
                initialOptions = lastSaveOptions,
                onDismiss = { showSaveSheet = false },
                onConfirmSave = { chosen ->
                    lastSaveOptions = chosen
                    showSaveSheet = false
                    startExport(chosen)
                }
            )
        }

        if (showDiscardDialog) {
            AlertDialog(
                onDismissRequest = { showDiscardDialog = false },
                shape = AppShapes.Dialog,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                title = {
                    Text(
                        text = stringResource(R.string.editor_discard_title),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.editor_discard_body),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showDiscardDialog = false
                            onDismiss()
                        },
                        shape = AppShapes.Pill,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    ) {
                        Text(stringResource(R.string.editor_discard_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDiscardDialog = false }) {
                        Text(stringResource(R.string.editor_keep_editing))
                    }
                }
            )
        }

        if (showResetAllDialog) {
            AlertDialog(
                onDismissRequest = { showResetAllDialog = false },
                shape = AppShapes.Dialog,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                title = {
                    Text(
                        text = stringResource(R.string.editor_reset_all_title),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.editor_reset_all_body),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showResetAllDialog = false
                            draftState = null
                            liveStraightenDeg = null
                            liveStraightenAwaitingBake = false
                            liveOverlayTransform = null
                            selectedOverlayId = null
                            selectedEffectId = null
                            showShadowInspector = false
                            history = history.reset(clearHistory = false)
                        },
                        shape = AppShapes.Pill
                    ) {
                        Text(stringResource(R.string.editor_reset_all))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetAllDialog = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Top Action Bar & Bottom Tool Tab Strip
// -----------------------------------------------------------------------------

@Composable
private fun EditorTopBar(
    canUndo: Boolean,
    canRedo: Boolean,
    isModified: Boolean,
    canSave: Boolean,
    onClose: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onCompareChanged: (Boolean) -> Unit,
    onResetAll: () -> Unit,
    onSave: () -> Unit
) {
    val latestCompare by rememberUpdatedState(onCompareChanged)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.editor_close),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        IconButton(onClick = onUndo, enabled = canUndo) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Undo,
                contentDescription = stringResource(R.string.editor_undo),
                tint = if (canUndo) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                }
            )
        }

        IconButton(onClick = onRedo, enabled = canRedo) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Redo,
                contentDescription = stringResource(R.string.editor_redo),
                tint = if (canRedo) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                }
            )
        }

        // Press-and-hold Compare Original button
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .pointerInput(isModified) {
                    if (!isModified) return@pointerInput
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        latestCompare(true)
                        try {
                            waitForUpOrCancellation()
                        } finally {
                            latestCompare(false)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Compare,
                contentDescription = stringResource(R.string.editor_compare),
                tint = if (isModified) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                },
                modifier = Modifier.size(22.dp)
            )
        }

        IconButton(onClick = onResetAll, enabled = isModified) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = stringResource(R.string.editor_reset_all),
                tint = if (isModified) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                }
            )
        }

        Spacer(modifier = Modifier.width(4.dp))

        Button(
            onClick = onSave,
            enabled = canSave,
            shape = AppShapes.Pill,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            modifier = Modifier.height(38.dp)
        ) {
            Text(
                text = stringResource(R.string.editor_save),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun EditorBottomDrawerContainer(
    itemId: Long,
    drawerState: EditorDrawerState,
    onDrawerStateChange: (EditorDrawerState) -> Unit,
    activeTab: EditorToolTab,
    activeState: PhotoEditState,
    onSelectTab: (EditorToolTab) -> Unit,
    panelContent: @Composable (isExpanded: Boolean) -> Unit
) {
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val compactMaxDp = 248f
    val expandedMaxDp = (screenHeightDp * 0.48f).coerceIn(330f, 460f)
    var liveDragHeightDp by remember(itemId) { mutableStateOf<Float?>(null) }
    var measuredPanelHeightDp by remember(itemId) { mutableFloatStateOf(compactMaxDp) }
    val targetDetentDp = when (drawerState) {
        EditorDrawerState.COLLAPSED -> 0f
        EditorDrawerState.COMPACT -> compactMaxDp
        EditorDrawerState.EXPANDED -> expandedMaxDp
    }
    val animatedDetentDp by animateFloatAsState(
        targetValue = targetDetentDp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 520f
        ),
        label = "DrawerPanelHeight"
    )
    val currentDrawerHeightDp = (liveDragHeightDp ?: animatedDetentDp)
        .coerceIn(0f, expandedMaxDp)
    val isDrawerExpanded = if (liveDragHeightDp != null) {
        currentDrawerHeightDp >= (compactMaxDp + expandedMaxDp) * 0.5f
    } else {
        drawerState == EditorDrawerState.EXPANDED
    }

    LaunchedEffect(drawerState) {
        liveDragHeightDp = null
    }

    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            EditorDrawerHandle(
                isDragging = liveDragHeightDp != null,
                onDragStart = {
                    val startHeight = when (drawerState) {
                        EditorDrawerState.COLLAPSED -> 0f
                        EditorDrawerState.COMPACT -> measuredPanelHeightDp.coerceIn(64f, compactMaxDp)
                        EditorDrawerState.EXPANDED -> measuredPanelHeightDp.coerceIn(compactMaxDp, expandedMaxDp)
                    }
                    liveDragHeightDp = startHeight
                },
                onDragDeltaPx = { deltaPx ->
                    val deltaDp = -deltaPx / density.density
                    val base = liveDragHeightDp ?: currentDrawerHeightDp
                    liveDragHeightDp = (base + deltaDp).coerceIn(0f, expandedMaxDp)
                },
                onDragEnd = { totalDragPx ->
                    val height = liveDragHeightDp ?: currentDrawerHeightDp
                    val movedUp = totalDragPx < -32f
                    val movedDown = totalDragPx > 32f
                    val next = when {
                        movedUp -> when {
                            drawerState == EditorDrawerState.COLLAPSED && height > (compactMaxDp + expandedMaxDp) * 0.5f ->
                                EditorDrawerState.EXPANDED
                            drawerState == EditorDrawerState.COLLAPSED ->
                                EditorDrawerState.COMPACT
                            else -> EditorDrawerState.EXPANDED
                        }
                        movedDown -> when {
                            drawerState == EditorDrawerState.EXPANDED && height < compactMaxDp * 0.45f ->
                                EditorDrawerState.COLLAPSED
                            drawerState == EditorDrawerState.EXPANDED ->
                                EditorDrawerState.COMPACT
                            else -> EditorDrawerState.COLLAPSED
                        }
                        height < compactMaxDp * 0.45f -> EditorDrawerState.COLLAPSED
                        height > (compactMaxDp + expandedMaxDp) * 0.5f -> EditorDrawerState.EXPANDED
                        else -> EditorDrawerState.COMPACT
                    }
                    onDrawerStateChange(next)
                    liveDragHeightDp = null
                }
            )

            val isActivelyDraggingOrCollapsing = liveDragHeightDp != null ||
                drawerState == EditorDrawerState.COLLAPSED ||
                animatedDetentDp < compactMaxDp - 2f
            if (currentDrawerHeightDp > 1f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isActivelyDraggingOrCollapsing) {
                                Modifier.height(currentDrawerHeightDp.dp)
                            } else {
                                Modifier.heightIn(max = currentDrawerHeightDp.dp)
                            }
                        )
                        .clipToBounds()
                        .onSizeChanged { size ->
                            if (liveDragHeightDp == null && size.height > 0) {
                                measuredPanelHeightDp = size.height / density.density
                            }
                        }
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    panelContent(isDrawerExpanded)
                }
            }

            EditorToolTabBar(
                activeTab = activeTab,
                isCollapsed = drawerState == EditorDrawerState.COLLAPSED,
                state = activeState,
                onSelectTab = { nextTab ->
                    liveDragHeightDp = null
                    onSelectTab(nextTab)
                }
            )
        }
    }
}

@Composable
private fun EditorDrawerHandle(
    isDragging: Boolean,
    onDragStart: () -> Unit,
    onDragDeltaPx: (Float) -> Unit,
    onDragEnd: (totalDragPx: Float) -> Unit
) {
    val latestOnStart by rememberUpdatedState(onDragStart)
    val latestOnDelta by rememberUpdatedState(onDragDeltaPx)
    val latestOnEnd by rememberUpdatedState(onDragEnd)
    val handleColor by animateColorAsState(
        targetValue = if (isDragging) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f)
        },
        animationSpec = AppMotion.fastSpec(),
        label = "DrawerHandleColor"
    )
    val handleWidth by animateDpAsState(
        targetValue = if (isDragging) 56.dp else 42.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 560f),
        label = "DrawerHandleWidth"
    )
    var totalDragPx by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = {
                        totalDragPx = 0f
                        latestOnStart()
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        totalDragPx += dragAmount
                        latestOnDelta(dragAmount)
                    },
                    onDragEnd = {
                        latestOnEnd(totalDragPx)
                        totalDragPx = 0f
                    },
                    onDragCancel = {
                        latestOnEnd(totalDragPx)
                        totalDragPx = 0f
                    }
                )
            }
            .padding(top = 10.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(handleWidth)
                .height(4.5.dp)
                .clip(AppShapes.Pill)
                .background(handleColor)
        )
    }
}

@Composable
private fun EditorToolTabBar(
    activeTab: EditorToolTab,
    isCollapsed: Boolean,
    state: PhotoEditState,
    onSelectTab: (EditorToolTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (tab in EditorToolTab.entries) {
            val selected = tab == activeTab
            val hasEdits = when (tab) {
                EditorToolTab.CROP -> !state.crop.isDefault
                EditorToolTab.ADJUST -> !state.adjust.isDefault
                EditorToolTab.FILTERS -> state.filter != PhotoFilterPreset.ORIGINAL
                EditorToolTab.EFFECTS -> state.effects.any { it.enabled }
                EditorToolTab.MARKUP -> state.strokes.isNotEmpty() ||
                    state.overlays.any { it is ShapeLayer }
                EditorToolTab.STICKERS -> state.overlays.any { it is StickerLayer }
                EditorToolTab.TEXT -> state.overlays.any { it is TextLayer }
            }
            val bg by animateColorAsState(
                targetValue = when {
                    selected && !isCollapsed -> MaterialTheme.colorScheme.primary
                    selected && isCollapsed -> MaterialTheme.colorScheme.primaryContainer
                    else -> Color.Transparent
                },
                animationSpec = AppMotion.fastSpec(),
                label = "EditorTabBg"
            )
            val fg by animateColorAsState(
                targetValue = when {
                    selected && !isCollapsed -> MaterialTheme.colorScheme.onPrimary
                    selected && isCollapsed -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = AppMotion.fastSpec(),
                label = "EditorTabFg"
            )
            val shape = animatedUniformShape(
                radius = if (selected) 18.dp else 12.dp,
                label = "EditorTabShape"
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(bg)
                    .bounceClickable(minScale = 0.94f, onClick = { onSelectTab(tab) })
                    .padding(horizontal = 2.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Icon(
                        imageVector = tab.icon(),
                        contentDescription = stringResource(tab.labelRes()),
                        tint = fg,
                        modifier = Modifier.size(19.dp)
                    )
                    if (hasEdits) {
                        Box(
                            modifier = Modifier
                                .offset(x = 3.dp, y = (-2).dp)
                                .size(5.5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected && !isCollapsed) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                        )
                    }
                }
                Text(
                    text = stringResource(tab.labelRes()),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Interactive Canvas Stage (Crop Box + Live Brush + Overlay Transform)
// -----------------------------------------------------------------------------

@Composable
private fun EditorCanvasStage(
    bitmap: Bitmap,
    preparedOverlays: PreparedOverlayLayers?,
    liveOverlayTransform: LiveOverlayTransform?,
    liveStraightenDeltaDeg: Float,
    transformAnimEvent: StageTransformAnimEvent?,
    isCropMode: Boolean,
    isBrushMode: Boolean,
    isOverlayInteractive: Boolean,
    crop: CropTransformState,
    brushMode: BrushMode,
    brushColorArgb: Int,
    brushWidthNorm: Float,
    mosaicBlockSizeNorm: Float,
    overlays: List<OverlayLayer>,
    selectedOverlayId: Long?,
    stickerAssets: Map<String, LoadedStickerAsset>,
    onCropCommit: (CropTransformState) -> Unit,
    onCommitBrushStroke: (List<NormalizedPoint>) -> Unit,
    onSelectOverlay: (OverlayLayer?) -> Unit,
    onLiveOverlayTransformChange: (LiveOverlayTransform?) -> Unit,
    onOverlayTransformCommit: (OverlayLayer) -> Unit
) {
    val density = LocalDensity.current
    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    val cropInsetPx = with(density) { if (isCropMode) 14.dp.toPx() else 2.dp.toPx() }

    val imageRect = remember(stageSize, bitmap.width, bitmap.height, cropInsetPx) {
        computeFitRect(
            containerW = stageSize.width.toFloat(),
            containerH = stageSize.height.toFloat(),
            contentW = bitmap.width,
            contentH = bitmap.height,
            insetPx = cropInsetPx
        )
    }

    // Reverse-delta GPU animation for 90-degree rotate and 3D mirror flips (zero-blink, draw-only).
    val animRotZ = remember { Animatable(0f) }
    val animFlipY = remember { Animatable(0f) }
    val animFlipX = remember { Animatable(0f) }
    val animOrientScale = remember { Animatable(1f) }
    var appliedAnimNonce by remember { mutableLongStateOf(0L) }
    var isTransformAnimating by remember { mutableStateOf(false) }

    val pendingStartScale = remember(transformAnimEvent, stageSize, bitmap.width, bitmap.height, cropInsetPx) {
        if (transformAnimEvent?.swappedOrientation == true && imageRect.height > 1f) {
            val prevRect = computeFitRect(
                containerW = stageSize.width.toFloat(),
                containerH = stageSize.height.toFloat(),
                contentW = bitmap.height,
                contentH = bitmap.width,
                insetPx = cropInsetPx
            )
            (prevRect.width / imageRect.height).coerceIn(0.4f, 2.5f)
        } else {
            1f
        }
    }

    LaunchedEffect(transformAnimEvent?.nonce) {
        val ev = transformAnimEvent ?: return@LaunchedEffect
        if (ev.nonce == appliedAnimNonce) return@LaunchedEffect
        isTransformAnimating = true
        animRotZ.snapTo(ev.startRotZ)
        animFlipY.snapTo(ev.startFlipY)
        animFlipX.snapTo(ev.startFlipX)
        animOrientScale.snapTo(pendingStartScale)
        appliedAnimNonce = ev.nonce

        val rotSpec = spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 460f
        )
        val flipSpec = spring<Float>(
            dampingRatio = 0.85f,
            stiffness = 380f
        )
        val j1 = launch { animRotZ.animateTo(0f, rotSpec) }
        val j2 = launch { animOrientScale.animateTo(1f, rotSpec) }
        val j3 = launch { animFlipY.animateTo(0f, flipSpec) }
        val j4 = launch { animFlipX.animateTo(0f, flipSpec) }
        j1.join()
        j2.join()
        j3.join()
        j4.join()
        isTransformAnimating = false
    }

    val cropOverlayAlpha by animateFloatAsState(
        targetValue = if (isTransformAnimating) 0f else 1f,
        animationSpec = AppMotion.fastSpec(),
        label = "CropOverlayTransformAlpha"
    )

    val baseImageBitmap = remember(bitmap) {
        if (!bitmap.isRecycled) bitmap.asImageBitmap() else null
    }
    val selectedBitmap = preparedOverlays?.selectedBitmap
    val selectedImageBitmap = remember(selectedBitmap) {
        if (selectedBitmap != null && !selectedBitmap.isRecycled) selectedBitmap.asImageBitmap() else null
    }
    val aboveBitmap = preparedOverlays?.aboveBitmap
    val aboveImageBitmap = remember(aboveBitmap) {
        if (aboveBitmap != null && !aboveBitmap.isRecycled) aboveBitmap.asImageBitmap() else null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { stageSize = it }
    ) {
        if (imageRect.width > 1f && imageRect.height > 1f && baseImageBitmap != null) {
            val widthDp = with(density) { imageRect.width.toDp() }
            val heightDp = with(density) { imageRect.height.toDp() }
            val cameraDist = 14f * density.density

            // Outer GPU layer handles 90-degree rotate and 3D flip without clipping spinning corners;
            // inner clipToBounds keeps straighten and overlay dragging bounded to the photo frame.
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(imageRect.left.roundToInt(), imageRect.top.roundToInt())
                    }
                    .size(width = widthDp, height = heightDp)
                    .graphicsLayer {
                        val usePending = transformAnimEvent != null &&
                            transformAnimEvent.nonce != appliedAnimNonce
                        val rotZ = if (usePending) transformAnimEvent.startRotZ else animRotZ.value
                        val flipY = if (usePending) transformAnimEvent.startFlipY else animFlipY.value
                        val flipX = if (usePending) transformAnimEvent.startFlipX else animFlipX.value
                        val orientScale = if (usePending) pendingStartScale else animOrientScale.value
                        rotationZ = rotZ
                        rotationY = flipY
                        rotationX = flipX
                        scaleX = orientScale
                        scaleY = orientScale
                        cameraDistance = cameraDist
                    }
                    .clipToBounds()
            ) {
                val straightenGpuScale = remember(bitmap.width, bitmap.height, liveStraightenDeltaDeg) {
                    if (abs(liveStraightenDeltaDeg) > 0.01f) {
                        PhotoEditRenderer.computeStraightenInscribedScale(
                            width = bitmap.width,
                            height = bitmap.height,
                            straightenDeg = liveStraightenDeltaDeg
                        )
                    } else {
                        1f
                    }
                }

                Image(
                    bitmap = baseImageBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (abs(liveStraightenDeltaDeg) > 0.01f) {
                                rotationZ = liveStraightenDeltaDeg
                                scaleX = straightenGpuScale
                                scaleY = straightenGpuScale
                            }
                        }
                )

                if (selectedImageBitmap != null) {
                    val activeLive = liveOverlayTransform?.takeIf {
                        it.layerId == preparedOverlays?.selectedLayerId
                    }
                    val renderedLayer = activeLive?.currentLayer ?: preparedOverlays?.selectedLayerOrigin
                    Image(
                        bitmap = selectedImageBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (renderedLayer != null) {
                                    // selectedBitmap is always baked centered at (0.5, 0.5) so
                                    // dragging to/from corners never clips away layer pixels.
                                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                                    translationX = (renderedLayer.centerX - 0.5f) * imageRect.width
                                    translationY = (renderedLayer.centerY - 0.5f) * imageRect.height
                                    scaleX = activeLive?.zoomFactor ?: 1f
                                    scaleY = activeLive?.zoomFactor ?: 1f
                                    rotationZ = activeLive?.rotationDeltaDeg ?: 0f
                                }
                            }
                    )
                }

                if (aboveImageBitmap != null) {
                    Image(
                        bitmap = aboveImageBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            if (isCropMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = cropOverlayAlpha }
                ) {
                    CropOverlayBox(
                        imageRect = imageRect,
                        imageAspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat(),
                        crop = crop,
                        onCommit = onCropCommit
                    )
                }
            } else if (isBrushMode) {
                BrushDrawingOverlay(
                    imageRect = imageRect,
                    brushMode = brushMode,
                    brushColorArgb = brushColorArgb,
                    brushWidthNorm = brushWidthNorm,
                    mosaicBlockSizeNorm = mosaicBlockSizeNorm,
                    onCommitStroke = onCommitBrushStroke
                )
            } else if (isOverlayInteractive && overlays.isNotEmpty()) {
                OverlayInteractionLayer(
                    imageRect = imageRect,
                    canvasWidth = bitmap.width,
                    canvasHeight = bitmap.height,
                    overlays = overlays,
                    selectedOverlayId = selectedOverlayId,
                    preparedSelectedOrigin = preparedOverlays?.selectedLayerOrigin,
                    liveTransform = liveOverlayTransform,
                    stickerAssets = stickerAssets,
                    onSelectOverlay = onSelectOverlay,
                    onLiveTransformChange = onLiveOverlayTransformChange,
                    onTransformCommit = onOverlayTransformCommit
                )
            }
        }
    }
}

@Composable
private fun CropOverlayBox(
    imageRect: Rect,
    imageAspect: Float,
    crop: CropTransformState,
    onCommit: (CropTransformState) -> Unit
) {
    val latestRect by rememberUpdatedState(imageRect)
    val latestAspect by rememberUpdatedState(imageAspect)
    val latestCrop by rememberUpdatedState(crop)
    val latestOnCommit by rememberUpdatedState(onCommit)
    var activeHandle by remember { mutableStateOf(CropDragHandle.NONE) }
    var localDragCrop by remember { mutableStateOf<CropTransformState?>(null) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val handleSlopPx = with(LocalDensity.current) { 34.dp.toPx() }

    // Smoothly spring-morph the crop frame on aspect-preset switches, reset, and undo/redo,
    // while tracking localDragCrop directly at 120fps during finger drag.
    val animCropL = remember { Animatable(crop.cropLeft) }
    val animCropT = remember { Animatable(crop.cropTop) }
    val animCropR = remember { Animatable(crop.cropRight) }
    val animCropB = remember { Animatable(crop.cropBottom) }

    LaunchedEffect(crop.cropLeft, crop.cropTop, crop.cropRight, crop.cropBottom, activeHandle) {
        if (activeHandle != CropDragHandle.NONE) return@LaunchedEffect
        if (localDragCrop != null) {
            animCropL.snapTo(crop.cropLeft)
            animCropT.snapTo(crop.cropTop)
            animCropR.snapTo(crop.cropRight)
            animCropB.snapTo(crop.cropBottom)
            localDragCrop = null
        } else {
            val spec = spring<Float>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 560f
            )
            launch { animCropL.animateTo(crop.cropLeft, spec) }
            launch { animCropT.animateTo(crop.cropTop, spec) }
            launch { animCropR.animateTo(crop.cropRight, spec) }
            launch { animCropB.animateTo(crop.cropBottom, spec) }
        }
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val rect = latestRect
                    if (rect.width <= 1f || rect.height <= 1f) return@awaitEachGesture

                    val initialCrop = localDragCrop ?: latestCrop
                    val cropRectPx = Rect(
                        left = rect.left + initialCrop.cropLeft * rect.width,
                        top = rect.top + initialCrop.cropTop * rect.height,
                        right = rect.left + initialCrop.cropRight * rect.width,
                        bottom = rect.top + initialCrop.cropBottom * rect.height
                    )
                    val handle = hitTestCropHandle(down.position, cropRectPx, handleSlopPx)
                    if (handle == CropDragHandle.NONE) return@awaitEachGesture

                    activeHandle = handle
                    var workingCrop = initialCrop
                    var changed = false

                    val lockedNormRatio = resolveLockedNormRatio(
                        preset = initialCrop.aspectPreset,
                        imageAspect = latestAspect
                    )

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!change.pressed) break
                            val delta = change.position - change.previousPosition
                            if (delta != Offset.Zero) {
                                val dxNorm = delta.x / rect.width
                                val dyNorm = delta.y / rect.height
                                workingCrop = applyCropDragDelta(
                                    crop = workingCrop,
                                    handle = handle,
                                    dxNorm = dxNorm,
                                    dyNorm = dyNorm,
                                    lockedNormRatio = lockedNormRatio
                                )
                                changed = true
                                localDragCrop = workingCrop
                                change.consume()
                            }
                        }
                    } finally {
                        activeHandle = CropDragHandle.NONE
                        if (changed) {
                            latestOnCommit(workingCrop)
                        } else {
                            localDragCrop = null
                        }
                    }
                }
            }
    ) {
        val cL = localDragCrop?.cropLeft ?: animCropL.value
        val cT = localDragCrop?.cropTop ?: animCropT.value
        val cR = localDragCrop?.cropRight ?: animCropR.value
        val cB = localDragCrop?.cropBottom ?: animCropB.value
        val left = imageRect.left + cL * imageRect.width
        val top = imageRect.top + cT * imageRect.height
        val right = imageRect.left + cR * imageRect.width
        val bottom = imageRect.top + cB * imageRect.height
        val cropW = (right - left).coerceAtLeast(1f)
        val cropH = (bottom - top).coerceAtLeast(1f)

        // Dim regions outside the active crop rectangle within the photo bounds
        val scrimColor = Color.Black.copy(alpha = 0.58f)
        if (top > imageRect.top) {
            drawRect(
                color = scrimColor,
                topLeft = Offset(imageRect.left, imageRect.top),
                size = Size(imageRect.width, top - imageRect.top)
            )
        }
        if (bottom < imageRect.bottom) {
            drawRect(
                color = scrimColor,
                topLeft = Offset(imageRect.left, bottom),
                size = Size(imageRect.width, imageRect.bottom - bottom)
            )
        }
        if (left > imageRect.left) {
            drawRect(
                color = scrimColor,
                topLeft = Offset(imageRect.left, top),
                size = Size(left - imageRect.left, cropH)
            )
        }
        if (right < imageRect.right) {
            drawRect(
                color = scrimColor,
                topLeft = Offset(right, top),
                size = Size(imageRect.right - right, cropH)
            )
        }

        // Rule-of-thirds grid lines
        val gridAlpha = if (activeHandle != CropDragHandle.NONE) 0.65f else 0.35f
        val gridColor = Color.White.copy(alpha = gridAlpha)
        val gridStroke = 1.dp.toPx()
        for (i in 1..2) {
            val gx = left + cropW * (i / 3f)
            val gy = top + cropH * (i / 3f)
            drawLine(gridColor, Offset(gx, top), Offset(gx, bottom), strokeWidth = gridStroke)
            drawLine(gridColor, Offset(left, gy), Offset(right, gy), strokeWidth = gridStroke)
        }

        // Outer crop frame
        val frameColor = if (activeHandle != CropDragHandle.NONE) primaryColor else Color.White
        drawRect(
            color = frameColor.copy(alpha = 0.92f),
            topLeft = Offset(left, top),
            size = Size(cropW, cropH),
            style = Stroke(width = 1.5.dp.toPx())
        )

        // L-shaped corner brackets and edge pills
        val arm = min(22.dp.toPx(), min(cropW, cropH) * 0.32f)
        val thick = 3.5.dp.toPx()
        val handleColor = if (activeHandle != CropDragHandle.NONE) primaryColor else Color.White

        // Top-Left
        drawLine(handleColor, Offset(left, top), Offset(left + arm, top), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(left, top), Offset(left, top + arm), thick, StrokeCap.Round)
        // Top-Right
        drawLine(handleColor, Offset(right, top), Offset(right - arm, top), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(right, top), Offset(right, top + arm), thick, StrokeCap.Round)
        // Bottom-Left
        drawLine(handleColor, Offset(left, bottom), Offset(left + arm, bottom), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(left, bottom), Offset(left, bottom - arm), thick, StrokeCap.Round)
        // Bottom-Right
        drawLine(handleColor, Offset(right, bottom), Offset(right - arm, bottom), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(right, bottom), Offset(right, bottom - arm), thick, StrokeCap.Round)

        // Edge center bars
        val edgeBar = min(20.dp.toPx(), min(cropW, cropH) * 0.25f) * 0.5f
        val midX = (left + right) * 0.5f
        val midY = (top + bottom) * 0.5f
        drawLine(handleColor, Offset(midX - edgeBar, top), Offset(midX + edgeBar, top), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(midX - edgeBar, bottom), Offset(midX + edgeBar, bottom), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(left, midY - edgeBar), Offset(left, midY + edgeBar), thick, StrokeCap.Round)
        drawLine(handleColor, Offset(right, midY - edgeBar), Offset(right, midY + edgeBar), thick, StrokeCap.Round)
    }
}

@Composable
private fun BrushDrawingOverlay(
    imageRect: Rect,
    brushMode: BrushMode,
    brushColorArgb: Int,
    brushWidthNorm: Float,
    mosaicBlockSizeNorm: Float,
    onCommitStroke: (List<NormalizedPoint>) -> Unit
) {
    val latestRect by rememberUpdatedState(imageRect)
    val latestCommit by rememberUpdatedState(onCommitStroke)
    var livePoints by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val rect = latestRect
                    if (rect.width <= 1f || rect.height <= 1f) return@awaitEachGesture
                    if (!rect.contains(down.position)) return@awaitEachGesture

                    fun toNorm(pos: Offset): NormalizedPoint = NormalizedPoint(
                        x = ((pos.x - rect.left) / rect.width).coerceIn(0f, 1f),
                        y = ((pos.y - rect.top) / rect.height).coerceIn(0f, 1f)
                    )

                    val pts = mutableListOf(toNorm(down.position))
                    var lastPx = down.position
                    livePoints = pts.toList()
                    down.consume()

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!change.pressed) break
                            if (change.positionChanged()) {
                                val dist = hypot(
                                    (change.position.x - lastPx.x).toDouble(),
                                    (change.position.y - lastPx.y).toDouble()
                                )
                                if (dist >= 2.5) {
                                    pts.add(toNorm(change.position))
                                    lastPx = change.position
                                    livePoints = pts.toList()
                                }
                                change.consume()
                            }
                        }
                    } finally {
                        val committed = pts.toList()
                        livePoints = emptyList()
                        if (committed.isNotEmpty()) {
                            latestCommit(committed)
                        }
                    }
                }
            }
    ) {
        if (livePoints.isEmpty()) return@Canvas
        val minDim = min(imageRect.width, imageRect.height).coerceAtLeast(1f)
        val strokePx = when (brushMode) {
            BrushMode.HIGHLIGHTER -> (brushWidthNorm * 1.8f * minDim).coerceAtLeast(3f)
            else -> (brushWidthNorm * minDim).coerceAtLeast(2f)
        }
        val previewColor = when (brushMode) {
            BrushMode.PEN -> Color(brushColorArgb)
            BrushMode.HIGHLIGHTER -> Color((brushColorArgb and 0x00FFFFFF) or (0x72 shl 24))
            BrushMode.MOSAIC_BRUSH -> Color.White.copy(alpha = 0.45f)
            BrushMode.BLUR_BRUSH -> Color(0xFF90CAF9).copy(alpha = 0.45f)
            BrushMode.ERASER -> Color(0xFFFF8A80).copy(alpha = 0.42f)
        }

        if (livePoints.size == 1) {
            val pt = livePoints[0]
            drawCircle(
                color = previewColor,
                radius = strokePx * 0.5f,
                center = Offset(
                    imageRect.left + pt.x * imageRect.width,
                    imageRect.top + pt.y * imageRect.height
                )
            )
        } else {
            val path = Path().apply {
                val p0 = livePoints[0]
                moveTo(imageRect.left + p0.x * imageRect.width, imageRect.top + p0.y * imageRect.height)
                for (i in 1 until livePoints.size) {
                    val p = livePoints[i]
                    lineTo(imageRect.left + p.x * imageRect.width, imageRect.top + p.y * imageRect.height)
                }
            }
            drawPath(
                path = path,
                color = previewColor,
                style = Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
        // Keep parameter referenced so Compose tracks mosaic block sizing cleanly if extended.
        if (mosaicBlockSizeNorm < 0f) Unit
    }
}

@Composable
private fun OverlayInteractionLayer(
    imageRect: Rect,
    canvasWidth: Int,
    canvasHeight: Int,
    overlays: List<OverlayLayer>,
    selectedOverlayId: Long?,
    preparedSelectedOrigin: OverlayLayer?,
    liveTransform: LiveOverlayTransform?,
    stickerAssets: Map<String, LoadedStickerAsset>,
    onSelectOverlay: (OverlayLayer?) -> Unit,
    onLiveTransformChange: (LiveOverlayTransform?) -> Unit,
    onTransformCommit: (OverlayLayer) -> Unit
) {
    val latestRect by rememberUpdatedState(imageRect)
    val latestCanvasW by rememberUpdatedState(canvasWidth)
    val latestCanvasH by rememberUpdatedState(canvasHeight)
    val latestOverlays by rememberUpdatedState(overlays)
    val latestSelectedId by rememberUpdatedState(selectedOverlayId)
    val latestPreparedOrigin by rememberUpdatedState(preparedSelectedOrigin)
    val latestAssets by rememberUpdatedState(stickerAssets)
    val latestOnSelect by rememberUpdatedState(onSelectOverlay)
    val latestOnLiveChange by rememberUpdatedState(onLiveTransformChange)
    val latestOnCommit by rememberUpdatedState(onTransformCommit)

    val touchPadPx = with(LocalDensity.current) { 22.dp.toPx() }
    val selectionAccent = MaterialTheme.colorScheme.primary

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val rect = latestRect
                    if (rect.width <= 1f || rect.height <= 1f) return@awaitEachGesture

                    val hit = hitTestOverlays(
                        pointPx = down.position,
                        imageRect = rect,
                        canvasW = latestCanvasW,
                        canvasH = latestCanvasH,
                        overlays = latestOverlays,
                        stickerAssets = latestAssets,
                        touchPadPx = touchPadPx
                    )

                    var activeLayer: OverlayLayer? = hit ?: latestOverlays.firstOrNull {
                        it.id == latestSelectedId
                    }
                    if (hit != null && hit.id != latestSelectedId) {
                        latestOnSelect(hit)
                    }

                    // Anchor GPU deltas to the layer pose currently baked into selectedBitmap.
                    val gpuOrigin = if (activeLayer != null &&
                        latestPreparedOrigin?.id == activeLayer.id
                    ) {
                        latestPreparedOrigin
                    } else {
                        activeLayer
                    }

                    val downPos = down.position
                    var movedTotal = 0f
                    var transformed = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        val target = activeLayer ?: continue
                        val pan = event.calculatePan()
                        val zoom = if (pressed.size >= 2) event.calculateZoom() else 1f
                        val rot = if (pressed.size >= 2) event.calculateRotation() else 0f

                        if (pan != Offset.Zero || zoom != 1f || rot != 0f) {
                            movedTotal += hypot(pan.x.toDouble(), pan.y.toDouble()).toFloat()
                            val canDrag = hit != null || pressed.size >= 2 ||
                                (activeLayer.id == latestSelectedId && movedTotal > 8f)
                            if (canDrag) {
                                val dxNorm = pan.x / rect.width
                                val dyNorm = pan.y / rect.height
                                val updated = transformOverlayLayer(
                                    layer = target,
                                    dxNorm = dxNorm,
                                    dyNorm = dyNorm,
                                    zoomFactor = zoom,
                                    rotationDeltaDeg = rot
                                )
                                activeLayer = updated
                                transformed = true
                                val origin = latestPreparedOrigin?.takeIf { it.id == updated.id }
                                    ?: gpuOrigin
                                    ?: target
                                latestOnLiveChange(
                                    computeLiveTransformForLayer(
                                        origin = origin,
                                        target = updated,
                                        awaitingCommitBake = false
                                    )
                                )
                                event.changes.forEach {
                                    if (it.positionChanged()) it.consume()
                                }
                            }
                        }
                    }

                    if (transformed && activeLayer != null) {
                        val origin = latestPreparedOrigin?.takeIf { it.id == activeLayer.id }
                            ?: gpuOrigin
                            ?: activeLayer
                        latestOnLiveChange(
                            computeLiveTransformForLayer(
                                origin = origin,
                                target = activeLayer,
                                awaitingCommitBake = true
                            )
                        )
                        latestOnCommit(activeLayer)
                    } else if (hit == null && movedTotal < 10f && rect.contains(downPos)) {
                        latestOnSelect(null)
                    }
                }
            }
    ) {
        val baseSelected = overlays.firstOrNull { it.id == selectedOverlayId } ?: return@Canvas
        val selected = if (liveTransform != null && liveTransform.layerId == baseSelected.id) {
            liveTransform.currentLayer
        } else {
            baseSelected
        }
        val (boxW, boxH) = estimateOverlayScreenSizePx(
            layer = selected,
            imageRect = imageRect,
            canvasW = canvasWidth,
            canvasH = canvasHeight,
            stickerAssets = stickerAssets
        )
        val cx = imageRect.left + selected.centerX * imageRect.width
        val cy = imageRect.top + selected.centerY * imageRect.height
        val pad = 8.dp.toPx()
        val rectW = boxW + pad * 2f
        val rectH = boxH + pad * 2f
        val topLeft = Offset(cx - rectW * 0.5f, cy - rectH * 0.5f)
        val cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        val dotRadius = 4.5.dp.toPx()

        rotate(degrees = selected.rotationDeg, pivot = Offset(cx, cy)) {
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.45f),
                topLeft = topLeft,
                size = Size(rectW, rectH),
                cornerRadius = cornerRadius,
                style = Stroke(width = 3.2.dp.toPx())
            )
            drawRoundRect(
                color = selectionAccent,
                topLeft = topLeft,
                size = Size(rectW, rectH),
                cornerRadius = cornerRadius,
                style = Stroke(width = 1.8.dp.toPx())
            )
            val corners = listOf(
                Offset(topLeft.x, topLeft.y),
                Offset(topLeft.x + rectW, topLeft.y),
                Offset(topLeft.x, topLeft.y + rectH),
                Offset(topLeft.x + rectW, topLeft.y + rectH)
            )
            for (pt in corners) {
                drawCircle(color = selectionAccent, radius = dotRadius, center = pt)
                drawCircle(color = Color.White, radius = dotRadius * 0.52f, center = pt)
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Geometry, Crop Ratio, and Overlay Hit-Test Helpers
// -----------------------------------------------------------------------------

private fun computeFitRect(
    containerW: Float,
    containerH: Float,
    contentW: Int,
    contentH: Int,
    insetPx: Float
): Rect {
    if (containerW <= 1f || containerH <= 1f || contentW <= 0 || contentH <= 0) {
        return Rect.Zero
    }
    val availW = (containerW - insetPx * 2f).coerceAtLeast(1f)
    val availH = (containerH - insetPx * 2f).coerceAtLeast(1f)
    val scale = min(availW / contentW.toFloat(), availH / contentH.toFloat())
    val drawW = contentW * scale
    val drawH = contentH * scale
    val left = (containerW - drawW) * 0.5f
    val top = (containerH - drawH) * 0.5f
    return Rect(left, top, left + drawW, top + drawH)
}

private fun resolveLockedNormRatio(preset: CropAspectPreset, imageAspect: Float): Float? {
    val safeImgAspect = imageAspect.coerceIn(0.05f, 20f)
    return when (preset) {
        CropAspectPreset.FREE -> null
        CropAspectPreset.ORIGINAL -> 1f
        else -> preset.ratio?.let { targetPixelRatio -> targetPixelRatio / safeImgAspect }
    }
}

private fun applyAspectPresetToCrop(
    crop: CropTransformState,
    preset: CropAspectPreset,
    imageAspect: Float
): CropTransformState {
    val normRatio = resolveLockedNormRatio(preset, imageAspect)
        ?: return crop.copy(aspectPreset = preset)

    val centerX = (crop.cropLeft + crop.cropRight) * 0.5f
    val centerY = (crop.cropTop + crop.cropBottom) * 0.5f

    var newW: Float
    var newH: Float
    if (normRatio >= 1f) {
        newW = 1f
        newH = (1f / normRatio).coerceIn(MIN_CROP_NORM, 1f)
        newW = (newH * normRatio).coerceIn(MIN_CROP_NORM, 1f)
    } else {
        newH = 1f
        newW = normRatio.coerceIn(MIN_CROP_NORM, 1f)
        newH = (newW / normRatio).coerceIn(MIN_CROP_NORM, 1f)
    }

    var left = (centerX - newW * 0.5f).coerceIn(0f, 1f - newW)
    var top = (centerY - newH * 0.5f).coerceIn(0f, 1f - newH)
    left = left.coerceIn(0f, 1f - newW)
    top = top.coerceIn(0f, 1f - newH)

    return crop.copy(
        cropLeft = left,
        cropTop = top,
        cropRight = (left + newW).coerceIn(MIN_CROP_NORM, 1f),
        cropBottom = (top + newH).coerceIn(MIN_CROP_NORM, 1f),
        aspectPreset = preset
    )
}

private fun hitTestCropHandle(pos: Offset, cropRect: Rect, slopPx: Float): CropDragHandle {
    fun near(a: Offset, b: Offset): Boolean =
        abs(a.x - b.x) <= slopPx && abs(a.y - b.y) <= slopPx

    if (near(pos, Offset(cropRect.left, cropRect.top))) return CropDragHandle.TOP_LEFT
    if (near(pos, Offset(cropRect.right, cropRect.top))) return CropDragHandle.TOP_RIGHT
    if (near(pos, Offset(cropRect.left, cropRect.bottom))) return CropDragHandle.BOTTOM_LEFT
    if (near(pos, Offset(cropRect.right, cropRect.bottom))) return CropDragHandle.BOTTOM_RIGHT

    if (abs(pos.x - cropRect.left) <= slopPx && pos.y in (cropRect.top - slopPx)..(cropRect.bottom + slopPx)) {
        return CropDragHandle.LEFT
    }
    if (abs(pos.x - cropRect.right) <= slopPx && pos.y in (cropRect.top - slopPx)..(cropRect.bottom + slopPx)) {
        return CropDragHandle.RIGHT
    }
    if (abs(pos.y - cropRect.top) <= slopPx && pos.x in (cropRect.left - slopPx)..(cropRect.right + slopPx)) {
        return CropDragHandle.TOP
    }
    if (abs(pos.y - cropRect.bottom) <= slopPx && pos.x in (cropRect.left - slopPx)..(cropRect.right + slopPx)) {
        return CropDragHandle.BOTTOM
    }
    if (cropRect.contains(pos)) return CropDragHandle.MOVE
    return CropDragHandle.NONE
}

private fun applyCropDragDelta(
    crop: CropTransformState,
    handle: CropDragHandle,
    dxNorm: Float,
    dyNorm: Float,
    lockedNormRatio: Float?
): CropTransformState {
    var l = crop.cropLeft
    var t = crop.cropTop
    var r = crop.cropRight
    var b = crop.cropBottom

    if (handle == CropDragHandle.MOVE) {
        val w = r - l
        val h = b - t
        val nextL = (l + dxNorm).coerceIn(0f, (1f - w).coerceAtLeast(0f))
        val nextT = (t + dyNorm).coerceIn(0f, (1f - h).coerceAtLeast(0f))
        return crop.copy(
            cropLeft = nextL,
            cropTop = nextT,
            cropRight = nextL + w,
            cropBottom = nextT + h
        )
    }

    if (lockedNormRatio == null) {
        when (handle) {
            CropDragHandle.LEFT -> l = (l + dxNorm).coerceIn(0f, r - MIN_CROP_NORM)
            CropDragHandle.RIGHT -> r = (r + dxNorm).coerceIn(l + MIN_CROP_NORM, 1f)
            CropDragHandle.TOP -> t = (t + dyNorm).coerceIn(0f, b - MIN_CROP_NORM)
            CropDragHandle.BOTTOM -> b = (b + dyNorm).coerceIn(t + MIN_CROP_NORM, 1f)
            CropDragHandle.TOP_LEFT -> {
                l = (l + dxNorm).coerceIn(0f, r - MIN_CROP_NORM)
                t = (t + dyNorm).coerceIn(0f, b - MIN_CROP_NORM)
            }
            CropDragHandle.TOP_RIGHT -> {
                r = (r + dxNorm).coerceIn(l + MIN_CROP_NORM, 1f)
                t = (t + dyNorm).coerceIn(0f, b - MIN_CROP_NORM)
            }
            CropDragHandle.BOTTOM_LEFT -> {
                l = (l + dxNorm).coerceIn(0f, r - MIN_CROP_NORM)
                b = (b + dyNorm).coerceIn(t + MIN_CROP_NORM, 1f)
            }
            CropDragHandle.BOTTOM_RIGHT -> {
                r = (r + dxNorm).coerceIn(l + MIN_CROP_NORM, 1f)
                b = (b + dyNorm).coerceIn(t + MIN_CROP_NORM, 1f)
            }
            else -> Unit
        }
        return crop.copy(cropLeft = l, cropTop = t, cropRight = r, cropBottom = b)
    }

    // Aspect-ratio-locked resizing anchored at opposite corner/center
    val minW = max(MIN_CROP_NORM, MIN_CROP_NORM * lockedNormRatio)
    val minH = max(MIN_CROP_NORM, MIN_CROP_NORM / lockedNormRatio)

    when (handle) {
        CropDragHandle.TOP_LEFT -> {
            val anchorR = r
            val anchorB = b
            val maxW = min(anchorR, anchorB * lockedNormRatio)
            val desiredW = (anchorR - (l + dxNorm)).coerceIn(minW, maxW.coerceAtLeast(minW))
            val desiredH = (desiredW / lockedNormRatio).coerceAtLeast(minH)
            l = (anchorR - desiredW).coerceIn(0f, anchorR - MIN_CROP_NORM)
            t = (anchorB - desiredH).coerceIn(0f, anchorB - MIN_CROP_NORM)
        }

        CropDragHandle.TOP_RIGHT -> {
            val anchorL = l
            val anchorB = b
            val maxW = min(1f - anchorL, anchorB * lockedNormRatio)
            val desiredW = ((r + dxNorm) - anchorL).coerceIn(minW, maxW.coerceAtLeast(minW))
            val desiredH = (desiredW / lockedNormRatio).coerceAtLeast(minH)
            r = (anchorL + desiredW).coerceIn(anchorL + MIN_CROP_NORM, 1f)
            t = (anchorB - desiredH).coerceIn(0f, anchorB - MIN_CROP_NORM)
        }

        CropDragHandle.BOTTOM_LEFT -> {
            val anchorR = r
            val anchorT = t
            val maxW = min(anchorR, (1f - anchorT) * lockedNormRatio)
            val desiredW = (anchorR - (l + dxNorm)).coerceIn(minW, maxW.coerceAtLeast(minW))
            val desiredH = (desiredW / lockedNormRatio).coerceAtLeast(minH)
            l = (anchorR - desiredW).coerceIn(0f, anchorR - MIN_CROP_NORM)
            b = (anchorT + desiredH).coerceIn(anchorT + MIN_CROP_NORM, 1f)
        }

        CropDragHandle.BOTTOM_RIGHT -> {
            val anchorL = l
            val anchorT = t
            val maxW = min(1f - anchorL, (1f - anchorT) * lockedNormRatio)
            val desiredW = ((r + dxNorm) - anchorL).coerceIn(minW, maxW.coerceAtLeast(minW))
            val desiredH = (desiredW / lockedNormRatio).coerceAtLeast(minH)
            r = (anchorL + desiredW).coerceIn(anchorL + MIN_CROP_NORM, 1f)
            b = (anchorT + desiredH).coerceIn(anchorT + MIN_CROP_NORM, 1f)
        }

        CropDragHandle.LEFT, CropDragHandle.RIGHT -> {
            val cy = (t + b) * 0.5f
            val maxHalfH = min(cy, 1f - cy)
            val maxWFromH = maxHalfH * 2f * lockedNormRatio
            if (handle == CropDragHandle.LEFT) {
                val maxW = min(r, maxWFromH)
                val w = (r - (l + dxNorm)).coerceIn(minW, maxW.coerceAtLeast(minW))
                val h = w / lockedNormRatio
                l = (r - w).coerceIn(0f, r - MIN_CROP_NORM)
                t = (cy - h * 0.5f).coerceIn(0f, 1f - h)
                b = (t + h).coerceIn(t + MIN_CROP_NORM, 1f)
            } else {
                val maxW = min(1f - l, maxWFromH)
                val w = ((r + dxNorm) - l).coerceIn(minW, maxW.coerceAtLeast(minW))
                val h = w / lockedNormRatio
                r = (l + w).coerceIn(l + MIN_CROP_NORM, 1f)
                t = (cy - h * 0.5f).coerceIn(0f, 1f - h)
                b = (t + h).coerceIn(t + MIN_CROP_NORM, 1f)
            }
        }

        CropDragHandle.TOP, CropDragHandle.BOTTOM -> {
            val cx = (l + r) * 0.5f
            val maxHalfW = min(cx, 1f - cx)
            val maxHFromW = (maxHalfW * 2f) / lockedNormRatio
            if (handle == CropDragHandle.TOP) {
                val maxH = min(b, maxHFromW)
                val h = (b - (t + dyNorm)).coerceIn(minH, maxH.coerceAtLeast(minH))
                val w = h * lockedNormRatio
                t = (b - h).coerceIn(0f, b - MIN_CROP_NORM)
                l = (cx - w * 0.5f).coerceIn(0f, 1f - w)
                r = (l + w).coerceIn(l + MIN_CROP_NORM, 1f)
            } else {
                val maxH = min(1f - t, maxHFromW)
                val h = ((b + dyNorm) - t).coerceIn(minH, maxH.coerceAtLeast(minH))
                val w = h * lockedNormRatio
                b = (t + h).coerceIn(t + MIN_CROP_NORM, 1f)
                l = (cx - w * 0.5f).coerceIn(0f, 1f - w)
                r = (l + w).coerceIn(l + MIN_CROP_NORM, 1f)
            }
        }

        else -> Unit
    }

    return crop.copy(cropLeft = l, cropTop = t, cropRight = r, cropBottom = b)
}

private fun estimateOverlayScreenSizePx(
    layer: OverlayLayer,
    imageRect: Rect,
    canvasW: Int,
    canvasH: Int,
    stickerAssets: Map<String, LoadedStickerAsset>
): Pair<Float, Float> {
    val safeW = canvasW.coerceAtLeast(1)
    val safeH = canvasH.coerceAtLeast(1)
    val scaleX = imageRect.width / safeW.toFloat()
    val scaleY = imageRect.height / safeH.toFloat()

    return when (layer) {
        is StickerLayer -> {
            val asset = stickerAssets[layer.sourceUriString]
            val (pxW, pxH) = PhotoEditRenderer.computeStickerBoundsPx(
                layer = layer,
                canvasWidth = safeW,
                canvasHeight = safeH,
                aspectRatioOverride = asset?.aspectRatio
            )
            (pxW * scaleX) to (pxH * scaleY)
        }

        is ShapeLayer -> {
            (layer.widthNorm * imageRect.width).coerceAtLeast(24f) to
                (layer.heightNorm * imageRect.height).coerceAtLeast(24f)
        }

        is TextLayer -> {
            val minDrawDim = min(imageRect.width, imageRect.height)
            val textSizePx = (minDrawDim * 0.065f * layer.scale.coerceIn(0.25f, 5f))
                .coerceIn(10f, minDrawDim * 0.45f)
            val lines = layer.text.split('\n')
            val maxChars = lines.maxOfOrNull { it.length }?.coerceAtLeast(1) ?: 1
            val rawW = min(imageRect.width * 0.88f, maxChars * textSizePx * 0.62f + textSizePx * 1.1f)
            val rawH = lines.size * textSizePx * 1.28f + textSizePx * 0.65f
            rawW.coerceAtLeast(48f) to rawH.coerceAtLeast(32f)
        }
    }
}

private fun hitTestOverlays(
    pointPx: Offset,
    imageRect: Rect,
    canvasW: Int,
    canvasH: Int,
    overlays: List<OverlayLayer>,
    stickerAssets: Map<String, LoadedStickerAsset>,
    touchPadPx: Float
): OverlayLayer? {
    for (layer in overlays.asReversed()) {
        val cx = imageRect.left + layer.centerX * imageRect.width
        val cy = imageRect.top + layer.centerY * imageRect.height
        val (w, h) = estimateOverlayScreenSizePx(layer, imageRect, canvasW, canvasH, stickerAssets)
        val dx = pointPx.x - cx
        val dy = pointPx.y - cy
        val rad = (-layer.rotationDeg * PI / 180.0)
        val localX = (dx * cos(rad) - dy * sin(rad)).toFloat()
        val localY = (dx * sin(rad) + dy * cos(rad)).toFloat()
        if (abs(localX) <= w * 0.5f + touchPadPx && abs(localY) <= h * 0.5f + touchPadPx) {
            return layer
        }
    }
    return null
}

private fun transformOverlayLayer(
    layer: OverlayLayer,
    dxNorm: Float,
    dyNorm: Float,
    zoomFactor: Float,
    rotationDeltaDeg: Float
): OverlayLayer {
    val nextX = (layer.centerX + dxNorm).coerceIn(-0.75f, 1.75f)
    val nextY = (layer.centerY + dyNorm).coerceIn(-0.75f, 1.75f)
    val nextRot = normalizeAngleDeg(layer.rotationDeg + rotationDeltaDeg)

    return when (layer) {
        is TextLayer -> layer.copy(
            centerX = nextX,
            centerY = nextY,
            scale = (layer.scale * zoomFactor).coerceIn(0.35f, 4.0f),
            rotationDeg = nextRot
        )

        is StickerLayer -> layer.copy(
            centerX = nextX,
            centerY = nextY,
            scale = (layer.scale * zoomFactor).coerceIn(0.08f, 1.8f),
            rotationDeg = nextRot
        )

        is ShapeLayer -> layer.copy(
            centerX = nextX,
            centerY = nextY,
            widthNorm = (layer.widthNorm * zoomFactor).coerceIn(0.05f, 1.2f),
            heightNorm = (layer.heightNorm * zoomFactor).coerceIn(0.04f, 1.2f),
            rotationDeg = nextRot
        )
    }
}

private fun scaleDownForProxy(source: Bitmap, maxDimension: Int): Bitmap {
    val longest = max(source.width, source.height)
    if (longest <= maxDimension) return source
    val scale = maxDimension.toFloat() / longest.toFloat()
    val w = (source.width * scale).roundToInt().coerceAtLeast(1)
    val h = (source.height * scale).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, w, h, true)
}

private fun buildPreparedOverlayLayers(req: OverlayRenderRequest): PreparedOverlayLayers? {
    val base = req.base
    if (base.isRecycled) return null
    val overlays = req.overlays
    if (overlays.isEmpty()) return null

    val renderW: Int
    val renderH: Int
    if (req.fastProxy && max(base.width, base.height) > SCRUB_MAX_DIMENSION) {
        val s = SCRUB_MAX_DIMENSION.toFloat() / max(base.width, base.height).toFloat()
        renderW = (base.width * s).roundToInt().coerceAtLeast(1)
        renderH = (base.height * s).roundToInt().coerceAtLeast(1)
    } else {
        renderW = base.width
        renderH = base.height
    }

    val selectedIdx = if (req.selectedOverlayId != null) {
        overlays.indexOfFirst { it.id == req.selectedOverlayId }
    } else {
        -1
    }

    if (selectedIdx < 0) {
        val combined = PhotoEditRenderer.renderOverlaysOnly(
            baseWithStrokes = base,
            overlays = overlays,
            stickerAssets = req.assets,
            frameTimeMs = req.frameTimeMs
        )
        return PreparedOverlayLayers(
            belowBitmap = combined,
            selectedLayerId = null,
            selectedLayerOrigin = null,
            selectedBitmap = null,
            aboveBitmap = null
        )
    }

    val belowList = overlays.subList(0, selectedIdx)
    val selectedLayer = overlays[selectedIdx]
    val aboveList = overlays.subList(selectedIdx + 1, overlays.size)

    val belowBitmap = if (belowList.isEmpty()) {
        base
    } else {
        PhotoEditRenderer.renderOverlaysOnly(
            baseWithStrokes = base,
            overlays = belowList,
            stickerAssets = req.assets,
            frameTimeMs = req.frameTimeMs
        )
    }
    val centeredSelected = selectedLayer.centeredAtCanvasMid()
    val selectedBitmap = PhotoEditRenderer.renderOverlaysTransparent(
        width = renderW,
        height = renderH,
        overlays = listOf(centeredSelected),
        stickerAssets = req.assets,
        frameTimeMs = req.frameTimeMs
    )
    val aboveBitmap = if (aboveList.isEmpty()) {
        null
    } else {
        PhotoEditRenderer.renderOverlaysTransparent(
            width = renderW,
            height = renderH,
            overlays = aboveList,
            stickerAssets = req.assets,
            frameTimeMs = req.frameTimeMs
        )
    }
    return PreparedOverlayLayers(
        belowBitmap = belowBitmap,
        selectedLayerId = selectedLayer.id,
        selectedLayerOrigin = selectedLayer,
        selectedBitmap = selectedBitmap,
        aboveBitmap = aboveBitmap
    )
}

private fun canPreviewOverlayViaGpu(origin: OverlayLayer, target: OverlayLayer): Boolean {
    if (origin.id != target.id) return false
    return when {
        origin is TextLayer && target is TextLayer ->
            origin.text == target.text &&
                origin.colorArgb == target.colorArgb &&
                origin.backgroundStyle == target.backgroundStyle &&
                origin.bold == target.bold &&
                origin.opacity == target.opacity &&
                origin.shadow == target.shadow

        origin is StickerLayer && target is StickerLayer ->
            origin.sourceUriString == target.sourceUriString &&
                origin.isAnimatedGif == target.isAnimatedGif &&
                origin.aspectRatio == target.aspectRatio &&
                origin.flipHorizontal == target.flipHorizontal &&
                origin.opacity == target.opacity &&
                origin.shadow == target.shadow

        origin is ShapeLayer && target is ShapeLayer -> {
            val ratioOrigin = origin.widthNorm / origin.heightNorm.coerceAtLeast(1e-4f)
            val ratioTarget = target.widthNorm / target.heightNorm.coerceAtLeast(1e-4f)
            origin.kind == target.kind &&
                origin.colorArgb == target.colorArgb &&
                origin.filled == target.filled &&
                origin.strokeWidthNorm == target.strokeWidthNorm &&
                origin.opacity == target.opacity &&
                origin.shadow == target.shadow &&
                abs(ratioOrigin - ratioTarget) < 1e-3f
        }

        else -> false
    }
}

private fun computeLiveTransformForLayer(
    origin: OverlayLayer,
    target: OverlayLayer,
    awaitingCommitBake: Boolean
): LiveOverlayTransform {
    val zoom = when {
        origin is TextLayer && target is TextLayer ->
            (target.scale / origin.scale.coerceAtLeast(1e-4f)).coerceIn(0.1f, 8f)
        origin is StickerLayer && target is StickerLayer ->
            (target.scale / origin.scale.coerceAtLeast(1e-4f)).coerceIn(0.1f, 8f)
        origin is ShapeLayer && target is ShapeLayer ->
            (target.widthNorm / origin.widthNorm.coerceAtLeast(1e-4f)).coerceIn(0.1f, 8f)
        else -> 1f
    }
    return LiveOverlayTransform(
        layerId = target.id,
        originLayer = origin,
        currentLayer = target,
        dxNorm = target.centerX - origin.centerX,
        dyNorm = target.centerY - origin.centerY,
        zoomFactor = zoom,
        rotationDeltaDeg = normalizeAngleDeg(target.rotationDeg - origin.rotationDeg),
        awaitingCommitBake = awaitingCommitBake
    )
}

private fun OverlayLayer.centeredAtCanvasMid(): OverlayLayer = when (this) {
    is TextLayer -> copy(centerX = 0.5f, centerY = 0.5f)
    is StickerLayer -> copy(centerX = 0.5f, centerY = 0.5f)
    is ShapeLayer -> copy(centerX = 0.5f, centerY = 0.5f)
}

private fun normalizeAngleDeg(angle: Float): Float {
    var a = angle % 360f
    if (a > 180f) a -= 360f
    if (a < -180f) a += 360f
    return a
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
