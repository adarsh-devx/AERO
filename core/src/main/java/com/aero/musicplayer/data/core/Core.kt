package com.aero.musicplayer.data

import android.app.Application
import com.aero.musicplayer.data.account.AccountStore
import com.aero.musicplayer.data.autoeq.AutoEq
import com.aero.musicplayer.data.covers.AlbumCovers
import com.aero.musicplayer.data.download.Downloads
import com.aero.musicplayer.data.history.History
import com.aero.musicplayer.data.innertube.InnerTubeXResolver
import com.aero.musicplayer.data.innertube.UpgradedTracks
import com.aero.musicplayer.data.library.LibraryStore
import com.aero.musicplayer.data.listenbrainz.ListenBrainz
import com.aero.musicplayer.data.settings.AppSettings
import com.aero.musicplayer.data.subsonic.Subsonic
import com.aero.musicplayer.playback.QueueStore

/** Starts the shared services, in the order they depend on each other. */
object Core {
    /**
     * [phone] is false on the watch, which leaves out what only the phone
     * app does: new-release alerts and update checks.
     */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun init(app: Application, phone: Boolean = true, form: String = if (phone) "phone" else "tv") {
        // Media3's warnings and errors (a failed load, a decoder that won't
        // start) into the app's own log as well as logcat, for "Copy log".
        androidx.media3.common.util.Log.setLogger(object : androidx.media3.common.util.Log.Logger {
            private val system = androidx.media3.common.util.Log.Logger.DEFAULT
            override fun d(tag: String, message: String, throwable: Throwable?) = system.d(tag, message, throwable)
            override fun i(tag: String, message: String, throwable: Throwable?) = system.i(tag, message, throwable)
            override fun w(tag: String, message: String, throwable: Throwable?) {
                AppLog.add('W', tag, message, throwable)
                system.w(tag, message, throwable)
            }
            override fun e(tag: String, message: String, throwable: Throwable?) {
                AppLog.add('E', tag, message, throwable)
                system.e(tag, message, throwable)
            }
        })
        AppSettings.init(app)
        DataPolicy.init(app)
        com.aero.musicplayer.data.lyrics.LyricsTranslator.init(app)
        com.aero.musicplayer.data.config.RemoteConfig.init(app)
        com.aero.musicplayer.data.addons.AddonStore.init(app)
        com.aero.musicplayer.data.addons.AddonOutput.init(app)
        com.aero.musicplayer.data.addons.AddonStore.onChanged = com.aero.musicplayer.data.lossless.ExternalStreams::retryLookups
        History.init(app)
        com.aero.musicplayer.data.history.ListenedCollections.init(app)
        com.aero.musicplayer.data.covers.ArtistPhotos.init(app)
        com.aero.musicplayer.data.metadata.ArtistGenres.init(app)
        com.aero.musicplayer.data.history.MixSnapshots.init(app)
        com.aero.musicplayer.data.reco.HomeEngagement.init(app)
        LoudnessStore.init(app)
        UpgradedTracks.init(app)
        QueueStore.init(app)
        Subsonic.init(app)
        ListenBrainz.init(app)
        com.aero.musicplayer.data.config.HomeDismissals.init(app)
        com.aero.musicplayer.data.reco.TasteModel.init(app)
        com.aero.musicplayer.data.reco.ListeningHabits.init(app)
        com.aero.musicplayer.data.reco.SongTraitStore.init(app)
        com.aero.musicplayer.data.reco.PlaylistListens.init(app)
        if (phone) {
            com.aero.musicplayer.data.addons.AddonRefreshWorker.schedule(app)
            com.aero.musicplayer.data.releases.NewReleases.init(app)
            com.aero.musicplayer.data.UpdateCheck.init(app)
            com.aero.musicplayer.data.UpdateLock.init(app)
            com.aero.musicplayer.data.UpdateCheck.schedule(app)
        }
        // Spotify sign-in is gone; drop any tokens an earlier version kept.
        app.deleteSharedPreferences("spotify")
        // The waveform seek bar is gone; drop the waveforms an earlier version saved.
        java.io.File(app.filesDir, "waveforms").takeIf { it.exists() }?.let { dir -> Thread { dir.deleteRecursively() }.start() }
        com.aero.musicplayer.data.library.ResumePoints.init(app)
        com.aero.musicplayer.data.innertube.VideoAvailability.init(app)
        AlbumCovers.init(app)
        com.aero.musicplayer.data.spotify.SpotifyWebPlayer.init(app)
        com.aero.musicplayer.data.spotify.SpotifySync.init(app)
        AutoEq.init(app)
        // Not on a watch: nothing there reads the kept covers, and at every start it went through the
        // whole library's (a hash and a file each) and fetched the missing ones at full size.
        if (form != "watch") com.aero.musicplayer.data.library.LibraryArtwork.init(app)
        LibraryStore.init(app)
        Downloads.init(app)
        com.aero.musicplayer.data.lyrics.LyricsDisk.init(app)
        com.aero.musicplayer.data.lossless.SaavnMatches.init(app)
        com.aero.musicplayer.playback.PreloadPlanner.init(app)
        if (phone) com.aero.musicplayer.data.download.SmartDownloads.init(app)
        com.aero.musicplayer.data.download.DownloadedLists.init(app)
        AccountStore.init(app, KeystoreSealer("aero.account.session"))
        com.aero.musicplayer.data.library.LibraryCache.init(app)
        // After library and account: it sends playlist changes still waiting, when signed in.
        com.aero.musicplayer.data.library.PlaylistSync.init(app)
        // On a watch a little after it opens: the whole liked list, page by page, took the CPU from its first screens.
        com.aero.musicplayer.data.library.LikedSync.init(startAfterMs = if (form == "watch") 20_000 else 0)
        // After the account and the followed artists: it keeps them in step with YouTube Music's subscriptions.
        if (phone) com.aero.musicplayer.data.releases.ArtistSync.init(app)
        InnerTubeXResolver.init(app)
    }

    /**
     * Saves at once what's still waiting for its save (each store waits a moment
     * after a change, so a run of changes is written once): the app is leaving
     * the screen or the player is closing, and the process may go any moment.
     */
    fun flush() {
        LibraryStore.flush()
        History.flush()
        com.aero.musicplayer.data.history.ListenedCollections.flush()
        Downloads.flush()
        com.aero.musicplayer.data.settings.AppSettings.flush()
    }
}

