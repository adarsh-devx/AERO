package com.aero.musicplayer.desktop

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import com.aero.musicplayer.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Whether the no-keyring question was put aside for this run (Escape, or a click outside). */
private val askedThisRun = mutableStateOf(false)

/** Asked once where no keyring answered: keep sign-ins in a plain file, or only until quitting. */
@Composable
internal fun KeyringChoiceDialog() {
    val mode by SecretVault.mode.collectAsState()
    if (mode != SecretVault.Mode.Undecided || askedThisRun.value) return
    KeyringChoice(onDismiss = { askedThisRun.value = true })
}

@Composable
private fun KeyringChoice(onDismiss: () -> Unit) {
    PageDialog(
        "No keyring found",
        onDismiss = onDismiss,
        buttons = {
            PageButton("Keep until I quit") { SecretVault.choose(SecretVault.Mode.SessionOnly); onDismiss() }
            PageButton("Store unencrypted", primary = true) { SecretVault.choose(SecretVault.Mode.Unencrypted); onDismiss() }
        },
    ) {
        Column {
            Text(
                "Aero keeps your sign-ins (YouTube Music, Last.fm) encrypted with a key from your " +
                    "system's keyring, and none answered on this computer.",
                style = PageType.cardLine, color = PageInk.grey,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "You can keep them in files in your home folder that only your user can read, but they won't be " +
                    "encrypted. Or keep them only until you quit Aero and sign in again next time.",
                style = PageType.cardLine, color = PageInk.grey,
            )
        }
    }
}

/** Settings → About: where the sign-ins are kept, and a way to change it when there's no keyring. */
@Composable
internal fun SavedSignInsRow() {
    val mode by SecretVault.mode.collectAsState()
    var asking by remember { mutableStateOf(false) }
    val detail = when (mode) {
        SecretVault.Mode.Keystore -> "Encrypted, with the key kept in ${SecretVault.keptIn}."
        SecretVault.Mode.Unencrypted -> "In files only your user can read, not encrypted: no keyring answered."
        SecretVault.Mode.SessionOnly -> "Kept only until you quit: no keyring answered."
        SecretVault.Mode.Undecided -> "Kept until you quit, until you choose: no keyring answered."
    }
    SettingRow(
        "Saved sign-ins",
        detail = detail,
        leading = { IconTile(Glyph.Key, Color(0xFF8E8E93)) },
        onClick = if (mode != SecretVault.Mode.Keystore) ({ asking = true }) else null,
        role = Role.Button,
    )
    if (asking) KeyringChoice(onDismiss = { asking = false })
}

/** A newer release, over the top of the window until it's closed for that version; [onOpen] shows it in Settings → About. */
@Composable
internal fun UpdateBanner(modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val found by Updates.found.collectAsState()
    val dismissed by Updates.dismissed.collectAsState()
    val enabled by Updates.enabled.collectAsState()
    val f = found?.takeIf { enabled && it.version != dismissed } ?: return
    androidx.compose.foundation.layout.Row(
        modifier.shadow(12.dp, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .background(androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
    ) {
        Text("Aero ${f.version} is out", style = PageType.cardLine, color = PageInk.text)
        PageButton("See update", primary = true) { onOpen() }
        androidx.compose.material3.IconButton(onClick = { Updates.dismiss(f.version) }) {
            androidx.compose.material3.Icon(Glyph.Close, "Not now", tint = inkSecondary())
        }
    }
}

/**
 * Settings → About: this version and a check for a newer one; a newer one can be downloaded,
 * checked against its signed checksum list and installed (UpdateInstaller), or else its release
 * page opened. Then the automatic check.
 */
@Composable
internal fun UpdateAndUsageRows() {
    val enabled by Updates.enabled.collectAsState()
    val found by Updates.found.collectAsState()
    val checking by Updates.checking.collectAsState()
    val checked by Updates.checked.collectAsState()
    val failed by Updates.failed.collectAsState()
    val current = com.aero.musicplayer.core.BuildConfig.VERSION_NAME
    val f = found
    val notes = f?.notes?.takeIf { it.isNotBlank() }
    val status = when {
        checking -> "Checking…"
        f != null -> "Aero ${f.version} is out. You have $current."
        failed -> "Couldn't reach GitHub. You have Aero $current."
        checked > 0 -> "You have the latest version, $current."
        else -> "You have Aero $current."
    }
    SettingRow(
        "Updates",
        detail = status,
        leading = { IconTile(Glyph.Download, Color(0xFF34C759)) },
        below = if (notes != null) ({ Text(notes, style = rowDetailStyle(), color = inkTertiary(), maxLines = 2) }) else null,
    ) {
        RowAction("Check for updates", onClick = Updates::checkNow, enabled = !checking)
    }
    if (f != null) UpdateSteps(f)
    ToggleRow(
        "Check automatically",
        "When Aero starts, at most every 6 hours. Nothing is downloaded until you ask.",
        enabled, Updates::setEnabled,
    )
}

/** Under the Updates row while a newer release is known: download, then install; or its release page. */
@Composable
private fun UpdateSteps(found: Updates.Found) {
    val links = androidx.compose.ui.platform.LocalUriHandler.current
    val openPage = { runCatching { links.openUri(found.page) }; Unit }
    val blocker = remember { UpdateInstaller.blocker() }
    val step by UpdateInstaller.step.collectAsState()
    // A step from an older release that was found before this one starts over.
    val now = step.takeIf { it.version == found.version } ?: UpdateInstaller.Step.Idle
    if (blocker != null) {
        NoteRow(blocker)
        ButtonsRow { KeyPill("Open release page", openPage) }
        return
    }
    when (now) {
        UpdateInstaller.Step.Idle -> ButtonsRow {
            KeyPill("Download and install", { UpdateInstaller.download(found) })
            QuietPill("Open release page", openPage)
        }
        is UpdateInstaller.Step.Downloading -> {
            val fraction = if (now.total > 0) (now.done.toFloat() / now.total).coerceIn(0f, 1f) else null
            val megabytes = "%.1f MB".format(now.done / 1_048_576.0)
            NoteRow(if (fraction != null) "Downloading… ${(fraction * 100).toInt()}% ($megabytes)" else "Downloading… $megabytes")
            UpdateProgress(fraction)
            ButtonsRow { QuietPill("Cancel", UpdateInstaller::cancel) }
        }
        is UpdateInstaller.Step.Ready -> {
            NoteRow("Downloaded and checked. Aero closes while the installer runs.")
            ButtonsRow {
                KeyPill("Install now", UpdateInstaller::install)
            }
        }
        is UpdateInstaller.Step.Failed -> {
            NoteRow(now.message, colour = androidx.compose.material3.MaterialTheme.colorScheme.error)
            ButtonsRow {
                KeyPill("Open release page", openPage)
                QuietPill("Try again", { UpdateInstaller.reset(); UpdateInstaller.download(found) })
            }
        }
    }
}

/** A thin bar for the download; [fraction] null while the size isn't known. */
@Composable
private fun UpdateProgress(fraction: Float?) {
    androidx.compose.foundation.layout.Box(
        Modifier.padding(start = TEXT_INSET, end = 14.dp, bottom = 4.dp)
            .fillMaxWidth().height(4.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp)).background(fillQuaternary()),
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth(fraction ?: 0.1f).height(4.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp)).background(accentKey()),
        )
    }
}

