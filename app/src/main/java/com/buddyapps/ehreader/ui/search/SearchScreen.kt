package com.buddyapps.ehreader.ui.search

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.EhCategory
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.ui.common.GalleryTile
import com.buddyapps.ehreader.ui.common.GallerySkeletonCard
import com.buddyapps.ehreader.ui.common.EmptyState
import com.buddyapps.ehreader.domain.model.UiState
import com.buddyapps.ehreader.ui.common.RetryFooter
import com.buddyapps.ehreader.ui.common.UiStateContent
import com.buddyapps.ehreader.ui.common.displayLabel
import com.buddyapps.ehreader.ui.common.displayLanguageLabel
import com.buddyapps.ehreader.ui.common.displayMessage

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SearchScreen(
    onOpenGallery: (Long, String, SourceSite) -> Unit,
    onSettings: () -> Unit,
    onOpenLogin: () -> Unit = onSettings,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    modifier: Modifier = Modifier,
    initialQuery: String = "",
    viewModel: SearchViewModel = hiltViewModel()
) {
    val query by viewModel.query.collectAsStateWithLifecycle()

    LaunchedEffect(initialQuery) {
        viewModel.start(initialQuery)
    }
    val searchLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(searchLifecycle) {
        searchLifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            viewModel.onVisible()
        }
    }
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val translatedOnly by viewModel.translatedOnly.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val sourceSite by viewModel.sourceSite.collectAsStateWithLifecycle()
    val loggedIn by viewModel.loggedIn.collectAsStateWithLifecycle()
    var catalogMenuOpen by remember { mutableStateOf(false) }
    val minPages by viewModel.minPages.collectAsStateWithLifecycle()
    val maxPages by viewModel.maxPages.collectAsStateWithLifecycle()
    val excludedTags by viewModel.excludedTags.collectAsStateWithLifecycle()
    val publishedFrom by viewModel.publishedFrom.collectAsStateWithLifecycle()
    val publishedTo by viewModel.publishedTo.collectAsStateWithLifecycle()
    val savedSearches by viewModel.savedSearches.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    var searchFocused by remember { mutableStateOf(false) }
    var advancedOpen by rememberSaveable { mutableStateOf(false) }
    var languageMenuOpen by rememberSaveable { mutableStateOf(false) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val endReached by viewModel.endReached.collectAsStateWithLifecycle()
    val loadMoreError by viewModel.loadMoreError.collectAsStateWithLifecycle()
    val loadMoreMessage = loadMoreError?.displayMessage()

    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(viewModel, context) {
        viewModel.messages.collect { messageRes -> snackbarHostState.showSnackbar(context.getString(messageRes)) }
    }
    LaunchedEffect(loadMoreMessage) {
        if (!loadMoreMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(loadMoreMessage)
            viewModel.consumeLoadMoreError()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        // O Scaffold raiz já aplica os insets; evitar duplo padding e faixa no rodapé.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.search_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                actions = {
                    Box {
                        TextButton(onClick = { catalogMenuOpen = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.search_catalog, sourceSite.displayLabel()))
                        }
                        DropdownMenu(expanded = catalogMenuOpen, onDismissRequest = { catalogMenuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(SourceSite.E_HENTAI.displayLabel()) },
                                onClick = {
                                    catalogMenuOpen = false
                                    viewModel.switchCatalog(SourceSite.E_HENTAI)
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(SourceSite.EX_HENTAI.displayLabel())
                                        if (!loggedIn) {
                                            Text(
                                                stringResource(R.string.settings_exhentai_needs_login),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    catalogMenuOpen = false
                                    if (loggedIn) viewModel.switchCatalog(SourceSite.EX_HENTAI) else onOpenLogin()
                                }
                            )
                        }
                    }
                    IconButton(
                        onClick = onSettings,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.cd_settings)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
        var headerVisible by rememberSaveable { mutableStateOf(true) }
        androidx.compose.runtime.LaunchedEffect(gridState) {
            var previousIndex = 0
            var previousOffset = 0
            androidx.compose.runtime.snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
                .collect { (index, offset) ->
                    val scrollingDown = index > previousIndex || (index == previousIndex && offset > previousOffset + 8)
                    val scrollingUp = index < previousIndex || (index == previousIndex && offset + 8 < previousOffset)
                    if (index == 0 && offset < 12) headerVisible = true
                    else if (scrollingDown) headerVisible = false
                    else if (scrollingUp) headerVisible = true
                    previousIndex = index
                    previousOffset = offset
                }
        }
        androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.padding(padding).fillMaxSize().imePadding()) {
        val headerMaxHeight = maxHeight * 0.62f
        Column(modifier = Modifier.fillMaxSize()) {
            androidx.compose.animation.AnimatedVisibility(
                visible = headerVisible || searchFocused || advancedOpen
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (advancedOpen) {
                                Modifier.heightIn(max = headerMaxHeight).verticalScroll(rememberScrollState())
                            } else {
                                Modifier
                            }
                        )
                ) {
            TextField(
                value = query,
                onValueChange = viewModel::onQueryChange,
                placeholder = { Text(stringResource(R.string.search_placeholder)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.cd_search)
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(
                            onClick = viewModel::clearQuery,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_clear_search)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .heightIn(min = 48.dp)
                    .onFocusChanged { searchFocused = it.isFocused },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.submit() })
            )

            if (searchFocused && (suggestions.isNotEmpty() || recentSearches.isNotEmpty())) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    if (suggestions.isNotEmpty()) {
                        suggestions.forEach { tag ->
                            Text(tag, modifier = Modifier.fillMaxWidth().clickable { viewModel.applySuggestion(tag) }.padding(vertical = 10.dp))
                        }
                    }
                    if (recentSearches.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.search_recent), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                            TextButton(onClick = viewModel::clearRecentSearches) { Text(stringResource(R.string.search_clear_recent)) }
                        }
                        recentSearches.forEach { recent ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    recent,
                                    modifier = Modifier.weight(1f).clickable {
                                        viewModel.onQueryChange(recent)
                                        viewModel.submit()
                                    }.padding(vertical = 10.dp)
                                )
                                IconButton(onClick = { viewModel.removeRecentSearch(recent) }) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.search_remove_saved, recent))
                                }
                            }
                        }
                    }
                }
            }

            if (languageMenuOpen) {
                ModalBottomSheet(onDismissRequest = { languageMenuOpen = false }) {
                    Text(
                        stringResource(R.string.search_language_sheet),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    listOf(
                        null to R.string.language_all,
                        "english" to R.string.language_english,
                        "japanese" to R.string.language_japanese,
                        "chinese" to R.string.language_chinese,
                        "portuguese" to R.string.language_portuguese,
                        "spanish" to R.string.language_spanish,
                        "korean" to R.string.language_korean,
                        "french" to R.string.language_french,
                        "german" to R.string.language_german
                    ).forEach { (code, labelRes) ->
                        val selected = language == code
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    languageMenuOpen = false
                                    viewModel.setLanguage(code)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(labelRes), modifier = Modifier.weight(1f))
                            if (selected) Text("✓", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilterChip(
                        selected = translatedOnly,
                        onClick = { viewModel.setTranslatedOnly(!translatedOnly) },
                        label = { Text(stringResource(R.string.filter_translated)) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                item {
                    Box {
                        FilterChip(
                            selected = language != null,
                            onClick = { languageMenuOpen = true },
                            label = {
                                Text(stringResource(
                                    when (language) {
                                        "english" -> R.string.language_english
                                        "japanese" -> R.string.language_japanese
                                        "portuguese" -> R.string.language_portuguese
                                        "spanish" -> R.string.language_spanish
                                        "chinese" -> R.string.language_chinese
                                        "korean" -> R.string.language_korean
                                        "french" -> R.string.language_french
                                        "german" -> R.string.language_german
                                        else -> R.string.filter_language_all
                                    }
                                ))
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                lazyItems(EhCategory.entries, key = { it.name }) { category ->
                    FilterChip(
                        selected = category in categories,
                        onClick = { viewModel.toggleCategory(category) },
                        label = { Text(category.displayLabel()) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { advancedOpen = !advancedOpen }) {
                        Text(stringResource(if (advancedOpen) R.string.search_advanced_hide else R.string.search_advanced_show))
                    }
                    if (query.isNotBlank() || categories.isNotEmpty() || translatedOnly || language != null || minPages.isNotBlank() || maxPages.isNotBlank() || excludedTags.isNotBlank() || publishedFrom.isNotBlank() || publishedTo.isNotBlank()) {
                        TextButton(onClick = viewModel::clearAllFilters) {
                            Text(stringResource(R.string.search_clear_all))
                        }
                    }
                }
                if (advancedOpen) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = minPages, onValueChange = { viewModel.setAdvancedFilters(it, maxPages, excludedTags) }, label = { Text(stringResource(R.string.search_min_pages)) }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { viewModel.applyAdvancedFilters() }), singleLine = true)
                            OutlinedTextField(value = maxPages, onValueChange = { viewModel.setAdvancedFilters(minPages, it, excludedTags) }, label = { Text(stringResource(R.string.search_max_pages)) }, modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { viewModel.applyAdvancedFilters() }), singleLine = true)
                        }
                        OutlinedTextField(value = excludedTags, onValueChange = { viewModel.setAdvancedFilters(minPages, maxPages, it) }, label = { Text(stringResource(R.string.search_excluded_tags)) }, supportingText = { Text(stringResource(R.string.search_excluded_tags_hint)) }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { viewModel.applyAdvancedFilters() }), singleLine = true)
                        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = publishedFrom, onValueChange = { viewModel.setPublishedPeriod(it, publishedTo) }, label = { Text(stringResource(R.string.search_published_from)) }, placeholder = { Text(stringResource(R.string.date_placeholder)) }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(value = publishedTo, onValueChange = { viewModel.setPublishedPeriod(publishedFrom, it) }, label = { Text(stringResource(R.string.search_published_to)) }, placeholder = { Text(stringResource(R.string.date_placeholder)) }, modifier = Modifier.weight(1f), singleLine = true)
                        }
                        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = viewModel::applyAdvancedFilters, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.search_apply_filters)) }
                            TextButton(onClick = viewModel::saveCurrentSearch, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.search_save)) }
                        }
                    }
                }
                if (savedSearches.isNotEmpty()) {
                    Text(stringResource(R.string.search_saved), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                        lazyItems(savedSearches, key = { it }) { saved ->
                            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                FilterChip(selected = false, onClick = { viewModel.applySavedSearch(saved) }, label = { Text(viewModel.savedSearchLabel(saved)) }, modifier = Modifier.heightIn(min = 48.dp))
                                IconButton(onClick = { viewModel.removeSavedSearch(saved) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.search_remove_saved, saved))
                                }
                            }
                        }
                    }
                }
            }

            val hasFilterChips = query.isNotBlank() || publishedFrom.isNotBlank() || publishedTo.isNotBlank() || minPages.isNotBlank() || maxPages.isNotBlank() || excludedTags.isNotBlank()
            if (hasFilterChips) {
                val clearFilterCd = stringResource(R.string.cd_clear_filter)
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (query.isNotBlank()) item { FilterChip(true, onClick = { viewModel.clearQuery() }, label = { Text(query) }, trailingIcon = { Icon(Icons.Filled.Close, contentDescription = clearFilterCd) }) }
                    if (publishedFrom.isNotBlank() || publishedTo.isNotBlank()) item { FilterChip(true, onClick = { viewModel.setPublishedPeriod("", ""); viewModel.applyAdvancedFilters() }, label = { Text("${publishedFrom.ifBlank { "…" }} – ${publishedTo.ifBlank { "…" }}") }, trailingIcon = { Icon(Icons.Filled.Close, contentDescription = clearFilterCd) }) }
                    if (minPages.isNotBlank() || maxPages.isNotBlank() || excludedTags.isNotBlank()) item { FilterChip(true, onClick = { viewModel.setAdvancedFilters("", "", ""); viewModel.applyAdvancedFilters() }, label = { Text(stringResource(R.string.search_advanced_filters_active)) }, trailingIcon = { Icon(Icons.Filled.Close, contentDescription = clearFilterCd) }) }
                }
            }

                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (state == UiState.Loading) {
                    LazyVerticalGrid(columns = GridCells.Adaptive(minSize = 140.dp), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(6) { GallerySkeletonCard(grid = true) }
                    }
                } else UiStateContent(
                    state = state,
                    onRetry = viewModel::retry
                ) { galleries ->
                    if (galleries.isEmpty() && (publishedFrom.isNotBlank() || publishedTo.isNotBlank())) {
                        EmptyState(stringResource(R.string.search_date_no_results))
                    } else LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = 140.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        gridItems(galleries, key = { it.gid }) { summary ->
                            GalleryTile(
                                summary = summary,
                                onClick = { onOpenGallery(summary.gid, summary.token, summary.sourceSite) },
                                onToggleFavorite = { viewModel.toggleFavorite(summary) },
                                isFavorite = summary.gid in favoriteIds,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            RetryFooter(
                                isLoading = isLoadingMore,
                                hasMore = !endReached && (galleries.isNotEmpty() || publishedFrom.isNotBlank() || publishedTo.isNotBlank()),
                                onLoadMore = viewModel::loadMore,
                                showEnd = endReached && galleries.isNotEmpty()
                            )
                        }
                    }
                }
            }
        }
        }
    }
}
