package app.popcorntime.tv

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import app.popcorntime.tv.analytics.Analytics
import app.popcorntime.tv.analytics.NoAnalytics
import app.popcorntime.tv.analytics.PostHogAnalytics
import app.popcorntime.tv.auth.AuthInterceptor
import app.popcorntime.tv.channels.ChannelSync
import app.popcorntime.tv.channels.HomeChannels
import app.popcorntime.tv.channels.TvHomeChannels
import app.popcorntime.tv.auth.DeviceCodeFlow
import app.popcorntime.tv.auth.EncryptedTokenStore
import app.popcorntime.tv.auth.HydraOAuthApi
import app.popcorntime.tv.auth.LoopbackReceiver
import app.popcorntime.tv.auth.SocketLoopbackReceiver
import app.popcorntime.tv.auth.OAuthApi
import app.popcorntime.tv.auth.SessionManager
import app.popcorntime.tv.auth.TokenAuthenticator
import app.popcorntime.tv.auth.TokenStore
import app.popcorntime.tv.data.api.HttpLinkResolver
import app.popcorntime.tv.data.api.LinkResolver
import app.popcorntime.tv.data.repo.Catalog
import app.popcorntime.tv.data.repo.DataStoreLocalPrefs
import app.popcorntime.tv.data.repo.MediaRepository
import app.popcorntime.tv.data.repo.PreferencesRepository
import app.popcorntime.tv.data.repo.PrefsSource
import app.popcorntime.tv.data.repo.ProviderSource
import app.popcorntime.tv.data.repo.ProvidersRepository
import app.popcorntime.tv.i18n.AppLanguage
import app.popcorntime.tv.settings.DataStoreSettingsStore
import app.popcorntime.tv.settings.SettingsStore
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.network.okHttpClient
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Manual dependency wiring. Hilt can replace this once there are more screens. */
class AppContainer(private val context: Context) : AppGraph {
    private val baseHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build())
        }
        .build()

    override val tokenStore: TokenStore = EncryptedTokenStore(context)

    // OAuth calls never carry the API auth and never follow redirects.
    override val oauthApi: OAuthApi = HydraOAuthApi(
        http = baseHttp.newBuilder().followRedirects(false).followSslRedirects(false).build(),
        authServer = BuildConfig.AUTH_SERVER,
        clientId = BuildConfig.CLIENT_ID,
    )

    override val sessionManager = SessionManager(tokenStore, oauthApi)

    override val clientId: String = BuildConfig.CLIENT_ID
    override val deviceCodeLogin: Boolean = BuildConfig.DEVICE_CODE_LOGIN

    override fun deviceCodeFlow() = DeviceCodeFlow(oauthApi)

    override fun applyLanguage(language: String) = AppLanguage.apply(language)

    override val loopback: LoopbackReceiver = SocketLoopbackReceiver()

    /** Only browsers handle an arbitrary web page; provider apps and YouTube don't. */
    override fun hasBrowser(): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, "https://www.example.com/".toUri())
            .addCategory(Intent.CATEGORY_BROWSABLE)
        return context.packageManager.queryIntentActivities(intent, 0).isNotEmpty()
    }

    private val apiHttp: OkHttpClient = baseHttp.newBuilder()
        .addInterceptor(AuthInterceptor(tokenStore))
        .authenticator(TokenAuthenticator(sessionManager))
        .build()

    val apollo: ApolloClient = ApolloClient.Builder()
        .serverUrl(BuildConfig.GRAPHQL_SERVER)
        .okHttpClient(apiHttp)
        .build()

    override val catalog: Catalog = MediaRepository(apollo)
    override val preferences: PrefsSource = PreferencesRepository(apollo, DataStoreLocalPrefs(context)) {
        tokenStore.current != null
    }
    override val providers: ProviderSource = ProvidersRepository(apollo)
    override val links: LinkResolver = HttpLinkResolver(baseHttp)
    override val settings: SettingsStore = DataStoreSettingsStore(context)
    override val analytics: Analytics =
        if (BuildConfig.POSTHOG_KEY.isEmpty()) NoAnalytics else PostHogAnalytics(context, BuildConfig.POSTHOG_KEY, BuildConfig.POSTHOG_HOST)
    override val homeChannels: HomeChannels = TvHomeChannels(context)

    override fun syncChannels() {
        runCatching { ChannelSync.syncNow(context) }
    }

    private companion object {
        const val USER_AGENT = "popcorntime-android-tv/" + BuildConfig.VERSION_NAME
    }
}
