package app.popcorntime.tv.ui.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.KeyEvent
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import app.popcorntime.tv.R
import app.popcorntime.tv.data.api.Links
import app.popcorntime.tv.data.model.Trailer
import app.popcorntime.tv.data.model.VideoSource
import app.popcorntime.tv.ui.common.SignInPrompt
import app.popcorntime.tv.ui.common.openUrl

/**
 * Plays a trailer inside the app with the YouTube or Rumble embed player.
 * Back closes it; it also closes by itself when the trailer ends.
 */
@Composable
fun TrailerPlayer(trailer: Trailer, onClose: () -> Unit) {
    val context = LocalContext.current
    var failed by remember(trailer) { mutableStateOf(false) }
    if (failed) {
        // Some videos don't allow embedding: offer the YouTube app or a browser instead.
        SignInPrompt(
            message = stringResource(R.string.player_failed),
            buttonLabel = stringResource(R.string.player_open_elsewhere),
            onSignIn = { if (context.openUrl(Links.trailer(trailer))) onClose() },
        )
        return
    }
    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx -> PlayerWebView(ctx, trailer, onEnded = onClose, onFailed = { failed = true }) },
            onRelease = { it.destroy() },
        )
    }
}

/** HTML for the embed. Loaded with an https base URL, so YouTube gets the referrer it requires. */
internal fun playerHtml(trailer: Trailer): String = when (trailer.source) {
    VideoSource.YOUTUBE -> """
        <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
        <style>html,body,#p{margin:0;width:100%;height:100%;background:#000;overflow:hidden}</style></head>
        <body><div id="p"></div>
        <script src="https://www.youtube.com/iframe_api"></script>
        <script>
        var player;
        function onYouTubeIframeAPIReady() {
          player = new YT.Player('p', {
            width: '100%', height: '100%', videoId: ${jsString(trailer.videoId)},
            playerVars: { autoplay: 1, controls: 1, rel: 0, playsinline: 1, origin: '$BASE_URL' },
            events: {
              onReady: function (e) { e.target.playVideo(); },
              onStateChange: function (e) { if (e.data === 0) PopcornTV.ended(); },
              onError: function (e) { PopcornTV.failed(e.data); }
            }
          });
        }
        function toggle() { if (!player) return; player.getPlayerState() === 1 ? player.pauseVideo() : player.playVideo(); }
        function seek(s) { if (player) player.seekTo(Math.max(0, player.getCurrentTime() + s), true); }
        </script></body></html>
    """.trimIndent()
    VideoSource.RUMBLE -> """
        <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
        <style>html,body,iframe{margin:0;width:100%;height:100%;border:0;background:#000;overflow:hidden}</style></head>
        <body><iframe src="https://rumble.com/embed/${trailer.videoId.filter { it.isLetterOrDigit() }}/?autoplay=2"
          allow="autoplay; fullscreen" allowfullscreen></iframe>
        <script>function toggle() {} function seek(s) {}</script></body></html>
    """.trimIndent()
}

private const val BASE_URL = "https://popcorntime.app"

private fun jsString(value: String) = "'" + value.filter { it.isLetterOrDigit() || it == '-' || it == '_' } + "'"

/** A WebView that turns remote keys into player commands. */
@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
private class PlayerWebView(
    context: Context,
    trailer: Trailer,
    private val onEnded: () -> Unit,
    private val onFailed: () -> Unit,
) : WebView(context) {
    init {
        setBackgroundColor(Color.BLACK)
        keepScreenOn = true
        isFocusable = true
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        webChromeClient = WebChromeClient()
        addJavascriptInterface(Bridge(), "PopcornTV")
        loadDataWithBaseURL("$BASE_URL/", playerHtml(trailer), "text/html", "utf-8", null)
        requestFocus()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val command = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> "toggle()"
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> "seek(-10)"
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> "seek(10)"
            else -> return super.dispatchKeyEvent(event) // Back and the rest go to the app.
        }
        if (event.action == KeyEvent.ACTION_UP) evaluateJavascript(command, null)
        return true
    }

    private inner class Bridge {
        @JavascriptInterface fun ended() = post { onEnded() }

        // YouTube error codes 101 and 150 mean the owner doesn't allow embedding.
        @JavascriptInterface fun failed(@Suppress("UNUSED_PARAMETER") code: Int) = post { onFailed() }
    }
}
