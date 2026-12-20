/*
 * 白い熊 店 (shiroikuma-mise) fork: the split bar between two panes, as in 白い熊 GNU Jami.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.adaptive.layout.PaneExpansionState
import androidx.compose.material3.adaptive.layout.rememberPaneExpansionState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.aurora.store.mise.LocalMiseUi
import com.aurora.store.mise.MiseUiConfig
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.launch

/**
 * The split between two panes, in the look and grammar of 白い熊 GNU Jami's divider.
 *
 * - A thin accent line marks the split, and a handle (a rounded bar) sits on it halfway down.
 * - **Held** anywhere on the line, the split follows the finger; on the handle a sideways move
 *   drags at once. The phone ticks when the drag starts.
 * - Let go near the left edge, or flicked to the left, the first pane folds away and the handle
 *   waits at the left edge.
 * - **A tap on the handle** folds the first pane away, and a tap on it at the edge brings it
 *   back to where it was.
 * - Position and fold state are remembered per screen ([key]) in the `mise_ui` prefs, so they
 *   travel in the UI page's export.
 *
 * The panes themselves are laid out by the adaptive scaffold; this only feeds its
 * [PaneExpansionState] (returned by [rememberMiseSplitState]) and draws over it. The scaffold's
 * partition spacer must be 0 so that the panes meet at the line.
 */
class MiseSplitState internal constructor(
    private val context: Context,
    private val key: String,
    val expansion: PaneExpansionState
) {
    private val prefs = context.getSharedPreferences(MiseUiConfig.PREFS, Context.MODE_PRIVATE)

    /** Width of the first pane in dp as the user left it; -1 = not set yet. */
    var listDp by mutableIntStateOf(prefs.getInt("split_${key}_list_dp", -1))
    var collapsed by mutableStateOf(prefs.getBoolean("split_${key}_collapsed", false))

    /** Live first-pane width in px while dragging or animating; -1 when at rest. */
    var liveX by mutableFloatStateOf(-1f)

    fun save() {
        prefs.edit()
            .putInt("split_${key}_list_dp", listDp)
            .putBoolean("split_${key}_collapsed", collapsed)
            .apply()
    }
}

@Composable
fun rememberMiseSplitState(key: String): MiseSplitState {
    val context = LocalContext.current
    val expansion = rememberPaneExpansionState()
    return remember(key, expansion) { MiseSplitState(context.applicationContext, key, expansion) }
}

/**
 * Wraps a two-pane scaffold. [twoPanes] says whether both panes are shown side by side right
 * now; otherwise the wrapper does nothing at all.
 */
@Composable
fun MiseSplit(
    state: MiseSplitState,
    twoPanes: Boolean,
    forceOpen: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val accent = Color(LocalMiseUi.current.accentColor)
    val scope = rememberCoroutineScope()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val active = twoPanes && !rtl
    val forced by rememberUpdatedState(forceOpen)

    /** Folded as the user left it, unless the screen needs the first pane right now. */
    fun folded(): Boolean = state.collapsed && !forced

    val grabHalf = with(density) { 20.dp.toPx() }
    val minList = with(density) { 160.dp.toPx() }
    val minDetail = with(density) { 300.dp.toPx() }
    val collapseBelow = with(density) { 96.dp.toPx() }
    val flingVelocity = with(density) { 1200.dp.toPx() }
    val handleW = with(density) { 6.dp.toPx() }
    val handleH = with(density) { 72.dp.toPx() }
    val lineW = with(density) { 1.25.dp.toPx() }
    val statusTop = WindowInsets.statusBars.getTop(density).toFloat()
    val imeBottom = WindowInsets.ime.getBottom(density).toFloat()

    var width by remember { mutableIntStateOf(0) }
    var height by remember { mutableIntStateOf(0) }

    fun maxList(): Float = max(width - minDetail, minList)

    /** The resting width of the first pane in px. */
    fun restingX(): Float = when {
        folded() -> 0f
        state.listDp < 0 -> (width * 0.42f).coerceIn(minList, maxList())
        else -> (state.listDp * density.density).coerceIn(minList, maxList())
    }

    fun dividerX(): Float = if (state.liveX >= 0f) state.liveX else restingX()
    /** Halfway down the part the keyboard leaves free. */
    fun handleCy(): Float = (statusTop + max(height - imeBottom, statusTop + handleH)) / 2f

    // Feed the scaffold: the live position while dragging, the resting one otherwise. Read here,
    // in composition, so that every move recomposes this wrapper (and only it).
    val firstPane = if (active && width > 0) dividerX().coerceIn(0f, maxList()).toInt() else -1
    val fed = remember { intArrayOf(-1) }
    SideEffect {
        // Only on a change: every call writes the scaffold's state and lays it out again.
        if (firstPane >= 0 && firstPane != fed[0]) {
            fed[0] = firstPane
            state.expansion.setFirstPaneWidth(firstPane)
        }
    }

    val anim = remember { Animatable(0f) }

    /** Folds the first pane away, or brings it back out, sliding. */
    fun toggle() {
        if (forced) return
        val from = dividerX()
        val folding = !state.collapsed
        state.collapsed = folding
        state.save()
        val to = restingX()
        scope.launch {
            anim.snapTo(from)
            state.liveX = from
            anim.animateTo(to, tween(220)) { state.liveX = value }
            state.liveX = -1f
        }
    }

    fun inHandleZone(p: Offset): Boolean {
        val cx = if (folded()) 0f else dividerX()
        val reach = if (folded()) grabHalf * 2 else grabHalf
        return abs(p.x - cx) <= reach && abs(p.y - handleCy()) <= handleH / 2 + grabHalf
    }

    fun inGrabZone(p: Offset): Boolean =
        if (folded()) inHandleZone(p) else abs(p.x - dividerX()) <= grabHalf

    val currentActive by rememberUpdatedState(active)

    val gestures = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!currentActive || anim.isRunning || !inGrabZone(down.position)) return@awaitEachGesture
            val onHandle = inHandleZone(down.position)
            // The zone is ours: the panes underneath do not see this touch.
            down.consume()
            val tracker = VelocityTracker()
            tracker.addPointerInputChange(down)
            val slop = viewConfiguration.touchSlop

            // 0 = released (tap), 1 = drag, 2 = moved away (not ours)
            val outcome = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var r = -1
                while (r < 0) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val c = ev.changes.firstOrNull { it.id == down.id }
                    val d = c?.let { it.position - down.position }
                    r = when {
                        c == null || d == null -> 2
                        !c.pressed -> { c.consume(); 0 }
                        onHandle && abs(d.x) > slop && abs(d.x) > abs(d.y) -> {
                            c.consume()
                            tracker.addPointerInputChange(c)
                            1
                        }
                        abs(d.x) > slop || abs(d.y) > slop -> 2
                        else -> { c.consume(); -1 }
                    }
                }
                r
            } ?: 1 // held long enough: the drag starts

            when (outcome) {
                0 -> if (onHandle) toggle()
                1 -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    state.liveX = dividerX()
                    var released = false
                    while (!released) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                        ev.changes.forEach { it.consume() }
                        tracker.addPointerInputChange(c)
                        if (!c.pressed) {
                            released = true
                        } else {
                            state.liveX = c.position.x.coerceIn(0f, maxList())
                        }
                    }
                    val x = state.liveX
                    val vx = tracker.calculateVelocity().x
                    if (released) {
                        if (!forced && (x < collapseBelow || (vx < -flingVelocity && x < width / 2f))) {
                            state.collapsed = true
                        } else {
                            state.collapsed = false
                            state.listDp = (x.coerceIn(minList, maxList()) / density.density).toInt()
                        }
                        state.save()
                    }
                    state.liveX = -1f
                }
            }
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { width = it.width; height = it.height }
            .then(if (active) gestures else Modifier)
            .then(
                if (active && folded() && state.liveX < 0f) {
                    Modifier.systemGestureExclusion {
                        val cy = handleCy()
                        Rect(0f, cy - handleH, grabHalf * 2, cy + handleH)
                    }
                } else {
                    Modifier
                }
            )
            .drawWithContent {
                drawContent()
                if (!active) return@drawWithContent
                val x = dividerX()
                val folded = x <= 0.5f
                if (!folded) {
                    drawRect(
                        color = accent,
                        topLeft = Offset(x - lineW / 2, statusTop),
                        size = Size(lineW, size.height - statusTop)
                    )
                }
                // The handle rides the line; while the first pane is away it waits at the edge.
                val cx = if (folded) handleW else x
                val left = max(cx - handleW / 2, handleW / 2)
                val cy = handleCy()
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(left, cy - handleH / 2),
                    size = Size(handleW, handleH),
                    cornerRadius = CornerRadius(handleW / 2, handleW / 2)
                )
            }
    ) {
        content()
    }
}
