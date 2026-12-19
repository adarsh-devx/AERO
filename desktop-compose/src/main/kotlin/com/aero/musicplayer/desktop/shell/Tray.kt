package com.aero.musicplayer.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import com.aero.musicplayer.ui.theme.Text
import java.awt.GraphicsEnvironment
import java.awt.MouseInfo
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import javax.swing.SwingUtilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Aero in the system tray: what's playing, and play, pause and skip without the window. */
internal object TrayPrefs {
    val supported: Boolean by lazy { runCatching { SystemTray.isSupported() }.getOrDefault(false) }

    private val _keepPlaying = MutableStateFlow(true)
    /** Closing the window leaves the music playing in the tray. */
    val keepPlaying: StateFlow<Boolean> = _keepPlaying.asStateFlow()
}

private val POPUP_WIDTH = 210.dp
private val POPUP_HEIGHT = 264.dp

/**
 * Modern tray icon with a themed Compose popup window instead of Java AWT's
 * legacy Win32 grey PopupMenu. Left-click opens Aero Music; right-click opens
 * the rounded popup card above the taskbar.
 */
@Composable
internal fun ApplicationScope.TrayMenu(onShow: () -> Unit, onQuit: () -> Unit) {
    val queue by Player.queue.collectAsState()
    val index by Player.index.collectAsState()
    val playing by Player.playing.collectAsState()
    val mini by MiniWindow.open.collectAsState()
    val song = queue.getOrNull(index)
    val logo = rememberLogo(Logo.APP)
    val density = LocalDensity.current

    var menuOpen by remember { mutableStateOf(false) }
    var popupX by remember { mutableStateOf(0.dp) }
    var popupY by remember { mutableStateOf(0.dp) }

    val tooltipText = song?.let { "Aero Music · ${it.title} · ${it.artist}" } ?: "Aero Music"

    fun showMenuAtCursor() {
        val pt = runCatching { MouseInfo.getPointerInfo()?.location }.getOrNull() ?: return
        val ge = GraphicsEnvironment.getLocalGraphicsEnvironment()
        val gc = ge.screenDevices
            .firstOrNull { it.defaultConfiguration.bounds.contains(pt) }
            ?.defaultConfiguration
            ?: ge.defaultScreenDevice.defaultConfiguration
        val bounds = ge.maximumWindowBounds
        // MouseInfo and WindowPosition on Compose Desktop both use logical screen units on Windows.
        val w = POPUP_WIDTH.value.toInt()
        val h = POPUP_HEIGHT.value.toInt()
        val sx = gc.defaultTransform.scaleX.takeIf { it > 0.0 } ?: 1.0
        val sy = gc.defaultTransform.scaleY.takeIf { it > 0.0 } ?: 1.0
        val logicalPtX = if (pt.x > bounds.x + bounds.width) (pt.x / sx).toInt() else pt.x
        val logicalPtY = if (pt.y > bounds.y + bounds.height) (pt.y / sy).toInt() else pt.y
        val targetX = (logicalPtX - w / 2).coerceIn(bounds.x + 8, (bounds.x + bounds.width - w - 8).coerceAtLeast(bounds.x + 8))
        val targetY = (logicalPtY - h - 10).coerceIn(bounds.y + 8, (bounds.y + bounds.height - h - 8).coerceAtLeast(bounds.y + 8))
        popupX = targetX.dp
        popupY = targetY.dp
        menuOpen = true
    }

    val trayIcon = remember {
        if (!TrayPrefs.supported) return@remember null
        val awtImg = logo.toAwtImage(density, LayoutDirection.Ltr, androidx.compose.ui.geometry.Size(32f, 32f))
        TrayIcon(awtImg, tooltipText).apply {
            isImageAutoSize = true
            addMouseListener(object : MouseAdapter() {
                override fun mouseReleased(e: MouseEvent) {
                    if (e.isPopupTrigger || SwingUtilities.isRightMouseButton(e)) {
                        SwingUtilities.invokeLater { showMenuAtCursor() }
                    }
                }
                override fun mouseClicked(e: MouseEvent) {
                    if (SwingUtilities.isLeftMouseButton(e) && !e.isPopupTrigger) {
                        menuOpen = false
                        onShow()
                    }
                }
            })
        }
    }

    DisposableEffect(trayIcon) {
        if (trayIcon != null) {
            runCatching { SystemTray.getSystemTray().add(trayIcon) }
        }
        onDispose {
            if (trayIcon != null) {
                runCatching { SystemTray.getSystemTray().remove(trayIcon) }
            }
        }
    }

    DisposableEffect(trayIcon, tooltipText) {
        trayIcon?.toolTip = tooltipText
        onDispose {}
    }

    if (menuOpen) {
        val state = rememberWindowState(
            size = DpSize(POPUP_WIDTH, POPUP_HEIGHT),
            position = WindowPosition(popupX, popupY),
        )
        state.position = WindowPosition(popupX, popupY)
        Window(
            onCloseRequest = { menuOpen = false },
            state = state,
            title = "Aero Music",
            undecorated = true,
            transparent = true,
            alwaysOnTop = true,
            resizable = false,
            focusable = true,
        ) {
            DisposableEffect(window) {
                val listener = object : WindowFocusListener {
                    override fun windowGainedFocus(e: WindowEvent?) = Unit
                    override fun windowLostFocus(e: WindowEvent?) { menuOpen = false }
                }
                window.addWindowFocusListener(listener)
                SwingUtilities.invokeLater { window.toFront(); window.requestFocus() }
                onDispose { window.removeWindowFocusListener(listener) }
            }
            DesktopTheme {
                val shape = RoundedCornerShape(16.dp)
                val bg = MaterialTheme.colorScheme.surfaceContainerHigh
                val edge = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                Column(
                    Modifier.fillMaxSize()
                        .clip(shape)
                        .background(bg)
                        .border(1.dp, edge, shape)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Header: artwork + song info
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (song != null) {
                            Cover(song.thumbnailUrl, 44.dp, RoundedCornerShape(10.dp))
                        } else {
                            Box(
                                Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(railAccent()),
                                contentAlignment = Alignment.Center,
                            ) {
                                LogoMark(22.dp, inkOn(railAccent()))
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                song?.title ?: "Aero Music",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                song?.artist?.ifBlank { "Playing" } ?: "Nothing playing",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Playback controls (left-aligned under artwork)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TrayTransportButton(Glyph.Previous, "Previous", enabled = song != null) { Player.previous() }
                        Spacer(Modifier.width(10.dp))
                        TrayTransportButton(
                            if (playing) Glyph.Pause else Glyph.Play,
                            if (playing) "Pause" else "Play",
                            enabled = song != null,
                            primary = true,
                        ) { Player.toggle() }
                        Spacer(Modifier.width(10.dp))
                        TrayTransportButton(Glyph.Next, "Next", enabled = song != null) { Player.next() }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    // Menu items
                    TrayMenuRow(Glyph.Home, "Show Aero Music") {
                        menuOpen = false
                        onShow()
                    }
                    TrayMenuRow(Glyph.Expand, if (mini) "Close mini player" else "Mini player") {
                        menuOpen = false
                        MiniWindow.toggle()
                    }
                    TrayMenuRow(Glyph.Close, "Quit", danger = true) {
                        menuOpen = false
                        onQuit()
                    }
                }
            }
        }
    }
}

@Composable
private fun TrayTransportButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val size = if (primary) 40.dp else 34.dp
    val bg = when {
        primary -> MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 1f else 0.4f)
        hovered && enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
        else -> Color.Transparent
    }
    val tint = when {
        primary -> inkOn(MaterialTheme.colorScheme.primary)
        enabled -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    }
    Box(
        Modifier.size(size)
            .clip(CircleShape)
            .background(bg)
            .hoverable(hover)
            .clickable(enabled = enabled, interactionSource = hover, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, Modifier.size(if (primary) 20.dp else 18.dp), tint = tint)
    }
}

@Composable
private fun TrayMenuRow(
    icon: ImageVector,
    label: String,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val shape = RoundedCornerShape(10.dp)
    val ink = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val bg = if (hovered) {
        if (danger) MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    } else Color.Transparent
    Row(
        Modifier.fillMaxWidth()
            .height(34.dp)
            .clip(shape)
            .background(bg)
            .hoverable(hover)
            .clickable(interactionSource = hover, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = ink)
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
