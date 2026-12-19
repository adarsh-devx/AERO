package com.aero.musicplayer.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.aero.musicplayer.BuildConfig
import com.aero.musicplayer.MainActivity
import com.aero.musicplayer.i18n.Tr
import com.aero.musicplayer.ui.theme.AppIcons
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The shortcuts a long press on the app's icon offers: shuffle Liked Music, Search, find out
 * what's playing, shuffle downloads. Published from code rather than a shortcuts.xml so their
 * labels come in the app's own language. The launcher keeps them, so they're published again
 * only when something they carry changed: the app's version, its language, or the launcher entry.
 */
object LauncherShortcuts {
    private const val TAG = "LauncherShortcuts"
    private const val PREFS = "launcher_shortcuts"
    private const val STAMP = "published"

    // For the app's whole life, off the main thread: the launcher is asked through binder calls.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    private data class Entry(val id: String, val action: String, val short: String, val long: String, val icon: Int)

    private val entries = listOf(
        Entry("shuffle-liked", Links.ACTION_SHUFFLE_LIKED, "Shuffle liked", "Shuffle Liked Music", AppIcons.Favorite),
        Entry("search", Links.ACTION_SEARCH, "Search", "Search", AppIcons.Search),
        Entry("shuffle-downloads", Links.ACTION_SHUFFLE_DOWNLOADS, "Shuffle downloads", "Shuffle downloaded songs", AppIcons.DownloadDone),
    )

    /**
     * Publishes the shortcuts when the ones the launcher holds were made for another version or
     * language, or it holds none; [force] publishes them regardless.
     */
    fun update(context: Context, force: Boolean = false) {
        val app = context.applicationContext
        scope.launch {
            runCatching {
                val launcher = launcherActivity(app)
                val stamp = stampOf(BuildConfig.VERSION_CODE, Tr.language, launcher?.flattenToShortString())
                val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                val held = ShortcutManagerCompat.getDynamicShortcuts(app).isNotEmpty()
                if (!needsPublish(prefs.getString(STAMP, null), stamp, held, force)) return@launch
                publish(app, launcher)
                prefs.edit().putString(STAMP, stamp).apply()
            }.onFailure { Log.w(TAG, "Couldn't publish launcher shortcuts", it) }
        }
    }

    /** What the shortcuts were made for: the app's version, the language of their labels, the launcher entry. */
    internal fun stampOf(version: Int, language: String, launcher: String?) = "$version|$language|$launcher|$TARGETS"

    /** Raised when a shortcut starts opening something else, so ones already published are replaced (1 remaining). */
    private const val TARGETS = 1

    internal fun needsPublish(saved: String?, now: String, held: Boolean, force: Boolean) = force || !held || saved != now

    private fun publish(app: Context, launcher: ComponentName?) {
        val shortcuts = entries.mapIndexed { rank, e ->
            ShortcutInfoCompat.Builder(app, e.id)
                .setShortLabel(Tr.t(e.short))
                .setLongLabel(Tr.t(e.long))
                .setIcon(IconCompat.createWithResource(app, e.icon))
                .setIntent(intentFor(app, e.action))
                .setRank(rank)
                .apply { launcher?.let(::setActivity) }
                .build()
        }
        ShortcutManagerCompat.setDynamicShortcuts(app, shortcuts)
    }

    /**
     * What a shortcut opens. "Recognize" goes through an activity that shows nothing, so it can
     * listen in the card over other apps instead of opening the app (see RecognizeOverlay).
     */
    internal fun intentFor(app: Context, action: String): Intent {
        return Intent(app, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

    /** The launcher entry enabled now: whichever icon the user picked. */
    private fun launcherActivity(context: Context): ComponentName? {
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName)
        return context.packageManager.queryIntentActivities(launch, 0).firstOrNull()?.activityInfo
            ?.let { ComponentName(it.packageName, it.name) }
    }
}


