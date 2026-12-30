package com.buddyapps.ehreader.data.popular

import android.content.Context
import com.buddyapps.ehreader.domain.model.EhCategory
import com.buddyapps.ehreader.domain.model.GallerySummary
import com.buddyapps.ehreader.domain.model.SourceSite
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PopularListCache @Inject constructor(
    @ApplicationContext context: Context
) {
    private val dir = File(context.filesDir, "popular-cache")

    fun read(site: SourceSite): List<GallerySummary> {
        val file = fileFor(site)
        if (!file.isFile) return emptyList()
        return runCatching { decode(file.readText()) }.getOrDefault(emptyList())
    }

    fun write(site: SourceSite, items: List<GallerySummary>) {
        if (items.isEmpty()) return
        dir.mkdirs()
        fileFor(site).writeText(encode(items.take(40)))
    }

    private fun fileFor(site: SourceSite) = File(dir, "${site.name.lowercase()}.json")

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun encode(items: List<GallerySummary>): String =
            json.encodeToString(items.map { it.toCached() })

        fun decode(raw: String): List<GallerySummary> =
            json.decodeFromString<List<CachedPopularGallery>>(raw).map { it.toSummary() }
    }
}

@Serializable
private data class CachedPopularGallery(
    val gid: Long,
    val token: String,
    val title: String,
    val coverUrl: String,
    val category: String,
    val uploader: String,
    val rating: Float,
    val pageCount: Int,
    val postedAt: String,
    val language: String = "",
    val sourceSite: String = "E_HENTAI",
    val fileSize: String = ""
)

private fun GallerySummary.toCached() = CachedPopularGallery(
    gid = gid,
    token = token,
    title = title,
    coverUrl = coverUrl,
    category = category.name,
    uploader = uploader,
    rating = rating,
    pageCount = pageCount,
    postedAt = postedAt,
    language = language,
    sourceSite = sourceSite.name,
    fileSize = fileSize
)

private fun CachedPopularGallery.toSummary() = GallerySummary(
    gid = gid,
    token = token,
    title = title,
    coverUrl = coverUrl,
    category = runCatching { EhCategory.valueOf(category) }.getOrDefault(EhCategory.MISC),
    uploader = uploader,
    rating = rating,
    pageCount = pageCount,
    postedAt = postedAt,
    language = language,
    sourceSite = runCatching { SourceSite.valueOf(sourceSite) }.getOrDefault(SourceSite.E_HENTAI),
    fileSize = fileSize
)
