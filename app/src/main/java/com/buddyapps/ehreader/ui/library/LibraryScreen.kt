package com.buddyapps.ehreader.ui.library

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.DownloadStatus
import com.buddyapps.ehreader.domain.model.EhCategory
import com.buddyapps.ehreader.domain.model.GallerySummary
import com.buddyapps.ehreader.ui.common.EmptyState
import com.buddyapps.ehreader.ui.common.GalleryCard
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.ui.common.GalleryTile
import com.buddyapps.ehreader.ui.common.displayLabel

private enum class LibrarySort { ADDED, NAME, PAGES, RATING, TAGS, LANGUAGE }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
    onOpenGallery: (Long, String, SourceSite) -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onPopular: () -> Unit,
    onOpenOffline: (Long, String, String, Int, SourceSite) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // One-shot error messages from LibraryViewModel, shown as a snackbar —
    // the same pattern GalleryDetailScreen uses for its viewModel.messages.
    val snackbarHostState = remember { SnackbarHostState() }
    androidx.compose.runtime.LaunchedEffect(viewModel, context) {
        viewModel.messages.collect { messageRes -> snackbarHostState.showSnackbar(context.getString(messageRes)) }
    }
    var pendingCbzGid by remember { mutableStateOf<Long?>(null) }
    val cbzPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val gid = pendingCbzGid
        pendingCbzGid = null
        if (uri != null && gid != null) viewModel.exportCbzTo(gid, uri)
    }
    androidx.compose.runtime.LaunchedEffect(viewModel) {
        viewModel.cbzExportRequests.collect { request ->
            pendingCbzGid = request.gid
            cbzPicker.launch(request.fileName)
        }
    }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val libraryPrefs = remember(context) { context.getSharedPreferences("library_view", android.content.Context.MODE_PRIVATE) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var gridMode by rememberSaveable { mutableStateOf(libraryPrefs.getBoolean("grid", false)) }
    var columns by rememberSaveable { mutableIntStateOf(libraryPrefs.getInt("columns", 3).coerceIn(2, 4)) }
    var columnsMenu by remember { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf(LibrarySort.ADDED) }
    var sortMenu by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var language by rememberSaveable { mutableStateOf<String?>(null) }
    var languageMenu by remember { mutableStateOf(false) }
    var categoryFilter by rememberSaveable { mutableStateOf<EhCategory?>(null) }
    var categoryMenu by remember { mutableStateOf(false) }
    var unreadOnly by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(setOf<Long>()) }
    var pendingDelete by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(gridMode, columns) {
        libraryPrefs.edit().putBoolean("grid", gridMode).putInt("columns", columns).apply()
    }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    val activeFilterCount = listOf(language != null, categoryFilter != null, unreadOnly).count { it }

    fun shareSelection() {
        val links = when (selectedTab) {
            0 -> ui.favorites.map { it.gallery }.filter { it.gid in selected }.map { "${it.title}\nhttps://${it.sourceSite.host}/g/${it.gid}/${it.token}/" }
            1 -> ui.history.map { it.gallery }.filter { it.gid in selected }.map { "${it.title}\nhttps://${it.sourceSite.host}/g/${it.gid}/${it.token}/" }
            else -> ui.downloads.filter { it.gid in selected }.map { "${it.title}\nhttps://${it.sourceSite.host}/g/${it.gid}/${it.token}/" }
        }
        if (links.isEmpty()) return
        val text = links.joinToString("\n")
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }, context.getString(R.string.library_share_title)))
    }

    fun sortRows(rows: List<GallerySummary>): List<GallerySummary> {
        val filtered = rows.filter { row ->
            (query.isBlank() || row.title.contains(query, true) || row.tagsPreview.any { it.contains(query, true) }) &&
                (language == null || row.language.contains(language!!, true)) &&
                (categoryFilter == null || row.category == categoryFilter)
        }
        return when (sort) {
            LibrarySort.ADDED -> filtered
            LibrarySort.NAME -> filtered.sortedBy { it.title.lowercase() }
            LibrarySort.PAGES -> filtered.sortedByDescending { it.pageCount }
            LibrarySort.RATING -> filtered.sortedByDescending { it.rating }
            LibrarySort.TAGS -> filtered.sortedBy { it.tagsPreview.joinToString().lowercase() }
            LibrarySort.LANGUAGE -> filtered.sortedBy { it.language.lowercase() }
        }
    }

    val progressByGid = ui.history.associate { it.gallery.gid to it.lastReadPage }
    val filteredDownloads = ui.downloads.filter { item ->
        (query.isBlank() || item.title.contains(query, ignoreCase = true)) &&
            (categoryFilter == null || item.category == categoryFilter) &&
            (!unreadOnly || (progressByGid[item.gid] ?: 1) <= 1)
    }.sortedWith(when (sort) {
        LibrarySort.NAME -> compareBy { it.title.lowercase() }
        LibrarySort.PAGES -> compareByDescending { it.pageCount }
        LibrarySort.RATING, LibrarySort.TAGS, LibrarySort.LANGUAGE -> compareByDescending { it.updatedAt }
        LibrarySort.ADDED -> compareByDescending { it.updatedAt }
    })

    val allCurrentIds = when (selectedTab) {
        0 -> sortRows(ui.favorites.filter { !unreadOnly || it.lastReadPage <= 1 }.map { it.gallery }).map { it.gid }
        1 -> sortRows(ui.history.filter { !unreadOnly || it.lastReadPage <= 1 }.map { it.gallery }).map { it.gid }
        else -> filteredDownloads.map { it.gid }
    }.toSet()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            androidx.compose.material3.TopAppBar(
                title = { Text(if (selected.isEmpty()) stringResource(R.string.tab_library) else stringResource(R.string.library_selected_count, selected.size)) },
                actions = {
                    if (selected.isNotEmpty()) {
                        TextButton(onClick = { selected = allCurrentIds }) { Text(stringResource(R.string.library_select_all)) }
                        IconButton(onClick = ::shareSelection, modifier = Modifier.heightIn(min = 48.dp)) { Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.library_share_title)) }
                        IconButton(onClick = { pendingDelete = true }, modifier = Modifier.heightIn(min = 48.dp)) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.cd_delete_download)) }
                        IconButton(onClick = { selected = emptySet() }, modifier = Modifier.heightIn(min = 48.dp)) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.library_clear_selection)) }
                    } else {
                        IconButton(onClick = onSettings, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.cd_settings))
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                listOf(R.string.library_tab_favorites, R.string.library_tab_history, R.string.library_tab_downloads).forEachIndexed { i, label ->
                    Tab(selected = selectedTab == i, onClick = { selectedTab = i; selected = emptySet() }, text = { Text(stringResource(label)) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.library_filter_hint)) }
                )
                Box {
                    IconButton(onClick = { sortMenu = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(sort.label()))
                    }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        LibrarySort.entries.forEach { value -> DropdownMenuItem(text = { Text(stringResource(value.label())) }, onClick = { sort = value; sortMenu = false }) }
                    }
                }
                IconButton(onClick = { gridMode = !gridMode }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(if (gridMode) Icons.AutoMirrored.Filled.List else Icons.Filled.GridView, contentDescription = stringResource(if (gridMode) R.string.library_view_list else R.string.library_view_grid))
                }
                androidx.compose.material3.BadgedBox(
                    badge = {
                        if (activeFilterCount > 0) androidx.compose.material3.Badge { Text(activeFilterCount.toString()) }
                    }
                ) {
                    IconButton(onClick = { filtersOpen = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.FilterList, contentDescription = stringResource(R.string.library_filters))
                    }
                }
                if (gridMode) Box {
                    IconButton(onClick = { columnsMenu = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(columns.toString(), style = MaterialTheme.typography.labelLarge)
                    }
                    DropdownMenu(expanded = columnsMenu, onDismissRequest = { columnsMenu = false }) {
                        (2..4).forEach { value -> DropdownMenuItem(text = { Text(stringResource(R.string.library_columns, value)) }, onClick = { columns = value; columnsMenu = false }) }
                    }
                }
            }
            if (activeFilterCount > 0) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (language != null) com.buddyapps.ehreader.ui.common.AccentFilterChip(true, { language = null }, language.orEmpty())
                    if (categoryFilter != null) com.buddyapps.ehreader.ui.common.AccentFilterChip(true, { categoryFilter = null }, categoryFilter!!.displayLabel())
                    if (unreadOnly) com.buddyapps.ehreader.ui.common.AccentFilterChip(true, { unreadOnly = false }, stringResource(R.string.library_filter_unread_only))
                }
            }

            when (selectedTab) {
                0 -> {
                    var accountMode by rememberSaveable { mutableStateOf(false) }
                    var folder by rememberSaveable { mutableIntStateOf(0) }
                    val loggedIn by viewModel.loggedIn.collectAsStateWithLifecycle()
                    val accountFavorites by viewModel.accountFavorites.collectAsStateWithLifecycle()
                    val folders by viewModel.favoriteFolders.collectAsStateWithLifecycle()
                    val accountLoading by viewModel.accountLoading.collectAsStateWithLifecycle()
                    val accountLoadingMore by viewModel.accountLoadingMore.collectAsStateWithLifecycle()
                    val accountEndReached by viewModel.accountEndReached.collectAsStateWithLifecycle()
                    val accountLoadMoreError by viewModel.accountLoadMoreError.collectAsStateWithLifecycle()
                    androidx.compose.runtime.LaunchedEffect(accountMode, folder, loggedIn) {
                        if (accountMode && loggedIn) viewModel.loadAccountFavorites(folder)
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !accountMode, onClick = { accountMode = false }, label = { Text(stringResource(R.string.library_favorites_local)) })
                        FilterChip(selected = accountMode, onClick = { accountMode = true }, label = { Text(stringResource(R.string.library_favorites_account)) })
                        if (accountMode && loggedIn) {
                            TextButton(onClick = { viewModel.loadAccountFavorites(folder) }) { Text(stringResource(R.string.library_favorites_sync)) }
                        }
                    }
                    if (accountMode && loggedIn && folders.isNotEmpty()) {
                        androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(folders, key = { it.index }) { item ->
                                FilterChip(selected = folder == item.index, onClick = { folder = item.index }, label = { Text(item.name.ifBlank { stringResource(R.string.library_favorites_folder, item.index) }) })
                            }
                        }
                    }
                    val favRows = if (accountMode) accountFavorites else ui.favorites.map { it.gallery }
                    val filteredFavs = if (unreadOnly) favRows.filter { f -> ui.favorites.any { fe -> fe.gallery.gid == f.gid && fe.lastReadPage <= 1 } } else favRows
                    if (accountMode && !loggedIn) EmptyState(stringResource(R.string.library_favorites_signed_out))
                    else if (accountMode && accountLoading && accountFavorites.isEmpty()) Text(stringResource(R.string.library_favorites_sync), modifier = Modifier.padding(16.dp))
                    else androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                        isRefreshing = accountMode && accountLoading && accountFavorites.isNotEmpty(),
                        onRefresh = { if (accountMode && loggedIn) viewModel.loadAccountFavorites(folder) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        GalleryCollection(
                            rows = sortRows(filteredFavs), emptyMessage = R.string.library_empty_favorites,
                            selected = selected, gridMode = gridMode, columns = columns, onToggle = { id -> selected = selected.toggle(id) },
                            onOpen = { onOpenGallery(it.gid, it.token, it.sourceSite) }, onSearch = onSearch, onPopular = onPopular,
                            emptyIcon = Icons.Filled.FavoriteBorder,
                            onLoadMore = if (accountMode && loggedIn) viewModel::loadMoreAccountFavorites else null,
                            loadingMore = accountLoadingMore,
                            endReached = !accountMode || accountEndReached,
                            loadMoreError = accountLoadMoreError
                        )
                    }
                }
                1 -> {
                    val histRows = ui.history.map { it.gallery }
                    val filteredHist = if (unreadOnly) histRows.filter { f -> ui.history.any { (g, p) -> g.gid == f.gid && p <= 1 } } else histRows
                    GalleryCollection(
                        rows = sortRows(filteredHist), emptyMessage = R.string.library_empty_history,
                        selected = selected, gridMode = gridMode, columns = columns, onToggle = { id -> selected = selected.toggle(id) },
                        onOpen = { onOpenGallery(it.gid, it.token, it.sourceSite) }, onSearch = onSearch, onPopular = onPopular,
                        emptyIcon = Icons.Filled.History
                    )
                }
                else -> {
                    if (filteredDownloads.isEmpty()) EmptyActions(R.string.library_empty_downloads, onSearch, onPopular, Icons.Filled.Download)
                    else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(filteredDownloads, key = { it.gid }) { item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = item.gid in selected, onCheckedChange = { selected = selected.toggle(item.gid) })
                                DownloadItem(
                                    item.title, item.gid, item.status, item.downloadedPages, item.pageCount,
                                    item.errorMessage,
                                    onOpenOffline = { onOpenOffline(item.gid, item.token, item.title, item.pageCount, item.sourceSite) },
                                    onResume = { viewModel.resumeDownload(item.gid) },
                                    onPause = { viewModel.pauseDownload(item.gid) },
                                    onDelete = { viewModel.deleteDownload(item.gid) },
                                    onExportToCbz = { gid ->
                                        viewModel.prepareCbzExport(gid)
                                    },
                                    modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (filtersOpen) {
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { filtersOpen = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.library_filters), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.library_filter_language), style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to R.string.library_filter_all_languages, "English" to R.string.language_english, "Japanese" to R.string.language_japanese, "Portuguese" to R.string.language_portuguese, "Spanish" to R.string.language_spanish).forEach { (code, label) ->
                        com.buddyapps.ehreader.ui.common.AccentFilterChip(language == code, { language = code }, stringResource(label))
                    }
                }
                Text(stringResource(R.string.library_filter_all_categories), style = MaterialTheme.typography.titleSmall)
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { com.buddyapps.ehreader.ui.common.AccentFilterChip(categoryFilter == null, { categoryFilter = null }, stringResource(R.string.library_filter_all_categories)) }
                    items(EhCategory.entries.size) { index ->
                        val cat = EhCategory.entries[index]
                        com.buddyapps.ehreader.ui.common.AccentFilterChip(categoryFilter == cat, { categoryFilter = cat }, cat.displayLabel())
                    }
                }
                com.buddyapps.ehreader.ui.common.AccentFilterChip(unreadOnly, { unreadOnly = !unreadOnly }, stringResource(R.string.library_filter_unread_only))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { language = null; categoryFilter = null; unreadOnly = false }) { Text(stringResource(R.string.library_filters_clear)) }
                    Button(onClick = { filtersOpen = false }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.library_filters_apply)) }
                }
            }
        }
    }

    if (pendingDelete) AlertDialog(
        onDismissRequest = { pendingDelete = false },
        title = { Text(stringResource(R.string.library_delete_selected_title)) },
        text = { Text(stringResource(R.string.library_delete_selected_message, selected.size)) },
        confirmButton = { TextButton(onClick = { viewModel.deleteSelected(selectedTab, selected); selected = emptySet(); pendingDelete = false }) { Text(stringResource(R.string.cd_delete_download)) } },
        dismissButton = { TextButton(onClick = { pendingDelete = false }) { Text(stringResource(R.string.settings_login_cancel)) } }
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun GalleryCollection(
    rows: List<GallerySummary>, emptyMessage: Int, selected: Set<Long>, gridMode: Boolean, columns: Int,
    onToggle: (Long) -> Unit, onOpen: (GallerySummary) -> Unit, onSearch: () -> Unit, onPopular: () -> Unit,
    emptyIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onLoadMore: (() -> Unit)? = null,
    loadingMore: Boolean = false,
    endReached: Boolean = true,
    loadMoreError: String? = null
) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val screenWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val responsiveColumns = columns.coerceAtMost((screenWidth / 160).coerceIn(1, 4))
    if (rows.isEmpty()) {
        EmptyActions(emptyMessage, onSearch, onPopular, emptyIcon)
        return
    }
    if (gridMode) {
        val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
        if (onLoadMore != null) {
            com.buddyapps.ehreader.ui.common.LoadMoreWhenNearEnd(gridState, !loadingMore && !endReached && loadMoreError == null, onLoadMore)
        }
        LazyVerticalGrid(state = gridState, columns = GridCells.Fixed(responsiveColumns), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            gridItems(rows, key = { it.gid }) { row ->
                Box {
                    GalleryTile(row, onClick = { if (selected.isNotEmpty()) onToggle(row.gid) else onOpen(row) }, onLongClick = { haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); onToggle(row.gid) })
                    if (selected.isNotEmpty()) Checkbox(checked = row.gid in selected, onCheckedChange = { onToggle(row.gid) }, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
                }
            }
            if (onLoadMore != null) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    com.buddyapps.ehreader.ui.common.LoadMoreFooter(loadingMore, loadMoreError, endReached, onLoadMore)
                }
            }
        }
    } else {
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        if (onLoadMore != null) {
            com.buddyapps.ehreader.ui.common.LoadMoreWhenNearEnd(listState, !loadingMore && !endReached && loadMoreError == null, onLoadMore)
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(rows, key = { it.gid }) { row ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (selected.isNotEmpty()) Checkbox(checked = row.gid in selected, onCheckedChange = { onToggle(row.gid) })
                    GalleryCard(
                        summary = row,
                        onClick = { if (selected.isNotEmpty()) onToggle(row.gid) else onOpen(row) },
                        onLongClick = { haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); onToggle(row.gid) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (onLoadMore != null) {
                item { com.buddyapps.ehreader.ui.common.LoadMoreFooter(loadingMore, loadMoreError, endReached, onLoadMore) }
            }
        }
    }
}

@Composable
private fun EmptyActions(message: Int, onSearch: () -> Unit, onPopular: () -> Unit, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        androidx.compose.material3.Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(88.dp)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(40.dp))
            }
        }
        Text(stringResource(message), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 16.dp)) {
            Button(onClick = onSearch) { Text(stringResource(R.string.tab_search)) }
            Button(onClick = onPopular) { Text(stringResource(R.string.tab_popular)) }
        }
    }
}

@Composable
private fun DownloadItem(title: String, gid: Long, status: DownloadStatus, downloadedPages: Int, pageCount: Int, error: String?, onOpenOffline: () -> Unit, onResume: () -> Unit, onPause: () -> Unit, onDelete: () -> Unit, onExportToCbz: ((Long) -> Unit)? = null, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (status == DownloadStatus.COMPLETED && downloadedPages >= pageCount) TextButton(onClick = onOpenOffline) { Text(stringResource(R.string.library_open_offline)) }
            Text(stringResource(R.string.download_item_status, status.displayLabel(), downloadedPages, pageCount), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val progress = if (pageCount > 0) (downloadedPages.toFloat() / pageCount).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.download_item_percent, (progress * 100).toInt()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!error.isNullOrBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (status == DownloadStatus.PAUSED || status == DownloadStatus.FAILED) IconButton(onClick = onResume, modifier = Modifier.heightIn(min = 48.dp)) { Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.cd_resume_download)) }
                if (status == DownloadStatus.QUEUED || status == DownloadStatus.DOWNLOADING) IconButton(onClick = onPause, modifier = Modifier.heightIn(min = 48.dp)) { Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.cd_pause_download)) }
                if (status == DownloadStatus.COMPLETED) onExportToCbz?.let { cbz ->
                    TextButton(onClick = { cbz(gid) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.library_export_cbz)) }
                }
                IconButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp)) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.cd_delete_download)) }
            }
        }
    }
}

private fun LibrarySort.label(): Int = when (this) {
    LibrarySort.ADDED -> R.string.library_sort_added
    LibrarySort.NAME -> R.string.library_sort_name
    LibrarySort.PAGES -> R.string.library_sort_pages
    LibrarySort.RATING -> R.string.library_sort_rating
    LibrarySort.TAGS -> R.string.library_sort_tags
    LibrarySort.LANGUAGE -> R.string.library_sort_language
}

private fun Set<Long>.toggle(id: Long): Set<Long> = if (id in this) this - id else this + id
