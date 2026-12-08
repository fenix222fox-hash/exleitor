package com.buddyapps.ehreader.ui.gallery

import androidx.compose.foundation.ExperimentalFoundationApi
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.GalleryDetail
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.ui.common.UiStateContent
import com.buddyapps.ehreader.ui.common.displayLabel
import com.buddyapps.ehreader.ui.common.placeholderShimmer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryDetailScreen(
    gid: Long,
    token: String,
    sourceSite: SourceSite = SourceSite.E_HENTAI,
    onBack: () -> Unit,
    onOpenReader: (Long, String, String, Int, Int, SourceSite) -> Unit,
    onSearchByTag: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: GalleryDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()
    val downloaded by viewModel.download.collectAsStateWithLifecycle()
    val downloadBytes by viewModel.downloadBytes.collectAsStateWithLifecycle()
    val previews by viewModel.previewPages.collectAsStateWithLifecycle()
    LaunchedEffect(downloaded?.status) {
        if (downloaded?.status == com.buddyapps.ehreader.domain.model.DownloadStatus.COMPLETED) viewModel.refreshDownloadBytes()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(viewModel, context) {
        viewModel.messages.collect { messageRes -> snackbarHostState.showSnackbar(context.getString(messageRes)) }
    }

    LaunchedEffect(viewModel.searchTag) {
        viewModel.searchTag.collect { tag ->
            onSearchByTag(tag)
        }
    }

    LaunchedEffect(gid, token, sourceSite) {
        viewModel.loadGallery(gid, token, sourceSite)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.detail_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                    IconButton(
                        onClick = viewModel::toggleFavorite,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = stringResource(
                                if (isFavorite) R.string.cd_unfavorite else R.string.cd_favorite
                            ),
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            BottomAppBar {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val detail = (state as? com.buddyapps.ehreader.domain.model.UiState.Success<GalleryDetail>)?.data
                    val status = downloaded?.status
                    val isDownloading = status == com.buddyapps.ehreader.domain.model.DownloadStatus.DOWNLOADING ||
                        status == com.buddyapps.ehreader.domain.model.DownloadStatus.QUEUED
                    val isCompleted = status == com.buddyapps.ehreader.domain.model.DownloadStatus.COMPLETED

                    Button(
                        onClick = { detail?.let { d ->
                            onOpenReader(d.gid, d.token, d.title, 1, d.pageCount, d.sourceSite)
                        } },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.detail_open))
                    }
                    Button(
                        onClick = viewModel::download,
                        enabled = detail != null,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(when {
                            isDownloading -> stringResource(R.string.detail_downloading, downloaded?.downloadedPages ?: 0, downloaded?.pageCount ?: 0)
                            isCompleted -> stringResource(R.string.detail_downloaded_size, downloadBytes / (1024f * 1024f))
                            status == com.buddyapps.ehreader.domain.model.DownloadStatus.PAUSED -> stringResource(R.string.detail_download_paused)
                            else -> stringResource(R.string.detail_download)
                        })
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            UiStateContent(state = state, onRetry = viewModel::load) { detail ->
                DetailContent(
                    detail = detail,
                    isFavorite = isFavorite,
                    onContinueReading = {
                        viewModel.continueReading { page ->
                            onOpenReader(detail.gid, detail.token, detail.title, page.coerceIn(1, detail.pageCount.coerceAtLeast(1)), detail.pageCount, detail.sourceSite)
                        }
                    },
                    onOpenBrowser = {
                        val url = Uri.parse("https://${detail.sourceSite.host}/g/${detail.gid}/${detail.token}/")
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url)) }
                    },
                    onDownload = viewModel::download,
                    onFavorite = viewModel::toggleFavorite,
                    onSearchByTag = onSearchByTag,
                    downloadState = downloaded,
                    downloadBytes = downloadBytes,
                    previews = previews,
                    onOpenPage = { page -> onOpenReader(detail.gid, detail.token, detail.title, page, detail.pageCount, detail.sourceSite) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DetailContent(
    detail: GalleryDetail,
    isFavorite: Boolean,
    onContinueReading: () -> Unit,
    onOpenBrowser: () -> Unit,
    onDownload: () -> Unit,
    onFavorite: () -> Unit,
    onSearchByTag: (String) -> Unit,
    downloadState: com.buddyapps.ehreader.domain.model.DownloadedGallery?,
    downloadBytes: Long,
    previews: List<com.buddyapps.ehreader.domain.model.GalleryPage>,
    onOpenPage: (Int) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Cabeçalho compacto: capa pequena à esquerda, título/meta ao lado.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.Top
        ) {
            val coverModifier = Modifier
                .size(100.dp)
                .aspectRatio(0.8f)
                .clip(MaterialTheme.shapes.extraLarge)

            var coverLoading by remember(detail.coverUrl) { mutableStateOf(true) }
            Box(modifier = coverModifier.placeholderShimmer(
                visible = coverLoading,
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceVariant
            )) {
                AsyncImage(
                    model = detail.coverUrl,
                    contentDescription = stringResource(R.string.cd_cover, detail.title),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    onLoading = { coverLoading = true },
                    onSuccess = { coverLoading = false },
                    onError = { coverLoading = false }
                )
            }

            Column(modifier = Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = detail.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (detail.subtitle.isNotBlank()) {
                    Text(
                        text = detail.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${detail.uploader} · ${relativeDate(detail.postedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.detail_pages, detail.pageCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Linha de ações em ícones.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(if (isFavorite) R.string.cd_unfavorite else R.string.cd_favorite),
                    tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onContinueReading) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.cd_continue_reading),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onOpenBrowser) {
                Icon(
                    imageVector = Icons.Filled.OpenInBrowser,
                    contentDescription = stringResource(R.string.cd_open_browser),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Chips de categoria e idioma.
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = {},
                enabled = false,
                label = { Text(detail.category.displayLabel(), style = MaterialTheme.typography.labelSmall) }
            )
            if (detail.language.isNotBlank()) {
                AssistChip(
                    onClick = {},
                    enabled = false,
                    label = { Text(detail.language, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        // Metadados em grade de duas colunas.
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { DetailMetaItem(R.string.detail_language, detail.language) }
                item { DetailMetaItem(R.string.detail_uploader, detail.uploader) }
                item { DetailMetaItem(R.string.detail_posted, relativeDate(detail.postedAt)) }
                item { DetailMetaItem(R.string.detail_favorites_count, detail.favoriteCount.toString()) }
                item { DetailMetaItem(R.string.detail_file_size, detail.fileSize) }
                item { DetailMetaItem(R.string.detail_page_count_label, detail.pageCount.toString()) }
            }
        }

        // Pré-visualizações de página.
        if (previews.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(stringResource(R.string.detail_page_previews), style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    lazyItems(previews.take(20), key = { it.pageNumber }) { page ->
                        androidx.compose.material3.Surface(
                            modifier = Modifier.size(width = 82.dp, height = 112.dp).clickable { onOpenPage(page.pageNumber) },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            AsyncImage(
                                model = page.thumbnailUrl,
                                contentDescription = stringResource(R.string.reader_page_indicator, page.pageNumber, detail.pageCount),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        // Tags clicáveis (namespace + valor).
        if (detail.tags.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(stringResource(R.string.detail_tags), style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    detail.tags.forEach { tag ->
                        val parts = tag.fullTag.split(":", limit = 2)
                        val namespace = parts.getOrNull(0)
                        val value = parts.getOrNull(1)
                        if (namespace?.isNotBlank() == true && value?.isNotBlank() == true) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AssistChip(
                                    onClick = {},
                                    enabled = false,
                                    label = { Text(namespace + ":", style = MaterialTheme.typography.labelSmall) }
                                )
                                AssistChip(
                                    onClick = { onSearchByTag(tag.fullTag) },
                                    label = { Text(value, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        } else {
                            AssistChip(
                                onClick = { onSearchByTag(tag.fullTag) },
                                label = { Text(tag.fullTag, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetaItem(labelRes: Int, value: String) {
    if (value.isBlank()) return
    Column {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Formata a data de publicação (mostra a original se não puder parsear). */
@Composable
private fun relativeDate(postedAt: String): String {
    if (postedAt.isBlank()) return postedAt
    val context = androidx.compose.ui.platform.LocalContext.current
    return try {
        val millis = java.lang.Long.parseLong(postedAt)
        android.text.format.DateFormat.getDateFormat(context).format(java.util.Date(millis))
    } catch (_: NumberFormatException) {
        postedAt
    }
}
