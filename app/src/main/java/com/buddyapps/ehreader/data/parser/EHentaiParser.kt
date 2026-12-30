package com.buddyapps.ehreader.data.parser

import com.buddyapps.ehreader.domain.model.EhCategory
import com.buddyapps.ehreader.domain.model.FavoriteFolder
import com.buddyapps.ehreader.domain.model.GalleryComment
import com.buddyapps.ehreader.domain.model.GalleryDetail
import com.buddyapps.ehreader.domain.model.GalleryPage
import com.buddyapps.ehreader.domain.model.GallerySummary
import com.buddyapps.ehreader.domain.model.GalleryTag
import com.buddyapps.ehreader.domain.model.PagedGalleryResult
import com.buddyapps.ehreader.domain.model.SourceError
import com.buddyapps.ehreader.domain.model.SourceException
import com.buddyapps.ehreader.domain.model.SourceSite
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

data class ParsedPageBatch(
    val pages: List<GalleryPage>,
    val totalPagesFromSummary: Int
)

class EHentaiParser {

    fun checkForErrorPage(html: String, sourceSite: SourceSite) {
        if (html.isBlank()) {
            if (sourceSite == SourceSite.EX_HENTAI) throw SourceException(SourceError.AuthRequired, "ExHentai retornou página vazia (login necessário)")
            throw SourceException(SourceError.Unknown("Resposta vazia do servidor"))
        }
        val doc = Jsoup.parse(html)
        val hasGalleryContent = doc.select("table.itg, div.itg, #gdt, #gdc").isNotEmpty()
        val errorText = doc.select("body > p, body > div > p, body > div").asSequence()
            .map { it.text().trim().replace(Regex("\\s+"), " ") }
            .filter { it.length in 12..320 }
            .joinToString(" ")
            .lowercase()
        if (!hasGalleryContent && (errorText.contains("your ip address has been temporarily banned for excessive pageloads") ||
                errorText.contains("you are opening pages too fast, thus placing a heavy load on the server") ||
                errorText.contains("bandwidth limit exceeded"))) {
            throw SourceException(SourceError.RateLimited(retryAfterSeconds = 30, detail = "Limite de requisições atingido"))
        }
        if (!hasGalleryContent && errorText.contains("this page requires you to log on")) {
            throw SourceException(SourceError.AuthRequired)
        }
        if (!hasGalleryContent && (errorText.contains("pining for the fjords") || errorText.contains("gallery is not available"))) {
            throw SourceException(SourceError.Unknown("Conteúdo não encontrado ou removido"))
        }
    }

    /** Nome da conta no cabeçalho; nulo quando a sessão não está autenticada. */
    fun parseAccountName(html: String): String? {
        val element = Jsoup.parse(html).selectFirst(Selectors.ACCOUNT_NAME_LINK) ?: return null
        return element.text().trim().takeIf { it.isNotBlank() }
    }

    fun parseGalleryList(html: String, sourceSite: SourceSite): PagedGalleryResult {
        checkForErrorPage(html, sourceSite)
        val doc = Jsoup.parse(html, sourceSite.baseUrl)
        val items = mutableListOf<GallerySummary>()
        val seenGids = HashSet<Long>()

        val pageText = doc.text().lowercase()
        val listContainer = doc.selectFirst(Selectors.LIST_CONTAINER)
        if (listContainer == null) {
            // Resultado vazio legítimo (busca sem galerias) não é erro.
            if (listOf("no hits found", "no galleries found", "no results found", "no galleries to display")
                    .none(pageText::contains)) {
                throw SourceException(SourceError.Unknown("A página não contém uma lista de galerias reconhecida"))
            }
            return PagedGalleryResult(emptyList(), null, false)
        }
        val gridCards = doc.select(Selectors.LIST_GRID_CARDS)
        if (gridCards.isNotEmpty()) {
            for (card in gridCards) {
                parseGridCard(card, sourceSite)?.let { summary ->
                    if (seenGids.add(summary.gid)) items += summary
                }
            }
        } else {
            val rows = doc.select(Selectors.LIST_TABLE_ROWS)
            for (row in rows) {
                if (row.selectFirst("th") != null) continue
                parseTableRow(row, sourceSite)?.let { summary ->
                    if (seenGids.add(summary.gid)) items += summary
                }
            }
        }

        val nextCursor = extractNextCursor(doc)
        return PagedGalleryResult(
            items = items,
            nextCursor = nextCursor,
            hasMore = nextCursor != null
        )
    }

    fun parseGalleryDetail(
        html: String,
        gid: Long,
        token: String,
        sourceSite: SourceSite
    ): GalleryDetail {
        checkForErrorPage(html, sourceSite)
        val doc = Jsoup.parse(html, sourceSite.baseUrl)

        val mainTitle = doc.selectFirst(Selectors.DETAIL_TITLE_MAIN)?.text()?.trim().orEmpty()
        if (mainTitle.isBlank()) {
            throw SourceException(SourceError.Unknown("Detalhes da galeria não encontrados (página removida ou layout alterado)"))
        }
        val subTitle = doc.selectFirst(Selectors.DETAIL_TITLE_SUB)?.text()?.trim().orEmpty()
        val coverUrl = extractDetailCoverUrl(doc)
        val categoryRaw = doc.selectFirst(Selectors.DETAIL_CATEGORY)?.text()?.trim().orEmpty()
        val uploader = doc.selectFirst(Selectors.DETAIL_UPLOADER)?.text()?.trim().orEmpty()

        val metaMap = mutableMapOf<String, String>()
        for (row in doc.select(Selectors.DETAIL_META_ROWS)) {
            val label = row.selectFirst(Selectors.DETAIL_META_LABEL)?.text()?.trim()?.removeSuffix(":")?.lowercase()
            val value = row.selectFirst(Selectors.DETAIL_META_VALUE)?.text()?.trim()
            if (!label.isNullOrBlank() && !value.isNullOrBlank()) {
                metaMap[label] = value
            }
        }

        val postedAt = metaMap["posted"].orEmpty()
        val language = metaMap["language"]?.trim().orEmpty()
        val fileSize = metaMap["file size"].orEmpty()
        val pageCount = metaMap["length"]?.let {
            Selectors.NUMBER_REGEX.find(it)?.groupValues?.getOrNull(1)?.replace(",", "")?.toIntOrNull()
        } ?: 0

        val favText = doc.selectFirst(Selectors.DETAIL_FAVORITE_COUNT)?.text()
            ?: metaMap["favorited"].orEmpty()
        val favoriteCount = Selectors.NUMBER_REGEX.find(favText)?.groupValues?.getOrNull(1)?.replace(",", "")?.toIntOrNull() ?: 0

        val ratingText = doc.selectFirst(Selectors.DETAIL_RATING_LABEL)?.text().orEmpty()
        val rating = Selectors.FLOAT_REGEX.find(ratingText)?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 0f
        val ratingCountText = doc.selectFirst(Selectors.DETAIL_RATING_COUNT)?.text().orEmpty()
        val ratingCount = Selectors.NUMBER_REGEX.find(ratingCountText)?.groupValues?.getOrNull(1)?.replace(",", "")?.toIntOrNull() ?: 0

        val tags = mutableListOf<GalleryTag>()
        for (row in doc.select(Selectors.DETAIL_TAG_ROWS)) {
            val namespace = row.selectFirst(Selectors.DETAIL_TAG_NAMESPACE)
                ?.text()
                ?.trim()
                ?.removeSuffix(":")
                .orEmpty()
            for (tagLink in row.select(Selectors.DETAIL_TAG_LINKS)) {
                val tagName = tagLink.text().trim()
                if (tagName.isNotBlank()) {
                    tags += GalleryTag(namespace = namespace, name = tagName)
                }
            }
        }

        return GalleryDetail(
            gid = gid,
            token = token,
            title = mainTitle,
            subtitle = subTitle,
            coverUrl = coverUrl,
            category = EhCategory.fromRaw(categoryRaw),
            uploader = uploader,
            postedAt = postedAt,
            language = language,
            fileSize = fileSize,
            pageCount = pageCount,
            rating = rating,
            ratingCount = ratingCount,
            favoriteCount = favoriteCount,
            tags = tags,
            comments = parseComments(doc),
            sourceSite = sourceSite
        )
    }

    fun parseComments(doc: Document): List<GalleryComment> {
        return doc.select(Selectors.COMMENT_BLOCK).mapNotNull { block ->
            val meta = block.selectFirst(Selectors.COMMENT_META)?.text()?.trim().orEmpty()
            val body = block.selectFirst(Selectors.COMMENT_BODY)?.text()?.trim().orEmpty()
            if (meta.isBlank() && body.isBlank()) return@mapNotNull null
            val author = block.selectFirst("${Selectors.COMMENT_META} a")?.text()?.trim()
                ?: Regex("""(?i)by:\s*(.+)$""").find(meta)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val posted = Regex("""(?i)posted on\s+(.+?)\s+by:""").find(meta)?.groupValues?.getOrNull(1)?.trim()
                ?: meta
            val score = block.selectFirst(Selectors.COMMENT_SCORE)?.text()?.trim().orEmpty()
            GalleryComment(author = author.ifBlank { "—" }, postedAt = posted, score = score, body = body)
        }
    }

    fun parseFavoriteFolders(html: String): List<FavoriteFolder> {
        val doc = Jsoup.parse(html)
        return doc.select(Selectors.FAVORITE_FOLDER).mapIndexedNotNull { index, folder ->
            val parts = folder.select("div").map { it.text().trim() }.filter { it.isNotBlank() }
            if (parts.isEmpty()) return@mapIndexedNotNull null
            val count = parts.lastOrNull()?.toIntOrNull() ?: 0
            val name = parts.firstOrNull().orEmpty().ifBlank { "Favorites $index" }
            FavoriteFolder(index = index.coerceIn(0, 9), name = name, count = count)
        }.take(10)
    }

    fun parseGalleryPageEntries(html: String, sourceSite: SourceSite): ParsedPageBatch {
        checkForErrorPage(html, sourceSite)
        val doc = Jsoup.parse(html, sourceSite.baseUrl)
        val pages = mutableListOf<GalleryPage>()
        val seenNumbers = HashSet<Int>()

        for (anchor in doc.select(Selectors.GALLERY_PAGE_LINKS)) {
            val href = anchor.absUrl("href").ifBlank { anchor.attr("href") }
            val match = Selectors.PAGE_URL_REGEX.find(href) ?: continue
            val imageToken = match.groupValues.getOrNull(1).orEmpty()
            val pageNumber = match.groupValues.getOrNull(3)?.toIntOrNull() ?: continue
            if (!seenNumbers.add(pageNumber)) continue

            val thumbUrl = extractThumbFromPageAnchor(anchor)
            pages += GalleryPage(
                pageNumber = pageNumber,
                viewerUrl = href,
                imageToken = imageToken,
                thumbnailUrl = thumbUrl
            )
        }

        val summaryText = doc.selectFirst(Selectors.DETAIL_PAGE_COUNT_SUMMARY)?.text().orEmpty()
        val totalFromSummary = Selectors.TOTAL_IMAGES_REGEX.find(summaryText)
            ?.groupValues
            ?.getOrNull(1)
            ?.replace(",", "")
            ?.toIntOrNull()
            ?: 0

        return ParsedPageBatch(
            pages = pages.sortedBy { it.pageNumber },
            totalPagesFromSummary = totalFromSummary
        )
    }

    fun parseReaderPageImage(
        html: String,
        page: GalleryPage,
        sourceSite: SourceSite,
        preferOriginal: Boolean
    ): GalleryPage {
        checkForErrorPage(html, sourceSite)
        val doc = Jsoup.parse(html, sourceSite.baseUrl)

        val standardUrl = doc.selectFirst(Selectors.READER_MAIN_IMAGE)
            ?.let { img -> img.absUrl("src").ifBlank { img.attr("src") } }
            ?.takeIf { it.isNotBlank() }

        val originalUrl = doc.selectFirst(Selectors.READER_ORIGINAL_LINK)
            ?.let { link -> link.absUrl("href").ifBlank { link.attr("href") } }
            ?.takeIf { it.isNotBlank() }

        val reloadOnclick = doc.selectFirst(Selectors.READER_LOADFAIL_LINK)?.attr("onclick").orEmpty()
        val reloadKey = Selectors.RELOAD_KEY_REGEX.find(reloadOnclick)?.groupValues?.getOrNull(1)

        val chosenUrl = if (preferOriginal && !originalUrl.isNullOrBlank()) {
            originalUrl
        } else {
            standardUrl ?: originalUrl
        }

        if (chosenUrl.isNullOrBlank()) {
            throw SourceException(SourceError.Unknown("URL da imagem não encontrada; a página pode ter mudado ou expirado"))
        }

        return page.copy(
            resolvedImageUrl = chosenUrl,
            originalImageUrl = originalUrl,
            reloadKey = reloadKey
        )
    }

    private fun parseTableRow(row: Element, sourceSite: SourceSite): GallerySummary? {
        val linkEl = row.selectFirst(Selectors.LIST_LINK) ?: return null
        val href = linkEl.absUrl("href").ifBlank { linkEl.attr("href") }
        val match = Selectors.GALLERY_URL_REGEX.find(href) ?: return null
        val gid = match.groupValues.getOrNull(1)?.toLongOrNull() ?: return null
        val token = match.groupValues.getOrNull(2).orEmpty()
        if (token.isBlank()) return null

        val title = row.selectFirst(Selectors.LIST_TITLE)?.text()?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: linkEl.text().trim()
        if (title.isBlank()) return null

        val categoryRaw = row.selectFirst(Selectors.LIST_CATEGORY)?.text()?.trim().orEmpty()
        val thumbImg = row.selectFirst(Selectors.LIST_THUMB_IMG)
        val coverUrl = extractImageUrl(thumbImg)
        val uploader = row.selectFirst(Selectors.LIST_UPLOADER)?.text()?.trim().orEmpty()
        val postedAt = row.selectFirst(Selectors.LIST_POSTED_TIME)?.text()?.trim().orEmpty()

        val metaText = row.select(Selectors.LIST_META_CONTAINER).text()
        val pageCount = Selectors.PAGES_COUNT_REGEX.find(metaText)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?: 0

        val rating = parseRatingFromElement(row.selectFirst(Selectors.LIST_RATING_STAR))
        val tagsPreview = row.select(Selectors.LIST_TAG_PREVIEW)
            .mapNotNull { it.attr("title").ifBlank { it.text() }.trim().takeIf(String::isNotBlank) }
            .take(6)

        return GallerySummary(
            gid = gid,
            token = token,
            title = title,
            coverUrl = coverUrl,
            category = EhCategory.fromRaw(categoryRaw),
            uploader = uploader,
            rating = rating,
            pageCount = pageCount,
            postedAt = postedAt,
            tagsPreview = tagsPreview,
            sourceSite = sourceSite
        )
    }

    private fun parseGridCard(card: Element, sourceSite: SourceSite): GallerySummary? {
        val linkEl = card.selectFirst(Selectors.LIST_LINK) ?: return null
        val href = linkEl.absUrl("href").ifBlank { linkEl.attr("href") }
        val match = Selectors.GALLERY_URL_REGEX.find(href) ?: return null
        val gid = match.groupValues.getOrNull(1)?.toLongOrNull() ?: return null
        val token = match.groupValues.getOrNull(2).orEmpty()
        if (token.isBlank()) return null

        val title = card.selectFirst(Selectors.LIST_TITLE)?.text()?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: linkEl.text().trim()
        if (title.isBlank()) return null

        val categoryRaw = card.selectFirst(Selectors.LIST_CATEGORY)?.text()?.trim().orEmpty()
        val coverUrl = extractImageUrl(card.selectFirst(Selectors.LIST_THUMB_IMG))
        val metaText = card.select(Selectors.LIST_META_CONTAINER).text()
        val pageCount = Selectors.PAGES_COUNT_REGEX.find(metaText)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?: 0
        val rating = parseRatingFromElement(card.selectFirst(Selectors.LIST_RATING_STAR))
        val postedAt = card.selectFirst(Selectors.LIST_POSTED_TIME)?.text()?.trim().orEmpty()

        return GallerySummary(
            gid = gid,
            token = token,
            title = title,
            coverUrl = coverUrl,
            category = EhCategory.fromRaw(categoryRaw),
            uploader = "",
            rating = rating,
            pageCount = pageCount,
            postedAt = postedAt,
            tagsPreview = emptyList(),
            sourceSite = sourceSite
        )
    }

    private fun extractDetailCoverUrl(doc: Document): String {
        val divStyle = doc.selectFirst(Selectors.DETAIL_COVER_DIV)?.attr("style").orEmpty()
        val styleUrl = Selectors.CSS_URL_REGEX.find(divStyle)?.groupValues?.getOrNull(1)
        if (!styleUrl.isNullOrBlank()) return styleUrl
        return extractImageUrl(doc.selectFirst(Selectors.DETAIL_COVER_IMG))
    }

    private fun extractThumbFromPageAnchor(anchor: Element): String {
        val imgUrl = extractImageUrl(anchor.selectFirst(Selectors.GALLERY_PAGE_IMG))
        if (imgUrl.isNotBlank()) return imgUrl
        val divStyle = anchor.selectFirst(Selectors.GALLERY_PAGE_STYLE_DIV)?.attr("style").orEmpty()
        return Selectors.CSS_URL_REGEX.find(divStyle)?.groupValues?.getOrNull(1).orEmpty()
    }

    private fun extractImageUrl(img: Element?): String {
        if (img == null) return ""
        val dataSrc = img.absUrl("data-src").ifBlank { img.attr("data-src") }
        if (dataSrc.isNotBlank() && !dataSrc.startsWith("data:")) return dataSrc
        val src = img.absUrl("src").ifBlank { img.attr("src") }
        return if (src.startsWith("data:")) "" else src
    }

    private fun parseRatingFromElement(starEl: Element?): Float {
        val style = starEl?.attr("style").orEmpty()
        val match = Selectors.BG_POSITION_REGEX.find(style) ?: return 0f
        val x = match.groupValues.getOrNull(1)?.toIntOrNull() ?: return 0f
        val y = match.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
        val base = 5.0f + (x / 16.0f)
        val halfAdjust = if (y <= -20) -0.5f else 0f
        return (base + halfAdjust).coerceIn(0f, 5f)
    }

    private fun extractNextCursor(doc: Document): String? {
        val nextLink = doc.selectFirst(Selectors.LIST_NEXT_LINK)
        if (nextLink != null) {
            val href = nextLink.attr("href")
            val nextParam = Regex("""[?&]next=([^&]+)""").find(href)?.groupValues?.getOrNull(1)
            if (!nextParam.isNullOrBlank()) return nextParam
            val pageParam = Regex("""[?&]page=(\d+)""").find(href)?.groupValues?.getOrNull(1)
            if (!pageParam.isNullOrBlank()) return "page:$pageParam"
        }
        val activeNext = doc.select(Selectors.LIST_PAGINATION_LINKS)
            .firstOrNull { it.text().contains(">") }
            ?.attr("href")
            ?: return null
        val pageParam = Regex("""[?&]page=(\d+)""").find(activeNext)?.groupValues?.getOrNull(1)
        return pageParam?.let { "page:$it" }
    }
}
