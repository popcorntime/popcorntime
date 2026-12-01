package app.popcorntime.tv.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.popcorntime.tv.R
import app.popcorntime.tv.graphql.fragment.MediaCard
import app.popcorntime.tv.ui.components.MediaCardView
import app.popcorntime.tv.ui.theme.Safe

@Composable
fun HomeScreen(vm: HomeViewModel, onOpen: (Int) -> Unit, onSearch: () -> Unit, onSettings: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().padding(vertical = Safe.vertical)) {
        Row(
            Modifier.padding(horizontal = Safe.horizontal),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Button(onClick = onSearch) { Text(stringResource(R.string.nav_search)) }
            Button(onClick = onSettings) { Text(stringResource(R.string.nav_settings)) }
        }
        Spacer(Modifier.height(16.dp))
        when (val s = state) {
            HomeUiState.Loading -> Centered { Text(stringResource(R.string.loading)) }
            HomeUiState.Error -> Centered {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.home_error), style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = vm::load) { Text(stringResource(R.string.retry)) }
                }
            }
            is HomeUiState.Content -> LazyColumn(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                item { MediaRow(R.string.home_top_movies, s.rows.topMovies, onOpen) }
                item { MediaRow(R.string.home_top_shows, s.rows.topShows, onOpen) }
                item { MediaRow(R.string.home_new_movies, s.rows.newMovies, onOpen) }
                item { MediaRow(R.string.home_new_shows, s.rows.newShows, onOpen) }
            }
        }
    }
}

@Composable
private fun MediaRow(@StringRes title: Int, items: List<MediaCard>, onOpen: (Int) -> Unit) {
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
            items(items, key = { it.id }) { media -> MediaCardView(media, onClick = { onOpen(media.id) }) }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}
