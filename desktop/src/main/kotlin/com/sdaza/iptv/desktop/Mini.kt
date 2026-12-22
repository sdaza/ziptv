package com.sdaza.iptv.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import java.awt.MouseInfo
import kotlin.math.abs
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.isActive
import java.awt.GraphicsEnvironment

/**
 * The small window that keeps a channel or video playing over other apps once ziptv loses the focus, like Android's
 * picture-in-picture. It never takes the focus itself; [onReturn] brings the app back, as does a double click.
 */
@Composable
fun MiniPlayer(model: DesktopModel, onReturn: () -> Unit) {
    val size = DpSize(400.dp, 225.dp)
    val state = rememberWindowState(
        size = size,
        position = model.miniLocation?.let { WindowPosition(it.x.dp, it.y.dp) } ?: bottomRight(size),
    )
    Window(
        onCloseRequest = { model.cameBack() },
        state = state,
        title = model.playback.title ?: "ziptv",
        undecorated = true,
        alwaysOnTop = true,
        focusable = false,
        resizable = true,
    ) {
        var frame by remember { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(Unit) {
            while (isActive) {
                model.player.frame.get()?.let { frame = it }
                withFrameNanos { }
            }
        }
        val hover = remember { MutableInteractionSource() }
        val hovered by hover.collectIsHoveredAsState()
        var lastClick by remember { mutableStateOf(0L) }
        Box(
            Modifier.fillMaxSize().background(Color.Black).hoverable(hover)
                // Drag anywhere to move the window; a double click without moving goes back to the app. The buttons
                // take their own clicks first. Screen coordinates, since the window moves under the pointer.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown()
                        val startPointer = MouseInfo.getPointerInfo().location
                        val startWindow = window.location
                        var moved = false
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.pressed }) break
                            val pointer = MouseInfo.getPointerInfo().location
                            val dx = pointer.x - startPointer.x
                            val dy = pointer.y - startPointer.y
                            if (moved || abs(dx) + abs(dy) > 3) {
                                moved = true
                                window.setLocation(startWindow.x + dx, startWindow.y + dy)
                            }
                            event.changes.forEach { it.consume() }
                        }
                        if (moved) {
                            model.miniLocation = window.location
                        } else {
                            val now = System.currentTimeMillis()
                            if (now - lastClick < 400) onReturn()
                            lastClick = now
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
                frame?.let { Image(it, contentDescription = model.playback.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                if (hovered) {
                    Row(
                        Modifier.align(Alignment.TopEnd).padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MiniButton(if (model.playback.paused) Icons.Filled.PlayArrow else Icons.Filled.Pause, "Play or pause") {
                            model.player.togglePause()
                        }
                        MiniButton(Icons.Filled.OpenInFull, "Back to ziptv", onReturn)
                        MiniButton(Icons.Filled.Close, "Close") { model.cameBack() }
                    }
                }
        }
    }
}

@Composable
private fun MiniButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(30.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)).hand().clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(16.dp))
    }
}

/** The bottom right of the main screen's usable area, clear of the Dock. */
private fun bottomRight(size: DpSize): WindowPosition {
    val bounds = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    val margin = 24
    return WindowPosition(
        (bounds.x + bounds.width - size.width.value.toInt() - margin).dp,
        (bounds.y + bounds.height - size.height.value.toInt() - margin).dp,
    )
}
