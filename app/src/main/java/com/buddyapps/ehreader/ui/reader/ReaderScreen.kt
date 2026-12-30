package com.buddyapps.ehreader.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.SwapVert
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.buddyapps.ehreader.ui.common.AccentSlider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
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
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.collect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.GalleryPage
import com.buddyapps.ehreader.domain.model.ReadingMode
import com.buddyapps.ehreader.domain.model.isPaged
import android.view.WindowManager
import com.buddyapps.ehreader.domain.model.UiState
import com.buddyapps.ehreader.ui.common.EmptyState
import com.buddyapps.ehreader.ui.common.ErrorState
import com.buddyapps.ehreader.ui.common.LoadingState
import com.buddyapps.ehreader.ui.common.displayMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    gid: Long,
    token: String,
    title: String,
    startPage: Int,
    knownPageCount: Int,
    sourceSite: com.buddyapps.ehreader.domain.model.SourceSite,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    offlineOnly: Boolean = false,
    viewModel: ReaderViewModel = hiltViewModel()
) {
    LaunchedEffect(gid, token, title, startPage, knownPageCount, sourceSite, offlineOnly) {
        viewModel.bind(gid, token, title, startPage, knownPageCount, sourceSite, offlineOnly)
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.flushProgress() }
    }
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
    val isListDragged by listState.interactionSource.collectIsDraggedAsState()
    val pagesByNumber = remember(ui.pages) { ui.pages.associateBy { it.pageNumber } }
    var scrubPage by remember { mutableFloatStateOf(ui.currentPage.toFloat()) }
    var isScrubbing by remember { mutableStateOf(false) }
    LaunchedEffect(ui.currentPage, isScrubbing) { if (!isScrubbing) scrubPage = ui.currentPage.toFloat() }
    val readerScope = rememberCoroutineScope()
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
    fun turnPage(forward: Boolean) {
        val rtl = ui.readingMode == ReadingMode.HORIZONTAL_RTL
        val delta = if (forward) 1 else -1
        val target = (ui.currentPage + delta).coerceIn(1, pageCount)
        if (ui.readingMode.isPaged()) readerScope.launch { pagerState.animateScrollToPage(target - 1) }
        else readerScope.launch { listState.animateScrollToItem((target - 1).coerceAtLeast(0)) }
        viewModel.ensurePageAvailable(target)
        // rtl only changes which edge means forward; page numbers still increase forward.
        if (rtl && !forward) viewModel.ensurePageAvailable((target - 1).coerceAtLeast(1))
    }
    DisposableEffect(appSettings.volumeKeysTurnPages, ui.currentPage, ui.readingMode, pageCount) {
        if (appSettings.volumeKeysTurnPages) {
            ReaderVolumeKeys.bind { forward -> turnPage(forward) }
        } else {
            ReaderVolumeKeys.bind(null)
        }
        onDispose { ReaderVolumeKeys.bind(null) }
    }
    LaunchedEffect(ui.currentPage, ui.pages) {
        viewModel.ensurePageAvailable((ui.currentPage - 1).coerceAtLeast(1))
        viewModel.ensurePageAvailable(ui.currentPage + 1)
        pagesByNumber[ui.currentPage - 1]?.let(viewModel::resolveIfNeeded)
        pagesByNumber[ui.currentPage + 1]?.let(viewModel::resolveIfNeeded)
    }
    var controlsVisible by remember { mutableStateOf(false) }
    var adjustmentsOpen by remember { mutableStateOf(false) }
    var jumpOpen by remember { mutableStateOf(false) }
    var jumpText by remember { mutableStateOf("") }
    val readerContext = LocalContext.current
    val storagePermission = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.saveCurrentPage { ok ->
            android.widget.Toast.makeText(readerContext, readerContext.getString(if (ok) R.string.reader_save_page_done else R.string.reader_save_page_failed), android.widget.Toast.LENGTH_SHORT).show()
        } else {
            android.widget.Toast.makeText(readerContext, readerContext.getString(R.string.reader_save_page_failed), android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    fun savePage() {
        if (android.os.Build.VERSION.SDK_INT < 29 && androidx.core.content.ContextCompat.checkSelfPermission(readerContext, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            storagePermission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            viewModel.saveCurrentPage { ok ->
                android.widget.Toast.makeText(readerContext, readerContext.getString(if (ok) R.string.reader_save_page_done else R.string.reader_save_page_failed), android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    fun jumpTo(page: Int) {
        val total = (ui.totalPages.takeIf { it > 0 } ?: pageCount).coerceAtLeast(1)
        val target = page.coerceIn(1, total)
        if (ui.readingMode.isPaged()) readerScope.launch { pagerState.scrollToPage(target - 1) }
        else readerScope.launch { listState.scrollToItem(target - 1) }
        viewModel.onPageChanged(target)
    }
    DisposableEffect(activity) {
        val window = activity?.window
        val controller = if (window != null) WindowCompat.getInsetsController(window, window.decorView) else null
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    var didRestoreScroll by remember { mutableStateOf(false) }
    var didRestorePager by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage, ui.readingMode, didRestorePager) {
        if (ui.readingMode.isPaged() && didRestorePager && ui.pages.isNotEmpty()) {
            viewModel.onPageChanged(pagerState.currentPage + 1)
        }
    }

    // Aguarda o progresso do Room antes de posicionar o pager/lista.
    LaunchedEffect(ui.readingMode) {
        didRestoreScroll = false
        didRestorePager = false
    }
    LaunchedEffect(ui.readingMode, ui.pages.size, ui.currentPage, pageCount) {
        if (ui.readingMode.isPaged() && !didRestorePager && ui.pages.isNotEmpty()) {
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
        val targetIndex = (targetPage - 1).coerceAtLeast(0)
        listState.scrollToItem(targetIndex)
        didRestoreScroll = true
        viewModel.ensurePageAvailable(targetPage)
    }
    LaunchedEffect(appSettings.autoScrollSeconds, ui.pages.size, ui.readingMode, isListDragged) {
        if (ui.readingMode == ReadingMode.VERTICAL && appSettings.autoScrollSeconds > 0 && !isListDragged) {
            while (true) {
                kotlinx.coroutines.delay(appSettings.autoScrollSeconds * 1000L)
                val next = listState.firstVisibleItemIndex + 1
                if (next >= pageCount) break
                listState.animateScrollToItem(next)
            }
        }
    }

    LaunchedEffect(ui.readingMode, ui.pages) {
        if (ui.readingMode != ReadingMode.VERTICAL) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { index ->
                if (didRestoreScroll && index < pageCount) viewModel.onPageChanged(index + 1)
            }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (controlsVisible) TopAppBar(
            modifier = Modifier.align(Alignment.TopCenter).zIndex(1f),
            colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
            ),
                title = {
                    Column {
                        Text(text = viewModel.galleryTitle.ifBlank { stringResource(R.string.reader_title) }, maxLines = 1)
                        Text(
                            text = stringResource(
                                R.string.reader_page_indicator,
                                ui.currentPage,
                                if (ui.totalPages > 0) ui.totalPages else pageCount
                            ),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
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

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                ui.state is UiState.Error && ui.pages.isEmpty() -> {
                    ErrorState(error = ui.state as UiState.Error, onRetry = viewModel::retry)
                }

                ui.state is UiState.Empty -> {
                    EmptyState(message = stringResource(R.string.reader_empty))
                }

                ui.pages.isEmpty() -> LoadingState()

                ui.readingMode.isPaged() -> {
                    HorizontalPager(state = pagerState, reverseLayout = ui.readingMode == ReadingMode.HORIZONTAL_RTL) { index ->
                        ReaderPageSlot(
                            pageNumber = index + 1,
                            pages = pagesByNumber,
                            onResolve = viewModel::resolveIfNeeded,
                            failedImagePages = ui.imageResolveErrors,
                            onRetryImage = viewModel::retryResolve,
                            saturation = appSettings.imageSaturation,
                            contrast = appSettings.imageContrast,
                            offlineOnly = offlineOnly,
                            onBack = onBack,
                            onTap = { xFraction ->
                                if (!ui.readingMode.isPaged()) controlsVisible = !controlsVisible
                                else {
                                    val rtl = ui.readingMode == ReadingMode.HORIZONTAL_RTL
                                    when {
                                        xFraction < 0.28f -> turnPage(forward = rtl)
                                        xFraction > 0.72f -> turnPage(forward = !rtl)
                                        else -> controlsVisible = !controlsVisible
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = if (controlsVisible) 168.dp else 0.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(pageCount, key = { it + 1 }) { index ->
                            val pageNumber = index + 1
                            var aspectRatio by remember(pageNumber) {
                                mutableFloatStateOf(0.7f)
                            }
                            ReaderPageSlot(
                                pageNumber = pageNumber,
                                pages = pagesByNumber,
                                onResolve = viewModel::resolveIfNeeded,
                                failedImagePages = ui.imageResolveErrors,
                                onRetryImage = viewModel::retryResolve,
                                saturation = appSettings.imageSaturation,
                                contrast = appSettings.imageContrast,
                                offlineOnly = offlineOnly,
                                onBack = onBack,
                                onTap = { controlsVisible = !controlsVisible },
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

            if (controlsVisible) Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                tonalElevation = 6.dp
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.reader_page_indicator, scrubPage.toInt().coerceAtLeast(1), ui.totalPages.takeIf { it > 0 } ?: pageCount),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(end = 8.dp).clickable { jumpText = ui.currentPage.toString(); jumpOpen = true }
                        )
                        AccentSlider(
                            value = scrubPage.coerceIn(1f, (ui.totalPages.takeIf { it > 0 } ?: pageCount).toFloat().coerceAtLeast(1f)),
                            onValueChange = { scrubPage = it; isScrubbing = true },
                            onValueChangeFinished = {
                                isScrubbing = false
                                val target = scrubPage.toInt().coerceAtLeast(1)
                                if (ui.readingMode.isPaged()) {
                                    readerScope.launch { pagerState.scrollToPage(target - 1) }
                                } else {
                                    readerScope.launch { listState.animateScrollToItem((target - 1).coerceAtLeast(0)) }
                                    viewModel.ensurePageAvailable(target)
                                }
                            },
                            valueRange = 1f..(ui.totalPages.takeIf { it > 0 } ?: pageCount).toFloat().coerceAtLeast(1f),
                            enabled = (ui.totalPages.takeIf { it > 0 } ?: pageCount) > 1,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.setReadingMode(if (ui.readingMode == ReadingMode.HORIZONTAL) ReadingMode.VERTICAL else ReadingMode.HORIZONTAL) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(
                                if (ui.readingMode == ReadingMode.HORIZONTAL) Icons.Filled.ViewAgenda else Icons.Filled.ViewCarousel,
                                contentDescription = stringResource(if (ui.readingMode == ReadingMode.HORIZONTAL) R.string.cd_reading_vertical else R.string.cd_reading_horizontal)
                            )
                        }
                        IconButton(onClick = { viewModel.setAutoScrollSeconds(if (appSettings.autoScrollSeconds > 0) 0 else 5) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(
                                Icons.Filled.SwapVert,
                                contentDescription = stringResource(if (appSettings.autoScrollSeconds > 0) R.string.reader_autoscroll_on else R.string.reader_autoscroll_off),
                                tint = if (appSettings.autoScrollSeconds > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = { adjustmentsOpen = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.Tune, contentDescription = stringResource(R.string.reader_adjustments))
                        }
                        IconButton(onClick = ::savePage, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.Download, contentDescription = stringResource(R.string.reader_save_page))
                        }
                    }
                }
            }

            if (jumpOpen) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { jumpOpen = false },
                    title = { Text(stringResource(R.string.reader_jump_title)) },
                    text = {
                        androidx.compose.material3.OutlinedTextField(
                            value = jumpText,
                            onValueChange = { jumpText = it.filter(Char::isDigit) },
                            label = { Text(stringResource(R.string.reader_jump_hint)) },
                            singleLine = true
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val total = (ui.totalPages.takeIf { it > 0 } ?: pageCount).coerceAtLeast(1)
                            val page = jumpText.toIntOrNull()
                            if (page == null || page !in 1..total) {
                                android.widget.Toast.makeText(readerContext, readerContext.getString(R.string.reader_jump_invalid, total), android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                jumpOpen = false
                                jumpTo(page)
                            }
                        }) { Text(stringResource(R.string.reader_jump_confirm)) }
                    },
                    dismissButton = { TextButton(onClick = { jumpOpen = false }) { Text(stringResource(R.string.cd_close)) } }
                )
            }

            if (appSettings.showReaderPageIndicator && !controlsVisible && ui.pages.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.reader_page_indicator, ui.currentPage, ui.totalPages.takeIf { it > 0 } ?: pageCount),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp).clickable { jumpText = ui.currentPage.toString(); jumpOpen = true },
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge
                )
            }

            if (ui.isLoadingMore) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                )
            }

            val loadError = ui.state as? UiState.Error
            if (loadError != null && ui.pages.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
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
                        TextButton(onClick = if (offlineOnly) onBack else viewModel::retry) {
                            Text(stringResource(if (offlineOnly) R.string.reader_back_to_downloads else R.string.retry))
                        }
                    }
                }
            }
        }
    }

    if (adjustmentsOpen) {
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { adjustmentsOpen = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.reader_adjustments), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(
                        R.string.reader_brightness,
                        if (appSettings.readerBrightness < 0f) stringResource(R.string.settings_interface_system) else "${(appSettings.readerBrightness * 100).toInt()}%"
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                AccentSlider(
                    value = if (appSettings.readerBrightness < 0f) 0.6f else appSettings.readerBrightness,
                    onValueChange = viewModel::setReaderBrightness,
                    valueRange = 0.05f..1f
                )
                Text(stringResource(R.string.settings_saturation, appSettings.imageSaturation), style = MaterialTheme.typography.bodyMedium)
                AccentSlider(value = appSettings.imageSaturation, onValueChange = viewModel::setImageSaturation, valueRange = 0f..2f)
                Text(stringResource(R.string.settings_contrast, appSettings.imageContrast), style = MaterialTheme.typography.bodyMedium)
                AccentSlider(value = appSettings.imageContrast, onValueChange = viewModel::setImageContrast, valueRange = 0.5f..1.5f)
            }
        }
    }
}

@Composable
private fun ReaderPageSlot(
    pageNumber: Int,
    pages: Map<Int, GalleryPage>,
    onResolve: (GalleryPage) -> Unit,
    failedImagePages: Set<Int>,
    onRetryImage: (GalleryPage) -> Unit,
    saturation: Float,
    contrast: Float,
    offlineOnly: Boolean = false,
    onBack: () -> Unit = {},
    onToggleControls: () -> Unit = {},
    onTap: ((Float) -> Unit)? = null,
    onImageSize: ((Int, Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val page = pages[pageNumber]
    if (page == null && offlineOnly) {
        Column(modifier = modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(stringResource(R.string.reader_page_not_downloaded), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.reader_back_to_downloads))
            }
        }
    } else if (page == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.primary)
        }
    } else {
        Box(modifier = modifier) {
            ZoomablePage(
                page = page,
                modifier = Modifier.fillMaxSize(),
                onImageSize = onImageSize,
                saturation = saturation,
                contrast = contrast,
                onTap = { fraction -> if (onTap != null) onTap(fraction) else onToggleControls() }
            )
            if (page.pageNumber in failedImagePages) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Text(stringResource(R.string.reader_image_resolve_error), color = MaterialTheme.colorScheme.onErrorContainer)
                        TextButton(onClick = { onRetryImage(page) }) { Text(stringResource(R.string.reader_retry_image)) }
                    }
                }
            }
        }
        LaunchedEffect(page) { onResolve(page) }
    }
}
