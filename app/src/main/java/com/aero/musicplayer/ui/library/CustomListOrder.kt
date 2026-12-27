package com.aero.musicplayer.ui.library

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.edit
import com.aero.musicplayer.ui.components.rememberHaptics
import com.aero.musicplayer.ui.theme.AppIcons
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Persists user-dragged custom song order per local list (Liked Music, Downloads)
 * without modifying YouTube Music sync or downloaded files.
 */
object CustomListOrder {
    private const val PREFS = "custom_list_order"
    private const val SEP = ","

    const val KEY_LIKED = "liked"
    const val KEY_DOWNLOADS = "downloads"

    private val _orders = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val orders: StateFlow<Map<String, List<String>>> = _orders.asStateFlow()

    fun ensureLoaded(context: Context, listKey: String): List<String> {
        _orders.value[listKey]?.let { return it }
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(listKey, null)
        val parsed = raw?.split(SEP)?.filter { it.isNotBlank() }.orEmpty()
        _orders.value = _orders.value + (listKey to parsed)
        return parsed
    }

    fun save(context: Context, listKey: String, ids: List<String>) {
        val clean = ids.filter { it.isNotBlank() }.distinct()
        _orders.value = _orders.value + (listKey to clean)
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString(listKey, clean.joinToString(SEP))
        }
    }

    /**
     * Applies [savedIds] to [items]:
     * - If [savedIds] is empty, returns [items] untouched.
     * - New items not yet in [savedIds] appear first (preserving their original relative order).
     * - Existing items follow [savedIds] order; removed items are ignored automatically.
     */
    fun <T> apply(items: List<T>, keyOf: (T) -> String, savedIds: List<String>): List<T> {
        if (savedIds.isEmpty() || items.size <= 1) return items
        val rank = HashMap<String, Int>(savedIds.size * 2)
        savedIds.forEachIndexed { i, id -> rank.putIfAbsent(id, i) }
        val fresh = ArrayList<T>()
        val kept = ArrayList<T>()
        for (item in items) {
            if (keyOf(item) in rank) kept.add(item) else fresh.add(item)
        }
        kept.sortBy { rank[keyOf(it)] ?: Int.MAX_VALUE }
        return if (fresh.isEmpty()) kept else fresh + kept
    }
}

/**
 * Reusable drag-to-reorder controller modeled on the player queue's drag interaction.
 * Triggered from the drag handle so row long-press menus and swipe-to-queue keep working.
 */
class ListDragReorderState internal constructor(
    private val listState: LazyListState,
    private val defaultRowPx: Float,
    private val edgePx: Float,
    private val maxSpeed: Float,
    private val onTick: () -> Unit,
    private val onPress: () -> Unit,
    private val settleScope: kotlinx.coroutines.CoroutineScope,
    private val onCommitState: () -> (List<String>) -> Unit,
    private val currentIdsState: () -> List<String>,
) {
    val order = mutableStateListOf<String>()
    var draggingKey by mutableStateOf<String?>(null)
        private set
    var dragOffset by mutableFloatStateOf(0f)
        private set
    var settlingKey by mutableStateOf<String?>(null)
        private set
    val settle = Animatable(0f)

    private var dragStartOrder: List<String> = emptyList()
    private var measuredRowPx: Float = defaultRowPx

    internal fun sync(ids: List<String>) {
        if (draggingKey == null) {
            if (order.size != ids.size || order != ids) {
                order.clear()
                order.addAll(ids)
            }
        }
    }

    internal fun rowHeightPx(key: String): Float {
        val visible = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }
        return visible?.size?.toFloat()?.takeIf { it > 0f } ?: measuredRowPx.takeIf { it > 0f } ?: defaultRowPx
    }

    internal fun stepThrough(key: String) {
        val at = order.indexOf(key)
        if (at < 0) return
        val rowPx = rowHeightPx(key)
        val steps = (dragOffset / rowPx).roundToInt()
        val target = (at + steps).coerceIn(0, order.lastIndex)
        if (target != at) {
            // Keep scroll position anchored by index rather than drifting with the dragged item's key.
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
            order.add(target, order.removeAt(at))
            dragOffset -= (target - at) * rowPx
            onTick()
        }
    }

    internal suspend fun autoScrollLoop() {
        val held = draggingKey ?: return
        var last = 0L
        while (draggingKey == held) {
            val now = withFrameNanos { it }
            val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
            last = now
            val info = listState.layoutInfo
            val row = info.visibleItemsInfo.firstOrNull { it.key == held } ?: continue
            val top = row.offset + dragOffset
            val bottom = top + row.size
            val start = info.viewportStartOffset.toFloat()
            val end = info.viewportEndOffset.toFloat()
            val speed = when {
                top < start + edgePx -> -maxSpeed * ((start + edgePx - top) / edgePx).coerceIn(0f, 1f)
                bottom > end - edgePx -> maxSpeed * ((bottom - (end - edgePx)) / edgePx).coerceIn(0f, 1f)
                else -> 0f
            }
            if (speed == 0f || dt == 0f) continue
            val moved = listState.scrollBy(speed * dt)
            if (moved != 0f) {
                dragOffset += moved
                stepThrough(held)
            }
        }
    }

    fun rowModifier(key: String): Modifier {
        val held = draggingKey == key
        val settling = settlingKey == key && !held
        return Modifier
            .zIndex(if (held) 2f else if (settling) 1f else 0f)
            .graphicsLayer {
                translationY = when {
                    held -> dragOffset
                    settling -> settle.value
                    else -> 0f
                }
                if (held) {
                    scaleX = 1.03f
                    scaleY = 1.03f
                }
            }
    }

    fun dragModifier(key: String): Modifier = Modifier.pointerInput(key) {
        detectDragGesturesAfterLongPress(
            onDragStart = {
                measuredRowPx = rowHeightPx(key)
                onPress()
                draggingKey = key
                dragStartOrder = order.toList()
                dragOffset = 0f
            },
            onDragEnd = {
                val dropped = order.toList()
                if (dropped != dragStartOrder && dropped.isNotEmpty()) {
                    onCommitState().invoke(dropped)
                } else {
                    val current = currentIdsState()
                    if (order.toList() != current) {
                        order.clear()
                        order.addAll(current)
                    }
                }
                val left = dragOffset
                if (left != 0f) settlingKey = key
                draggingKey = null
                dragOffset = 0f
                if (left != 0f) {
                    settleScope.launch(start = CoroutineStart.UNDISPATCHED) {
                        settle.snapTo(left)
                        settlingKey = key
                        try {
                            settle.animateTo(0f, spring(dampingRatio = 1f, stiffness = 700f))
                        } finally {
                            if (settlingKey == key) settlingKey = null
                        }
                    }
                }
            },
            onDragCancel = {
                val current = currentIdsState()
                order.clear()
                order.addAll(current)
                draggingKey = null
                dragOffset = 0f
            },
            onDrag = { change, amount ->
                change.consume()
                dragOffset += amount.y
                stepThrough(key)
            },
        )
    }
}

@Composable
fun rememberListDragReorder(
    listState: LazyListState,
    ids: List<String>,
    onCommit: (List<String>) -> Unit,
): ListDragReorderState {
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val defaultRowPx = with(density) { 68.dp.toPx() }
    val edgePx = with(density) { 80.dp.toPx() }
    val maxSpeed = with(density) { 1400.dp.toPx() }
    val settleScope = rememberCoroutineScope()
    val currentIds by rememberUpdatedState(ids)
    val currentOnCommit by rememberUpdatedState(onCommit)

    val state = remember(listState) {
        ListDragReorderState(
            listState = listState,
            defaultRowPx = defaultRowPx,
            edgePx = edgePx,
            maxSpeed = maxSpeed,
            onTick = { haptics.tick() },
            onPress = { haptics.press() },
            settleScope = settleScope,
            onCommitState = { currentOnCommit },
            currentIdsState = { currentIds },
        )
    }

    LaunchedEffect(ids) {
        state.sync(ids)
    }
    LaunchedEffect(state.draggingKey) {
        state.autoScrollLoop()
    }
    return state
}

/** Touch-friendly drag handle placed beside the artwork (never replacing it). */
@Composable
fun ListDragHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(start = 8.dp)
            .width(36.dp)
            .height(56.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(AppIcons.DragHandle),
            contentDescription = "Drag to reorder",
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
