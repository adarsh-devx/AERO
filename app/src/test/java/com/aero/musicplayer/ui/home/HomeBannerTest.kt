package com.aero.musicplayer.ui.home

import com.aero.musicplayer.data.config.RemoteBanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Home shows the first banner in the dashboard's order. */
class HomeBannerTest {
    private fun banner(id: String, url: String) = RemoteBanner(id, id, "", "Open", url, setOf("android"))

    @Test fun otherwiseTheDashboardsOrderHolds() {
        val a = banner("a", "https://example.org/a")
        val b = banner("b", "https://example.org/b")
        assertEquals("a", homeBanner(listOf(a, b))?.id)
    }

    @Test fun emptyReturnsNull() {
        assertNull(homeBanner(emptyList()))
    }
}

