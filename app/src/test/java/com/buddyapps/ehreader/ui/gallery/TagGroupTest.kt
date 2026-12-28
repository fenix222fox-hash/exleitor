package com.buddyapps.ehreader.ui.gallery

import com.buddyapps.ehreader.domain.model.GalleryTag
import org.junit.Assert.assertEquals
import org.junit.Test

class TagGroupTest {
    @Test
    fun groupsKnownNamespacesAndOther() {
        val grouped = groupTags(
            listOf(
                GalleryTag("female", "glasses"),
                GalleryTag("artist", "bob"),
                GalleryTag("misc", "translated")
            )
        )
        assertEquals(listOf("artist", "female", "other"), grouped.map { it.first })
    }
}
