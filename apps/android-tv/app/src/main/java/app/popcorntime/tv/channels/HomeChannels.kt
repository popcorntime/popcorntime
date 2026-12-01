package app.popcorntime.tv.channels

import android.annotation.SuppressLint
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import androidx.tvprovider.media.tv.Channel
import androidx.tvprovider.media.tv.ChannelLogoUtils
import androidx.tvprovider.media.tv.PreviewProgram
import androidx.tvprovider.media.tv.TvContractCompat
import androidx.tvprovider.media.tv.WatchNextProgram
import app.popcorntime.tv.R
import app.popcorntime.tv.data.api.Images
import app.popcorntime.tv.data.model.MediaKind
import app.popcorntime.tv.data.model.Title

/** The app's rows on the Android TV and Google TV home screen. */
interface HomeChannels {
    /** Replaces the programs in the app's channel with [titles], creating the channel the first time. */
    fun publish(titles: List<Title>)

    /** Adds a liked title to the system's Watch Next watchlist, or removes it. */
    fun setOnWatchlist(title: Title, onList: Boolean)
}

object NoHomeChannels : HomeChannels {
    override fun publish(titles: List<Title>) = Unit
    override fun setOnWatchlist(title: Title, onList: Boolean) = Unit
}

/**
 * A preview channel named after the app, plus Watch Next entries, through the TV provider.
 * Only TVs (leanback) have one; elsewhere every call does nothing.
 */
class TvHomeChannels(private val context: Context) : HomeChannels {
    private val resolver = context.contentResolver
    private val prefs = context.getSharedPreferences("home_channels", Context.MODE_PRIVATE)

    /** The app needs Android 8.0 anyway, which every TV with a home screen channel API runs. */
    val supported: Boolean
        get() = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)

    override fun publish(titles: List<Title>) {
        if (!supported) return
        val channelId = channelId()
        deleteProgramsIn(channelId)
        titles.take(MAX_PROGRAMS).forEachIndexed { i, title ->
            val program = PreviewProgram.Builder()
                .setChannelId(channelId)
                .fill(title)
                .setWeight(MAX_PROGRAMS - i)
                .build()
            resolver.insert(TvContractCompat.PreviewPrograms.CONTENT_URI, program.toContentValues())
        }
    }

    override fun setOnWatchlist(title: Title, onList: Boolean) {
        if (!supported) return
        watchNextIdFor(title.id)?.let { resolver.delete(TvContractCompat.buildWatchNextProgramUri(it), null, null) }
        if (onList) {
            val program = WatchNextProgram.Builder()
                .setWatchNextType(TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_WATCHLIST)
                .setLastEngagementTimeUtcMillis(System.currentTimeMillis())
                .fill(title)
                .build()
            resolver.insert(TvContractCompat.WatchNextPrograms.CONTENT_URI, program.toContentValues())
        }
    }

    /** The app's channel: the saved one if it still exists, else a new one, shown on the home screen. */
    private fun channelId(): Long {
        prefs.getLong(KEY_CHANNEL, -1).takeIf { it >= 0 && channelExists(it) }?.let { return it }
        val channel = Channel.Builder()
            .setType(TvContractCompat.Channels.TYPE_PREVIEW)
            .setDisplayName(context.getString(R.string.app_name))
            .setAppLinkIntentUri(DeepLinks.home())
            .build()
        val uri = resolver.insert(TvContractCompat.Channels.CONTENT_URI, channel.toContentValues())
            ?: error("TV provider refused the channel")
        val id = ContentUris.parseId(uri)
        // The logo is cosmetic, and some TVs refuse the browsable request: neither stops the channel.
        runCatching { logo()?.let { ChannelLogoUtils.storeChannelLogo(context, id, it) } }
        // The first channel an app adds is shown without asking; this is a no-op after that.
        runCatching { TvContractCompat.requestChannelBrowsable(context, id) }
        prefs.edit { putLong(KEY_CHANNEL, id) }
        return id
    }

    private fun channelExists(id: Long): Boolean =
        resolver.query(TvContractCompat.buildChannelUri(id), null, null, null, null)?.use { it.moveToFirst() } ?: false

    private fun deleteProgramsIn(channelId: Long) {
        val ids = mutableListOf<Long>()
        resolver.query(TvContractCompat.buildPreviewProgramsUriForChannel(channelId), arrayOf(TvContractCompat.PreviewPrograms._ID), null, null, null)?.use {
            while (it.moveToNext()) ids += it.getLong(0)
        }
        ids.forEach { resolver.delete(TvContractCompat.buildPreviewProgramUri(it), null, null) }
    }

    private fun watchNextIdFor(titleId: Int): Long? {
        val columns = arrayOf(TvContractCompat.WatchNextPrograms._ID, TvContractCompat.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID)
        resolver.query(TvContractCompat.WatchNextPrograms.CONTENT_URI, columns, null, null, null)?.use {
            while (it.moveToNext()) if (it.getString(1) == titleId.toString()) return it.getLong(0)
        }
        return null
    }

    private fun logo(): Bitmap? {
        val drawable = ContextCompat.getDrawable(context, R.drawable.ic_launcher_foreground) ?: return null
        return createBitmap(LOGO_PX, LOGO_PX).also {
            drawable.setBounds(0, 0, LOGO_PX, LOGO_PX)
            drawable.draw(Canvas(it))
        }
    }

    private companion object {
        const val KEY_CHANNEL = "channel_id"
        const val MAX_PROGRAMS = 20
        const val LOGO_PX = 160
    }
}

/**
 * What a program is and where Select goes.
 *
 * These setters are public, documented API, but tvprovider declares them on a base builder class
 * marked library-internal, so lint flags every call. Google's TV samples suppress it the same way.
 */
@SuppressLint("RestrictedApi")
internal fun PreviewProgram.Builder.fill(title: Title): PreviewProgram.Builder = apply {
    setType(programType(title))
    setTitle(title.title)
    title.overview?.let { setDescription(it) }
    title.year?.let { setReleaseDate(it.toString()) }
    Images.card(title.poster)?.let {
        setPosterArtUri(it.toUri())
        setPosterArtAspectRatio(TvContractCompat.PreviewPrograms.ASPECT_RATIO_2_3)
    }
    setInternalProviderId(title.id.toString())
    setIntentUri(DeepLinks.details(title.id))
}

@SuppressLint("RestrictedApi")
internal fun WatchNextProgram.Builder.fill(title: Title): WatchNextProgram.Builder = apply {
    setType(programType(title))
    setTitle(title.title)
    title.overview?.let { setDescription(it) }
    title.year?.let { setReleaseDate(it.toString()) }
    Images.card(title.poster)?.let {
        setPosterArtUri(it.toUri())
        setPosterArtAspectRatio(TvContractCompat.PreviewPrograms.ASPECT_RATIO_2_3)
    }
    setInternalProviderId(title.id.toString())
    setIntentUri(DeepLinks.details(title.id))
}

private fun programType(title: Title) =
    if (title.kind == MediaKind.SHOW) TvContractCompat.PreviewPrograms.TYPE_TV_SERIES else TvContractCompat.PreviewPrograms.TYPE_MOVIE
