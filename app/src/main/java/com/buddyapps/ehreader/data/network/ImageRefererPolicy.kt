package com.buddyapps.ehreader.data.network

import com.buddyapps.ehreader.domain.model.SourceSite

object ImageRefererPolicy {
    fun refererFor(host: String, sourceSite: SourceSite): String {
        val normalized = host.lowercase()
        return if (normalized.contains("exhentai") || sourceSite == SourceSite.EX_HENTAI) {
            "https://exhentai.org/"
        } else {
            "https://e-hentai.org/"
        }
    }

    fun siteAfterLogout(): SourceSite = SourceSite.E_HENTAI

    fun siteForLoggedOutRoute(routeSite: SourceSite, loggedIn: Boolean): SourceSite {
        return if (!loggedIn && routeSite == SourceSite.EX_HENTAI) SourceSite.E_HENTAI else routeSite
    }
}
