package app.flameproject.gallery.ui.screens.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.flameproject.gallery.R
import app.flameproject.gallery.data.ai.AiSemanticMatch
import app.flameproject.gallery.data.local.AiEngineMode
import app.flameproject.gallery.data.local.MediaAnnotation
import app.flameproject.gallery.data.media.DuplicateGroup
import app.flameproject.gallery.data.media.DuplicateScanProgress
import app.flameproject.gallery.data.media.MediaItem
import app.flameproject.gallery.data.media.SearchDateFilter
import app.flameproject.gallery.data.media.SearchFilterState
import app.flameproject.gallery.data.media.SearchHit
import app.flameproject.gallery.data.media.SearchMatchSource
import app.flameproject.gallery.data.media.SearchMediaFilter
import app.flameproject.gallery.ui.BatchAiIndexState
import app.flameproject.gallery.ui.GalleryFormatters
import app.flameproject.gallery.ui.MediaPermissionState
import app.flameproject.gallery.ui.SemanticSearchState
import app.flameproject.gallery.ui.components.ConfirmDeleteDialog
import app.flameproject.gallery.ui.components.LocalMediaRefreshVersion
import app.flameproject.gallery.ui.components.consumeHorizontalNestedScroll
import app.flameproject.gallery.ui.components.horizontalFadingEdge
import app.flameproject.gallery.ui.components.PermissionBannerCard
import app.flameproject.gallery.ui.motion.AppMotion
import app.flameproject.gallery.ui.motion.bounceClickable
import app.flameproject.gallery.ui.theme.AppShapes
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import java.util.Locale

enum class CleanupToolTab {
    DUPLICATES,
    LARGE_FILES
}

@Composable
fun SearchScreen(
    allItems: List<MediaItem>,
    annotations: Map<Long, MediaAnnotation>,
    filterState: SearchFilterState,
    searchHits: List<SearchHit>,
    semanticSearchState: SemanticSearchState,
    batchIndexState: BatchAiIndexState,
    aiEngineMode: AiEngineMode,
    indexedCount: Int,
    duplicateGroups: List<DuplicateGroup>,
    isScanningDuplicates: Boolean,
    hasScannedDuplicates: Boolean,
    duplicateScanProgress: DuplicateScanProgress?,
    largeFiles: List<MediaItem>,
    permissionState: MediaPermissionState,
    onRequestPermission: () -> Unit,
    onFilterChange: (SearchFilterState) -> Unit,
    onTriggerSemanticSearch: (query: String) -> Unit,
    onClearSemanticSearch: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onStartBatchIndexRecent: () -> Unit,
    onTogglePauseBatchIndex: () -> Unit,
    onCancelBatchIndex: () -> Unit,
    onStartDuplicateScan: () -> Unit,
    onCancelDuplicateScan: () -> Unit,
    onOpenMedia: (items: List<MediaItem>, index: Int) -> Unit,
    onOpenVideoAtTimestamp: (item: MediaItem, positionMs: Long) -> Unit,
    onDeleteItems: (items: List<MediaItem>, permanent: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) {
        configuration.locales.get(0) ?: Locale.getDefault()
    }

    var showDateMenu by remember { mutableStateOf(false) }
    var activeCleanupTab by remember { mutableStateOf<CleanupToolTab?>(null) }

    val itemsById = remember(allItems) { allItems.associateBy { it.id } }
    val hasActiveFilter = filterState.mediaFilter != SearchMediaFilter.ALL ||
        filterState.dateFilter != SearchDateFilter.ANY ||
        filterState.favoritesOnly ||
        filterState.notedOnly ||
        filterState.aiIndexedOnly ||
        filterState.bucketId != null
    val hasActiveSearchOrFilter = filterState.query.isNotBlank() || hasActiveFilter

    val showSemanticSection = semanticSearchState.isSearching ||
        semanticSearchState.errorMessage != null ||
        semanticSearchState.results.isNotEmpty() ||
        (semanticSearchState.query.isNotBlank() && semanticSearchState.query == filterState.query.trim())

    val resolvedHits = remember(searchHits, itemsById) {
        searchHits.mapNotNull { hit ->
            itemsById[hit.mediaId]?.let { item -> hit to item }
        }
    }
    val matchedItemsList = remember(resolvedHits) { resolvedHits.map { it.second } }

    Column(modifier = modifier.fillMaxSize()) {
        SearchPillBar(
            query = filterState.query,
            isSemanticSearching = semanticSearchState.isSearching,
            hasSemanticResults = showSemanticSection,
            onQueryChange = { newQuery ->
                onFilterChange(filterState.copy(query = newQuery))
                if (newQuery.isBlank() && showSemanticSection) {
                    onClearSemanticSearch()
                }
            },
            onClearQuery = {
                onFilterChange(filterState.copy(query = ""))
                onClearSemanticSearch()
            },
            onTriggerAiFind = {
                focusManager.clearFocus()
                val trimmed = filterState.query.trim()
                if (trimmed.isNotEmpty()) {
                    onTriggerSemanticSearch(trimmed)
                }
            },
            onSearchAction = { focusManager.clearFocus() },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )

        if (permissionState != MediaPermissionState.DENIED) {
            SearchFilterStrip(
                filterState = filterState,
                hasActiveFilter = hasActiveFilter,
                showDateMenu = showDateMenu,
                onToggleDateMenu = { showDateMenu = it },
                onFilterChange = onFilterChange,
                onResetFilters = {
                    onFilterChange(SearchFilterState(query = filterState.query))
                }
            )
        }

        if (permissionState == MediaPermissionState.DENIED) {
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
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = 112.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (permissionState == MediaPermissionState.GRANTED_PARTIAL) {
                    item(key = "search_partial_permission") {
                        PermissionBannerCard(
                            permissionState = permissionState,
                            onRequestPermission = onRequestPermission
                        )
                    }
                }

                if (showSemanticSection) {
                    item(key = "ai_semantic_results_section") {
                        AiSemanticFindSection(
                            state = semanticSearchState,
                            itemsById = itemsById,
                            locale = locale,
                            onClear = onClearSemanticSearch,
                            onOpenAiSettings = onOpenAiSettings,
                            onOpenMedia = onOpenMedia
                        )
                    }
                }

                if (!hasActiveSearchOrFilter) {
                    item(key = "discovery_ai_index_card") {
                        AiLibraryIndexCard(
                            indexedCount = indexedCount,
                            totalMediaCount = allItems.size,
                            aiEngineMode = aiEngineMode,
                            batchIndexState = batchIndexState,
                            onStartBatchIndexRecent = onStartBatchIndexRecent,
                            onTogglePause = onTogglePauseBatchIndex,
                            onCancel = onCancelBatchIndex,
                            onOpenAiSettings = onOpenAiSettings
                        )
                    }

                    item(key = "discovery_cleanup_card") {
                        LocalCleanupHubCard(
                            duplicateGroupCount = duplicateGroups.size,
                            largeFiles = largeFiles,
                            onOpenDuplicates = {
                                activeCleanupTab = CleanupToolTab.DUPLICATES
                                if (!hasScannedDuplicates && !isScanningDuplicates) {
                                    onStartDuplicateScan()
                                }
                            },
                            onOpenLargeFiles = {
                                activeCleanupTab = CleanupToolTab.LARGE_FILES
                            }
                        )
                    }
                } else {
                    item(key = "local_results_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.search_results_count, resolvedHits.size),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (resolvedHits.isEmpty()) {
                        item(key = "local_results_empty") {
                            SearchEmptyCard(
                                query = filterState.query,
                                hasActiveFilter = hasActiveFilter,
                                onTriggerAiFind = {
                                    focusManager.clearFocus()
                                    val trimmed = filterState.query.trim()
                                    if (trimmed.isNotEmpty()) onTriggerSemanticSearch(trimmed)
                                },
                                onResetFilters = {
                                    onFilterChange(SearchFilterState(query = filterState.query))
                                }
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = resolvedHits,
                            key = { _, pair -> pair.second.id }
                        ) { index, (hit, item) ->
                            SearchHitCard(
                                item = item,
                                hit = hit,
                                annotation = annotations[item.id],
                                locale = locale,
                                onClick = { onOpenMedia(matchedItemsList, index) },
                                onJumpToBookmark = { positionMs ->
                                    onOpenVideoAtTimestamp(item, positionMs)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    activeCleanupTab?.let { initialTab ->
        CleanupFinderSheet(
            initialTab = initialTab,
            duplicateGroups = duplicateGroups,
            isScanningDuplicates = isScanningDuplicates,
            hasScannedDuplicates = hasScannedDuplicates,
            scanProgress = duplicateScanProgress,
            largeFiles = largeFiles,
            locale = locale,
            onDismiss = { activeCleanupTab = null },
            onStartDuplicateScan = onStartDuplicateScan,
            onCancelDuplicateScan = onCancelDuplicateScan,
            onOpenMedia = onOpenMedia,
            onDeleteItems = onDeleteItems
        )
    }
}

@Composable
private fun SearchPillBar(
    query: String,
    isSemanticSearching: Boolean,
    hasSemanticResults: Boolean,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onTriggerAiFind: () -> Unit,
    onSearchAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aiFindCd = stringResource(R.string.search_ai_find_cd)
    val aiActive = isSemanticSearching || hasSemanticResults
    val aiButtonBg by animateColorAsState(
        targetValue = when {
            aiActive -> MaterialTheme.colorScheme.primary
            query.isNotBlank() -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = AppMotion.fastSpec(),
        label = "AiFindBtnBg"
    )
    val aiButtonContent by animateColorAsState(
        targetValue = when {
            aiActive -> MaterialTheme.colorScheme.onPrimary
            query.isNotBlank() -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = AppMotion.fastSpec(),
        label = "AiFindBtnContent"
    )

    Surface(
        shape = AppShapes.Pill,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchAction() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (query.isNotEmpty()) {
                IconButton(
                    onClick = onClearQuery,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.search_clear_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Surface(
                shape = AppShapes.Pill,
                color = aiButtonBg,
                modifier = Modifier
                    .clip(AppShapes.Pill)
                    .semantics { contentDescription = aiFindCd }
                    .bounceClickable(onClick = onTriggerAiFind)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isSemanticSearching) {
                        LoadingIndicator(
                            modifier = Modifier.size(16.dp),
                            color = aiButtonContent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = aiButtonContent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.search_ai_find),
                        style = MaterialTheme.typography.labelLarge,
                        color = aiButtonContent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchFilterStrip(
    filterState: SearchFilterState,
    hasActiveFilter: Boolean,
    showDateMenu: Boolean,
    onToggleDateMenu: (Boolean) -> Unit,
    onFilterChange: (SearchFilterState) -> Unit,
    onResetFilters: () -> Unit
) {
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
        items(SearchMediaFilter.entries) { mediaFilter ->
            SearchChipPill(
                label = searchMediaFilterLabel(mediaFilter),
                icon = searchMediaFilterIcon(mediaFilter),
                selected = filterState.mediaFilter == mediaFilter,
                onClick = { onFilterChange(filterState.copy(mediaFilter = mediaFilter)) }
            )
        }

        item(key = "date_filter_chip") {
            Box {
                SearchChipPill(
                    label = searchDateFilterLabel(filterState.dateFilter),
                    icon = Icons.Rounded.CalendarToday,
                    selected = filterState.dateFilter != SearchDateFilter.ANY,
                    onClick = { onToggleDateMenu(true) }
                )
                DropdownMenu(
                    expanded = showDateMenu,
                    onDismissRequest = { onToggleDateMenu(false) },
                    shape = AppShapes.Medium
                ) {
                    SearchDateFilter.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(searchDateFilterLabel(option)) },
                            trailingIcon = {
                                if (option == filterState.dateFilter) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            onClick = {
                                onToggleDateMenu(false)
                                onFilterChange(filterState.copy(dateFilter = option))
                            }
                        )
                    }
                }
            }
        }

        item(key = "favorites_toggle_chip") {
            SearchChipPill(
                label = stringResource(R.string.filter_favorites),
                icon = Icons.Rounded.Favorite,
                selected = filterState.favoritesOnly,
                onClick = {
                    onFilterChange(filterState.copy(favoritesOnly = !filterState.favoritesOnly))
                }
            )
        }

        item(key = "noted_toggle_chip") {
            SearchChipPill(
                label = stringResource(R.string.filter_noted),
                icon = Icons.Rounded.EditNote,
                selected = filterState.notedOnly,
                onClick = {
                    onFilterChange(filterState.copy(notedOnly = !filterState.notedOnly))
                }
            )
        }

        item(key = "ai_indexed_toggle_chip") {
            SearchChipPill(
                label = stringResource(R.string.filter_ai_analyzed),
                icon = Icons.Rounded.AutoAwesome,
                selected = filterState.aiIndexedOnly,
                onClick = {
                    onFilterChange(filterState.copy(aiIndexedOnly = !filterState.aiIndexedOnly))
                }
            )
        }

        if (hasActiveFilter) {
            item(key = "reset_filters_chip") {
                SearchChipPill(
                    label = stringResource(R.string.search_reset_filters),
                    icon = Icons.Rounded.Close,
                    selected = false,
                    onClick = onResetFilters
                )
            }
        }
    }
}

@Composable
private fun SearchChipPill(
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = AppMotion.fastSpec(),
        label = "SearchChipBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = AppMotion.fastSpec(),
        label = "SearchChipContent"
    )

    Surface(
        shape = AppShapes.Pill,
        color = bgColor,
        modifier = Modifier
            .clip(AppShapes.Pill)
            .bounceClickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp)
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
private fun AiSemanticFindSection(
    state: SemanticSearchState,
    itemsById: Map<Long, MediaItem>,
    locale: Locale,
    onClear: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenMedia: (items: List<MediaItem>, index: Int) -> Unit
) {
    val rankedPairs = remember(state.results, itemsById) {
        state.results.mapNotNull { match ->
            itemsById[match.mediaId]?.let { item -> match to item }
        }
    }
    val rankedItems = remember(rankedPairs) { rankedPairs.map { it.second } }

    Surface(
        shape = AppShapes.Card,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.search_ai_results_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 18.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.btn_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            when {
                state.isSearching -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LoadingIndicator(modifier = Modifier.size(28.dp))
                        Text(
                            text = stringResource(R.string.search_ai_searching),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                state.errorMessage != null -> {
                    Surface(
                        shape = AppShapes.Medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = state.errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            FilledTonalButton(
                                onClick = onOpenAiSettings,
                                shape = AppShapes.Pill,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.search_ai_open_settings))
                            }
                        }
                    }
                }
                rankedPairs.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.search_ai_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rankedPairs.forEachIndexed { index, (match, item) ->
                            SemanticResultRow(
                                match = match,
                                item = item,
                                locale = locale,
                                onClick = { onOpenMedia(rankedItems, index) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SemanticResultRow(
    match: AiSemanticMatch,
    item: MediaItem,
    locale: Locale,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val refreshVersion = LocalMediaRefreshVersion.current
    val request = remember(item.uri, item.dateModifiedSec, refreshVersion) {
        val cacheKey = "${item.uri}_${item.dateModifiedSec}_$refreshVersion"
        ImageRequest.Builder(context)
            .data(item.uri)
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .crossfade(true)
            .build()
    }

    Surface(
        shape = AppShapes.Large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.Large)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(AppShapes.Medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                AsyncImage(
                    model = request,
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (item.isVideo) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(AppShapes.Pill)
                            .background(Color.Black.copy(alpha = 0.68f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = GalleryFormatters.formatDuration(item.durationMs),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                            color = Color.White
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = AppShapes.Pill,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.search_ai_score_format, match.relevanceScore),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = buildMediaSubtitle(item, locale),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (match.reason.isNotBlank()) {
                    Text(
                        text = match.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AiLibraryIndexCard(
    indexedCount: Int,
    totalMediaCount: Int,
    aiEngineMode: AiEngineMode,
    batchIndexState: BatchAiIndexState,
    onStartBatchIndexRecent: () -> Unit,
    onTogglePause: () -> Unit,
    onCancel: () -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val engineLabel = when (aiEngineMode) {
        AiEngineMode.LOCAL_GEMMA -> stringResource(R.string.search_ai_engine_local)
        AiEngineMode.CUSTOM_ENDPOINT -> stringResource(R.string.search_ai_engine_custom)
    }

    val progressFraction = if (batchIndexState.isRunning && batchIndexState.totalCount > 0) {
        (batchIndexState.processedCount.toFloat() / batchIndexState.totalCount.toFloat()).coerceIn(0f, 1f)
    } else if (totalMediaCount > 0) {
        (indexedCount.toFloat() / totalMediaCount.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        shape = AppShapes.Card,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.search_ai_index_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 18.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.search_ai_index_progress, indexedCount, totalMediaCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = AppShapes.Pill,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .clip(AppShapes.Pill)
                        .bounceClickable(onClick = onOpenAiSettings)
                ) {
                    Text(
                        text = engineLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        maxLines = 1
                    )
                }
            }

            Text(
                text = stringResource(R.string.search_ai_index_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LinearProgressIndicator(
                progress = { progressFraction },
                strokeCap = StrokeCap.Round,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(AppShapes.Pill)
            )

            AnimatedVisibility(
                visible = batchIndexState.isRunning,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = AppShapes.Medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (batchIndexState.isPaused) {
                                    stringResource(
                                        R.string.search_ai_index_paused,
                                        batchIndexState.processedCount,
                                        batchIndexState.totalCount
                                    )
                                } else {
                                    stringResource(
                                        R.string.search_ai_index_running,
                                        batchIndexState.processedCount,
                                        batchIndexState.totalCount
                                    )
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (batchIndexState.failedCount > 0) {
                                Text(
                                    text = stringResource(
                                        R.string.search_ai_index_failed_count,
                                        batchIndexState.failedCount
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        if (batchIndexState.currentFileName.isNotBlank()) {
                            Text(
                                text = batchIndexState.currentFileName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onTogglePause,
                                shape = AppShapes.Pill,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = if (batchIndexState.isPaused) {
                                        Icons.Rounded.PlayArrow
                                    } else {
                                        Icons.Rounded.Pause
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(
                                        if (batchIndexState.isPaused) R.string.action_resume else R.string.action_pause
                                    )
                                )
                            }

                            FilledTonalButton(
                                onClick = onCancel,
                                shape = AppShapes.Pill,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                ),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_cancel))
                            }
                        }
                    }
                }
            }

            if (batchIndexState.errorMessage != null) {
                Surface(
                    shape = AppShapes.Medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = batchIndexState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (!batchIndexState.isRunning) {
                Button(
                    onClick = onStartBatchIndexRecent,
                    enabled = totalMediaCount > 0,
                    shape = AppShapes.Pill,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.search_ai_index_recent_30),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalCleanupHubCard(
    duplicateGroupCount: Int,
    largeFiles: List<MediaItem>,
    onOpenDuplicates: () -> Unit,
    onOpenLargeFiles: () -> Unit
) {
    val totalLargeBytes = remember(largeFiles) { largeFiles.sumOf { it.sizeBytes } }

    Surface(
        shape = AppShapes.Card,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.search_cleanup_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 18.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = AppShapes.Pill,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = stringResource(R.string.search_cleanup_local_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CleanupEntryTile(
                    icon = Icons.Rounded.ContentCopy,
                    title = stringResource(R.string.search_cleanup_duplicates_title),
                    subtitle = if (duplicateGroupCount > 0) {
                        stringResource(R.string.search_cleanup_duplicates_subtitle) + " · $duplicateGroupCount"
                    } else {
                        stringResource(R.string.search_cleanup_duplicates_subtitle)
                    },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onOpenDuplicates,
                    modifier = Modifier.weight(1f)
                )

                CleanupEntryTile(
                    icon = Icons.Rounded.Storage,
                    title = stringResource(R.string.search_cleanup_large_title),
                    subtitle = if (largeFiles.isNotEmpty()) {
                        stringResource(
                            R.string.search_cleanup_large_subtitle,
                            largeFiles.size,
                            GalleryFormatters.formatFileSize(totalLargeBytes)
                        )
                    } else {
                        stringResource(R.string.search_cleanup_large_empty_subtitle)
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = onOpenLargeFiles,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CleanupEntryTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = AppShapes.Large,
        color = containerColor,
        modifier = modifier
            .clip(AppShapes.Large)
            .bounceClickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.82f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchHitCard(
    item: MediaItem,
    hit: SearchHit,
    annotation: MediaAnnotation?,
    locale: Locale,
    onClick: () -> Unit,
    onJumpToBookmark: (positionMs: Long) -> Unit
) {
    val context = LocalContext.current
    val refreshVersion = LocalMediaRefreshVersion.current
    val request = remember(item.uri, item.dateModifiedSec, refreshVersion) {
        val cacheKey = "${item.uri}_${item.dateModifiedSec}_$refreshVersion"
        ImageRequest.Builder(context)
            .data(item.uri)
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .crossfade(true)
            .build()
    }

    val badgeSources = remember(hit.matchSources) {
        buildList {
            var addedAi = false
            for (source in hit.matchSources) {
                if (source == SearchMatchSource.AI_SUMMARY || source == SearchMatchSource.AI_TAG) {
                    if (!addedAi) {
                        add(SearchMatchSource.AI_SUMMARY)
                        addedAi = true
                    }
                } else {
                    add(source)
                }
            }
        }
    }

    Surface(
        shape = AppShapes.Large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.Large)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(AppShapes.Medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                AsyncImage(
                    model = request,
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (item.isVideo) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(AppShapes.Pill)
                            .background(Color.Black.copy(alpha = 0.68f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = GalleryFormatters.formatDuration(item.durationMs),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                            color = Color.White
                        )
                    }
                } else if (item.isGif) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(AppShapes.Pill)
                            .background(Color.Black.copy(alpha = 0.68f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.media_badge_gif),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = Color.White
                        )
                    }
                }
                if (annotation?.isFavorite == true) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = stringResource(R.string.media_cd_favorite),
                        tint = Color(0xFFFF6B81),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .size(13.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = buildMediaSubtitle(item, locale),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (badgeSources.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        badgeSources.forEach { source ->
                            Surface(
                                shape = AppShapes.Pill,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = matchSourceLabel(source),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                val bookmark = hit.matchedBookmark
                if (bookmark != null) {
                    val timeLabel = GalleryFormatters.formatDuration(bookmark.positionMs)
                    val jumpCd = stringResource(R.string.search_jump_bookmark_cd, timeLabel)
                    val pillText = if (bookmark.note.isNotBlank()) {
                        "$timeLabel · ${bookmark.note}"
                    } else {
                        timeLabel
                    }
                    Surface(
                        shape = AppShapes.Pill,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .clip(AppShapes.Pill)
                            .semantics { contentDescription = jumpCd }
                            .bounceClickable(onClick = { onJumpToBookmark(bookmark.positionMs) })
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = pillText,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else if (!hit.snippet.isNullOrBlank()) {
                    Surface(
                        shape = AppShapes.Small,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = hit.snippet,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchEmptyCard(
    query: String,
    hasActiveFilter: Boolean,
    onTriggerAiFind: () -> Unit,
    onResetFilters: () -> Unit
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
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SearchOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = stringResource(R.string.search_no_results_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.search_no_results_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                if (query.isNotBlank()) {
                    Button(
                        onClick = onTriggerAiFind,
                        shape = AppShapes.Pill,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.search_ai_find))
                    }
                }
                if (hasActiveFilter) {
                    FilledTonalButton(
                        onClick = onResetFilters,
                        shape = AppShapes.Pill,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text(stringResource(R.string.search_reset_filters))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanupFinderSheet(
    initialTab: CleanupToolTab,
    duplicateGroups: List<DuplicateGroup>,
    isScanningDuplicates: Boolean,
    hasScannedDuplicates: Boolean,
    scanProgress: DuplicateScanProgress?,
    largeFiles: List<MediaItem>,
    locale: Locale,
    onDismiss: () -> Unit,
    onStartDuplicateScan: () -> Unit,
    onCancelDuplicateScan: () -> Unit,
    onOpenMedia: (items: List<MediaItem>, index: Int) -> Unit,
    onDeleteItems: (items: List<MediaItem>, permanent: Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val availableItemsById = remember(duplicateGroups, largeFiles) {
        HashMap<Long, MediaItem>().apply {
            for (group in duplicateGroups) {
                for (item in group.items) put(item.id, item)
            }
            for (item in largeFiles) put(item.id, item)
        }
    }

    LaunchedEffect(availableItemsById) {
        if (selectedIds.isNotEmpty()) {
            val pruned = selectedIds.filterTo(HashSet()) { it in availableItemsById }
            if (pruned.size != selectedIds.size) selectedIds = pruned
        }
    }

    val selectedItems = remember(selectedIds, availableItemsById) {
        selectedIds.mapNotNull { availableItemsById[it] }
    }
    val selectedTotalBytes = remember(selectedItems) { selectedItems.sumOf { it.sizeBytes } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.cleanup_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.btn_close)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.Pill)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CleanupTabButton(
                    label = stringResource(R.string.search_cleanup_duplicates_title),
                    selected = activeTab == CleanupToolTab.DUPLICATES,
                    onClick = {
                        activeTab = CleanupToolTab.DUPLICATES
                        selectedIds = emptySet()
                        if (!hasScannedDuplicates && !isScanningDuplicates) {
                            onStartDuplicateScan()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                CleanupTabButton(
                    label = stringResource(R.string.search_cleanup_large_title),
                    selected = activeTab == CleanupToolTab.LARGE_FILES,
                    onClick = {
                        activeTab = CleanupToolTab.LARGE_FILES
                        selectedIds = emptySet()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
            ) {
                when (activeTab) {
                    CleanupToolTab.DUPLICATES -> {
                        DuplicatesCleanupBody(
                            duplicateGroups = duplicateGroups,
                            isScanning = isScanningDuplicates,
                            scanProgress = scanProgress,
                            selectedIds = selectedIds,
                            locale = locale,
                            onStartScan = onStartDuplicateScan,
                            onCancelScan = onCancelDuplicateScan,
                            onSelectExtraCopies = {
                                val extras = LinkedHashSet<Long>()
                                for (group in duplicateGroups) {
                                    group.items.drop(1).forEach { extras.add(it.id) }
                                }
                                selectedIds = extras
                            },
                            onToggleSelect = { id ->
                                selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                            },
                            onOpenMedia = onOpenMedia
                        )
                    }
                    CleanupToolTab.LARGE_FILES -> {
                        LargeFilesCleanupBody(
                            largeFiles = largeFiles,
                            selectedIds = selectedIds,
                            locale = locale,
                            onToggleSelect = { id ->
                                selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                            },
                            onOpenMedia = onOpenMedia
                        )
                    }
                }
            }

            AnimatedVisibility(visible = selectedItems.isNotEmpty()) {
                Button(
                    onClick = { showDeleteConfirm = true },
                    shape = AppShapes.Pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            R.string.cleanup_reclaim_action,
                            selectedItems.size,
                            GalleryFormatters.formatFileSize(selectedTotalBytes)
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            if (selectedItems.isEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showDeleteConfirm && selectedItems.isNotEmpty()) {
        ConfirmDeleteDialog(
            itemCount = selectedItems.size,
            onDismiss = { showDeleteConfirm = false },
            onConfirm = { permanent ->
                showDeleteConfirm = false
                onDeleteItems(selectedItems, permanent)
                selectedIds = emptySet()
            }
        )
    }
}

@Composable
private fun CleanupTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = AppMotion.fastSpec(),
        label = "CleanupTabBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = AppMotion.fastSpec(),
        label = "CleanupTabText"
    )
    Box(
        modifier = modifier
            .clip(AppShapes.Pill)
            .background(bgColor)
            .bounceClickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DuplicatesCleanupBody(
    duplicateGroups: List<DuplicateGroup>,
    isScanning: Boolean,
    scanProgress: DuplicateScanProgress?,
    selectedIds: Set<Long>,
    locale: Locale,
    onStartScan: () -> Unit,
    onCancelScan: () -> Unit,
    onSelectExtraCopies: () -> Unit,
    onToggleSelect: (Long) -> Unit,
    onOpenMedia: (items: List<MediaItem>, index: Int) -> Unit
) {
    val context = LocalContext.current

    when {
        isScanning -> {
            val total = scanProgress?.totalCandidates ?: 0
            val scanned = scanProgress?.scannedCount ?: 0
            val fraction = if (total > 0) (scanned.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LoadingIndicator()
                Text(
                    text = stringResource(R.string.cleanup_scanning),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (total > 0) {
                    LinearProgressIndicator(
                        progress = { fraction },
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(AppShapes.Pill)
                    )
                    Text(
                        text = stringResource(R.string.cleanup_scanning_progress, scanned, total),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val fileName = scanProgress?.currentFileName.orEmpty()
                if (fileName.isNotBlank()) {
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(onClick = onCancelScan) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
        duplicateGroups.isEmpty() -> {
            Surface(
                shape = AppShapes.Large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.cleanup_no_duplicates_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.cleanup_no_duplicates_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = onStartScan,
                        shape = AppShapes.Pill
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.cleanup_scan_again))
                    }
                }
            }
        }
        else -> {
            val totalReclaimable = remember(duplicateGroups) {
                duplicateGroups.sumOf { it.reclaimableBytes }
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = AppShapes.Large,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(
                                R.string.cleanup_duplicates_summary,
                                duplicateGroups.size,
                                GalleryFormatters.formatFileSize(totalReclaimable)
                            ),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onSelectExtraCopies,
                            shape = AppShapes.Pill,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.cleanup_select_duplicates),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(duplicateGroups, key = { it.sha256 }) { group ->
                        Surface(
                            shape = AppShapes.Large,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.cleanup_group_header,
                                            group.items.size,
                                            GalleryFormatters.formatFileSize(group.fileSizeBytes)
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = group.sha256.take(10),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                group.items.forEachIndexed { idx, item ->
                                    val isSelected = item.id in selectedIds
                                    val refreshVersion = LocalMediaRefreshVersion.current
                                    val request = remember(item.uri, item.dateModifiedSec, refreshVersion) {
                                        val cacheKey = "${item.uri}_${item.dateModifiedSec}_$refreshVersion"
                                        ImageRequest.Builder(context)
                                            .data(item.uri)
                                            .memoryCacheKey(cacheKey)
                                            .diskCacheKey(cacheKey)
                                            .crossfade(true)
                                            .build()
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(AppShapes.Medium)
                                            .clickable { onToggleSelect(item.id) }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { onToggleSelect(item.id) }
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(AppShapes.Small)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                                .clickable { onOpenMedia(group.items, idx) }
                                        ) {
                                            AsyncImage(
                                                model = request,
                                                contentDescription = item.displayName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildMediaSubtitle(item, locale),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (idx == 0 && !isSelected) {
                                            Surface(
                                                shape = AppShapes.Pill,
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.cleanup_keep_badge),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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
        }
    }
}

@Composable
private fun LargeFilesCleanupBody(
    largeFiles: List<MediaItem>,
    selectedIds: Set<Long>,
    locale: Locale,
    onToggleSelect: (Long) -> Unit,
    onOpenMedia: (items: List<MediaItem>, index: Int) -> Unit
) {
    val context = LocalContext.current

    if (largeFiles.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.cleanup_large_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        itemsIndexed(largeFiles, key = { _, item -> item.id }) { index, item ->
            val isSelected = item.id in selectedIds
            val refreshVersion = LocalMediaRefreshVersion.current
            val request = remember(item.uri, item.dateModifiedSec, refreshVersion) {
                val cacheKey = "${item.uri}_${item.dateModifiedSec}_$refreshVersion"
                ImageRequest.Builder(context)
                    .data(item.uri)
                    .memoryCacheKey(cacheKey)
                    .diskCacheKey(cacheKey)
                    .crossfade(true)
                    .build()
            }
            Surface(
                shape = AppShapes.Large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.Large)
                    .clickable { onToggleSelect(item.id) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelect(item.id) }
                    )
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(AppShapes.Small)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable { onOpenMedia(largeFiles, index) }
                    ) {
                        AsyncImage(
                            model = request,
                            contentDescription = item.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.displayName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildMediaSubtitle(item, locale),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = AppShapes.Pill,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = GalleryFormatters.formatFileSize(item.sizeBytes),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun buildMediaSubtitle(item: MediaItem, locale: Locale): String {
    val date = if (item.effectiveTimestampMs > 0L) {
        GalleryFormatters.formatDateHeader(item.effectiveTimestampMs, locale)
    } else {
        ""
    }
    return listOf(item.bucketName, date).filter { it.isNotBlank() }.joinToString(" · ")
}

@Composable
private fun searchMediaFilterLabel(filter: SearchMediaFilter): String = when (filter) {
    SearchMediaFilter.ALL -> stringResource(R.string.filter_all)
    SearchMediaFilter.PHOTOS -> stringResource(R.string.filter_photos)
    SearchMediaFilter.VIDEOS -> stringResource(R.string.filter_videos)
    SearchMediaFilter.GIFS -> stringResource(R.string.filter_gifs)
}

private fun searchMediaFilterIcon(filter: SearchMediaFilter): ImageVector? = when (filter) {
    SearchMediaFilter.ALL -> null
    SearchMediaFilter.PHOTOS -> Icons.Rounded.Image
    SearchMediaFilter.VIDEOS -> Icons.Rounded.Videocam
    SearchMediaFilter.GIFS -> null
}

@Composable
private fun searchDateFilterLabel(filter: SearchDateFilter): String = when (filter) {
    SearchDateFilter.ANY -> stringResource(R.string.search_date_any)
    SearchDateFilter.TODAY -> stringResource(R.string.search_date_today)
    SearchDateFilter.THIS_WEEK -> stringResource(R.string.search_date_week)
    SearchDateFilter.THIS_MONTH -> stringResource(R.string.search_date_month)
    SearchDateFilter.THIS_YEAR -> stringResource(R.string.search_date_year)
}

@Composable
private fun matchSourceLabel(source: SearchMatchSource): String = when (source) {
    SearchMatchSource.FILENAME -> stringResource(R.string.search_match_filename)
    SearchMatchSource.FOLDER -> stringResource(R.string.search_match_folder)
    SearchMatchSource.USER_NOTE -> stringResource(R.string.search_match_note)
    SearchMatchSource.CUSTOM_TAG -> stringResource(R.string.search_match_tag)
    SearchMatchSource.VIDEO_BOOKMARK -> stringResource(R.string.search_match_bookmark)
    SearchMatchSource.AI_SUMMARY, SearchMatchSource.AI_TAG -> stringResource(R.string.search_match_ai)
    SearchMatchSource.AI_OCR -> stringResource(R.string.search_match_ocr)
    SearchMatchSource.DATE -> stringResource(R.string.search_match_date)
}
