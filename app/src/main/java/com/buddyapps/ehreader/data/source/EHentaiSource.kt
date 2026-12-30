package com.buddyapps.ehreader.data.source

import android.util.LruCache
import com.buddyapps.ehreader.data.network.AuthRepository
import com.buddyapps.ehreader.data.network.LoginResult
import com.buddyapps.ehreader.data.network.RequestCoordinator
import com.buddyapps.ehreader.data.parser.EHentaiParser
import com.buddyapps.ehreader.data.settings.SettingsRepository
import com.buddyapps.ehreader.domain.model.EhCategory
import com.buddyapps.ehreader.domain.model.GalleryDetail
import com.buddyapps.ehreader.domain.model.GalleryPage
import com.buddyapps.ehreader.domain.model.ImageQuality
import com.buddyapps.ehreader.domain.model.PageChunk
import com.buddyapps.ehreader.domain.model.PagedGalleryResult
import com.buddyapps.ehreader.domain.model.SearchFilter
import com.buddyapps.ehreader.domain.model.SourceSite
import com.buddyapps.ehreader.domain.model.SourceException
import com.buddyapps.ehreader.domain.source.HentaiSource
import okhttp3.HttpUrl.Companion.toHttpUrl
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil
import java.util.concurrent.ConcurrentHashMap

@Singleton
class EHentaiSource @Inject constructor(
    private val requestCoordinator: RequestCoordinator,
    private val parser: EHentaiParser,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository
) : HentaiSource {

    override val sourceId: String = "ehentai"

    // Cache de entradas de páginas por galeria (para agrupar em blocos de 20 sem refazer fetch)
    private val galleryPagesCache = LruCache<String, MutableMap<Int, GalleryPage>>(24)
    private val galleryTotalsCache = LruCache<String, Int>(24)
    private val siteThumbPageSizeCache = LruCache<String, Int>(24)

    // Cache em memória de URLs resolvidas do leitor (/s/...)
    private val resolvedImageCache = ResolvedImageCache(256)

    private fun currentSite(): SourceSite = settingsRepository.settings.value.sourceSite

    /** ExHentai exige sessão: tenta reautenticar com as credenciais salvas antes de falhar. */
    private suspend fun ensureSiteAuth(site: SourceSite) {
        if (site != SourceSite.EX_HENTAI) return
        when (val result = authRepository.ensureAuthenticated()) {
            is LoginResult.Failure -> throw SourceException(result.error, result.message)
            is LoginResult.Success -> Unit
        }
    }

    override suspend fun search(filter: SearchFilter, cursor: String?): PagedGalleryResult {
        val site = currentSite()
        ensureSiteAuth(site)
        val urlBuilder = site.baseUrl.toHttpUrl().newBuilder()
            .addQueryParameter("inline_set", settingsRepository.settings.value.galleryListLayout.inlineSet)

        val query = filter.effectiveQuery()
        if (query.isNotBlank()) {
            urlBuilder.addQueryParameter("f_search", query)
        }
        if ((filter.minPages ?: 0) > 0 || (filter.maxPages ?: 0) > 0) {
            urlBuilder.addQueryParameter("advsearch", "1")
            filter.minPages?.takeIf { it > 0 }?.let { urlBuilder.addQueryParameter("f_spf", it.toString()) }
            filter.maxPages?.takeIf { it > 0 }?.let { urlBuilder.addQueryParameter("f_spt", it.toString()) }
        }
        val catsMask = EhCategory.toExcludedBitmask(filter.categories)
        if (catsMask > 0) {
            urlBuilder.addQueryParameter("f_cats", catsMask.toString())
        }
        if (filter.minRating >= 2) {
            urlBuilder.addQueryParameter("f_sr", "on")
            urlBuilder.addQueryParameter("f_srdd", filter.minRating.toString())
        }
        if (!cursor.isNullOrBlank()) {
            if (cursor.startsWith("page:")) {
                urlBuilder.addQueryParameter("page", cursor.removePrefix("page:"))
            } else {
                urlBuilder.addQueryParameter("next", cursor)
            }
        }

        val url = urlBuilder.build().toString()
        val response = requestCoordinator.getHtml(url = url, referer = site.baseUrl)
        return parser.parseGalleryList(response.body, site)
    }

    override suspend fun popular(cursor: String?): PagedGalleryResult {
        val site = currentSite()
        ensureSiteAuth(site)
        val builder = "${site.baseUrl}/popular".toHttpUrl().newBuilder()
            .addQueryParameter("inline_set", settingsRepository.settings.value.galleryListLayout.inlineSet)
        if (!cursor.isNullOrBlank()) {
            if (cursor.startsWith("page:")) builder.addQueryParameter("page", cursor.removePrefix("page:"))
            else builder.addQueryParameter("next", cursor)
        }
        val response = requestCoordinator.getHtml(url = builder.build().toString(), referer = site.baseUrl)
        return parser.parseGalleryList(response.body, site)
    }

    override suspend fun favorites(folder: Int, cursor: String?): PagedGalleryResult {
        val site = currentSite()
        ensureAuthenticatedForFavorites()
        val builder = "${site.baseUrl}/favorites.php".toHttpUrl().newBuilder()
            .addQueryParameter("favcat", folder.coerceIn(0, 9).toString())
            .addQueryParameter("inline_set", settingsRepository.settings.value.galleryListLayout.inlineSet)
        if (!cursor.isNullOrBlank()) {
            if (cursor.startsWith("page:")) builder.addQueryParameter("page", cursor.removePrefix("page:"))
            else builder.addQueryParameter("next", cursor)
        }
        val response = requestCoordinator.getHtml(url = builder.build().toString(), referer = site.baseUrl)
        return parser.parseGalleryList(response.body, site)
    }

    override suspend fun favoriteFolders(): List<com.buddyapps.ehreader.domain.model.FavoriteFolder> {
        val site = currentSite()
        ensureAuthenticatedForFavorites()
        val response = requestCoordinator.getHtml(url = "${site.baseUrl}/favorites.php", referer = site.baseUrl)
        return parser.parseFavoriteFolders(response.body)
    }

    private suspend fun ensureAuthenticatedForFavorites() {
        when (val result = authRepository.ensureAuthenticated()) {
            is LoginResult.Failure -> throw SourceException(result.error, result.message)
            is LoginResult.Success -> Unit
        }
    }

    override suspend fun gallery(gid: Long, token: String, site: SourceSite?): GalleryDetail {
        val site = site ?: currentSite()
        ensureSiteAuth(site)
        val url = "${site.baseUrl}/g/$gid/$token/"
        val response = requestCoordinator.getHtml(url = url, referer = site.baseUrl)
        val detail = parser.parseGalleryDetail(response.body, gid, token, site)
        val batch = parser.parseGalleryPageEntries(response.body, site)

        val key = galleryCacheKey(site, gid, token)
        val map = getOrCreatePageMap(key)
        synchronized(map) {
            batch.pages.forEach { map[it.pageNumber] = it }
        }
        val total = maxOf(detail.pageCount, batch.totalPagesFromSummary)
        // Só confia na estimativa de miniaturas por página se a resposta veio cheia
        // (tamanhos típicos do site: 20, 40 ou 50). Caso contrário, pula a gravação
        // para não poluir o cache com um valor baixo que faria pular páginas.
        if (total > batch.pages.size && batch.pages.isNotEmpty() && batch.pages.size in setOf(20, 40, 50)) {
            siteThumbPageSizeCache.put(key, batch.pages.size)
        }
        if (total > 0) galleryTotalsCache.put(key, total)
        return detail.copy(pageCount = total)
    }

    override suspend fun pages(gid: Long, token: String, chunkIndex: Int, site: SourceSite?): PageChunk {
        require(chunkIndex >= 0) { "chunkIndex must be >= 0" }
        val site = site ?: currentSite()
        ensureSiteAuth(site)
        val key = galleryCacheKey(site, gid, token)
        val pageMap = getOrCreatePageMap(key)

        val startPage = chunkIndex * PAGE_CHUNK_SIZE + 1
        val endPage = startPage + PAGE_CHUNK_SIZE - 1

        // Descobre quantas miniaturas por página o site entrega (normalmente 20 ou 40)
        if (siteThumbPageSizeCache.get(key) == null || pageMap[startPage] == null) {
            val estimatedPerHtmlPage = siteThumbPageSizeCache.get(key) ?: DEFAULT_SITE_THUMBS_PER_PAGE
            val firstSitePage = ((startPage - 1) / estimatedPerHtmlPage).coerceAtLeast(0)
            fetchSiteThumbnailPage(site, gid, token, key, pageMap, firstSitePage)

            val actualPerHtmlPage = siteThumbPageSizeCache.get(key) ?: estimatedPerHtmlPage
            val lastNeededSitePage = ((endPage - 1) / actualPerHtmlPage).coerceAtLeast(0)
            for (sitePage in (firstSitePage + 1)..lastNeededSitePage) {
                val totalKnown = galleryTotalsCache.get(key) ?: Int.MAX_VALUE
                if (sitePage * actualPerHtmlPage >= totalKnown) break
                if (pageMap[sitePage * actualPerHtmlPage + 1] == null) {
                    fetchSiteThumbnailPage(site, gid, token, key, pageMap, sitePage)
                }
            }
        }

        val totalPages = galleryTotalsCache.get(key) ?: 0
        val chunkPages = synchronized(pageMap) { (startPage..endPage).mapNotNull { pageMap[it] } }
        val totalChunks = if (totalPages <= 0) 0 else ceil(totalPages / PAGE_CHUNK_SIZE.toDouble()).toInt()
        return PageChunk(
            chunkIndex = chunkIndex,
            pages = chunkPages,
            totalPages = totalPages,
            hasMore = if (totalPages <= 0) chunkPages.isNotEmpty() else chunkIndex + 1 < totalChunks && chunkPages.isNotEmpty()
        )
    }

    override fun clearImageCaches() {
        galleryPagesCache.evictAll()
        galleryTotalsCache.evictAll()
        siteThumbPageSizeCache.evictAll()
        resolvedImageCache.clear()
    }

    override suspend fun resolvePageImage(
        page: GalleryPage,
        preferOriginal: Boolean,
        useReloadKey: Boolean,
        site: SourceSite?
    ): GalleryPage {
        val site = site ?: currentSite()
        ensureSiteAuth(site)
        val quality = settingsRepository.settings.value.imageQuality
        val useOriginal = preferOriginal || quality == ImageQuality.ORIGINAL
        val cacheKey = "${site.host}:${page.viewerUrl}:${page.imageToken}:${page.pageNumber}:$useOriginal:${if (useReloadKey) page.reloadKey.orEmpty() else "normal"}"

        if (!useReloadKey) {
            resolvedImageCache.get(cacheKey)?.let { cached ->
                if (!cached.resolvedImageUrl.isNullOrBlank()) {
                    return cached
                }
            }
        }

        if (useReloadKey && page.reloadKey.isNullOrBlank()) {
            throw SourceException(com.buddyapps.ehreader.domain.model.SourceError.Unknown("Chave de recarga da imagem indisponível"))
        }
        val targetUrl = if (useReloadKey && !page.reloadKey.isNullOrBlank()) {
            val separator = if (page.viewerUrl.contains("?")) "&" else "?"
            "${page.viewerUrl}${separator}nl=${page.reloadKey}"
        } else {
            page.viewerUrl
        }

        val referer = page.viewerUrl.substringBefore("/s/")
        val response = requestCoordinator.getHtml(url = targetUrl, referer = referer.ifBlank { site.baseUrl })
        val resolved = parser.parseReaderPageImage(
            html = response.body,
            page = page,
            sourceSite = site,
            preferOriginal = useOriginal
        )
        resolvedImageCache.put(cacheKey, resolved)
        return resolved
    }

    private suspend fun fetchSiteThumbnailPage(
        site: SourceSite,
        gid: Long,
        token: String,
        key: String,
        pageMap: MutableMap<Int, GalleryPage>,
        sitePage: Int
    ) {
        val url = if (sitePage == 0) {
            "${site.baseUrl}/g/$gid/$token/"
        } else {
            "${site.baseUrl}/g/$gid/$token/?p=$sitePage"
        }
        val response = requestCoordinator.getHtml(url = url, referer = "${site.baseUrl}/g/$gid/$token/")
        val batch = parser.parseGalleryPageEntries(response.body, site)
        synchronized(pageMap) {
            batch.pages.forEach { pageMap[it.pageNumber] = it }
        }
        if (sitePage == 0 && batch.totalPagesFromSummary > batch.pages.size && batch.pages.isNotEmpty() && batch.pages.size in setOf(20, 40, 50)) {
            siteThumbPageSizeCache.put(key, batch.pages.size)
        }
        if (batch.totalPagesFromSummary > 0) {
            val prev = galleryTotalsCache.get(key) ?: 0
            galleryTotalsCache.put(key, maxOf(prev, batch.totalPagesFromSummary))
        }
    }

    private fun getOrCreatePageMap(key: String): MutableMap<Int, GalleryPage> {
        synchronized(galleryPagesCache) {
            val existing = galleryPagesCache.get(key)
            if (existing != null) return existing
            val created = ConcurrentHashMap<Int, GalleryPage>()
            galleryPagesCache.put(key, created)
            return created
        }
    }

    private fun galleryCacheKey(site: SourceSite, gid: Long, token: String): String =
        "${site.name}:$gid:$token"

    companion object {
        const val PAGE_CHUNK_SIZE = 20
        private const val DEFAULT_SITE_THUMBS_PER_PAGE = 40
    }
}
