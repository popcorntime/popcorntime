package app.popcorntime.tv.ui.details

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.popcorntime.tv.R

/** Placeholder. M2 adds backdrop, overview, providers, trailers, and reactions for [id]. */
@Composable
fun DetailsScreen(@Suppress("UNUSED_PARAMETER") id: Int) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.details_coming), style = MaterialTheme.typography.bodyLarge)
    }
}
