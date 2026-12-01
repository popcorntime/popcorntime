package app.popcorntime.tv.screens

import app.popcorntime.tv.AppGraph
import app.popcorntime.tv.auth.DeviceCodeFlow
import app.popcorntime.tv.auth.FakeOAuthApi
import app.popcorntime.tv.auth.InMemoryTokenStore
import app.popcorntime.tv.auth.LoopbackReceiver
import app.popcorntime.tv.analytics.Analytics
import app.popcorntime.tv.channels.HomeChannels
import app.popcorntime.tv.data.api.LinkResolver
import app.popcorntime.tv.settings.AppSettings
import app.popcorntime.tv.settings.InMemorySettingsStore
import app.popcorntime.tv.auth.SessionManager
import app.popcorntime.tv.auth.Tokens
import app.popcorntime.tv.data.model.HomeRows
import app.popcorntime.tv.data.model.MediaKind
import app.popcorntime.tv.data.model.Title
import app.popcorntime.tv.data.model.Trailer
import app.popcorntime.tv.data.model.VideoSource
import app.popcorntime.tv.data.model.WatchOption
import app.popcorntime.tv.data.repo.UserPrefs
import app.popcorntime.tv.ui.FakeCatalog
import app.popcorntime.tv.ui.FakePrefs
import app.popcorntime.tv.ui.FakeProviders
import kotlinx.coroutines.awaitCancellation

/** The whole app on fakes: no network, no Keystore. */
class FakeGraph(
    signedIn: Boolean = true,
    override val deviceCodeLogin: Boolean = false,
    private val browser: Boolean = false,
    /** Launch onboarding already done, as for someone who has used the app before. */
    onboarded: Boolean = true,
    /** What the browser sends back; never returns by default, like a person still signing in. */
    override val loopback: LoopbackReceiver = LoopbackReceiver { awaitCancellation() },
) : AppGraph {
    override val tokenStore = InMemoryTokenStore(if (signedIn) Tokens("access", "refresh") else null)
    override val oauthApi = FakeOAuthApi()
    override val sessionManager = SessionManager(tokenStore, oauthApi)
    override val catalog = FakeCatalog().apply {
        homeRows = HomeRows(
            topMovies = listOf(movie(1, "Arrival"), movie(2, "Heat")),
            topShows = listOf(Title(3, MediaKind.SHOW, "Severance", 2022, null, null, "Office work, split.")),
            newMovies = emptyList(),
            newShows = emptyList(),
        )
        details = details.copy(
            title = "Arrival",
            overview = "A linguist meets visitors.",
            genres = listOf("SCIENCE_FICTION"),
            watchOptions = listOf(WatchOption("nfx", "Netflix", null, "hash1", listOf("FLATRATE"))),
            trailers = listOf(Trailer(VideoSource.YOUTUBE, "tFMo3UJ4B4g")),
        )
    }
    override val preferences = FakePrefs(UserPrefs("US", "en"))
    override val providers = FakeProviders()
    override val links = LinkResolver { "https://www.netflix.com/title/80117470" }
    override val settings = InMemorySettingsStore(AppSettings(onboardingComplete = onboarded, tosAccepted = onboarded))
    override val analytics = FakeAnalytics()
    override val homeChannels = FakeHomeChannels()
    var channelSyncs = 0
    override fun syncChannels() {
        channelSyncs++
    }
    override val clientId = "test-client"

    val languages = mutableListOf<String>()

    override fun deviceCodeFlow() = DeviceCodeFlow(oauthApi)
    override fun hasBrowser() = browser
    override fun applyLanguage(language: String) {
        languages += language
    }

    private fun movie(id: Int, title: String) = Title(id, MediaKind.MOVIE, title, 2016, null, null, "Overview of $title")
}

class FakeAnalytics(override val available: Boolean = true) : Analytics {
    var isOn = false
    val screens = mutableListOf<String>()
    override fun setEnabled(enabled: Boolean) {
        isOn = enabled
    }
    override fun screen(name: String) {
        screens += name
    }
}

class FakeHomeChannels : HomeChannels {
    val published = mutableListOf<List<Title>>()
    val watchlist = mutableSetOf<Int>()
    override fun publish(titles: List<Title>) {
        published += titles
    }
    override fun setOnWatchlist(title: Title, onList: Boolean) {
        if (onList) watchlist += title.id else watchlist -= title.id
    }
}
