package app.popcorntime.tv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

private val Brand = Color(0xFFE5484D)

private val Colors = darkColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    background = Color(0xFF0F0F12),
    surface = Color(0xFF1A1A1F),
    onSurface = Color(0xFFEDEDEF),
    onBackground = Color(0xFFEDEDEF),
)

/** Overscan-safe padding for TV: 48 dp sides, 27 dp top and bottom. */
object Safe {
    val horizontal = 48.dp
    val vertical = 27.dp
}

@Composable
fun PopcornTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
