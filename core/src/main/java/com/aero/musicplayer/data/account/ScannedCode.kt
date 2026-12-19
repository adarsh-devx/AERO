package com.aero.musicplayer.data.account

/** Classifies scanned Aero links without assigning a retired TV-remote route. */
enum class ScannedCode {
    SIGN_IN,
    WEB_SIGN_IN,
    OTHER_AERO,
    NOT_AERO;

    companion object {
        fun of(text: String): ScannedCode {
            val value = text.trim()
            return when {
                value.startsWith("aero://pair/web", ignoreCase = true) || value.startsWith("aero://pair/web", ignoreCase = true) -> WEB_SIGN_IN
                value.startsWith("aero://pair", ignoreCase = true) || value.startsWith("aero://pair", ignoreCase = true) -> SIGN_IN
                value.startsWith("aero://", ignoreCase = true) || value.startsWith("aero://", ignoreCase = true) -> OTHER_AERO
                else -> NOT_AERO
            }
        }
    }
}

