/*
 * 白い熊 店 (shiroikuma-mise) fork: the one look of every list that is narrowed.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.composable

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.aurora.store.R
import com.aurora.store.mise.ColorSlot
import com.aurora.store.mise.FilterMeasure
import com.aurora.store.mise.LocalMiseUi
import com.aurora.store.mise.MiseUiState
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

/*
 * The one look of every list that is narrowed — the black-yellow skill, “Filters” (settled
 * 2026-12-15), ported from 白い熊 車's SkFilterHead. Used on Installed apps, the blacklist manager,
 * Downloads and Search (白い熊, 2026-12-20: “Yes to all.”).
 *
 * From the top: [MiseFilterSearchField] (the count “found / total” inside it, a small ✕ that clears
 * every filter while one is on, and the screen's ⋮); [MiseFilterShareBar] (a tap chooses a state, a
 * tap on the chosen one goes back to “All”, held it shows the state's name and count);
 * [MiseFilterRow] (族, only what is on as tokens with ✕ — or the pinned filters as thin chips —
 * and the fold button with the number of things that are on); [MiseFilterFoldUnder], in place
 * under the row, one line per group, “All” / “Less”, “Clear”, open until folded. Filtering is live:
 * there is no Apply.
 *
 * Dragging ([MiseFilterHeadState]): held and carried, a chip moves; held and let go, it says what
 * it does. In the fold-under a chip moves only within its own group, group lines move by their
 * heading; carried up into the row, a filter is pinned, carried back down, unpinned. Fixed: “All”
 * first, “Sort by” last. Order and pins per screen in the `mise_ui` store, so they travel in the
 * UI page's export. Measures and colours are the UI page's section “Filters”.
 */

/** One filter: a chip in the fold-under, a token in the row when it is on. */
data class MiseFilterItem(
    val key: String,
    val label: String,
    val color: Color,
    @param:DrawableRes val icon: Int? = null,
    val count: Int? = null,
    val on: Boolean = false,
    /** “All”: stays first in its group, cannot be pinned. */
    val fixed: Boolean = false,
    /** What it does, in a sentence — said when it is held and let go. */
    val note: String? = null,
    val onToggle: () -> Unit
)

/** One line of the fold-under: a heading in the group's colour, then its chips. */
data class MiseFilterGroup(
    val key: String,
    val name: String,
    val color: Color,
    @param:DrawableRes val icon: Int,
    val items: List<MiseFilterItem>
)

/** One exclusive state, a segment of the share bar. */
data class MiseFilterState(
    val key: String,
    val label: String,
    val color: Color,
    @param:DrawableRes val icon: Int,
    val count: Int
)

/**
 * The order of a head's groups and chips, and its pins, per screen, in [MiseUiState.filterLayout]:
 * `{"<screen>": {"g": [group keys], "i": {"<group>": [item keys]}, "p": [pinned item keys]}}`.
 * Keys that no longer exist are ignored, new ones follow in their built-in order.
 */
object MiseFilterLayout {
    /** The key of the group that always stays last. */
    const val LAST_GROUP = "sort"

    data class Screen(
        val groups: List<String> = emptyList(),
        val items: Map<String, List<String>> = emptyMap(),
        val pins: List<String> = emptyList(),
        /** Whether pins were ever stored — an empty list then means “none”, not “the default”. */
        val stored: Boolean = false
    )

    private fun list(a: JSONArray?): List<String> =
        if (a == null) emptyList() else List(a.length()) { a.optString(it) }.filter { it.isNotEmpty() }

    fun read(encoded: String, screen: String): Screen = runCatching {
        if (encoded.isBlank()) return Screen()
        val o = JSONObject(encoded).optJSONObject(screen) ?: return Screen()
        val i = o.optJSONObject("i")
        val items = i?.keys()?.asSequence()?.associateWith { list(i.optJSONArray(it)) }.orEmpty()
        Screen(list(o.optJSONArray("g")), items, list(o.optJSONArray("p")), stored = true)
    }.getOrDefault(Screen())

    fun write(encoded: String, screen: String, layout: Screen): String {
        val root = runCatching { JSONObject(encoded) }.getOrDefault(JSONObject())
        val i = JSONObject().apply { layout.items.forEach { (k, v) -> put(k, JSONArray(v)) } }
        root.put(
            screen,
            JSONObject().put("g", JSONArray(layout.groups)).put("i", i).put("p", JSONArray(layout.pins))
        )
        return root.toString()
    }

    /** [items] in the stored [order]: known ones first as stored, the rest in their own order. */
    fun <T> arrange(
        items: List<T>,
        order: List<String>,
        key: (T) -> String,
        fixedFirst: (T) -> Boolean = { false },
        fixedLast: (T) -> Boolean = { false }
    ): List<T> {
        val byKey = items.associateBy(key)
        val head = items.filter(fixedFirst)
        val tail = items.filter(fixedLast)
        val free = items.filter { !fixedFirst(it) && !fixedLast(it) }
        val stored = order.mapNotNull { byKey[it] }.filter { it in free }.distinct()
        return head + stored + free.filter { it !in stored } + tail
    }

    /** [list] with [key] moved to [index] (counted in the list without it). */
    fun moved(list: List<String>, key: String, index: Int): List<String> {
        val rest = list.filter { it != key }
        val at = index.coerceIn(0, rest.size)
        return rest.subList(0, at) + key + rest.subList(at, rest.size)
    }
}

/** The measures of the head, from the UI page. */
private class Measures(ui: MiseUiState) {
    val thick: Dp = (ui.measureOf(FilterMeasure.FRAME_ON) / 100f).dp
    val thin: Dp = (ui.measureOf(FilterMeasure.FRAME_OFF) / 100f).dp
    val glow: Float = ui.measureOf(FilterMeasure.GLOW) / 100f
    val bar: Dp = ui.measureOf(FilterMeasure.BAR).dp
    val barChosen: Dp = ui.measureOf(FilterMeasure.BAR_CHOSEN).dp
    val dim: Float = ui.measureOf(FilterMeasure.DIM) / 100f
    val badge: Dp = ui.measureOf(FilterMeasure.BADGE).dp
    val chip: Dp = ui.measureOf(FilterMeasure.CHIP).dp
    val panel: Dp = ui.measureOf(FilterMeasure.PANEL_RADIUS).dp
}

@Composable
private fun measures(): Measures = Measures(LocalMiseUi.current)

@Composable
private fun role(slot: ColorSlot): Color = Color(LocalMiseUi.current.colorOf(slot))

/** The colour of [slot], for the screens that build their filters. */
@Composable
fun miseFilterColor(slot: ColorSlot): Color = role(slot)

/** The soft light round something chosen: three strokes, fading outwards. */
private fun Modifier.glow(color: Color, on: Boolean, corner: Dp, strength: Float): Modifier =
    if (!on || strength <= 0f) {
        this
    } else {
        drawBehind {
            val r = corner.toPx()
            for ((i, alpha) in listOf(0.30f, 0.16f, 0.07f).withIndex()) {
                val grow = (i + 1) * 2.5.dp.toPx()
                drawRoundRect(
                    color = color.copy(alpha = (alpha * strength).coerceIn(0f, 1f)),
                    topLeft = Offset(-grow, -grow),
                    size = Size(size.width + 2 * grow, size.height + 2 * grow),
                    cornerRadius = CornerRadius(r + grow, r + grow),
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }
    }

private fun dim(color: Color, factor: Float) =
    Color(color.red * factor, color.green * factor, color.blue * factor, color.alpha)

private const val ZONE_ROW = "\u0000row"
private const val ZONE_HEADING = "\u0000heading"

/** A head's state: the fold-under, the layout, and a drag in progress. */
class MiseFilterHeadState internal constructor(val screen: String, private val ui: MiseUiState) {
    var open by mutableStateOf(ui.filterFlag("open", screen))
        private set
    var wide by mutableStateOf(ui.filterFlag("wide", screen))
        private set

    fun toggle() {
        open = !open
        ui.updateFilterFlag("open", screen, open)
    }

    fun setWideTo(value: Boolean) {
        wide = value
        ui.updateFilterFlag("wide", screen, value)
    }

    internal var layout by mutableStateOf(MiseFilterLayout.read(ui.filterLayout, screen))

    internal var dragKey by mutableStateOf<String?>(null)
    internal var dragZone by mutableStateOf<String?>(null)
    internal var pointer by mutableStateOf(Offset.Zero)
    private var startPointer = Offset.Zero
    internal var ghost by mutableStateOf<MiseFilterItem?>(null)
    internal var ghostHeading by mutableStateOf<MiseFilterGroup?>(null)
    internal val bounds = mutableStateMapOf<String, Rect>()
    internal var rowBounds by mutableStateOf(Rect.Zero)
    internal var help by mutableStateOf<MiseFilterItem?>(null)
    internal var helpHeading by mutableStateOf<MiseFilterGroup?>(null)
    internal val shownItems = mutableMapOf<String, List<String>>()
    internal var shownGroups: List<String> = emptyList()
    internal val fixedKeys = mutableMapOf<String, Set<String>>()

    internal fun boundsKey(zone: String, key: String) = "$zone|$key"
    private fun isFixed(zone: String, key: String) = key in (fixedKeys[zone] ?: emptySet())

    internal fun start(
        zone: String,
        key: String,
        localOffset: Offset,
        item: MiseFilterItem?,
        heading: MiseFilterGroup?
    ) {
        val b = bounds[boundsKey(zone, key)] ?: return
        dragZone = zone
        dragKey = key
        pointer = b.topLeft + localOffset
        startPointer = pointer
        ghost = item
        ghostHeading = heading
    }

    internal fun move(by: Offset) {
        val key = dragKey ?: return
        val zone = dragZone ?: return
        pointer += by
        when (zone) {
            ZONE_HEADING -> {
                val order = shownGroups.filter { it != MiseFilterLayout.LAST_GROUP }
                val others = order.filter { it != key }
                val index = others.count { other ->
                    (bounds[boundsKey(ZONE_HEADING, other)]?.center?.y ?: Float.MAX_VALUE) < pointer.y
                }
                val next = MiseFilterLayout.moved(order, key, index)
                if (next != layout.groups) layout = layout.copy(groups = next)
            }

            ZONE_ROW -> {
                if (!rowBounds.inflate(24f).contains(pointer)) return
                val others = pins.filter { it != key }
                val index = others.count { other ->
                    (bounds[boundsKey(ZONE_ROW, other)]?.center?.x ?: Float.MAX_VALUE) < pointer.x
                }
                val next = MiseFilterLayout.moved(pins, key, index)
                if (next != layout.pins) layout = layout.copy(pins = next, stored = true)
            }

            else -> {
                // Within its own group only: the others make room under the finger.
                if (rowBounds.contains(pointer)) return
                val order = shownItems[zone] ?: return
                val movable = order.filter { k ->
                    k != key && bounds[boundsKey(zone, k)] != null && !isFixed(zone, k)
                }
                val index = movable.count { other ->
                    val c = bounds[boundsKey(zone, other)]!!
                    c.bottom < pointer.y || (c.top <= pointer.y && c.center.x < pointer.x)
                }
                val free = order.filter { !isFixed(zone, it) }
                val next = MiseFilterLayout.moved(free, key, index)
                if (next != MiseFilterLayout.arrange(free, layout.items[zone].orEmpty(), { it })) {
                    layout = layout.copy(items = layout.items + (zone to next))
                }
            }
        }
    }

    internal fun end(density: Float) {
        val key = dragKey ?: return
        val zone = dragZone ?: return
        val moved = (pointer - startPointer).getDistance() > 12f * density
        if (!moved) {
            if (zone == ZONE_HEADING) helpHeading = ghostHeading else help = ghost
        } else {
            when (zone) {
                ZONE_ROW -> if (!rowBounds.inflate(24f * density).contains(pointer)) {
                    layout = layout.copy(pins = pins - key, stored = true)
                }

                ZONE_HEADING -> Unit

                else -> if (rowBounds.inflate(12f * density).contains(pointer) && ghost?.fixed != true) {
                    val others = pins.filter { it != key }
                    val index = others.count { other ->
                        (bounds[boundsKey(ZONE_ROW, other)]?.center?.x ?: Float.MAX_VALUE) < pointer.x
                    }
                    layout = layout.copy(pins = MiseFilterLayout.moved(pins, key, index), stored = true)
                }
            }
        }
        dragKey = null
        dragZone = null
        ghost = null
        ghostHeading = null
        if (moved) ui.updateFilterLayout(MiseFilterLayout.write(ui.filterLayout, screen, layout))
    }

    internal fun cancel() {
        dragKey = null
        dragZone = null
        ghost = null
        ghostHeading = null
        layout = MiseFilterLayout.read(ui.filterLayout, screen)
    }

    /** Pick up a reset or an import made elsewhere. */
    internal fun reload(encoded: String) {
        if (dragKey == null) layout = MiseFilterLayout.read(encoded, screen)
    }

    /** The default pins of the screen, until 白い熊 pins something else. */
    internal var defaultPins: List<String> = emptyList()
    internal val pins: List<String> get() = if (layout.stored) layout.pins else defaultPins
}

/**
 * The head's state for [screen]: fold-under, order and pins, drag. [defaultPins]: the chips
 * pinned until something else is.
 */
@Composable
fun rememberMiseFilterHead(screen: String, defaultPins: List<String> = emptyList()): MiseFilterHeadState {
    val ui = LocalMiseUi.current
    val head = remember(screen) { MiseFilterHeadState(screen, ui) }
    head.defaultPins = defaultPins
    val encoded = ui.filterLayout
    LaunchedEffect(encoded) { head.reload(encoded) }
    return head
}

private fun Modifier.draggableFilter(
    head: MiseFilterHeadState,
    zone: String,
    key: String,
    item: MiseFilterItem?,
    heading: MiseFilterGroup?,
    density: Float,
    onHold: () -> Unit
): Modifier = this
    .onGloballyPositioned { head.bounds[head.boundsKey(zone, key)] = it.boundsInWindow() }
    .pointerInput(zone, key) {
        detectDragGesturesAfterLongPress(
            onDragStart = { offset ->
                onHold()
                head.start(zone, key, offset, item, heading)
            },
            onDrag = { change, amount ->
                change.consume()
                head.move(amount)
            },
            onDragEnd = { head.end(density) },
            onDragCancel = { head.cancel() }
        )
    }
    .alpha(if (head.dragKey == key && head.dragZone == zone) 0.25f else 1f)

/**
 * The search field, always visible. Inside it at the right: the count (found bold, total dim), a
 * small ✕ that clears every filter while one is on, and the ⋮ of the screen's other actions
 * ([trailing]) when it has any. Its own ✕ empties the text only.
 */
@Composable
fun MiseFilterSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    hint: String,
    found: Int?,
    total: Int?,
    anythingOn: Boolean,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val ui = LocalMiseUi.current
    val m = measures()
    val accent = role(ColorSlot.FILTER_ON)
    val text = Color(ui.textColor)
    val quiet = Color(ui.textDimColor)
    val style = TextStyle(color = text, fontSize = ui.fontSize.sp)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .border(BorderStroke(m.thin, role(ColorSlot.FILTER_OFF)), RoundedCornerShape(24.dp))
            .padding(start = 14.dp, end = if (trailing == null) 6.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painterResource(R.drawable.ic_round_search),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
            if (query.isEmpty()) Text(hint, style = style.copy(color = quiet), maxLines = 1)
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = style,
                cursorBrush = SolidColor(accent),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint }
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                painterResource(R.drawable.ic_mise_close),
                stringResource(R.string.mise_flt_empty_search),
                tint = quiet,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") }
                    .padding(6.dp)
            )
        }
        if (anythingOn) {
            Icon(
                painterResource(R.drawable.ic_mise_close),
                stringResource(R.string.mise_flt_clear_all),
                tint = accent,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClearAll)
                    .padding(7.dp)
            )
        }
        if (found != null) {
            Spacer(Modifier.width(4.dp))
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = role(ColorSlot.FILTER_COUNT))) {
                        append(found.toString())
                    }
                    if (total != null) withStyle(SpanStyle(color = quiet)) { append(" / $total") }
                },
                fontSize = ui.labelSize.sp,
                modifier = Modifier.padding(end = if (trailing == null) 8.dp else 0.dp)
            )
        }
        trailing?.invoke()
    }
}

/**
 * The share bar: one rounded segment per state, as wide as its share, at least wide enough to
 * hit. A tap chooses that state, a tap on the chosen one goes back to “All”; held, it shows the
 * state's name and count. The chosen segment is thicker and glows, the others dim.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MiseFilterShareBar(
    states: List<MiseFilterState>,
    chosen: String?,
    onChoose: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val ui = LocalMiseUi.current
    val m = measures()
    val shown = states.filter { it.count > 0 }
    if (shown.isEmpty()) return
    val total = shown.sumOf { it.count }.toFloat()
    var held by remember { mutableStateOf<String?>(null) }
    val chosenText = stringResource(R.string.mise_flt_chosen)
    Box(modifier.fillMaxWidth()) {
        Layout(
            content = {
                shown.forEach { state ->
                    val isChosen = state.key == chosen
                    val colour = if (chosen != null && !isChosen) dim(state.color, m.dim) else state.color
                    Box(
                        Modifier
                            .height(maxOf(28.dp, m.barChosen + 12.dp))
                            .combinedClickable(
                                onClick = {
                                    held = null
                                    onChoose(if (isChosen) null else state.key)
                                },
                                onLongClick = { held = if (held == state.key) null else state.key }
                            )
                            .semantics {
                                contentDescription = "${state.label} ${state.count}"
                                stateDescription = if (isChosen) chosenText else ""
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val h = if (isChosen) m.barChosen else m.bar
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(h)
                                .glow(state.color, isChosen, h / 2, m.glow)
                                .clip(RoundedCornerShape(h / 2))
                                .background(colour)
                        )
                    }
                }
            }
        ) { measurables, constraints ->
            val gap = 4.dp.roundToPx()
            val least = 18.dp.roundToPx()
            val free = (constraints.maxWidth - gap * (shown.size - 1)).coerceAtLeast(least * shown.size)
            val widths = shown.map { (free * it.count / total).toInt().coerceAtLeast(least) }.toMutableList()
            val over = widths.sum() - free
            if (over > 0) {
                val big = widths.indices.maxBy { widths[it] }
                widths[big] = (widths[big] - over).coerceAtLeast(least)
            }
            val placeables = measurables.mapIndexed { i, mm ->
                mm.measure(constraints.copy(minWidth = widths[i], maxWidth = widths[i]))
            }
            val height = placeables.maxOf { it.height }
            layout(constraints.maxWidth, height) {
                var x = 0
                placeables.forEach { p ->
                    p.place(x, 0)
                    x += p.width + gap
                }
            }
        }
        val heldState = shown.firstOrNull { it.key == held }
        if (heldState != null) {
            Row(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = (-30).dp)
                    .background(Color(ui.background), RoundedCornerShape(14.dp))
                    .border(BorderStroke(m.thin, heldState.color), RoundedCornerShape(14.dp))
                    .clickable { held = null }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painterResource(heldState.icon),
                    null,
                    tint = heldState.color,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "${heldState.label} ${heldState.count}",
                    color = heldState.color,
                    fontSize = ui.labelSize.sp
                )
            }
        }
    }
}

/** A filter chip, or a token in the row (with ✕). Outlined, never filled; on = thick, bold, glow. */
@Composable
fun MiseFilterChip(
    label: String,
    color: Color,
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    count: Int? = null,
    closable: Boolean = false
) {
    val ui = LocalMiseUi.current
    val m = measures()
    val shape = RoundedCornerShape(50)
    val accent = role(ColorSlot.FILTER_ON)
    val frame = when {
        on -> color
        color == accent -> role(ColorSlot.FILTER_OFF)
        else -> dim(color, 0.75f)
    }
    val onText = stringResource(R.string.mise_flt_on)
    val offText = stringResource(R.string.mise_flt_off)
    Row(
        modifier
            .heightIn(min = m.chip)
            .glow(color, on, m.chip / 2, m.glow)
            .clip(shape)
            .background(Color(ui.background))
            .border(BorderStroke(if (on) m.thick else m.thin, frame), shape)
            .clickable(onClick = onClick)
            .semantics { stateDescription = if (on) onText else offText }
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label,
            color = if (on) color else Color(ui.textColor),
            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
            fontSize = ui.labelSize.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 220.dp)
        )
        if (count != null) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.width(1.dp).height(14.dp).background(dim(color, 0.7f)))
            Spacer(Modifier.width(8.dp))
            Text(count.toString(), color = color, fontSize = (ui.labelSize - 1).sp)
        }
        if (closable) {
            Spacer(Modifier.width(6.dp))
            Icon(
                painterResource(R.drawable.ic_mise_close),
                stringResource(R.string.mise_flt_switch_off),
                tint = color,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/** The pinned items of [groups], in the order they were pinned. */
private fun pinnedItems(head: MiseFilterHeadState, groups: List<MiseFilterGroup>): List<MiseFilterItem> {
    val all = groups.flatMap { it.items }.associateBy { it.key }
    return head.pins.mapNotNull { all[it] }.filter { !it.fixed }
}

/**
 * The filter row: at the left 族 where the list holds apps ([sister] not null); in the middle
 * only what is on, as tokens — or, when nothing is, the pinned filters as thin chips; at the right
 * the fold button, with the number of things that are on.
 */
@Composable
fun MiseFilterRow(
    head: MiseFilterHeadState,
    tokens: List<MiseFilterItem>,
    groups: List<MiseFilterGroup>,
    modifier: Modifier = Modifier,
    sister: Boolean? = null,
    onSister: () -> Unit = {}
) {
    val ui = LocalMiseUi.current
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    val pinned = pinnedItems(head, groups)
    val accent = role(ColorSlot.FILTER_ON)
    Row(
        modifier.fillMaxWidth().onGloballyPositioned { head.rowBounds = it.boundsInWindow() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (sister != null) {
            RoundButton(sister, accent, stringResource(R.string.mise_flt_sister), onSister) {
                Text(
                    "族",
                    color = accent,
                    fontWeight = if (sister) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 18.sp
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        Row(
            Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                tokens.isNotEmpty() -> tokens.forEach {
                    key(it.key) {
                        MiseFilterChip(it.label, it.color, on = true, onClick = it.onToggle, icon = it.icon, closable = true)
                    }
                }

                pinned.isNotEmpty() -> pinned.forEach { item ->
                    key(item.key) {
                        MiseFilterChip(
                            item.label,
                            item.color,
                            on = false,
                            onClick = item.onToggle,
                            icon = item.icon,
                            count = item.count,
                            modifier = Modifier.draggableFilter(head, ZONE_ROW, item.key, item, null, density) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        )
                    }
                }

                else -> Text(
                    stringResource(R.string.mise_flt_none_on),
                    color = role(ColorSlot.FILTER_HELP),
                    fontSize = ui.labelSize.sp
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        val badge = tokens.size + if (sister == true) 1 else 0
        Box {
            RoundButton(
                head.open,
                accent,
                stringResource(if (head.open) R.string.mise_flt_fold else R.string.mise_flt_unfold),
                { head.toggle() }
            ) {
                Icon(
                    painterResource(if (head.open) R.drawable.ic_keyboard_arrow_up else R.drawable.ic_keyboard_arrow_down),
                    null,
                    tint = accent
                )
            }
            if (badge > 0) {
                val m = measures()
                val badgeColor = role(ColorSlot.FILTER_BADGE)
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-4).dp)
                        .size(m.badge)
                        .background(badgeColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val light = badgeColor.red * 0.299f + badgeColor.green * 0.587f + badgeColor.blue * 0.114f > 0.5f
                    Text(
                        badge.toString(),
                        color = if (light) Color.Black else Color.White,
                        fontSize = (m.badge.value * 0.6f).sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/** 族 and the fold button: round, a thin frame when off, a thick one with the glow when on. */
@Composable
private fun RoundButton(
    on: Boolean,
    color: Color,
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val m = measures()
    Box(
        Modifier
            .size(40.dp)
            .glow(color, on, 20.dp, m.glow)
            .clip(CircleShape)
            .border(BorderStroke(if (on) m.thick else m.thin, if (on) color else role(ColorSlot.FILTER_OFF)), CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) { content() }
}

/**
 * What the fold button opens, in place under the row: one line per group (sideways scrolling, or
 * wrapped when “All” is chosen at the foot), one dim line of help and “Clear”.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MiseFilterFoldUnder(
    head: MiseFilterHeadState,
    groups: List<MiseFilterGroup>,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ui = LocalMiseUi.current
    val m = measures()
    val accent = role(ColorSlot.FILTER_ON)
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    val wide = head.wide
    val arranged = MiseFilterLayout.arrange(
        groups,
        head.layout.groups,
        { it.key },
        fixedLast = { it.key == MiseFilterLayout.LAST_GROUP }
    )
    head.shownGroups = arranged.map { it.key }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(m.panel))
            .background(Color(ui.background))
            .border(BorderStroke(m.thin, role(ColorSlot.FILTER_OFF)), RoundedCornerShape(m.panel))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        arranged.forEach { group ->
            key(group.key) {
                val items = MiseFilterLayout.arrange(
                    group.items,
                    head.layout.items[group.key].orEmpty(),
                    { it.key },
                    fixedFirst = { it.fixed }
                )
                head.shownItems[group.key] = items.map { it.key }
                head.fixedKeys[group.key] = items.filter { it.fixed }.map { it.key }.toSet()
                Row(verticalAlignment = if (wide) Alignment.Top else Alignment.CenterVertically) {
                    val headingFixed = group.key == MiseFilterLayout.LAST_GROUP
                    Row(
                        Modifier
                            .width(96.dp)
                            .padding(top = if (wide) 8.dp else 0.dp)
                            .let {
                                if (headingFixed) {
                                    it.onGloballyPositioned { c ->
                                        head.bounds[head.boundsKey(ZONE_HEADING, group.key)] = c.boundsInWindow()
                                    }
                                } else {
                                    it.draggableFilter(head, ZONE_HEADING, group.key, null, group, density) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(group.icon), null, tint = group.color, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            group.name,
                            color = group.color,
                            fontWeight = FontWeight.Bold,
                            fontSize = ui.labelSize.sp,
                            maxLines = 2
                        )
                    }
                    val chip: @Composable (MiseFilterItem) -> Unit = { item ->
                        key(item.key) {
                            MiseFilterChip(
                                item.label,
                                item.color,
                                item.on,
                                item.onToggle,
                                icon = item.icon,
                                count = item.count,
                                modifier = if (item.fixed) {
                                    Modifier.onGloballyPositioned { c ->
                                        head.bounds[head.boundsKey(group.key, item.key)] = c.boundsInWindow()
                                    }
                                } else {
                                    Modifier.draggableFilter(head, group.key, item.key, item, null, density) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                }
                            )
                        }
                    }
                    if (wide) {
                        FlowRow(
                            Modifier.weight(1f).padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) { items.forEach { chip(it) } }
                    } else {
                        val scroll = rememberScrollState()
                        // On opening, each line scrolls to its chosen chip.
                        val firstOn = items.indexOfFirst { it.on && !it.fixed }
                        val target = items.getOrNull(firstOn)?.let { head.bounds[head.boundsKey(group.key, it.key)] }
                        val start = items.firstOrNull()?.let { head.bounds[head.boundsKey(group.key, it.key)] }
                        val ready = firstOn > 0 && target != null && start != null
                        LaunchedEffect(group.key, ready) {
                            if (ready) scroll.scrollTo((target!!.left - start!!.left).roundToInt())
                        }
                        Row(
                            Modifier.weight(1f).horizontalScroll(scroll).padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) { items.forEach { chip(it) } }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiseFilterChip(
                stringResource(if (wide) R.string.mise_flt_less else R.string.mise_flt_all_lines),
                accent,
                on = false,
                onClick = { head.setWideTo(!wide) },
                icon = if (wide) R.drawable.ic_keyboard_arrow_up else R.drawable.ic_keyboard_arrow_down
            )
            Text(
                stringResource(R.string.mise_flt_help),
                color = role(ColorSlot.FILTER_HELP),
                fontSize = (ui.labelSize - 1).sp,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                maxLines = 3
            )
            MiseFilterChip(
                stringResource(R.string.mise_flt_clear),
                accent,
                on = false,
                onClick = onClear,
                icon = R.drawable.ic_mise_close
            )
        }
    }
}

/**
 * What floats under the finger while a chip or heading is carried (in a popup, so that it is
 * drawn above everything wherever the head stands), and the “what it does” dialog of one that was
 * held and let go, with its way to the UI page.
 */
@Composable
fun MiseFilterDragLayer(head: MiseFilterHeadState, onOpenUiPage: (() -> Unit)? = null) {
    val ui = LocalMiseUi.current
    val item = head.ghost
    val heading = head.ghostHeading
    if (head.dragKey != null && (item != null || heading != null)) {
        val density = LocalDensity.current
        val at = head.pointer
        val provider = remember(at) {
            object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize
                ) = IntOffset(
                    (at.x - with(density) { 40.dp.toPx() }).roundToInt(),
                    (at.y - with(density) { 24.dp.toPx() }).roundToInt()
                )
            }
        }
        Popup(popupPositionProvider = provider, properties = PopupProperties(focusable = false, clippingEnabled = false)) {
            if (item != null) {
                MiseFilterChip(item.label, item.color, on = true, onClick = {}, icon = item.icon, count = item.count)
            } else if (heading != null) {
                MiseFilterChip(heading.name, heading.color, on = true, onClick = {}, icon = heading.icon)
            }
        }
    }
    val help = head.help
    val helpHeading = head.helpHeading
    if (help != null || helpHeading != null) {
        val dismiss = {
            head.help = null
            head.helpHeading = null
        }
        val iconRes = help?.icon ?: helpHeading?.icon
        val tint = help?.color ?: helpHeading?.color ?: Color(ui.accentColor)
        AlertDialog(
            onDismissRequest = dismiss,
            icon = iconRes?.let { { Icon(painterResource(it), null, tint = tint) } },
            title = { Text(help?.label ?: helpHeading!!.name) },
            text = {
                Text(
                    if (help != null) {
                        (help.note?.let { "$it\n\n" } ?: "") + stringResource(R.string.mise_flt_chip_note)
                    } else {
                        stringResource(R.string.mise_flt_heading_note)
                    },
                    color = Color(ui.textColor)
                )
            },
            confirmButton = {
                TextButton(onClick = dismiss, border = houseMainButtonBorder()) {
                    Text(stringResource(R.string.mise_flt_ok), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = if (onOpenUiPage == null) {
                null
            } else {
                {
                    TextButton(onClick = {
                        dismiss()
                        onOpenUiPage()
                    }) { Text(stringResource(R.string.mise_flt_ui_page)) }
                }
            }
        )
    }
}
