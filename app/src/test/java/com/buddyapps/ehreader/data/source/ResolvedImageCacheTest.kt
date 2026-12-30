package com.buddyapps.ehreader.data.source

import com.buddyapps.ehreader.domain.model.GalleryPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResolvedImageCacheTest {
    @Test
    fun clearRemovesResolvedReaderUrls() {
        val cache = ResolvedImageCache()
        cache.put(
            "exhentai.org:/s/token/1-1:token:1:false:normal",
            GalleryPage(
                pageNumber = 1,
                viewerUrl = "https://exhentai.org/s/token/1-1",
                imageToken = "token",
                thumbnailUrl = "https://ehgt.org/thumb.jpg",
                resolvedImageUrl = "https://example.hath.network/h/image.jpg"
            )
        )
        assertEquals(1, cache.size())
        cache.clear()
        assertEquals(0, cache.size())
        assertNull(cache.get("exhentai.org:/s/token/1-1:token:1:false:normal"))
    }
}
