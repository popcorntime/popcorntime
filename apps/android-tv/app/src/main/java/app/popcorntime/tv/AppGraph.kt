package app.popcorntime.tv

import app.popcorntime.tv.auth.DeviceCodeFlow
import app.popcorntime.tv.channels.HomeChannels
import app.popcorntime.tv.auth.LoopbackReceiver
import app.popcorntime.tv.auth.OAuthApi
import app.popcorntime.tv.auth.SessionManager
import app.popcorntime.tv.auth.TokenStore
import app.popcorntime.tv.analytics.Analytics
import app.popcorntime.tv.data.api.LinkResolver
import app.popcorntime.tv.data.repo.Catalog
import app.popcorntime.tv.data.repo.PrefsSource
import app.popcorntime.tv.data.repo.ProviderSource
import app.popcorntime.tv.settings.SettingsStore

/** Everything the screens need. [AppContainer] is the real one; UI tests pass fakes. */
interface AppGraph {
    val tokenStore: TokenStore
    val oauthApi: OAuthApi
    val sessionManager: SessionManager
    val catalog: Catalog
    val preferences: PrefsSource
    val providers: ProviderSource
    val links: LinkResolver
    val settings: SettingsStore
    val analytics: Analytics
    val homeChannels: HomeChannels

    /** Refreshes the home screen channel, after the country or language changes. */
    fun syncChannels()

    /** Client ID for the login page. */
    val clientId: String

    /** Build flag for device code login; the server must also support it. */
    val deviceCodeLogin: Boolean

    fun deviceCodeFlow(): DeviceCodeFlow

    /** Desktop's sign-in: the browser comes back to 127.0.0.1:8085. */
    val loopback: LoopbackReceiver

    /** Whether the TV has a web browser to sign in with, as desktop does. */
    fun hasBrowser(): Boolean

    /** Switches the interface language. Tests replace it so the activity isn't recreated. */
    fun applyLanguage(language: String)
}
