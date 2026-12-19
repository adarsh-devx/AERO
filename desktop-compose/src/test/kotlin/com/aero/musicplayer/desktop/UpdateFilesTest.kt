package com.aero.musicplayer.desktop

import java.io.File
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateFilesTest {
    private val tag = "v1.2.0"
    private val windows = UpdateFiles.Machine("Windows 11")
    private val mac = UpdateFiles.Machine("Mac OS X")
    private val linux = UpdateFiles.Machine("Linux")

    @Test
    fun versionsCompareWithOrWithoutTheirV() {
        assertTrue(Updates.newer("v1.2.0", "1.1.9"))
        assertTrue(Updates.newer("1.10.0", "v1.9.0"))
        assertFalse(Updates.newer("v1.2.0", "1.2.0"))
        assertFalse(Updates.newer("1.1.0", "1.2.0"))
    }

    @Test
    fun aReleaseIsReadFromGitHubsApi() {
        val json = JSONObject(
            """
            {"tag_name": "v1.2.0", "html_url": "https://github.com/adarsh-devx/AERO/releases/tag/v1.2.0",
             "body": "## What's new\n\n- **Faster** start-up\n- More",
             "assets": [
               {"name": "Aero-Music-v1.2.0-windows-x64-setup.exe", "browser_download_url": "https://github.com/x/setup.exe", "size": 123},
               {"name": "no-address"},
               {"name": "http.exe", "browser_download_url": "http://example.com/http.exe"}
             ]}
            """.trimIndent(),
        )
        val found = Updates.parseRelease(json)!!
        assertEquals("1.2.0", found.version)
        assertEquals("v1.2.0", found.tag)
        assertEquals("What's new", found.notes)
        assertEquals(listOf(UpdateFiles.Asset("Aero-Music-v1.2.0-windows-x64-setup.exe", "https://github.com/x/setup.exe", 123)), found.assets)
        assertNull(Updates.parseRelease(JSONObject("{}")))
    }

    @Test
    fun updatesAreWindowsOnly() {
        assertEquals("Aero-Music-v1.2.0-windows-x64-setup.exe" to UpdateFiles.Kind.WINDOWS_SETUP, UpdateFiles.fileFor(tag, windows))
        assertNull(UpdateFiles.fileFor(tag, mac))
        assertNull(UpdateFiles.fileFor(tag, linux))
        assertNull(UpdateFiles.fileFor(tag, UpdateFiles.Machine("FreeBSD")))
        assertEquals(
            listOf(
                "Aero-Music-v1.2.0-windows-x64-setup.exe",
                "Aero-Music-v1.2.0-desktop-SHA256SUMS.txt",
                "Aero-Music-v1.2.0-desktop-SHA256SUMS.txt.sig",
            ),
            UpdateFiles.expectedAssets(tag).map { it.name },
        )
    }

    @Test
    fun aReleaseWithoutThisSystemsFileHasNothingToPick() {
        val all = UpdateFiles.expectedAssets(tag)
        val pick = UpdateFiles.pick(tag, all, windows)!!
        assertEquals("Aero-Music-v1.2.0-windows-x64-setup.exe", pick.file.name)
        assertEquals("https://github.com/adarsh-devx/AERO/releases/download/v1.2.0/Aero-Music-v1.2.0-windows-x64-setup.exe", pick.file.url)
        assertEquals("Aero-Music-v1.2.0-desktop-SHA256SUMS.txt", pick.sums?.name)
        assertEquals("Aero-Music-v1.2.0-desktop-SHA256SUMS.txt.sig", pick.sig?.name)
        assertNull(UpdateFiles.pick(tag, all, linux))
        assertNull(UpdateFiles.pick(tag, all, mac))

        val unsigned = UpdateFiles.pick(tag, listOf(all.first()), windows)!!
        assertNull(unsigned.sums)
        assertNull(unsigned.sig)
    }

    @Test
    fun theChecksumListIsReadLineByLine() {
        val a = "a".repeat(64)
        val b = "B".repeat(64)
        val text = "$a  other-installer.exe\r\n$b *Aero-Music-v1.2.0-windows-x64-setup.exe\nnot a line\n${"c".repeat(63)}  short.txt\n"
        assertEquals(
            mapOf("other-installer.exe" to a, "Aero-Music-v1.2.0-windows-x64-setup.exe" to "b".repeat(64)),
            UpdateFiles.parseSums(text),
        )
    }

    @Test
    fun onlyASignedListWithTheRightKeyGivesAHash() {
        val pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
        val other = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
        val hash = "0123456789abcdef".repeat(4)
        val name = "Aero-Music-v1.2.0-windows-x64-setup.exe"
        val sums = "$hash  $name\n".toByteArray()
        val sig = Base64.getEncoder().encodeToString(
            Signature.getInstance("Ed25519").run { initSign(pair.private); update(sums); sign() },
        ) + "\n"
        // The key as keys/desktop-update-ed25519.pem holds it.
        val pem = "-----BEGIN PUBLIC KEY-----\n" + Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(pair.public.encoded) + "\n-----END PUBLIC KEY-----\n"
        val key = UpdateFiles.readKey(pem)
        assertNotNull(key)

        assertTrue(UpdateFiles.verify(sums, sig, key))
        assertEquals(hash, UpdateFiles.expectedHash(sums, sig, key, name))
        assertNull("no entry for another name", UpdateFiles.expectedHash(sums, sig, key, "other-installer.exe"))

        val tampered = "${"f".repeat(64)}  $name\n".toByteArray()
        assertFalse(UpdateFiles.verify(tampered, sig, key))
        assertNull(UpdateFiles.expectedHash(tampered, sig, key, name))

        assertFalse(UpdateFiles.verify(sums, sig, other.public))
        assertNull(UpdateFiles.expectedHash(sums, sig, other.public, name))

        assertFalse(UpdateFiles.verify(sums, sig, null))
        assertNull(UpdateFiles.expectedHash(sums, sig, null, name))
        assertFalse(UpdateFiles.verify(sums, "not base64!", key))
        assertFalse(UpdateFiles.verify(sums, "", key))
        assertNull(UpdateFiles.readKey("-----BEGIN PUBLIC KEY-----\nbm90IGEga2V5\n-----END PUBLIC KEY-----"))
    }

    @Test
    fun withoutABuiltInKeyNothingInstalls() {
        val key = KeyPairGenerator.getInstance("Ed25519").generateKeyPair().public
        assertEquals(
            "This build can't check update signatures, so it opens the release page.",
            UpdateInstaller.blocker(key = null, machine = windows, appPath = "C:\\Program Files\\Aero Classic\\Aero Classic.exe"),
        )
        assertNull(UpdateInstaller.blocker(key = key, machine = windows, appPath = "C:\\Program Files\\Aero Classic\\Aero Classic.exe"))
        assertNotNull(UpdateInstaller.blocker(key = key, machine = linux, appPath = null))
        // Run from the source, not an installed release.
        assertNotNull(UpdateInstaller.blocker(key = key, machine = mac, appPath = null))
        assertNotNull(UpdateInstaller.blocker(key = key, machine = windows, appPath = null))
        // This test build has no key built in (keys/ isn't committed yet), or the right one if it is.
        val built = UpdateFiles.builtInKey
        if (!File("../keys/desktop-update-ed25519.pem").exists()) assertNull(built)
    }

    @Test
    fun aFilesHashIsItsSha256() {
        val file = File.createTempFile("update", ".bin").apply { deleteOnExit(); writeText("abc") }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", UpdateFiles.sha256(file))
    }

    @Test
    fun releaseNotesShortenToOneLine() {
        assertEquals("Faster start-up", UpdateFiles.shortNotes("\n\n- **Faster** start-up\n- more"))
        assertEquals("", UpdateFiles.shortNotes(""))
        assertEquals(10, UpdateFiles.shortNotes("x".repeat(50), max = 10).length)
    }
}

