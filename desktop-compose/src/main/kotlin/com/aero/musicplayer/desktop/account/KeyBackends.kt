package com.aero.musicplayer.desktop

import com.sun.jna.Platform
import com.sun.jna.platform.win32.Crypt32Util
import java.io.File

/**
 * Where [SecretVault]'s key is kept: the system's own protected storage. Each
 * holds one 32-byte key and nothing else, so the size limits some of them have
 * never matter; the secrets themselves are sealed with it in files.
 */
internal interface KeyBackend {
    /** Said in Settings: where the key is. */
    val label: String
    /** The key, null when none has been kept yet. Throws when the store can't be reached. */
    fun load(): ByteArray?
    /** Keeps [key], replacing any before it. Throws when the store can't be reached. */
    fun save(key: ByteArray)

    companion object {
        /** The one this system has, or null where there's none Aero can use. */
        fun forThisSystem(root: File): KeyBackend? = when {
            // The tests' own, so no run of them touches (or waits on) this computer's keyring.
            System.getProperty("aero.vault") == "memory" -> InMemoryKeys()
            Platform.isWindows() -> WindowsDataProtection(File(root, "vault.key"))
            else -> null
        }
    }
}

/** A key held only while the app runs, for tests (-Daero.vault=memory). */
internal class InMemoryKeys : KeyBackend {
    private var kept: ByteArray? = null
    override val label = "memory (tests)"
    override fun load() = kept
    override fun save(key: ByteArray) { kept = key.copyOf() }
}

/**
 * Windows' data protection (DPAPI): the key is encrypted for this Windows user
 * account and kept in a file, which no other user, nor this one on another
 * computer, can decrypt.
 */
internal class WindowsDataProtection(private val file: File) : KeyBackend {
    override val label = "Windows data protection"

    override fun load(): ByteArray? {
        if (!file.exists()) return null
        return Crypt32Util.cryptUnprotectData(file.readBytes())
    }

    override fun save(key: ByteArray) {
        val sealed = Crypt32Util.cryptProtectData(key)
        OwnerOnly.write(file, sealed)
    }
}

/** Files only this user can read and write, made so before anything goes into them. */
internal object OwnerOnly {
    fun write(file: File, bytes: ByteArray) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.delete()
        tmp.createNewFile()
        restrict(tmp)
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(file)) {
            file.delete()
            check(tmp.renameTo(file)) { "Couldn't write ${file.name}" }
        }
    }

    fun restrict(file: File) {
        runCatching { java.nio.file.Files.setPosixFilePermissions(file.toPath(), java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")) }
            .onFailure {
                file.setReadable(false, false); file.setReadable(true, true)
                file.setWritable(false, false); file.setWritable(true, true)
            }
    }
}

