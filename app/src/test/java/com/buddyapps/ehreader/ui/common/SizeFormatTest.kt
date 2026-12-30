package com.buddyapps.ehreader.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class SizeFormatTest {
    @Test
    fun formatsGigabytesWithLocaleComma() {
        val bytes = 19437L * 1024L * 1024L
        assertEquals("19,0 GB", formatStorageSize(bytes, Locale("pt", "BR")))
    }

    @Test
    fun keepsMegabytesBelowOneGigabyte() {
        assertEquals("512,0 MB", formatStorageSize(512L * 1024L * 1024L, Locale("pt", "BR")))
    }

    @Test
    fun formatsGallerySizeWithLocaleDecimal() {
        assertEquals("292,3 MiB", formatGalleryFileSize("292.3 MiB", Locale("pt", "BR")))
    }
}
