package com.aero.musicplayer.ui.settings

import com.aero.musicplayer.ui.theme.AppIcons

/** A page of settings, reached from the list on the main Settings page. */
internal class SettingsCategory(
    val key: String,
    val title: String,
    val summary: String,
    val iconRes: Int,
    /** Subsections, each a heading and the titles of the settings under it, in order. */
    val groups: List<Pair<String, List<String>>>,
)

/**
 * Subsections that show only their first few settings until "See more" is
 * tapped, by heading. Search always shows every match.
 */
internal val FOLDED_GROUPS = mapOf(
    "Seek bar" to 2,
    "Between songs" to 3,
    "Pages" to 3,
    "On the player" to 3,
)

/** Subsections drawn as a card with no heading over it: the page's title already says what it is. */
internal val UNLABELLED_GROUPS = setOf("YouTube Music")

/** Subsections whose settings sit side by side in one row instead of stacked: the two developers. */
internal val SIDE_BY_SIDE_GROUPS = setOf("Developers")

/** Settings shown as a row on the main Settings page instead of on their category's page; search still finds them. */
internal val MAIN_PAGE_ONLY = setOf("Audio sources")

/** A short line under a subsection's card, saying what it's for. */
internal val GROUP_NOTES = mapOf(
    "YouTube Music" to "A Google account can have Personal and Brand profiles. Each has its own library, likes and history.",
    "Connected services" to "Each one is optional. Spotify brings over your playlists; songs still play through Aero's own sources.",
)

/**
 * Where every setting lives. Each page is named for what someone opening it is looking for,
 * and each setting is on the page they'd try first: everything about a service with that
 * service, every kind of quality with sound, everything about listening history together,
 * Home and Library's own options with Home and Library. A setting not named here lands under
 * "More" on its section's page, so a new one is never lost, but every setting today has its place
 * (SettingsLayoutTest checks it).
 */
internal val SETTINGS_CATEGORIES = listOf(
    SettingsCategory(
        "account", "Account & integrations", "YouTube Music, Spotify and your other devices", AppIcons.Person,
        listOf(
            "YouTube Music" to listOf("YouTube Music account", "Listen as", "Add another account", "Sign out"),
            "Connected services" to listOf("Spotify account", "Spotify", "Music server"),
            "Other devices" to listOf("Your devices", "Link a device"),
            "Links" to listOf("Open YouTube Music links"),
        ),
    ),
    SettingsCategory(
        "audio", "Sound and quality", "Streaming quality, lossless, loudness, effects and bit-perfect output", AppIcons.GraphicEq,
        listOf(
            "Streaming quality" to listOf("On Wi-Fi", "On mobile data"),
            "Lossless" to listOf("Lossless streaming", "Audio sources"),
            "Loudness" to listOf("Loudness normalization", "Volume level"),
            "Effects" to listOf("Equalizer", "Clarity", "Spatial audio", "System audio effects"),
            "Output and bit-perfect" to listOf("Bit-perfect output", "Prefer USB DAC"),
        ),
    ),
    SettingsCategory(
        "playback", "Playback", "Automix, crossfade, autoplay, headphones and background", AppIcons.PlayCircle,
        listOf(
            "Between songs" to listOf("Automix", "Automix length", "Crossfade", "Keep albums gapless", "Skip silence"),
            "Loading ahead" to listOf("Data saver"),
            "Autoplay and suggestions" to listOf("Autoplay", "Recommendations", "Smart shuffle", "Songs, not music videos"),
            "Headphones and background" to listOf("Resume when headphones connect", "Resume after other apps", "Background playback", "Stop music on close from recents"),
            "What's this song?" to listOf("Listen over other apps"),
        ),
    ),
    SettingsCategory(
        "lyrics", "Lyrics", "Sync, animation, size and sources", AppIcons.Lyrics,
        listOf(
            "Display" to listOf("Synced lyrics", "Lyrics text size", "Lyrics alignment"),
            "Effects" to listOf("Lyrics animation"),
            "Lyrics page" to listOf("Lyrics take the screen", "Keep the screen on for lyrics"),
            "Outside the app" to listOf("Lyrics on widgets", "Floating lyrics"),
            "Sources" to listOf("Lyrics sources"),
        ),
    ),
    SettingsCategory(
        "look", "Appearance", "Theme, layout, language and haptics", AppIcons.Palette,
        listOf(
            "Theme" to listOf("Theme", "Hourly palette", "Shuffle palette now", "Fonts & readability", "Player layout"),
            "Language" to listOf("App language"),
            "Feel" to listOf("Haptic feedback"),
        ),
    ),
    SettingsCategory(
        "library", "Home and Library", "Tabs, playlists, new releases and what's hidden", AppIcons.LibraryMusic,
        listOf(
            "Library" to listOf("Radio tab", "Playlists in Library", "Import a playlist", "Swipe songs to queue them"),
            "New releases" to listOf("New-release alerts", "Followed artists"),
            "What's hidden" to listOf("Hide explicit content", "Hidden songs and artists"),
        ),
    ),
    SettingsCategory(
        "data", "Downloads and storage", "Downloads, local music, cache and backups", AppIcons.Storage,
        listOf(
            "Downloads" to listOf("Downloaded songs", "Download quality", "Download on Wi-Fi only", "Export compatible downloads"),
            "Smart downloads" to listOf("Smart downloads", "Keep today's mixes offline", "Smart download limit", "Smart download battery"),
            "Music on this phone" to listOf("Local music folder"),
            "Space used" to listOf("Song cache limit", "Clear cache", "Cache playlists"),
            "Backup" to listOf("Export data", "Import data"),
        ),
    ),
    SettingsCategory(
        "history", "Listening history", "Replay, Wrapped, syncing and clearing what you've played", AppIcons.History,
        listOf(
            "Your year" to listOf("Replay", "Wrapped"),
            "Syncing" to listOf("Sync listening history", "Pause account sync", "Listens from YouTube Music"),
            "Clear" to listOf("Clear listening history"),
        ),
    ),
    SettingsCategory(
        "about", "About", "Updates, source code, community and help", AppIcons.Info,
        listOf(
            "Developers" to listOf("Adarsh-devx"),
            "Updates" to listOf("Check for updates", "Check for updates automatically"),
            "Community" to listOf("Source code", "Star on GitHub"),
            "Help" to listOf("Export diagnostics"),
        ),
    ),
)

/** How the main Settings page groups its pages: what's yours, how it sounds, how it looks, the app. */
internal val SETTINGS_HOME = listOf(
    "You" to listOf("account", "history"),
    "Listening" to listOf("audio", "playback", "lyrics"),
    "Look and feel" to listOf("look"),
    "Your music" to listOf("library", "data"),
    "App" to listOf("about"),
)

/** For a setting no category names: the page its old section belongs on. */
internal val SECTION_HOME = mapOf(
    "Account" to "account",
    "Audio quality" to "audio",
    "Playback" to "playback",
    "Appearance" to "look",
    "Lyrics" to "lyrics",
    "New releases" to "library",
    "Content" to "library",
    "Downloads" to "data",
    "Local music" to "data",
    "Storage" to "data",
    "Your data" to "data",
    "Your music server" to "account",
    "Import" to "library",
    "Miscellaneous" to "look",
    "Advanced" to "about",
)


