package app.popcorntime.tv.onboarding

import app.popcorntime.tv.data.model.Reaction
import app.popcorntime.tv.data.repo.Provider
import app.popcorntime.tv.ui.onboarding.ProviderCategory
import app.popcorntime.tv.ui.onboarding.at
import app.popcorntime.tv.ui.onboarding.inCategory
import app.popcorntime.tv.ui.onboarding.next
import app.popcorntime.tv.ui.onboarding.parseVtt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class OnboardingLogicTest {
    @Test
    fun `reads desktop's manifesto captions`() {
        val cues = parseVtt(File("../../desktop/public/audios/intro.vtt").readText())
        assertEquals(47, cues.size)
        assertEquals("In 2013", cues.first().text)
        assertEquals(797L, cues.first().startMillis)
        assertEquals("In 2013", cues.at(1_000)?.text)
        assertEquals("Streaming was broken", cues.at(2_473)?.text)
        assertNull(cues.at(4_000)) // between lines
    }

    @Test
    fun `reads hours, carriage returns, and multi-line cues`() {
        val cues = parseVtt("WEBVTT\r\n\r\n1\r\n01:00:01.500 --> 01:00:02.000\r\nTwo\r\nlines\r\n")
        assertEquals(3_601_500L, cues.single().startMillis)
        assertEquals("Two lines", cues.single().text)
    }

    @Test
    fun `provider categories match desktop`() {
        val list = listOf(
            Provider("nfx", "Netflix", null, false, 90, listOf("FLATRATE")),
            Provider("tubi", "Tubi", null, false, 40, listOf("FREE")),
            Provider("both", "Both", null, false, 10, listOf("FREE", "FLATRATE")),
            Provider("rent", "Rentals", null, false, 70, listOf("RENT", "BUY")),
        )
        assertEquals(listOf("nfx", "rent", "tubi", "both"), list.inCategory(ProviderCategory.POPULAR).map { it.key })
        assertEquals(listOf("tubi"), list.inCategory(ProviderCategory.FREE).map { it.key })
        assertEquals(listOf("nfx"), list.inCategory(ProviderCategory.SUBSCRIPTION).map { it.key })
        assertEquals(listOf("both", "nfx", "rent", "tubi"), list.inCategory(ProviderCategory.ALL).map { it.key })
    }

    @Test
    fun `Select on a poster cycles like, dislike, neither`() {
        assertEquals(Reaction.LIKE, null.next())
        assertEquals(Reaction.DISLIKE, Reaction.LIKE.next())
        assertNull(Reaction.DISLIKE.next())
    }
}
