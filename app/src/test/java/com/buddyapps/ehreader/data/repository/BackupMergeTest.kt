package com.buddyapps.ehreader.data.repository

import com.buddyapps.ehreader.data.local.GalleryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupMergeTest {
    @Test
    fun keepsLocalFavoriteAndNewerProgress() {
        val local = gallery(favorite = true, page = 8, readAt = 50, cover = "https://ehgt.org/local.jpg")
        val imported = gallery(favorite = false, page = 2, readAt = 10, cover = "https://evil.example/cover.jpg")
        val merged = BackupMerge.merge(local, imported)
        assertTrue(merged.isFavorite)
        assertEquals(8, merged.lastReadPage)
        assertEquals(50, merged.lastReadAt)
        assertEquals("https://ehgt.org/local.jpg", merged.coverUrl)
    }

    @Test
    fun acceptsImportedFavoriteAndNewerProgress() {
        val local = gallery(favorite = false, page = 1, readAt = 5, cover = "")
        val imported = gallery(favorite = true, page = 4, readAt = 20, cover = "https://s.exhentai.org/t/cover.jpg")
        val merged = BackupMerge.merge(local, imported)
        assertTrue(merged.isFavorite)
        assertEquals(4, merged.lastReadPage)
        assertEquals("https://s.exhentai.org/t/cover.jpg", merged.coverUrl)
    }

    @Test
    fun rejectsUnsafeCoverHosts() {
        assertEquals("", BackupMerge.sanitizedCoverUrl("https://evil.example/a.jpg"))
        assertEquals("", BackupMerge.sanitizedCoverUrl("http://ehgt.org/a.jpg"))
        assertEquals("https://ehgt.org/a.jpg", BackupMerge.sanitizedCoverUrl("https://ehgt.org/a.jpg"))
        assertFalse(BackupMerge.sanitizedCoverUrl("https://e-hentai.org.evil.example/a.jpg").isNotBlank())
    }

    private fun gallery(favorite: Boolean, page: Int, readAt: Long, cover: String) = GalleryEntity(
        gid = 1L,
        token = "abc",
        title = "Title",
        subtitle = "",
        coverUrl = cover,
        category = "MANGA",
        uploader = "",
        rating = 0f,
        pageCount = 10,
        postedAt = "",
        language = "",
        fileSize = "",
        sourceSite = "E_HENTAI",
        isFavorite = favorite,
        favoritedAt = if (favorite) readAt else 0L,
        lastReadPage = page,
        lastReadAt = readAt
    )
}
