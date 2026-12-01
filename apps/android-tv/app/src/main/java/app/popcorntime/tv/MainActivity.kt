package app.popcorntime.tv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import app.popcorntime.tv.ui.PopcornRoot
import app.popcorntime.tv.ui.theme.PopcornTheme

/** AppCompatActivity, so the app language follows the account on Android 12 and lower too. */
class MainActivity : AppCompatActivity() {
    /** A link from the TV home screen, until navigation has taken it. */
    private var deepLink by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) deepLink = intent?.data
        val container = (application as PopcornApp).container
        setContent {
            PopcornTheme {
                PopcornRoot(container, deepLink = deepLink, onDeepLinkHandled = { deepLink = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.data?.let { deepLink = it }
    }
}
