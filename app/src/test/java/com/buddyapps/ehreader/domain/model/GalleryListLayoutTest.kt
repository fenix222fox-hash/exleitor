package com.buddyapps.ehreader.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class GalleryListLayoutTest {
    @Test fun compactModeUsesEHentaiCompactInlineValue() {
        assertEquals("dm_l", GalleryListLayout.COMPACT.inlineSet)
    }

    @Test fun extendedModeUsesEHentaiExtendedInlineValue() {
        assertEquals("dm_e", GalleryListLayout.EXTENDED.inlineSet)
    }
}
