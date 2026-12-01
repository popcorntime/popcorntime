package app.popcorntime.tv

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import app.popcorntime.tv.ui.PopcornRoot
import app.popcorntime.tv.ui.theme.PopcornTheme

/** AppCompatActivity, so the app language follows the account on Android 12 and lower too. */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as PopcornApp).container
        setContent {
            PopcornTheme {
                PopcornRoot(container)
            }
        }
    }
}
