package com.buddyapps.ehreader.data.parser

import com.buddyapps.ehreader.domain.model.EhCategory
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceException
import com.buddyapps.ehreader.domain.model.SourceSite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EHentaiParserTest {

    private val parser = EHentaiParser()

    private fun readFixture(name: String): String {
        val file = File("src/test/resources/fixtures/$name")
        assertTrue("Fixture $name not found", file.exists())
        return file.readText()
    }

    @Test
    fun `parseGalleryList with results returns summaries`() {
        val html = readFixture("gallery_list_with_results.html")
        val result = parser.parseGalleryList(html, SourceSite.E_HENTAI)

        assertFalse(result.items.isEmpty())
        assertEquals(2, result.items.size)

        val first = result.items[0]
        assertEquals(123456L, first.gid)
        assertEquals("abcdef1234", first.token)
        assertEquals("Gallery One Title", first.title)
        assertEquals(12, first.pageCount)
        assertEquals(EhCategory.MISC, first.category)

        val second = result.items[1]
        assertEquals(789012L, second.gid)
        assertEquals("abcdef5678", second.token)
        assertEquals("Gallery Two Title", second.title)
        assertEquals(25, second.pageCount)

        assertNotNull(result.nextCursor)
    }

    @Test
    fun `parseGalleryList empty returns empty list instead of exception`() {
        val html = readFixture("gallery_list_empty.html")
        val result = parser.parseGalleryList(html, SourceSite.E_HENTAI)

        assertTrue(result.items.isEmpty())
        assertNull(result.nextCursor)
        assertFalse(result.hasMore)
    }

    @Test
    fun `parseGalleryList treats no hits found as an empty result`() {
        val html = "<html><body><p>No hits found</p></body></html>"
        val result = parser.parseGalleryList(html, SourceSite.E_HENTAI)
        assertTrue(result.items.isEmpty())
        assertFalse(result.hasMore)
    }

    @Test
    fun `parseGalleryDetail returns full detail`() {
        val html = readFixture("gallery_detail.html")
        val detail = parser.parseGalleryDetail(html, 123456L, "abcdef1234", SourceSite.E_HENTAI)

        assertEquals(123456L, detail.gid)
        assertEquals("abcdef1234", detail.token)
        assertEquals("[iku_1919] Frieren, フリーレン [AI Generated]", detail.title)
        assertEquals("(AI Generated)", detail.subtitle)
        assertEquals("*kaka*", detail.uploader)
        assertEquals("Japanese", detail.language)
        assertEquals("292.3 MiB", detail.fileSize)
        assertEquals(122, detail.pageCount)
        assertEquals(EhCategory.MISC, detail.category)

        assertFalse(detail.tags.isEmpty())
        assertTrue(detail.comments.isEmpty())
    }

    @Test
    fun `parseComments reads author score and body`() {
        val html = """
            <div id="cdiv">
              <div class="c1">
                <div class="c3">Posted on 28 December 2026, 20:43 by: <a href="#">reader</a></div>
                <div class="c4">+4</div>
                <div class="c6">A useful comment</div>
              </div>
            </div>
        """.trimIndent()
        val comments = parser.parseComments(org.jsoup.Jsoup.parse(html))
        assertEquals(1, comments.size)
        assertEquals("reader", comments[0].author)
        assertEquals("+4", comments[0].score)
        assertEquals("A useful comment", comments[0].body)
    }

    @Test
    fun `parseGalleryPageEntries returns pages`() {
        val html = readFixture("gallery_pages.html")
        val batch = parser.parseGalleryPageEntries(html, SourceSite.E_HENTAI)

        assertEquals(20, batch.pages.size)
        assertEquals(1, batch.pages[0].pageNumber)
        assertEquals(20, batch.pages[19].pageNumber)
        assertTrue(batch.pages[0].viewerUrl.contains("/s/abcdef1234/123456-1/"))
        assertEquals("abcdef1234", batch.pages[0].imageToken)
        assertEquals(122, batch.totalPagesFromSummary)
    }

    @Test
    fun `parseReaderPageImage returns resolved image`() {
        val html = readFixture("reader_page.html")
        val page = com.buddyapps.ehreader.domain.model.GalleryPage(
            pageNumber = 1,
            viewerUrl = "https://e-hentai.org/s/abcdef1234/123456-1/",
            imageToken = "abcdef1234",
            thumbnailUrl = "https://example.com/page1.jpg"
        )
        val resolved = parser.parseReaderPageImage(html, page, SourceSite.E_HENTAI, preferOriginal = false)

        assertNotNull(resolved.resolvedImageUrl)
        assertTrue(resolved.resolvedImageUrl!!.contains("fullpage1.jpg"))
        assertEquals("reloadkey123", resolved.reloadKey)
    }

    @Test
    fun `checkForErrorPage banned throws RateLimited`() {
        val html = readFixture("error_banned.html")
        var exception: SourceException? = null
        try {
            parser.checkForErrorPage(html, SourceSite.E_HENTAI)
        } catch (e: SourceException) {
            exception = e
        }
        assertNotNull(exception)
        assertEquals(SourceError.RateLimited::class.java, exception!!.error::class.java)
    }

    @Test
    fun `checkForErrorPage sad panda throws Unknown`() {
        val html = readFixture("error_sad_panda.html")
        var exception: SourceException? = null
        try {
            parser.checkForErrorPage(html, SourceSite.E_HENTAI)
        } catch (e: SourceException) {
            exception = e
        }
        assertNotNull(exception)
        assertEquals(SourceError.Unknown::class.java, exception!!.error::class.java)
    }

    @Test
    fun `parseAccountName returns null when not logged in`() {
        val html = "<html><body><div id=\"user\"></div></body></html>"
        assertNull(parser.parseAccountName(html))
    }
}
