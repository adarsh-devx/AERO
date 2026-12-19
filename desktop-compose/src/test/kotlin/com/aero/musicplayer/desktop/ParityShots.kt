package com.aero.musicplayer.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import com.aero.musicplayer.data.model.Song
import com.aero.musicplayer.data.settings.AppSettings
import java.io.File
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/**
 * Pictures of what the desktop gained to match the phone: songs picked in a list with the
 * selection bar over it, the queue's own bar, and Listen together not in a room, as the host
 * (with people knocking and a chat) and as a guest. Off unless asked for:
 * ./gradlew :desktop:test --tests '*ParityShots*' -Daero.shots=/some/folder
 */
class ParityShots {
    private val folder = System.getProperty("aero.shots")?.takeIf { it.isNotBlank() }?.let(::File)

    private fun shoot(name: String, width: Int, height: Int, waitMs: Long = 2_500, content: @Composable () -> Unit) {
        val scene = ImageComposeScene(width, height, Density(1f)) { content() }
        val start = System.nanoTime()
        var at = 0L
        while (at < waitMs) {
            scene.render(System.nanoTime() - start)
            Thread.sleep(50)
            at = (System.nanoTime() - start) / 1_000_000
        }
        val image = scene.render(System.nanoTime() - start)
        folder!!.mkdirs()
        File(folder, "$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        scene.close()
    }

    @Composable
    private fun Page(content: @Composable () -> Unit) {
        DesktopTheme {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalPageTop provides TOP_BAR_HEIGHT) { content() }
            }
        }
    }

    private val ids = listOf("4NRXx6U8ABQ", "XXYlFuWEuKI", "JGwWNGJdvx8", "lp-EO5I60KA", "OPf0YbXqDm0", "fHI8X4OXluQ", "kJQP7kiw5Fk", "60ItHLz5WEA")
    private val names = listOf(
        "Blinding Lights" to "The Weeknd", "Save Your Tears" to "The Weeknd", "Shape of You" to "Ed Sheeran", "Perfect" to "Ed Sheeran",
        "Uptown Funk" to "Mark Ronson, Bruno Mars", "Starboy" to "The Weeknd, Daft Punk", "Despacito" to "Luis Fonsi", "Faded" to "Alan Walker",
    )

    private fun songs(n: Int) = (0 until n).map { i ->
        val k = i % ids.size
        Song(
            if (i < ids.size) ids[k] else ids[k].dropLast(1) + ('a' + i % 26), names[k].first + if (i >= ids.size) " (Live)" else "", names[k].second,
            "https://i.ytimg.com/vi/${ids[k]}/hqdefault.jpg", "%d:%02d".format(3 + i % 2, (17 * i + 9) % 60),
        )
    }

    @Before fun setUp() {
        assumeTrue(folder != null)
        AppSettings.init(appContext)
        shotVault()
        AppSettings.updateTheme { it.copy(mode = com.aero.musicplayer.data.settings.ThemeMode.DARK) }
    }

    @Test fun selection() {
        Library.useFile(java.nio.file.Files.createTempDirectory("parityshots").resolve("desktop.json").toFile())
        val list = songs(12)
        val id = Library.createPlaylist("Late night drive")
        list.forEach { Library.addToPlaylist(id, it) }
        Player.cue(list, 0)
        val shownSongs = Library.playlists.value.first { it.id == id }.songs.map { it.toSong() }
        PageSelection.clear()
        listOf(1, 2, 3, 6).forEach { PageSelection.picked[shownSongs[it].videoId] = shownSongs[it] }
        for ((name, width) in listOf("parity-selection" to 1500, "parity-selection-narrow" to 820)) {
            shoot(name, width, 1000, 4_000) {
                Page {
                    Box(Modifier.fillMaxSize()) {
                        PlaylistPage(id) {}
                        SelectionBar(PageSelection, Modifier.align(Alignment.BottomCenter))
                    }
                }
            }
        }
        PageSelection.clear()
    }

    /** A song's comments, read from YouTube: it needs the network. */
    @Test fun comments() {
        shoot("parity-comments", 1100, 900, 12_000) { Page { CommentsDialog(songs(1).first()) {} } }
    }
}

