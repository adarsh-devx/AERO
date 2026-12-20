import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.compose")
}

/*
 * Aero for Windows. It compiles the parts of :core
 * that are plain Kotlin as they are: the YouTube Music client and parser,
 * the song models, the HTTP client, settings, lyrics and Subsonic.
 * The few Android classes those touch (Context, SharedPreferences, Log)
 * have desktop stand-ins in src/shim. Everything else, the player
 * included, is its own. Of the phone's lossless code it takes only the
 * add-on protocol; JioSaavn, the add-on catalog and FLAC playback are its own.
 */
// core makes the NewPipe jar used below.
evaluationDependsOn(":core")

val appVersionName = rootProject.findProperty("aeroDesktopVersionName")?.toString()?.takeIf { it.isNotEmpty() } ?: "1.0.0"
val appVersionCode = rootProject.findProperty("aeroDesktopVersionCode")?.toString()?.toIntOrNull() ?: 1

val coreSources = rootProject.file("core/src/main/java")
val sharedFromCore = listOf(
    "com/aero/musicplayer/data/innertube/Innertube.kt",
    "com/aero/musicplayer/data/innertube/InnertubeParser.kt",
    "com/aero/musicplayer/data/innertube/PlayerClient.kt",
    "com/aero/musicplayer/data/network/Http.kt",
    "com/aero/musicplayer/data/logging/DebugLog.kt",
    "com/aero/musicplayer/data/core/TrackIds.kt",
    "com/aero/musicplayer/data/network/UnmeteredNetwork.kt",
    "com/aero/musicplayer/data/settings/AppSettings.kt",
    // Output kinds, for the setting that keeps FLAC off a phone's speaker (never true on a desktop).
    "com/aero/musicplayer/playback/output/AudioOutputs.kt",
    // The phone's listening stats, daily mixes and speed dial, fed from the desktop's own plays.
    "com/aero/musicplayer/data/history/History.kt",
    "com/aero/musicplayer/data/history/Wrapped.kt",
    "com/aero/musicplayer/data/history/DailyMixes.kt",
    "com/aero/musicplayer/data/history/SpeedDial.kt",
    "com/aero/musicplayer/data/history/ListenedCollections.kt",
    "com/aero/musicplayer/data/library/Hidden.kt",
    "com/aero/musicplayer/data/core/SavedFile.kt",
    // Artist pages: Apple Music's header photo and the artist's signature.
    "com/aero/musicplayer/data/covers/AppleArtistArt.kt",
    "com/aero/musicplayer/data/covers/ArtistSignatures.kt",
    // Lyrics from every source the phone asks, without the romanizer (Android's ICU).
    "com/aero/musicplayer/data/lyrics/LyricsRepository.kt",
    // Lyrics kept between launches, and the one-time tips (the dock's Search orb points one out).
    "com/aero/musicplayer/data/lyrics/LyricsDisk.kt",
    "com/aero/musicplayer/data/tips/Tips.kt",
    "com/aero/musicplayer/data/lyrics/LyricsTranslator.kt",
    "com/aero/musicplayer/data/lyrics/LyricsQuality.kt",
    "com/aero/musicplayer/data/lyrics/BetterLyrics.kt",
    "com/aero/musicplayer/data/lyrics/KuGou.kt",
    "com/aero/musicplayer/data/lyrics/LyricsPlus.kt",
    "com/aero/musicplayer/data/lyrics/LrcRed.kt",
    "com/aero/musicplayer/data/lyrics/Paxsenix.kt",
    "com/aero/musicplayer/data/metadata/Deezer.kt",
    "com/aero/musicplayer/data/metadata/AppleWebToken.kt",
    "com/aero/musicplayer/data/lyrics/NetEase.kt",
    "com/aero/musicplayer/data/lyrics/SimpMusic.kt",
    "com/aero/musicplayer/data/lyrics/YouTubeCaptions.kt",
    "com/aero/musicplayer/data/subsonic/Subsonic.kt",
    // The add-on wire protocol, as the phone reads it.
    "com/aero/musicplayer/data/addons/AddonModels.kt",
    // The owner's signed app configuration from the VPS, which carries the published add-ons.
    "com/aero/musicplayer/data/config/RemoteConfig.kt",
    // Banners and featured playlists from the dashboard that the listener closed.
    "com/aero/musicplayer/data/config/HomeDismissals.kt",
    // The YouTube Music account, signed in from the phone over the home Wi-Fi as the TV is.
    "com/aero/musicplayer/data/account/AccountStore.kt",
    "com/aero/musicplayer/data/account/SessionPairing.kt",
    // Which of this computer's addresses the code shows, and reaching a phone on the home network.
    "com/aero/musicplayer/data/account/Lan.kt",
    // A song's comments from YouTube, read as the phone reads them.
    "com/aero/musicplayer/data/comments/SongComments.kt",
    // NewPipe's patched helper, see that file.
    "org/schabi/newpipe/extractor/utils/Utils.java",
)

/*
 * The phone's own interface pieces, compiled as they are so the desktop looks
 * and moves the same: the dock and its lens, the side rail and the docked
 * player's frame, how pages and the player come and go, the player's buttons
 * and icons, and the press and focus effects. Glass, haptics and translated
 * labels, which reach into Android, have desktop stand-ins in src/shim.
 */
val appSources = rootProject.file("app/src/main/java")
val sharedFromApp = listOf(
    "com/aero/musicplayer/ui/BottomChrome.kt",
    "com/aero/musicplayer/ui/SideChrome.kt",
    "com/aero/musicplayer/ui/PageMotion.kt",
    "com/aero/musicplayer/ui/WindowLayout.kt",
    "com/aero/musicplayer/ui/player/controls/PlayerButtons.kt",
    "com/aero/musicplayer/ui/player/controls/PlayerIcons.kt",
    "com/aero/musicplayer/ui/components/FocusRing.kt",
    "com/aero/musicplayer/ui/components/Motion.kt",
    "com/aero/musicplayer/ui/components/Tips.kt",
    // Text and Icon as the shared files call them, translated through Tr (a desktop stand-in in src/shim).
    "com/aero/musicplayer/ui/theme/AppText.kt",
)

/** core's BuildConfig, for the shared files that read it, with this build's version. */
val generateBuildConfig = tasks.register("generateBuildConfig") {
    val out = layout.buildDirectory.dir("generated/buildconfig")
    outputs.dir(out)
    inputs.property("version", appVersionName)
    // Aero's Last.fm application, as the phone builds take it (core/build.gradle.kts); empty
    // in a local build, where Settings asks for the listener's own key instead.
    val lastFmKey = providers.environmentVariable("LASTFM_API_KEY").orElse("").map { it.trim() }
    val lastFmSecret = providers.environmentVariable("LASTFM_API_SECRET").orElse("").map { it.trim() }
    inputs.property("lastFmKey", lastFmKey)
    inputs.property("lastFmSecret", lastFmSecret)
    // Aero's own Discord application (discord.com/developers, named "Aero"): Discord titles
    // the card with the application's name. Empty in a local build, where Settings takes one.
    val discordAppId = providers.environmentVariable("DISCORD_APP_ID").orElse("").map { it.trim() }
    inputs.property("discordAppId", discordAppId)
    doLast {
        require(discordAppId.get().isEmpty() || discordAppId.get().matches(Regex("[0-9]{17,20}"))) { "DISCORD_APP_ID must be a Discord application id" }
        listOf(lastFmKey.get(), lastFmSecret.get()).forEach {
            require(it.isEmpty() || it.matches(Regex("[a-fA-F0-9]{32}"))) { "Last.fm credentials must be 32 hex characters" }
        }
        val file = out.get().file("com/aero/musicplayer/core/BuildConfig.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            |package com.aero.musicplayer.core
            |
            |object BuildConfig {
            |    const val DEBUG = false
            |    const val VERSION_NAME = "$appVersionName"
            |    const val VERSION_CODE = $appVersionCode
            |    const val LASTFM_API_KEY = "${lastFmKey.get()}"
            |    const val LASTFM_API_SECRET = "${lastFmSecret.get()}"
            |    const val DISCORD_APP_ID = "${discordAppId.get()}"
            |}
            |""".trimMargin(),
        )
    }
}

/*
 * The Windows sound output (native/otaudio.c) and media controls
 * (native/otmedia_win.c), built with MinGW's gcc and packaged where JNA finds them.
 */
val nativeAudio = tasks.register("nativeAudio") {
    val audio = file("native/otaudio.c")
    val mediaWin = file("native/otmedia_win.c")
    val header = rootProject.file("third_party/miniaudio/miniaudio.h")
    val out = layout.buildDirectory.dir("native-audio")
    inputs.files(audio, mediaWin, header)
    outputs.dir(out)
    doLast {
        val os = System.getProperty("os.name").lowercase()
        if (!os.contains("win")) {
            logger.warn("Native audio is only built for Windows")
            return@doLast
        }
        val dir = out.get().asFile.resolve("win32-x86-64").apply { deleteRecursively(); mkdirs() }
        fun lib(name: String) = dir.resolve("$name.dll").absolutePath
        val compiler = "gcc"
        val found = runCatching { ProcessBuilder(compiler, "--version").redirectErrorStream(true).start().apply { inputStream.readBytes() }.waitFor() == 0 }.getOrDefault(false)
        if (!found) {
            logger.warn("No C compiler ($compiler): the desktop app plays through Java Sound only")
            return@doLast
        }
        val shared = listOf("-shared", "-static-libgcc")
        val builds = listOf(
            listOf(compiler) + shared + listOf("-O2", "-fvisibility=hidden", "-I", header.parentFile.absolutePath, audio.absolutePath, "-o", lib("otaudio"), "-lole32"),
            listOf(compiler) + shared + listOf("-O2", mediaWin.absolutePath, "-o", lib("otmedia"), "-lruntimeobject", "-lole32"),
        )
        for (command in builds) {
            val process = ProcessBuilder(command).redirectErrorStream(true).start()
            val log = process.inputStream.bufferedReader().readText()
            check(process.waitFor() == 0) { "Building ${command.last { it.contains("otaudio") || it.contains("otmedia") }} failed:\n$log" }
            if (log.isNotBlank()) logger.info(log)
        }
    }
}

sourceSets {
    main {
        kotlin {
            srcDir(coreSources)
            srcDir(appSources)
            srcDir(generateBuildConfig)
            srcDir("src/shim/kotlin")
            include("com/aero/musicplayer/desktop/**", "com/aero/musicplayer/core/**", "shim/**")
            include(sharedFromCore.filter { it.endsWith(".kt") || it.endsWith("**") })
            include(sharedFromApp)
        }
        java {
            srcDir(coreSources)
            srcDir("src/shim/java")
            include("android/**", "org/schabi/newpipe/extractor/utils/JavaScript.java")
            include(sharedFromCore.filter { it.endsWith(".java") })
        }
        // The sound output library built for this system (nativeAudio, below), where JNA looks for it.
        resources.srcDir(nativeAudio)
    }
}

tasks.named<ProcessResources>("processResources") {
    from(rootProject.file("core/src/main/assets")) {
        include("i18n/*.json")
    }
    // The public key update checksum lists are signed with (docs/desktop-updates.md), when the
    // repository has it. Without it the app builds the same and only points to the release page.
    from(rootProject.file("keys")) {
        include("desktop-update-ed25519.pem")
        into("update")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

/*
 * NewPipe as core strips it, less its JavaScript runner too: the desktop runs
 * YouTube's player code with its own, on GraalJS (src/shim/java).
 */
val newPipeForDesktop = tasks.register<Jar>("newPipeForDesktop") {
    archiveFileName.set("NewPipeExtractor-desktop.jar")
    destinationDirectory.set(layout.buildDirectory.dir("stripped-libs"))
    val stripped = rootProject.project(":core").tasks.named("stripNewPipeExtractorUtils")
    dependsOn(stripped)
    from(stripped.map { zipTree(it.outputs.files.singleFile) }) {
        exclude("org/schabi/newpipe/extractor/utils/JavaScript.class")
    }
}

// Aero Classic ships for Windows x64 only.
val bytedecoPlatform = "windows-x86_64"

dependencies {
    // Models, lyrics parsing, album matching and room crypto, shared with the phone.
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")

    implementation("io.ktor:ktor-client-core:3.5.2")
    implementation("io.ktor:ktor-client-okhttp:3.5.2")
    implementation("io.ktor:ktor-client-content-negotiation:3.5.2")
    implementation("io.ktor:ktor-serialization-kotlinx-json:3.5.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")

    // Stream addresses, as on the phone: NewPipe, with core's patched helper.
    implementation(files(newPipeForDesktop))
    implementation("com.github.TeamNewPipe:nanojson:e9d656ddb49a412a5a0a5d5ef20ca7ef09549996")
    implementation("org.jsoup:jsoup:1.22.2")
    implementation("com.google.code.findbugs:jsr305:3.0.2")
    implementation("com.google.protobuf:protobuf-javalite:4.35.0")
    // YouTube's player code runs on GraalJS, with Rhino as the fallback (see JavaScript.java).
    implementation("org.graalvm.polyglot:polyglot:24.1.2")
    implementation("org.graalvm.polyglot:js-community:24.1.2")
    implementation("org.mozilla:rhino:1.8.1")
    implementation("org.mozilla:rhino-engine:1.8.1")

    // Add-on responses (the shared protocol reads them with org.json, as on the phone),
    // FLAC decoding for lossless sources, and the QR code a phone scans to verify this computer.
    // The library (liked songs, playlists, every play) in SQLite.
    implementation("org.xerial:sqlite-jdbc:3.47.1.0")
    implementation("org.json:json:20240303")
    // Where the libraries' SLF4J logging goes: standard error, which desktop.log copies (Logging).
    implementation("org.slf4j:slf4j-simple:2.0.18")
    implementation("org.jflac:jflac-codec:1.5.2")
    implementation("com.google.zxing:core:3.5.4")
    // Windows' own frame and materials under the title bar the app draws: user32 and dwmapi, from Kotlin.
    implementation("net.java.dev.jna:jna:5.17.0")
    // Windows data protection (DPAPI) for the vault key.
    implementation("net.java.dev.jna:jna-platform:5.17.0")

    // The phone's colour engine (schemes from a seed or the cover) and the blur behind its glass.
    implementation("com.materialkolor:material-kolor:4.0.0")
    implementation("dev.chrisbanes.haze:haze:1.7.1")

    implementation("io.coil-kt.coil3:coil-compose:3.0.4")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.0.4")

    // FFmpeg (through JavaCV) plays YouTube's Opus stream and any format a source gives,
    // with this system's natives only. JavaCV's other libraries (OpenCV and the rest) aren't needed.
    implementation("org.bytedeco:javacv:1.5.12") {
        listOf("opencv", "openblas", "flycapture", "libdc1394", "libfreenect", "libfreenect2", "librealsense", "librealsense2",
            "videoinput", "artoolkitplus", "flandmark", "leptonica", "tesseract").forEach { exclude(group = "org.bytedeco", module = it) }
    }
    implementation("org.bytedeco:ffmpeg:7.1.1-1.5.12")
    implementation("org.bytedeco:ffmpeg:7.1.1-1.5.12:$bytedecoPlatform")
    implementation("org.bytedeco:javacpp:1.5.12:$bytedecoPlatform")


    testImplementation("junit:junit:4.13.2")
}

tasks.test {
    // The live check runs only when asked: -Daero.live=true
    systemProperty("aero.live", System.getProperty("aero.live") ?: "false")
    // A key in memory, never this computer's keyring (see SecretVault).
    systemProperty("aero.vault", "memory")
    // miniaudio's silent backend: the tests never open this computer's sound card.
    systemProperty("aero.audio", "null")
    // What's learned from listens stays in memory: the tests never change this computer's taste model.
    systemProperty("aero.learn", "memory")
    System.getProperty("aero.video")?.let { systemProperty("aero.video", it) }
    // Pictures of the window, drawn offscreen: -Daero.shots=/some/folder
    System.getProperty("aero.shots")?.let { systemProperty("aero.shots", it) }
    testLogging { showStandardStreams = true }
}

compose.desktop {
    application {
        mainClass = "com.aero.musicplayer.desktop.MainKt"
        // A native crash's report beside the app (the portable folder), as hs_err_pidâ€¦.log, rather
        // than wherever it happened to be started from; Java falls back to the temp folder if that can't be written.
        jvmArgs += listOf("-XX:ErrorFile=\$APPDIR/../hs_err_pid%p.log")
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            // Desktop package name. The ids below stay the same so upgrades keep settings.
            packageName = "Aero Music"
            // Installers need MAJOR.MINOR.BUILD with MAJOR above 0; the app's own version shows inside.
            packageVersion = appVersionName
            description = "A music player for YouTube Music"
            vendor = "Aero"
            modules("java.instrument", "java.management", "java.net.http", "java.scripting", "java.sql", "jdk.crypto.ec", "jdk.dynalink", "jdk.httpserver", "jdk.jfr", "jdk.unsupported")
            windows {
                iconFile.set(project.file("packaging/icons/AppIcon.ico"))
                menu = true
                menuGroup = "Aero"
                shortcut = true
                upgradeUuid = "6c1f6c2e-5a3b-4d34-9a51-0e9c1d8f2a71"
            }
        }
    }
}


