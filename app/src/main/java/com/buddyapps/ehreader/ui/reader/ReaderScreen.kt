package com.buddyapps.ehreader.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.GalleryPage
import com.buddyapps.ehreader.domain.model.ReadingMode
import com.buddyapps.ehreader.domain.model.UiState
import com.buddyapps.ehreader.ui.common.EmptyState
import com.buddyapps.ehreader.ui.common.ErrorState
import com.buddyapps.ehreader.ui.common.LoadingState
import com.buddyapps.ehreader.ui.common.displayMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    offlineOnly: Boolean = false,
    viewModel: ReaderViewModel = hiltViewModel()
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val hostView = LocalView.current
    val activity = hostView.context as? Activity
    DisposableEffect(appSettings.lockRotation, activity) {
        val previous = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (appSettings.lockRotation) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_NOSENSOR
        onDispose { if (activity != null) activity.requestedOrientation = previous }
    }
    DisposableEffect(appSettings.readerBrightness, activity) {
        val window = activity?.window
        val previousBrightness = window?.attributes?.screenBrightness ?: -1f
        if (window != null) window.attributes = window.attributes.apply { screenBrightness = appSettings.readerBrightness }
        onDispose {
            if (window != null) window.attributes = window.attributes.apply { screenBrightness = previousBrightness }
        }
    }
    val pageCount = maxOf(ui.totalPages, ui.pages.size, 1)
    val pagerState = rememberPagerState(
        initialPage = (ui.currentPage - 1).coerceIn(0, pageCount - 1),
        pageCount = { pageCount }
    )
    val listState = rememberLazyListState()
    var didRestoreScroll by remember { mutableStateOf(false) }
    var didRestorePager by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage, ui.readingMode, didRestorePager) {
        if (ui.readingMode == ReadingMode.HORIZONTAL && didRestorePager && ui.pages.isNotEmpty()) {
            viewModel.onPageChanged(pagerState.currentPage + 1)
        }
    }

    // Aguarda o progresso do Room antes de posicionar o pager/lista.
    LaunchedEffect(ui.readingMode) {
        didRestoreScroll = false
        didRestorePager = false
    }
    LaunchedEffect(ui.readingMode, ui.pages.size, ui.currentPage, pageCount) {
        if (ui.readingMode == ReadingMode.HORIZONTAL && !didRestorePager && ui.pages.isNotEmpty()) {
            val target = (ui.currentPage - 1).coerceIn(0, pageCount - 1)
            if (pagerState.currentPage != target) pagerState.scrollToPage(target)
            didRestorePager = true
        }
    }
    LaunchedEffect(ui.readingMode, ui.pages, ui.currentPage) {
        if (ui.readingMode != ReadingMode.VERTICAL || didRestoreScroll || ui.pages.isEmpty()) {
            return@LaunchedEffect
        }
        val targetPage = ui.currentPage.coerceAtMost(ui.totalPages.takeIf { it > 0 } ?: ui.currentPage)
        val targetIndex = ui.pages.indexOfFirst { it.pageNumber == targetPage }
        if (targetIndex >= 0) {
            listState.scrollToItem(targetIndex)
            didRestoreScroll = true
        } else {
            viewModel.ensurePageAvailable(targetPage)
        }
    }
    LaunchedEffect(ui.readingMode, ui.pages) {
        if (ui.readingMode != ReadingMode.VERTICAL) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { index ->
                val page = ui.pages.getOrNull(index)?.pageNumber
                if (didRestoreScroll && page != null) viewModel.onPageChanged(page)
            }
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
                            saturation = appSettings.imageSaturation,
                            contrast = appSettings.imageContrast,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                else -> {
                    LaunchedEffect(appSettings.autoScrollSeconds, listState, ui.pages.size) {
                        if (appSettings.autoScrollSeconds > 0) {
                            while (true) {
                                kotlinx.coroutines.delay(appSettings.autoScrollSeconds * 1000L)
                                val next = listState.firstVisibleItemIndex + 1
                                if (next < ui.pages.size) listState.animateScrollToItem(next)
                            }
                        }
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ui.pages, key = { it.pageNumber }) { page ->
                            var aspectRatio by remember(page.pageNumber) {
                                mutableFloatStateOf(0.7f)
                            }
                            ReaderPageSlot(
                                pageNumber = page.pageNumber,
                                pages = ui.pages,
                                onResolve = viewModel::resolveIfNeeded,
                                saturation = appSettings.imageSaturation,
                                contrast = appSettings.imageContrast,
                                onImageSize = { width, height ->
                                    if (width > 0 && height > 0) {
                                        aspectRatio = width.toFloat() / height.toFloat()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio)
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

            val loadError = ui.state as? UiState.Error
            if (loadError != null && ui.pages.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = loadError.error.displayMessage(),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = viewModel::retry) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderPageSlot(
    pageNumber: Int,
    pages: List<GalleryPage>,
    onResolve: (GalleryPage) -> Unit,
    saturation: Float,
    contrast: Float,
    onImageSize: ((Int, Int) -> Unit)? = null,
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
        ZoomablePage(page = page, modifier = modifier, onImageSize = onImageSize, saturation = saturation, contrast = contrast)
        LaunchedEffect(page) { onResolve(page) }
    }
}
