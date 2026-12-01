package app.popcorntime.tv

import android.app.Application
import app.popcorntime.tv.channels.ChannelSync

class PopcornApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Keep the home screen channel fresh. Never let it stop the app from starting.
        runCatching { ChannelSync.schedule(this) }
    }
}
