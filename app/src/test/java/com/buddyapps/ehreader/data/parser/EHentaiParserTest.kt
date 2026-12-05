package com.buddyapps.ehreader.data.parser

import com.buddyapps.ehreader.domain.model.EhCategory
import com.buddyapps.ehreader.domain.model.GalleryPage
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceException
import com.buddyapps.ehreader.domain.model.SourceSite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test

class EHentaiParserTest {

    private val parser = EHentaiParser()

    @Test
    fun parseGalleryList_extractsRowsAndCursor() {
        val html = """
            <html><body>
            <table class="itg gltc">
              <tr><th>Cat</th><th>Title</th></tr>
              <tr>
                <td class="gl1c glcat"><div class="cn">Manga</div></td>
                <td class="gl2c">
                  <div class="glthumb"><img data-src="https://ehgt.org/t/ab/cd/123.jpg" /></div>
                  <div id="posted_12345">2025-10-01 12:00</div>
                  <div class="ir" style="background-position:-16px -1px"></div>
                </td>
                <td class="gl3c glname">
                  <a href="https://e-hentai.org/g/12345/abcdef0123/">
                    <div class="glink">Sample Manga Title</div>
                    <div class="gt" title="language:portuguese">portuguese</div>
                  </a>
                </td>
                <td class="gl4c"><a href="#">uploader1</a><div>42 pages</div></td>
              </tr>
            </table>
            <a id="unext" href="https://e-hentai.org/?next=99999">Next</a>
            </body></html>
        """.trimIndent()

        val result = parser.parseGalleryList(html, SourceSite.E_HENTAI)
        assertEquals(1, result.items.size)
        val item = result.items.first()
        assertEquals(12345L, item.gid)
        assertEquals("abcdef0123", item.token)
        assertEquals("Sample Manga Title", item.title)
        assertEquals(EhCategory.MANGA, item.category)
        assertEquals(42, item.pageCount)
        assertEquals(4.0f, item.rating, 0.01f)
        assertEquals("99999", result.nextCursor)
        assertTrue(result.hasMore)
    }

    @Test
    fun parseExtendedGalleryRows_extractsCoverUrlFromGl1eCell() {
        val html = """
            <table class="itg gltc">
              <tr><th>Gallery</th></tr>
              <tr>
                <td class="gl1e"><a href="/g/777/abcdef/"><img src="https://ehgt.org/cover-extended.jpg" /></a><div id="posted_123">2026-12-05 12:00</div></td>
                <td class="gl2e"><div class="ir" style="background-position:-8px -1px"></div></td>
                <td class="gl3e"><div class="cn">Manga</div><div class="gl4e glname"><a href="/g/777/abcdef/"><div class="glink">Extended Gallery</div></a></div><div>42 pages</div><div class="gt">language:english</div></td>
              </tr>
            </table>
        """.trimIndent()

        val result = parser.parseGalleryList(html, SourceSite.E_HENTAI)
        assertEquals(1, result.items.size)
        assertEquals("https://ehgt.org/cover-extended.jpg", result.items.single().coverUrl)
        assertEquals("Extended Gallery", result.items.single().title)
    }

    @Test
    fun parseGalleryDetail_and_pages_extractsMetadataAndEntries() {
        val html = """
            <html><body>
              <h1 id="gn">Main Title</h1>
              <h1 id="gj">Sub Title</h1>
              <div id="gd1"><div style="background:transparent url(https://ehgt.org/cover.jpg) 0 0 no-repeat"></div></div>
              <div id="gdc"><div class="cs">Doujinshi</div></div>
              <div id="gdn"><a href="#">artist_uploader</a></div>
              <div id="gdd"><table>
                <tr><td class="gdt1">Posted:</td><td class="gdt2">2025-11-01 08:00</td></tr>
                <tr><td class="gdt1">Language:</td><td class="gdt2">Portuguese  TR</td></tr>
                <tr><td class="gdt1">File Size:</td><td class="gdt2">24.5 MiB</td></tr>
                <tr><td class="gdt1">Length:</td><td class="gdt2">25 pages</td></tr>
                <tr><td class="gdt1">Favorited:</td><td class="gdt2">120 times</td></tr>
              </table></div>
              <div id="rating_label">Average: 4.75</div>
              <span id="rating_count">88</span>
              <div id="taglist"><table>
                <tr><td class="tc">artist:</td><td><div id="td_artist:foo"><a href="#">foo</a></div></td></tr>
              </table></div>
              <p class="gpc">Showing 1 - 2 of 25 images</p>
              <div id="gdt">
                <a href="https://e-hentai.org/s/aaaa1111/555-1"><img src="https://ehgt.org/t/1.jpg"/></a>
                <a href="https://e-hentai.org/s/bbbb2222/555-2"><img src="https://ehgt.org/t/2.jpg"/></a>
              </div>
            </body></html>
        """.trimIndent()

        val detail = parser.parseGalleryDetail(html, 555L, "tok", SourceSite.E_HENTAI)
        assertEquals("Main Title", detail.title)
        assertEquals("Sub Title", detail.subtitle)
        assertEquals("https://ehgt.org/cover.jpg", detail.coverUrl)
        assertEquals(EhCategory.DOUJINSHI, detail.category)
        assertEquals("Portuguese TR", detail.language)
        assertEquals(25, detail.pageCount)
        assertEquals(4.75f, detail.rating, 0.01f)
        assertEquals(1, detail.tags.size)
        assertEquals("artist:foo", detail.tags.first().fullTag)

        val batch = parser.parseGalleryPageEntries(html, SourceSite.E_HENTAI)
        assertEquals(2, batch.pages.size)
        assertEquals(25, batch.totalPagesFromSummary)
        assertEquals("aaaa1111", batch.pages[0].imageToken)
        assertEquals(2, batch.pages[1].pageNumber)
    }

    @Test
    fun listParsingDistinguishesEmptyFromMalformedAndIgnoresErrorWordsInGalleryContent() {
        val empty = parser.parseGalleryList("<html><body><table class=\"itg\"></table></body></html>", SourceSite.E_HENTAI)
        assertTrue(empty.items.isEmpty())
        assertFalse(empty.hasMore)

        try {
            parser.parseGalleryList("<html><body><p>Maintenance underway</p></body></html>", SourceSite.E_HENTAI)
            fail("Expected parse error for missing list container")
        } catch (e: SourceException) {
            assertTrue(e.error is SourceError.Unknown)
        }

        val ordinaryTitle = """<table class="itg"><tr><td><a href="/g/123/abcdef/"><div class="glink">excessive</div></a></td></tr></table>"""
        assertEquals(1, parser.parseGalleryList(ordinaryTitle, SourceSite.E_HENTAI).items.size)
    }

    @Test
    fun commaSeparatedCountsParseAsWholeNumbers() {
        val html = """<html><body><h1 id="gn">Title</h1><div id="gdd"><table>
            <tr><td class="gdt1">Length:</td><td class="gdt2">12,345 pages</td></tr>
            <tr><td class="gdt1">Favorited:</td><td class="gdt2">1,234 times</td></tr>
            </table></div><span id="rating_count">12,345</span></body></html>"""
        val detail = parser.parseGalleryDetail(html, 1L, "abc", SourceSite.E_HENTAI)
        assertEquals(12345, detail.pageCount)
        assertEquals(1234, detail.favoriteCount)
        assertEquals(12345, detail.ratingCount)
    }

    @Test
    fun parseReaderPageImage_and_rateLimitDetection() {
        val pageHtml = """
            <html><body>
              <img id="img" src="https://cdn.example.com/image.jpg" />
              <div id="i6"><a href="https://e-hentai.org/fullimg/123.png">Download original</a></div>
              <a id="loadfail" onclick="return nl('12345-678')">Reload</a>
            </body></html>
        """.trimIndent()

        val page = GalleryPage(
            pageNumber = 1,
            viewerUrl = "https://e-hentai.org/s/aaaa/555-1",
            imageToken = "aaaa",
            thumbnailUrl = ""
        )
        val resolved = parser.parseReaderPageImage(pageHtml, page, SourceSite.E_HENTAI, preferOriginal = false)
        assertEquals("https://cdn.example.com/image.jpg", resolved.resolvedImageUrl)
        assertEquals("https://e-hentai.org/fullimg/123.png", resolved.originalImageUrl)
        assertEquals("12345-678", resolved.reloadKey)

        try {
            parser.checkForErrorPage("<html><body><p>You are opening pages too fast, thus placing a heavy load on the server.</p></body></html>", SourceSite.E_HENTAI)
            fail("Expected RateLimited exception")
        } catch (e: SourceException) {
            assertTrue(e.error is SourceError.RateLimited)
            assertEquals(30, (e.error as SourceError.RateLimited).retryAfterSeconds)
        }
    }
}
