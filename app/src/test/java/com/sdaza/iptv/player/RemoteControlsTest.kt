package com.sdaza.iptv.player

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteControlsTest {

    @Test
    fun everyPlayerChangeIsPassedOn() {
        val wrapper = Class.forName("com.sdaza.iptv.player.RemoteControls\$WithSkips")
        val dropped = Player.Listener::class.java.methods
            .filter { method -> runCatching { wrapper.getDeclaredMethod(method.name, *method.parameterTypes) }.isFailure }
            .map { it.name }
        assertEquals(emptyList<String>(), dropped)
    }
}
