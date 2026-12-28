package com.buddyapps.ehreader.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppUpdateParseTest {
    @Test
    fun picksNewerPrereleaseWhenAllowed() {
        val raw = """
            [{"draft":false,"prerelease":true,"tag_name":"v1.7.0-test.5","body":"versionCode: 42","assets":[{"name":"ExLeitor-v1.7.0-test.5.apk","browser_download_url":"https://example.test/app.apk"}]}]
        """.trimIndent()
        val update = AppUpdateChecker.parse(raw, includePrerelease = true, currentVersionCode = 41)
        assertEquals("v1.7.0-test.5", update?.tag)
    }

    @Test
    fun ignoresPrereleaseWhenDisabled() {
        val raw = """
            [{"draft":false,"prerelease":true,"tag_name":"v1.7.0-test.5","body":"versionCode: 42","assets":[{"name":"ExLeitor-v1.7.0-test.5.apk","browser_download_url":"https://example.test/app.apk"}]}]
        """.trimIndent()
        assertNull(AppUpdateChecker.parse(raw, includePrerelease = false, currentVersionCode = 41))
    }
}
