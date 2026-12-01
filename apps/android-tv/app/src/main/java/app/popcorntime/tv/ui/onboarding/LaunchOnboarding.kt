package app.popcorntime.tv.ui.onboarding

import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import app.popcorntime.tv.R
import app.popcorntime.tv.ui.theme.Safe
import kotlinx.coroutines.delay

private enum class LaunchStep { WELCOME, MANIFESTO, TIMELINE }

/**
 * Desktop's first-run screens, before any account: welcome, the narrated manifesto, the timeline.
 * Back steps back; Back on the welcome screen leaves the app.
 */
@Composable
fun LaunchOnboarding(onDone: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(LaunchStep.WELCOME) }
    BackHandler(enabled = step != LaunchStep.WELCOME) { step = LaunchStep.entries[step.ordinal - 1] }
    when (step) {
        LaunchStep.WELCOME -> Welcome(onNext = { step = LaunchStep.MANIFESTO })
        LaunchStep.MANIFESTO -> Manifesto(onNext = { step = LaunchStep.TIMELINE })
        LaunchStep.TIMELINE -> Timeline(onFinish = onDone)
    }
}

@Composable
private fun Welcome(onNext: () -> Unit) {
    val focus = remember { FocusRequester() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.onboarding_hello), fontSize = 64.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.onboarding_sound), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(32.dp))
            Button(onClick = onNext, modifier = Modifier.focusRequester(focus)) { Text(stringResource(R.string.onboarding_next)) }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/**
 * The manifesto: desktop's `intro.m4a` with the caption line that matches the audio, large.
 * Without audio, the captions run on the clock. It moves on by itself when the narration ends.
 */
@Composable
private fun Manifesto(onNext: () -> Unit) {
    val context = LocalContext.current
    val focus = remember { FocusRequester() }
    val cues = remember { runCatching { parseVtt(context.assets.open("intro.vtt").bufferedReader().readText()) }.getOrDefault(emptyList()) }
    var position by remember { mutableLongStateOf(0L) }
    val player = remember {
        runCatching {
            context.assets.openFd("intro.m4a").use { fd ->
                MediaPlayer().apply {
                    setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                    prepare()
                    start()
                }
            }
        }.getOrNull()
    }
    DisposableEffect(Unit) { onDispose { player?.release() } }

    val end = cues.lastOrNull()?.endMillis ?: 0L
    var done by remember { mutableStateOf(false) }
    DisposableEffect(player) {
        player?.setOnCompletionListener { done = true }
        onDispose { player?.setOnCompletionListener(null) }
    }
    LaunchedEffect(Unit) {
        val started = System.currentTimeMillis()
        while (!done) {
            delay(100)
            position = player?.currentPosition?.toLong() ?: (System.currentTimeMillis() - started)
            if (player == null && position > end) done = true
        }
        delay(1_500)
        onNext()
    }

    Box(Modifier.fillMaxSize().padding(horizontal = Safe.horizontal, vertical = Safe.vertical)) {
        Text(
            cues.at(position)?.text.orEmpty(),
            fontSize = 48.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center).widthIn(max = 800.dp),
        )
        OutlinedButton(onClick = onNext, modifier = Modifier.align(Alignment.TopEnd).focusRequester(focus)) {
            Text(stringResource(R.string.onboarding_skip))
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

private data class Milestone(val title: Int, val description: Int, val status: Int)

private val milestones = listOf(
    Milestone(R.string.timeline_mobile, R.string.timeline_mobile_description, R.string.timeline_planned),
    Milestone(R.string.timeline_tv, R.string.timeline_tv_description, R.string.timeline_planned),
    Milestone(R.string.timeline_local, R.string.timeline_local_description, R.string.timeline_in_progress),
    Milestone(R.string.timeline_core, R.string.timeline_core_description, R.string.timeline_completed),
    Milestone(R.string.timeline_alpha, R.string.timeline_alpha_description, R.string.timeline_completed),
)

/** The roadmap, as on desktop. Finish ends the first-run screens. */
@Composable
private fun Timeline(onFinish: () -> Unit) {
    val focus = remember { FocusRequester() }
    Row(
        Modifier.fillMaxSize().padding(horizontal = Safe.horizontal, vertical = Safe.vertical),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            items(milestones) { m ->
                Row {
                    Text(stringResource(m.status), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(120.dp))
                    Column {
                        Text(stringResource(m.title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(m.description), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.timeline_github), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onFinish, modifier = Modifier.focusRequester(focus)) { Text(stringResource(R.string.onboarding_finish)) }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}
