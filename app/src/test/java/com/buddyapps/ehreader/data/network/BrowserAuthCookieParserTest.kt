package com.buddyapps.ehreader.data.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserAuthCookieParserTest {
    @Test fun keepsCookieDomainsAndSessionExpiryFromEachBrowserUrl() {
        val cookies = BrowserAuthCookieParser.parse(
            mapOf("https://forums.e-hentai.org/" to "theme=dark; ipb_member_id=42; ipb_pass_hash=abc=def",
                "https://exhentai.org/" to "igneous=mystery-value; tracking=ignored")
        )
        assertEquals(setOf("ipb_member_id", "ipb_pass_hash", "igneous"), cookies.map { it.name }.toSet())
        assertEquals("forums.e-hentai.org", cookies.first { it.name == "ipb_member_id" }.domain)
        assertEquals("exhentai.org", cookies.first { it.name == "igneous" }.domain)
        assertTrue(cookies.first { it.name == "ipb_member_id" }.expiresAt > System.currentTimeMillis() + 365L * 24 * 60 * 60 * 1000)
        assertEquals("abc=def", cookies.first { it.name == "ipb_pass_hash" }.value)
    }

    @Test fun duplicateNamesFromDifferentHostsStayDistinctAndDeletedValuesAreIgnored() {
        val cookies = BrowserAuthCookieParser.parse(
            mapOf("https://e-hentai.org/" to "ipb_member_id=42; ipb_pass_hash=secret",
                "https://exhentai.org/" to "ipb_member_id=43; ipb_pass_hash=deleted; sk=")
        )
        assertEquals(2, cookies.count { it.name == "ipb_member_id" })
        assertTrue(cookies.none { it.name == "ipb_pass_hash" && it.value == "deleted" })
        assertTrue(cookies.none { it.name == "sk" })
    }

    @Test fun sessionCookiesNeverExpireByTimestampComparison() {
        assertTrue(CookieExpiryPolicy.isSession(Long.MIN_VALUE))
        assertTrue(CookieExpiryPolicy.isValid(Long.MIN_VALUE, System.currentTimeMillis()))
        assertTrue(CookieExpiryPolicy.isSession(253402300799999L))
        assertTrue(CookieExpiryPolicy.isValid(System.currentTimeMillis() + 1000, System.currentTimeMillis()))
        assertTrue(!CookieExpiryPolicy.isValid(System.currentTimeMillis() - 1000, System.currentTimeMillis()))
    }
}
