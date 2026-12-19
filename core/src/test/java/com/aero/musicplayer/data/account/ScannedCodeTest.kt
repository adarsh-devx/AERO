package com.aero.musicplayer.data.account

import org.junit.Assert.assertEquals
import org.junit.Test

class ScannedCodeTest {
    @Test fun retiredPagesPairLinkIsNotRecognized() {
        assertEquals(ScannedCode.NOT_AERO, ScannedCode.of("https://adarsh-devx.github.io/AERO/pair/#abc"))
    }

    @Test fun nativeSignInCodesAreRecognizedButRemoteCodeIsNot() {
        assertEquals(ScannedCode.SIGN_IN, ScannedCode.of("aero://pair/#abc"))
        assertEquals(ScannedCode.WEB_SIGN_IN, ScannedCode.of("aero://pair/web#abc"))
        assertEquals(ScannedCode.OTHER_AERO, ScannedCode.of("aero://remote/#abc"))
        assertEquals(ScannedCode.OTHER_AERO, ScannedCode.of("aero://together/ABCD"))
        assertEquals(ScannedCode.NOT_AERO, ScannedCode.of("https://example.com"))
    }
}

