package app.flameproject.gallery.ui.screens.editor

import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BlurCircular
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.Gif
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Rotate90DegreesCcw
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbShade
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.flameproject.gallery.R
import app.flameproject.gallery.data.editor.BrushMode
import app.flameproject.gallery.data.editor.ColorAdjustState
import app.flameproject.gallery.data.editor.CropAspectPreset
import app.flameproject.gallery.data.editor.CropTransformState
import app.flameproject.gallery.data.editor.DropShadowStyle
import app.flameproject.gallery.data.editor.EffectCategory
import app.flameproject.gallery.data.editor.EffectLayer
import app.flameproject.gallery.data.editor.EffectType
import app.flameproject.gallery.data.editor.ExportFormat
import app.flameproject.gallery.data.editor.PhotoFilterPreset
import app.flameproject.gallery.data.editor.PhotoSaveOptions
import app.flameproject.gallery.data.editor.ShapeKind
import app.flameproject.gallery.data.editor.ShapeLayer
import app.flameproject.gallery.data.editor.StickerLayer
import app.flameproject.gallery.data.editor.TextBackgroundStyle
import app.flameproject.gallery.data.editor.TextLayer
import app.flameproject.gallery.ui.components.consumeHorizontalNestedScroll
import app.flameproject.gallery.ui.components.horizontalFadingEdge
import app.flameproject.gallery.ui.motion.AppMotion
import app.flameproject.gallery.ui.motion.bounceClickable
import app.flameproject.gallery.ui.theme.AppShapes
import app.flameproject.gallery.ui.theme.animatedUniformShape
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class EditorToolTab {
    CROP,
    ADJUST,
    FILTERS,
    EFFECTS,
    MARKUP,
    STICKERS,
    TEXT
}

enum class MarkupSubMode {
    BRUSH,
    SHAPES
}

enum class AdjustParam(
    @StringRes val labelRes: Int,
    val minVal: Float,
    val maxVal: Float
) {
    BRIGHTNESS(R.string.editor_adjust_brightness, -1f, 1f),
    CONTRAST(R.string.editor_adjust_contrast, -1f, 1f),
    SATURATION(R.string.editor_adjust_saturation, -1f, 1f),
    WARMTH(R.string.editor_adjust_warmth, -1f, 1f),
    TINT(R.string.editor_adjust_tint, -1f, 1f),
    HIGHLIGHTS(R.string.editor_adjust_highlights, -1f, 1f),
    SHADOWS(R.string.editor_adjust_shadows, -1f, 1f),
    VIGNETTE(R.string.editor_adjust_vignette, 0f, 1f)
}

internal val EditorCanvasBackground = Color(0xFF0E0E12)

internal val EditorPaletteColors = listOf(
    0xFFFFFFFF.toInt(),
    0xFF141418.toInt(),
    0xFFFF5252.toInt(),
    0xFFFF9800.toInt(),
    0xFFFFEB3B.toInt(),
    0xFF4CAF50.toInt(),
    0xFF26C6DA.toInt(),
    0xFF448AFF.toInt(),
    0xFFB388FF.toInt(),
    0xFFFF80AB.toInt()
)

internal val EditorShadowColors = listOf(
    0xFF000000.toInt(),
    0xFF334155.toInt(),
    0xFF1E3A8A.toInt(),
    0xFFBE123C.toInt(),
    0xFFB45309.toInt(),
    0xFF0F766E.toInt(),
    0xFFFFFFFF.toInt()
)

/**
 * Derives a dark expressive color scheme for the photo editor while preserving the active
 * HCT accent palette regardless of whether the host app is in light or dark theme.
 */
internal fun buildEditorDarkColorScheme(base: ColorScheme): ColorScheme {
    val accent = base.primaryFixed
    val onAccent = base.onPrimaryFixed
    val secondary = base.secondaryFixed
    val tertiary = base.tertiaryFixed
    val surfaceBase = Color(0xFF16161C)
    return darkColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = lerp(surfaceBase, accent, 0.36f),
        onPrimaryContainer = lerp(accent, Color.White, 0.55f),
        secondary = secondary,
        onSecondary = base.onSecondaryFixed,
        secondaryContainer = lerp(surfaceBase, secondary, 0.28f),
        onSecondaryContainer = lerp(secondary, Color.White, 0.45f),
        tertiary = tertiary,
        onTertiary = base.onTertiaryFixed,
        tertiaryContainer = lerp(surfaceBase, tertiary, 0.30f),
        onTertiaryContainer = lerp(tertiary, Color.White, 0.45f),
        background = EditorCanvasBackground,
        onBackground = Color(0xFFF3F3F7),
        surface = Color(0xFF14141A),
        onSurface = Color(0xFFF3F3F7),
        surfaceVariant = Color(0xFF24242E),
        onSurfaceVariant = Color(0xFFB8B8C8),
        surfaceContainerLowest = EditorCanvasBackground,
        surfaceContainerLow = Color(0xFF15151C),
        surfaceContainer = Color(0xFF1D1D26),
        surfaceContainerHigh = Color(0xFF262632),
        surfaceContainerHighest = Color(0xFF323242),
        outline = Color(0xFF4A4A5A),
        outlineVariant = Color(0xFF2E2E3A),
        error = Color(0xFFFF8A80),
        onError = Color(0xFF420006),
        errorContainer = Color(0xFF4D1A1F),
        onErrorContainer = Color(0xFFFFDAD6),
        primaryFixed = accent,
        onPrimaryFixed = onAccent,
        primaryFixedDim = base.primaryFixedDim,
        secondaryFixed = secondary,
        onSecondaryFixed = base.onSecondaryFixed,
        tertiaryFixed = tertiary,
        onTertiaryFixed = base.onTertiaryFixed
    )
}

@StringRes
internal fun EditorToolTab.labelRes(): Int = when (this) {
    EditorToolTab.CROP -> R.string.editor_tab_crop
    EditorToolTab.ADJUST -> R.string.editor_tab_adjust
    EditorToolTab.FILTERS -> R.string.editor_tab_filters
    EditorToolTab.EFFECTS -> R.string.editor_tab_effects
    EditorToolTab.MARKUP -> R.string.editor_tab_markup
    EditorToolTab.STICKERS -> R.string.editor_tab_stickers
    EditorToolTab.TEXT -> R.string.editor_tab_text
}

internal fun EditorToolTab.icon(): ImageVector = when (this) {
    EditorToolTab.CROP -> Icons.Rounded.Crop
    EditorToolTab.ADJUST -> Icons.Rounded.Tune
    EditorToolTab.FILTERS -> Icons.Rounded.FilterVintage
    EditorToolTab.EFFECTS -> Icons.Rounded.BlurOn
    EditorToolTab.MARKUP -> Icons.Rounded.Brush
    EditorToolTab.STICKERS -> Icons.Rounded.AddPhotoAlternate
    EditorToolTab.TEXT -> Icons.Rounded.Title
}

// -----------------------------------------------------------------------------
// 1. Crop & Transform Panel
// -----------------------------------------------------------------------------

@Composable
fun CropToolPanel(
    crop: CropTransformState,
    isExpanded: Boolean = false,
    onSelectAspect: (CropAspectPreset) -> Unit,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onStraightenPreview: (Float) -> Unit,
    onStraightenCommit: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var previousDeg by remember { mutableFloatStateOf(crop.straightenDeg) }
    val aspectScroll = rememberScrollState()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedContent(
            targetState = isExpanded,
            transitionSpec = editorExpandLayoutSpec(),
            label = "CropAspectLayout"
        ) { expanded ->
            if (expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (rowPresets in CropAspectPreset.entries.chunked(4)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (preset in rowPresets) {
                                EditorPillChip(
                                    label = stringResource(preset.labelRes()),
                                    selected = crop.aspectPreset == preset,
                                    onClick = { onSelectAspect(preset) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(4 - rowPresets.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .consumeHorizontalNestedScroll()
                        .horizontalFadingEdge(aspectScroll)
                        .horizontalScroll(aspectScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (preset in CropAspectPreset.entries) {
                        EditorPillChip(
                            label = stringResource(preset.labelRes()),
                            selected = crop.aspectPreset == preset,
                            onClick = { onSelectAspect(preset) }
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditorIconPill(
                icon = Icons.Rounded.Rotate90DegreesCcw,
                contentDescription = stringResource(R.string.editor_rotate_left),
                onClick = onRotateLeft,
                modifier = Modifier.weight(1f)
            )
            EditorIconPill(
                icon = Icons.Rounded.Rotate90DegreesCw,
                contentDescription = stringResource(R.string.editor_rotate_right),
                onClick = onRotateRight,
                modifier = Modifier.weight(1f)
            )
            EditorIconPill(
                icon = Icons.Rounded.Flip,
                contentDescription = stringResource(R.string.editor_flip_horizontal),
                highlighted = crop.flipHorizontal,
                onClick = onFlipHorizontal,
                modifier = Modifier.weight(1f)
            )
            EditorIconPill(
                icon = Icons.Rounded.SwapVert,
                contentDescription = stringResource(R.string.editor_flip_vertical),
                highlighted = crop.flipVertical,
                onClick = onFlipVertical,
                modifier = Modifier.weight(1f)
            )
        }

        val degFormatted = remember(crop.straightenDeg) {
            if (abs(crop.straightenDeg) < 0.05f) {
                "0"
            } else {
                String.format(Locale.US, "%+.1f", crop.straightenDeg)
            }
        }
        EditorSliderRow(
            label = stringResource(R.string.editor_straighten),
            valueText = stringResource(R.string.editor_degrees_format, degFormatted),
            value = crop.straightenDeg,
            valueRange = -45f..45f,
            isModified = abs(crop.straightenDeg) >= 0.05f,
            onValueChange = { raw ->
                val snapped = if (abs(raw) < 0.85f) 0f else (raw * 10f).roundToInt() / 10f
                val crossedZero = (previousDeg < 0f && snapped >= 0f) ||
                    (previousDeg > 0f && snapped <= 0f) ||
                    (previousDeg != 0f && snapped == 0f)
                if (crossedZero) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                previousDeg = snapped
                onStraightenPreview(snapped)
            },
            onValueChangeFinished = { onStraightenCommit(previousDeg) },
            onResetValue = {
                previousDeg = 0f
                onStraightenCommit(0f)
            }
        )
    }
}

// -----------------------------------------------------------------------------
// 2. Adjustments Panel
// -----------------------------------------------------------------------------

@Composable
fun AdjustToolPanel(
    adjust: ColorAdjustState,
    selectedParam: AdjustParam,
    isExpanded: Boolean = false,
    onSelectParam: (AdjustParam) -> Unit,
    onAutoEnhance: () -> Unit,
    onParamPreview: (AdjustParam, Float) -> Unit,
    onParamCommit: (AdjustParam, Float) -> Unit
) {
    val paramScroll = rememberScrollState()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onAutoEnhance,
                shape = AppShapes.Pill,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.height(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoFixHigh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.editor_auto_enhance),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        AnimatedContent(
            targetState = isExpanded,
            transitionSpec = editorExpandLayoutSpec(),
            label = "AdjustParamsLayout"
        ) { expanded ->
            if (expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (rowParams in AdjustParam.entries.chunked(4)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (param in rowParams) {
                                val activeDot = abs(adjust.valueFor(param)) > 0.005f
                                EditorPillChip(
                                    label = stringResource(param.labelRes),
                                    selected = selectedParam == param,
                                    showActiveDot = activeDot,
                                    onClick = { onSelectParam(param) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(4 - rowParams.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .consumeHorizontalNestedScroll()
                        .horizontalFadingEdge(paramScroll)
                        .horizontalScroll(paramScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (param in AdjustParam.entries) {
                        val activeDot = abs(adjust.valueFor(param)) > 0.005f
                        EditorPillChip(
                            label = stringResource(param.labelRes),
                            selected = selectedParam == param,
                            showActiveDot = activeDot,
                            onClick = { onSelectParam(param) }
                        )
                    }
                }
            }
        }

        AnimatedContent(
            targetState = selectedParam,
            transitionSpec = editorHorizontalSlideSpec { init, target ->
                target.ordinal - init.ordinal
            },
            label = "AdjustSliderSwitch"
        ) { param ->
            val paramVal = adjust.valueFor(param)
            val paramLabel = remember(param, paramVal) {
                val scaled = (paramVal * 100f).roundToInt()
                when {
                    param == AdjustParam.VIGNETTE -> "$scaled"
                    scaled > 0 -> "+$scaled"
                    else -> "$scaled"
                }
            }
            EditorSliderRow(
                label = stringResource(param.labelRes),
                valueText = paramLabel,
                value = paramVal,
                valueRange = param.minVal..param.maxVal,
                isModified = abs(paramVal) > 0.005f,
                onValueChange = { onParamPreview(param, it) },
                onValueChangeFinished = { latest -> onParamCommit(param, latest) },
                onResetValue = { onParamCommit(param, 0f) }
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 3. Filters Panel
// -----------------------------------------------------------------------------

@Composable
fun FiltersToolPanel(
    selectedFilter: PhotoFilterPreset,
    filterStrength: Float,
    thumbnails: Map<PhotoFilterPreset, Bitmap>,
    isExpanded: Boolean = false,
    onSelectFilter: (PhotoFilterPreset) -> Unit,
    onStrengthPreview: (Float) -> Unit,
    onStrengthCommit: (Float) -> Unit
) {
    val listState = rememberLazyListState()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedContent(
            targetState = isExpanded,
            transitionSpec = editorExpandLayoutSpec(),
            label = "FiltersLayout"
        ) { expanded ->
            if (expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (rowPresets in PhotoFilterPreset.entries.chunked(5)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            for (preset in rowPresets) {
                                FilterPresetCard(
                                    preset = preset,
                                    isSelected = preset == selectedFilter,
                                    thumb = thumbnails[preset],
                                    onClick = { onSelectFilter(preset) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(5 - rowPresets.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                LazyRow(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .consumeHorizontalNestedScroll()
                        .horizontalFadingEdge(listState),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(PhotoFilterPreset.entries, key = { it.name }) { preset ->
                        FilterPresetCard(
                            preset = preset,
                            isSelected = preset == selectedFilter,
                            thumb = thumbnails[preset],
                            onClick = { onSelectFilter(preset) },
                            modifier = Modifier.width(68.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = selectedFilter != PhotoFilterPreset.ORIGINAL,
            enter = fadeIn(AppMotion.fastSpec()) + expandVertically(AppMotion.spatialSpec()),
            exit = fadeOut(AppMotion.fastSpec()) + shrinkVertically(AppMotion.spatialSpec())
        ) {
            EditorSliderRow(
                label = stringResource(R.string.editor_filter_intensity),
                valueText = stringResource(
                    R.string.editor_percent_format,
                    (filterStrength * 100f).roundToInt()
                ),
                value = filterStrength,
                valueRange = 0f..1f,
                isModified = abs(filterStrength - 1f) > 0.01f,
                onValueChange = onStrengthPreview,
                onValueChangeFinished = { latest -> onStrengthCommit(latest) },
                onResetValue = { onStrengthCommit(1f) }
            )
        }
    }
}

@Composable
internal fun FilterPresetCard(
    preset: PhotoFilterPreset,
    isSelected: Boolean,
    thumb: Bitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = animatedUniformShape(
        radius = if (isSelected) 16.dp else 12.dp,
        label = "FilterThumbShape"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = AppMotion.fastSpec(),
        label = "FilterThumbBorder"
    )

    Column(
        modifier = modifier
            .bounceClickable(minScale = 0.94f, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    width = if (isSelected) 3.dp else 1.dp,
                    color = borderColor,
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            val thumbImage = remember(thumb) {
                if (thumb != null && !thumb.isRecycled) thumb.asImageBitmap() else null
            }
            if (thumbImage != null) {
                Image(
                    bitmap = thumbImage,
                    contentDescription = stringResource(preset.labelRes()),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .clip(AppShapes.Pill)
                .background(
                    if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Transparent
                    }
                )
                .padding(horizontal = if (isSelected) 6.dp else 2.dp, vertical = 1.dp)
        ) {
            Text(
                text = stringResource(preset.labelRes()),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 4. Photoshop-Style Effects Panel (6 Categories, 20 Effects, Stackable Layers)
// -----------------------------------------------------------------------------

@Composable
fun EffectsToolPanel(
    selectedCategory: EffectCategory,
    effects: List<EffectLayer>,
    selectedEffectId: Long?,
    onSelectCategory: (EffectCategory) -> Unit,
    onAddOrSelectEffect: (EffectType) -> Unit,
    onSelectEffectLayer: (Long) -> Unit,
    onToggleEffectEnabled: (Long) -> Unit,
    onRemoveEffect: (Long) -> Unit,
    onUpdateEffectPreview: (EffectLayer) -> Unit,
    onUpdateEffectCommit: (EffectLayer) -> Unit
) {
    var showStackManager by rememberSaveable { mutableStateOf(false) }

    val activeEffect = remember(effects, selectedEffectId) {
        effects.firstOrNull { it.id == selectedEffectId } ?: effects.lastOrNull()
    }
    val enabledCount = remember(effects) { effects.count { it.enabled } }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Tier 1: Equal-width underline category tab bar (no pill boxes, visually distinct from effects)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            for (cat in EffectCategory.entries) {
                val isSelected = selectedCategory == cat
                val hasCatEffect = effects.any { it.type.category == cat && it.enabled }
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = AppMotion.fastSpec(),
                    label = "EffectCatText"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(AppShapes.Small)
                        .bounceClickable(minScale = 0.95f, onClick = { onSelectCategory(cat) })
                        .padding(top = 4.dp, bottom = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = stringResource(cat.labelRes()),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hasCatEffect) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                    val indicatorFraction by animateFloatAsState(
                        targetValue = if (isSelected) 0.72f else 0f,
                        animationSpec = AppMotion.spatialSpec(),
                        label = "EffectCatIndicator"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(indicatorFraction)
                            .height(3.dp)
                            .clip(AppShapes.Pill)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }

        // Tier 2: Visually separated effect sub-tray in a non-scrolling 3-column grid
        Surface(
            shape = AppShapes.Large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.08f),
                    shape = AppShapes.Large
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (effects.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(selectedCategory.labelRes()),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        EditorActionPill(
                            icon = Icons.Rounded.Layers,
                            label = stringResource(R.string.editor_effects_stack_count, enabledCount),
                            highlighted = showStackManager,
                            onClick = { showStackManager = !showStackManager }
                        )
                    }
                }

                // Compact stacked effects manager
                AnimatedVisibility(
                    visible = showStackManager && effects.isNotEmpty(),
                    enter = fadeIn(AppMotion.fastSpec()) + expandVertically(AppMotion.spatialSpec()),
                    exit = fadeOut(AppMotion.fastSpec()) + shrinkVertically(AppMotion.spatialSpec())
                ) {
                    Surface(
                        shape = AppShapes.Medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (layer in effects) {
                                val isSelected = layer.id == activeEffect?.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(AppShapes.Small)
                                        .background(
                                            if (isSelected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                Color.Transparent
                                            }
                                        )
                                        .clickable {
                                            onSelectCategory(layer.type.category)
                                            onSelectEffectLayer(layer.id)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(layer.type.labelRes()),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (layer.enabled) {
                                            if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onToggleEffectEnabled(layer.id) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (layer.enabled) {
                                                Icons.Rounded.Visibility
                                            } else {
                                                Icons.Rounded.VisibilityOff
                                            },
                                            contentDescription = stringResource(R.string.editor_effect_enabled),
                                            tint = if (layer.enabled) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onRemoveEffect(layer.id)
                                            if (effects.size <= 1) showStackManager = false
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.editor_effect_remove),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Directional slide + fade grid when switching effect categories
                AnimatedContent(
                    targetState = selectedCategory,
                    transitionSpec = editorHorizontalSlideSpec { init, target ->
                        target.ordinal - init.ordinal
                    },
                    label = "EffectsCategoryGrid"
                ) { cat ->
                    val catEffects = remember(cat) {
                        EffectType.entries.filter { it.category == cat }
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val cols = if (catEffects.size <= 2) 2 else 3
                        for (rowEffects in catEffects.chunked(cols)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                for (type in rowEffects) {
                                    val existing = effects.firstOrNull { it.type == type }
                                    EditorPillChip(
                                        label = stringResource(type.labelRes()),
                                        selected = activeEffect?.type == type,
                                        showActiveDot = existing?.enabled == true,
                                        onClick = { onAddOrSelectEffect(type) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(cols - rowEffects.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Effect Parameter Inspector with smooth fade + vertical slide on effect switch
        AnimatedContent(
            targetState = activeEffect?.id,
            transitionSpec = {
                (fadeIn(tween(150, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(170, easing = FastOutSlowInEasing)) {
                        (it * 0.10f).roundToInt()
                    })
                    .togetherWith(
                        fadeOut(tween(90, easing = FastOutLinearInEasing))
                    )
                    .using(SizeTransform(clip = true) { _, _ -> tween(170, easing = FastOutSlowInEasing) })
            },
            label = "ActiveEffectInspector"
        ) { targetId ->
            val currentEffect = effects.firstOrNull { it.id == targetId }
            if (currentEffect != null) {
                Surface(
                    shape = AppShapes.Medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(currentEffect.type.labelRes()),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            EditorActionPill(
                                icon = if (currentEffect.enabled) {
                                    Icons.Rounded.Visibility
                                } else {
                                    Icons.Rounded.VisibilityOff
                                },
                                label = stringResource(R.string.editor_effect_enabled),
                                highlighted = currentEffect.enabled,
                                onClick = { onToggleEffectEnabled(currentEffect.id) }
                            )
                            IconButton(
                                onClick = { onRemoveEffect(currentEffect.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.editor_effect_remove),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        val primaryValueText = formatEffectPrimaryValue(
                            type = currentEffect.type,
                            primary = currentEffect.primaryParam
                        )
                        EditorSliderRow(
                            label = stringResource(currentEffect.type.primaryLabelRes()),
                            valueText = primaryValueText,
                            value = currentEffect.primaryParam,
                            valueRange = 0f..1f,
                            isModified = abs(currentEffect.primaryParam - currentEffect.type.defaultPrimary) > 0.01f,
                            onValueChange = {
                                onUpdateEffectPreview(currentEffect.copy(primaryParam = it))
                            },
                            onValueChangeFinished = { latest ->
                                onUpdateEffectCommit(currentEffect.copy(primaryParam = latest))
                            },
                            onResetValue = {
                                onUpdateEffectCommit(
                                    currentEffect.copy(primaryParam = currentEffect.type.defaultPrimary)
                                )
                            }
                        )

                        if (currentEffect.type.hasSecondary) {
                            val secondaryValueText = formatEffectSecondaryValue(
                                type = currentEffect.type,
                                secondary = currentEffect.secondaryParam
                            )
                            EditorSliderRow(
                                label = stringResource(currentEffect.type.secondaryLabelRes()),
                                valueText = secondaryValueText,
                                value = currentEffect.secondaryParam,
                                valueRange = 0f..1f,
                                isModified = abs(
                                    currentEffect.secondaryParam - currentEffect.type.defaultSecondary
                                ) > 0.01f,
                                onValueChange = {
                                    onUpdateEffectPreview(currentEffect.copy(secondaryParam = it))
                                },
                                onValueChangeFinished = { latest ->
                                    onUpdateEffectCommit(currentEffect.copy(secondaryParam = latest))
                                },
                                onResetValue = {
                                    onUpdateEffectCommit(
                                        currentEffect.copy(secondaryParam = currentEffect.type.defaultSecondary)
                                    )
                                }
                            )
                        }

                        if (currentEffect.type.hasToggle) {
                            val (falseRes, trueRes) = currentEffect.type.toggleLabels()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EditorPillChip(
                                    label = stringResource(falseRes),
                                    selected = !currentEffect.toggleParam,
                                    onClick = {
                                        if (currentEffect.toggleParam) {
                                            onUpdateEffectCommit(currentEffect.copy(toggleParam = false))
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                EditorPillChip(
                                    label = stringResource(trueRes),
                                    selected = currentEffect.toggleParam,
                                    onClick = {
                                        if (!currentEffect.toggleParam) {
                                            onUpdateEffectCommit(currentEffect.copy(toggleParam = true))
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.editor_effects_stack_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 5. Markup (Brush / Mosaic / Blur / Eraser) & Shapes Panel
// -----------------------------------------------------------------------------

@Composable
fun MarkupAndShapesPanel(
    subMode: MarkupSubMode,
    onSubModeChange: (MarkupSubMode) -> Unit,
    brushMode: BrushMode,
    brushColorArgb: Int,
    brushWidthNorm: Float,
    mosaicBlockSizeNorm: Float,
    strokeCount: Int,
    onBrushModeChange: (BrushMode) -> Unit,
    onBrushColorChange: (Int) -> Unit,
    onBrushWidthChange: (Float) -> Unit,
    onMosaicBlockSizeChange: (Float) -> Unit,
    onUndoLastStroke: () -> Unit,
    onClearAllStrokes: () -> Unit,
    selectedShape: ShapeLayer?,
    showShadowInspector: Boolean,
    onToggleShadowInspector: (Boolean) -> Unit,
    onAddShape: (ShapeKind) -> Unit,
    onUpdateShapePreview: (ShapeLayer) -> Unit,
    onUpdateShapeCommit: (ShapeLayer) -> Unit,
    onLayerUp: () -> Unit,
    onLayerDown: () -> Unit,
    onDuplicateLayer: () -> Unit,
    onDeleteLayer: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Mode segmented pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AppShapes.Pill)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            EditorSegmentedTab(
                label = stringResource(R.string.editor_markup_mode_brush),
                selected = subMode == MarkupSubMode.BRUSH,
                onClick = { onSubModeChange(MarkupSubMode.BRUSH) },
                modifier = Modifier.weight(1f)
            )
            EditorSegmentedTab(
                label = stringResource(R.string.editor_markup_mode_shapes),
                selected = subMode == MarkupSubMode.SHAPES,
                onClick = { onSubModeChange(MarkupSubMode.SHAPES) },
                modifier = Modifier.weight(1f)
            )
        }

        AnimatedContent(
            targetState = subMode,
            transitionSpec = editorHorizontalSlideSpec { init, target ->
                target.ordinal - init.ordinal
            },
            label = "MarkupSubModeSwitch"
        ) { currentSubMode ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        if (currentSubMode == MarkupSubMode.BRUSH) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (mode in BrushMode.entries) {
                    EditorCompactToolTile(
                        icon = mode.icon(),
                        label = stringResource(mode.labelRes()),
                        selected = brushMode == mode,
                        onClick = { onBrushModeChange(mode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (brushMode == BrushMode.PEN || brushMode == BrushMode.HIGHLIGHTER) {
                ColorDotsRow(
                    colors = EditorPaletteColors,
                    selectedArgb = brushColorArgb,
                    onSelectColor = onBrushColorChange
                )
            }

            EditorSliderRow(
                label = stringResource(R.string.editor_brush_size),
                valueText = stringResource(
                    R.string.editor_percent_format,
                    ((brushWidthNorm - 0.004f) / (0.06f - 0.004f) * 100f)
                        .roundToInt()
                        .coerceIn(1, 100)
                ),
                value = brushWidthNorm,
                valueRange = 0.004f..0.06f,
                isModified = false,
                onValueChange = onBrushWidthChange,
                onValueChangeFinished = {},
                onResetValue = { onBrushWidthChange(0.016f) }
            )

            if (brushMode == BrushMode.MOSAIC_BRUSH) {
                EditorSliderRow(
                    label = stringResource(R.string.editor_brush_block_size),
                    valueText = stringResource(
                        R.string.editor_percent_format,
                        ((mosaicBlockSizeNorm - 0.008f) / (0.08f - 0.008f) * 100f)
                            .roundToInt()
                            .coerceIn(1, 100)
                    ),
                    value = mosaicBlockSizeNorm,
                    valueRange = 0.008f..0.08f,
                    isModified = false,
                    onValueChange = onMosaicBlockSizeChange,
                    onValueChangeFinished = {},
                    onResetValue = { onMosaicBlockSizeChange(0.025f) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorActionPill(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    label = stringResource(R.string.editor_brush_undo_stroke),
                    enabled = strokeCount > 0,
                    onClick = onUndoLastStroke
                )
                Spacer(modifier = Modifier.weight(1f))
                EditorIconPill(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.editor_brush_clear_all),
                    enabled = strokeCount > 0,
                    isDestructive = true,
                    onClick = onClearAllStrokes
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (kind in ShapeKind.entries) {
                    EditorCompactToolTile(
                        icon = kind.icon(),
                        label = stringResource(kind.labelRes()),
                        selected = selectedShape?.kind == kind,
                        onClick = { onAddShape(kind) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (selectedShape != null) {
                AnimatedContent(
                    targetState = showShadowInspector,
                    transitionSpec = editorVerticalSwapSpec(),
                    label = "ShapeShadowSwap"
                ) { showingShadow ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                if (showingShadow) {
                    DropShadowPanel(
                        shadow = selectedShape.shadow,
                        onPreview = { onUpdateShapePreview(selectedShape.copy(shadow = it)) },
                        onCommit = { onUpdateShapeCommit(selectedShape.copy(shadow = it)) },
                        onClose = { onToggleShadowInspector(false) }
                    )
                } else {
                    ColorDotsRow(
                        colors = EditorPaletteColors,
                        selectedArgb = selectedShape.colorArgb,
                        onSelectColor = { onUpdateShapeCommit(selectedShape.copy(colorArgb = it)) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selectedShape.kind == ShapeKind.RECTANGLE ||
                            selectedShape.kind == ShapeKind.OVAL
                        ) {
                            EditorPillChip(
                                label = stringResource(R.string.editor_shape_fill),
                                selected = selectedShape.filled,
                                onClick = {
                                    onUpdateShapeCommit(
                                        selectedShape.copy(filled = !selectedShape.filled)
                                    )
                                }
                            )
                        }
                        EditorActionPill(
                            icon = Icons.Rounded.WbShade,
                            label = stringResource(R.string.editor_layer_shadow),
                            highlighted = selectedShape.shadow.enabled,
                            onClick = {
                                if (!selectedShape.shadow.enabled) {
                                    onUpdateShapeCommit(
                                        selectedShape.copy(
                                            shadow = selectedShape.shadow.copy(enabled = true)
                                        )
                                    )
                                }
                                onToggleShadowInspector(true)
                            }
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        LayerDuplicateDeletePair(
                            onDuplicate = onDuplicateLayer,
                            onDelete = onDeleteLayer
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EditorActionPill(
                            icon = Icons.Rounded.KeyboardArrowUp,
                            label = stringResource(R.string.editor_layer_up),
                            onClick = onLayerUp
                        )
                        EditorActionPill(
                            icon = Icons.Rounded.KeyboardArrowDown,
                            label = stringResource(R.string.editor_layer_down),
                            onClick = onLayerDown
                        )
                    }

                    val sizeFactor = selectedShape.widthNorm.coerceIn(0.06f, 1.1f)
                    val aspect = (selectedShape.heightNorm / selectedShape.widthNorm.coerceAtLeast(0.01f))
                        .coerceIn(0.15f, 4f)

                    EditorSliderRow(
                        label = stringResource(R.string.editor_brush_size),
                        valueText = stringResource(
                            R.string.editor_percent_format,
                            ((selectedShape.strokeWidthNorm / 0.05f) * 100f).roundToInt().coerceIn(1, 100)
                        ),
                        value = selectedShape.strokeWidthNorm,
                        valueRange = 0.003f..0.05f,
                        isModified = abs(selectedShape.strokeWidthNorm - 0.012f) > 0.001f,
                        onValueChange = {
                            onUpdateShapePreview(selectedShape.copy(strokeWidthNorm = it))
                        },
                        onValueChangeFinished = { latest ->
                            onUpdateShapeCommit(selectedShape.copy(strokeWidthNorm = latest))
                        },
                        onResetValue = {
                            onUpdateShapeCommit(selectedShape.copy(strokeWidthNorm = 0.012f))
                        }
                    )
                    EditorSliderRow(
                        label = stringResource(R.string.editor_shape_size),
                        valueText = stringResource(
                            R.string.editor_percent_format,
                            (sizeFactor * 100f).roundToInt()
                        ),
                        value = sizeFactor,
                        valueRange = 0.06f..1.1f,
                        isModified = abs(sizeFactor - 0.28f) > 0.01f,
                        onValueChange = { nextW ->
                            val nextH = (nextW * aspect).coerceIn(0.04f, 1.1f)
                            onUpdateShapePreview(
                                selectedShape.copy(widthNorm = nextW, heightNorm = nextH)
                            )
                        },
                        onValueChangeFinished = { latestW ->
                            val nextH = (latestW * aspect).coerceIn(0.04f, 1.1f)
                            onUpdateShapeCommit(
                                selectedShape.copy(widthNorm = latestW, heightNorm = nextH)
                            )
                        },
                        onResetValue = {
                            onUpdateShapeCommit(
                                selectedShape.copy(widthNorm = 0.28f, heightNorm = 0.20f)
                            )
                        }
                    )
                    EditorSliderRow(
                        label = stringResource(R.string.editor_layer_rotation),
                        valueText = stringResource(
                            R.string.editor_degrees_format,
                            selectedShape.rotationDeg.roundToInt().toString()
                        ),
                        value = selectedShape.rotationDeg,
                        valueRange = -180f..180f,
                        isModified = abs(selectedShape.rotationDeg) > 0.5f,
                        onValueChange = {
                            onUpdateShapePreview(selectedShape.copy(rotationDeg = it))
                        },
                        onValueChangeFinished = { latest ->
                            onUpdateShapeCommit(selectedShape.copy(rotationDeg = latest))
                        },
                        onResetValue = {
                            onUpdateShapeCommit(selectedShape.copy(rotationDeg = 0f))
                        }
                    )
                    EditorSliderRow(
                        label = stringResource(R.string.editor_layer_opacity),
                        valueText = stringResource(
                            R.string.editor_percent_format,
                            (selectedShape.opacity * 100f).roundToInt()
                        ),
                        value = selectedShape.opacity,
                        valueRange = 0.1f..1f,
                        isModified = abs(selectedShape.opacity - 1f) > 0.01f,
                        onValueChange = {
                            onUpdateShapePreview(selectedShape.copy(opacity = it))
                        },
                        onValueChangeFinished = { latest ->
                            onUpdateShapeCommit(selectedShape.copy(opacity = latest))
                        },
                        onResetValue = {
                            onUpdateShapeCommit(selectedShape.copy(opacity = 1f))
                        }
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

// -----------------------------------------------------------------------------
// 6. Stickers & Animated GIF Panel
// -----------------------------------------------------------------------------

@Composable
fun StickersToolPanel(
    selectedSticker: StickerLayer?,
    hasAnimatedGifSticker: Boolean,
    showShadowInspector: Boolean,
    onToggleShadowInspector: (Boolean) -> Unit,
    onImportSticker: () -> Unit,
    onUpdateStickerPreview: (StickerLayer) -> Unit,
    onUpdateStickerCommit: (StickerLayer) -> Unit,
    onLayerUp: () -> Unit,
    onLayerDown: () -> Unit,
    onDuplicateLayer: () -> Unit,
    onDeleteLayer: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onImportSticker,
                shape = AppShapes.Pill,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.height(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.editor_sticker_import),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (hasAnimatedGifSticker) {
                Surface(
                    shape = AppShapes.Pill,
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Gif,
                            contentDescription = stringResource(R.string.editor_sticker_gif_active),
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.media_badge_gif),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            if (selectedSticker != null) {
                Spacer(modifier = Modifier.weight(1f))
                LayerDuplicateDeletePair(
                    onDuplicate = onDuplicateLayer,
                    onDelete = onDeleteLayer
                )
            }
        }

        if (selectedSticker != null) {
            AnimatedContent(
                targetState = showShadowInspector,
                transitionSpec = editorVerticalSwapSpec(),
                label = "StickerShadowSwap"
            ) { showingShadow ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            if (showingShadow) {
                DropShadowPanel(
                    shadow = selectedSticker.shadow,
                    onPreview = { onUpdateStickerPreview(selectedSticker.copy(shadow = it)) },
                    onCommit = { onUpdateStickerCommit(selectedSticker.copy(shadow = it)) },
                    onClose = { onToggleShadowInspector(false) }
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorIconPill(
                        icon = Icons.Rounded.Flip,
                        contentDescription = stringResource(R.string.editor_flip_horizontal),
                        highlighted = selectedSticker.flipHorizontal,
                        onClick = {
                            onUpdateStickerCommit(
                                selectedSticker.copy(flipHorizontal = !selectedSticker.flipHorizontal)
                            )
                        }
                    )
                    EditorActionPill(
                        icon = Icons.Rounded.WbShade,
                        label = stringResource(R.string.editor_layer_shadow),
                        highlighted = selectedSticker.shadow.enabled,
                        onClick = {
                            if (!selectedSticker.shadow.enabled) {
                                onUpdateStickerCommit(
                                    selectedSticker.copy(
                                        shadow = selectedSticker.shadow.copy(enabled = true)
                                    )
                                )
                            }
                            onToggleShadowInspector(true)
                        }
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    EditorActionPill(
                        icon = Icons.Rounded.KeyboardArrowUp,
                        label = stringResource(R.string.editor_layer_up),
                        onClick = onLayerUp
                    )
                    EditorActionPill(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        label = stringResource(R.string.editor_layer_down),
                        onClick = onLayerDown
                    )
                }

                EditorSliderRow(
                    label = stringResource(R.string.editor_layer_scale),
                    valueText = stringResource(
                        R.string.editor_percent_format,
                        (selectedSticker.scale * 100f).roundToInt()
                    ),
                    value = selectedSticker.scale,
                    valueRange = 0.08f..1.5f,
                    isModified = abs(selectedSticker.scale - 0.32f) > 0.01f,
                    onValueChange = {
                        onUpdateStickerPreview(selectedSticker.copy(scale = it))
                    },
                    onValueChangeFinished = { latest ->
                        onUpdateStickerCommit(selectedSticker.copy(scale = latest))
                    },
                    onResetValue = {
                        onUpdateStickerCommit(selectedSticker.copy(scale = 0.32f))
                    }
                )
                EditorSliderRow(
                    label = stringResource(R.string.editor_layer_rotation),
                    valueText = stringResource(
                        R.string.editor_degrees_format,
                        selectedSticker.rotationDeg.roundToInt().toString()
                    ),
                    value = selectedSticker.rotationDeg,
                    valueRange = -180f..180f,
                    isModified = abs(selectedSticker.rotationDeg) > 0.5f,
                    onValueChange = {
                        onUpdateStickerPreview(selectedSticker.copy(rotationDeg = it))
                    },
                    onValueChangeFinished = { latest ->
                        onUpdateStickerCommit(selectedSticker.copy(rotationDeg = latest))
                    },
                    onResetValue = {
                        onUpdateStickerCommit(selectedSticker.copy(rotationDeg = 0f))
                    }
                )
                EditorSliderRow(
                    label = stringResource(R.string.editor_layer_opacity),
                    valueText = stringResource(
                        R.string.editor_percent_format,
                        (selectedSticker.opacity * 100f).roundToInt()
                    ),
                    value = selectedSticker.opacity,
                    valueRange = 0.1f..1f,
                    isModified = abs(selectedSticker.opacity - 1f) > 0.01f,
                    onValueChange = {
                        onUpdateStickerPreview(selectedSticker.copy(opacity = it))
                    },
                    onValueChangeFinished = { latest ->
                        onUpdateStickerCommit(selectedSticker.copy(opacity = latest))
                    },
                    onResetValue = {
                        onUpdateStickerCommit(selectedSticker.copy(opacity = 1f))
                    }
                )
            }
            }
            }
        } else {
            Text(
                text = stringResource(R.string.editor_sticker_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 7. Text Tool Panel
// -----------------------------------------------------------------------------

@Composable
fun TextToolPanel(
    selectedText: TextLayer?,
    showShadowInspector: Boolean,
    onToggleShadowInspector: (Boolean) -> Unit,
    onAddText: () -> Unit,
    onEditText: (TextLayer) -> Unit,
    onUpdateTextPreview: (TextLayer) -> Unit,
    onUpdateTextCommit: (TextLayer) -> Unit,
    onLayerUp: () -> Unit,
    onLayerDown: () -> Unit,
    onDuplicateLayer: () -> Unit,
    onDeleteLayer: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onAddText,
                shape = AppShapes.Pill,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier.height(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.editor_text_add),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (selectedText != null) {
                EditorIconPill(
                    icon = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.editor_text_edit),
                    onClick = { onEditText(selectedText) }
                )
                Spacer(modifier = Modifier.weight(1f))
                LayerDuplicateDeletePair(
                    onDuplicate = onDuplicateLayer,
                    onDelete = onDeleteLayer
                )
            }
        }

        if (selectedText != null) {
            AnimatedContent(
                targetState = showShadowInspector,
                transitionSpec = editorVerticalSwapSpec(),
                label = "TextShadowSwap"
            ) { showingShadow ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            if (showingShadow) {
                DropShadowPanel(
                    shadow = selectedText.shadow,
                    onPreview = { onUpdateTextPreview(selectedText.copy(shadow = it)) },
                    onCommit = { onUpdateTextCommit(selectedText.copy(shadow = it)) },
                    onClose = { onToggleShadowInspector(false) }
                )
            } else {
                ColorDotsRow(
                    colors = EditorPaletteColors,
                    selectedArgb = selectedText.colorArgb,
                    onSelectColor = { onUpdateTextCommit(selectedText.copy(colorArgb = it)) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(AppShapes.Pill)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (bg in TextBackgroundStyle.entries) {
                            EditorSegmentedTab(
                                label = stringResource(bg.labelRes()),
                                selected = selectedText.backgroundStyle == bg,
                                compact = true,
                                onClick = {
                                    onUpdateTextCommit(selectedText.copy(backgroundStyle = bg))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    EditorIconPill(
                        icon = Icons.Rounded.FormatBold,
                        contentDescription = stringResource(R.string.editor_text_bold),
                        highlighted = selectedText.bold,
                        onClick = {
                            onUpdateTextCommit(selectedText.copy(bold = !selectedText.bold))
                        }
                    )
                    EditorIconPill(
                        icon = Icons.Rounded.WbShade,
                        contentDescription = stringResource(R.string.editor_layer_shadow),
                        highlighted = selectedText.shadow.enabled,
                        onClick = {
                            if (!selectedText.shadow.enabled) {
                                onUpdateTextCommit(
                                    selectedText.copy(
                                        shadow = selectedText.shadow.copy(enabled = true)
                                    )
                                )
                            }
                            onToggleShadowInspector(true)
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditorActionPill(
                        icon = Icons.Rounded.KeyboardArrowUp,
                        label = stringResource(R.string.editor_layer_up),
                        onClick = onLayerUp
                    )
                    EditorActionPill(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        label = stringResource(R.string.editor_layer_down),
                        onClick = onLayerDown
                    )
                }

                EditorSliderRow(
                    label = stringResource(R.string.editor_layer_scale),
                    valueText = stringResource(
                        R.string.editor_percent_format,
                        (selectedText.scale * 100f).roundToInt()
                    ),
                    value = selectedText.scale,
                    valueRange = 0.4f..3.5f,
                    isModified = abs(selectedText.scale - 1f) > 0.01f,
                    onValueChange = {
                        onUpdateTextPreview(selectedText.copy(scale = it))
                    },
                    onValueChangeFinished = { latest ->
                        onUpdateTextCommit(selectedText.copy(scale = latest))
                    },
                    onResetValue = {
                        onUpdateTextCommit(selectedText.copy(scale = 1f))
                    }
                )
                EditorSliderRow(
                    label = stringResource(R.string.editor_layer_rotation),
                    valueText = stringResource(
                        R.string.editor_degrees_format,
                        selectedText.rotationDeg.roundToInt().toString()
                    ),
                    value = selectedText.rotationDeg,
                    valueRange = -180f..180f,
                    isModified = abs(selectedText.rotationDeg) > 0.5f,
                    onValueChange = {
                        onUpdateTextPreview(selectedText.copy(rotationDeg = it))
                    },
                    onValueChangeFinished = { latest ->
                        onUpdateTextCommit(selectedText.copy(rotationDeg = latest))
                    },
                    onResetValue = {
                        onUpdateTextCommit(selectedText.copy(rotationDeg = 0f))
                    }
                )
                EditorSliderRow(
                    label = stringResource(R.string.editor_layer_opacity),
                    valueText = stringResource(
                        R.string.editor_percent_format,
                        (selectedText.opacity * 100f).roundToInt()
                    ),
                    value = selectedText.opacity,
                    valueRange = 0.1f..1f,
                    isModified = abs(selectedText.opacity - 1f) > 0.01f,
                    onValueChange = {
                        onUpdateTextPreview(selectedText.copy(opacity = it))
                    },
                    onValueChangeFinished = { latest ->
                        onUpdateTextCommit(selectedText.copy(opacity = latest))
                    },
                    onResetValue = {
                        onUpdateTextCommit(selectedText.copy(opacity = 1f))
                    }
                )
            }
            }
            }
        } else {
            Text(
                text = stringResource(R.string.editor_text_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 8. Photoshop-Style Drop Shadow Inspector (Shared by Text, Stickers, Shapes)
// -----------------------------------------------------------------------------

@Composable
fun DropShadowPanel(
    shadow: DropShadowStyle,
    onPreview: (DropShadowStyle) -> Unit,
    onCommit: (DropShadowStyle) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        shape = AppShapes.Large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WbShade,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.editor_shadow_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = shadow.enabled,
                    onCheckedChange = { enabled ->
                        onCommit(shadow.copy(enabled = enabled))
                    }
                )
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .width(46.dp)
                        .clip(AppShapes.Pill)
                        .background(MaterialTheme.colorScheme.primary)
                        .bounceClickable(minScale = 0.92f, onClick = onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = stringResource(R.string.btn_close),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = shadow.enabled,
                enter = fadeIn(AppMotion.fastSpec()) + expandVertically(AppMotion.spatialSpec()),
                exit = fadeOut(AppMotion.fastSpec()) + shrinkVertically(AppMotion.spatialSpec())
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EditorSliderRow(
                        label = stringResource(R.string.editor_shadow_distance),
                        valueText = stringResource(
                            R.string.editor_px_format,
                            shadow.distancePx.roundToInt()
                        ),
                        value = shadow.distancePx,
                        valueRange = 0f..80f,
                        isModified = abs(shadow.distancePx - 14f) > 0.5f,
                        onValueChange = { onPreview(shadow.copy(distancePx = it)) },
                        onValueChangeFinished = { latest -> onCommit(shadow.copy(distancePx = latest)) },
                        onResetValue = { onCommit(shadow.copy(distancePx = 14f)) }
                    )
                    EditorSliderRow(
                        label = stringResource(R.string.editor_shadow_spread),
                        valueText = stringResource(
                            R.string.editor_percent_format,
                            shadow.spreadPercent.roundToInt()
                        ),
                        value = shadow.spreadPercent,
                        valueRange = 0f..100f,
                        isModified = shadow.spreadPercent > 0.5f,
                        onValueChange = { onPreview(shadow.copy(spreadPercent = it)) },
                        onValueChangeFinished = { latest -> onCommit(shadow.copy(spreadPercent = latest)) },
                        onResetValue = { onCommit(shadow.copy(spreadPercent = 0f)) }
                    )
                    EditorSliderRow(
                        label = stringResource(R.string.editor_shadow_size),
                        valueText = stringResource(
                            R.string.editor_px_format,
                            shadow.sizePx.roundToInt()
                        ),
                        value = shadow.sizePx,
                        valueRange = 0f..80f,
                        isModified = abs(shadow.sizePx - 18f) > 0.5f,
                        onValueChange = { onPreview(shadow.copy(sizePx = it)) },
                        onValueChangeFinished = { latest -> onCommit(shadow.copy(sizePx = latest)) },
                        onResetValue = { onCommit(shadow.copy(sizePx = 18f)) }
                    )
                    EditorSliderRow(
                        label = stringResource(R.string.editor_shadow_angle),
                        valueText = stringResource(
                            R.string.editor_degrees_format,
                            shadow.angleDeg.roundToInt().toString()
                        ),
                        value = shadow.angleDeg,
                        valueRange = 0f..360f,
                        isModified = abs(shadow.angleDeg - 135f) > 1f,
                        onValueChange = { onPreview(shadow.copy(angleDeg = it)) },
                        onValueChangeFinished = { latest -> onCommit(shadow.copy(angleDeg = latest)) },
                        onResetValue = { onCommit(shadow.copy(angleDeg = 135f)) }
                    )
                    EditorSliderRow(
                        label = stringResource(R.string.editor_shadow_opacity),
                        valueText = stringResource(
                            R.string.editor_percent_format,
                            (shadow.opacity * 100f).roundToInt()
                        ),
                        value = shadow.opacity,
                        valueRange = 0f..1f,
                        isModified = abs(shadow.opacity - 0.65f) > 0.01f,
                        onValueChange = { onPreview(shadow.copy(opacity = it)) },
                        onValueChangeFinished = { latest -> onCommit(shadow.copy(opacity = latest)) },
                        onResetValue = { onCommit(shadow.copy(opacity = 0.65f)) }
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    ColorDotsRow(
                        colors = EditorShadowColors,
                        selectedArgb = shadow.colorArgb,
                        onSelectColor = { onCommit(shadow.copy(colorArgb = it)) }
                    )
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 9. Text Input Dialog & Save Export Bottom Sheet
// -----------------------------------------------------------------------------

@Composable
fun TextInputDialog(
    initialText: String,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var draft by remember(initialText) { mutableStateOf(initialText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppShapes.Dialog,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = stringResource(
                    if (isEditing) {
                        R.string.editor_text_dialog_edit_title
                    } else {
                        R.string.editor_text_dialog_add_title
                    }
                ),
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text(stringResource(R.string.editor_text_dialog_placeholder)) },
                shape = AppShapes.Medium,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = draft.trim()
                    if (trimmed.isNotEmpty()) onConfirm(trimmed)
                },
                enabled = draft.isNotBlank(),
                shape = AppShapes.Pill
            ) {
                Text(stringResource(R.string.btn_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoSaveSheet(
    hasAnimatedGifSticker: Boolean,
    initialOptions: PhotoSaveOptions,
    onDismiss: () -> Unit,
    onConfirmSave: (PhotoSaveOptions) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var saveAsCopy by remember(initialOptions, hasAnimatedGifSticker) {
        mutableStateOf(if (hasAnimatedGifSticker) true else initialOptions.saveAsCopy)
    }
    var format by remember(initialOptions, hasAnimatedGifSticker) {
        mutableStateOf(
            if (hasAnimatedGifSticker) {
                ExportFormat.GIF
            } else if (initialOptions.format == ExportFormat.PNG) {
                ExportFormat.PNG
            } else {
                ExportFormat.JPEG
            }
        )
    }
    var stripExif by remember(initialOptions) {
        mutableStateOf(initialOptions.stripExifPrivacy)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.editor_save_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (hasAnimatedGifSticker) {
                Surface(
                    shape = AppShapes.Large,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Gif,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.editor_save_gif_notice_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = stringResource(R.string.editor_save_gif_notice_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.editor_save_mode_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AppShapes.Pill)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        EditorSegmentedTab(
                            label = stringResource(R.string.editor_save_as_copy),
                            selected = saveAsCopy,
                            onClick = { saveAsCopy = true },
                            modifier = Modifier.weight(1f)
                        )
                        EditorSegmentedTab(
                            label = stringResource(R.string.editor_save_overwrite),
                            selected = !saveAsCopy,
                            onClick = { saveAsCopy = false },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = saveAsCopy,
                    enter = fadeIn(AppMotion.fastSpec()) + expandVertically(AppMotion.spatialSpec()),
                    exit = fadeOut(AppMotion.fastSpec()) + shrinkVertically(AppMotion.spatialSpec())
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.editor_save_format_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AppShapes.Pill)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            EditorSegmentedTab(
                                label = stringResource(R.string.editor_save_format_jpeg),
                                selected = format == ExportFormat.JPEG,
                                onClick = { format = ExportFormat.JPEG },
                                modifier = Modifier.weight(1f)
                            )
                            EditorSegmentedTab(
                                label = stringResource(R.string.editor_save_format_png),
                                selected = format == ExportFormat.PNG,
                                onClick = { format = ExportFormat.PNG },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Surface(
                    shape = AppShapes.Large,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { stripExif = !stripExif }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.editor_save_strip_exif_title),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.editor_save_strip_exif_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = stripExif,
                            onCheckedChange = { stripExif = it }
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val resolved = if (hasAnimatedGifSticker) {
                        PhotoSaveOptions(
                            saveAsCopy = true,
                            format = ExportFormat.GIF,
                            stripExifPrivacy = true
                        )
                    } else {
                        PhotoSaveOptions(
                            saveAsCopy = saveAsCopy,
                            format = format,
                            stripExifPrivacy = stripExif
                        )
                    }
                    onConfirmSave(resolved)
                },
                shape = AppShapes.Pill,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (hasAnimatedGifSticker) {
                            R.string.editor_save_confirm_gif
                        } else {
                            R.string.editor_save_confirm
                        }
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Shared Expressive Editor Primitives & Transitions
// -----------------------------------------------------------------------------

internal fun <T> editorHorizontalSlideSpec(
    direction: (initial: T, target: T) -> Int
): AnimatedContentTransitionScope<T>.() -> ContentTransform = {
    val dir = direction(initialState, targetState)
    val enterSlide = slideInHorizontally(tween(175, easing = FastOutSlowInEasing)) { w ->
        val offset = (w * 0.10f).roundToInt()
        if (dir >= 0) offset else -offset
    }
    val exitSlide = slideOutHorizontally(tween(100, easing = FastOutLinearInEasing)) { w ->
        val offset = (w * 0.08f).roundToInt()
        if (dir >= 0) -offset else offset
    }
    (enterSlide + fadeIn(tween(150, easing = FastOutSlowInEasing)))
        .togetherWith(exitSlide + fadeOut(tween(90, easing = FastOutLinearInEasing)))
        .using(SizeTransform(clip = true) { _, _ -> tween(175, easing = FastOutSlowInEasing) })
}

internal fun editorVerticalSwapSpec(): AnimatedContentTransitionScope<Boolean>.() -> ContentTransform = {
    val enteringInspector = targetState
    val enterSlide = slideInVertically(tween(175, easing = FastOutSlowInEasing)) { h ->
        val offset = (h * 0.12f).roundToInt()
        if (enteringInspector) offset else -offset
    }
    val exitSlide = slideOutVertically(tween(95, easing = FastOutLinearInEasing)) { h ->
        val offset = (h * 0.08f).roundToInt()
        if (enteringInspector) -offset else offset
    }
    (enterSlide + fadeIn(tween(145, easing = FastOutSlowInEasing)))
        .togetherWith(exitSlide + fadeOut(tween(85, easing = FastOutLinearInEasing)))
        .using(SizeTransform(clip = true) { _, _ -> tween(175, easing = FastOutSlowInEasing) })
}

internal fun editorExpandLayoutSpec(): AnimatedContentTransitionScope<Boolean>.() -> ContentTransform = {
    (fadeIn(tween(150, easing = FastOutSlowInEasing)))
        .togetherWith(fadeOut(tween(85, easing = FastOutLinearInEasing)))
        .using(SizeTransform(clip = true) { _, _ -> tween(175, easing = FastOutSlowInEasing) })
}

@Composable
internal fun EditorPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showActiveDot: Boolean = false
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = AppMotion.fastSpec(),
        label = "EditorChipBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f)
        },
        animationSpec = AppMotion.fastSpec(),
        label = "EditorChipText"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            Color.Transparent
        } else {
            Color.White.copy(alpha = 0.10f)
        },
        animationSpec = AppMotion.fastSpec(),
        label = "EditorChipBorder"
    )
    val shape = animatedUniformShape(
        radius = if (selected) 20.dp else 14.dp,
        label = "EditorChipShape"
    )

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .bounceClickable(minScale = 0.95f, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (showActiveDot) {
            Spacer(modifier = Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
            )
        }
    }
}

@Composable
internal fun EditorActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    isDestructive: Boolean = false
) {
    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f)
            isDestructive -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
            highlighted -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = AppMotion.fastSpec(),
        label = "ActionPillBg"
    )
    val fg by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            isDestructive -> MaterialTheme.colorScheme.onErrorContainer
            highlighted -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = AppMotion.fastSpec(),
        label = "ActionPillFg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled || highlighted || isDestructive -> Color.Transparent
            else -> Color.White.copy(alpha = 0.10f)
        },
        animationSpec = AppMotion.fastSpec(),
        label = "ActionPillBorder"
    )

    Row(
        modifier = Modifier
            .clip(AppShapes.Pill)
            .background(bg)
            .border(width = 1.dp, color = borderColor, shape = AppShapes.Pill)
            .then(
                if (enabled) {
                    Modifier.bounceClickable(minScale = 0.95f, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
internal fun EditorSegmentedTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.Transparent
        },
        animationSpec = AppMotion.fastSpec(),
        label = "SegmentBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = AppMotion.fastSpec(),
        label = "SegmentFg"
    )

    Box(
        modifier = modifier
            .clip(AppShapes.Pill)
            .background(bg)
            .bounceClickable(minScale = 0.97f, onClick = onClick)
            .padding(
                horizontal = if (compact) 6.dp else 12.dp,
                vertical = if (compact) 6.dp else 8.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun EditorSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    isModified: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit,
    onResetValue: () -> Unit
) {
    // Keep local drag state so the slider thumb tracks finger movement immediately at display rate.
    var draggingValue by remember(label, valueRange) { mutableStateOf<Float?>(null) }
    val displayValue = (draggingValue ?: value).coerceIn(valueRange.start, valueRange.endInclusive)
    var latestValue by remember(label, valueRange) { mutableFloatStateOf(displayValue) }
    SideEffect {
        if (draggingValue == null) {
            latestValue = value
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Surface(
                shape = AppShapes.Pill,
                color = if (isModified) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier
                    .clip(AppShapes.Pill)
                    .clickable(
                        onClickLabel = stringResource(R.string.editor_reset_param_cd),
                        onClick = {
                            draggingValue = null
                            onResetValue()
                        }
                    )
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isModified) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isModified) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }

        Slider(
            value = displayValue,
            onValueChange = { next ->
                draggingValue = next
                latestValue = next
                onValueChange(next)
            },
            onValueChangeFinished = {
                val finalValue = latestValue
                draggingValue = null
                onValueChangeFinished(finalValue)
            },
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
        )
    }
}

@Composable
internal fun EditorIconPill(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    isDestructive: Boolean = false
) {
    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f)
            isDestructive -> MaterialTheme.colorScheme.errorContainer
            highlighted -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = AppMotion.fastSpec(),
        label = "IconPillBg"
    )
    val fg by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            isDestructive -> MaterialTheme.colorScheme.onErrorContainer
            highlighted -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = AppMotion.fastSpec(),
        label = "IconPillFg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled || highlighted || isDestructive -> Color.Transparent
            else -> Color.White.copy(alpha = 0.12f)
        },
        animationSpec = AppMotion.fastSpec(),
        label = "IconPillBorder"
    )
    val shape = animatedUniformShape(
        radius = if (highlighted) 18.dp else 13.dp,
        label = "IconPillShape"
    )

    Box(
        modifier = modifier
            .height(36.dp)
            .widthIn(min = 36.dp)
            .clip(shape)
            .background(bg)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .then(
                if (enabled) {
                    Modifier.bounceClickable(minScale = 0.92f, onClick = onClick)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun LayerDuplicateDeletePair(
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EditorIconPill(
            icon = Icons.Rounded.ContentCopy,
            contentDescription = stringResource(R.string.editor_layer_duplicate),
            onClick = onDuplicate
        )
        EditorIconPill(
            icon = Icons.Rounded.DeleteOutline,
            contentDescription = stringResource(R.string.editor_layer_delete),
            isDestructive = true,
            onClick = onDelete
        )
    }
}

@Composable
private fun EditorCompactToolTile(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = AppMotion.fastSpec(),
        label = "ToolTileBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
        },
        animationSpec = AppMotion.fastSpec(),
        label = "ToolTileFg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) Color.Transparent else Color.White.copy(alpha = 0.10f),
        animationSpec = AppMotion.fastSpec(),
        label = "ToolTileBorder"
    )
    val shape = animatedUniformShape(
        radius = if (selected) 16.dp else 12.dp,
        label = "ToolTileShape"
    )

    Column(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .bounceClickable(minScale = 0.94f, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ColorDotsRow(
    colors: List<Int>,
    selectedArgb: Int,
    onSelectColor: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (argb in colors) {
            val selected = argb == selectedArgb
            val borderColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.White.copy(alpha = 0.25f)
                },
                animationSpec = AppMotion.fastSpec(),
                label = "ColorDotBorder"
            )
            Box(
                modifier = Modifier
                    .size(27.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = borderColor,
                        shape = CircleShape
                    )
                    .padding(2.5.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .bounceClickable(minScale = 0.9f, onClick = { onSelectColor(argb) }),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    val r = (argb ushr 16) and 0xFF
                    val g = (argb ushr 8) and 0xFF
                    val b = argb and 0xFF
                    val isLight = (0.299f * r + 0.587f * g + 0.114f * b) >= 165f
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = stringResource(R.string.editor_color_cd),
                        tint = if (isLight) Color.Black else Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// Parameter & Resource Mappers
// -----------------------------------------------------------------------------

internal fun ColorAdjustState.valueFor(param: AdjustParam): Float = when (param) {
    AdjustParam.BRIGHTNESS -> brightness
    AdjustParam.CONTRAST -> contrast
    AdjustParam.SATURATION -> saturation
    AdjustParam.WARMTH -> warmth
    AdjustParam.TINT -> tint
    AdjustParam.HIGHLIGHTS -> highlights
    AdjustParam.SHADOWS -> shadows
    AdjustParam.VIGNETTE -> vignette
}

internal fun ColorAdjustState.withValue(param: AdjustParam, value: Float): ColorAdjustState =
    when (param) {
        AdjustParam.BRIGHTNESS -> copy(brightness = value)
        AdjustParam.CONTRAST -> copy(contrast = value)
        AdjustParam.SATURATION -> copy(saturation = value)
        AdjustParam.WARMTH -> copy(warmth = value)
        AdjustParam.TINT -> copy(tint = value)
        AdjustParam.HIGHLIGHTS -> copy(highlights = value)
        AdjustParam.SHADOWS -> copy(shadows = value)
        AdjustParam.VIGNETTE -> copy(vignette = value.coerceIn(0f, 1f))
    }

@StringRes
internal fun CropAspectPreset.labelRes(): Int = when (this) {
    CropAspectPreset.FREE -> R.string.editor_aspect_free
    CropAspectPreset.ORIGINAL -> R.string.editor_aspect_original
    CropAspectPreset.SQUARE -> R.string.editor_aspect_square
    CropAspectPreset.R_4_3 -> R.string.editor_aspect_4_3
    CropAspectPreset.R_3_4 -> R.string.editor_aspect_3_4
    CropAspectPreset.R_16_9 -> R.string.editor_aspect_16_9
    CropAspectPreset.R_9_16 -> R.string.editor_aspect_9_16
    CropAspectPreset.R_3_2 -> R.string.editor_aspect_3_2
}

@StringRes
internal fun PhotoFilterPreset.labelRes(): Int = when (this) {
    PhotoFilterPreset.ORIGINAL -> R.string.editor_filter_original
    PhotoFilterPreset.VIVID -> R.string.editor_filter_vivid
    PhotoFilterPreset.WARM_FILM -> R.string.editor_filter_warm_film
    PhotoFilterPreset.COOL_FUJI -> R.string.editor_filter_cool_fuji
    PhotoFilterPreset.SOFT_AIRY -> R.string.editor_filter_soft_airy
    PhotoFilterPreset.VINTAGE -> R.string.editor_filter_vintage
    PhotoFilterPreset.MONO_CONTRAST -> R.string.editor_filter_mono_contrast
    PhotoFilterPreset.NOIR_SILVER -> R.string.editor_filter_noir_silver
    PhotoFilterPreset.TEAL_ORANGE -> R.string.editor_filter_teal_orange
    PhotoFilterPreset.CYBER -> R.string.editor_filter_cyber
}

@StringRes
private fun EffectCategory.labelRes(): Int = when (this) {
    EffectCategory.BLUR -> R.string.editor_effect_cat_blur
    EffectCategory.DISTORT -> R.string.editor_effect_cat_distort
    EffectCategory.NOISE -> R.string.editor_effect_cat_noise
    EffectCategory.PIXELATE -> R.string.editor_effect_cat_pixelate
    EffectCategory.SHARPEN -> R.string.editor_effect_cat_sharpen
    EffectCategory.STYLIZE -> R.string.editor_effect_cat_stylize
}

@StringRes
private fun EffectType.labelRes(): Int = when (this) {
    EffectType.GAUSSIAN_BLUR -> R.string.editor_effect_gaussian_blur
    EffectType.BOX_BLUR -> R.string.editor_effect_box_blur
    EffectType.MOTION_BLUR -> R.string.editor_effect_motion_blur
    EffectType.RADIAL_BLUR -> R.string.editor_effect_radial_blur
    EffectType.TILT_SHIFT_BLUR -> R.string.editor_effect_tilt_shift
    EffectType.TWIRL -> R.string.editor_effect_twirl
    EffectType.SPHERIZE -> R.string.editor_effect_spherize
    EffectType.WAVE_RIPPLE -> R.string.editor_effect_wave_ripple
    EffectType.ADD_NOISE -> R.string.editor_effect_add_noise
    EffectType.MEDIAN_DENOISE -> R.string.editor_effect_median_denoise
    EffectType.MOSAIC -> R.string.editor_effect_mosaic
    EffectType.HALFTONE -> R.string.editor_effect_halftone
    EffectType.CRYSTALLIZE -> R.string.editor_effect_crystallize
    EffectType.UNSHARP_MASK -> R.string.editor_effect_unsharp_mask
    EffectType.CLARITY -> R.string.editor_effect_clarity
    EffectType.EMBOSS -> R.string.editor_effect_emboss
    EffectType.FIND_EDGES -> R.string.editor_effect_find_edges
    EffectType.POSTERIZE -> R.string.editor_effect_posterize
    EffectType.CHROMATIC_ABERRATION -> R.string.editor_effect_chromatic
    EffectType.BLOOM_GLOW -> R.string.editor_effect_bloom_glow
}

@StringRes
private fun EffectType.primaryLabelRes(): Int = when (this) {
    EffectType.GAUSSIAN_BLUR, EffectType.BOX_BLUR, EffectType.TILT_SHIFT_BLUR ->
        R.string.editor_effect_param_radius
    EffectType.MOTION_BLUR -> R.string.editor_effect_param_distance
    EffectType.RADIAL_BLUR, EffectType.ADD_NOISE, EffectType.UNSHARP_MASK ->
        R.string.editor_effect_param_amount
    EffectType.TWIRL -> R.string.editor_effect_param_angle
    EffectType.SPHERIZE, EffectType.WAVE_RIPPLE, EffectType.MEDIAN_DENOISE,
    EffectType.CLARITY, EffectType.EMBOSS, EffectType.FIND_EDGES, EffectType.BLOOM_GLOW ->
        R.string.editor_effect_param_strength
    EffectType.MOSAIC -> R.string.editor_effect_param_block_size
    EffectType.HALFTONE -> R.string.editor_effect_param_dot_size
    EffectType.CRYSTALLIZE -> R.string.editor_effect_param_cell_size
    EffectType.POSTERIZE -> R.string.editor_effect_param_levels
    EffectType.CHROMATIC_ABERRATION -> R.string.editor_effect_param_offset
}

@StringRes
private fun EffectType.secondaryLabelRes(): Int = when (this) {
    EffectType.MOTION_BLUR, EffectType.EMBOSS -> R.string.editor_effect_param_angle
    EffectType.TILT_SHIFT_BLUR -> R.string.editor_effect_param_focus
    EffectType.TWIRL, EffectType.UNSHARP_MASK, EffectType.BLOOM_GLOW ->
        R.string.editor_effect_param_radius
    EffectType.WAVE_RIPPLE -> R.string.editor_effect_param_wavelength
    else -> R.string.editor_effect_param_strength
}

private fun EffectType.toggleLabels(): Pair<Int, Int> = when (this) {
    EffectType.RADIAL_BLUR ->
        R.string.editor_effect_toggle_zoom to R.string.editor_effect_toggle_spin
    EffectType.ADD_NOISE ->
        R.string.editor_effect_toggle_color to R.string.editor_effect_toggle_monochrome
    else ->
        R.string.editor_effect_toggle_color to R.string.editor_effect_toggle_monochrome
}

@Composable
private fun formatEffectPrimaryValue(type: EffectType, primary: Float): String = when (type) {
    EffectType.TWIRL, EffectType.SPHERIZE -> {
        val signed = ((primary - 0.5f) * 200f).roundToInt()
        if (signed > 0) "+$signed" else "$signed"
    }
    EffectType.POSTERIZE -> {
        val levels = (14 - (primary * 12f).roundToInt()).coerceIn(2, 14)
        levels.toString()
    }
    else -> stringResource(R.string.editor_percent_format, (primary * 100f).roundToInt())
}

@Composable
private fun formatEffectSecondaryValue(type: EffectType, secondary: Float): String = when (type) {
    EffectType.MOTION_BLUR, EffectType.EMBOSS ->
        stringResource(R.string.editor_degrees_format, (secondary * 360f).roundToInt().toString())
    else -> stringResource(R.string.editor_percent_format, (secondary * 100f).roundToInt())
}

@StringRes
private fun BrushMode.labelRes(): Int = when (this) {
    BrushMode.PEN -> R.string.editor_brush_pen
    BrushMode.HIGHLIGHTER -> R.string.editor_brush_highlighter
    BrushMode.MOSAIC_BRUSH -> R.string.editor_brush_mosaic
    BrushMode.BLUR_BRUSH -> R.string.editor_brush_blur
    BrushMode.ERASER -> R.string.editor_brush_eraser
}

private fun BrushMode.icon(): ImageVector = when (this) {
    BrushMode.PEN -> Icons.Rounded.Draw
    BrushMode.HIGHLIGHTER -> Icons.Rounded.BorderColor
    BrushMode.MOSAIC_BRUSH -> Icons.Rounded.GridOn
    BrushMode.BLUR_BRUSH -> Icons.Rounded.BlurCircular
    BrushMode.ERASER -> Icons.Rounded.CleaningServices
}

@StringRes
private fun ShapeKind.labelRes(): Int = when (this) {
    ShapeKind.ARROW -> R.string.editor_shape_arrow
    ShapeKind.RECTANGLE -> R.string.editor_shape_rectangle
    ShapeKind.OVAL -> R.string.editor_shape_oval
    ShapeKind.LINE -> R.string.editor_shape_line
}

private fun ShapeKind.icon(): ImageVector = when (this) {
    ShapeKind.ARROW -> Icons.AutoMirrored.Rounded.ArrowForward
    ShapeKind.RECTANGLE -> Icons.Rounded.CropSquare
    ShapeKind.OVAL -> Icons.Rounded.Circle
    ShapeKind.LINE -> Icons.Rounded.HorizontalRule
}

@StringRes
private fun TextBackgroundStyle.labelRes(): Int = when (this) {
    TextBackgroundStyle.NONE -> R.string.editor_text_bg_none
    TextBackgroundStyle.PILL -> R.string.editor_text_bg_pill
    TextBackgroundStyle.OUTLINE -> R.string.editor_text_bg_outline
}
