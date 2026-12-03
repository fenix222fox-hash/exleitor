package com.buddyapps.ehreader.ui.reader

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.GalleryPage

/** Página do leitor com zoom por pinça e duplo toque, pan e reset. */
@Composable
fun ZoomablePage(
    page: GalleryPage,
    modifier: Modifier = Modifier
) {
    var scale by remember(page.pageNumber) { mutableFloatStateOf(1f) }
    var offset by remember(page.pageNumber) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .clipToBounds()
            .pointerInput(page.pageNumber) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (scale * zoom).coerceIn(1f, 5f)
                    if (nextScale <= 1f) {
                        offset = Offset.Zero
                    } else {
                        offset += pan
                    }
                    scale = nextScale
                }
            }
            .pointerInput(page.pageNumber) {
                detectTapGestures(
                    onDoubleTap = { tap ->
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                            offset = Offset(
                                x = (size.width / 2 - tap.x) * 1.5f,
                                y = (size.height / 2 - tap.y) * 1.5f
                            )
                        }
                    }
                )
            }
            .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                translationX = offset.x,
                translationY = offset.y
            ),
        contentAlignment = Alignment.Center
    ) {
        val imageUrl = page.localFilePath ?: page.resolvedImageUrl ?: page.thumbnailUrl
        AsyncImage(
            model = imageUrl,
            contentDescription = stringResource(R.string.cd_reader_page, page.pageNumber),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}
