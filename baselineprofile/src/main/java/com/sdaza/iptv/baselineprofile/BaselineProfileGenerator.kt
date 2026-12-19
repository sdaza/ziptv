package com.sdaza.iptv.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Opens ziptv, scrolls the channels, opens and scrolls the TV guide, and looks at the movies: the code those take is
 * what the baseline profile has compiled ahead of time. A fresh install signs in to .devtest/xtream_server.py.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = "com.sdaza.iptv", includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait()
        signInIfNeeded()
        browseChannels()
        browseGuide()
        browseMovies()
    }

    private fun MacrobenchmarkScope.signInIfNeeded() {
        if (!device.wait(Until.hasObject(By.text("Load channels")), 3_000)) return
        device.findObject(By.text("Xtream Codes")).click()
        device.waitForIdle()
        val fields = device.findObjects(By.clazz("android.widget.EditText"))
        fields[0].text = "http://10.0.2.2:8799"
        fields[1].text = "demo"
        fields[2].text = "demo"
        device.findObject(By.text("Load channels")).click()
    }

    private fun MacrobenchmarkScope.browseChannels() {
        check(device.wait(Until.hasObject(By.desc("TV guide")), 60_000)) { "The channels didn't load" }
        // Let the saved channels be replaced by the download, and the guide arrive.
        device.waitForIdle()
        scrollDownAndBack()
    }

    private fun MacrobenchmarkScope.browseGuide() {
        checkNotNull(device.wait(Until.findObject(By.desc("TV guide")), 10_000)) { "No TV guide button" }.click()
        device.wait(Until.hasObject(By.text("TV guide")), 10_000)
        device.waitForIdle()
        scrollDownAndBack()
        device.pressBack()
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.browseMovies() {
        device.findObject(By.text("Movies"))?.click() ?: return
        device.wait(Until.hasObject(By.textContains("titles")), 15_000)
        fling(Direction.DOWN)
        device.findObject(By.text("TV"))?.click()
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.scrollDownAndBack() {
        repeat(3) { fling(Direction.DOWN) }
        fling(Direction.UP)
    }

    /** Flings the tallest list on screen, found again each time: lists redraw as channels and the guide come in. */
    private fun MacrobenchmarkScope.fling(direction: Direction) {
        try {
            tallestScrollable()?.fling(direction)
        } catch (e: StaleObjectException) {
            device.waitForIdle()
        }
    }

    private fun MacrobenchmarkScope.tallestScrollable(): UiObject2? =
        device.findObjects(By.scrollable(true)).maxByOrNull { it.visibleBounds.height() }
}
