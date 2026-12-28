package com.buddyapps.ehreader.data.update

import java.net.URI

object UpdateApkPolicy {
    private val allowedHosts = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com"
    )

    fun isAllowedDownloadUrl(raw: String): Boolean {
        val uri = runCatching { URI(raw) }.getOrNull() ?: return false
        if (uri.scheme != "https") return false
        val host = uri.host?.lowercase().orEmpty()
        return host in allowedHosts || host.endsWith(".githubusercontent.com")
    }

    fun certificatesMatch(installed: Collection<String>, apk: Collection<String>): Boolean {
        if (installed.isEmpty() || apk.isEmpty()) return false
        return installed.any { it in apk }
    }
}
