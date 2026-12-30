package com.buddyapps.ehreader.ui.settings

import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp

private const val FORUM_LOGIN_URL = "https://forums.e-hentai.org/index.php?act=Login&CODE=00"
private val SESSION_COOKIE_URLS = listOf(
    "https://forums.e-hentai.org/",
    "https://e-hentai.org/",
    "https://exhentai.org/"
)
private val ALLOWED_LOGIN_HOSTS = setOf(
    "forums.e-hentai.org",
    "e-hentai.org",
    "www.e-hentai.org",
    "exhentai.org"
)

private fun isAllowedLoginUrl(uri: Uri): Boolean =
    uri.scheme == "https" && uri.host in ALLOWED_LOGIN_HOSTS

@Composable
fun LoginWebView(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = {
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.domStorageEnabled = true
                settings.loadsImagesAutomatically = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.setSupportMultipleWindows(false)
                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                settings.safeBrowsingEnabled = true
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest): Boolean =
                        !isAllowedLoginUrl(request.url)

                    @Suppress("DEPRECATION")
                    override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean =
                        url?.let { !isAllowedLoginUrl(Uri.parse(it)) } ?: true
                }
                webChromeClient = WebChromeClient()
                loadUrl(FORUM_LOGIN_URL)
            }
        },
        update = { },
        onRelease = { view ->
            view.stopLoading()
            view.webChromeClient = null
            view.webViewClient = WebViewClient()
            view.removeAllViews()
            view.destroy()
        }
    )
}

fun readLoginCookiesFromWebView(): Map<String, String> {
    CookieManager.getInstance().flush()
    return SESSION_COOKIE_URLS.associateWith { url ->
        CookieManager.getInstance().getCookie(url).orEmpty()
    }
}
