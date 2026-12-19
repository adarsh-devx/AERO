package com.aero.musicplayer.ui.components

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.isUnspecified
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.Brush
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import com.aero.musicplayer.ui.theme.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.aero.musicplayer.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import com.aero.musicplayer.data.settings.AppSettings
import com.aero.musicplayer.data.settings.GlassStyle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.ui.res.vectorResource
import com.aero.musicplayer.ui.theme.AppIcons
import com.aero.musicplayer.ui.pageBleed
import com.aero.musicplayer.ui.pageBleedPadding

/** The content layer that floating glass blurs, provided by the app shell. */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * A tinted page's wash: its colour at the top, the background its gradient
 * eases toward, and the cover's second colour glowing in from the side.
 * Provided by the page's tint wrapper, so a bar frosted over the page can
 * paint the same backdrop instead of guessing from one flat colour.
 * Compared by its colours: it's handed down as a fixed value, and a new
 * but equal one would build the whole page again.
 */
data class PageWash(val tint: Color, val base: Color, val glow: Color)

val LocalPageWash = staticCompositionLocalOf<PageWash?> { null }

/**
 * The layer Liquid Glass refracts. Only glass drawn outside that layer gets
 * one (the nav pill, mini player, player buttons, and a page header's buttons,
 * which refract the page's background and picture recorded on their own; see
 * PageButtons.kt): glass inside the layer it samples would sample itself.
 */
val LocalBackdrop = staticCompositionLocalOf<com.kyant.backdrop.Backdrop?> { null }

/** Lens refraction needs runtime shaders, which arrived in Android 13. */
val liquidGlassSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** Blurring a recorded layer needs RenderEffect, which arrived in Android 12. */
val backdropBlurSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Blur is disabled: the app uses flat Material You surfaces everywhere. */
@Composable
fun backdropBlurOn(): Boolean = false

/** Liquid Glass is removed: always returns false. */
@Composable
fun liquidGlassOn(): Boolean = false

/** How much Frosted's Liquid Glass frosts what's behind it, so colours read as soft fields, not detail. */
private val FROSTED_LIQUID_BLUR = 18.dp

/** Glass with no lens (Android 12, or nothing recorded to bend): the clearest frost, for both styles. */
private val FROST_BLUR = 20.dp
private const val FROST_FILM = 0.30f
private const val FROST_SATURATION = 2.0f

/** Solid Material surface: flat fill in the tint colour, clipped to shape.
 * No blur, no frost, no lens — plain Material You everywhere. */
@Composable
fun Modifier.glass(
    shape: Shape,
    tint: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    touchResponse: Boolean = true,
    swell: Boolean = true,
): Modifier {
    return this.clip(shape).background(tint.copy(alpha = 0.96f))
}

/** A page whose [overlay] (a top bar, floating buttons) sits over its own [content].
 * No glass, no backdrop recording — plain Material You page. */
@Composable
fun GlassPage(modifier: Modifier = Modifier, overlay: @Composable BoxScope.() -> Unit, content: @Composable BoxScope.() -> Unit) {
    val bleed = com.aero.musicplayer.ui.LocalPageBleed.current
    Box(modifier) {
        Box(
            Modifier.fillMaxSize()
                .pageBleed(bleed)
                .background(MaterialTheme.colorScheme.background),
        ) {
            Box(Modifier.fillMaxSize().pageBleedPadding(bleed), content = content)
        }
        TopEdgeFrost(Modifier.align(Alignment.TopCenter).pageBleed(bleed))
        com.aero.musicplayer.ui.theme.SystemBarBackdrops(top = true, bottom = false, modifier = Modifier.pageBleed(bleed))
        overlay()
    }
}

/** Where a finger is on a piece of Liquid Glass, and whether it's down. */
@Stable
internal class LiquidTouch {
    var down by mutableStateOf(false)
    var at by mutableStateOf(Offset.Unspecified)
}

/**
 * Watches touches on the glass without taking them (the buttons on it still get every tap), and
 * swells it toward the finger by [press], 0 at rest to 1 while held. [press] runs on a spring,
 * so letting go sends it a little past rest and back: the glass settles like a drop.
 */
private fun Modifier.liquidTouch(touch: LiquidTouch, swell: Boolean, press: () -> Float): Modifier {
    val tracked = this.pointerInput(touch) {
        awaitEachGesture {
            // The first pass sees the touch before anything on the glass does, and leaves it alone.
            val first = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.pressed } ?: return@awaitEachGesture
            touch.at = first.position
            touch.down = true
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val still = event.changes.firstOrNull { it.pressed }
                if (still == null) break
                touch.at = still.position
            }
            touch.down = false
        }
    }
    // A card that is itself dragged (the mini player) keeps the light under
    // the finger but not the swell: swelling a layer while it is being
    // pulled around draws it past its own face and shaves its corners.
    if (!swell) return tracked
    return tracked.graphicsLayer {
        val p = press()
        if (p == 0f || size.width <= 0f || size.height <= 0f) return@graphicsLayer
        // About 8 dp wider and 5 dp taller at most, whatever the size: a big bar swells no more than a small button.
        scaleX = 1f + minOf(LIQUID_SWELL, 8.dp.toPx() / size.width) * p
        scaleY = 1f + minOf(LIQUID_SWELL, 5.dp.toPx() / size.height) * p
        val at = touch.at
        // Anchored on the side away from the finger, so the glass grows
        // toward the finger and its middle follows it. Anchored at the
        // finger, the growth ran to the far side and the middle drifted
        // against the drag.
        if (at.isSpecified) transformOrigin = TransformOrigin(1f - (at.x / size.width).coerceIn(0f, 1f), 1f - (at.y / size.height).coerceIn(0f, 1f))
    }
}

private const val LIQUID_SWELL = 0.05f

/** A soft pool of light under the finger, as large as the glass, gone when the finger is. */
private fun DrawScope.touchLight(touch: LiquidTouch, press: Float, dark: Boolean) {
    val at = touch.at
    val strength = press.coerceIn(0f, 1f)
    if (strength < 0.01f || at.isUnspecified) return
    drawRect(
        Brush.radialGradient(
            0f to Color.White.copy(alpha = (if (dark) 0.30f else 0.42f) * strength),
            1f to Color.Transparent,
            center = at,
            radius = maxOf(size.width, size.height) * 0.62f,
        ),
    )
}

/** How deep a lens may bend at the edge: [wanted], kept to under half the shape's short side. */
private fun lensDepth(wanted: Float, shortSide: Float): Float = minOf(wanted, shortSide * 0.42f).coerceAtLeast(0f)

/** Solid Material surface instead of the web player's Liquid Glass. */
@Composable
fun Modifier.webLiquidGlass(shape: Shape, film: Color): Modifier {
    return this.glass(shape, tint = film, swell = false)
}

/** The web player's clear film: barely there on a dark theme, a light one on a light theme. */
internal fun webFilm(dark: Boolean): Color = if (dark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.3f)

/** What [webLiquidGlass] draws: solid fill, no blur or lens. */
@Composable
private fun Modifier.webLens(
    backdrop: com.kyant.backdrop.Backdrop,
    shape: Shape,
    film: Color,
    dark: Boolean,
    lite: Boolean,
    overlay: DrawScope.() -> Unit = {},
): Modifier =
    this.glass(shape, tint = film, swell = false)

/** Disabled: app uses pure Material 3 surfaces without a frosted top edge. */
@Composable
fun TopEdgeFrost(modifier: Modifier = Modifier) = Unit

/** Smooth 8-lobed wavy circle (scalloped seal shape) matching the app's expressive icon button style. */
class WavyCircleShape(
    private val lobes: Int = 8,
    private val amplitudeFraction: Float = 0.075f,
) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density,
    ): androidx.compose.ui.graphics.Outline {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = minOf(size.width, size.height) / 2f
        val amp = maxR * amplitudeFraction
        val baseR = maxR - amp
        val path = androidx.compose.ui.graphics.Path()
        val steps = 160
        for (i in 0..steps) {
            val angle = (2.0 * Math.PI * i) / steps
            val r = baseR + amp * kotlin.math.cos(lobes * angle).toFloat()
            val x = cx + r * kotlin.math.cos(angle).toFloat()
            val y = cy + r * kotlin.math.sin(angle).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return androidx.compose.ui.graphics.Outline.Generic(path)
    }
}

val WavyButtonShape: androidx.compose.ui.graphics.Shape = WavyCircleShape()

/** Draws a palette-reactive border following [shape]. */
fun Modifier.wavyBorder(
    color: Color,
    width: Dp = 2.dp,
    shape: androidx.compose.ui.graphics.Shape = WavyButtonShape,
): Modifier = border(width, color, shape)

/** A round glass button holding one icon, as used for back, menu and search. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
    borderColor: Color? = null,
    content: (@Composable () -> Unit)? = null,
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        // The Poster layout's clear glass, as on its pages' buttons.
        modifier = modifier
            .size(size)
            .then(if (posterLayout()) Modifier.posterGlass(shape) else Modifier.glass(shape))
            .then(if (borderColor != null) Modifier.wavyBorder(borderColor, 2.dp, shape) else Modifier),
    ) {
        // Drawn content of its own (the account's photo) says nothing to a screen reader: the
        // button is named for it, once, in its place.
        val named = if (content != null && contentDescription != null) {
            val said = com.aero.musicplayer.i18n.Tr.t(contentDescription)
            Modifier.clearAndSetSemantics { this.contentDescription = said }
        } else Modifier
        Box(named, contentAlignment = Alignment.Center) {
            if (content != null) content() else Icon(icon, contentDescription, Modifier.size(size * 0.46f))
        }
    }
}

@Composable
fun GlassBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    GlassIconButton(
        ImageVector.vectorResource(AppIcons.ArrowBack),
        "Back",
        onClick,
        modifier,
        shape = WavyButtonShape,
        borderColor = MaterialTheme.colorScheme.primary,
    )
}

/**
The glass pill the main pages keep at their top right: 48.dp tall, the playlist
pages' button pill's size, holding plain buttons â€” the account button and
whatever page action rides beside it, like Home's song recogniser. One size
everywhere, so no page's pill differs from another's. Its ends are padded
2.dp: the account button is 44.dp, so a pill holding it alone is
44 + 2 + 2, the pill's own 48 â€” a circle, not an oval â€” and the wider
pills hug their glass just as tight.
 */
@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.foundation.shape.CircleShape,
    borderColor: Color? = null,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    androidx.compose.foundation.layout.Row(
        modifier
            .height(48.dp)
            .glass(shape)
            .then(if (borderColor != null) Modifier.wavyBorder(borderColor, 2.dp, shape) else Modifier)
            .padding(horizontal = 2.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        content = content,
    )
}
/** A page's top: optional glass back button and a large title. Draws under the status bar inset. */
@Composable
fun PageHeader(title: String, onBack: (() -> Unit)? = null, actions: (@Composable () -> Unit)? = null) {
    Column(
        Modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) GlassBackButton(onBack) else Box(Modifier.size(56.dp))
            Box(Modifier.weight(1f))
            actions?.invoke()
        }
        Text(
            title,
            // The Poster layout's titles are heavy and set a little tight, as on its pages.
            style = if (posterLayout()) MaterialTheme.typography.displaySmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Black, letterSpacing = (-0.5).sp)
            else MaterialTheme.typography.displaySmall,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
        )
    }
}

/**
 * What a raised lens over a control bends: the control itself, recorded, over the page's own
 * recording. Made by [rememberLensSource], recorded by [lensSource] and drawn by [raisedLens].
 */
class LensSource internal constructor(internal val layer: com.kyant.backdrop.backdrops.LayerBackdrop, internal val bent: com.kyant.backdrop.Backdrop)

/** Always null: lenses and backdrop recording are disabled in favour of Material 3. */
@Composable
fun rememberLensSource(): LensSource? = null

/** Records this control for a raised lens over it; nothing without a [source]. */
@Composable
fun Modifier.lensSource(source: LensSource?): Modifier = if (source == null) this else this.layerBackdrop(source.layer)

/** A raised piece in [shape]: solid fill, no lens or bend. */
@Composable
fun Modifier.raisedLens(source: LensSource?, shape: Shape, dark: Boolean): Modifier =
    this.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f))


