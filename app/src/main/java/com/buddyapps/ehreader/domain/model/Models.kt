package com.buddyapps.ehreader.domain.model

import kotlinx.serialization.Serializable

enum class EhCategory(
    val apiName: String,
    val bitMask: Int,
    val labelResKey: String
) {
    DOUJINSHI("Doujinshi", 2, "category_doujinshi"),
    MANGA("Manga", 4, "category_manga"),
    ARTIST_CG("Artist CG", 8, "category_artist_cg"),
    GAME_CG("Game CG", 16, "category_game_cg"),
    WESTERN("Western", 512, "category_western"),
    NON_H("Non-H", 256, "category_non_h"),
    IMAGE_SET("Image Set", 32, "category_image_set"),
    COSPLAY("Cosplay", 64, "category_cosplay"),
    ASIAN_PORN("Asian Porn", 128, "category_asian_porn"),
    MISC("Misc", 1, "category_misc");

    companion object {
        const val ALL_MASK: Int = 1023

        fun fromRaw(raw: String): EhCategory {
            val normalized = raw.trim().lowercase().replace('_', ' ').replace('-', ' ')
            return entries.firstOrNull {
                it.apiName.lowercase() == normalized || it.name.lowercase().replace('_', ' ') == normalized
            } ?: MISC
        }

        fun toExcludedBitmask(selected: Set<EhCategory>): Int {
            if (selected.isEmpty() || selected.size == entries.size) return 0
            val includedMask = selected.fold(0) { acc, cat -> acc or cat.bitMask }
            return ALL_MASK xor includedMask
        }
    }
}

@Serializable
@androidx.annotation.Keep
enum class SourceSite(val baseUrl: String, val host: String) {
    E_HENTAI("https://e-hentai.org", "e-hentai.org"),
    EX_HENTAI("https://exhentai.org", "exhentai.org")
}

enum class ThemeFlavor {
    DYNAMIC,
    STATIC
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class ImageQuality {
    DATA_SAVER,
    STANDARD,
    ORIGINAL
}

enum class ReadingMode {
    HORIZONTAL,
    HORIZONTAL_RTL,
    VERTICAL
}

fun ReadingMode.isPaged(): Boolean = this != ReadingMode.VERTICAL

enum class GalleryListLayout(val inlineSet: String) {
    COMPACT("dm_l"),
    EXTENDED("dm_e")
}

data class SearchFilter(
    val query: String = "",
    val categories: Set<EhCategory> = emptySet(),
    val minRating: Int = 0,
    val translatedOnly: Boolean = false,
    val language: String? = null,
    val minPages: Int? = null,
    val maxPages: Int? = null,
    val excludedTags: Set<String> = emptySet(),
    val publishedFrom: String? = null,
    val publishedTo: String? = null
) {
    fun effectiveQuery(): String {
        val terms = mutableListOf(query.trim())
        language?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "all" }?.let {
            terms += "language:$it"
        }
        if (translatedOnly && terms.none { it.contains("language:translated", ignoreCase = true) }) {
            terms += "language:translated"
        }
        excludedTags.map(String::trim).filter(String::isNotBlank).forEach { terms += "-${it.replace(' ', '_')}" }
        return terms.filter { it.isNotBlank() }.joinToString(" ")
    }
}

data class GallerySummary(
    val gid: Long,
    val token: String,
    val title: String,
    val coverUrl: String,
    val category: EhCategory,
    val uploader: String,
    val rating: Float,
    val pageCount: Int,
    val postedAt: String,
    val tagsPreview: List<String> = emptyList(),
    val language: String = "",
    val sourceSite: SourceSite = SourceSite.E_HENTAI,
    val subtitle: String = "",
    val fileSize: String = ""
)

data class GalleryComment(
    val author: String,
    val postedAt: String,
    val score: String,
    val body: String
)

data class FavoriteFolder(
    val index: Int,
    val name: String,
    val count: Int
)

data class GalleryTag(
    val namespace: String,
    val name: String
) {
    val fullTag: String
        get() = if (namespace.isBlank() || namespace == "misc") name else "$namespace:$name"
}

data class GalleryDetail(
    val gid: Long,
    val token: String,
    val title: String,
    val subtitle: String,
    val coverUrl: String,
    val category: EhCategory,
    val uploader: String,
    val postedAt: String,
    val language: String,
    val fileSize: String,
    val pageCount: Int,
    val rating: Float,
    val ratingCount: Int,
    val favoriteCount: Int,
    val tags: List<GalleryTag>,
    val comments: List<GalleryComment> = emptyList(),
    val sourceSite: SourceSite = SourceSite.E_HENTAI
) {
    fun toSummary(): GallerySummary = GallerySummary(
        gid = gid,
        token = token,
        title = title,
        coverUrl = coverUrl,
        category = category,
        uploader = uploader,
        rating = rating,
        pageCount = pageCount,
        postedAt = postedAt,
        tagsPreview = tags.take(6).map { it.fullTag },
        language = language,
        sourceSite = sourceSite
    )
}

data class GalleryPage(
    val pageNumber: Int,
    val viewerUrl: String,
    val imageToken: String,
    val thumbnailUrl: String,
    val resolvedImageUrl: String? = null,
    val originalImageUrl: String? = null,
    val reloadKey: String? = null,
    val localFilePath: String? = null
)

data class PageChunk(
    val chunkIndex: Int,
    val pages: List<GalleryPage>,
    val totalPages: Int,
    val hasMore: Boolean
)

data class PagedGalleryResult(
    val items: List<GallerySummary>,
    val nextCursor: String?,
    val hasMore: Boolean
)

sealed interface SourceError {
    data object Offline : SourceError
    data object Timeout : SourceError
    data class ServiceUnavailable(val code: Int = 503) : SourceError
    data class RateLimited(val retryAfterSeconds: Int = 30, val detail: String = "") : SourceError
    data class Blocked(val detail: String = "") : SourceError
    data object AuthRequired : SourceError
    data class Unknown(val detail: String = "") : SourceError
}

class SourceException(
    val error: SourceError,
    override val message: String = error.toString(),
    override val cause: Throwable? = null
) : Exception(message, cause)
