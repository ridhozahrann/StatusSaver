package com.statussaver.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.statussaver.app.R
import com.statussaver.app.data.GridColumnOption
import com.statussaver.app.data.StatusItem
import com.statussaver.app.data.WhatsAppSource
import com.statussaver.app.utils.StorageHelper

enum class PreviewCollection {
    PHOTOS,
    VIDEOS,
    SAVED
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusGridScreen(
    uiState: StatusUiState,
    snackbarHostState: SnackbarHostState,
    onSelectDestination: (MainDestination) -> Unit,
    onSelectSource: (WhatsAppSource) -> Unit,
    onSelectTab: (StatusTab) -> Unit,
    onSelectSavedFilter: (SavedFilter) -> Unit,
    onSelectSavedSort: (SavedSort) -> Unit,
    onSelectGridColumns: (GridColumnOption) -> Unit,
    onSetMuteVideoByDefault: (Boolean) -> Unit,
    onRequestPermission: (WhatsAppSource) -> Unit,
    onRefresh: (Boolean) -> Unit,
    onQuickSave: (StatusItem) -> Unit,
    onToggleSelect: (Uri) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onSaveSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onRequestVideoDuration: (Uri) -> Unit,
    onLaunchDirectChat: (String, String, String, String, WhatsAppSource) -> Unit,
    onRemoveDirectChatHistory: (String) -> Unit,
    onClearDirectChatHistory: () -> Unit,
    onShowMessage: (Int) -> Unit,
    onOpenPreview: (PreviewCollection, Int) -> Unit
) {
    val isSelectionMode = uiState.selectedUris.isNotEmpty()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    BackHandler(enabled = isSelectionMode) {
        onClearSelection()
    }
    BackHandler(
        enabled = !isSelectionMode && uiState.selectedDestination != MainDestination.STATUS
    ) {
        onSelectDestination(MainDestination.STATUS)
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.delete_dialog_title)) },
            text = {
                Text(stringResource(R.string.delete_dialog_message, uiState.selectedUris.size))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteSelected()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (isSelectionMode) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        actionIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    navigationIcon = {
                        IconButton(onClick = onClearSelection) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close_selection)
                            )
                        }
                    },
                    title = {
                        Text(
                            text = stringResource(R.string.selected_count, uiState.selectedUris.size),
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = onSelectAll,
                            enabled = !uiState.isBatchProcessing
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SelectAll,
                                contentDescription = stringResource(R.string.action_select_all)
                            )
                        }
                        if (uiState.isBatchProcessing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp)
                                    .size(20.dp)
                            )
                        } else if (uiState.selectedDestination == MainDestination.SAVED) {
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.action_delete_selected)
                                )
                            }
                        } else {
                            IconButton(onClick = onSaveSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = stringResource(R.string.action_save_selected)
                                )
                            }
                        }
                    }
                )
            } else {
                val topBarTitleRes = when (uiState.selectedDestination) {
                    MainDestination.STATUS -> R.string.app_name
                    MainDestination.SAVED -> R.string.nav_saved
                    MainDestination.TOOLS -> R.string.nav_tools
                    MainDestination.SETTINGS -> R.string.nav_settings
                }
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = stringResource(topBarTitleRes),
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    actions = {
                        if (uiState.selectedDestination == MainDestination.STATUS) {
                            IconButton(onClick = { onRequestPermission(uiState.selectedSource) }) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = stringResource(R.string.action_choose_folder)
                                )
                            }
                        }
                        if (uiState.selectedDestination == MainDestination.STATUS ||
                            uiState.selectedDestination == MainDestination.SAVED
                        ) {
                            IconButton(onClick = { onRefresh(true) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.action_refresh)
                                )
                            }
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (!isSelectionMode) {
                NavigationBar {
                    MainDestination.entries.forEach { destination ->
                        val selected = uiState.selectedDestination == destination
                        val icon = when (destination) {
                            MainDestination.STATUS -> Icons.Rounded.PhotoLibrary
                            MainDestination.SAVED -> Icons.Rounded.Bookmarks
                            MainDestination.TOOLS -> Icons.AutoMirrored.Rounded.Chat
                            MainDestination.SETTINGS -> Icons.Rounded.Settings
                        }
                        val label = stringResource(destination.labelRes)
                        NavigationBarItem(
                            selected = selected,
                            onClick = { onSelectDestination(destination) },
                            icon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label
                                )
                            },
                            label = {
                                Text(
                                    text = label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (uiState.selectedDestination) {
                MainDestination.STATUS -> {
                    StatusDestinationContent(
                        uiState = uiState,
                        isSelectionMode = isSelectionMode,
                        onSelectSource = onSelectSource,
                        onSelectTab = onSelectTab,
                        onRequestPermission = onRequestPermission,
                        onRefresh = onRefresh,
                        onQuickSave = onQuickSave,
                        onToggleSelect = onToggleSelect,
                        onRequestVideoDuration = onRequestVideoDuration,
                        onOpenPreview = onOpenPreview
                    )
                }

                MainDestination.SAVED -> {
                    SavedDestinationContent(
                        uiState = uiState,
                        isSelectionMode = isSelectionMode,
                        onSelectSavedFilter = onSelectSavedFilter,
                        onSelectSavedSort = onSelectSavedSort,
                        onRefresh = onRefresh,
                        onToggleSelect = onToggleSelect,
                        onRequestVideoDuration = onRequestVideoDuration,
                        onOpenPreview = { index ->
                            onOpenPreview(PreviewCollection.SAVED, index)
                        }
                    )
                }

                MainDestination.TOOLS -> {
                    ToolsScreen(
                        history = uiState.directChatHistory,
                        onLaunchDirectChat = onLaunchDirectChat,
                        onRemoveHistory = onRemoveDirectChatHistory,
                        onClearHistory = onClearDirectChatHistory,
                        onShowMessage = onShowMessage
                    )
                }

                MainDestination.SETTINGS -> {
                    SettingsScreen(
                        gridColumns = uiState.gridColumns,
                        muteVideoByDefault = uiState.muteVideoByDefault,
                        whatsappHasPermission = uiState.whatsappHasPermission,
                        whatsappBusinessHasPermission = uiState.whatsappBusinessHasPermission,
                        onSelectGridColumns = onSelectGridColumns,
                        onSetMuteVideoByDefault = onSetMuteVideoByDefault,
                        onRequestPermission = onRequestPermission
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatusDestinationContent(
    uiState: StatusUiState,
    isSelectionMode: Boolean,
    onSelectSource: (WhatsAppSource) -> Unit,
    onSelectTab: (StatusTab) -> Unit,
    onRequestPermission: (WhatsAppSource) -> Unit,
    onRefresh: (Boolean) -> Unit,
    onQuickSave: (StatusItem) -> Unit,
    onToggleSelect: (Uri) -> Unit,
    onRequestVideoDuration: (Uri) -> Unit,
    onOpenPreview: (PreviewCollection, Int) -> Unit
) {
    val tabs = StatusTab.entries
    val pagerState = rememberPagerState(
        initialPage = uiState.selectedTab.ordinal,
        pageCount = { tabs.size }
    )

    LaunchedEffect(pagerState.settledPage, pagerState.isScrollInProgress) {
        if (!pagerState.isScrollInProgress) {
            val pageTab = tabs[pagerState.settledPage]
            if (uiState.selectedTab != pageTab) {
                onSelectTab(pageTab)
            }
        }
    }

    LaunchedEffect(uiState.selectedTab) {
        if (pagerState.currentPage != uiState.selectedTab.ordinal) {
            pagerState.animateScrollToPage(uiState.selectedTab.ordinal)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SourceSegmentedSelector(
            selectedSource = uiState.selectedSource,
            onSelectSource = onSelectSource,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )

        PrimaryTabRow(
            selectedTabIndex = pagerState.currentPage,
            indicator = {
                TabRowDefaults.PrimaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(
                        selectedTabIndex = pagerState.currentPage,
                        matchContentSize = false
                    ),
                    width = 60.dp,
                    height = 3.5.dp,
                    shape = RoundedCornerShape(50)
                )
            }
        ) {
            tabs.forEachIndexed { index, tab ->
                val count = when (tab) {
                    StatusTab.PHOTOS -> uiState.photos.size
                    StatusTab.VIDEOS -> uiState.videos.size
                }
                val selected = pagerState.currentPage == index
                Tab(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = stringResource(tab.labelRes),
                                maxLines = 1,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Badge(
                                containerColor = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            ) {
                                Text(text = count.toString())
                            }
                        }
                    }
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val pageTab = tabs[page]
            if (!uiState.hasPermission) {
                val sourceLabel = stringResource(uiState.selectedSource.labelRes)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    PermissionInstructionCard(
                        source = uiState.selectedSource,
                        onRequestPermission = { onRequestPermission(uiState.selectedSource) }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.permission_tip, sourceLabel),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                val items = when (pageTab) {
                    StatusTab.PHOTOS -> uiState.photos
                    StatusTab.VIDEOS -> uiState.videos
                }
                val previewCollection = when (pageTab) {
                    StatusTab.PHOTOS -> PreviewCollection.PHOTOS
                    StatusTab.VIDEOS -> PreviewCollection.VIDEOS
                }

                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = { onRefresh(true) },
                    modifier = Modifier.fillMaxSize()
                ) {
                    when {
                        uiState.isLoading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }

                        items.isEmpty() -> {
                            EmptyStatusView(
                                source = uiState.selectedSource,
                                isSavedView = false,
                                tab = pageTab,
                                errorMessageRes = uiState.errorMessageRes,
                                onRefresh = { onRefresh(true) }
                            )
                        }

                        else -> {
                            MediaItemsGrid(
                                items = items,
                                keyPrefix = pageTab.name,
                                gridColumns = uiState.gridColumns,
                                videoDurations = uiState.videoDurations,
                                savingUris = uiState.savingUris,
                                selectedUris = uiState.selectedUris,
                                isSelectionMode = isSelectionMode,
                                showQuickSave = !isSelectionMode,
                                onRequestVideoDuration = onRequestVideoDuration,
                                onToggleSelect = onToggleSelect,
                                onQuickSave = onQuickSave,
                                onOpenItem = { index -> onOpenPreview(previewCollection, index) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavedDestinationContent(
    uiState: StatusUiState,
    isSelectionMode: Boolean,
    onSelectSavedFilter: (SavedFilter) -> Unit,
    onSelectSavedSort: (SavedSort) -> Unit,
    onRefresh: (Boolean) -> Unit,
    onToggleSelect: (Uri) -> Unit,
    onRequestVideoDuration: (Uri) -> Unit,
    onOpenPreview: (Int) -> Unit
) {
    val totalCount = uiState.savedItems.size
    val photoCount = remember(uiState.savedItems) { uiState.savedItems.count { !it.isVideo } }
    val videoCount = totalCount - photoCount
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 6.dp)
            ) {
                SavedFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        SavedFilter.ALL -> totalCount
                        SavedFilter.PHOTOS -> photoCount
                        SavedFilter.VIDEOS -> videoCount
                    }
                    FilterChip(
                        selected = uiState.savedFilter == filter,
                        onClick = { onSelectSavedFilter(filter) },
                        label = {
                            Text(
                                text = "${stringResource(filter.labelRes)} ($count)",
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            Box(modifier = Modifier.padding(end = 12.dp)) {
                AssistChip(
                    onClick = { sortMenuExpanded = true },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = stringResource(R.string.sort_label),
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(uiState.savedSort.labelRes),
                            maxLines = 1
                        )
                    },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    SavedSort.entries.forEach { sortOption ->
                        DropdownMenuItem(
                            text = { Text(stringResource(sortOption.labelRes)) },
                            trailingIcon = if (uiState.savedSort == sortOption) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            onClick = {
                                sortMenuExpanded = false
                                onSelectSavedSort(sortOption)
                            }
                        )
                    }
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { onRefresh(true) },
            modifier = Modifier.fillMaxSize()
        ) {
            when {
                uiState.savedItems.isEmpty() -> {
                    EmptyStatusView(
                        source = uiState.selectedSource,
                        isSavedView = true,
                        tab = null,
                        errorMessageRes = null,
                        onRefresh = { onRefresh(true) }
                    )
                }

                uiState.filteredSavedItems.isEmpty() -> {
                    EmptyFilteredSavedView(
                        onResetFilter = { onSelectSavedFilter(SavedFilter.ALL) }
                    )
                }

                else -> {
                    MediaItemsGrid(
                        items = uiState.filteredSavedItems,
                        keyPrefix = "SAVED",
                        gridColumns = uiState.gridColumns,
                        videoDurations = uiState.videoDurations,
                        savingUris = uiState.savingUris,
                        selectedUris = uiState.selectedUris,
                        isSelectionMode = isSelectionMode,
                        showQuickSave = false,
                        onRequestVideoDuration = onRequestVideoDuration,
                        onToggleSelect = onToggleSelect,
                        onQuickSave = {},
                        onOpenItem = onOpenPreview
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaItemsGrid(
    items: List<StatusItem>,
    keyPrefix: String,
    gridColumns: GridColumnOption,
    videoDurations: Map<Uri, Long>,
    savingUris: Set<Uri>,
    selectedUris: Set<Uri>,
    isSelectionMode: Boolean,
    showQuickSave: Boolean,
    onRequestVideoDuration: (Uri) -> Unit,
    onToggleSelect: (Uri) -> Unit,
    onQuickSave: (StatusItem) -> Unit,
    onOpenItem: (Int) -> Unit
) {
    val isCompact = gridColumns == GridColumnOption.FOUR
    LazyVerticalGrid(
        columns = gridCellsFor(gridColumns),
        contentPadding = PaddingValues(if (isCompact) 8.dp else 12.dp),
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(
            items = items,
            key = { _, item -> "$keyPrefix:${item.uri}" }
        ) { index, item ->
            val durationMs = videoDurations[item.uri] ?: item.durationMs
            if (item.isVideo && durationMs == null) {
                LaunchedEffect(item.uri) {
                    onRequestVideoDuration(item.uri)
                }
            }
            val isSelected = item.uri in selectedUris
            StatusGridCard(
                item = item,
                durationMs = durationMs,
                isCompact = isCompact,
                isSaving = item.uri in savingUris,
                isSelectionMode = isSelectionMode,
                isSelected = isSelected,
                showQuickSave = showQuickSave,
                onClick = {
                    if (isSelectionMode) {
                        onToggleSelect(item.uri)
                    } else {
                        onOpenItem(index)
                    }
                },
                onLongClick = { onToggleSelect(item.uri) },
                onQuickSave = { onQuickSave(item) }
            )
        }
    }
}

private fun gridCellsFor(option: GridColumnOption): GridCells {
    return option.fixedCount?.let { GridCells.Fixed(it) } ?: GridCells.Adaptive(minSize = 115.dp)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StatusGridCard(
    item: StatusItem,
    durationMs: Long?,
    isCompact: Boolean,
    isSaving: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    showQuickSave: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onQuickSave: () -> Unit
) {
    val context = LocalContext.current
    val imageRequest = remember(item.uri) {
        ImageRequest.Builder(context)
            .data(item.uri)
            .size(360, 460)
            .crossfade(true)
            .build()
    }

    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.78f)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = imageRequest,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.62f)
                            )
                        )
                    )
            )

            if (item.isVideo) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.52f),
                    modifier = Modifier
                        .size(if (isCompact) 30.dp else 40.dp)
                        .align(Alignment.Center)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.action_play_video),
                        tint = Color.White,
                        modifier = Modifier.padding(if (isCompact) 5.dp else 8.dp)
                    )
                }

                if (durationMs != null && durationMs > 0L) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(if (isCompact) Alignment.TopStart else Alignment.BottomStart)
                            .padding(if (isCompact) 4.dp else 8.dp)
                    ) {
                        Text(
                            text = StorageHelper.formatDuration(durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(
                                horizontal = if (isCompact) 5.dp else 6.dp,
                                vertical = 2.dp
                            )
                        )
                    }
                }
            }

            if (showQuickSave) {
                FilledTonalIconButton(
                    onClick = onQuickSave,
                    enabled = !isSaving,
                    colors = if (item.isSaved) {
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(if (isCompact) 4.dp else 8.dp)
                        .size(if (isCompact) 28.dp else 36.dp)
                ) {
                    when {
                        isSaving -> {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(if (isCompact) 13.dp else 16.dp)
                            )
                        }
                        item.isSaved -> {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.action_saved),
                                modifier = Modifier.size(if (isCompact) 15.dp else 18.dp)
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = stringResource(R.string.action_quick_save),
                                modifier = Modifier.size(if (isCompact) 15.dp else 18.dp)
                            )
                        }
                    }
                }
            }

            if (isSelectionMode) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    } else {
                        Color.Transparent
                    },
                    border = if (isSelected) {
                        BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary)
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxSize()
                ) {}

                Surface(
                    shape = CircleShape,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Black.copy(alpha = 0.45f)
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(if (isCompact) 5.dp else 8.dp)
                        .size(if (isCompact) 22.dp else 26.dp)
                ) {
                    Icon(
                        imageVector = if (isSelected) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.RadioButtonUnchecked
                        },
                        contentDescription = null,
                        tint = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            Color.White
                        },
                        modifier = Modifier.padding(2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyFilteredSavedView(
    onResetFilter: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(72.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.FilterListOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.empty_filtered_saved),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        FilledTonalButton(onClick = onResetFilter) {
            Text(stringResource(R.string.action_reset_filter))
        }
    }
}

@Composable
private fun EmptyStatusView(
    source: WhatsAppSource,
    isSavedView: Boolean,
    tab: StatusTab?,
    errorMessageRes: Int?,
    onRefresh: () -> Unit
) {
    val titleRes = errorMessageRes ?: when {
        isSavedView -> R.string.empty_saved
        tab == StatusTab.VIDEOS -> R.string.empty_videos
        else -> R.string.empty_photos
    }
    val hintText = if (isSavedView) {
        stringResource(R.string.empty_saved_hint)
    } else {
        stringResource(R.string.empty_status_hint, stringResource(source.labelRes))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(72.dp)
        ) {
            Icon(
                imageVector = when {
                    isSavedView -> Icons.Rounded.Bookmarks
                    tab == StatusTab.VIDEOS -> Icons.Rounded.VideoLibrary
                    else -> Icons.Rounded.Image
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = hintText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        FilledTonalButton(onClick = onRefresh) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_refresh))
        }
    }
}
