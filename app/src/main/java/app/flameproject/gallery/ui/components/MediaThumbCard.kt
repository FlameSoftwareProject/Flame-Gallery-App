package app.flameproject.gallery.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flameproject.gallery.R
import app.flameproject.gallery.data.local.MediaAnnotation
import app.flameproject.gallery.data.media.MediaItem
import app.flameproject.gallery.ui.GalleryFormatters
import app.flameproject.gallery.ui.MediaPermissionState
import app.flameproject.gallery.ui.motion.AppMotion
import app.flameproject.gallery.ui.motion.bounceClickable
import app.flameproject.gallery.ui.motion.reducedMotionEnabled
import app.flameproject.gallery.ui.theme.AppShapes
import app.flameproject.gallery.ui.theme.animatedUniformShape
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import java.util.Calendar
import java.util.Locale

val LocalMediaRefreshVersion = compositionLocalOf { 0L }

data class MediaDayGroup(
    val dayKey: Long,
    val label: String,
    val items: List<MediaItem>
)

fun groupMediaByCalendarDay(
    items: List<MediaItem>,
    locale: Locale,
    unknownDateLabel: String
): List<MediaDayGroup> {
    if (items.isEmpty()) return emptyList()
    val calendar = Calendar.getInstance(locale)
    val grouped = LinkedHashMap<Long, MutableList<MediaItem>>()
    val representativeMs = HashMap<Long, Long>()

    for (item in items) {
        val ts = item.effectiveTimestampMs
        val key = if (ts > 0L) {
            calendar.timeInMillis = ts
            calendar.get(Calendar.YEAR) * 1000L + calendar.get(Calendar.DAY_OF_YEAR)
        } else {
            0L
        }
        grouped.getOrPut(key) { mutableListOf() }.add(item)
        if (key !in representativeMs) {
            representativeMs[key] = ts
        }
    }

    return grouped.map { (key, groupItems) ->
        val ts = representativeMs[key] ?: 0L
        val label = if (ts > 0L) {
            GalleryFormatters.formatDateHeader(ts, locale)
        } else {
            unknownDateLabel
        }
        MediaDayGroup(dayKey = key, label = label, items = groupItems)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaThumbTile(
    item: MediaItem,
    annotation: MediaAnnotation?,
    bookmarkCount: Int,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = reducedMotionEnabled()
    val dpSpec = if (reducedMotion) snap<Dp>() else AppMotion.spatialSpec()

    val innerPadding by animateDpAsState(
        targetValue = if (selected) 7.dp else 0.dp,
        animationSpec = dpSpec,
        label = "ThumbSelectPadding"
    )
    val tileShape = animatedUniformShape(
        radius = if (selected) 18.dp else cornerRadius,
        label = "ThumbTileRadius"
    )
    val outerShape = animatedUniformShape(
        radius = cornerRadius,
        label = "ThumbOuterRadius"
    )

    val isFavorite = annotation?.isFavorite == true
    val hasNoteOrTags = annotation != null && (annotation.userNote.isNotBlank() || annotation.userTags.isNotEmpty())
    val hasAi = annotation?.hasAiAnalysis == true
    val hasBottomLeft = isFavorite || hasNoteOrTags || hasAi || bookmarkCount > 0
    val hasBottomRight = item.isVideo || item.isGif
    val showScrim = hasBottomLeft || hasBottomRight

    val refreshVersion = LocalMediaRefreshVersion.current
    val imageRequest = remember(item.uri, item.dateModifiedSec, refreshVersion) {
        val cacheKey = "${item.uri}_${item.dateModifiedSec}_$refreshVersion"
        ImageRequest.Builder(context)
            .data(item.uri)
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .crossfade(true)
            .build()
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(outerShape)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            )
            .semantics { this.selected = selected }
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .clip(tileShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            AsyncImage(
                model = imageRequest,
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            if (showScrim) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.58f)
                                )
                            )
                        )
                )
            }

            if (hasBottomLeft) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 6.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isFavorite) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = stringResource(R.string.media_cd_favorite),
                            tint = Color(0xFFFF6B81),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    if (hasNoteOrTags) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = stringResource(R.string.media_cd_note),
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    if (hasAi) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(R.string.media_cd_ai_analyzed),
                            tint = Color(0xFFFFE082),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    if (bookmarkCount > 0) {
                        Row(
                            modifier = Modifier
                                .clip(AppShapes.Pill)
                                .background(Color.Black.copy(alpha = 0.62f))
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bookmark,
                                contentDescription = stringResource(R.string.media_cd_bookmarks, bookmarkCount),
                                tint = Color.White,
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = bookmarkCount.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 9.sp,
                                    lineHeight = 11.sp
                                ),
                                color = Color.White
                            )
                        }
                    }
                }
            }

            if (item.isVideo) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = 6.dp)
                        .clip(AppShapes.Pill)
                        .background(Color.Black.copy(alpha = 0.66f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = GalleryFormatters.formatDuration(item.durationMs),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 10.sp,
                            lineHeight = 12.sp
                        ),
                        color = Color.White
                    )
                }
            } else if (item.isGif) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = 6.dp)
                        .clip(AppShapes.Pill)
                        .background(Color.Black.copy(alpha = 0.66f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.media_badge_gif),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            lineHeight = 11.sp
                        ),
                        color = Color.White
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = selectionMode || selected,
            enter = fadeIn(AppMotion.fastSpec()) + scaleIn(AppMotion.fastSpec(), initialScale = 0.7f),
            exit = fadeOut(AppMotion.fastSpec()) + scaleOut(AppMotion.fastSpec(), targetScale = 0.7f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(7.dp)
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = stringResource(R.string.media_cd_selected),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                )
            }
        }
    }
}

@Composable
fun PermissionBannerCard(
    permissionState: MediaPermissionState,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (permissionState) {
        MediaPermissionState.GRANTED_ALL -> Unit
        MediaPermissionState.DENIED -> {
            Surface(
                modifier = modifier.fillMaxWidth(),
                shape = AppShapes.Card,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.permission_denied_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.permission_denied_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Button(
                        onClick = onRequestPermission,
                        shape = AppShapes.Pill,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.permission_grant_button),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
        MediaPermissionState.GRANTED_PARTIAL -> {
            Surface(
                modifier = modifier.fillMaxWidth(),
                shape = AppShapes.Large,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.permission_partial_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.permission_partial_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = onRequestPermission,
                        shape = AppShapes.Pill,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.permission_manage_access),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MediaSelectionActionBar(
    selectedCount: Int,
    allSelected: Boolean,
    allFavorites: Boolean,
    onClearSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onFavoriteClick: () -> Unit,
    onTagClick: () -> Unit,
    onMoveCopyClick: () -> Unit,
    onBatchAiIndexClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AppShapes.Large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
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
                IconButton(
                    onClick = onClearSelection,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.selection_clear),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = stringResource(R.string.selection_count, selectedCount),
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 18.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = AppShapes.Pill,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .clip(AppShapes.Pill)
                        .bounceClickable(onClick = onToggleSelectAll)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SelectAll,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (allSelected) {
                                stringResource(R.string.selection_clear)
                            } else {
                                stringResource(R.string.selection_select_all)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            val actionsScrollState = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .consumeHorizontalNestedScroll()
                    .horizontalFadingEdge(actionsScrollState, edgeWidth = 22.dp)
                    .horizontalScroll(actionsScrollState),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SelectionActionPill(
                    icon = if (allFavorites) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = if (allFavorites) {
                        stringResource(R.string.action_unfavorite)
                    } else {
                        stringResource(R.string.action_favorite)
                    },
                    onClick = onFavoriteClick
                )
                SelectionActionPill(
                    icon = Icons.Rounded.Tag,
                    label = stringResource(R.string.action_add_tag),
                    onClick = onTagClick
                )
                SelectionActionPill(
                    icon = Icons.Rounded.FolderOpen,
                    label = stringResource(R.string.action_move_copy),
                    onClick = onMoveCopyClick
                )
                SelectionActionPill(
                    icon = Icons.Rounded.AutoAwesome,
                    label = stringResource(R.string.action_ai_index),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = onBatchAiIndexClick
                )
                SelectionActionPill(
                    icon = Icons.Rounded.Share,
                    label = stringResource(R.string.action_share),
                    onClick = onShareClick
                )
                SelectionActionPill(
                    icon = Icons.Rounded.DeleteOutline,
                    label = stringResource(R.string.action_delete),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    onClick = onDeleteClick
                )
            }
        }
    }
}

@Composable
private fun SelectionActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = AppShapes.Pill,
        color = containerColor,
        modifier = Modifier
            .clip(AppShapes.Pill)
            .bounceClickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun MediaDateGroupHeader(
    label: String,
    count: Int,
    selectionMode: Boolean,
    allInGroupSelected: Boolean,
    onToggleSelectGroup: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 6.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (selectionMode) {
            Surface(
                shape = AppShapes.Pill,
                color = if (allInGroupSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                border = if (allInGroupSelected) null else BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .clip(AppShapes.Pill)
                    .bounceClickable(onClick = onToggleSelectGroup)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (allInGroupSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.selection_select_day),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (allInGroupSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}
