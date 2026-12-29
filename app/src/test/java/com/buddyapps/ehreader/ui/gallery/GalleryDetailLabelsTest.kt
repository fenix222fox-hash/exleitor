package com.buddyapps.ehreader.ui.gallery

import com.buddyapps.ehreader.domain.model.DownloadStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryDetailLabelsTest {
    @Test
    fun readButtonSaysContinueOnlyAfterFirstPage() {
        assertFalse(galleryReadUsesContinue(1))
        assertTrue(galleryReadUsesContinue(2))
    }

    @Test
    fun downloadPercentStaysInRange() {
        assertEquals(0, downloadProgressPercent(0, 0))
        assertEquals(50, downloadProgressPercent(10, 20))
        assertEquals(100, downloadProgressPercent(30, 20))
    }

    @Test
    fun downloadButtonFollowsStatus() {
        assertEquals(DownloadButtonKind.IDLE, downloadButtonKind(null))
        assertEquals(DownloadButtonKind.QUEUED, downloadButtonKind(DownloadStatus.QUEUED))
        assertEquals(DownloadButtonKind.DOWNLOADING, downloadButtonKind(DownloadStatus.DOWNLOADING))
        assertEquals(DownloadButtonKind.PAUSED, downloadButtonKind(DownloadStatus.PAUSED))
        assertEquals(DownloadButtonKind.COMPLETED, downloadButtonKind(DownloadStatus.COMPLETED))
    }
}
