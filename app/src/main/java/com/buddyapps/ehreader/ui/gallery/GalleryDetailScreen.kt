package com.buddyapps.ehreader.ui.gallery

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.StarHalf
import androidx.compose.material.icons.outlined.StarOutline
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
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
import com.buddyapps.ehreader.ui.common.displayLanguageLabel
import com.buddyapps.ehreader.ui.common.relativePostedAt
import com.buddyapps.ehreader.domain.model.GalleryTag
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
    // selection state lives in the screen so a long-press can combine tags
    modifier: Modifier = Modifier,
    viewModel: GalleryDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()
    val downloaded by viewModel.download.collectAsStateWithLifecycle()
    val downloadBytes by viewModel.downloadBytes.collectAsStateWithLifecycle()
    val lastReadPage by viewModel.lastReadPage.collectAsStateWithLifecycle()
    val previews by viewModel.previewPages.collectAsStateWithLifecycle()
    val previewLoading by viewModel.previewLoading.collectAsStateWithLifecycle()
    val previewError by viewModel.previewError.collectAsStateWithLifecycle()
    val previewHasMore by viewModel.previewHasMore.collectAsStateWithLifecycle()
    val showPreviews by viewModel.showPagePreviews.collectAsStateWithLifecycle()
    val previewSession by viewModel.previewSession.collectAsStateWithLifecycle()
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
    var selectedTagKeys by remember { mutableStateOf(listOf<String>()) }
    val detailForSelection = (state as? UiState.Success<GalleryDetail>)?.data
    val selectedTags = detailForSelection?.tags.orEmpty().filter { it.fullTag in selectedTagKeys }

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
            if (selectedTags.isNotEmpty()) {
                BottomAppBar {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { selectedTagKeys = emptyList() }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.detail_clear_tag_selection))
                        }
                        Button(
                            onClick = {
                                onSearchByTag(combinedTagSearchQuery(selectedTags))
                                selectedTagKeys = emptyList()
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                        ) {
                            Text(stringResource(R.string.detail_search_selected, selectedTags.size))
                        }
                    }
                }
            } else BottomAppBar {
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
                            text = if (galleryReadUsesContinue(lastReadPage)) {
                                stringResource(R.string.detail_continue_page, lastReadPage)
                            } else {
                                stringResource(R.string.detail_read)
                            },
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
                            text = when (downloadButtonKind(downloaded?.status)) {
                                DownloadButtonKind.QUEUED -> stringResource(R.string.detail_download_queued)
                                DownloadButtonKind.DOWNLOADING -> stringResource(
                                    R.string.detail_download_percent,
                                    downloadProgressPercent(downloaded?.downloadedPages ?: 0, downloaded?.pageCount ?: 0)
                                )
                                DownloadButtonKind.PAUSED -> stringResource(R.string.detail_download_paused)
                                DownloadButtonKind.COMPLETED -> stringResource(R.string.detail_downloaded_short)
                                DownloadButtonKind.FAILED -> stringResource(R.string.detail_download_failed)
                                DownloadButtonKind.IDLE -> stringResource(R.string.detail_download)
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
                    onSearchByTag = onSearchByTag,
                    selectedTagKeys = selectedTagKeys,
                    onTagClick = { tag ->
                        if (selectedTagKeys.isEmpty()) onSearchByTag(tag.fullTag)
                        else selectedTagKeys = if (tag.fullTag in selectedTagKeys) selectedTagKeys - tag.fullTag else selectedTagKeys + tag.fullTag
                    },
                    onTagLongPress = { tag ->
                        if (tag.fullTag !in selectedTagKeys) selectedTagKeys = selectedTagKeys + tag.fullTag
                    },
                    previews = previews,
                    showPreviews = showPreviews || previewSession,
                    onLoadPreviews = viewModel::loadPreviewsForThisGallery,
                    previewLoading = previewLoading,
                    previewError = previewError,
                    previewHasMore = previewHasMore,
                    onLoadMorePreviews = viewModel::loadMorePreviews,
                    onRetryPreviews = viewModel::retryPreviews,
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
    onOpenBrowser: () -> Unit,
    onShare: () -> Unit,
    onSearchByTag: (String) -> Unit,
    selectedTagKeys: List<String>,
    onTagClick: (GalleryTag) -> Unit,
    onTagLongPress: (GalleryTag) -> Unit,
    previews: List<GalleryPage>,
    showPreviews: Boolean,
    onLoadPreviews: () -> Unit,
    previewLoading: Boolean,
    previewError: Boolean,
    previewHasMore: Boolean,
    onLoadMorePreviews: () -> Unit,
    onRetryPreviews: () -> Unit,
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
                            modifier = Modifier.size(width = 118.dp, height = 168.dp)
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
                            com.buddyapps.ehreader.ui.common.CategoryBadge(detail.category)
                            if (detail.subtitle.isNotBlank()) {
                                Text(detail.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            if (detail.uploader.isNotBlank()) {
                                Text(
                                    text = detail.uploader,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { onSearchByTag("uploader:${detail.uploader}") }
                                )
                            }
                            PostedDate(detail.postedAt)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DetailAction(icon = Icons.Filled.OpenInBrowser, label = stringResource(R.string.detail_open_site), onClick = onOpenBrowser)
                        DetailAction(icon = Icons.Filled.Share, label = stringResource(R.string.detail_share), onClick = onShare)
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
                    DetailStat(R.string.detail_file_size_short, detail.fileSize.ifBlank { "—" }.let { if (it == "—") it else com.buddyapps.ehreader.ui.common.formatGalleryFileSize(it) }, Modifier.weight(1.1f))
                    DetailStat(R.string.detail_language, detail.language.ifBlank { "—" }.displayLanguageLabel(), Modifier.weight(1f))
                    DetailStat(R.string.detail_favorites_count, detail.favoriteCount.toString(), Modifier.weight(0.9f))
                }
                RatingRow(rating = detail.rating, ratingCount = detail.ratingCount)
            }
        }

        if (detail.tags.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.detail_tags), style = MaterialTheme.typography.titleMedium)
                    groupTags(detail.tags).forEach { (namespace, tags) ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            Text(
                                text = tagGroupLabel(namespace),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(92.dp).padding(top = 10.dp)
                            )
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                tags.forEach { tag ->
                                    val selected = tag.fullTag in selectedTagKeys
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .heightIn(min = 40.dp)
                                            .combinedClickable(
                                                onClick = { onTagClick(tag) },
                                                onLongClick = { onTagLongPress(tag) }
                                            )
                                    ) {
                                        Text(
                                            tag.name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { CommentsSection(detail.comments) }

        if (!showPreviews) {
            item {
                TextButton(onClick = onLoadPreviews, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.detail_load_previews))
                }
            }
        }

        if (showPreviews) {
            item {
                PreviewSection(
                    pageCount = detail.pageCount,
                    previews = previews,
                    loading = previewLoading,
                    error = previewError,
                    hasMore = previewHasMore,
                    onLoadMore = onLoadMorePreviews,
                    onRetry = onRetryPreviews,
                    onOpenPage = onOpenPage
                )
            }
        }
    }
}

@Composable
private fun CommentsSection(comments: List<com.buddyapps.ehreader.domain.model.GalleryComment>) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.detail_comments), style = MaterialTheme.typography.titleMedium)
        if (comments.isEmpty()) {
            Text(stringResource(R.string.detail_comments_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val visible = if (expanded) comments else comments.take(3)
            visible.forEach { comment ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(comment.author, style = MaterialTheme.typography.labelLarge)
                        Text(
                            com.buddyapps.ehreader.ui.common.formatPostedAtLocal(comment.postedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (comment.score.isNotBlank()) {
                            Text(stringResource(R.string.detail_comment_score, comment.score), style = MaterialTheme.typography.labelSmall)
                        }
                        Text(comment.body, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (comments.size > 3) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(stringResource(if (expanded) R.string.detail_comments_hide else R.string.detail_comments_all, comments.size))
                }
            }
        }
    }
}

@Composable
private fun PostedDate(postedAt: String) {
    if (postedAt.isBlank()) return
    Column {
        Text(
            text = relativePostedAt(postedAt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = com.buddyapps.ehreader.ui.common.formatPostedAtLocal(postedAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RatingRow(rating: Float, ratingCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        repeat(5) { index ->
            val threshold = index + 1
            val icon = when {
                rating >= threshold -> Icons.Filled.Star
                rating >= threshold - 0.5f -> Icons.AutoMirrored.Filled.StarHalf
                else -> Icons.Outlined.StarOutline
            }
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
        Text(
            text = stringResource(R.string.detail_rating_value, rating, ratingCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
private fun PreviewSection(
    pageCount: Int,
    previews: List<GalleryPage>,
    loading: Boolean,
    error: Boolean,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onOpenPage: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.detail_page_previews), style = MaterialTheme.typography.titleMedium)
        if (previews.isEmpty() && loading) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
            }
        }
        if (error) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.detail_preview_error),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
        }
        previews.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { page ->
                    PreviewThumb(
                        page = page,
                        pageCount = pageCount,
                        onClick = { onOpenPage(page.pageNumber) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(4 - row.size) { SpacerThumb() }
            }
        }
        if (hasMore && !loading) {
            TextButton(onClick = onLoadMore, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.detail_preview_more))
            }
        } else if (loading && previews.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun PreviewThumb(page: GalleryPage, pageCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var failed by remember(page.thumbnailUrl) { mutableStateOf(false) }
    Surface(
        modifier = modifier.aspectRatio(0.7f).clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Box {
            if (!failed && page.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = page.thumbnailUrl,
                    contentDescription = stringResource(R.string.reader_page_indicator, page.pageNumber, pageCount),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    onError = { failed = true }
                )
            }
            Text(
                text = page.pageNumber.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
            )
        }
    }
}

@Composable
private fun RowScope.SpacerThumb() {
    Spacer(Modifier.weight(1f))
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

@Composable
private fun InfoChip(text: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
    }
}

private val tagGroupOrder = listOf("artist", "group", "parody", "character", "female", "male", "other")

fun groupTags(tags: List<GalleryTag>): List<Pair<String, List<GalleryTag>>> {
    val grouped = tags.groupBy { tag ->
        when (tag.namespace.lowercase()) {
            "artist", "group", "parody", "character", "female", "male" -> tag.namespace.lowercase()
            else -> "other"
        }
    }
    return tagGroupOrder.mapNotNull { key -> grouped[key]?.let { key to it } }
}

@Composable
private fun tagGroupLabel(namespace: String): String = stringResource(
    when (namespace) {
        "artist" -> R.string.tag_group_artist
        "group" -> R.string.tag_group_group
        "parody" -> R.string.tag_group_parody
        "character" -> R.string.tag_group_character
        "female" -> R.string.tag_group_female
        "male" -> R.string.tag_group_male
        else -> R.string.tag_group_other
    }
)
