package com.buddyapps.ehreader.domain.source

import com.buddyapps.ehreader.domain.model.GalleryDetail
import com.buddyapps.ehreader.domain.model.GalleryPage
import com.buddyapps.ehreader.domain.model.PageChunk
import com.buddyapps.ehreader.domain.model.PagedGalleryResult
import com.buddyapps.ehreader.domain.model.SearchFilter
import com.buddyapps.ehreader.domain.model.SourceSite

interface HentaiSource {
    val sourceId: String

    suspend fun search(
        filter: SearchFilter,
        cursor: String? = null
    ): PagedGalleryResult

    suspend fun popular(cursor: String? = null): PagedGalleryResult

    suspend fun gallery(
        gid: Long,
        token: String,
        site: SourceSite? = null
    ): GalleryDetail

    suspend fun pages(
        gid: Long,
        token: String,
        chunkIndex: Int,
        site: SourceSite? = null
    ): PageChunk

    suspend fun resolvePageImage(
        page: GalleryPage,
        preferOriginal: Boolean = false,
        useReloadKey: Boolean = false,
        site: SourceSite? = null
    ): GalleryPage
}
