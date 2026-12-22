package com.sdaza.iptv.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.awt.Dimension
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent

fun main(args: Array<String>) {
    System.setProperty("apple.awt.application.appearance", "NSAppearanceNameDarkAqua")
    System.setProperty("apple.awt.application.name", "ziptv")
    val launch = parseArgs(args)
    // The installed app takes its icon from the bundle. This covers runs from Gradle too.
    runCatching {
        val icon = javax.imageio.ImageIO.read(object {}.javaClass.getResource("/ziptv.png"))
        val taskbar = java.awt.Taskbar.getTaskbar()
        if (taskbar.isSupported(java.awt.Taskbar.Feature.ICON_IMAGE)) taskbar.iconImage = icon
    }
    application {
        val windowState = rememberWindowState(width = 1280.dp, height = 820.dp)
        val scope = rememberCoroutineScope()
        val model = remember { DesktopModel(scope, launch) }
        LaunchedEffect(Unit) { model.startup() }
        LaunchedEffect(model.theater) {
            windowState.placement = if (model.theater) WindowPlacement.Fullscreen else WindowPlacement.Floating
        }
        LaunchedEffect(model.booted) {
            if (!model.booted) return@LaunchedEffect
            while (isActive) {
                delay(1_000)
                model.tick()
            }
        }
        Window(
            onCloseRequest = {
                model.shutdown()
                exitApplication()
            },
            title = model.playback.title?.let { "ziptv · $it" } ?: "ziptv",
            state = windowState,
            // Esc leaves the big screen wherever the focus is, back to the menu and channels.
            onPreviewKeyEvent = { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape && model.theater) {
                    model.theater = false
                    true
                } else false
            },
        ) {
            LaunchedEffect(Unit) {
                window.minimumSize = Dimension(1024, 680)
                window.background = java.awt.Color(0x0D, 0x0F, 0x14)
                // Leaving the app (another app comes forward, or the window is minimized) floats the video.
                window.addWindowListener(object : WindowAdapter() {
                    override fun windowDeactivated(e: WindowEvent) {
                        // Focus moving to one of our own windows (a menu, a dialog) isn't leaving the app.
                        if (e.oppositeWindow == null) model.leftApp()
                    }
                    override fun windowActivated(e: WindowEvent) = model.cameBack()
                    override fun windowIconified(e: WindowEvent) = model.leftApp()
                    override fun windowDeiconified(e: WindowEvent) = model.cameBack()
                })
            }
            val main = window
            if (model.floating) {
                MiniPlayer(model) {
                    model.cameBack()
                    windowState.isMinimized = false
                    main.toFront()
                    main.requestFocus()
                }
            }
            MenuBar {
                Menu("Playback") {
                    Item("Play or pause", onClick = { model.player.togglePause() })
                    Item("Next channel", onClick = { model.zap(1) })
                    Item("Previous channel", onClick = { model.zap(-1) })
                    Separator()
                    Item("Refresh playlist", onClick = { model.refresh() })
                }
                Menu("View") {
                    Item(
                        if (model.theater) "Leave full screen" else "Full screen",
                        onClick = { model.theater = !model.theater },
                    )
                }
            }
            App(model)
        }
    }
}

@Composable
fun App(model: DesktopModel) {
    IptvTheme {
        when {
            !model.booted -> Box(Modifier.fillMaxSize().background(Palette.Background))
            model.source == null || model.page == Page.Setup -> SetupScreen(model)
            else -> Shell(model)
        }
    }
}
