package com.buddyapps.ehreader.data.settings

import com.buddyapps.ehreader.domain.model.SourceSite

object CatalogSwitchPolicy {
    fun canSelect(site: SourceSite, loggedIn: Boolean): Boolean =
        site != SourceSite.EX_HENTAI || loggedIn
}
