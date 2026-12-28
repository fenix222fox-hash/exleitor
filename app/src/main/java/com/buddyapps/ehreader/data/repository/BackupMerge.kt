package com.buddyapps.ehreader.data.repository

import com.buddyapps.ehreader.data.local.GalleryEntity
import java.net.URI

object BackupMerge {
    private val allowedCoverHosts = listOf(
        "e-hentai.org",
        "exhentai.org",
        "ehgt.org",
        "hath.network"
    )

    fun sanitizedCoverUrl(raw: String): String {
        val value = raw.trim()
        if (value.isBlank() || value.equals("null", ignoreCase = true)) return ""
        val uri = runCatching { URI(value) }.getOrNull() ?: return ""
        if (uri.scheme != "https") return ""
        val host = uri.host?.lowercase().orEmpty()
        val allowed = allowedCoverHosts.any { host == it || host.endsWith(".$it") }
        return if (allowed) value else ""
    }

    fun merge(existing: GalleryEntity?, imported: GalleryEntity): GalleryEntity {
        val clean = imported.copy(
            token = imported.token.takeUnless { it.equals("null", true) }.orEmpty(),
            coverUrl = sanitizedCoverUrl(imported.coverUrl)
        )
        if (existing == null) return clean
        val importedIsNewerRead = clean.lastReadAt > existing.lastReadAt
        return clean.copy(
            isFavorite = existing.isFavorite || clean.isFavorite,
            favoritedAt = maxOf(existing.favoritedAt, clean.favoritedAt),
            lastReadPage = if (importedIsNewerRead) clean.lastReadPage else existing.lastReadPage,
            lastReadAt = maxOf(existing.lastReadAt, clean.lastReadAt),
            coverUrl = clean.coverUrl.ifBlank { existing.coverUrl }
        )
    }
}
