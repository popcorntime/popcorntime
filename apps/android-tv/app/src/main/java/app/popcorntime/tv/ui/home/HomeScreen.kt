package app.popcorntime.tv.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.popcorntime.tv.R
import app.popcorntime.tv.data.model.Title
import app.popcorntime.tv.ui.components.Backdrop
import app.popcorntime.tv.ui.components.MediaCardView
import app.popcorntime.tv.ui.theme.Safe

@Composable
fun HomeScreen(
    vm: HomeViewModel,
    signedIn: Boolean,
    onOpen: (Int) -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onSignIn: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var focused by remember { mutableStateOf<Title?>(null) }

    Box(Modifier.fillMaxSize()) {
        val hero = focused ?: (state as? HomeUiState.Content)?.rows?.topMovies?.firstOrNull()
        Backdrop(hero?.backdrop, Modifier.fillMaxWidth().height(360.dp))

        Column(Modifier.fillMaxSize().padding(vertical = Safe.vertical)) {
            Row(
                Modifier.padding(horizontal = Safe.horizontal),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Button(onClick = onSearch) { Text(stringResource(R.string.nav_search)) }
                Button(onClick = onSettings) { Text(stringResource(R.string.settings_title)) }
                if (!signedIn) {
                    Button(onClick = onSignIn) { Text(stringResource(R.string.guest_sign_in)) }
                }
            }
            Hero(hero, Modifier.padding(horizontal = Safe.horizontal).height(180.dp))
            when (val s = state) {
                HomeUiState.Loading -> Centered { Text(stringResource(R.string.loading)) }
                HomeUiState.Error -> Centered {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.home_error), style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = vm::load) { Text(stringResource(R.string.retry)) }
                    }
                }
                is HomeUiState.Content -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    contentPadding = PaddingValues(bottom = 48.dp),
                ) {
                    item { MediaRow(R.string.home_top_movies, s.rows.topMovies, onOpen) { focused = it } }
                    item { MediaRow(R.string.home_top_shows, s.rows.topShows, onOpen) { focused = it } }
                    item { MediaRow(R.string.home_new_movies, s.rows.newMovies, onOpen) { focused = it } }
                    item { MediaRow(R.string.home_new_shows, s.rows.newShows, onOpen) { focused = it } }
                }
            }
        }
    }
}

/** Title and overview of the focused card, over its backdrop. */
@Composable
private fun Hero(title: Title?, modifier: Modifier) {
    Column(modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.Center) {
        if (title == null) return@Column
        Text(title.title, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        title.year?.let { Text(it.toString(), style = MaterialTheme.typography.bodyMedium) }
        title.overview?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MediaRow(
    @StringRes title: Int,
    items: List<Title>,
    onOpen: (Int) -> Unit,
    onFocus: (Title) -> Unit,
) {
    if (items.isEmpty()) return
    Column {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = Safe.horizontal),
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = Safe.horizontal),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(items, key = { it.id }) { media ->
                MediaCardView(media, onClick = { onOpen(media.id) }, onFocus = { onFocus(media) })
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}
