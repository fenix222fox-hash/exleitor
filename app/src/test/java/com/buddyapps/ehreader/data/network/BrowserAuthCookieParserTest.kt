package com.buddyapps.ehreader.data.network

import org.junit.Assert.assertEquals
import org.junit.Test

class BrowserAuthCookieParserTest {
    @Test fun importsOnlySessionCookiesFromBrowserHeaders() {
        assertEquals(
            mapOf("ipb_member_id" to "42", "ipb_pass_hash" to "abc=def", "igneous" to "mystery-value"),
            BrowserAuthCookieParser.parse(
                mapOf("https://forums.e-hentai.org/" to "theme=dark; ipb_member_id=42; ipb_pass_hash=abc=def",
                    "https://exhentai.org/" to "igneous=mystery-value; tracking=ignored")
            )
        )
    }

    @Test fun doesNotImportDeletedOrEmptyAuthCookies() {
        assertEquals(emptyMap<String, String>(), BrowserAuthCookieParser.parse(
            mapOf("https://e-hentai.org/" to "ipb_member_id=deleted; ipb_pass_hash=")
        ))
    }
}
