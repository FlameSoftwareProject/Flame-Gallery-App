package app.flameproject.gallery.ui.screens.folders

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.carousel.CarouselDefaults
import androidx.compose.material3.carousel.HorizontalUncontainedCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flameproject.gallery.R
import app.flameproject.gallery.data.local.FolderSortOrder
import app.flameproject.gallery.data.local.MediaAnnotation
import app.flameproject.gallery.data.local.UserPreferences
import app.flameproject.gallery.data.media.MediaFolder
import app.flameproject.gallery.data.media.MediaItem
import app.flameproject.gallery.data.media.SmartCollectionType
import app.flameproject.gallery.ui.FolderBrowseTarget
import app.flameproject.gallery.ui.MediaPermissionState
import app.flameproject.gallery.ui.components.BatchTagDialog
import app.flameproject.gallery.ui.components.ConfirmDeleteDialog
import app.flameproject.gallery.ui.components.LocalMediaRefreshVersion
import app.flameproject.gallery.ui.components.consumeHorizontalNestedScroll
import app.flameproject.gallery.ui.components.MediaDateGroupHeader
import app.flameproject.gallery.ui.components.MediaSelectionActionBar
import app.flameproject.gallery.ui.components.MediaThumbTile
import app.flameproject.gallery.ui.components.MoveCopyFolderDialog
import app.flameproject.gallery.ui.components.PermissionBannerCard
import app.flameproject.gallery.ui.components.groupMediaByCalendarDay
import app.flameproject.gallery.ui.motion.AppMotion
import app.flameproject.gallery.ui.motion.bounceClickable
import app.flameproject.gallery.ui.theme.AppShapes
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import java.util.Locale

@Composable
fun smartCollectionLabel(type: SmartCollectionType): String = when (type) {
    SmartCollectionType.FAVORITES -> stringResource(R.string.smart_collection_favorites)
    SmartCollectionType.VIDEOS -> stringResource(R.string.smart_collection_videos)
    SmartCollectionType.SCREENSHOTS -> stringResource(R.string.smart_collection_screenshots)
    SmartCollectionType.NOTED -> stringResource(R.string.smart_collection_noted)
    SmartCollectionType.AI_ANALYZED -> stringResource(R.string.smart_collection_ai_analyzed)
}

@Composable
fun FoldersScreen(
    folders: List<MediaFolder>,
    smartCollectionCounts: Map<SmartCollectionType, Int>,
    sortOrder: FolderSortOrder,
    permissionState: MediaPermissionState,
    isLoading: Boolean,
    onRequestPermission: () -> Unit,
    onSortOrderChange: (FolderSortOrder) -> Unit,
    onOpenTarget: (FolderBrowseTarget) -> Unit,
    onTogglePinFolder: (bucketId: String) -> Unit,
    onToggleHideFolder: (bucketId: String) -> Unit,
    onUnhideAllFolders: () -> Unit,
    onBatchAiIndexFolder: (MediaFolder) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleFolders = remember(folders) { folders.filterNot { it.isHidden } }
    val hiddenFolders = remember(folders) { folders.filter { it.isHidden } }

    var showSortMenu by remember { mutableStateOf(false) }
    var showHiddenDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        FoldersTopHeader(
            sortOrder = sortOrder,
            hiddenCount = hiddenFolders.size,
            showSortMenu = showSortMenu,
            onToggleSortMenu = { showSortMenu = it },
            onSortOrderChange = {
                showSortMenu = false
                onSortOrderChange(it)
            },
            onOpenHiddenFolders = { showHiddenDialog = true }
        )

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
            isLoading && folders.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 112.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingIndicator()
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 164.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 112.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (permissionState == MediaPermissionState.GRANTED_PARTIAL) {
                        item(
                            key = "folders_partial_permission",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            PermissionBannerCard(
                                permissionState = permissionState,
                                onRequestPermission = onRequestPermission
                            )
                        }
                    }

                    item(
                        key = "smart_collections_header",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        Text(
                            text = stringResource(R.string.folders_smart_collections),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    item(
                        key = "smart_collections_strip",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        SmartCollectionsCarousel(
                            smartCollectionCounts = smartCollectionCounts,
                            onOpenTarget = onOpenTarget
                        )
                    }

                    item(
                        key = "device_folders_header",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        Text(
                            text = stringResource(R.string.folders_device_folders),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    if (visibleFolders.isEmpty()) {
                        item(
                            key = "device_folders_empty",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Surface(
                                shape = AppShapes.Card,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.FolderOpen,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.folders_empty_title),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.folders_empty_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = visibleFolders,
                            key = { it.bucketId },
                            contentType = { "folder_card" }
                        ) { folder ->
                            DeviceFolderCard(
                                folder = folder,
                                onClick = {
                                    onOpenTarget(FolderBrowseTarget.Bucket(folder.bucketId, folder.name))
                                },
                                onTogglePin = { onTogglePinFolder(folder.bucketId) },
                                onHide = { onToggleHideFolder(folder.bucketId) },
                                onBatchAiIndex = { onBatchAiIndexFolder(folder) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHiddenDialog && hiddenFolders.isNotEmpty()) {
        HiddenFoldersDialog(
            hiddenFolders = hiddenFolders,
            onUnhideFolder = { bucketId ->
                onToggleHideFolder(bucketId)
                if (hiddenFolders.size <= 1) {
                    showHiddenDialog = false
                }
            },
            onUnhideAll = {
                showHiddenDialog = false
                onUnhideAllFolders()
            },
            onDismiss = { showHiddenDialog = false }
        )
    }
}

@Composable
private fun FoldersTopHeader(
    sortOrder: FolderSortOrder,
    hiddenCount: Int,
    showSortMenu: Boolean,
    onToggleSortMenu: (Boolean) -> Unit,
    onSortOrderChange: (FolderSortOrder) -> Unit,
    onOpenHiddenFolders: () -> Unit
) {
    val sortCd = stringResource(R.string.folders_sort_cd)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(R.string.folders_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (hiddenCount > 0) {
                Surface(
                    shape = AppShapes.Pill,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .clip(AppShapes.Pill)
                        .bounceClickable(onClick = onOpenHiddenFolders)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = stringResource(R.string.folders_hidden_button, hiddenCount),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1
                        )
                    }
                }
            }

            Box {
                Surface(
                    shape = AppShapes.Pill,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .clip(AppShapes.Pill)
                        .semantics { contentDescription = sortCd }
                        .bounceClickable(onClick = { onToggleSortMenu(true) })
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = folderSortLabel(sortOrder),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }

                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { onToggleSortMenu(false) },
                    shape = AppShapes.Medium
                ) {
                    FolderSortOrder.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(folderSortLabel(option)) },
                            trailingIcon = {
                                if (option == sortOrder) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            onClick = { onSortOrderChange(option) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartCollectionsCarousel(
    smartCollectionCounts: Map<SmartCollectionType, Int>,
    onOpenTarget: (FolderBrowseTarget) -> Unit
) {
    val collections = SmartCollectionType.entries
    val carouselState = rememberCarouselState { collections.size }

    HorizontalUncontainedCarousel(
        state = carouselState,
        itemWidth = 140.dp,
        itemSpacing = 10.dp,
        flingBehavior = CarouselDefaults.noSnapFlingBehavior(),
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .consumeHorizontalNestedScroll()
    ) { index ->
        val type = collections[index]
        SmartCollectionCard(
            type = type,
            count = smartCollectionCounts[type] ?: 0,
            onClick = { onOpenTarget(FolderBrowseTarget.Smart(type)) },
            modifier = Modifier
                .fillMaxSize()
                .maskClip(RoundedCornerShape(24.dp))
        )
    }
}

@Composable
private fun SmartCollectionCard(
    type: SmartCollectionType,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = when (type) {
        SmartCollectionType.FAVORITES -> MaterialTheme.colorScheme.errorContainer
        SmartCollectionType.VIDEOS -> MaterialTheme.colorScheme.secondaryContainer
        SmartCollectionType.SCREENSHOTS -> MaterialTheme.colorScheme.tertiaryContainer
        SmartCollectionType.NOTED -> MaterialTheme.colorScheme.primaryContainer
        SmartCollectionType.AI_ANALYZED -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when (type) {
        SmartCollectionType.FAVORITES -> MaterialTheme.colorScheme.onErrorContainer
        SmartCollectionType.VIDEOS -> MaterialTheme.colorScheme.onSecondaryContainer
        SmartCollectionType.SCREENSHOTS -> MaterialTheme.colorScheme.onTertiaryContainer
        SmartCollectionType.NOTED -> MaterialTheme.colorScheme.onPrimaryContainer
        SmartCollectionType.AI_ANALYZED -> MaterialTheme.colorScheme.onSurface
    }
    val icon = when (type) {
        SmartCollectionType.FAVORITES -> Icons.Rounded.Favorite
        SmartCollectionType.VIDEOS -> Icons.Rounded.Videocam
        SmartCollectionType.SCREENSHOTS -> Icons.Rounded.Screenshot
        SmartCollectionType.NOTED -> Icons.Rounded.EditNote
        SmartCollectionType.AI_ANALYZED -> Icons.Rounded.AutoAwesome
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        modifier = modifier.bounceClickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Text(
                text = smartCollectionLabel(type),
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DeviceFolderCard(
    folder: MediaFolder,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onHide: () -> Unit,
    onBatchAiIndex: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var menuExpanded by remember { mutableStateOf(false) }

    val refreshVersion = LocalMediaRefreshVersion.current
    val coverRequest = remember(folder.coverUri, refreshVersion) {
        val cacheKey = "${folder.coverUri}_$refreshVersion"
        ImageRequest.Builder(context)
            .data(folder.coverUri)
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .crossfade(true)
            .build()
    }

    val countSummary = when {
        folder.photoCount > 0 && folder.videoCount > 0 ->
            stringResource(R.string.folders_photo_video_counts, folder.photoCount, folder.videoCount)
        folder.videoCount > 0 ->
            stringResource(R.string.folders_videos_only_count, folder.videoCount)
        else ->
            stringResource(R.string.folders_photos_only_count, folder.photoCount)
    }

    Surface(
        shape = AppShapes.Large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.Large)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuExpanded = true
                }
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp)
                    .aspectRatio(1.15f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                AsyncImage(
                    model = coverRequest,
                    contentDescription = folder.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.52f))
                            )
                        )
                )

                if (folder.isPinned) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = stringResource(R.string.folders_pinned_cd),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.42f))
                            .bounceClickable(onClick = { menuExpanded = true }),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.folders_more_cd),
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        shape = AppShapes.Medium
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (folder.isPinned) {
                                            R.string.folders_action_unpin
                                        } else {
                                            R.string.folders_action_pin
                                        }
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onTogglePin()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.folders_action_ai_index)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onBatchAiIndex()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.folders_action_hide)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onHide()
                            }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(AppShapes.Pill)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = folder.itemCount.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                        color = Color.White
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (folder.relativePath.isNotBlank()) {
                    Text(
                        text = folder.relativePath.trimEnd('/'),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = countSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HiddenFoldersDialog(
    hiddenFolders: List<MediaFolder>,
    onUnhideFolder: (bucketId: String) -> Unit,
    onUnhideAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = AppShapes.Dialog,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.folders_hidden_dialog_title),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(hiddenFolders, key = { it.bucketId }) { folder ->
                    val refreshVersion = LocalMediaRefreshVersion.current
                    val request = remember(folder.coverUri, refreshVersion) {
                        val cacheKey = "${folder.coverUri}_$refreshVersion"
                        ImageRequest.Builder(context)
                            .data(folder.coverUri)
                            .memoryCacheKey(cacheKey)
                            .diskCacheKey(cacheKey)
                            .crossfade(true)
                            .build()
                    }
                    Surface(
                        shape = AppShapes.Medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(AppShapes.Small)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                AsyncImage(
                                    model = request,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.photos_item_count, folder.itemCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = { onUnhideFolder(folder.bucketId) },
                                shape = AppShapes.Pill,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.folders_unhide),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_close))
            }
        },
        confirmButton = {
            Button(
                onClick = onUnhideAll,
                shape = AppShapes.Pill,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(stringResource(R.string.folders_unhide_all))
            }
        }
    )
}

@Composable
fun FolderDetailScreen(
    target: FolderBrowseTarget,
    items: List<MediaItem>,
    allFolders: List<MediaFolder>,
    annotations: Map<Long, MediaAnnotation>,
    bookmarkCounts: Map<Long, Int>,
    gridColumns: Int,
    onBack: () -> Unit,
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
    var selectedIds by remember(target) { mutableStateOf(emptySet<Long>()) }
    var showBatchTagDialog by remember { mutableStateOf(false) }
    var showMoveCopyDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(items) {
        if (selectedIds.isNotEmpty()) {
            val validIds = items.mapTo(HashSet(items.size)) { it.id }
            val pruned = selectedIds.filterTo(HashSet()) { it in validIds }
            if (pruned.size != selectedIds.size) {
                selectedIds = pruned
            }
        }
    }

    val selectionMode = selectedIds.isNotEmpty()
    BackHandler {
        if (selectionMode) {
            selectedIds = emptySet()
        } else {
            onBack()
        }
    }

    val selectedItems = remember(items, selectedIds) {
        if (selectedIds.isEmpty()) emptyList() else items.filter { it.id in selectedIds }
    }
    val allSelectedFavorites = remember(selectedItems, annotations) {
        selectedItems.isNotEmpty() && selectedItems.all { annotations[it.id]?.isFavorite == true }
    }

    val configuration = LocalConfiguration.current
    val locale = remember(configuration) {
        configuration.locales.get(0) ?: Locale.getDefault()
    }
    val unknownDateLabel = stringResource(R.string.media_date_unknown)
    val dayGroups = remember(items, locale, unknownDateLabel) {
        groupMediaByCalendarDay(items, locale, unknownDateLabel)
    }
    val indexByMediaId = remember(items) {
        HashMap<Long, Int>(items.size).apply {
            items.forEachIndexed { index, item -> put(item.id, index) }
        }
    }

    val title = when (target) {
        is FolderBrowseTarget.Bucket -> target.title
        is FolderBrowseTarget.Smart -> smartCollectionLabel(target.type)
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
            label = "FolderDetailHeaderMode",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) { inSelection ->
            if (inSelection) {
                MediaSelectionActionBar(
                    selectedCount = selectedIds.size,
                    allSelected = items.isNotEmpty() && selectedIds.size == items.size,
                    allFavorites = allSelectedFavorites,
                    onClearSelection = { selectedIds = emptySet() },
                    onToggleSelectAll = {
                        selectedIds = if (selectedIds.size == items.size) {
                            emptySet()
                        } else {
                            items.mapTo(LinkedHashSet()) { it.id }
                        }
                    },
                    onFavoriteClick = { onSetFavorite(selectedItems, !allSelectedFavorites) },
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
                FolderDetailTopBar(
                    title = title,
                    itemCount = items.size,
                    gridColumns = safeColumns,
                    canAiIndex = items.isNotEmpty(),
                    onBack = onBack,
                    onBatchAiIndexFolder = { onBatchAiIndex(items) },
                    onCycleColumns = {
                        val supported = UserPreferences.SUPPORTED_GRID_COLUMNS
                        val idx = supported.indexOf(safeColumns)
                        onGridColumnsChange(supported[(idx + 1) % supported.size])
                    }
                )
            }
        }

        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 112.dp),
                contentAlignment = Alignment.Center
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
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.folder_detail_empty_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.folder_detail_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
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
                for (group in dayGroups) {
                    val groupIds = group.items.map { it.id }
                    val allInGroupSelected = selectionMode && groupIds.all { it in selectedIds }

                    item(
                        key = "detail_header_${group.dayKey}",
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
                                    onOpenMedia(items, index)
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
            folders = allFolders.filterNot { it.isHidden },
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
private fun FolderDetailTopBar(
    title: String,
    itemCount: Int,
    gridColumns: Int,
    canAiIndex: Boolean,
    onBack: () -> Unit,
    onBatchAiIndexFolder: () -> Unit,
    onCycleColumns: () -> Unit
) {
    val gridCd = stringResource(R.string.photos_grid_columns_cd, gridColumns)
    val aiCd = stringResource(R.string.folder_detail_ai_index_cd)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.folder_detail_back_cd),
                tint = MaterialTheme.colorScheme.onSurface
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.photos_item_count, itemCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (canAiIndex) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = aiCd }
                    .bounceClickable(onClick = onBatchAiIndexFolder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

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
    }
}

@Composable
private fun folderSortLabel(order: FolderSortOrder): String = when (order) {
    FolderSortOrder.RECENT -> stringResource(R.string.folders_sort_recent)
    FolderSortOrder.NAME -> stringResource(R.string.folders_sort_name)
    FolderSortOrder.COUNT -> stringResource(R.string.folders_sort_count)
}
