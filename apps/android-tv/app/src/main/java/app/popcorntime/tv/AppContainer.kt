package app.popcorntime.tv

import android.content.Context
import app.popcorntime.tv.auth.AuthInterceptor
import app.popcorntime.tv.auth.DeviceCodeFlow
import app.popcorntime.tv.auth.EncryptedTokenStore
import app.popcorntime.tv.auth.HydraOAuthApi
import app.popcorntime.tv.auth.OAuthApi
import app.popcorntime.tv.auth.SessionManager
import app.popcorntime.tv.auth.TokenAuthenticator
import app.popcorntime.tv.auth.TokenStore
import app.popcorntime.tv.data.repo.Catalog
import app.popcorntime.tv.data.repo.MediaRepository
import app.popcorntime.tv.data.repo.PreferencesRepository
import app.popcorntime.tv.data.repo.PrefsSource
import app.popcorntime.tv.data.repo.ProviderSource
import app.popcorntime.tv.data.repo.ProvidersRepository
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.network.okHttpClient
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Manual dependency wiring. Hilt can replace this once there are more screens. */
class AppContainer(context: Context) {
    private val baseHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build())
        }
        .build()

    val tokenStore: TokenStore = EncryptedTokenStore(context)

    // OAuth calls never carry the API auth and never follow redirects.
    val oauthApi: OAuthApi = HydraOAuthApi(
        http = baseHttp.newBuilder().followRedirects(false).followSslRedirects(false).build(),
        authServer = BuildConfig.AUTH_SERVER,
        clientId = BuildConfig.CLIENT_ID,
    )

    val sessionManager = SessionManager(tokenStore, oauthApi)

    fun deviceCodeFlow() = DeviceCodeFlow(oauthApi)

    private val apiHttp: OkHttpClient = baseHttp.newBuilder()
        .addInterceptor(AuthInterceptor(tokenStore))
        .authenticator(TokenAuthenticator(sessionManager))
        .build()

    val apollo: ApolloClient = ApolloClient.Builder()
        .serverUrl(BuildConfig.GRAPHQL_SERVER)
        .okHttpClient(apiHttp)
        .build()

    val catalog: Catalog = MediaRepository(apollo)
    val preferences: PrefsSource = PreferencesRepository(apollo)
    val providers: ProviderSource = ProvidersRepository(apollo)

    private companion object {
        const val USER_AGENT = "popcorntime-android-tv/" + BuildConfig.VERSION_NAME
    }
}
