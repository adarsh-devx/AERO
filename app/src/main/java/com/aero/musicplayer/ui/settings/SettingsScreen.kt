package com.aero.musicplayer.ui.settings

import com.aero.musicplayer.ui.theme.AppShapes

import android.content.Context
import com.aero.musicplayer.ui.components.launchSafely
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.aero.musicplayer.data.settings.bitPerfectMode
import androidx.compose.material3.FilterChip
import com.aero.musicplayer.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import com.aero.musicplayer.ui.theme.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil3.SingletonImageLoader
import com.aero.musicplayer.BuildConfig
import com.aero.musicplayer.data.LogExport
import com.aero.musicplayer.data.UpdateCheck
import com.aero.musicplayer.data.Updater
import com.aero.musicplayer.data.account.AccountStore
import com.aero.musicplayer.data.download.DownloadState
import com.aero.musicplayer.data.download.Downloads
import com.aero.musicplayer.data.download.downloadedPlayback
import com.aero.musicplayer.data.download.withDownloadedPlayback
import com.aero.musicplayer.data.history.History
import com.aero.musicplayer.data.library.LibraryStore
import com.aero.musicplayer.data.local.LocalMusic
import com.aero.musicplayer.data.releases.NewReleases
import com.aero.musicplayer.data.settings.AppSettings
import com.aero.musicplayer.data.settings.AudioQuality
import com.aero.musicplayer.data.settings.ControlStyle
import com.aero.musicplayer.data.settings.CoverChange
import com.aero.musicplayer.data.settings.LyricsAlign
import com.aero.musicplayer.data.settings.LyricsAnimation
import com.aero.musicplayer.data.settings.PageTransition
import com.aero.musicplayer.data.settings.PlayerBackground
import com.aero.musicplayer.data.settings.PlayerStyle
import com.aero.musicplayer.data.settings.Recommender
import com.aero.musicplayer.data.settings.ThemeMode
import com.aero.musicplayer.data.settings.VolumeLevel
import com.aero.musicplayer.data.sponsorblock.SponsorBlock
import com.aero.musicplayer.data.subsonic.Subsonic
import com.aero.musicplayer.playback.AudioCache
import com.aero.musicplayer.playback.BitPerfectUsb
import com.aero.musicplayer.ui.components.AppSwitch
import com.aero.musicplayer.ui.components.Artwork
import com.aero.musicplayer.ui.components.ChoiceSheet
import com.aero.musicplayer.ui.components.FloatingDialog
import com.aero.musicplayer.ui.components.GroupCard
import com.aero.musicplayer.ui.components.GroupLabel
import com.aero.musicplayer.ui.components.NavRow
import com.aero.musicplayer.ui.components.PageHeader
import com.aero.musicplayer.ui.components.PillSegmented
import com.aero.musicplayer.ui.components.RowDivider
import com.aero.musicplayer.ui.components.SettingRow
import com.aero.musicplayer.ui.components.SheetButton
import com.aero.musicplayer.ui.components.SheetTone
import com.aero.musicplayer.ui.components.ToggleRow
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.aero.musicplayer.ui.theme.AppIcons

/** One searchable row: what it's called and the words it can be found by. */
private class Entry(val title: String, val summary: String = "", val content: @Composable () -> Unit)

private class Section(val title: String, val entries: List<Entry>)

/** A setting placed on its page: the category it's on and the subsection under it. */
private class Placed(val entry: Entry, val category: SettingsCategory, val group: String)

/**
 * Settings as a short list of categories, each opening its own page of
 * subsections (see [SETTINGS_CATEGORIES]). Searching from the main page looks
 * through every setting and shows where each one lives.
 */
@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenReplay: () -> Unit,
    onOpenWrapped: () -> Unit = {},
    onSignIn: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    onOpenSpotify: () -> Unit = {},
    onOpenDevices: () -> Unit = {},
    /** A page to open on (its key, "account" for Account & integrations); the main list when null. */
    startPage: String? = null,
) {
    val motion by AppSettings.ui.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var openKey by rememberSaveable { mutableStateOf(startPage) }
    val signedIn by AccountStore.signedIn.collectAsState()
    val account by AccountStore.account.collectAsState()
    val updatePending = com.aero.musicplayer.ui.components.updatePending()
    val sections = settingsSections(onOpenEqualizer, onOpenReplay, onOpenWrapped, onSignIn, onOpenDownloads, onOpenSpotify, onOpenDevices)
    val placed = remember(sections) { place(sections) }
    var sourcesOpen by rememberSaveable { mutableStateOf(false) }
    if (sourcesOpen) AudioAddonsSheet { sourcesOpen = false }
    val open = SETTINGS_CATEGORIES.firstOrNull { it.key == openKey }
    androidx.activity.compose.BackHandler(enabled = open != null) { openKey = null }
    val q = query.trim()
    val languageContext = LocalContext.current
    // Kept out here, so coming back from a page finds the main list where it was left.
    val mainList = androidx.compose.foundation.lazy.rememberLazyListState()
    // Which folded subsections have been opened with "See more".
    var unfolded by rememberSaveable { mutableStateOf(emptySet<String>()) }

    androidx.compose.animation.AnimatedContent(
        open,
        modifier = Modifier.fillMaxSize(),
        contentKey = { it?.key ?: "settings-root" },
        transitionSpec = {
            val forward = targetState != null
            val enter = if (motion.reduceAnimation) androidx.compose.animation.EnterTransition.None else
                androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) +
                        androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(260)) { if (forward) it / 8 else -it / 8 }
            val exit = if (motion.reduceAnimation) androidx.compose.animation.ExitTransition.None else
                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160))
            (enter togetherWith exit).using(null)
        },
        label = "settingsPage",
    ) { page ->
        LazyColumn(
            state = if (page == null) mainList else androidx.compose.foundation.lazy.rememberLazyListState(),
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            if (page != null) {
                item { PageHeader(com.aero.musicplayer.ui.theme.tr(page.title), onBack = { openKey = null }) }
                placed.filter { it.category == page && it.entry.title !in MAIN_PAGE_ONLY }.groupBy { it.group }.forEach { (group, rows) ->
                    item(key = "label:$group") {
                        when {
                            group in UNLABELLED_GROUPS -> androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
                            // The side-by-side group wears its label in the middle, over the pair.
                            group in SIDE_BY_SIDE_GROUPS -> Text(
                                com.aero.musicplayer.ui.theme.tr(group).uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 10.dp),
                            )
                            else -> GroupLabel(group)
                        }
                    }
                    item(key = "card:$group") {
                        val shown = FOLDED_GROUPS[group]?.takeIf { group !in unfolded && it < rows.size }
                        if (group in SIDE_BY_SIDE_GROUPS) {
                            // No card behind this group: the pair sits on the page itself, together in the middle,
                            // in the layout's order on every screen — the first name sits on the left.
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(48.dp, Alignment.CenterHorizontally),
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                ) {
                                    rows.forEach { row -> row.entry.content() }
                                }
                            }
                        } else {
                            GroupCard(if (motion.reduceAnimation) Modifier else Modifier.animateContentSize(spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow))) {
                                rows.take(shown ?: rows.size).forEachIndexed { i, row ->
                                    if (i > 0) RowDivider()
                                    row.entry.content()
                                }
                                if (FOLDED_GROUPS[group]?.let { it < rows.size } == true) {
                                    RowDivider()
                                    SeeMoreRow(open = shown == null, hidden = rows.size - (FOLDED_GROUPS[group] ?: 0)) {
                                        unfolded = if (group in unfolded) unfolded - group else unfolded + group
                                    }
                                }
                            }
                        }
                    }
                    GROUP_NOTES[group]?.let { note ->
                        item(key = "note:$group") {
                            Text(
                                note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 10.dp),
                            )
                        }
                    }
                }
            } else {
                item { PageHeader(com.aero.musicplayer.ui.theme.tr("Settings"), onBack = onBack) }
                item {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text(com.aero.musicplayer.ui.theme.tr("Search settings")) },
                        leadingIcon = { Icon(ImageVector.vectorResource(AppIcons.Search), null) },
                        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(ImageVector.vectorResource(AppIcons.Close), "Clear") } },
                        shape = AppShapes.large,
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                if (q.isNotEmpty()) {
                    val hits = placed.filter {
                        // In English and in the app's language, so a search in either finds it.
                        listOf(it.entry.title, it.entry.summary, it.group, it.category.title)
                            .any { text -> text.contains(q, true) || com.aero.musicplayer.i18n.Tr.t(text).contains(q, true) }
                    }
                    if (hits.isEmpty()) {
                        item { Text(com.aero.musicplayer.i18n.Tr.f("No settings match \"{0}\".", q), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp)) }
                    }
                    hits.groupBy { "${it.category.title} · ${it.group}" }.forEach { (where, rows) ->
                        item(key = "hit:$where") { GroupLabel(where) }
                        item(key = "hitcard:$where") {
                            GroupCard {
                                rows.forEachIndexed { i, row ->
                                    if (i > 0) RowDivider()
                                    row.entry.content()
                                }
                            }
                        }
                    }
                } else {
                    SETTINGS_HOME.forEach { (label, keys) ->
                        val cats = keys.mapNotNull { k -> SETTINGS_CATEGORIES.firstOrNull { it.key == k } }
                        item(key = "home:$label") { GroupLabel(label) }
                        item(key = "homecard:$label") {
                            GroupCard {
                                cats.forEachIndexed { i, c ->
                                    if (i > 0) RowDivider()
                                    // Audio sources sits on the main page, just above the sound settings.
                                    if (c.key == "audio") {
                                        NavRow(
                                            "Audio sources",
                                            { sourcesOpen = true },
                                            summary = audioSourcesSummary(),
                                            leading = { SettingsIconBadge(ImageVector.vectorResource(AppIcons.Extension), "sources") },
                                            titleMaxLines = 2,
                                            summaryMaxLines = 2,
                                        )
                                        RowDivider()
                                    }
                                    val summary = if (c.key == "account") {
                                        if (signedIn) account?.name ?: "Signed in to YouTube Music" else "Not signed in"
                                    } else {
                                        c.summary
                                    }
                                    // The account row wears the signed-in Google photo in place of the icon.
                                    val avatar = account?.thumbnailUrl?.takeIf { c.key == "account" && signedIn }
                                    NavRow(
                                        c.title,
                                        { openKey = c.key },
                                        summary = summary,
                                        dot = c.key == "about" && updatePending,
                                        badge = if (c.key == "about") BuildConfig.VERSION_NAME else null,
                                        leading = {
                                            if (avatar != null) {
                                                Artwork(avatar, Modifier.size(34.dp), CircleShape)
                                            } else {
                                                SettingsIconBadge(ImageVector.vectorResource(c.iconRes), c.key)
                                            }
                                        },
                                        titleMaxLines = 2,
                                        summaryMaxLines = 2,
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Text(
                        com.aero.musicplayer.i18n.Tr.f("Aero {0} • MIT License • Lyrics from LRCLIB", BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                    )
                }
            }
        }
    }
}

/** What the Audio sources row says: how many lossless sources are on, or that there are none yet. */
@Composable
private fun audioSourcesSummary(): String {
    val addons by com.aero.musicplayer.data.addons.AddonStore.addons.collectAsState()
    val on = addons.count { it.enabled && !it.ownerOff }
    return when {
        addons.isEmpty() -> com.aero.musicplayer.i18n.Tr.t("Add lossless sources and choose their order")
        on == 1 -> com.aero.musicplayer.i18n.Tr.t("1 lossless source on · choose the order")
        else -> com.aero.musicplayer.i18n.Tr.f("{0} lossless sources on · choose the order", on)
    }
}

/** One developer on the About page: the photo, the name under it, and a GitHub badge on the photo's corner — the badge alone is the button, and it opens the profile. */
@Composable
private fun DeveloperCard(name: String, avatarUrl: String, profileUrl: String) {
    val context = LocalContext.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        Box {
            Artwork(avatarUrl, Modifier.size(64.dp), CircleShape)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                    .clickable { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, profileUrl.toUri())) } },
            ) {
                Icon(githubLogo, "GitHub", Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurface)
            }
        }
        Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
    }
}

private val githubLogo: ImageVector by lazy {
    ImageVector.Builder(name = "GitHub", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .apply {
            addPath(
                pathData = androidx.compose.ui.graphics.vector.PathParser().parsePathString(GITHUB_PATH).toNodes(),
                fill = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.White),
            )
        }
        .build()
}

private const val GITHUB_PATH =
    "M12 .297c-6.63 0-12 5.373-12 12 0 5.303 3.438 9.8 8.205 11.385.6.113.82-.258.82-.577 0-.285-.01-1.04-.015-2.04-3.338.724-4.042-1.61-4.042-1.61C4.422 18.07 3.633 17.7 3.633 17.7c-1.087-.744.084-.729.084-.729 1.205.084 1.838 1.236 1.838 1.236 1.07 1.835 2.809 1.305 3.495.998.108-.776.417-1.305.76-1.605-2.665-.3-5.466-1.332-5.466-5.93 0-1.31.465-2.38 1.235-3.22-.135-.303-.54-1.523.105-3.176 0 0 1.005-.322 3.3 1.23.96-.267 1.98-.399 3-.405 1.02.006 2.04.138 3 .405 2.28-1.552 3.285-1.23 3.285-1.23.645 1.653.24 2.873.12 3.176.765.84 1.23 1.91 1.23 3.22 0 4.61-2.805 5.625-5.475 5.92.42.36.81 1.096.81 2.22 0 1.606-.015 2.896-.015 3.286 0 .315.21.69.825.57C20.565 22.092 24 17.592 24 12.297c0-6.627-5.373-12-12-12"

/** The last row of a folded subsection: "See more" with how many are tucked away, or "See less". */
@Composable
private fun SeeMoreRow(open: Boolean, hidden: Int, onClick: () -> Unit) {
    val turn by animateFloatAsState(if (open) 180f else 0f, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow), label = "seeMore")
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 72.dp, end = 24.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (open) "See less" else com.aero.musicplayer.i18n.Tr.f("See {0} more", hidden),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Icon(ImageVector.vectorResource(AppIcons.ExpandMore), null, Modifier.graphicsLayer { rotationZ = turn }, tint = MaterialTheme.colorScheme.primary)
    }
}

/**
 * Puts every setting on its category page, in the order [SETTINGS_CATEGORIES]
 * lists them; one it doesn't name goes under "More" on its old section's page.
 */
private fun place(sections: List<Section>): List<Placed> {
    val byTitle = sections.flatMap { s -> s.entries.map { it to s.title } }.associateBy { it.first.title }
    val used = mutableSetOf<String>()
    val out = mutableListOf<Placed>()
    // Every named setting first, so a page's "More" only gets what no page claims.
    SETTINGS_CATEGORIES.forEach { c ->
        c.groups.forEach { (group, titles) ->
            titles.forEach { t -> byTitle[t]?.let { (e, _) -> out += Placed(e, c, group); used += t } }
        }
    }
    SETTINGS_CATEGORIES.forEach { c ->
        byTitle.values.filter { (e, section) -> e.title !in used && SECTION_HOME[section] == c.key }
            .forEach { (e, _) -> out += Placed(e, c, "More"); used += e.title }
    }
    // Anything left (a section with no page) still shows, on About.
    val about = SETTINGS_CATEGORIES.last()
    byTitle.values.filter { (e, _) -> e.title !in used }.forEach { (e, _) -> out += Placed(e, about, "More") }
    return out
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun settingsSections(
    onOpenEqualizer: () -> Unit,
    onOpenReplay: () -> Unit,
    onOpenWrapped: () -> Unit,
    onSignIn: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSpotify: () -> Unit,
    onOpenDevices: () -> Unit,
): List<Section> {
    // Read so a configuration pushed from the dashboard redraws the links below.
    com.aero.musicplayer.data.config.RemoteConfig.state.collectAsState().value
    val links = com.aero.musicplayer.data.config.RemoteConfig.current
    val signedIn by AccountStore.signedIn.collectAsState()
    val account by AccountStore.account.collectAsState()
    val accounts by AccountStore.accounts.collectAsState()
    val done by Downloads.done.collectAsState(Downloads.doneNow())
    var downloadQualityDialog by remember { mutableStateOf(false) }
    var lyricsSourcesDialog by remember { mutableStateOf(false) }
    var bitPerfectSheet by remember { mutableStateOf(false) }
    var serverDialog by remember { mutableStateOf(false) }
    var sponsorBlockDialog by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<UpdateCheck.Release?>(null) }
    var checkingUpdates by remember { mutableStateOf(false) }
    val pendingUpdate by UpdateCheck.pending.collectAsState()
    var updateBytes by remember { mutableStateOf(0L) }
    var playerStyleDialog by remember { mutableStateOf(false) }
    var fontDialog by remember { mutableStateOf(false) }
    var languageDialog by remember { mutableStateOf(false) }
    var recommenderDialog by remember { mutableStateOf(false) }
    var historyTargetDialog by remember { mutableStateOf(false) }
    var followedDialog by remember { mutableStateOf(false) }
    var hiddenDialog by remember { mutableStateOf(false) }
    val hidden by LibraryStore.hidden.collectAsState()
    val followedArtists by NewReleases.followed.collectAsState()
    val musicServer by Subsonic.server.collectAsState()
    var lyricsAnimationDialog by remember { mutableStateOf(false) }
    val lyricsSettings by AppSettings.lyrics.collectAsState()
    var confirmSignOut by remember { mutableStateOf(false) }
    var listenAsOpen by remember { mutableStateOf(false) }
    if (listenAsOpen) ListenAsSheet(
        onDismiss = { listenAsOpen = false },
        onAddAccount = { listenAsOpen = false; onSignIn() },
        onSignOutActive = { confirmSignOut = true },
    )
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(update) { updateBytes = withContext(Dispatchers.IO) { Updater.cachedBytes(context) } }
    val theme by AppSettings.theme.collectAsState()
    val pb by AppSettings.playback.collectAsState()
    val ui by AppSettings.ui.collectAsState()
    val lib by AppSettings.library.collectAsState()
    // What other settings decide, for the rows they make do nothing: those are shown greyed out,
    // with what turns them on, and keep what they're set to for when it does.
    val poster = ui.pageLayout == com.aero.musicplayer.data.settings.PageLayout.POSTER
    val reduced = ui.reduceAnimation
    val appleStyle = false
    val amoledPlayer = false
    // The tabs are in a rail down the side in this window (AppRoot picks it the same way), not the dock.
    val railShown = with(androidx.compose.ui.platform.LocalDensity.current) {
        val window = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
        com.aero.musicplayer.ui.appLayout(window.width.toDp().value.toInt(), window.height.toDp().value.toInt(), hasSong = false, wideLayout = ui.wideLayout).nav == com.aero.musicplayer.ui.NavChrome.RAIL
    }
    val metered = remember { AppSettings.onMeteredNetwork() }
    val savingData by com.aero.musicplayer.data.DataPolicy.now.collectAsState()
    val spotifyConnected by com.aero.musicplayer.ui.spotify.SpotifyConnection.connected.collectAsState()
    val spotifyProblem by com.aero.musicplayer.ui.spotify.SpotifyConnection.problem.collectAsState()
    val spotifySync by com.aero.musicplayer.data.spotify.SpotifySync.status.collectAsState()
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { com.aero.musicplayer.ui.spotify.SpotifyConnection.refresh() } }
    var qualityDialog by remember { mutableStateOf<Boolean?>(null) } // true = Wi-Fi, false = mobile
    var audioAddons by remember { mutableStateOf(false) }
    if (audioAddons) AudioAddonsSheet { audioAddons = false }
    var folderDialog by remember { mutableStateOf(false) }
    // Outside the sheet: the sheet closes as the picker opens, and the picker's answer still lands.
    val pickMusicFolder = com.aero.musicplayer.ui.library.rememberMusicFolderPicker()
    var cacheBytes by remember { mutableLongStateOf(0L) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { cacheBytes = withContext(Dispatchers.IO) { AudioCache.usedBytes(context) } }
    var playlistCacheBytes by remember { mutableLongStateOf(0L) }
    LaunchedEffect(lib.cachePlaylists) {
        playlistCacheBytes = if (lib.cachePlaylists) withContext(Dispatchers.IO) { com.aero.musicplayer.data.library.LibraryCache.playlistBytes() } else 0L
    }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            message = runCatching {
                withContext(Dispatchers.IO) {
                    val doc = buildJsonObject {
                        put("app", "Aero")
                        put("version", 1)
                        put("settings", AppSettings.exportJson())
                        put("history", History.exportJson())
                        put("library", LibraryStore.exportJson())
                    }
                    context.contentResolver.openOutputStream(uri)?.use { it.write(doc.toString().toByteArray()) }
                }
                "Exported settings, history, likes and playlists."
            }.getOrElse { com.aero.musicplayer.i18n.Tr.f("Export failed: {0}", it.message) }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            message = runCatching {
                val doc = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { AppSettings.json.parseToJsonElement(it.readBytes().decodeToString()) }
                } as? JsonObject ?: error("not a Aero export")
                doc["settings"]?.let(AppSettings::importJson)
                doc["history"]?.let(History::importJson)
                doc["library"]?.let(LibraryStore::importJson)
                "Imported settings, history, likes and playlists."
            }.getOrElse { com.aero.musicplayer.i18n.Tr.f("Import failed: {0}", it.message) }
        }
    }

    var videoQualityDialog by remember { mutableStateOf<Boolean?>(null) } // true = Wi-Fi, false = mobile
    videoQualityDialog?.let { wifi ->
        ChoiceSheet(
            title = if (wifi) "Video quality on Wi-Fi" else "Video quality on mobile data",
            options = com.aero.musicplayer.data.innertube.VideoQuality.CHOICES,
            selected = if (wifi) pb.wifiVideoQuality else pb.mobileVideoQuality,
            label = { if (it == com.aero.musicplayer.data.innertube.VideoQuality.AUTO) "Auto · follows the connection" else com.aero.musicplayer.data.innertube.VideoQuality.label(it) },
            onSelect = { q -> AppSettings.updatePlayback { com.aero.musicplayer.data.innertube.VideoQuality.withChoice(it, metered = !wifi, rung = q) } },
            onDismiss = { videoQualityDialog = null },
        )
    }
    qualityDialog?.let { wifi ->
        ChoiceSheet(
            title = if (wifi) "Quality on Wi-Fi" else "Quality on mobile data",
            options = AudioQuality.entries,
            selected = if (wifi) pb.wifiQuality else pb.mobileQuality,
            label = { "${it.label} · ${it.summary}" },
            onSelect = { q -> AppSettings.updatePlayback { if (wifi) it.copy(wifiQuality = q) else it.copy(mobileQuality = q) } },
            onDismiss = { qualityDialog = null },
        )
    }
    if (lyricsSourcesDialog) LyricsSourcesDialog(onDismiss = { lyricsSourcesDialog = false })
    if (serverDialog) ServerDialog(onDismiss = { serverDialog = false })
    if (sponsorBlockDialog) SponsorBlockDialog(onDismiss = { sponsorBlockDialog = false })
    update?.let { UpdateDialog(it, onDismiss = { update = null }) }
    if (followedDialog) FollowedArtistsDialog(onDismiss = { followedDialog = false })
    if (hiddenDialog) HiddenDialog(onDismiss = { hiddenDialog = false })
    if (fontDialog) com.aero.musicplayer.ui.theme.FontSettingsSheet { fontDialog = false }
    if (playerStyleDialog) {
        ChoiceSheet(
            title = "Player layout",
            options = PlayerStyle.entries,
            selected = ui.playerStyle,
            label = { "${it.label} · ${it.summary}" },
            onSelect = { v -> AppSettings.updateUi { it.copy(playerStyle = v) } },
            onDismiss = { playerStyleDialog = false },
        )
    }
    if (languageDialog) {
        ChoiceSheet(
            title = com.aero.musicplayer.ui.theme.tr("App language"),
            options = com.aero.musicplayer.ui.theme.AppLanguage.entries,
            selected = com.aero.musicplayer.ui.theme.AppLanguages.selected(context),
            label = { it.label },
            onSelect = { language -> languageDialog = false; com.aero.musicplayer.ui.theme.AppLanguages.select(context, language) },
            onDismiss = { languageDialog = false },
        )
    }
    if (historyTargetDialog) {
        ChoiceSheet(
            title = "Sync listening history",
            options = com.aero.musicplayer.data.history.ListeningHistoryTarget.entries,
            selected = pb.listeningHistoryTarget,
            label = { "${it.label} · ${it.summary}" },
            onSelect = { target -> AppSettings.updatePlayback { it.copy(listeningHistoryTarget = target) } },
            onDismiss = { historyTargetDialog = false },
        )
    }
    if (recommenderDialog) {
        ChoiceSheet(
            title = "Recommendations",
            options = Recommender.entries,
            selected = pb.recommender,
            label = { "${it.label} · ${it.summary}" },
            onSelect = { r ->
                com.aero.musicplayer.data.MusicRepository.refreshHomeRecommendations()
                com.aero.musicplayer.ui.ScreenCache.invalidate(com.aero.musicplayer.ui.home.homeCacheKey(r))
                AppSettings.updatePlayback { it.copy(recommender = r) }
            },
            onDismiss = { recommenderDialog = false },
        )
    }
    if (lyricsAnimationDialog) {
        ChoiceSheet(
            title = "Lyrics animation",
            options = LyricsAnimation.entries,
            selected = ui.lyricsAnimation,
            label = { "${it.label} · ${it.summary}" },
            onSelect = { a -> AppSettings.updateUi { it.copy(lyricsAnimation = a) } },
            onDismiss = { lyricsAnimationDialog = false },
        )
    }
    if (downloadQualityDialog) {
        ChoiceSheet(
            title = "Download quality",
            options = AudioQuality.entries,
            selected = lib.downloadQuality,
            label = { "${it.label} · ${if (it == AudioQuality.MAX) "Lossless from add-ons when available; YouTube fallback" else it.summary}" },
            onSelect = { q -> AppSettings.updateLibrary { it.copy(downloadQuality = q) } },
            onDismiss = { downloadQualityDialog = false },
        )
    }
    if (confirmSignOut) {
        FloatingDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("Your likes and playlists on this device stay. YouTube Music stops seeing what you play here.") },
            confirmButton = {
                SheetButton("Sign out", tone = SheetTone.Danger, onClick = {
                    confirmSignOut = false
                    AccountStore.signOut()
                    // Every cookie goes, so Spotify's sign-in is put back afterwards.
                    com.aero.musicplayer.ui.spotify.SpotifyConnection.keepingSpotify { android.webkit.CookieManager.getInstance().removeAllCookies(it) }
                })
            },
            dismissButton = { SheetButton("Cancel", onClick = { confirmSignOut = false }, closes = true) },
        )
    }
    if (folderDialog) {
        var folders by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
        LaunchedEffect(Unit) { folders = runCatching { LocalMusic.folders(context) }.getOrDefault(emptyList()) }
        // Besides the phone's audio folders: the folder picked through Android's picker (read on
        // its own, without access to every audio file), and a row to pick one.
        // Never one of MediaStore's folders: those don't start with "//".
        val pickedRow = "//picked"
        val pickRow = "//pick"
        ChoiceSheet(
            title = "Local music folder",
            options = listOf<String?>(null) + folders.map { it.first } + listOfNotNull(lib.localTree?.let { pickedRow }) + pickRow,
            selected = if (lib.localTree != null) pickedRow else lib.localFolder,
            label = { f ->
                when (f) {
                    null -> "All audio folders · Every song on the phone"
                    pickRow -> "Choose a folder… · Aero reads only that folder and its subfolders"
                    pickedRow -> com.aero.musicplayer.i18n.Tr.f("{0} · The folder you picked", lib.localTreeName ?: com.aero.musicplayer.i18n.Tr.t("Picked folder"))
                    else -> {
                        val n = folders.firstOrNull { it.first == f }?.second ?: 0
                        "$f · $n ${if (n == 1) "song" else "songs"}"
                    }
                }
            },
            onSelect = { f ->
                when (f) {
                    pickRow -> pickMusicFolder()
                    pickedRow -> Unit
                    else -> {
                        // One of the phone's own folders: the picked folder steps aside.
                        if (lib.localTree != null) com.aero.musicplayer.data.local.MusicFolder.forget(context)
                        AppSettings.updateLibrary { it.copy(localFolder = f) }
                    }
                }
            },
            onDismiss = { folderDialog = false },
        )
    }
    message?.let { m ->
        FloatingDialog(onDismissRequest = { message = null }, confirmButton = { SheetButton("OK", onClick = { message = null }, closes = true) }, text = { Text(m) })
    }

    return listOf(
        Section(
            "Account",
            listOfNotNull(
                Entry("YouTube Music account", "sign in login google profile switch add youtube") {
                    val active = accounts.firstOrNull { it.active }
                    if (signedIn && active != null) YouTubeMusicHero(active.name, active.email, active.thumbnailUrl, onSignIn)
                    else YouTubeMusicHero(null, null, null, onSignIn)
                },
                if (signedIn) {
                    Entry("Listen as", "listen as brand channel profile personal switch identity library") {
                        val listeningAs by AccountStore.listeningAs.collectAsState()
                        val own = accounts.firstOrNull { it.active }?.name.orEmpty()
                        val who = listeningAs ?: own.ifBlank { com.aero.musicplayer.i18n.Tr.t("Your own profile") }
                        // The accounts signed in here live in this page now, with their profiles.
                        val summary = if (accounts.size > 1) com.aero.musicplayer.i18n.Tr.f("{0} · {1} accounts", who, accounts.size) else who
                        NavRow("Listen as", { listenAsOpen = true }, summary = summary, icon = ImageVector.vectorResource(AppIcons.AccountCircle))
                    }
                } else null,
                if (signedIn) {
                    Entry("Add another account", "add switch google account multiple") {
                        NavRow("Add another account", onSignIn, summary = "Switch between YouTube Music accounts", icon = ImageVector.vectorResource(AppIcons.PersonAdd))
                    }
                } else null,
                Entry("Spotify account", "spotify connect sign in login account playlists library sync disconnect canvas video loop likes mixes") {
                    ServiceRow(
                        ServiceKind.Spotify, "Spotify",
                        connectedAs = if (spotifyConnected) "Connected" else null,
                        detail = when {
                            !spotifyConnected -> spotifyProblem?.let { com.aero.musicplayer.i18n.Tr.f("{0}. Sign in again", it) } ?: com.aero.musicplayer.i18n.Tr.t("Your playlists in Library, each song's Canvas, and mixes made for you")
                            spotifySync.running && spotifySync.error != null -> "Connection interrupted. Retrying…"
                            spotifySync.running && spotifySync.current != null -> com.aero.musicplayer.i18n.Tr.f("Bringing over {0} ({1} of {2})", spotifySync.current, spotifySync.index, spotifySync.count)
                            spotifySync.running -> "Reading your Spotify library…"
                            spotifySync.error != null -> com.aero.musicplayer.i18n.Tr.f("{0}. Tap Sync now to try again", spotifySync.error)
                            else -> "Playlists in Library. Playback uses YouTube Music"
                        },
                        onClick = {
                            if (spotifyConnected) { if (!spotifySync.running) com.aero.musicplayer.ui.spotify.SpotifyConnection.checkPlaylists(withMixes = true) }
                            else context.startActivity(android.content.Intent(context, com.aero.musicplayer.ui.spotify.SpotifyConnectActivity::class.java))
                        },
                        actions = listOf(
                            ServiceAction(if (spotifySync.running) "Syncing…" else "Sync now") { if (!spotifySync.running) com.aero.musicplayer.ui.spotify.SpotifyConnection.checkPlaylists(withMixes = true) },
                            ServiceAction("Disconnect", danger = true) { com.aero.musicplayer.ui.spotify.SpotifyConnection.disconnect() },
                        ),
                        chevron = false,
                    )
                },
                Entry("Link a device", "tv television web browser computer cast speaker chromecast watch wear qr pairing sign in with your phone platforms") {
                    NavRow("Link a device", onOpenDevices, summary = "Cast to Chromecast, speakers and smart TVs", leading = { ServiceMark(ServiceKind.Devices) })
                },
                Entry("Open YouTube Music links", "open links shared share music.youtube.com youtube music default app supported links verified browser handle") {
                    // Only the listener can turn this on, in Android's own page; the row says where it stands
                    // and reads it again on the way back from that page.
                    var linksOn by remember { mutableStateOf(com.aero.musicplayer.ui.LinkHandling.enabled(context)) }
                    LifecycleResumeEffect(Unit) {
                        linksOn = com.aero.musicplayer.ui.LinkHandling.enabled(context)
                        onPauseOrDispose { }
                    }
                    val open = { com.aero.musicplayer.ui.LinkHandling.openSettings(context) }
                    val icon = ImageVector.vectorResource(AppIcons.Link)
                    when (val on = linksOn) {
                        null -> NavRow("Open YouTube Music links", open, summary = "Android asks which app opens a link. Choose Aero, then Always", icon = icon)
                        else -> ToggleRow(
                            "Open YouTube Music links", on, { _ -> open() },
                            summary = if (on) "YouTube Music links open in Aero" else "Turn on Open supported links, then add music.youtube.com",
                            icon = icon,
                        )
                    }
                },
                if (signedIn) {
                    Entry("Sign out", "logout account") {
                        CentredAction(if (accounts.size > 1) "Sign out of this account" else "Sign out", danger = true) { confirmSignOut = true }
                    }
                } else null,
            ),
        ),
        Section(
            "Audio quality",
            listOfNotNull(
                // The two look alike; the one for the network in use now says so.
                Entry("On Wi-Fi", "stream quality bitrate") {
                    NavRow("On Wi-Fi", { qualityDialog = true }, summary = if (!metered) "In use now" else null, icon = ImageVector.vectorResource(AppIcons.Wifi), value = pb.wifiQuality.label)
                },
                Entry("On mobile data", "stream quality bitrate cellular") {
                    NavRow("On mobile data", { qualityDialog = false }, summary = if (metered) "In use now" else null, icon = ImageVector.vectorResource(AppIcons.NetworkCell), value = pb.mobileQuality.label)
                },
                Entry("Lossless streaming", "flac lossless addons") {
                    ToggleRow("Lossless at other quality levels", pb.losslessStreaming, { v -> AppSettings.updatePlayback { it.copy(losslessStreaming = v) } }, summary = "Checks your add-ons at other quality levels too", icon = ImageVector.vectorResource(AppIcons.HighQuality))
                },
                // On the main Settings page; here only so searching finds it.
                Entry("Audio sources", "audio add-ons addons source URL manifest order priority lossless flac high res") {
                    NavRow("Audio sources", { audioAddons = true }, summary = audioSourcesSummary(), icon = ImageVector.vectorResource(AppIcons.Extension))
                },
                Entry("Bit-perfect output", "dac exclusive mode usb audio player pro hiby passthrough hi-fi audiophile mixer bypass sample rate switching direct driver aaudio built-in") {
                    val usb by BitPerfectUsb.status.collectAsState()
                    val direct by com.aero.musicplayer.playback.nativeout.UsbDirect.status.collectAsState()
                    val mode = pb.bitPerfectMode
                    NavRow(
                        "Bit-perfect output",
                        { bitPerfectSheet = true },
                        summary = when (val s = usb) {
                            is BitPerfectUsb.Status.Active -> com.aero.musicplayer.i18n.Tr.f("{0}: {1} at {2} kHz, bit for bit", s.device, s.format.ifEmpty { "${s.bits}-bit" }, s.sampleRate / 1000.0)
                            is BitPerfectUsb.Status.NoMatch -> com.aero.musicplayer.i18n.Tr.f("The DAC has no bit-perfect mode for {0} kHz, so this song goes through Android's mixer", s.sampleRate / 1000.0)
                            else -> when (val d = direct) {
                                is com.aero.musicplayer.playback.nativeout.UsbDirect.Status.NeedsPermission -> com.aero.musicplayer.i18n.Tr.f("Tap to allow {0}", d.device)
                                is com.aero.musicplayer.playback.nativeout.UsbDirect.Status.Failed -> "${d.device}: ${d.why}"
                                com.aero.musicplayer.playback.nativeout.UsbDirect.Status.NoDac -> "Plug in a USB DAC and the music moves to it"
                                else -> mode.summary
                            }
                        },
                        icon = ImageVector.vectorResource(AppIcons.Usb),
                        value = mode.label,
                    )
                    if (bitPerfectSheet) BitPerfectSheet(mode, onDismiss = { bitPerfectSheet = false })
                },
                Entry("System audio effects", "dolby atmos soundalive equalizer device effects") {
                    ToggleRow("System audio effects", pb.systemEffects, { v -> AppSettings.updatePlayback { it.copy(systemEffects = v) } }, summary = "Lets your phone's sound effects process playback", icon = ImageVector.vectorResource(AppIcons.SurroundSound))
                },
                Entry("Background playback", "battery optimization doze killed stops samsung") {
                    val ignoring = remember { context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true }
                    NavRow(
                        "Background playback",
                        { runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } },
                        summary = if (ignoring) "Unrestricted: music keeps playing with the screen off" else "Restricted: if playback stops in the background, set Aero to Unrestricted",
                        icon = ImageVector.vectorResource(AppIcons.BatteryChargingFull),
                    )
                },
                Entry("Prefer USB DAC", "external dac usb audio") {
                    ToggleRow("Prefer USB DAC", pb.preferUsbDac, { v -> AppSettings.updatePlayback { it.copy(preferUsbDac = v) } }, summary = "Send audio to a USB DAC whenever one is plugged in", icon = ImageVector.vectorResource(AppIcons.Usb), beta = true)
                },
            ),
        ),
        Section(
            "Playback",
            listOfNotNull(
                Entry("Loudness normalization", "volume level") {
                    ToggleRow("Loudness normalization", pb.loudnessNormalization, { v -> AppSettings.updatePlayback { it.copy(loudnessNormalization = v) } }, summary = "Keeps every song at one steady volume", icon = ImageVector.vectorResource(AppIcons.VolumeUp))
                },
                if (pb.loudnessNormalization) Entry("Volume level", "loud louder quiet normal volume level loudness target boost") {
                    SettingRow("Volume level", summary = pb.volumeLevel.summary, icon = ImageVector.vectorResource(AppIcons.VolumeUp), below = {
                        PillSegmented(VolumeLevel.entries, pb.volumeLevel, { it.label }, { v -> AppSettings.updatePlayback { it.copy(volumeLevel = v) } })
                    })
                } else null,
                Entry("Data saver", "data saver usage mobile data cellular metered hotspot megabytes buffer pause preload save internet") {
                    SettingRow(
                        "Data saver",
                        summary = pb.dataSaver.summary,
                        icon = ImageVector.vectorResource(AppIcons.NetworkCell),
                        trailing = if (savingData) {
                            { Text(com.aero.musicplayer.ui.theme.tr("In use now"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                        } else null,
                        below = {
                            PillSegmented(com.aero.musicplayer.data.settings.DataSaver.entries, pb.dataSaver, { it.label }, { v -> AppSettings.updatePlayback { it.copy(dataSaver = v) } })
                        },
                    )
                },
                Entry("Automix", "auto mix dj blend beat transition seamless") {
                    ToggleRow(
                        "Automix",
                        pb.automix,
                        { v -> AppSettings.updatePlayback { it.copy(automix = v) } },
                        summary = if (pb.automix) "Each song blends into the next where it suits them: across a fade-out, on the beat, trading the bass over"
                        else "Off: songs end and start as set below",
                        icon = ImageVector.vectorResource(AppIcons.AutoAwesome),
                        beta = true,
                    )
                },
                if (pb.automix) Entry("Automix length", "automix blend length seconds long short auto duration") {
                    SettingRow(
                        "Automix length",
                        summary = if (pb.automixSeconds == 0) "Auto: each blend lasts as long as suits the two songs"
                        else com.aero.musicplayer.i18n.Tr.f("Each blend lasts about {0} s, kept to whole bars", pb.automixSeconds),
                        icon = ImageVector.vectorResource(AppIcons.Timer),
                        below = {
                            PillSegmented(
                                com.aero.musicplayer.data.settings.AUTOMIX_LENGTHS, pb.automixSeconds,
                                { if (it == 0) "Auto" else com.aero.musicplayer.i18n.Tr.f("{0} s", it) },
                                { v -> AppSettings.updatePlayback { it.copy(automixSeconds = v) } },
                            )
                        },
                    )
                } else null,
                Entry("Crossfade", "fade blend transition overlap") {
                    SettingRow(
                        "Crossfade",
                        summary = when {
                            pb.crossfadeSeconds == 0 -> "Off: songs play back to back"
                            else -> com.aero.musicplayer.i18n.Tr.f("Blend each song into the next over {0} s", pb.crossfadeSeconds)
                        },
                        icon = ImageVector.vectorResource(AppIcons.Animation),
                        enabled = !pb.automix,
                        disabledReason = "Automix is choosing how long each blend lasts",
                        below = {
                            Slider(
                                value = pb.crossfadeSeconds.toFloat(),
                                onValueChange = { v -> AppSettings.updatePlayback { it.copy(crossfadeSeconds = v.toInt()) } },
                                valueRange = 0f..12f,
                                steps = 11,
                            )
                        },
                    )
                },
                if (pb.automix || pb.crossfadeSeconds > 0) Entry("Keep albums gapless", "gapless album live continuous mix crossfade automix order") {
                    ToggleRow(
                        "Keep albums gapless",
                        pb.gaplessAlbums,
                        { v -> AppSettings.updatePlayback { it.copy(gaplessAlbums = v) } },
                        summary = if (pb.gaplessAlbums) "An album played in its order runs on as recorded, never blended"
                        else "Off: songs from one album blend like any others",
                        icon = ImageVector.vectorResource(AppIcons.Album),
                    )
                } else null,
                Entry("Skip silence", "gaps") {
                    ToggleRow("Skip silence", pb.skipSilence, { v -> AppSettings.updatePlayback { it.copy(skipSilence = v) } }, summary = "Trim gaps longer than a second", icon = ImageVector.vectorResource(AppIcons.SpaceBar))
                },
                Entry("Clarity", "studio master clarity presence air bass clear enhance") {
                    ToggleRow("Clarity", pb.clarity, { v -> AppSettings.updatePlayback { it.copy(clarity = v) } }, summary = "Firmer bass and clearer sound at the same loudness", icon = ImageVector.vectorResource(AppIcons.AutoAwesome), beta = true)
                },
                Entry("Spatial audio", "stereo widen immersive") {
                    ToggleRow("Spatial audio", pb.spatialAudio, { v -> AppSettings.updatePlayback { it.copy(spatialAudio = v) } }, summary = "Widens stereo tracks for a more open sound", icon = ImageVector.vectorResource(AppIcons.SurroundSound), beta = true)
                },
                Entry("Equalizer", "eq bands tone balance bass treble") {
                    NavRow("Equalizer", onOpenEqualizer, summary = "Fifteen bands, tone and balance", icon = ImageVector.vectorResource(AppIcons.Equalizer))
                },
                Entry("Autoplay", "radio continue") {
                    ToggleRow("Autoplay", pb.autoplay, AppSettings::setAutoplay, summary = "Keep playing similar songs when the queue ends", icon = ImageVector.vectorResource(AppIcons.PlaylistPlay))
                },
                Entry("Recommendations", "recommendation engine spotify jiosaavn saavn youtube music radio suggestions similar songs") {
                    NavRow(
                        "Recommendations",
                        { recommenderDialog = true },
                        summary = "Whose picks autoplay and Home recommendations use",
                        icon = ImageVector.vectorResource(AppIcons.AutoAwesome),
                        value = pb.recommender.label,
                    )
                },
                Entry("Sync listening history", "youtube account privacy sync spotify history") {
                    NavRow("Sync listening history", { historyTargetDialog = true },
                        summary = "YouTube Music needs sign-in. Spotify doesn't accept outside plays",
                        icon = ImageVector.vectorResource(AppIcons.History), value = pb.listeningHistoryTarget.label)
                },
                Entry("Pause account sync", "private pause youtube spotify history recommendations") {
                    ToggleRow("Pause account sync", pb.pauseListeningHistory,
                        { v -> AppSettings.updatePlayback { it.copy(pauseListeningHistory = v) } },
                        summary = "Pauses sharing your listens with YouTube Music",
                        icon = ImageVector.vectorResource(AppIcons.History))
                },
                Entry("Listens from YouTube Music", "import sync history youtube music other apps outside recents") {
                    ToggleRow("Listens from YouTube Music", pb.importAccountHistory,
                        { v -> AppSettings.updatePlayback { it.copy(importAccountHistory = v) }; if (v) com.aero.musicplayer.data.history.AccountHistory.syncSoon(force = true) },
                        summary = "Shows plays from your account's other apps in your history",
                        icon = ImageVector.vectorResource(AppIcons.History))
                },
                Entry("Songs, not music videos", "audio only music video version omv atv song video switch") {
                    ToggleRow("Songs, not music videos", pb.songsOnly, { v -> AppSettings.updatePlayback { it.copy(songsOnly = v) } },
                        summary = "Plays one version of each song in radio and mixes",
                        icon = ImageVector.vectorResource(AppIcons.MusicNote))
                },
                Entry("Smart shuffle", "shuffle similar songs mix recommendations playlist album sparkle") {
                    ToggleRow("Smart shuffle", pb.smartShuffle, { v -> AppSettings.updatePlayback { it.copy(smartShuffle = v) } }, summary = "Mixes in a similar song after every four", icon = ImageVector.vectorResource(AppIcons.AutoAwesome))
                },
                Entry("Hidden songs and artists", "not interested don't play hide block artist unhide suggestions") {
                    val count = hidden.songs.size + hidden.artists.size
                    NavRow(
                        "Hidden songs and artists",
                        { hiddenDialog = true },
                        summary = if (count == 0) "Kept out of autoplay, radio and Home. Nothing hidden yet"
                        else listOfNotNull(
                            hidden.songs.size.takeIf { it > 0 }?.let { if (it == 1) "1 song" else com.aero.musicplayer.i18n.Tr.f("{0} songs", it) },
                            hidden.artists.size.takeIf { it > 0 }?.let { if (it == 1) "1 artist" else com.aero.musicplayer.i18n.Tr.f("{0} artists", it) },
                        ).joinToString(" and ") + " kept out of suggestions",
                        icon = ImageVector.vectorResource(AppIcons.VisibilityOff),
                    )
                },
                Entry("Resume when headphones connect", "bluetooth headset wired auto play resume connect car") {
                    ToggleRow("Resume when headphones connect", pb.resumeOnConnect, { v -> AppSettings.updatePlayback { it.copy(resumeOnConnect = v) } }, summary = "Resumes playing when headphones or Bluetooth connect", icon = com.aero.musicplayer.ui.player.PlayerIcons.Headphones)
                },
                Entry("Resume after other apps", "resume reels shorts instagram tiktok video interrupted focus auto play again") {
                    ToggleRow("Resume after other apps", pb.resumeAfterOtherApps, { v -> AppSettings.updatePlayback { it.copy(resumeAfterOtherApps = v) } }, summary = "Plays again when a video or another app stops using the sound", icon = ImageVector.vectorResource(AppIcons.PlayArrow))
                },
                Entry("Stop music on close from recents", "swipe away") {
                    ToggleRow("Stop music on close from recents", pb.stopOnTaskRemoved, { v -> AppSettings.updatePlayback { it.copy(stopOnTaskRemoved = v) } }, summary = "Stops playback when swiped away from recent apps", icon = ImageVector.vectorResource(AppIcons.MusicOff))
                },
            ),
        ),
        Section(
            "Appearance",
            listOfNotNull(
                Entry("Theme", "dark light system") {
                    SettingRow("Theme", icon = ImageVector.vectorResource(AppIcons.Palette), below = {
                        PillSegmented(ThemeMode.entries, theme.mode, { it.label }, { m -> AppSettings.updateTheme { it.copy(mode = m) } })
                    })
                },
                Entry("Hourly palette", "palette shuffle color colour icon rotate hour") {
                    val paletteIdx by com.aero.musicplayer.ui.theme.HourlyPaletteStore.activeIndex.collectAsState()
                    val currentPalette = com.aero.musicplayer.ui.theme.AERO_PALETTES[paletteIdx.coerceIn(com.aero.musicplayer.ui.theme.AERO_PALETTES.indices)]
                    ToggleRow(
                        "Hourly palette",
                        theme.hourlyPalette,
                        { v -> AppSettings.updateTheme { it.copy(hourlyPalette = v) } },
                        summary = if (theme.hourlyPalette) "Now: ${currentPalette.name} · shuffles every hour & syncs app icon" else "Off · uses normal theme colors",
                        icon = ImageVector.vectorResource(AppIcons.Palette),
                    )
                },
                if (theme.hourlyPalette) Entry("Shuffle palette now", "palette next shuffle color colour") {
                    NavRow(
                        "Shuffle palette now",
                        { com.aero.musicplayer.ui.theme.HourlyPaletteStore.shuffleNow() },
                        summary = "Switch to the next 60/30/10 palette right away",
                        icon = ImageVector.vectorResource(AppIcons.AutoAwesome),
                    )
                } else null,
                Entry("App language", "language locale hindi punjabi english भाषा ਭਾਸ਼ਾ") {
                    NavRow("App language", { languageDialog = true }, icon = ImageVector.vectorResource(AppIcons.Language),
                        value = com.aero.musicplayer.ui.theme.AppLanguages.selected(context).label)
                },
                Entry("Fonts & readability", "font typeface text weight bold thin ttf otf import custom") {
                    NavRow("Fonts & readability", { fontDialog = true }, summary = "Built-in fonts, text weight and your own font file", icon = ImageVector.vectorResource(AppIcons.TextFields), value = theme.font.label)
                },
                Entry("Player layout", "player style layout minimal halo screen") {
                    NavRow("Player layout", { playerStyleDialog = true }, summary = ui.playerStyle.summary, icon = ImageVector.vectorResource(AppIcons.Album), value = ui.playerStyle.label)
                },
                // Shown once Spotify is connected; before that the Spotify row above says what it adds.
                if (spotifyConnected) Entry("Spotify", "spotify likes mixes home") {
                    ToggleRow("Save likes to Spotify", ui.spotifySaveLikes, { v -> AppSettings.updateUi { it.copy(spotifySaveLikes = v) } }, summary = "Saves your likes to Spotify, without adding plays", icon = ImageVector.vectorResource(AppIcons.Favorite))
                    RowDivider()
                    ToggleRow("Spotify mixes on Home", ui.spotifyMixes, { v -> AppSettings.updateUi { it.copy(spotifyMixes = v) } }, summary = "Your Spotify mixes and playlists, played from YouTube Music", icon = ImageVector.vectorResource(AppIcons.Album))
                } else null,
                Entry("Haptic feedback", "vibration haptics strength tap buzz intensity") {
                    val haptics = com.aero.musicplayer.ui.components.rememberHaptics()
                    SettingRow(
                        "Haptic feedback",
                        summary = com.aero.musicplayer.ui.components.Haptics.label(ui.hapticStrength) +
                                if (ui.hapticStrength > 0f) " · ${(ui.hapticStrength * 100).roundToInt()}%" else " · No taps or buzzes",
                        icon = ImageVector.vectorResource(AppIcons.Vibration),
                        below = {
                            Slider(
                                value = ui.hapticStrength,
                                onValueChange = { v -> AppSettings.updateUi { it.copy(hapticStrength = (v * 10).roundToInt() / 10f) } },
                                // Let go and feel the new strength.
                                onValueChangeFinished = { haptics.press() },
                                valueRange = 0f..1f,
                                steps = 9,
                            )
                        },
                    )
                },
            ),
        ),
        Section(
            "Lyrics",
            listOf(
                Entry("Synced lyrics", "karaoke words") {
                    ToggleRow("Synced lyrics", ui.syncedLyrics, { v -> AppSettings.updateUi { it.copy(syncedLyrics = v) } }, summary = "Lights up the words as they're sung", icon = ImageVector.vectorResource(AppIcons.Lyrics))
                },
                // Animation, glow and blur are how synced lines move (SyncedLyrics); unsynced lyrics are plain text.
                Entry("Lyrics animation", "style karaoke slide zoom fluid motion") {
                    NavRow("Lyrics animation", { lyricsAnimationDialog = true }, summary = ui.lyricsAnimation.summary, icon = ImageVector.vectorResource(AppIcons.Animation), value = ui.lyricsAnimation.label,
                        enabled = ui.syncedLyrics && !reduced,
                        disabledReason = if (!ui.syncedLyrics) "Only with Synced lyrics on" else "Minimal while Reduce animation is on")
                },
                Entry("Lyrics text size", "font bigger smaller") {
                    SettingRow(
                        "Lyrics text size",
                        summary = "${(ui.lyricsTextScale * 100).roundToInt()}%" + if (ui.lyricsTextScale == 1f) " · Standard" else "",
                        icon = ImageVector.vectorResource(AppIcons.FormatSize),
                        below = {
                            Slider(
                                value = ui.lyricsTextScale,
                                onValueChange = { v -> AppSettings.updateUi { it.copy(lyricsTextScale = (v * 20).roundToInt() / 20f) } },
                                valueRange = 0.7f..1.5f,
                                steps = 15,
                            )
                        },
                    )
                },
                Entry("Lyrics alignment", "lyrics center centre left align") {
                    SettingRow("Lyrics alignment", icon = ImageVector.vectorResource(AppIcons.FormatAlignCenter), below = {
                        PillSegmented(LyricsAlign.entries, ui.lyricsAlign, { it.label }, { a -> AppSettings.updateUi { it.copy(lyricsAlign = a) } })
                    })
                },
                Entry("Keep the screen on for lyrics", "keep screen awake on wake lock sleep dim lyrics") {
                    ToggleRow("Keep the screen on for lyrics", ui.keepScreenOnLyrics, { v -> AppSettings.updateUi { it.copy(keepScreenOnLyrics = v) } }, summary = "Keeps the screen awake while lyrics are showing", icon = ImageVector.vectorResource(AppIcons.LightMode))
                },
                Entry("Lyrics take the screen", "hide controls idle focus fullscreen lyrics auto") {
                    ToggleRow("Lyrics take the screen", ui.lyricsFocus, { v -> AppSettings.updateUi { it.copy(lyricsFocus = v) } }, summary = "Hides the lyrics controls after a few seconds", icon = ImageVector.vectorResource(AppIcons.Lyrics))
                },
                Entry("Lyrics on widgets", "widget home screen lyrics line next") {
                    ToggleRow("Lyrics on widgets", lyricsSettings.onWidgets, { v -> AppSettings.updateLyrics { it.copy(onWidgets = v) } },
                        summary = "The sung line and the next on the larger home-screen widgets", icon = ImageVector.vectorResource(AppIcons.Lyrics))
                },
                Entry("Floating lyrics", "overlay bubble pill float over other apps display") {
                    // Shown on only while the app may still draw over others; turning it on asks first.
                    var allowed by remember { mutableStateOf(com.aero.musicplayer.lyrics.FloatingLyrics.allowed(context)) }
                    var asking by remember { mutableStateOf(false) }
                    LifecycleResumeEffect(Unit) {
                        allowed = com.aero.musicplayer.lyrics.FloatingLyrics.allowed(context)
                        onPauseOrDispose { }
                    }
                    if (asking) FloatingLyricsDialog(onDismiss = { asking = false; allowed = com.aero.musicplayer.lyrics.FloatingLyrics.allowed(context) })
                    ToggleRow("Floating lyrics", lyricsSettings.floating && allowed, { v ->
                        if (v && !com.aero.musicplayer.lyrics.FloatingLyrics.allowed(context)) asking = true
                        else AppSettings.updateLyrics { it.copy(floating = v) }
                    }, summary = "The sung line in a small pill over other apps while music plays", icon = ImageVector.vectorResource(AppIcons.Subtitles))
                },
                Entry("Lyrics sources", "lrclib youtube order provider") {
                    NavRow(
                        "Lyrics sources",
                        { lyricsSourcesDialog = true },
                        summary = lyricsSettings.ordered.filter { it.enabled }.joinToString(", then ") { it.source.label }.ifEmpty { "None: lyrics are off" },
                        icon = ImageVector.vectorResource(AppIcons.TextFields),
                    )
                },
            ),
        ),
        Section(
            "New releases",
            listOf(
                Entry("New-release alerts", "new release album single notify follow artists notification") {
                    ToggleRow(
                        "New-release alerts",
                        lib.releaseAlerts,
                        { v ->
                            AppSettings.updateLibrary { it.copy(releaseAlerts = v) }
                            NewReleases.schedule(context)
                        },
                        summary = "Notifies you about new releases from artists you follow",
                        icon = ImageVector.vectorResource(AppIcons.NotificationsActive),
                    )
                },
                Entry("Followed artists", "follow artists unfollow") {
                    NavRow("Followed artists", { followedDialog = true }, summary = if (followedArtists.isEmpty()) "Follow from an artist's page" else com.aero.musicplayer.i18n.Tr.f("{0} artists", followedArtists.size), icon = ImageVector.vectorResource(AppIcons.Person))
                },
            ),
        ),
        Section(
            "Content",
            listOf(
                Entry("Hide explicit content", "explicit clean kids family parental filter") {
                    ToggleRow(
                        "Hide explicit content",
                        lib.hideExplicit,
                        { v -> AppSettings.updateLibrary { it.copy(hideExplicit = v) } },
                        summary = "Hides explicit songs and albums everywhere",
                        icon = ImageVector.vectorResource(AppIcons.FilterAlt),
                    )
                },
            ),
        ),
        Section(
            "Downloads",
            listOf(
                Entry("Downloaded songs", "offline saved") {
                    NavRow(
                        "Downloaded songs",
                        onOpenDownloads,
                        summary = com.aero.musicplayer.i18n.Tr.f("{0} songs · {1}", done.size, Formatter.formatShortFileSize(context, done.sumOf { it.bytes })),
                        icon = ImageVector.vectorResource(AppIcons.DownloadDone),
                    )
                },
                Entry("Smart downloads", "automatic offline favorite wifi battery") {
                    ToggleRow("Smart downloads", lib.smartDownloads,
                        { enabled -> AppSettings.updateLibrary { it.copy(smartDownloads = enabled) } },
                        summary = "Auto-downloads liked and top songs on Wi-Fi",
                        icon = ImageVector.vectorResource(AppIcons.DownloadDone))
                },
                Entry("Keep today's mixes offline", "smart download mixes daylist discover genre offline automatic") {
                    ToggleRow("Keep today's mixes offline", lib.smartDownloadMixes,
                        { v -> AppSettings.updateLibrary { it.copy(smartDownloadMixes = v) } },
                        summary = "Also saves the first songs of your Home mixes",
                        icon = ImageVector.vectorResource(AppIcons.AutoAwesome), enabled = lib.smartDownloads, disabledReason = "Only with Smart downloads on")
                },
                Entry("Smart download limit", "automatic offline songs storage threshold") {
                    var limit by remember(lib.smartDownloadLimit) { mutableStateOf(lib.smartDownloadLimit.coerceIn(10, 500).toFloat()) }
                    SettingRow("Smart download limit", icon = ImageVector.vectorResource(AppIcons.Storage),
                        summary = "${limit.toInt()} songs · Space used depends on download quality",
                        enabled = lib.smartDownloads, disabledReason = "Only with Smart downloads on", below = {
                            Slider(value = limit, onValueChange = { limit = (kotlin.math.round(it / 10f) * 10f).coerceIn(10f, 500f) },
                                onValueChangeFinished = { AppSettings.updateLibrary { it.copy(smartDownloadLimit = limit.toInt()) } },
                                valueRange = 10f..500f, steps = 48)
                        })
                },
                Entry("Smart download battery", "automatic offline battery threshold charging") {
                    var minimum by remember(lib.smartDownloadMinBattery) { mutableStateOf(lib.smartDownloadMinBattery.coerceIn(15, 80).toFloat()) }
                    SettingRow("Smart download battery", icon = ImageVector.vectorResource(AppIcons.BatteryFull),
                        summary = "At least ${minimum.toInt()}% battery, or while charging",
                        enabled = lib.smartDownloads, disabledReason = "Only with Smart downloads on", below = {
                            Slider(value = minimum, onValueChange = { minimum = (kotlin.math.round(it / 5f) * 5f).coerceIn(15f, 80f) },
                                onValueChangeFinished = { AppSettings.updateLibrary { it.copy(smartDownloadMinBattery = minimum.toInt()) } },
                                valueRange = 15f..80f, steps = 12)
                        })
                },
                Entry("Download quality", "offline bitrate") {
                    NavRow("Download quality", { downloadQualityDialog = true }, icon = ImageVector.vectorResource(AppIcons.Download), value = lib.downloadQuality.label)
                },
                Entry("Download on Wi-Fi only", "mobile data metered") {
                    ToggleRow("Download on Wi-Fi only", lib.downloadWifiOnly, { v -> AppSettings.updateLibrary { it.copy(downloadWifiOnly = v) }; com.aero.musicplayer.data.download.Downloads.requeueWaiting(context) }, summary = "Waits for Wi-Fi before saving songs", icon = ImageVector.vectorResource(AppIcons.Wifi))
                },
                Entry("Export compatible downloads", "music folder other apps files save export mp4 aac copy") {
                    ToggleRow(
                        "Export compatible downloads",
                        lib.exportDownloads && com.aero.musicplayer.data.download.DownloadExport.supported,
                        { v ->
                            AppSettings.updateLibrary { it.copy(exportDownloads = v) }
                            // Turned on: the songs already downloaded go into the Music folder too.
                            if (v) scope.launch {
                                val (copied, skipped) = com.aero.musicplayer.data.download.Downloads.exportExisting(context.applicationContext)
                                val note = buildString {
                                    append(if (copied == 1) "1 song" else com.aero.musicplayer.i18n.Tr.f("{0} songs", copied))
                                    append(" copied to Music/Aero")
                                    if (skipped > 0) append(com.aero.musicplayer.i18n.Tr.f("; {0} in a format other apps can't play, download them again to export", skipped))
                                }
                                if (copied > 0 || skipped > 0) com.aero.musicplayer.data.Pills.done(note, context)
                            }
                        },
                        summary = if (com.aero.musicplayer.data.download.DownloadExport.supported)
                            "Also saves each download to Music/Aero as AAC (M4A) or FLAC, so other music apps can play it"
                        else "Needs Android 10 or newer",
                        icon = ImageVector.vectorResource(AppIcons.DownloadDone),
                        enabled = com.aero.musicplayer.data.download.DownloadExport.supported,
                    )
                },
            ),
        ),
        Section(
            "Local music",
            listOf(
                Entry("Local music folder", "device files pick choose folder privacy storage access") {
                    NavRow(
                        "Local music folder", { folderDialog = true },
                        summary = if (lib.localTree != null) lib.localTreeName ?: "Picked folder" else lib.localFolder ?: "All audio folders",
                        icon = ImageVector.vectorResource(AppIcons.Folder),
                    )
                },
            ),
        ),
        Section(
            "Storage",
            listOf(
                Entry("Song cache limit", "disk offline seeking") {
                    var draft by remember(lib.songCacheMb) { mutableFloatStateOf(lib.songCacheMb.toFloat()) }
                    SettingRow(
                        "Song cache limit",
                        summary = "Caches played audio for instant replays",
                        icon = ImageVector.vectorResource(AppIcons.Storage),
                        trailing = { Text(formatMb(draft.toInt()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Normal) },
                        below = {
                            Slider(
                                value = draft,
                                onValueChange = { draft = (it / 128).toInt().coerceAtLeast(1) * 128f },
                                onValueChangeFinished = { AppSettings.updateLibrary { it.copy(songCacheMb = draft.toInt()) } },
                                valueRange = 128f..4096f,
                            )
                        },
                    )
                },
                Entry("Clear cache", "free space song playlist image artwork updates apk cache") {
                    val totalBytes = cacheBytes + playlistCacheBytes + updateBytes
                    NavRow("Clear cache", {
                        val loader = SingletonImageLoader.get(context)
                        loader.memoryCache?.clear()
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                AudioCache.clear(context)
                                com.aero.musicplayer.data.library.LibraryCache.clearPlaylists()
                                Updater.deleteCached(context)
                                loader.diskCache?.clear()
                            }
                            cacheBytes = withContext(Dispatchers.IO) { AudioCache.usedBytes(context) }
                            playlistCacheBytes = 0
                            updateBytes = 0
                            message = "Cache cleared."
                        }
                    }, summary = com.aero.musicplayer.i18n.Tr.f("Songs, playlists, artwork & updates · {0}", Formatter.formatShortFileSize(context, totalBytes)), icon = ImageVector.vectorResource(AppIcons.DeleteSweep))
                },
                Entry("Cache playlists", "playlist album cache keep open instantly loading reload songs count offline") {
                    ToggleRow(
                        "Cache playlists",
                        lib.cachePlaylists,
                        { v -> AppSettings.updateLibrary { it.copy(cachePlaylists = v) } },
                        summary = "Playlists and albums you've opened show in full at once, then quietly check for changes",
                        icon = ImageVector.vectorResource(AppIcons.Storage),
                    )
                },
            ),
        ),
        Section(
            "Your data",
            listOf(
                Entry("Replay", "stats top songs artists") {
                    NavRow("Replay", onOpenReplay, summary = "Your top songs, artists and albums", icon = ImageVector.vectorResource(AppIcons.BarChart))
                },
                Entry("Wrapped", "wrapped story year review stats recap top artists") {
                    NavRow("Wrapped", onOpenWrapped, summary = "Your listening as an animated story", icon = ImageVector.vectorResource(AppIcons.AutoAwesome))
                },
                Entry("Export data", "backup json") {
                    NavRow("Export data", { exporter.launchSafely(context, "aero-backup.json") }, summary = "Settings, history, likes and playlists, as one JSON file", icon = ImageVector.vectorResource(AppIcons.Upload))
                },
                Entry("Import data", "restore json") {
                    NavRow("Import data", { importer.launchSafely(context, arrayOf("application/json")) }, summary = "Replaces the settings, history, likes and playlists on this device", icon = ImageVector.vectorResource(AppIcons.Download))
                },
                Entry("Clear listening history", "delete history") {
                    NavRow("Clear listening history", { History.clear(); com.aero.musicplayer.data.history.ListenedCollections.clear(); message = "Listening history cleared." }, summary = "Removes Recents and Replay data", icon = ImageVector.vectorResource(AppIcons.DeleteSweep))
                },
            ),
        ),
        Section(
            "Your music server",
            listOfNotNull(
                Entry("Music server", "subsonic navidrome gonic airsonic jellyfin flac lossless server sign out disconnect") {
                    val connected = musicServer
                    ServiceRow(
                        ServiceKind.Server, "Music server",
                        connectedAs = connected?.let { com.aero.musicplayer.i18n.Tr.f("{0} on {1}", it.user, it.url.substringAfter("://")) },
                        detail = if (connected == null) "Stream your own FLAC and hi-res files from any Subsonic server" else "Streams stored files as they are",
                        onClick = { serverDialog = true },
                        actions = listOf(
                            ServiceAction("Sign in again") { serverDialog = true },
                            ServiceAction("Disconnect", danger = true) { Subsonic.disconnect() },
                        ),
                        chevron = false,
                    )
                },
            ),
        ),
        Section(
            "Import",
            listOf(
                Entry("Import a playlist", "spotify youtube music import playlist album link csv exportify transfer migrate") {
                    NavRow("Import a playlist", onOpenSpotify, summary = "From a Spotify or YouTube Music link, or a CSV export", icon = ImageVector.vectorResource(AppIcons.QueueMusic))
                },
            ),
        ),
        Section(
            "Miscellaneous",
            listOf(
                Entry("Playlists in Library", "playlists library tiles list grid view rows layout show all view all") {
                    SettingRow("Playlists in Library", summary = "Tiles in a row, or a list grouped by source", icon = ImageVector.vectorResource(AppIcons.QueueMusic), below = {
                        PillSegmented(listOf(false, true), ui.playlistList, { if (it) "List" else "Tiles" }, { v -> AppSettings.updateUi { it.copy(playlistList = v) } })
                    })
                },
                Entry("Swipe songs to queue them", "gesture swipe queue play next add to queue") {
                    ToggleRow("Swipe songs to queue them", pb.swipeToQueue, { v -> AppSettings.updatePlayback { it.copy(swipeToQueue = v) } }, summary = "Swipe right to play next, left to queue last", icon = ImageVector.vectorResource(AppIcons.PlaylistPlay))
                },
            ),
        ),
        Section(
            "Advanced",
            listOf(
                Entry("Adarsh-devx", "github developer creator adarsh-devx") {
                    DeveloperCard("Adarsh-devx", "https://github.com/adarsh-devx.png", "https://github.com/adarsh-devx")
                },
                Entry("Check for updates", "new version release download github") {
                    NavRow("Check for updates", {
                        // A release already found opens at once; Update still looks for a newer one first.
                        pendingUpdate?.let { update = it; return@NavRow }
                        checkingUpdates = true
                        scope.launch {
                            try {
                                when (val r = UpdateCheck.checkNow(context)) {
                                    is UpdateCheck.Result.Newer -> update = r.release
                                    UpdateCheck.Result.UpToDate -> message = com.aero.musicplayer.i18n.Tr.f("You have the latest version ({0}).", BuildConfig.VERSION_NAME)
                                    UpdateCheck.Result.NoReleases -> message = "No releases are published yet. Builds are on the GitHub branch for now."
                                    is UpdateCheck.Result.Failed -> message = com.aero.musicplayer.i18n.Tr.f("Couldn't check: {0}", r.reason)
                                }
                            } finally {
                                checkingUpdates = false
                            }
                        }
                    }, summary = pendingUpdate?.let { com.aero.musicplayer.i18n.Tr.f("Aero {0} is ready to install. You have {1}.", it.version, BuildConfig.VERSION_NAME) } ?: com.aero.musicplayer.i18n.Tr.f("Current version: {0}", BuildConfig.VERSION_NAME), icon = ImageVector.vectorResource(AppIcons.Update), dot = pendingUpdate != null, busy = checkingUpdates)
                },
                Entry("Check for updates automatically", "update new version release auto") {
                    ToggleRow("Check for updates automatically", ui.checkForUpdates, { v -> AppSettings.updateUi { it.copy(checkForUpdates = v) }; com.aero.musicplayer.data.UpdateCheck.schedule(context) }, summary = "Checks GitHub for new versions and offers updates", icon = ImageVector.vectorResource(AppIcons.Autorenew))
                },
                Entry("Star on GitHub", "star github rate like") {
                    NavRow("Star on GitHub", {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, com.aero.musicplayer.ui.components.Support.REPO.toUri())) }
                    }, summary = "Helps other people find Aero", icon = ImageVector.vectorResource(AppIcons.Star))
                },
                Entry("Source code", "github open source license mit") {
                    NavRow("Source code", {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, links.github.toUri())) }
                    }, summary = links.github.removePrefix("https://").trimEnd('/') + " · MIT", icon = ImageVector.vectorResource(AppIcons.Code))
                },
            ) + followEntries(links, context) + listOf(
                Entry("Export diagnostics", "log share troubleshooting bug report") {
                    NavRow("Export diagnostics", {
                        scope.launch {
                            val log = LogExport.recent()
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, com.aero.musicplayer.i18n.Tr.f("Aero {0} log", BuildConfig.VERSION_NAME))
                                .putExtra(Intent.EXTRA_TEXT, log)
                            context.startActivity(Intent.createChooser(send, "Share log"))
                        }
                    }, summary = "Share this app's recent log for troubleshooting", icon = ImageVector.vectorResource(AppIcons.BugReport))
                },
            ),
        ),
    )
}

/** The project's social accounts and donation page, when configured. */
private fun followEntries(links: com.aero.musicplayer.data.config.AppConfig, context: Context): List<Entry> {
    fun open(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
    fun shown(url: String) = url.removePrefix("https://").removePrefix("www.").trimEnd('/')
    val named = links.socials.map { (key, url) -> Triple(SOCIAL_NAMES[key] ?: key, url, AppIcons.OpenInNew) } + listOfNotNull(
        links.donate?.let { Triple("Donate", it, AppIcons.Favorite) },
    )
    return named.map { (name, url, icon) ->
        Entry(name, "follow social link $name website community") {
            NavRow(name, { open(url) }, summary = shown(url), icon = ImageVector.vectorResource(icon))
        }
    }
}

private val SOCIAL_NAMES = mapOf("x" to "X", "instagram" to "Instagram", "youtube" to "YouTube", "reddit" to "Reddit")

private fun formatMb(mb: Int): String =if (mb >= 1024) "%.1f GB".format(mb / 1024f) else com.aero.musicplayer.i18n.Tr.f("{0} MB", mb)

/** Spotify's green disc, for its rows in Account. */
/**
 * The four bit-perfect paths, each with what it does, and USB access for the direct driver.
 * A choice like any other in Settings: a sheet or a page of its own, as Choice menus says.
 * The Android-14 path shows dimmed where it isn't there; picking the direct driver stays
 * open until USB access is given, with the button to ask for it again.
 */
@Composable
private fun BitPerfectSheet(mode: com.aero.musicplayer.data.settings.BitPerfectOutput, onDismiss: () -> Unit) {
    val direct by com.aero.musicplayer.playback.nativeout.UsbDirect.status.collectAsState()
    val needsUsb = { o: com.aero.musicplayer.data.settings.BitPerfectOutput ->
        o == com.aero.musicplayer.data.settings.BitPerfectOutput.USB_DIRECT &&
                com.aero.musicplayer.playback.nativeout.UsbDirect.status.value is com.aero.musicplayer.playback.nativeout.UsbDirect.Status.NeedsPermission
    }
    // The phone's own DAC and jack open through AAudio, which isn't safe before Android 10 (#72).
    val aaudio = { o: com.aero.musicplayer.data.settings.BitPerfectOutput ->
        o == com.aero.musicplayer.data.settings.BitPerfectOutput.BUILT_IN || o == com.aero.musicplayer.data.settings.BitPerfectOutput.HEADPHONE_JACK
    }
    val available = { o: com.aero.musicplayer.data.settings.BitPerfectOutput ->
        (o != com.aero.musicplayer.data.settings.BitPerfectOutput.USB_ANDROID || BitPerfectUsb.supported) &&
                (!aaudio(o) || android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q)
    }
    com.aero.musicplayer.ui.components.ChoiceSheet(
        title = "Bit-perfect output",
        options = com.aero.musicplayer.data.settings.BitPerfectOutput.entries,
        selected = mode,
        label = { o ->
            com.aero.musicplayer.i18n.Tr.t(o.label) + " · " +
                    com.aero.musicplayer.i18n.Tr.t(if (available(o)) o.summary else if (aaudio(o)) "Needs Android 10 or newer" else "Needs Android 14 or newer")
        },
        onSelect = { option ->
            AppSettings.updatePlayback {
                it.copy(bitPerfectOutput = option, bitPerfectUsb = option == com.aero.musicplayer.data.settings.BitPerfectOutput.USB_ANDROID)
            }
            if (option == com.aero.musicplayer.data.settings.BitPerfectOutput.USB_DIRECT) com.aero.musicplayer.playback.nativeout.UsbDirect.requestPermission()
        },
        onDismiss = onDismiss,
        enabled = available,
        keepOpen = needsUsb,
        footer = {
            Column {
                if (mode == com.aero.musicplayer.data.settings.BitPerfectOutput.USB_DIRECT && direct is com.aero.musicplayer.playback.nativeout.UsbDirect.Status.NeedsPermission) {
                    androidx.compose.material3.Button(
                        onClick = { com.aero.musicplayer.playback.nativeout.UsbDirect.requestPermission() },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    ) { Text("Allow USB access") }
                }
                Text(
                    "Sends the track to the DAC unchanged. The equalizer, loudness normalization, crossfade, Automix and playback speed are bypassed; the volume is set by the app.",
                    Modifier.padding(horizontal = 20.dp, vertical = 16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

/** A card's own action, as plain centred text across the row: Sign out, Disconnect. */
@Composable
private fun CentredAction(label: String, danger: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = if (danger) MaterialTheme.colorScheme.error else Color.Unspecified)
    }
}

/** Circular icon badge on the main Settings page, tinted from the active theme's color scheme. */
@Composable
private fun SettingsIconBadge(icon: ImageVector, key: String) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg) = when (key) {
        "account" -> cs.primary to cs.onPrimary
        "history" -> cs.secondaryContainer to cs.onSecondaryContainer
        "sources" -> cs.secondaryContainer to cs.onSecondaryContainer
        "audio" -> cs.primary to cs.onPrimary
        "playback" -> cs.tertiary to cs.onTertiary
        "lyrics" -> cs.secondary to cs.onSecondary
        "look" -> cs.tertiary to cs.onTertiary
        "library" -> cs.secondary to cs.onSecondary
        "data" -> cs.tertiaryContainer to cs.onTertiaryContainer
        "about" -> cs.primary to cs.onPrimary
        else -> cs.primaryContainer to cs.onPrimaryContainer
    }
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(19.dp))
    }
}



