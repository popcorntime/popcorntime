package app.popcorntime.tv.channels

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.tvprovider.media.tv.TvContractCompat
import app.popcorntime.tv.data.model.HomeRows
import app.popcorntime.tv.data.model.MediaKind
import app.popcorntime.tv.data.model.Title
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class HomeChannelsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var provider: FakeTvProvider
    private lateinit var channels: TvHomeChannels

    private fun title(id: Int, kind: MediaKind = MediaKind.MOVIE) = Title(id, kind, "Title $id", 2020, "poster$id", null, "About $id")

    @Before
    fun setUp() {
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, true)
        provider = Robolectric.setupContentProvider(FakeTvProvider::class.java, TvContractCompat.AUTHORITY)
        channels = TvHomeChannels(context)
    }

    @Test
    fun `publishing creates one channel and replaces its programs`() {
        channels.publish(listOf(title(1), title(2, MediaKind.SHOW)))
        channels.publish(listOf(title(3)))

        assertEquals(1, provider.tables["channel"]!!.size)
        val programs = provider.tables["preview_program"]!!.values.toList()
        assertEquals(listOf("Title 3"), programs.map { it.getAsString("title") })
        assertEquals("popcorntime://details/3", programs.single().getAsString("intent_uri"))
        assertEquals("https://img.popcorntime.app/o/poster3@300.webp", programs.single().getAsString("poster_art_uri"))
    }

    @Test
    fun `liking adds to the watchlist once, unliking removes it`() {
        channels.setOnWatchlist(title(7), onList = true)
        channels.setOnWatchlist(title(7), onList = true)
        val rows = provider.tables["watch_next_program"]!!.values
        assertEquals(1, rows.size)
        assertEquals(TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_WATCHLIST, rows.single().getAsInteger("watch_next_type"))

        channels.setOnWatchlist(title(7), onList = false)
        assertEquals(0, provider.tables["watch_next_program"]!!.size)
    }

    @Test
    fun `a TV without leanback gets no channel`() {
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_LEANBACK, false)
        channels.publish(listOf(title(1)))
        assertNull(provider.tables["channel"])
    }

    @Test
    fun `the row alternates movies and shows`() {
        val rows = HomeRows(listOf(title(1), title(2), title(3)), listOf(title(10, MediaKind.SHOW)), emptyList(), emptyList())
        assertEquals(listOf(1, 10, 2, 3), rows.forChannel().map { it.id })
    }

    @Test
    fun `deep links point at details`() {
        assertEquals(42, DeepLinks.detailsId(DeepLinks.details(42)))
        assertNull(DeepLinks.detailsId(DeepLinks.home()))
        assertNull(DeepLinks.detailsId(android.net.Uri.parse("https://example.test/details/42")))
    }
}
