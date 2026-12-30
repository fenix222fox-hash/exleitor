package com.buddyapps.ehreader.data.popular

import com.buddyapps.ehreader.domain.model.EhCategory
import com.buddyapps.ehreader.domain.model.GallerySummary
import com.buddyapps.ehreader.domain.model.SourceSite
import org.junit.Assert.assertEquals
import org.junit.Test

class PopularListCacheTest {
    @Test
    fun roundTripKeepsTheLastPopularList() {
        val items = listOf(
            GallerySummary(
                gid = 42,
                token = "abc",
                title = "Cached gallery",
                coverUrl = "https://ehgt.org/cover.jpg",
                category = EhCategory.MANGA,
                uploader = "uploader",
                rating = 4.5f,
                pageCount = 20,
                postedAt = "2026-12-30 12:00",
                language = "portuguese",
                sourceSite = SourceSite.E_HENTAI,
                fileSize = "12 MB"
            )
        )
        val restored = PopularListCache.decode(PopularListCache.encode(items))
        assertEquals(items, restored)
    }
}
