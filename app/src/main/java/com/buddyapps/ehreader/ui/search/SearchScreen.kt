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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.EhCategory
import com.buddyapps.ehreader.ui.common.GalleryTile
import com.buddyapps.ehreader.ui.common.RetryFooter
import com.buddyapps.ehreader.ui.common.UiStateContent
import com.buddyapps.ehreader.ui.common.displayLabel
import com.buddyapps.ehreader.ui.common.displayMessage

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SearchScreen(
    onOpenGallery: (Long, String) -> Unit,
    onSettings: () -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val translatedOnly by viewModel.translatedOnly.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    var languageMenuOpen by remember { mutableStateOf(false) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
    val endReached by viewModel.endReached.collectAsStateWithLifecycle()
    val loadMoreError by viewModel.loadMoreError.collectAsStateWithLifecycle()
    val loadMoreMessage = loadMoreError?.displayMessage()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(loadMoreMessage) {
        if (!loadMoreMessage.isNullOrBlank()) snackbarHostState.showSnackbar(loadMoreMessage)
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        // O Scaffold raiz já aplica os insets; evitar duplo padding e faixa no rodapé.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.tab_search)) },
                scrollBehavior = scrollBehavior,
                actions = {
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
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            TextField(
                value = query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .heightIn(min = 48.dp),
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
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.submit() })
            )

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
                        DropdownMenu(
                            expanded = languageMenuOpen,
                            onDismissRequest = { languageMenuOpen = false }
                        ) {
                            listOf(
                                null to R.string.filter_language_all,
                                "english" to R.string.language_english,
                                "japanese" to R.string.language_japanese,
                                "portuguese" to R.string.language_portuguese,
                                "spanish" to R.string.language_spanish,
                                "chinese" to R.string.language_chinese,
                                "korean" to R.string.language_korean,
                                "french" to R.string.language_french,
                                "german" to R.string.language_german
                            ).forEach { (code, labelRes) ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(labelRes)) },
                                    onClick = {
                                        languageMenuOpen = false
                                        viewModel.setLanguage(code)
                                    }
                                )
                            }
                        }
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

            Box(modifier = Modifier.fillMaxSize()) {
                UiStateContent(
                    state = state,
                    onRetry = viewModel::retry
                ) { galleries ->
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        gridItems(galleries, key = { it.gid }) { summary ->
                            GalleryTile(
                                summary = summary,
                                onClick = { onOpenGallery(summary.gid, summary.token) },
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        }
                        item(span = { GridItemSpan(2) }) {
                            RetryFooter(
                                isLoading = isLoadingMore,
                                hasMore = !endReached && galleries.isNotEmpty(),
                                onLoadMore = viewModel::loadMore
                            )
                        }
                    }
                }
            }
        }
    }
}
