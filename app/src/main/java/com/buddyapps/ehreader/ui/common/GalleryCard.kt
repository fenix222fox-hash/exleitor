package com.buddyapps.ehreader.ui.common

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.GallerySummary
import java.util.Locale

@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class)
@Composable
fun GalleryCard(
    summary: GallerySummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onToggleFavorite: (() -> Unit)? = null,
    isFavorite: Boolean = false
) {
    val canShare = sharedTransitionScope != null && animatedVisibilityScope != null

    Card(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 168.dp)
            .combinedClickable(onClick = onClick, onLongClick = { onLongClick?.invoke() }),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            val coverBase = Modifier
                .size(width = 96.dp, height = 128.dp)
                .aspectRatio(3f / 4f)
                .clip(MaterialTheme.shapes.medium)

            val coverModifier = if (canShare) {
                with(sharedTransitionScope!!) {
                    with(animatedVisibilityScope!!) {
                        coverBase.sharedElement(
                            rememberSharedContentState(key = "cover-${summary.gid}"),
                            animatedVisibilityScope = this
                        )
                    }
                }
            } else {
                coverBase
            }

            GalleryCover(summary, coverModifier, MaterialTheme.shapes.medium)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val titleBase = Modifier.fillMaxWidth()
                val titleModifier = if (canShare) {
                    with(sharedTransitionScope!!) {
                        with(animatedVisibilityScope!!) {
                            titleBase.sharedElement(
                                rememberSharedContentState(key = "title-${summary.gid}"),
                                animatedVisibilityScope = this
                            )
                        }
                    }
                } else {
                    titleBase
                }

                Text(
                    text = summary.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = titleModifier
                )
                CategoryBadge(summary.category)
                if (summary.language.isNotBlank()) Text(
                    text = summary.language.displayLanguageLabel(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = stringResource(R.string.cd_rating),
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = String.format(Locale.getDefault(), "%.2f", summary.rating),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    Text(
                        text = stringResource(R.string.page_count_short, summary.pageCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 10.dp)
                    )
                }
                if (summary.tagsPreview.isNotEmpty()) {
                    Text(
                        text = summary.tagsPreview.take(3).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        relativePostedAt(summary.postedAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (onToggleFavorite != null) {
                        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isFavorite) stringResource(R.string.cd_unfavorite) else stringResource(R.string.cd_favorite),
                                tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Versão grade, usada na aba Buscar/Populares quando há muitas capas. */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalFoundationApi::class)
@Composable
fun GalleryTile(
    summary: GallerySummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onLongClick: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    isFavorite: Boolean = false
) {
    val canShare = sharedTransitionScope != null && animatedVisibilityScope != null
    val tileBase = modifier.fillMaxWidth().heightIn(min = 48.dp)

    Card(
        modifier = tileBase.combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        val coverBase = Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 4f)
            .clip(MaterialTheme.shapes.medium)

        val coverModifier = if (canShare) {
            with(sharedTransitionScope!!) {
                with(animatedVisibilityScope!!) {
                    coverBase.sharedElement(
                        rememberSharedContentState(key = "cover-${summary.gid}"),
                        animatedVisibilityScope = this
                    )
                }
            }
        } else {
            coverBase
        }

        GalleryCover(summary, coverModifier, MaterialTheme.shapes.medium)
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = summary.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CategoryBadge(summary.category)
                Text(
                    text = stringResource(R.string.page_count_short, summary.pageCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (summary.language.isNotBlank()) Text(summary.language.displayLanguageLabel(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Star, contentDescription = stringResource(R.string.cd_rating), tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
                Text(String.format(Locale.getDefault(), "%.2f", summary.rating), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 3.dp))
                Text(relativePostedAt(summary.postedAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp).weight(1f))
                if (onToggleFavorite != null) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isFavorite) stringResource(R.string.cd_unfavorite) else stringResource(R.string.cd_favorite),
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GallerySkeletonCard(grid: Boolean, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        if (grid) {
            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(MaterialTheme.shapes.medium).placeholderShimmer(true, MaterialTheme.shapes.medium, MaterialTheme.colorScheme.surfaceVariant))
                Box(Modifier.fillMaxWidth(0.82f).heightIn(min = 16.dp).placeholderShimmer(true, MaterialTheme.shapes.small, MaterialTheme.colorScheme.surfaceVariant))
                Box(Modifier.fillMaxWidth(0.52f).heightIn(min = 12.dp).placeholderShimmer(true, MaterialTheme.shapes.small, MaterialTheme.colorScheme.surfaceVariant))
            }
        } else {
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(width = 96.dp, height = 128.dp).clip(MaterialTheme.shapes.medium).placeholderShimmer(true, MaterialTheme.shapes.medium, MaterialTheme.colorScheme.surfaceVariant))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth().heightIn(min = 20.dp).placeholderShimmer(true, MaterialTheme.shapes.small, MaterialTheme.colorScheme.surfaceVariant))
                    Box(Modifier.fillMaxWidth(0.7f).heightIn(min = 14.dp).placeholderShimmer(true, MaterialTheme.shapes.small, MaterialTheme.colorScheme.surfaceVariant))
                }
            }
        }
    }
}

@Composable
private fun GalleryCover(summary: GallerySummary, modifier: Modifier, shape: androidx.compose.ui.graphics.Shape) {
    val context = LocalContext.current
    var retryCount by remember(summary.coverUrl) { androidx.compose.runtime.mutableIntStateOf(0) }
    var loading by remember(summary.coverUrl) { mutableStateOf(true) }
    var failed by remember(summary.coverUrl) { mutableStateOf(false) }
    val request = remember(summary.coverUrl, retryCount) {
        ImageRequest.Builder(context)
            .data(summary.coverUrl)
            .memoryCacheKey(if (retryCount == 0) summary.coverUrl else "${summary.coverUrl}#retry-$retryCount")
            .diskCacheKey(summary.coverUrl)
            .diskCachePolicy(if (retryCount == 0) CachePolicy.ENABLED else CachePolicy.DISABLED)
            .build()
    }
    Box(modifier.placeholderShimmer(visible = loading, shape = shape, color = MaterialTheme.colorScheme.surfaceVariant)) {
        AsyncImage(
            model = request,
            contentDescription = stringResource(R.string.cd_cover, summary.title),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            onLoading = { loading = true; failed = false },
            onSuccess = { loading = false; failed = false },
            onError = { loading = false; failed = true }
        )
        if (failed) {
            Surface(modifier = Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                IconButton(onClick = { retryCount++; loading = true; failed = false }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.reader_retry_image), tint = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }
    }
}
