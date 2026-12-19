package com.aero.musicplayer.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Curated 60/30/10 color palette:
 * - [main] (60%): primary app background and main surfaces
 * - [secondary] (30%): ink, typography, icons, structural contrast
 * - [loud] (10%): primary accent, highlights, CTAs, active controls
 */
data class AeroPalette(
    val id: String,
    val name: String,
    val alias: String,
    val main: Color,
    val secondary: Color,
    val loud: Color,
) {
    val isDark: Boolean get() = main.luminance() < 0.35f

    /** Builds a cohesive Material 3 [ColorScheme] preserving the 60/30/10 balance. */
    fun toColorScheme(): ColorScheme {
        val dark = isDark
        val onLoud = if (loud.luminance() > 0.45f) Color(0xFF141414) else Color(0xFFFFFFFF)
        val onSecondary = if (secondary.luminance() > 0.45f) Color(0xFF141414) else Color(0xFFFFFFFF)
        val ink = ensureContrast(secondary, main)
        val mutedInk = lerp(ink, main, 0.32f)
        val surfaceLow = lerp(main, secondary, if (dark) 0.12f else 0.12f)
        val surfaceMid = lerp(main, secondary, if (dark) 0.20f else 0.22f)
        val surfaceHigh = lerp(main, secondary, if (dark) 0.28f else 0.30f)
        val surfaceHighest = lerp(main, secondary, if (dark) 0.36f else 0.38f)
        val primaryContainer = lerp(main, loud, if (dark) 0.28f else 0.22f)
        val onPrimaryContainer = ensureContrast(if (dark) Color.White else ink, primaryContainer)
        val secondaryContainer = lerp(main, secondary, if (dark) 0.20f else 0.14f)
        val onSecondaryContainer = ensureContrast(ink, secondaryContainer)
        val outline = lerp(main, ink, 0.35f)
        val outlineVariant = lerp(main, ink, 0.18f)

        return if (dark) {
            darkColorScheme(
                primary = loud,
                onPrimary = onLoud,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                tertiary = loud,
                onTertiary = onLoud,
                tertiaryContainer = primaryContainer,
                onTertiaryContainer = onPrimaryContainer,
                background = main,
                onBackground = ink,
                surface = main,
                onSurface = ink,
                surfaceVariant = surfaceMid,
                onSurfaceVariant = mutedInk,
                surfaceContainerLowest = main,
                surfaceContainerLow = surfaceLow,
                surfaceContainer = surfaceMid,
                surfaceContainerHigh = surfaceHigh,
                surfaceContainerHighest = surfaceHighest,
                outline = outline,
                outlineVariant = outlineVariant,
                inverseSurface = ink,
                inverseOnSurface = main,
                inversePrimary = loud,
            )
        } else {
            lightColorScheme(
                primary = loud,
                onPrimary = onLoud,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                tertiary = loud,
                onTertiary = onLoud,
                tertiaryContainer = primaryContainer,
                onTertiaryContainer = onPrimaryContainer,
                background = main,
                onBackground = ink,
                surface = main,
                onSurface = ink,
                surfaceVariant = surfaceMid,
                onSurfaceVariant = mutedInk,
                surfaceContainerLowest = main,
                surfaceContainerLow = surfaceLow,
                surfaceContainer = surfaceMid,
                surfaceContainerHigh = surfaceHigh,
                surfaceContainerHighest = surfaceHighest,
                outline = outline,
                outlineVariant = outlineVariant,
                inverseSurface = ink,
                inverseOnSurface = main,
                inversePrimary = loud,
            )
        }
    }
}

/** Ensures readable contrast when secondary ink sits directly on top of [main]. */
private fun ensureContrast(fg: Color, bg: Color): Color {
    val bgLum = bg.luminance()
    val fgLum = fg.luminance()
    val ratio = (maxOf(fgLum, bgLum) + 0.05f) / (minOf(fgLum, bgLum) + 0.05f)
    if (ratio >= 3.2f) return fg
    val target = if (bgLum < 0.35f) Color(0xFFF5F5F5) else Color(0xFF141414)
    return lerp(fg, target, 0.72f)
}

/** The 10 curated 60/30/10 palettes that shuffle automatically every hour. */
val AERO_PALETTES: List<AeroPalette> = listOf(
    AeroPalette("ricotta", "Ricotta Cream", "PaletteRicotta", Color(0xFFE8E0D4), Color(0xFF1B3350), Color(0xFFF03A2A)),
    AeroPalette("raven", "Raven Teal", "PaletteRaven", Color(0xFF1B2B2D), Color(0xFF9FB3AB), Color(0xFFFF8A1F)),
    AeroPalette("butterscotch", "Butterscotch Gold", "PaletteButterscotch", Color(0xFFCCAC6B), Color(0xFF1E1F24), Color(0xFF2448FF)),
    AeroPalette("storm", "Storm Grey", "PaletteStorm", Color(0xFF4A5058), Color(0xFF1C1D20), Color(0xFFFF5F00)),
    AeroPalette("desert", "Desert Sand", "PaletteDesert", Color(0xFFCEBEA4), Color(0xFF5B5E3C), Color(0xFFFFD21F)),
    AeroPalette("oat", "Oat Milk", "PaletteOat", Color(0xFFE5DDD0), Color(0xFF1D4A35), Color(0xFFF2462E)),
    AeroPalette("midnight", "Midnight Navy", "PaletteMidnight", Color(0xFF1A233A), Color(0xFFADC7E9), Color(0xFFFFC20D)),
    AeroPalette("blush", "Blush Pink", "PaletteBlush", Color(0xFFE0BEC2), Color(0xFF2A2A2F), Color(0xFF22E3A2)),
    AeroPalette("tapioca", "Tapioca Cream", "PaletteTapioca", Color(0xFFE4D9C4), Color(0xFF1B4332), Color(0xFFFF2E88)),
    AeroPalette("lido", "Lido Turquoise", "PaletteLido", Color(0xFF5EA3A0), Color(0xFF15171D), Color(0xFFFFD60A)),
)

/**
 * Manages the hourly shuffled rotation through [AERO_PALETTES].
 * Uses a shuffled bag order so every palette shows once before repeating.
 */
object HourlyPaletteStore {
    private const val PREFS = "hourly_palette"
    private const val K_INDEX = "active_index"
    private const val K_ORDER = "shuffle_order"
    private const val K_CURSOR = "shuffle_cursor"
    private const val K_UPDATED_AT = "updated_at"
    private const val K_APPLIED_ALIAS = "applied_alias"
    const val ROTATION_MS: Long = 60L * 60L * 1000L

    private var prefs: SharedPreferences? = null
    private val _activeIndex = MutableStateFlow(0)
    val activeIndex: StateFlow<Int> = _activeIndex.asStateFlow()

    val current: AeroPalette
        get() = AERO_PALETTES[_activeIndex.value.coerceIn(AERO_PALETTES.indices)]

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        if (!p.contains(K_ORDER)) {
            val freshOrder = AERO_PALETTES.indices.shuffled()
            val first = freshOrder.first()
            p.edit {
                putString(K_ORDER, freshOrder.joinToString(","))
                putInt(K_CURSOR, 0)
                putInt(K_INDEX, first)
                putLong(K_UPDATED_AT, System.currentTimeMillis())
            }
            _activeIndex.value = first
        } else {
            _activeIndex.value = p.getInt(K_INDEX, 0).coerceIn(AERO_PALETTES.indices)
            checkAndRotate()
        }
    }

    /** Advances to the next shuffled palette if at least 1 hour has passed. */
    fun checkAndRotate(now: Long = System.currentTimeMillis()): Boolean {
        val p = prefs ?: return false
        val last = p.getLong(K_UPDATED_AT, 0L)
        if (now - last < ROTATION_MS) return false
        advance(p, now)
        return true
    }

    /** Immediately shuffles to the next palette in the cycle (for manual shuffle/preview). */
    fun shuffleNow(now: Long = System.currentTimeMillis()) {
        val p = prefs ?: return
        advance(p, now)
    }

    private fun advance(p: SharedPreferences, now: Long) {
        val currentIdx = _activeIndex.value.coerceIn(AERO_PALETTES.indices)
        val savedOrder = p.getString(K_ORDER, null)
            ?.split(',')
            ?.mapNotNull { it.toIntOrNull() }
            ?.filter { it in AERO_PALETTES.indices }
            ?.takeIf { it.size == AERO_PALETTES.size }
            ?: AERO_PALETTES.indices.shuffled()
        var nextCursor = p.getInt(K_CURSOR, 0) + 1
        val order = if (nextCursor >= savedOrder.size) {
            nextCursor = 0
            val reshuffled = AERO_PALETTES.indices.shuffled().toMutableList()
            if (reshuffled.first() == currentIdx && reshuffled.size > 1) {
                val swap = reshuffled[1]
                reshuffled[1] = reshuffled[0]
                reshuffled[0] = swap
            }
            reshuffled
        } else {
            savedOrder
        }
        val nextIndex = order[nextCursor]
        p.edit {
            putString(K_ORDER, order.joinToString(","))
            putInt(K_CURSOR, nextCursor)
            putInt(K_INDEX, nextIndex)
            putLong(K_UPDATED_AT, now)
        }
        _activeIndex.value = nextIndex
    }

    /**
     * Enables the `<activity-alias>` matching the active palette's main color
     * (or Classic when [enabled] is false). Call from `onStop()` so launchers
     * don't force-close the app while the user is actively interacting with it.
     */
    fun syncAppIcon(context: Context, enabled: Boolean) {
        val p = prefs ?: context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val targetAlias = if (enabled) current.alias else "Classic"
        val previousAlias = p.getString(K_APPLIED_ALIAS, "Classic")
        if (targetAlias == previousAlias) return
        val pm = context.packageManager
        val pkg = context.packageName
        val allAliases = listOf("Classic") + AERO_PALETTES.map { it.alias }
        runCatching {
            pm.setComponentEnabledSetting(
                ComponentName(pkg, "$pkg.icon.$targetAlias"),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            allAliases.filter { it != targetAlias }.forEach { alias ->
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, "$pkg.icon.$alias"),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
            p.edit { putString(K_APPLIED_ALIAS, targetAlias) }
        }
    }
}
