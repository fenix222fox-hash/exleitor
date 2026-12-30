package com.buddyapps.ehreader.data.network

import com.buddyapps.ehreader.domain.model.SourceSite
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageRefererPolicyTest {
    @Test
    fun eHentaiSourceUsesEHentaiRefererForHathHost() {
        assertEquals(
            "https://e-hentai.org/",
            ImageRefererPolicy.refererFor("abc.hath.network", SourceSite.E_HENTAI)
        )
    }

    @Test
    fun exhentaiSourceUsesExhentaiRefererEvenForHathHost() {
        assertEquals(
            "https://exhentai.org/",
            ImageRefererPolicy.refererFor("abc.hath.network", SourceSite.EX_HENTAI)
        )
    }

    @Test
    fun logoutResetsCatalogToEHentai() {
        assertEquals(SourceSite.E_HENTAI, ImageRefererPolicy.siteAfterLogout())
    }

    @Test
    fun logoutClearsSessionCookieNames() {
        assertEquals(
            setOf("ipb_member_id", "ipb_pass_hash", "igneous", "ipb_session_id", "sk"),
            PersistentCookieJar.AUTH_COOKIE_NAMES
        )
    }

    @Test
    fun loggedOutExhentaiRouteFallsBackToEHentai() {
        assertEquals(
            SourceSite.E_HENTAI,
            ImageRefererPolicy.siteForLoggedOutRoute(SourceSite.EX_HENTAI, loggedIn = false)
        )
        assertEquals(
            SourceSite.EX_HENTAI,
            ImageRefererPolicy.siteForLoggedOutRoute(SourceSite.EX_HENTAI, loggedIn = true)
        )
    }
}
