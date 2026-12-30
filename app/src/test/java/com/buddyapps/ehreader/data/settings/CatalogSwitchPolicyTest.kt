package com.buddyapps.ehreader.data.settings

import com.buddyapps.ehreader.domain.model.SourceSite
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogSwitchPolicyTest {
    @Test
    fun exhentaiRequiresLogin() {
        assertTrue(CatalogSwitchPolicy.canSelect(SourceSite.E_HENTAI, loggedIn = false))
        assertFalse(CatalogSwitchPolicy.canSelect(SourceSite.EX_HENTAI, loggedIn = false))
        assertTrue(CatalogSwitchPolicy.canSelect(SourceSite.EX_HENTAI, loggedIn = true))
    }
}
