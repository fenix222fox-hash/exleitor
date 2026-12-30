package com.buddyapps.ehreader.ui.gallery

import com.buddyapps.ehreader.domain.model.GalleryTag
import org.junit.Assert.assertEquals
import org.junit.Test

class TagSearchQueryTest {
    @Test
    fun combinesSelectedTagsWithExactNamespaceSyntax() {
        val query = combinedTagSearchQuery(
            listOf(
                GalleryTag("artist", "some artist"),
                GalleryTag("parody", "original"),
                GalleryTag("misc", "full color")
            )
        )
        assertEquals(
            "artist:\"some artist$\" parody:\"original$\" \"full color$\"",
            query
        )
    }
}
