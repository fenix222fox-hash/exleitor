package com.buddyapps.ehreader.ui.settings

import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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

@Composable
fun LoginWebView(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AndroidView(
        modifier = modifier.fillMaxWidth().height(420.dp),
        factory = {
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadsImagesAutomatically = true
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                webViewClient = WebViewClient()
                webChromeClient = WebChromeClient()
                loadUrl(FORUM_LOGIN_URL)
            }
        },
        update = { }
    )
}

fun readLoginCookiesFromWebView(): Map<String, String> {
    CookieManager.getInstance().flush()
    return SESSION_COOKIE_URLS.associateWith { url ->
        CookieManager.getInstance().getCookie(url).orEmpty()
    }
}
