package com.buddyapps.ehreader.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.GalleryPage
import com.buddyapps.ehreader.domain.model.ReadingMode
import com.buddyapps.ehreader.domain.model.UiState
import com.buddyapps.ehreader.ui.common.EmptyState
import com.buddyapps.ehreader.ui.common.ErrorState
import com.buddyapps.ehreader.ui.common.LoadingState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReaderViewModel = hiltViewModel()
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val pageCount = maxOf(ui.totalPages, ui.pages.size, 1)
    val pagerState = rememberPagerState(
        initialPage = (ui.currentPage - 1).coerceIn(0, pageCount - 1),
        pageCount = { pageCount }
    )

    LaunchedEffect(pagerState.currentPage) {
        if (ui.pages.isNotEmpty()) viewModel.onPageChanged(pagerState.currentPage + 1)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(
                            R.string.reader_page_indicator,
                            ui.currentPage,
                            if (ui.totalPages > 0) ui.totalPages else pageCount
                        )
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    val nextMode = if (ui.readingMode == ReadingMode.HORIZONTAL) {
                        ReadingMode.VERTICAL
                    } else {
                        ReadingMode.HORIZONTAL
                    }
                    IconButton(
                        onClick = { viewModel.setReadingMode(nextMode) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = if (ui.readingMode == ReadingMode.VERTICAL) {
                                Icons.Filled.ViewCarousel
                            } else {
                                Icons.Filled.ViewAgenda
                            },
                            contentDescription = stringResource(
                                if (ui.readingMode == ReadingMode.VERTICAL) {
                                    R.string.cd_reading_horizontal
                                } else {
                                    R.string.cd_reading_vertical
                                }
                            )
                        )
                    }
                }
            )
        }
    ) { contentPadding ->
        Box(modifier = Modifier.padding(contentPadding).fillMaxSize()) {
            when {
                ui.state is UiState.Error && ui.pages.isEmpty() -> {
                    ErrorState(error = ui.state as UiState.Error, onRetry = viewModel::retry)
                }

                ui.state is UiState.Empty -> {
                    EmptyState(message = stringResource(R.string.reader_empty))
                }

                ui.pages.isEmpty() -> LoadingState()

                ui.readingMode == ReadingMode.HORIZONTAL -> {
                    HorizontalPager(state = pagerState) { index ->
                        ReaderPageSlot(
                            pageNumber = index + 1,
                            pages = ui.pages,
                            onResolve = viewModel::resolveIfNeeded,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ui.pages, key = { it.pageNumber }) { page ->
                            ReaderPageSlot(
                                pageNumber = page.pageNumber,
                                pages = ui.pages,
                                onResolve = viewModel::resolveIfNeeded,
                                modifier = Modifier.fillMaxWidth().aspectRatio(0.7f)
                            )
                        }
                    }
                }
            }

            if (ui.isLoadingMore) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
private fun ReaderPageSlot(
    pageNumber: Int,
    pages: List<GalleryPage>,
    onResolve: (GalleryPage) -> Unit,
    modifier: Modifier = Modifier
) {
    val page = remember(pageNumber, pages) { pages.firstOrNull { it.pageNumber == pageNumber } }
    if (page == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.primary
            )
        }
    } else {
        ZoomablePage(page = page, modifier = modifier)
        LaunchedEffect(page) { onResolve(page) }
    }
}
