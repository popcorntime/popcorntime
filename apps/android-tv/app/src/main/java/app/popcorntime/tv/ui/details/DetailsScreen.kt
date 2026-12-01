package app.popcorntime.tv.ui.details

import android.widget.Toast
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import app.popcorntime.tv.R
import app.popcorntime.tv.data.api.Images
import app.popcorntime.tv.data.api.Links
import app.popcorntime.tv.data.model.MediaDetails
import app.popcorntime.tv.data.model.Reaction
import app.popcorntime.tv.data.model.VideoSource
import app.popcorntime.tv.data.model.WatchOption
import app.popcorntime.tv.i18n.DesktopStrings
import app.popcorntime.tv.data.model.Trailer
import app.popcorntime.tv.ui.common.openPlayStoreSearch
import app.popcorntime.tv.ui.common.openUrl
import app.popcorntime.tv.ui.components.Backdrop
import app.popcorntime.tv.ui.theme.Safe
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun DetailsScreen(
    vm: DetailsViewModel,
    onTrailer: (Trailer) -> Unit,
    resolveLink: suspend (String) -> String,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    when (val s = state) {
        DetailsUiState.Loading -> Centered { Text(stringResource(R.string.loading)) }
        DetailsUiState.Error -> Centered {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.details_error), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))
                Button(onClick = vm::load) { Text(stringResource(R.string.retry)) }
            }
        }
        is DetailsUiState.Content -> Content(s, onReact = vm::toggle, onTrailer = onTrailer, resolveLink = resolveLink)
    }
}

@Composable
private fun Content(
    state: DetailsUiState.Content,
    onReact: (Reaction) -> Unit,
    onTrailer: (Trailer) -> Unit,
    resolveLink: suspend (String) -> String,
) {
    val d = state.details
    val context = LocalContext.current
    val resources = LocalResources.current // Follows language changes, unlike the context's.
    val cantOpen = stringResource(R.string.details_cant_open)
    val scope = rememberCoroutineScope()
    // Provider app first (through the resolved address), then Google Play to install it, then a message.
    val watch: (WatchOption) -> Unit = { option ->
        scope.launch {
            val url = resolveLink(Links.watch(option.urlHash, state.country))
            when {
                context.openUrl(url) -> Unit
                context.openPlayStoreSearch(option.providerName) ->
                    Toast.makeText(context, resources.getString(R.string.details_install_provider, option.providerName), Toast.LENGTH_LONG).show()
                else -> Toast.makeText(context, cantOpen, Toast.LENGTH_LONG).show()
            }
        }
    }
    val firstFocus = remember { FocusRequester() }

    Box(Modifier.fillMaxSize()) {
        Backdrop(d.backdrop, Modifier.fillMaxWidth().height(480.dp))
        LazyColumn(
            contentPadding = PaddingValues(horizontal = Safe.horizontal, vertical = Safe.vertical),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item { Header(d) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ReactionButton(R.string.details_like, d.reaction == Reaction.LIKE, Modifier.focusRequester(firstFocus)) {
                        onReact(Reaction.LIKE)
                    }
                    ReactionButton(R.string.details_dislike, d.reaction == Reaction.DISLIKE) { onReact(Reaction.DISLIKE) }
                }
                if (state.reactionFailed) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.details_reaction_failed), color = MaterialTheme.colorScheme.primary)
                }
            }
            item { WatchOptions(d.watchOptions, onOpen = watch) }
            if (d.trailers.isNotEmpty()) {
                item {
                    Section(stringResource(R.string.details_trailers)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            itemsIndexed(d.trailers) { i, trailer ->
                                val source = if (trailer.source == VideoSource.YOUTUBE) "YouTube" else "Rumble"
                                OutlinedButton(onClick = { onTrailer(trailer) }) {
                                    Text(stringResource(R.string.details_trailer, i + 1, source))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }
}

@Composable
private fun Header(d: MediaDetails) {
    Column(Modifier.widthIn(max = 640.dp).padding(top = 96.dp)) {
        Text(d.title, style = MaterialTheme.typography.displaySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        val genres = d.genres.take(3).map { raw -> DesktopStrings.genre(raw)?.let { stringResource(it) } ?: genreLabel(raw) }
        val meta = listOfNotNull(d.year?.toString(), d.runtime?.let(::formatRuntime)) + genres
        if (meta.isNotEmpty()) Text(meta.joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
        d.tagline?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, style = MaterialTheme.typography.titleMedium)
        }
        d.overview?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, style = MaterialTheme.typography.bodyLarge, maxLines = 5, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ReactionButton(label: Int, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick, modifier = modifier, colors = ButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.primary)) {
            Text(stringResource(label))
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) { Text(stringResource(label)) }
    }
}

@Composable
private fun WatchOptions(options: List<WatchOption>, onOpen: (WatchOption) -> Unit) {
    Section(stringResource(R.string.details_where_to_watch)) {
        if (options.isEmpty()) {
            Text(stringResource(R.string.details_no_providers), style = MaterialTheme.typography.bodyLarge)
            return@Section
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(options, key = { it.providerId + it.urlHash }) { option ->
                Card(onClick = { onOpen(option) }, modifier = Modifier.width(180.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(
                            model = Images.logo(option.logo),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(option.providerName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (option.priceTypes.isNotEmpty()) {
                                Text(
                                    option.priceTypes.map { raw -> DesktopStrings.priceType(raw)?.let { stringResource(it) } ?: priceLabel(raw) }
                                        .joinToString(", "),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

/** Fallback for a genre the dictionaries don't have yet: SCIENCE_FICTION → Science fiction. */
internal fun genreLabel(raw: String): String = raw.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

internal fun priceLabel(raw: String): String = when (raw) {
    "FLATRATE" -> "Subscription"
    else -> genreLabel(raw)
}

/** The API sends runtime as minutes in a string, such as "128". Anything else shows as sent. */
internal fun formatRuntime(raw: String): String {
    val minutes = raw.trim().toIntOrNull() ?: return raw
    return if (minutes >= 60) "${minutes / 60} h ${minutes % 60} min" else "$minutes min"
}
