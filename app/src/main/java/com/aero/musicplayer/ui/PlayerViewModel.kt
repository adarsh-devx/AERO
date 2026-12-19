package com.aero.musicplayer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aero.musicplayer.data.lyrics.Lyrics
import com.aero.musicplayer.data.lyrics.LyricsRepository
import com.aero.musicplayer.data.model.Song
import com.aero.musicplayer.playback.PlayerConnection
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.aero.musicplayer.data.settings.AppSettings
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.aero.musicplayer.data.model.artworkAt

/** How long lyrics wait for a music video's SponsorBlock stretches before going on without them, until they come. */
private const val GAPS_WAIT_MS = 3_000L

sealed interface LyricsState {
    data object Loading : LyricsState
    data class Found(val lyrics: Lyrics) : LyricsState
    data object NotFound : LyricsState
}

/** Playback state and actions shared by every screen, plus the current track's lyrics. */
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    val player = PlayerConnection(application)

    private val artwork = com.aero.musicplayer.data.covers.PlaybackArtwork()
    /** A sharper catalogue cover found for the playing track, by its id. */
    private val betterCover = MutableStateFlow<Pair<String, String>?>(null)
    /** The fuller artist credit the catalogue bills for the playing track, by its id. */
    private val fullerArtist = MutableStateFlow<Pair<String, String>?>(null)
    val currentSong = combine(player.currentSong, betterCover, fullerArtist) { song, better, fuller ->
        song?.copy(
            thumbnailUrl = artwork.choose(song, better?.takeIf { it.first == song.videoId }?.second),
            artist = fuller?.takeIf { it.first == song.videoId }?.second ?: song.artist,
        ) ?: run { artwork.clear(); null }
    }.stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, null)

    /** Apple's animated cover and Spotify's Canvas found for the playing track, by its id. */
    private val motionFound = MutableStateFlow<Pair<String, com.aero.musicplayer.data.covers.AppleMotionArt.Motion>?>(null)
    private val canvasFound = MutableStateFlow<Pair<String, String>?>(null)
    /** Whether the full player is on screen; AppRoot keeps it current, the activity reads it. */
    private val _playerOpen = MutableStateFlow(false)
    val playerOpen = _playerOpen.asStateFlow()
    fun setPlayerOpen(open: Boolean) { _playerOpen.value = open }
    /** The animated cover to loop in the player's cover; null when none, or turned off since. */
    val coverVideo = combine(player.currentSong, motionFound, AppSettings.ui) { song, found, ui ->
        found?.takeIf { song != null && it.first == song.videoId && ui.animatedCovers && !ui.reduceAnimation }?.second
    }.stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, null)
    /** The Canvas to loop behind the player; null when none, or turned off or disconnected since. */
    val canvasVideo = combine(player.currentSong, canvasFound, AppSettings.ui, com.aero.musicplayer.ui.spotify.SpotifyConnection.connected) { song, found, ui, connected ->
        found?.takeIf { song != null && it.first == song.videoId && ui.spotifyCanvas && connected && !ui.reduceAnimation }?.second
    }.stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly, null)
    val queue = player.queue
    val currentIndex = player.currentIndex
    val upNext = player.upNext
    val hasNext = player.hasNext
    /** A song before this one to go back to (else going back starts this one over). */
    val hasPrevious = player.hasPrevious
    val isPlaying = player.isPlaying
    val isSounding = player.isSounding
    val isBuffering = player.isBuffering
    val loadingMessage = player.loadingMessage
    val shuffleEnabled = player.shuffleEnabled
    val videoMode = player.videoMode
    val videoAvailable = player.videoAvailable
    val shuffleMode = player.shuffleMode
    val smartShuffleAvailable = player.smartShuffleAvailable
    val repeatMode = player.repeatMode
    val durationMs = player.durationMs
    val playbackError = player.error
    val source = player.source
    val audioFormat = player.audioFormat
    /** Fires on each seek and each silence skipped, for the lyrics clock to take a jump cleanly. */
    val seeks = player.jumps

    private val _lyrics = MutableStateFlow<LyricsState>(LyricsState.Loading)
    val lyrics = _lyrics.asStateFlow()

    init {
        viewModelScope.launch { player.connect() }
        viewModelScope.launch { watchLyrics() }
        viewModelScope.launch {
            combine(player.currentSong, player.queue, player.upNext) { current, queue, next ->
                listOfNotNull(current) + next.take(2).mapNotNull { queue.getOrNull(it) }
            }.distinctUntilChanged().collectLatest { songs ->
                // Saving data, the songs after this one get only their small cover ahead (the
                // queue's): the player's large one is fetched when the song plays.
                val saving = com.aero.musicplayer.data.DataPolicy.saving()
                kotlinx.coroutines.coroutineScope {
                    songs.forEachIndexed { i, song -> launch {
                        val saved = com.aero.musicplayer.data.download.Downloads.artFor(song.videoId)?.toURI()?.toString()
                        val cached = if (AppSettings.ui.value.albumCovers) com.aero.musicplayer.data.covers.AlbumCovers.cached(song) else null
                        warmArtwork(saved ?: cached ?: song.thumbnailUrl, large = i == 0 || !saving)
                    } }
                }
            }
        }
        viewModelScope.launch {
            // The catalogue's fuller credit can be on record already (the song
            // played before) or land while it plays; both paths land here.
            player.currentSong.distinctUntilChangedBy { it?.videoId }.collectLatest { song ->
                fullerArtist.value = song?.videoId?.let { id ->
                    com.aero.musicplayer.data.lossless.ExternalStreams.artistLine(id)?.let { id to it }
                }
            }
        }
        viewModelScope.launch {
            com.aero.musicplayer.data.lossless.ExternalStreams.artistsReady.collect { id ->
                if (player.currentSong.value?.videoId == id) {
                    com.aero.musicplayer.data.lossless.ExternalStreams.artistLine(id)?.let { fullerArtist.value = id to it }
                }
            }
        }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            // Reading the cookie starts the WebView engine: off the main thread, and not at app start.
            com.aero.musicplayer.ui.spotify.SpotifyConnection.refresh()
            com.aero.musicplayer.ui.spotify.SpotifyConnection.syncPlaylists()
            player.currentSong.distinctUntilChangedBy { it?.videoId }.collectLatest { song ->
                if (song == null || !com.aero.musicplayer.data.covers.AlbumCovers.wants(song)) return@collectLatest
                val ui = AppSettings.ui.value
                // Clips are only fetched where they may play: motion allowed, and off mobile data when asked.
                val moving = !ui.reduceAnimation && !(ui.animatedCoversWifiOnly && AppSettings.onMeteredNetwork())
                val motion = moving && ui.animatedCovers
                if (!ui.albumCovers && !motion && !(moving && ui.spotifyCanvas)) return@collectLatest
                // A sharper cover found for this song before: straight away once it's shown to load,
                // rather than after waiting for the song's length.
                if (ui.albumCovers) com.aero.musicplayer.data.covers.AlbumCovers.cached(song)?.let {
                    if (warmArtwork(it) && player.currentSong.value?.videoId == song.videoId) betterCover.value = song.videoId to it
                }
                // Apple, Deezer and Spotify are matched on the exact length, so wait for the player's.
                val duration = withTimeoutOrNull(20_000) {
                    player.durationOf.first { (id, ms) -> id == song.videoId && ms > 0 }.second
                } ?: 0L
                // The catalogue cover, the animated cover and the Canvas are only ever shown in
                // the app: with it off screen (music in the background, the screen off) they're
                // looked up when it comes back, and not at all for songs heard only meanwhile.
                com.aero.musicplayer.playback.AppOnScreen.awaitShown()
                kotlinx.coroutines.coroutineScope {
                    if (ui.albumCovers && betterCover.value?.first != song.videoId) launch {
                        com.aero.musicplayer.data.covers.AlbumCovers.coverFor(song, duration)?.let {
                            // Keep the visible cover until its replacement is decoded and cached.
                            if (warmArtwork(it)) betterCover.value = song.videoId to it
                        }
                    }
                    if (motion && duration > 0) launch {
                        com.aero.musicplayer.data.covers.AppleMotionArt.forSong(song, duration)?.let { motionFound.value = song.videoId to it }
                    }
                    if (moving && ui.spotifyCanvas) launch {
                        // Canvas waits for the length without the cap above: on a
                        // slow connection the player may take far longer than
                        // 20s to prepare the song, and a capped wait meant the
                        // Canvas was skipped for good. collectLatest cancels
                        // this wait the moment the song changes, so waiting is
                        // safe. The cookie is read after the wait, and a failed
                        // fetch is retried instead of given up on.
                        val d = player.durationOf.first { (id, ms) -> id == song.videoId && ms > 0 }.second
                        val cookie = withTimeoutOrNull(30_000) {
                            var found = com.aero.musicplayer.ui.spotify.SpotifyConnection.cookie()
                            while (found == null) {
                                kotlinx.coroutines.delay(500)
                                found = com.aero.musicplayer.ui.spotify.SpotifyConnection.cookie()
                            }
                            found
                        } ?: return@launch
                        var attempt = 0
                        while (true) {
                            try {
                                com.aero.musicplayer.data.spotify.SpotifyWebPlayer.canvasFor(song, d, cookie)?.let { canvasFound.value = song.videoId to it }
                                break
                            } catch (e: com.aero.musicplayer.data.spotify.SpotifyWebPlayer.SignedOut) {
                                com.aero.musicplayer.ui.spotify.SpotifyConnection.lost(e.message)
                                break
                            } catch (e: java.io.IOException) {
                                attempt++
                                if (attempt >= 3) {
                                    com.aero.musicplayer.data.DebugLog.w("Canvas", "no canvas for ${song.videoId}", e)
                                    break
                                }
                                kotlinx.coroutines.delay(3_000)
                            }
                        }
                    }
                }
            }
        }
    }

    /** Fetches [url]'s cover ahead of its being drawn: row-sized, and player-sized when [large]. */
    private suspend fun warmArtwork(url: String?, large: Boolean = true): Boolean {
        if (url == null) return false
        val app = getApplication<Application>()
        val loader = coil3.SingletonImageLoader.get(app)
        return withTimeoutOrNull(5_000) {
            kotlinx.coroutines.coroutineScope {
                val small = async {
                    loader.execute(coil3.request.ImageRequest.Builder(app)
                        .data(url.artworkAt(com.aero.musicplayer.data.model.ROW_ART_PX)).size(com.aero.musicplayer.data.model.ROW_ART_PX).build())
                }
                if (!large) return@coroutineScope small.await() is coil3.request.SuccessResult
                val result = loader.execute(coil3.request.ImageRequest.Builder(app)
                    .data(url.artworkAt(com.aero.musicplayer.data.model.PLAYER_ART_PX)).size(com.aero.musicplayer.data.model.PLAYER_ART_PX).build())
                small.await()
                result is coil3.request.SuccessResult
            }
        } ?: false
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun watchLyrics() {
        combine(
            // A new title on the same id (a song from an add-on matched to an upload) is a new song too.
            currentSong.distinctUntilChangedBy { it?.let { s -> Triple(s.videoId, s.title, s.artist) } },
            AppSettings.lyrics.map { Triple(it.ordered, it.preferWordSynced, it.chosen) }.distinctUntilChanged(),
        ) { song, _ -> song }.collectLatest { song ->
            if (song == null) return@collectLatest
            _lyrics.value = LyricsState.Loading
            com.aero.musicplayer.lyrics.NowPlayingLyrics.set(song.videoId, null)
            // LRCLIB matches on duration, and the player's figure is exact
            // where the row's "3:45" is rounded. Without it any version's
            // lyrics can match, so wait for it while the stream starts. It
            // has to be this song's: right after a change the player can
            // still report the last one's, and lyrics found with that are
            // another version's, out of step from the first line.
            // Apple, Deezer and Spotify are matched on the exact length, so wait for the player's.
            // No giving up after a while: a song restored at app start may not be
            // played until long after it became current, and its length only
            // arrives once it is; a timed-out wait skipped the clips for good,
            // until the song was left and returned to. collectLatest cancels
            // this wait when the song changes, so waiting is safe.
            val duration = player.durationOf.map { (id, ms) ->
                ms.takeIf { id == song.videoId && it > 0 } ?: 0L
            }.first { it > 0 }
            // A music video's stretches without the song (a talking intro, a scene with no
            // music) aren't in the lyrics' timing: they're looked up for the song without them
            // and moved past each. Whether "Skip non-music parts" is on or not: on, the player
            // jumps the stretch; off, it plays, and the lyrics wait through it. Only the lookup
            // waits, and only so long; stretches that arrive later place the lyrics again.
            if (!com.aero.musicplayer.data.isYouTubeId(song.videoId)) {
                showLyrics(song, duration, emptyList())
                return@collectLatest
            }
            kotlinx.coroutines.coroutineScope {
                val lookup = async {
                    com.aero.musicplayer.data.sponsorblock.SponsorBlock.segments(song.videoId, setOf(com.aero.musicplayer.data.lyrics.LyricsGaps.CATEGORY))
                        .let { com.aero.musicplayer.data.lyrics.LyricsGaps.of(it, duration) }
                }
                val early = withTimeoutOrNull(GAPS_WAIT_MS) { lookup.await() }
                if (early != null) {
                    showLyrics(song, duration, early)
                    return@coroutineScope
                }
                val without = launch { showLyrics(song, duration, emptyList()) }
                val late = lookup.await()
                if (late.isNotEmpty()) {
                    without.cancelAndJoin()
                    showLyrics(song, duration, late)
                }
            }
        }
    }

    /** Looks [song]'s lyrics up for the song without [gaps] and shows them placed on the video's clock. */
    private suspend fun showLyrics(song: Song, duration: Long, gaps: List<com.aero.musicplayer.data.lyrics.LyricsGaps.Gap>) {
        val songMs = com.aero.musicplayer.data.lyrics.LyricsGaps.songMs(duration, gaps)
        // Plain text often means a synced source was busy just then; the
        // repository asks again a little later and sends better lyrics on.
        // The video's own captions are timed to it, gaps and all: taken onto the song's clock first.
        LyricsRepository.lyricsUpdates(song.videoId, song.title, song.artist, songMs,
            videoTimed = { com.aero.musicplayer.data.lyrics.LyricsGaps.fromVideo(it, gaps) }).collect { found ->
            val placed = found?.let { com.aero.musicplayer.data.lyrics.LyricsGaps.onto(it, gaps) }
            _lyrics.value = placed?.let(LyricsState::Found) ?: LyricsState.NotFound
            // The widgets and floating lyrics show these too, rather than looking them up again.
            com.aero.musicplayer.lyrics.NowPlayingLyrics.set(song.videoId, placed)
        }
    }

    fun play(song: Song, source: String? = null) { player.play(song, source) }
    /** Plays [song] as its music video from the start. */
    fun playVideo(song: Song, source: String? = null): Boolean = player.playVideo(song, source)
    fun playAll(songs: List<Song>, startIndex: Int = 0, shuffle: Boolean = false, source: String? = null, fromList: Boolean = true) {
        player.playAll(songs, startIndex, shuffle, source, fromList = fromList)
    }
    /** Shuffles [songs] with similar songs mixed in. */
    fun smartShuffle(songs: List<Song>, source: String? = null) {
        player.playAll(songs, 0, shuffle = true, source = source, smart = true)
    }
    fun playNext(song: Song) { player.playNext(song) }
    fun addToQueue(song: Song) { player.addToQueue(song) }
    fun togglePlayPause() { player.togglePlayPause() }

    /** Switches the playing song between its audio stream and its music video. */
    fun setVideoMode(on: Boolean) = Unit
    fun dismiss() = player.dismiss()
    fun skipNext() { player.skipNext() }
    fun skipPrevious() { player.skipPrevious() }
    fun toggleShuffle() { player.toggleShuffle() }
    /** Off, shuffle, then smart shuffle for a queue from a list; returns the new mode. */
    fun cycleShuffle(): com.aero.musicplayer.playback.ShuffleMode {
        return player.cycleShuffle()
    }
    fun cycleRepeatMode() { player.cycleRepeatMode() }
    fun playQueueItem(index: Int) { player.playQueueItem(index) }
    fun removeQueueItem(index: Int) { player.removeQueueItem(index) }
    fun moveQueueItem(from: Int, to: Int) { player.moveQueueItem(from, to) }
    /**
     * Empties Up Next on this device, the song playing keeps on and the songs played stay behind
     * it, with Undo to put the same songs back in the order they were to play.
     */
    fun clearUpNext() {
        val cleared = player.clearUpcoming() ?: return
        com.aero.musicplayer.data.Pills.withAction(com.aero.musicplayer.i18n.Tr.t("Up next cleared"), com.aero.musicplayer.i18n.Tr.t("Undo")) {
            player.restoreUpcoming(cleared)
        }
    }
    /** A song on its own; the service follows it with radio. */
    fun startRadio(song: Song) { player.play(song, com.aero.musicplayer.i18n.Tr.f("{0} radio", song.title)) }
    fun seekTo(positionMs: Long) { player.seekTo(positionMs) }
    fun positionMs(): Long = player.currentPositionMs()
    fun bufferedPositionMs(): Long = player.bufferedPositionMs()

    override fun onCleared() {
        player.disconnect()
        super.onCleared()
    }
}

