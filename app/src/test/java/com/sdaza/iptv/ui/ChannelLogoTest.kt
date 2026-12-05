package com.sdaza.iptv.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ChannelLogoTest {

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
