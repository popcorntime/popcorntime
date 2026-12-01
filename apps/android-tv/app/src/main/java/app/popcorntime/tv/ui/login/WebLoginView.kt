package app.popcorntime.tv.ui.login

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Full-screen login page for Authorization Code with PKCE. The redirect to
 * http://127.0.0.1:8085/callback is caught here and never loaded.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebLoginView(url: String, isCallback: (String) -> Boolean, onCallback: (String) -> Unit) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                isFocusable = true
                isFocusableInTouchMode = true
                webViewClient = object : WebViewClient() {
                    private var handled = false

                    private fun intercept(target: String): Boolean {
                        if (!isCallback(target)) return false
                        if (!handled) {
                            handled = true
                            onCallback(target)
                        }
                        return true
                    }

                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                        intercept(request.url.toString())

                    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                        // Safety net for redirects that skip shouldOverrideUrlLoading.
                        if (intercept(url)) view.stopLoading() else super.onPageStarted(view, url, favicon)
                    }
                }
                loadUrl(url)
                requestFocus()
            }
        },
        onRelease = { it.destroy() },
    )
}
