package com.aero.musicplayer.ui.components

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Keeps Liquid Glass smooth on phones whose graphics can't draw all of it
 * every frame (a Redmi Note 8's Adreno 610, say), without changing how it
 * looks on the ones that can.
 *
 * While glass is on screen, the time each frame took is watched. When frames
 * keep running late, glass turns [lite] on this phone: the lens no longer
 * splits light into a colour fringe (three samples of the backdrop instead
 * of one, for a fringe a pixel or two wide) and the inner shade under the rim
 * is left out (another blurred pass). The frost, the lens's bend, the lit rim,
 * the tint and the shadow stay. It's remembered for this phone, and can be
 * turned back in Settings.
 */
object GlassPerformance {
    /** Always lite: Liquid Glass shaders and blur passes are disabled for Material 3 performance. */
    var lite by mutableStateOf(true)
        private set

    /** Whether [lite] was set by hand in Settings, after which frame times no longer change it. */
    private var chosen = true
    private var prefs: android.content.SharedPreferences? = null

    /** Something drawing Liquid Glass is on screen; only then do slow frames count against it. */
    @Volatile var glassShowing = 0

    fun init(context: Context) {
        val p = context.getSharedPreferences("glass", Context.MODE_PRIVATE)
        prefs = p
        lite = true
        chosen = true
    }

    /** From Settings: [on] is kept whatever the frame times say. */
    fun choose(on: Boolean) {
        lite = on
        chosen = true
        prefs?.edit()?.putBoolean("lite", on)?.putBoolean("chosen", true)?.apply()
    }

    private fun becomeLite() {
        if (lite || chosen) return
        lite = true
        prefs?.edit()?.putBoolean("lite", true)?.apply()
    }

    private var thread: HandlerThread? = null
    private var listener: Window.OnFrameMetricsAvailableListener? = null

    /** No-op: glass frame watching is no longer needed with flat Material 3 surfaces. */
    fun watch(activity: Activity) = Unit

    fun unwatch(activity: Activity) {
        val l = listener ?: return
        listener = null
        runCatching { activity.window.removeOnFrameMetricsAvailableListener(l) }
    }

    /** Frames in runs of [size]: each full run says whether more than [share] of it was late. */
    internal class FrameWindow(private val size: Int, private val share: Float) {
        private var count = 0
        private var late = 0

        /** Null until a run is full; then whether that run was a slow one. */
        fun add(wasLate: Boolean): Boolean? {
            count++
            if (wasLate) late++
            if (count < size) return null
            val slow = late > size * share
            count = 0
            late = 0
            return slow
        }
    }

    /** Frames looked at together. */
    private const val SAMPLE = 90
    /** More than this share of a run late, and the run was slow. */
    private const val SLOW_SHARE = 0.25f
    /** Slow runs in a row before glass turns lite: a moment's stutter (a page opening) isn't enough. */
    private const val WINDOWS = 3
}


