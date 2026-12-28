package com.buddyapps.ehreader.ui.navigation

import android.content.Intent
import com.buddyapps.ehreader.domain.model.SourceSite

object GalleryDeepLink {
    fun sourceSite(deepLinkIntent: Intent?, routeGid: Long, routeSite: SourceSite): SourceSite {
        val data = deepLinkIntent?.data ?: return routeSite
        return sourceSite(data.host, data.pathSegments.getOrNull(1)?.toLongOrNull(), routeGid, routeSite)
    }

    fun sourceSite(host: String?, pathGid: Long?, routeGid: Long, routeSite: SourceSite): SourceSite {
        if (pathGid != routeGid) return routeSite
        val value = host.orEmpty()
        return when {
            value.contains("exhentai") -> SourceSite.EX_HENTAI
            value.contains("e-hentai") -> SourceSite.E_HENTAI
            else -> routeSite
        }
    }
}
