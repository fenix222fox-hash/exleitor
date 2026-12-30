package com.buddyapps.ehreader.ui.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginHostPolicyTest {
    @Test
    fun allowsForumAndCloudflareChallengeHosts() {
        assertTrue(isAllowedLoginHost("forums.e-hentai.org"))
        assertTrue(isAllowedLoginHost("challenges.cloudflare.com"))
        assertFalse(isAllowedLoginHost("example.com"))
    }
}
