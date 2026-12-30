package com.buddyapps.ehreader.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.buddyapps.ehreader.R
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun LoadMoreWhenNearEnd(
    gridState: LazyGridState,
    enabled: Boolean,
    onLoadMore: () -> Unit
) {
    LaunchedEffect(gridState, enabled) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last to info.totalItemsCount
        }.distinctUntilChanged().collect { (last, total) ->
            if (enabled && total > 0 && last >= total - 4) onLoadMore()
        }
    }
}

@Composable
fun LoadMoreWhenNearEnd(
    listState: LazyListState,
    enabled: Boolean,
    onLoadMore: () -> Unit
) {
    LaunchedEffect(listState, enabled) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last to info.totalItemsCount
        }.distinctUntilChanged().collect { (last, total) ->
            if (enabled && total > 0 && last >= total - 4) onLoadMore()
        }
    }
}

@Composable
fun LoadMoreFooter(
    isLoading: Boolean,
    errorMessage: String?,
    showEnd: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        isLoading -> Column(
            modifier = modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
        }
        !errorMessage.isNullOrBlank() -> Column(
            modifier = modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(errorMessage, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
        showEnd -> Text(
            stringResource(R.string.end_of_list),
            modifier = modifier.fillMaxWidth().padding(16.dp),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
