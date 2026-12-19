package com.aero.musicplayer.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopServicesTest {
    @Test
    fun theLatestReleaseIsReadFromItsAddress() {
        assertEquals("1.1.0", Updates.versionIn("https://github.com/adarsh-devx/AERO/releases/tag/v1.1.0"))
        assertEquals("1.2.0-beta.1", Updates.versionIn("https://github.com/adarsh-devx/AERO/releases/tag/v1.2.0-beta.1"))
        assertNull(Updates.versionIn("https://github.com/adarsh-devx/AERO/releases"))
    }

    @Test
    fun versionsCompareNumberByNumber() {
        assertTrue(Updates.newer("1.10.0", "1.9.3"))
        assertTrue(Updates.newer("1.1.1", "1.1"))
        assertFalse(Updates.newer("1.1.0", "1.1.0"))
        assertFalse(Updates.newer("1.0.9", "1.1.0"))
        // A release comes after its own pre-release, never before.
        assertTrue(Updates.newer("1.2.0", "1.2.0-beta"))
        assertFalse(Updates.newer("1.2.0-beta", "1.2.0"))
    }
}

