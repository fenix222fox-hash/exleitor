package com.buddyapps.ehreader.ui.gallery

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import com.buddyapps.ehreader.domain.model.DownloadStatus
import com.buddyapps.ehreader.domain.model.DownloadedGallery
import com.buddyapps.ehreader.domain.model.GalleryDetail
import com.buddyapps.ehreader.domain.model.GalleryPage
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.model.UiState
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
    val lastReadPage by viewModel.lastReadPage.collectAsStateWithLifecycle()
    val previews by viewModel.previewPages.collectAsStateWithLifecycle()
    LaunchedEffect(downloaded?.status) {
        if (downloaded?.status == DownloadStatus.COMPLETED) viewModel.refreshDownloadBytes()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(viewModel, context) {
        viewModel.messages.collect { messageRes -> snackbarHostState.showSnackbar(context.getString(messageRes)) }
    }
    LaunchedEffect(viewModel.searchTag) {
        viewModel.searchTag.collect(onSearchByTag)
    }
    LaunchedEffect(gid, token, sourceSite) {
        viewModel.loadGallery(gid, token, sourceSite)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.detail_title), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::toggleFavorite, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = stringResource(if (isFavorite) R.string.cd_unfavorite else R.string.cd_favorite),
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            val detail = (state as? UiState.Success<GalleryDetail>)?.data
            BottomAppBar {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            detail?.let { d ->
                                onOpenReader(d.gid, d.token, d.title, lastReadPage.coerceIn(1, d.pageCount.coerceAtLeast(1)), d.pageCount, d.sourceSite)
                            }
                        },
                        enabled = detail != null,
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Text(
                            stringResource(R.string.detail_continue_page, lastReadPage),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = viewModel::download,
                        enabled = detail != null,
                        modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Filled.DownloadForOffline, contentDescription = null)
                        Text(
                            text = when (downloaded?.status) {
                                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> stringResource(R.string.detail_downloading, downloaded?.downloadedPages ?: 0, downloaded?.pageCount ?: 0)
                                DownloadStatus.COMPLETED -> stringResource(R.string.detail_downloaded_size, downloadBytes / (1024f * 1024f))
                                DownloadStatus.PAUSED -> stringResource(R.string.detail_download_paused)
                                else -> stringResource(R.string.detail_download)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 4.dp)
                        )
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
                        onOpenReader(detail.gid, detail.token, detail.title, lastReadPage.coerceIn(1, detail.pageCount.coerceAtLeast(1)), detail.pageCount, detail.sourceSite)
                    },
                    onOpenBrowser = {
                        val url = Uri.parse("https://${detail.sourceSite.host}/g/${detail.gid}/${detail.token}/")
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url)) }
                    },
                    onShare = {
                        val url = "https://${detail.sourceSite.host}/g/${detail.gid}/${detail.token}/"
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, detail.title)
                            putExtra(Intent.EXTRA_TEXT, url)
                        }
                        runCatching { context.startActivity(Intent.createChooser(intent, context.getString(R.string.detail_share))) }
                    },
                    onDownload = viewModel::download,
                    onFavorite = viewModel::toggleFavorite,
                    onSearchByTag = onSearchByTag,
                    downloadState = downloaded,
                    downloadBytes = downloadBytes,
                    previews = previews,
                    lastReadPage = lastReadPage,
                    onOpenPage = { page -> onOpenReader(detail.gid, detail.token, detail.title, page, detail.pageCount, detail.sourceSite) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun DetailContent(
    detail: GalleryDetail,
    isFavorite: Boolean,
    onContinueReading: () -> Unit,
    onOpenBrowser: () -> Unit,
    onShare: () -> Unit,
    onDownload: () -> Unit,
    onFavorite: () -> Unit,
    onSearchByTag: (String) -> Unit,
    downloadState: DownloadedGallery?,
    downloadBytes: Long,
    previews: List<GalleryPage>,
    lastReadPage: Int,
    onOpenPage: (Int) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        var coverLoading by remember(detail.coverUrl) { mutableStateOf(true) }
                        Box(
                            modifier = Modifier.size(width = 92.dp, height = 132.dp)
                                .clip(MaterialTheme.shapes.large)
                                .placeholderShimmer(visible = coverLoading, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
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
                        Column(
                            modifier = Modifier.weight(1f).padding(start = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text(detail.title, style = MaterialTheme.typography.titleMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            if (detail.subtitle.isNotBlank()) {
                                Text(detail.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                text = listOf(detail.uploader, relativeDate(detail.postedAt)).filter(String::isNotBlank).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DetailAction(
                            modifier = Modifier.weight(1f),
                            icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            label = stringResource(if (isFavorite) R.string.detail_unfavorite else R.string.detail_favorite),
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            onClick = onFavorite
                        )
                        val downloadLabel = when (downloadState?.status) {
                            DownloadStatus.COMPLETED -> stringResource(R.string.detail_downloaded_short)
                            DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> stringResource(R.string.detail_downloading_short)
                            DownloadStatus.PAUSED -> stringResource(R.string.detail_download_paused)
                            else -> stringResource(R.string.detail_download)
                        }
                        DetailAction(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Filled.DownloadForOffline,
                            label = downloadLabel,
                            onClick = onDownload
                        )
                        DetailAction(modifier = Modifier.weight(1f), icon = Icons.Filled.OpenInBrowser, label = stringResource(R.string.detail_open_browser), onClick = onOpenBrowser)
                        DetailAction(modifier = Modifier.weight(1f), icon = Icons.Filled.Share, label = stringResource(R.string.detail_share), onClick = onShare)
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DetailStat(R.string.detail_page_count_label, detail.pageCount.toString(), Modifier.weight(1f))
                    DetailStat(R.string.detail_file_size_short, detail.fileSize.ifBlank { "—" }, Modifier.weight(1.1f))
                    DetailStat(R.string.detail_language, detail.language.ifBlank { "—" }, Modifier.weight(1f))
                    DetailStat(R.string.detail_rating, stringResource(R.string.detail_rating_compact, detail.rating), Modifier.weight(0.9f))
                }
            }
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(onClick = {}, enabled = false, label = { Text(detail.category.displayLabel()) })
                if (detail.language.isNotBlank()) AssistChip(onClick = {}, enabled = false, label = { Text(detail.language) })
            }
        }

        if (detail.tags.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.detail_tags), style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        detail.tags.forEach { tag ->
                            AssistChip(
                                onClick = { onSearchByTag(tag.fullTag) },
                                label = { Text(tag.fullTag, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
            }
        }

        if (previews.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.detail_page_previews), style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        lazyItems(previews.take(4), key = { it.pageNumber }) { page ->
                            Surface(
                                modifier = Modifier.size(width = 92.dp, height = 132.dp).clickable { onOpenPage(page.pageNumber) },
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
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onContinueReading),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        stringResource(R.string.detail_last_read_page, lastReadPage.coerceIn(1, detail.pageCount.coerceAtLeast(1)), detail.pageCount),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(stringResource(R.string.detail_continue), color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 10.dp))
                }
            }
        }
    }
}

@Composable
private fun DetailAction(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DetailStat(labelRes: Int, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(horizontal = 3.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(labelRes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
