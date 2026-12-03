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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.GallerySummary
import java.util.Locale

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun GalleryCard(
    summary: GallerySummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val canShare = sharedTransitionScope != null && animatedVisibilityScope != null

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(168.dp),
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

            var coverLoading by remember(summary.coverUrl) { mutableStateOf(true) }
            Box(
                modifier = coverModifier.placeholderShimmer(
                    visible = coverLoading,
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                AsyncImage(
                    model = summary.coverUrl,
                    contentDescription = stringResource(R.string.cd_cover, summary.title),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    onLoading = { coverLoading = true },
                    onSuccess = { coverLoading = false },
                    onError = { coverLoading = false }
                )
            }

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
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(
                        text = summary.category.displayLabel(),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (summary.language.isNotBlank()) Text(
                    text = summary.language,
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
    onLongClick: (() -> Unit)? = null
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

        var coverLoading by remember(summary.coverUrl) { mutableStateOf(true) }
        Box(modifier = coverModifier.placeholderShimmer(
            visible = coverLoading,
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant
        )) {
            AsyncImage(
                model = summary.coverUrl,
                contentDescription = stringResource(R.string.cd_cover, summary.title),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onLoading = { coverLoading = true },
                onSuccess = { coverLoading = false },
                onError = { coverLoading = false }
            )
        }
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = summary.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                Text(summary.category.displayLabel(), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
            if (summary.language.isNotBlank()) Text(summary.language, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            else Box(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.page_count_short, summary.pageCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Star, contentDescription = stringResource(R.string.cd_rating), tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
                Text(String.format(Locale.getDefault(), "%.2f", summary.rating), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 3.dp))
                Text(summary.postedAt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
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
