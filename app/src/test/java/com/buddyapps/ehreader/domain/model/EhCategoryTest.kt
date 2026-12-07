package com.buddyapps.ehreader.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class EhCategoryTest {

    @Test
    fun fromRawAcceptsApiNameAndEnumName() {
        assertEquals(EhCategory.ARTIST_CG, EhCategory.fromRaw("Artist CG"))
        assertEquals(EhCategory.ARTIST_CG, EhCategory.fromRaw("ARTIST_CG"))
        assertEquals(EhCategory.NON_H, EhCategory.fromRaw("Non-H"))
        assertEquals(EhCategory.NON_H, EhCategory.fromRaw("NON_H"))
        assertEquals(EhCategory.MANGA, EhCategory.fromRaw("manga"))
        assertEquals(EhCategory.MISC, EhCategory.fromRaw("unknown"))
    }
}
