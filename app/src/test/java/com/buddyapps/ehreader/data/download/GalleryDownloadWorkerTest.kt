package com.buddyapps.ehreader.data.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GalleryDownloadWorkerTest {

    @Test
    fun parsesContentRangeStart() {
        assertEquals(123L, GalleryDownloadWorker.parseContentRangeStart("bytes 123-456/789"))
        assertEquals(0L, GalleryDownloadWorker.parseContentRangeStart("bytes 0-99/*"))
        assertEquals(456L, GalleryDownloadWorker.parseContentRangeStart(" Bytes 456-789/1000 "))
    }

    @Test
    fun rejectsInvalidContentRange() {
        assertNull(GalleryDownloadWorker.parseContentRangeStart(null))
        assertNull(GalleryDownloadWorker.parseContentRangeStart(""))
        assertNull(GalleryDownloadWorker.parseContentRangeStart("bytes */789"))
        assertNull(GalleryDownloadWorker.parseContentRangeStart("items 0-99/100"))
    }
}
