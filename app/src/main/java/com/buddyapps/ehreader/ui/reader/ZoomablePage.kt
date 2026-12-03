package com.buddyapps.ehreader.ui.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import android.net.Uri
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.buddyapps.ehreader.R
import com.buddyapps.ehreader.domain.model.GalleryPage
import java.io.File
import kotlin.math.hypot

/** Página do leitor com zoom por pinça e duplo toque, pan e reset. */
@Composable
fun ZoomablePage(
    page: GalleryPage,
    modifier: Modifier = Modifier,
    onImageSize: ((width: Int, height: Int) -> Unit)? = null,
    saturation: Float = 1f,
    contrast: Float = 1f
) {
    var scale by remember(page.pageNumber) { mutableFloatStateOf(1f) }
    var offset by remember(page.pageNumber) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .clipToBounds()
            .pointerInput(page.pageNumber) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val pointers = mutableMapOf<PointerId, Offset>()
                    var previousCentroid: Offset? = null
                    var previousDistance = 0f
                    var zoomFactor = 1f
                    var pan = Offset.Zero

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val active = event.changes.filter { it.pressed }
                        active.forEach { pointers[it.id] = it.position }
                        event.changes.filter { !it.pressed }.forEach { pointers.remove(it.id) }

                        when {
                            pointers.size >= 2 -> {
                                // Pinça: pertence ao zoom, não ao pager.
                                val first = pointers.values.elementAt(0)
                                val second = pointers.values.elementAt(1)
                                val centroid = Offset(
                                    (first.x + second.x) / 2f,
                                    (first.y + second.y) / 2f
                                )
                                val distance = hypot(first.x - second.x, first.y - second.y)
                                if (previousDistance > 0f && distance > 0f) {
                                    zoomFactor *= distance / previousDistance
                                }
                                previousCentroid?.let { pan += centroid - it }
                                previousCentroid = centroid
                                previousDistance = distance
                                active.forEach { it.consume() }
                            }

                            pointers.size == 1 && scale > 1f -> {
                                // Pan apenas quando ampliado; o pager não disputa o gesto.
                                val current = pointers.values.first()
                                previousCentroid?.let { pan += current - it }
                                previousCentroid = current
                                previousDistance = 0f
                                active.forEach { it.consume() }
                            }

                            else -> {
                                // Um dedo sem zoom: não consumir, o HorizontalPager
                                // continua sendo o dono do arrasto horizontal.
                                previousCentroid = pointers.values.firstOrNull()
                                previousDistance = 0f
                            }
                        }

                        if (active.isEmpty()) break
                    }

                    val nextScale = (scale * zoomFactor).coerceIn(1f, 5f)
                    scale = nextScale
                    if (nextScale <= 1f) {
                        offset = Offset.Zero
                    } else {
                        offset += pan
                    }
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
        val imageModel = page.localFilePath?.let { path ->
            if (path.startsWith("content://")) Uri.parse(path) else File(path)
        } ?: page.resolvedImageUrl
            ?: page.thumbnailUrl
        AsyncImage(
            model = imageModel,
            contentDescription = stringResource(R.string.cd_reader_page, page.pageNumber),
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.colorMatrix(readerColorMatrix(saturation, contrast)),
            modifier = Modifier.fillMaxSize(),
            onSuccess = { state ->
                val drawable = state.result.drawable
                if (drawable.intrinsicWidth > 0 && drawable.intrinsicHeight > 0) {
                    onImageSize?.invoke(drawable.intrinsicWidth, drawable.intrinsicHeight)
                }
            }
        )
    }
}

private fun readerColorMatrix(saturation: Float, contrast: Float): ColorMatrix {
    val s = saturation.coerceIn(0f, 2f)
    val c = contrast.coerceIn(0.5f, 1.5f)
    val r = 0.213f * (1 - s); val g = 0.715f * (1 - s); val b = 0.072f * (1 - s)
    return ColorMatrix(floatArrayOf(
        (r + s) * c, g * c, b * c, 0f, 128f * (1 - c),
        r * c, (g + s) * c, b * c, 0f, 128f * (1 - c),
        r * c, g * c, (b + s) * c, 0f, 128f * (1 - c),
        0f, 0f, 0f, 1f, 0f
    ))
}
