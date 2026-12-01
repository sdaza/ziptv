package com.sdaza.iptv.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Channel changes pressed on a remote. A press on its own tunes at once; presses that follow within [settleMs] of the
 * last one only move the channel shown, and the one they stop at tunes when they do: holding off spares opening a
 * stream for every channel passed on the way.
 */
class ZapBurst<T : Any>(private val settleMs: Long) {
    /** The channel pressed to and shown, which tunes once the presses stop. */
    var pending by mutableStateOf<T?>(null)
        private set
    private var lastPressAt: Long? = null

    /** A press at [now] going to [target]: true when it tunes right away, false when it waits as [pending]. */
    fun press(target: T, now: Long): Boolean {
        val alone = lastPressAt.let { it == null || now - it >= settleMs }
        lastPressAt = now
        pending = target.takeUnless { alone }
        return alone
    }

    /** The presses have stopped: the channel to tune now, if one waits. */
    fun settle(): T? = pending.also { pending = null }

    /** Something else plays, or nothing: the waiting channel doesn't tune, and the next press is one on its own. */
    fun drop() {
        pending = null
        lastPressAt = null
    }
}
