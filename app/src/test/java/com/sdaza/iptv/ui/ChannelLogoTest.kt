package com.sdaza.iptv.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ChannelLogoTest {

    @Test
    fun labelDropsPrefixesTagsAndNotes() {
        assertEquals("News 3", logoLabel("UK: News 3 SD"))
        assertEquals("ESPN", logoLabel("US | ESPN HD"))
        assertEquals("La 1", logoLabel("ES - La 1 (720p)"))
        assertEquals("BBC One", logoLabel("[UK] BBC One FHD"))
        assertEquals("CNN", logoLabel("UK | US: CNN"))
        assertEquals("Sky Sports F1", logoLabel("Sky Sports F1 4K HEVC"))
        assertEquals("Canal+", logoLabel("FR: Canal+ ᴴᴰ"))
        assertEquals("Channel 5", logoLabel("Channel 5"))
        assertEquals("ESPN: Live", logoLabel("ESPN: Live"))
        assertEquals("La Sexta", logoLabel("La Sexta"))
        assertEquals("UK", logoLabel("## UK ##"))
    }

    @Test
    fun labelIsEmptyWhenOnlyTagsAreLeft() {
        assertEquals("", logoLabel("HD"))
        assertEquals("", logoLabel("UK: SD"))
        assertEquals("", logoLabel("4K (1080p) | 50fps"))
    }

    @Test
    fun picturesAreTheLogoThenTheGuideIcon() {
        assertEquals(listOf("logo.png", "icon.png"), logoSources("logo.png", "icon.png"))
        assertEquals(listOf("icon.png"), logoSources(null, "icon.png"))
        assertEquals(listOf("icon.png"), logoSources("  ", "icon.png"))
        assertEquals(listOf("logo.png"), logoSources("logo.png", null))
        assertEquals(listOf("same.png"), logoSources("same.png", "same.png"))
        assertEquals(emptyList<String>(), logoSources("", null))
    }
}
