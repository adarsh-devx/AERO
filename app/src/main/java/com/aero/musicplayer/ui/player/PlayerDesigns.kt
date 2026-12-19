package com.aero.musicplayer.ui.player

import com.aero.musicplayer.ui.theme.AppShapes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.aero.musicplayer.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aero.musicplayer.data.model.PLAYER_ART_PX
import com.aero.musicplayer.data.model.Song
import com.aero.musicplayer.ui.components.Artwork
import com.aero.musicplayer.data.model.artworkAt
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Seconds of playback while [running], counted per frame; holds still otherwise. */
@Composable
private fun rememberRunningClock(running: Boolean): () -> Float {
    var seconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) seconds += (now - last) / 1_000_000_000f
                last = now
            }
        }
    }
    return { seconds }
}

// ---------------------------------------------------------------- Cassette

// ---------------------------------------------------------------- Halo

/**
 * A round cover inside a ring of bars that rise and fall while the song
 * plays. The bars don't follow the sound (reading the audio would need the
 * microphone permission), so they're movement, not a level meter.
 */
@Composable
fun HaloPane(
    song: Song,
    isPlaying: Boolean,
    onSwipeNext: () -> Unit,
    onSwipePrevious: () -> Unit,
    animate: Boolean,
    modifier: Modifier = Modifier,
    /** The song's music video is showing inside the ring. */
    musicVideo: Boolean = false,
    /** The playback player's video picture, drawn while [musicVideo]. */
    videoSurface: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {},
) {
    val clock = rememberRunningClock(isPlaying && animate)
    val ring = MaterialTheme.colorScheme.primary
    val soft = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    ArtworkSwipeArea(onSwipeNext = onSwipeNext, onSwipePrevious = onSwipePrevious, modifier = modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth(0.96f).aspectRatio(1f).align(Alignment.Center), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val t = clock()
                val r = size.minDimension / 2
                val inner = r * 0.72f
                val bars = 72
                repeat(bars) { i ->
                    val a = i / bars.toFloat() * 2f * PI.toFloat() - PI.toFloat() / 2
                    val level = haloLevel(i, t, isPlaying)
                    val from = inner + r * 0.03f
                    val to = from + r * (0.04f + 0.2f * level)
                    drawLine(soft, Offset(center.x + cos(a) * from, center.y + sin(a) * from), Offset(center.x + cos(a) * (from + r * 0.24f), center.y + sin(a) * (from + r * 0.24f)), strokeWidth = r * 0.022f, cap = StrokeCap.Round)
                    drawLine(ring.copy(alpha = 0.55f + 0.45f * level), Offset(center.x + cos(a) * from, center.y + sin(a) * from), Offset(center.x + cos(a) * to, center.y + sin(a) * to), strokeWidth = r * 0.022f, cap = StrokeCap.Round)
                }
            }
            val breathe = if (isPlaying) 1f + 0.012f * sin(clock() * 3.2f) else 1f
            if (musicVideo) {
                // The ring keeps dancing round a still screen: the picture is
                // never scaled, so its own fitting stays exact.
                Box(
                    Modifier
                        .fillMaxWidth(0.8f)
                        .aspectRatio(16f / 9f)
                        .clip(AppShapes.large)
                ) { videoSurface() }
            } else Artwork(
                song.thumbnailUrl.artworkAt(PLAYER_ART_PX),
                Modifier.fillMaxSize(0.68f).graphicsLayer { scaleX = breathe; scaleY = breathe; shadowElevation = 20.dp.toPx(); shape = CircleShape; clip = true },
                CircleShape,
            )
        }
    }
}

/** How tall bar [i] is at time [t]: a few slow waves added together, so neighbours move as one. */
internal fun haloLevel(i: Int, t: Float, playing: Boolean): Float {
    if (!playing) return 0.08f
    val x = i * 0.35f
    val v = 0.5f + 0.25f * sin(x + t * 2.1f) + 0.15f * sin(x * 2.3f - t * 3.7f) + 0.1f * sin(x * 5.1f + t * 6.3f)
    return v.coerceIn(0f, 1f)
}


