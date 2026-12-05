package com.buddyapps.ehreader.ui.gallery

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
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
import androidx.compose.foundation.BorderStroke
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.GalleryDetail
import com.buddyapps.ehreader.ui.common.UiStateContent
import com.buddyapps.ehreader.ui.common.displayLabel
import com.buddyapps.ehreader.ui.common.placeholderShimmer

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun GalleryDetailScreen(
    onBack: () -> Unit,
    onOpenReader: (Long, String, String, Int, Int) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    modifier: Modifier = Modifier,
    viewModel: GalleryDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()
    val downloaded by viewModel.download.collectAsStateWithLifecycle()
    val downloadBytes by viewModel.downloadBytes.collectAsStateWithLifecycle()
    val previews by viewModel.previewPages.collectAsStateWithLifecycle()
    LaunchedEffect(downloaded?.downloadedPages, downloaded?.status) { viewModel.refreshDownloadBytes() }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(viewModel, context) {
        viewModel.messages.collect { messageRes -> snackbarHostState.showSnackbar(context.getString(messageRes)) }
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
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            UiStateContent(state = state, onRetry = viewModel::load) { detail ->
                DetailContent(
                    detail = detail,
                    isFavorite = isFavorite,
                    onOpen = {
                        onOpenReader(
                            detail.gid,
                            detail.token,
                            detail.title,
                            1,
                            detail.pageCount
                        )
                    },
                    onDownload = viewModel::download,
                    onFavorite = viewModel::toggleFavorite,
                    downloadState = downloaded,
                    downloadBytes = downloadBytes,
                    previews = previews,
                    onOpenPage = { page -> onOpenReader(detail.gid, detail.token, detail.title, page, detail.pageCount) },
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope
                )
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun DetailContent(
    detail: GalleryDetail,
    isFavorite: Boolean,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    onFavorite: () -> Unit,
    downloadState: com.buddyapps.ehreader.domain.model.DownloadedGallery?,
    downloadBytes: Long,
    previews: List<com.buddyapps.ehreader.domain.model.GalleryPage>,
    onOpenPage: (Int) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            val coverBase = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(MaterialTheme.shapes.extraLarge)

            val coverModifier = with(sharedTransitionScope) {
                with(animatedVisibilityScope) {
                    coverBase.sharedElement(
                        rememberSharedContentState(key = "cover-${detail.gid}"),
                        animatedVisibilityScope = this
                    )
                }
            }

            var coverLoading by remember(detail.coverUrl) { mutableStateOf(true) }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Box(
                    modifier = coverModifier.placeholderShimmer(
                        visible = coverLoading,
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    )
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
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val titleModifier = with(sharedTransitionScope) {
                        with(animatedVisibilityScope) {
                            Modifier.fillMaxWidth().sharedElement(
                                rememberSharedContentState(key = "title-${detail.gid}"),
                                animatedVisibilityScope = this
                            )
                        }
                    }
                    Text(detail.title, style = MaterialTheme.typography.titleLarge, modifier = titleModifier)
                    if (detail.subtitle.isNotBlank()) Text(detail.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AssistChip(onClick = {}, enabled = false, label = { Text(detail.category.displayLabel(), style = MaterialTheme.typography.labelSmall) })
                        Text(stringResource(R.string.detail_pages, detail.pageCount), style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.CenterVertically))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Star, contentDescription = stringResource(R.string.cd_rating), tint = MaterialTheme.colorScheme.tertiary)
                            Text(stringResource(R.string.detail_rating_value, detail.rating, detail.ratingCount), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    DetailRow(R.string.detail_language, detail.language)
                    DetailRow(R.string.detail_uploader, detail.uploader)
                    DetailRow(R.string.detail_posted, detail.postedAt)
                    DetailRow(R.string.detail_favorites_count, detail.favoriteCount.toString())
                    DetailRow(R.string.detail_file_size, detail.fileSize)
                }
            }
        }

        if (previews.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.detail_page_previews), style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        lazyItems(previews.take(20), key = { it.pageNumber }) { page ->
                            androidx.compose.material3.Surface(
                                modifier = Modifier.size(width = 82.dp, height = 112.dp).clickable { onOpenPage(page.pageNumber) },
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                AsyncImage(model = page.thumbnailUrl, contentDescription = stringResource(R.string.reader_page_indicator, page.pageNumber, detail.pageCount), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }
                    }
                }
            }
        }

        if (detail.tags.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.detail_tags), style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        detail.tags.forEach { tag ->
                            androidx.compose.material3.Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = tag.fullTag,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpen,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.detail_open))
                }
                OutlinedButton(
                    onClick = onDownload,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(when (downloadState?.status) {
                        com.buddyapps.ehreader.domain.model.DownloadStatus.DOWNLOADING,
                        com.buddyapps.ehreader.domain.model.DownloadStatus.QUEUED -> stringResource(R.string.detail_downloading, downloadState.downloadedPages, downloadState.pageCount)
                        com.buddyapps.ehreader.domain.model.DownloadStatus.COMPLETED -> stringResource(R.string.detail_downloaded_size, downloadBytes / (1024f * 1024f))
                        com.buddyapps.ehreader.domain.model.DownloadStatus.PAUSED -> stringResource(R.string.detail_download_paused)
                        else -> stringResource(R.string.detail_download)
                    })
                }
            }
            if (downloadState != null && downloadState.pageCount > 0) {
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { (downloadState.downloadedPages.toFloat() / downloadState.pageCount).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            OutlinedButton(
                onClick = onFavorite,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = null
                )
                Text(
                    text = stringResource(if (isFavorite) R.string.detail_unfavorite else R.string.detail_favorite),
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun DetailRow(labelRes: Int, value: String) {
    if (value.isBlank()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
    }
}
