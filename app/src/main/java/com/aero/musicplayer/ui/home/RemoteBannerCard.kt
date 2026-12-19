package com.aero.musicplayer.ui.home

import com.aero.musicplayer.ui.theme.AppShapes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import com.aero.musicplayer.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.aero.musicplayer.data.config.RemoteBanner
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.aero.musicplayer.ui.theme.AppIcons

/** The one banner Home shows of those not closed: the first in the dashboard's order. */
internal fun homeBanner(banners: List<RemoteBanner>): RemoteBanner? = banners.firstOrNull()

@Composable
internal fun RemoteBannerCard(banner: RemoteBanner) {
    val links = LocalUriHandler.current
    // Same width and corners as the festival card, which can sit in this place instead.
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), shape = AppShapes.large) {
        Column(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 20.dp)) {
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(banner.title, Modifier.weight(1f).padding(top = 12.dp), style = MaterialTheme.typography.titleLarge)
                // Closed for good; a new banner shows again.
                androidx.compose.material3.IconButton(onClick = { com.aero.musicplayer.data.config.HomeDismissals.dismissBanner(banner.id) }) {
                    com.aero.musicplayer.ui.theme.Icon(ImageVector.vectorResource(AppIcons.Close), "Dismiss")
                }
            }
            if (banner.body.isNotBlank()) Text(banner.body, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
            Button(onClick = { runCatching { links.openUri(banner.url) } }, modifier = Modifier.padding(end = 12.dp)) { Text(banner.action) }
        }
    }
}


