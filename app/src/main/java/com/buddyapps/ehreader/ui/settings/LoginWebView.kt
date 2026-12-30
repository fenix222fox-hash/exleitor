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

private const val FORUM_LOGIN_URL = "https://forums.e-hentai.org/index.php?act=Login&CODE=00"
private const val MOBILE_LOGIN_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 11; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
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

private const val LOGIN_FIT_SCRIPT = """
(function() {
  var meta = document.querySelector('meta[name=viewport]');
  if (!meta) {
    meta = document.createElement('meta');
    meta.name = 'viewport';
    document.head.appendChild(meta);
  }
  meta.setAttribute('content', 'width=device-width, initial-scale=1, maximum-scale=3');
  var style = document.getElementById('exleitor-login-fit');
  if (!style) {
    style = document.createElement('style');
    style.id = 'exleitor-login-fit';
    document.head.appendChild(style);
  }
  style.textContent = [
    'html, body { min-width: 0 !important; width: 100% !important; max-width: 100% !important; overflow-x: hidden !important; }',
    'body { font-size: 16px !important; line-height: 1.4 !important; }',
    '#ipbwrapper, .ipbwrapper, #content, .borderwrap, #loginform, form, table, td { max-width: 100% !important; width: auto !important; box-sizing: border-box !important; }',
    'input[type=text], input[type=password], input[type=submit], input[type=button], button { font-size: 16px !important; min-height: 44px !important; max-width: 100% !important; box-sizing: border-box !important; }',
    'input[type=text], input[type=password] { width: 100% !important; }'
  ].join('');
})();
"""

private fun isAllowedLoginUrl(uri: Uri): Boolean =
    uri.scheme == "https" && uri.host in ALLOWED_LOGIN_HOSTS

private fun fitLoginPage(view: WebView) {
    view.evaluateJavascript(LOGIN_FIT_SCRIPT, null)
}

@Composable
fun LoginWebView(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = {
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.userAgentString = MOBILE_LOGIN_USER_AGENT
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = false
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.textZoom = 100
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

                    override fun onPageFinished(view: WebView?, url: String?) {
                        view?.let(::fitLoginPage)
                    }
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
