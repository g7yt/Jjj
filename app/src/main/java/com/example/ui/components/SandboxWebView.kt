package com.example.ui.components

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.LocalForgeColors

/**
 * Isolated WebView preview sandbox for untrusted AI-generated HTML/CSS/JS.
 * - No native JS bridge (`addJavascriptInterface` omitted)
 * - File & content URI access disabled
 * - External navigations blocked
 * - Strict CSP injected by ProjectBundler
 * - Console errors forwarded cleanly to the Diagnostics panel
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SandboxWebView(
    htmlPayload: String,
    revision: Int,
    onConsoleMessage: (level: String, message: String, source: String, line: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val forge = LocalForgeColors.current
    key(revision) {
        AndroidView(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, forge.borderSubtle, RoundedCornerShape(12.dp)),
            factory = { context ->
                WebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = false
                        allowFileAccess = false
                        allowContentAccess = false
                        javaScriptCanOpenWindowsAutomatically = false
                        setSupportMultipleWindows(false)
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        cacheMode = WebSettings.LOAD_NO_CACHE
                        builtInZoomControls = true
                        displayZoomControls = false
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val scheme = request?.url?.scheme?.lowercase().orEmpty()
                            return scheme != "about" && scheme != "data"
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(msg: ConsoleMessage?): Boolean {
                            if (msg != null) {
                                onConsoleMessage(
                                    msg.messageLevel().name,
                                    msg.message(),
                                    msg.sourceId().orEmpty(),
                                    msg.lineNumber()
                                )
                            }
                            return true
                        }
                    }
                    loadDataWithBaseURL(null, htmlPayload, "text/html", "UTF-8", null)
                }
            },
            update = { webView ->
                webView.loadDataWithBaseURL(null, htmlPayload, "text/html", "UTF-8", null)
            }
        )
    }
}
