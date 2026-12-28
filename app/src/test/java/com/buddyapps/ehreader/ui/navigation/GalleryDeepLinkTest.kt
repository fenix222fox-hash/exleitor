package com.buddyapps.ehreader.ui.navigation

import com.buddyapps.ehreader.domain.model.SourceSite
import org.junit.Assert.assertEquals
import org.junit.Test

class GalleryDeepLinkTest {
    @Test
    fun usesDeepLinkHostOnlyForTheSameGallery() {
        assertEquals(SourceSite.EX_HENTAI, GalleryDeepLink.sourceSite("exhentai.org", 10L, 10L, SourceSite.E_HENTAI))
        assertEquals(SourceSite.E_HENTAI, GalleryDeepLink.sourceSite("exhentai.org", 10L, 11L, SourceSite.E_HENTAI))
        assertEquals(SourceSite.E_HENTAI, GalleryDeepLink.sourceSite(null, null, 10L, SourceSite.E_HENTAI))
    }
}
