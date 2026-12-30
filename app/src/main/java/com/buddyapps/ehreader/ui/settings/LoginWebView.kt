package com.buddyapps.ehreader.ui.settings

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.buddyapps.ehreader.R

private const val FORUM_LOGIN_URL = "https://forums.e-hentai.org/index.php?act=Login&CODE=00"
private val SESSION_COOKIE_URLS = listOf(
    "https://forums.e-hentai.org/",
    "https://e-hentai.org/",
    "https://exhentai.org/"
)

internal fun isAllowedLoginHost(host: String?): Boolean {
    val value = host?.lowercase().orEmpty()
    return value == "forums.e-hentai.org" ||
        value == "e-hentai.org" ||
        value == "www.e-hentai.org" ||
        value == "exhentai.org" ||
        value == "challenges.cloudflare.com" ||
        value.endsWith(".cloudflare.com")
}

private fun isAllowedLoginUrl(uri: Uri): Boolean =
    uri.scheme == "https" && isAllowedLoginHost(uri.host)

private const val LOGIN_FIT_SCRIPT = """
(function() {
  try {
    if (document.title && document.title.indexOf('Just a moment') >= 0) return;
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
    style.textContent = 'body{font-size:16px!important;} input[type=text],input[type=password]{font-size:16px!important;min-height:44px!important;}';
  } catch (e) {}
})();
"""

@Composable
fun LoginWebView(
    modifier: Modifier = Modifier,
    onEvent: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableStateOf(0) }

    Box(modifier = modifier.fillMaxSize()) {
        if (!failed) {
            androidx.compose.runtime.key(reloadKey) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = {
                    WebView(context).apply {
                        setBackgroundColor(android.graphics.Color.WHITE)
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
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest): Boolean {
                                val allowed = isAllowedLoginUrl(request.url)
                                if (!allowed) onEvent("blocked host=${request.url.host ?: "none"}")
                                return !allowed
                            }

                            @Suppress("DEPRECATION")
                            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                                val uri = url?.let(Uri::parse)
                                val allowed = uri != null && isAllowedLoginUrl(uri)
                                if (!allowed) onEvent("blocked host=${uri?.host ?: "none"}")
                                return !allowed
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                loading = true
                                failed = false
                                onEvent("start host=${url?.let(Uri::parse)?.host ?: "none"}")
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                loading = false
                                onEvent("finish host=${url?.let(Uri::parse)?.host ?: "none"}")
                                view?.evaluateJavascript(LOGIN_FIT_SCRIPT, null)
                            }

                            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                if (request?.isForMainFrame != true) return
                                loading = false
                                failed = true
                                onEvent("error host=${request.url.host ?: "none"} code=${error?.errorCode ?: -1}")
                            }
                        }
                        webChromeClient = WebChromeClient()
                        onEvent("load")
                        loadUrl(FORUM_LOGIN_URL)
                    }
                },
                onRelease = { view ->
                    view.stopLoading()
                    view.webChromeClient = null
                    view.webViewClient = WebViewClient()
                    view.removeAllViews()
                    view.destroy()
                }
            )
            }
        }
        if (loading && !failed) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }
        if (failed) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(stringResource(R.string.settings_login_page_error), color = MaterialTheme.colorScheme.onSurface)
                TextButton(onClick = {
                    failed = false
                    loading = true
                    reloadKey++
                    onEvent("retry")
                }) {
                    Text(stringResource(R.string.settings_login_page_retry))
                }
            }
        }
    }
}

fun readLoginCookiesFromWebView(): Map<String, String> {
    CookieManager.getInstance().flush()
    return SESSION_COOKIE_URLS.associateWith { url ->
        CookieManager.getInstance().getCookie(url).orEmpty()
    }
}
