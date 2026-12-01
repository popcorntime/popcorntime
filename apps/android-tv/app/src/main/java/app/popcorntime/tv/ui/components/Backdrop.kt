package app.popcorntime.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.tv.material3.MaterialTheme
import app.popcorntime.tv.data.api.Images
import coil.compose.AsyncImage

/** Full-bleed backdrop that fades into the page on the left and bottom, so text on it stays readable. */
@Composable
fun Backdrop(imageId: String?, modifier: Modifier = Modifier) {
    val page = MaterialTheme.colorScheme.background
    Box(modifier) {
        AsyncImage(
            model = Images.backdrop(imageId),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(0f to page, 0.55f to page.copy(alpha = 0.6f), 1f to Color.Transparent),
            ),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0.6f to Color.Transparent, 1f to page),
            ),
        )
    }
}
