package app.flameproject.gallery.ui.screens.photos

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.flameproject.gallery.R
import app.flameproject.gallery.data.local.MediaAnnotation
import app.flameproject.gallery.data.local.UserPreferences
import app.flameproject.gallery.data.media.MediaFolder
import app.flameproject.gallery.data.media.MediaItem
import app.flameproject.gallery.data.media.MediaType
import app.flameproject.gallery.ui.MediaPermissionState
import app.flameproject.gallery.ui.components.consumeHorizontalNestedScroll
import app.flameproject.gallery.ui.components.horizontalFadingEdge
import app.flameproject.gallery.ui.components.BatchTagDialog
import app.flameproject.gallery.ui.components.ConfirmDeleteDialog
import app.flameproject.gallery.ui.components.MediaDateGroupHeader
import app.flameproject.gallery.ui.components.MediaSelectionActionBar
import app.flameproject.gallery.ui.components.MediaThumbTile
import app.flameproject.gallery.ui.components.MoveCopyFolderDialog
import app.flameproject.gallery.ui.components.PermissionBannerCard
import app.flameproject.gallery.ui.components.groupMediaByCalendarDay
import app.flameproject.gallery.ui.motion.AppMotion
import app.flameproject.gallery.ui.motion.bounceClickable
import app.flameproject.gallery.ui.theme.AppShapes
import java.util.Locale

enum class PhotosQuickFilter {
    ALL,
    PHOTOS,
    VIDEOS,
    FAVORITES,
    NOTED,
    AI_ANALYZED
}

@Composable
fun PhotosScreen(
    items: List<MediaItem>,
    folders: List<MediaFolder>,
    annotations: Map<Long, MediaAnnotation>,
    bookmarkCounts: Map<Long, Int>,
    gridColumns: Int,
    permissionState: MediaPermissionState,
    isLoading: Boolean,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onGridColumnsChange: (Int) -> Unit,
    onOpenMedia: (items: List<MediaItem>, index: Int) -> Unit,
    onSetFavorite: (items: List<MediaItem>, favorite: Boolean) -> Unit,
    onAddTags: (items: List<MediaItem>, tags: List<String>) -> Unit,
    onMoveCopyItems: (items: List<MediaItem>, targetFolderName: String, moveAfterCopy: Boolean) -> Unit,
    onBatchAiIndex: (items: List<MediaItem>) -> Unit,
    onShareItems: (items: List<MediaItem>) -> Unit,
    onDeleteItems: (items: List<MediaItem>, permanent: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeFilter by remember { mutableStateOf(PhotosQuickFilter.ALL) }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }
    var showBatchTagDialog by remember { mutableStateOf(false) }
    var showMoveCopyDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val filteredItems = remember(items, annotations, bookmarkCounts, activeFilter) {
        when (activeFilter) {
            PhotosQuickFilter.ALL -> items
            PhotosQuickFilter.PHOTOS -> items.filter { it.mediaType == MediaType.IMAGE }
            PhotosQuickFilter.VIDEOS -> items.filter { it.mediaType == MediaType.VIDEO }
            PhotosQuickFilter.FAVORITES -> items.filter { annotations[it.id]?.isFavorite == true }
            PhotosQuickFilter.NOTED -> items.filter { item ->
                val ann = annotations[item.id]
                (bookmarkCounts[item.id] ?: 0) > 0 ||
                    ann?.userNote?.isNotBlank() == true ||
                    ann?.userTags?.isNotEmpty() == true
            }
            PhotosQuickFilter.AI_ANALYZED -> items.filter { annotations[it.id]?.hasAiAnalysis == true }
        }
    }

    LaunchedEffect(filteredItems) {
        if (selectedIds.isNotEmpty()) {
            val validIds = filteredItems.mapTo(HashSet(filteredItems.size)) { it.id }
            val pruned = selectedIds.filterTo(HashSet()) { it in validIds }
            if (pruned.size != selectedIds.size) {
                selectedIds = pruned
            }
        }
    }

    val selectionMode = selectedIds.isNotEmpty()
    BackHandler(enabled = selectionMode) {
        selectedIds = emptySet()
    }

    val selectedItems = remember(filteredItems, selectedIds) {
        if (selectedIds.isEmpty()) emptyList() else filteredItems.filter { it.id in selectedIds }
    }
    val allSelectedFavorites = remember(selectedItems, annotations) {
        selectedItems.isNotEmpty() && selectedItems.all { annotations[it.id]?.isFavorite == true }
    }

    val configuration = LocalConfiguration.current
    val locale = remember(configuration) {
        configuration.locales.get(0) ?: Locale.getDefault()
    }
    val unknownDateLabel = stringResource(R.string.media_date_unknown)
    val dayGroups = remember(filteredItems, locale, unknownDateLabel) {
        groupMediaByCalendarDay(filteredItems, locale, unknownDateLabel)
    }
    val indexByMediaId = remember(filteredItems) {
        HashMap<Long, Int>(filteredItems.size).apply {
            filteredItems.forEachIndexed { index, item -> put(item.id, index) }
        }
    }

    val safeColumns = gridColumns.coerceIn(3, 5)
    val tileCornerRadius = when (safeColumns) {
        3 -> 14.dp
        4 -> 11.dp
        else -> 9.dp
    }

    Column(modifier = modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = selectionMode,
            transitionSpec = {
                fadeIn(AppMotion.fastSpec()) togetherWith fadeOut(AppMotion.fastSpec())
            },
            label = "PhotosHeaderMode",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) { inSelection ->
            if (inSelection) {
                MediaSelectionActionBar(
                    selectedCount = selectedIds.size,
                    allSelected = filteredItems.isNotEmpty() && selectedIds.size == filteredItems.size,
                    allFavorites = allSelectedFavorites,
                    onClearSelection = { selectedIds = emptySet() },
                    onToggleSelectAll = {
                        selectedIds = if (selectedIds.size == filteredItems.size) {
                            emptySet()
                        } else {
                            filteredItems.mapTo(LinkedHashSet()) { it.id }
                        }
                    },
                    onFavoriteClick = {
                        onSetFavorite(selectedItems, !allSelectedFavorites)
                    },
                    onTagClick = { showBatchTagDialog = true },
                    onMoveCopyClick = { showMoveCopyDialog = true },
                    onBatchAiIndexClick = {
                        onBatchAiIndex(selectedItems)
                        selectedIds = emptySet()
                    },
                    onShareClick = {
                        onShareItems(selectedItems)
                        selectedIds = emptySet()
                    },
                    onDeleteClick = { showDeleteDialog = true }
                )
            } else {
                PhotosTopHeader(
                    itemCount = filteredItems.size,
                    gridColumns = safeColumns,
                    isLoading = isLoading,
                    onCycleColumns = {
                        val supported = UserPreferences.SUPPORTED_GRID_COLUMNS
                        val currentIndex = supported.indexOf(safeColumns)
                        val next = supported[(currentIndex + 1) % supported.size]
                        onGridColumnsChange(next)
                    },
                    onRefresh = onRefresh
                )
            }
        }

        if (permissionState != MediaPermissionState.DENIED) {
            val filterListState = rememberLazyListState()
            LazyRow(
                state = filterListState,
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .consumeHorizontalNestedScroll()
                    .horizontalFadingEdge(filterListState, edgeWidth = 24.dp)
                    .padding(bottom = 8.dp)
            ) {
                items(PhotosQuickFilter.entries) { filter ->
                    QuickFilterPill(
                        label = quickFilterLabel(filter),
                        icon = quickFilterIcon(filter),
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter }
                    )
                }
            }
        }

        when {
            permissionState == MediaPermissionState.DENIED -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PermissionBannerCard(
                        permissionState = permissionState,
                        onRequestPermission = onRequestPermission
                    )
                }
            }
            isLoading && items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 112.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LoadingIndicator()
                        Text(
                            text = stringResource(R.string.photos_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            filteredItems.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (permissionState == MediaPermissionState.GRANTED_PARTIAL) {
                        PermissionBannerCard(
                            permissionState = permissionState,
                            onRequestPermission = onRequestPermission
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        PhotosEmptyStateCard(
                            hasActiveFilter = activeFilter != PhotosQuickFilter.ALL,
                            onClearFilter = { activeFilter = PhotosQuickFilter.ALL }
                        )
                    }
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(safeColumns),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 4.dp,
                        bottom = 112.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (permissionState == MediaPermissionState.GRANTED_PARTIAL) {
                        item(
                            key = "partial_permission_banner",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            PermissionBannerCard(
                                permissionState = permissionState,
                                onRequestPermission = onRequestPermission,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                    }

                    for (group in dayGroups) {
                        val groupIds = group.items.map { it.id }
                        val allInGroupSelected = selectionMode && groupIds.all { it in selectedIds }

                        item(
                            key = "day_header_${group.dayKey}",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "date_header"
                        ) {
                            MediaDateGroupHeader(
                                label = group.label,
                                count = group.items.size,
                                selectionMode = selectionMode,
                                allInGroupSelected = allInGroupSelected,
                                onToggleSelectGroup = {
                                    selectedIds = if (allInGroupSelected) {
                                        selectedIds - groupIds.toSet()
                                    } else {
                                        selectedIds + groupIds
                                    }
                                }
                            )
                        }

                        items(
                            items = group.items,
                            key = { it.id },
                            contentType = { "media_tile" }
                        ) { item ->
                            val isSelected = item.id in selectedIds
                            MediaThumbTile(
                                item = item,
                                annotation = annotations[item.id],
                                bookmarkCount = bookmarkCounts[item.id] ?: 0,
                                selected = isSelected,
                                selectionMode = selectionMode,
                                cornerRadius = tileCornerRadius,
                                onClick = {
                                    if (selectionMode) {
                                        selectedIds = if (isSelected) {
                                            selectedIds - item.id
                                        } else {
                                            selectedIds + item.id
                                        }
                                    } else {
                                        val index = indexByMediaId[item.id] ?: 0
                                        onOpenMedia(filteredItems, index)
                                    }
                                },
                                onLongClick = {
                                    selectedIds = if (isSelected) {
                                        selectedIds - item.id
                                    } else {
                                        selectedIds + item.id
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBatchTagDialog && selectedItems.isNotEmpty()) {
        BatchTagDialog(
            itemCount = selectedItems.size,
            onDismiss = { showBatchTagDialog = false },
            onConfirm = { tags ->
                showBatchTagDialog = false
                onAddTags(selectedItems, tags)
                selectedIds = emptySet()
            }
        )
    }

    if (showMoveCopyDialog && selectedItems.isNotEmpty()) {
        MoveCopyFolderDialog(
            itemCount = selectedItems.size,
            folders = folders.filterNot { it.isHidden },
            onDismiss = { showMoveCopyDialog = false },
            onConfirm = { targetFolderName, moveAfterCopy ->
                showMoveCopyDialog = false
                onMoveCopyItems(selectedItems, targetFolderName, moveAfterCopy)
                selectedIds = emptySet()
            }
        )
    }

    if (showDeleteDialog && selectedItems.isNotEmpty()) {
        ConfirmDeleteDialog(
            itemCount = selectedItems.size,
            onDismiss = { showDeleteDialog = false },
            onConfirm = { permanent ->
                showDeleteDialog = false
                onDeleteItems(selectedItems, permanent)
                selectedIds = emptySet()
            }
        )
    }
}

@Composable
private fun PhotosTopHeader(
    itemCount: Int,
    gridColumns: Int,
    isLoading: Boolean,
    onCycleColumns: () -> Unit,
    onRefresh: () -> Unit
) {
    val gridCd = stringResource(R.string.photos_grid_columns_cd, gridColumns)
    val refreshCd = stringResource(R.string.photos_refresh_cd)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.photos_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.photos_item_count, itemCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 5.dp),
                maxLines = 1
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = AppShapes.Pill,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .clip(AppShapes.Pill)
                    .semantics { contentDescription = gridCd }
                    .bounceClickable(onClick = onCycleColumns)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridView,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = gridColumns.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = refreshCd }
                    .bounceClickable(onClick = onRefresh)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isLoading) {
                        LoadingIndicator(modifier = Modifier.size(20.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickFilterPill(
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = AppMotion.fastSpec(),
        label = "FilterChipBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = AppMotion.fastSpec(),
        label = "FilterChipContent"
    )

    Surface(
        shape = AppShapes.Pill,
        color = containerColor,
        modifier = Modifier
            .clip(AppShapes.Pill)
            .bounceClickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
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
private fun PhotosEmptyStateCard(
    hasActiveFilter: Boolean,
    onClearFilter: () -> Unit
) {
    Surface(
        shape = AppShapes.Card,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = stringResource(
                    if (hasActiveFilter) R.string.photos_filter_empty_title else R.string.photos_empty_title
                ),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(
                    if (hasActiveFilter) R.string.photos_filter_empty_body else R.string.photos_empty_body
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (hasActiveFilter) {
                Spacer(modifier = Modifier.height(4.dp))
                FilledTonalButton(
                    onClick = onClearFilter,
                    shape = AppShapes.Pill,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(stringResource(R.string.action_clear_filter))
                }
            }
        }
    }
}

@Composable
private fun quickFilterLabel(filter: PhotosQuickFilter): String = when (filter) {
    PhotosQuickFilter.ALL -> stringResource(R.string.filter_all)
    PhotosQuickFilter.PHOTOS -> stringResource(R.string.filter_photos)
    PhotosQuickFilter.VIDEOS -> stringResource(R.string.filter_videos)
    PhotosQuickFilter.FAVORITES -> stringResource(R.string.filter_favorites)
    PhotosQuickFilter.NOTED -> stringResource(R.string.filter_noted)
    PhotosQuickFilter.AI_ANALYZED -> stringResource(R.string.filter_ai_analyzed)
}

private fun quickFilterIcon(filter: PhotosQuickFilter): ImageVector? = when (filter) {
    PhotosQuickFilter.ALL -> null
    PhotosQuickFilter.PHOTOS -> Icons.Rounded.Image
    PhotosQuickFilter.VIDEOS -> Icons.Rounded.Videocam
    PhotosQuickFilter.FAVORITES -> Icons.Rounded.Favorite
    PhotosQuickFilter.NOTED -> Icons.Rounded.EditNote
    PhotosQuickFilter.AI_ANALYZED -> Icons.Rounded.AutoAwesome
}
