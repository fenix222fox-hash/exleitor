package com.buddyapps.ehreader.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateParseTest {
    @Test
    fun picksNewerPrereleaseWhenAllowed() {
        val raw = """
            [{"draft":false,"prerelease":true,"tag_name":"v1.7.0-test.5","body":"versionCode: 42","assets":[{"name":"ExLeitor-v1.7.0-test.5.apk","browser_download_url":"https://github.com/fenix222fox-hash/exleitor/releases/download/v1.7.0-test.5/ExLeitor-v1.7.0-test.5.apk"}]}]
        """.trimIndent()
        val update = AppUpdateChecker.parse(raw, includePrerelease = true, currentVersionCode = 41)
        assertEquals("v1.7.0-test.5", update?.tag)
    }

    @Test
    fun ignoresPrereleaseWhenDisabled() {
        val raw = """
            [{"draft":false,"prerelease":true,"tag_name":"v1.7.0-test.5","body":"versionCode: 42","assets":[{"name":"ExLeitor-v1.7.0-test.5.apk","browser_download_url":"https://github.com/fenix222fox-hash/exleitor/releases/download/v1.7.0-test.5/ExLeitor-v1.7.0-test.5.apk"}]}]
        """.trimIndent()
        assertNull(AppUpdateChecker.parse(raw, includePrerelease = false, currentVersionCode = 41))
    }

    @Test
    fun rejectsDownloadUrlOutsideGitHub() {
        val raw = """
            [{"draft":false,"prerelease":false,"tag_name":"v1.7.0","body":"versionCode: 44","assets":[{"name":"ExLeitor-v1.7.0.apk","browser_download_url":"https://example.test/app.apk"}]}]
        """.trimIndent()
        assertNull(AppUpdateChecker.parse(raw, includePrerelease = false, currentVersionCode = 41))
    }

    @Test
    fun allowsGitHubReleaseHosts() {
        assertTrue(UpdateApkPolicy.isAllowedDownloadUrl("https://github.com/fenix222fox-hash/exleitor/releases/download/v1.7.0/ExLeitor-v1.7.0.apk"))
        assertTrue(UpdateApkPolicy.isAllowedDownloadUrl("https://release-assets.githubusercontent.com/github-production-release-asset/1/file"))
        assertFalse(UpdateApkPolicy.isAllowedDownloadUrl("http://github.com/fenix222fox-hash/exleitor/releases/download/v1.7.0/ExLeitor-v1.7.0.apk"))
        assertFalse(UpdateApkPolicy.isAllowedDownloadUrl("https://evil.example/ExLeitor-v1.7.0.apk"))
    }

    @Test
    fun requiresMatchingSigningCertificate() {
        assertTrue(UpdateApkPolicy.certificatesMatch(listOf("abc"), listOf("abc", "def")))
        assertFalse(UpdateApkPolicy.certificatesMatch(listOf("abc"), listOf("def")))
        assertFalse(UpdateApkPolicy.certificatesMatch(emptyList(), listOf("abc")))
    }
}
