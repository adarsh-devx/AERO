package com.aero.musicplayer.desktop

import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** aero:// links and one app at a time. */
class NativeIntegrationTest {
    @Test fun onlyTheLinkFormsTheAppKnowsAreOpened() {
        assertEquals(DeepLinks.Target.Song("dQw4w9WgXcQ"), DeepLinks.parse("aero://song/dQw4w9WgXcQ"))
        assertEquals(DeepLinks.Target.Album("MPREb_4pL8gzRtw1p"), DeepLinks.parse("aero://album/MPREb_4pL8gzRtw1p"))
        assertEquals(DeepLinks.Target.Artist("UCuAXFkgsw1L7xaCfnd5JJOw"), DeepLinks.parse("aero://artist/UCuAXFkgsw1L7xaCfnd5JJOw/"))
        // A playlist id is shown to the page as its browse id.
        assertEquals(DeepLinks.Target.Playlist("VLPLrAXtmErZgOeiKm4sgNOknGvNjby9efdf"), DeepLinks.parse("aero://playlist/PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf"))
        assertEquals(DeepLinks.Target.Playlist("VLOLAK5uy_abc"), DeepLinks.parse("aero://playlist/VLOLAK5uy_abc"))
        // Everything else: other schemes, malformed ids, paths that try for more.
        for (bad in listOf(
            "aero://song/short", "aero://song/dQw4w9WgXcQ/extra", "aero://album/UCabc", "aero://artist/MPREb_x",
            "aero://settings/reset", "https://music.youtube.com/watch?v=dQw4w9WgXcQ", "file:///etc/passwd",
            "aero://song/../../x", "K7QXM2PA9DTE", "", "aero://playlist/DROP;TABLE",
        )) assertNull(bad, DeepLinks.parse(bad))
    }

    @Test fun aSecondStartHandsItsLinkToTheFirst() {
        val dir = Files.createTempDirectory("instance").toFile()
        val got = CopyOnWriteArrayList<List<String>>()
        val first = SingleInstance(dir) { got += it }
        assertTrue(first.claim())
        try {
            val second = SingleInstance(dir) {}
            assertFalse("the lock is held", second.claim())
            assertTrue(second.handOff(listOf("aero://song/dQw4w9WgXcQ")))
            val until = System.currentTimeMillis() + 3_000
            while (got.isEmpty() && System.currentTimeMillis() < until) Thread.sleep(20)
            assertEquals(listOf(listOf("aero://song/dQw4w9WgXcQ")), got.toList())
            // Readable by this user alone, where the system has POSIX permissions.
            val info = java.io.File(dir, "instance.json")
            if (java.nio.file.FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
                assertEquals("rw-------", java.nio.file.attribute.PosixFilePermissions.toString(Files.getPosixFilePermissions(info.toPath())))
            }
            // Without the token, nothing is taken.
            val port = org.json.JSONObject(info.readText()).getInt("port")
            java.net.Socket(java.net.InetAddress.getLoopbackAddress(), port).use { s ->
                s.getOutputStream().write("{\"token\":\"wrong\",\"args\":[\"aero://song/aaaaaaaaaaa\"]}\n".toByteArray())
                s.soTimeout = 2_000
                assertNull(runCatching { s.getInputStream().bufferedReader().readLine() }.getOrNull())
            }
            Thread.sleep(200)
            assertEquals(1, got.size)
        } finally {
            first.release()
        }
        // Once the first has gone, the next start is the first.
        val next = SingleInstance(dir) {}
        assertTrue(next.claim())
        next.release()
    }
}


