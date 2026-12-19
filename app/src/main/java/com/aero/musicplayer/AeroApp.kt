package com.aero.musicplayer

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.aero.musicplayer.data.Http
import com.aero.musicplayer.data.MusicRepository
import com.aero.musicplayer.data.subsonic.Subsonic
import com.aero.musicplayer.ui.ScreenCache
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath

class AeroApp : Application(), SingletonImageLoader.Factory {
    /**
     * Artwork on the app's shared HTTP client (warm connections to Google's
     * image hosts), a fifth of memory for decoded images and 100 MB on disk,
     * with a short cross-fade as each one lands.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                // The same picture asked for several times at once is downloaded once.
                add(com.aero.musicplayer.ui.components.OneFetchPerImage())
                add(OkHttpNetworkFetcherFactory(callFactory = { Http.client }))
                add(coil3.svg.SvgDecoder.Factory())
                add(coil3.map.Mapper<String, String> { data, _ -> com.aero.musicplayer.data.library.LibraryArtwork.local(data) })
                // A cover on your own server is stored without credentials; sign it here.
                add(coil3.map.Mapper<String, String> { data, _ -> if (Subsonic.isCoverRef(data)) Subsonic.resolveCover(data) else null })
            }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.2).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            .crossfade(200)
            .build()

    override fun onCreate() {
        super.onCreate()
        // First, so a crash anywhere after this is kept for Export diagnostics.
        com.aero.musicplayer.data.CrashLog.install(this)
        // The listener's country for YouTube's suggestions, also when the app starts from
        // Android Auto or the widget and the activity (which sets it again) never opens.
        com.aero.musicplayer.data.innertube.Innertube.regionOverride = com.aero.musicplayer.data.UserCountry.quick(this)
        // The home-screen widget follows the shared player service.
        com.aero.musicplayer.data.AppHooks.onPlayerChanged = { context, player ->
            com.aero.musicplayer.widget.NowPlayingWidget.refresh(context, player)
            com.aero.musicplayer.lyrics.LyricsOutside.onPlayer(player)
        }
        // The notification's covers through the app's image cache, shared with the player's.
        com.aero.musicplayer.playback.PlaybackHooks.sessionArtwork = { SessionArtwork(it) }
        com.aero.musicplayer.data.AppHooks.onPlayerStopped = { context ->
            com.aero.musicplayer.widget.NowPlayingWidget.stopped(context)
            com.aero.musicplayer.lyrics.LyricsOutside.onPlayer(null)
        }
        java.util.Locale.setDefault(com.aero.musicplayer.ui.theme.AppLanguages.wrap(this).resources.configuration.locales[0])
        // The words on every screen, in the chosen language (the phone's own when none is chosen).
        com.aero.musicplayer.i18n.Tr.use(this, com.aero.musicplayer.ui.theme.AppLanguages.selected(this).tag)
        com.aero.musicplayer.data.Core.init(this)
        // Tips at first use: which were seen.
        com.aero.musicplayer.data.tips.Tips.init(this)
        // Settings › Equalizer › Each output its own: follows the output from now on.
        com.aero.musicplayer.playback.OutputEqualizer.start(this)
        com.aero.musicplayer.ui.theme.HourlyPaletteStore.init(this)
        // The icon's long-press shortcuts, published again only for a new version or language (off main thread).
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            com.aero.musicplayer.ui.LauncherShortcuts.update(this@AeroApp)
        }
        // Lyrics on widgets and floating over other apps; each does nothing until turned on.
        com.aero.musicplayer.lyrics.FloatingLyrics.install(this)
        com.aero.musicplayer.lyrics.LyricsOutside.install(this, com.aero.musicplayer.widget.WidgetLyrics, com.aero.musicplayer.lyrics.FloatingLyrics)
        // Spotify's personal song radio, when Spotify is connected; the cookie stays with the WebView.
        com.aero.musicplayer.data.spotify.SpotifyWebPlayer.account = {
            if (com.aero.musicplayer.ui.spotify.SpotifyConnection.connected.value) com.aero.musicplayer.ui.spotify.SpotifyConnection.cookie() else null
        }
        // Last session's Home, shown at once and refreshed in the background.
        // Kept under the country and language it was made for: opened somewhere else, Home is fetched afresh.
        MusicRepository.init(this)?.let { saved ->
            ScreenCache.put(com.aero.musicplayer.ui.home.homeCacheKey(locale = MusicRepository.savedHomeLocale ?: MusicRepository.homeLocale()), saved, at = MusicRepository.homeSavedAt)
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // The phone's language changed: follow it, when the app is set to.
        com.aero.musicplayer.i18n.Tr.use(this, com.aero.musicplayer.ui.theme.AppLanguages.selected(this).tag)
        com.aero.musicplayer.ui.LauncherShortcuts.update(this)
    }
}


