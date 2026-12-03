/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.volume.dialog.mixer.ui.compose

import android.media.AudioManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.internal.R as InternalR
import com.android.settingslib.volume.shared.model.RingerMode
import com.android.systemui.common.ui.compose.AlphaCompanion
import com.android.systemui.common.ui.compose.AlphaQsPart
import com.android.systemui.common.ui.compose.Icon
import com.android.systemui.common.ui.compose.LocalAlphaQsPackage
import com.android.systemui.common.ui.compose.alphaQsInk
import com.android.systemui.common.ui.compose.alphaStyleSurface
import com.android.systemui.common.ui.compose.alphaSurfaceColor
import com.android.systemui.common.ui.compose.hasAlphaSurface
import com.android.systemui.haptics.slider.compose.ui.SliderHapticsViewModel
import com.android.systemui.res.R
import com.android.systemui.volume.dialog.ringer.ui.viewmodel.RingerViewModelState
import com.android.systemui.volume.dialog.sliders.dagger.VolumeDialogSliderComponent
import com.android.systemui.volume.dialog.sliders.ui.VolumeDialogSlider
import com.android.systemui.volume.dialog.sliders.ui.VolumeSliderDimensions
import com.android.systemui.volume.dialog.sliders.ui.compose.AnnexStreamSliderTile
import com.android.systemui.volume.dialog.sliders.ui.compose.ownCopy
import com.android.systemui.volume.dialog.sliders.ui.compose.percent
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import org.lineageos.internal.util.VolumePanelLayout

/** How long the panel takes to open into its mixer, or to fold back. */
private const val MORPH_MS = 380

/**
 * A deck layout's panel, compact and mixer in one, morphing from one to the other as [expanded]
 * turns: Pocket bento, Top canopy and Duo rail each place the same parts, the keys' stream's
 * slider, the sound modes, captions, the way to Settings › Sound and, in the mixer, a slider per
 * stream, all drawn by the applied style. The binder gives the panel its card and material; this
 * draws what is on it, and sizes it.
 *
 * Each part's place, size and opacity follow the morph's progress as the layout's reference
 * draws them: parts give way, the panel grows, and the mixer's arrive one after another.
 *
 * @param keys the slider of the stream the volume keys move, drawn in the palette's companion in
 *   the mixer and on Duo rail's edge
 * @param ink the panel's text colour under the applied style, or null for the theme's
 * @param onAnchorHeight Top canopy's expanded mixer height in pixels, so its centred anchor holds
 *   the compact bar slightly above screen centre and unfolds into exact centre
 */
@Composable
fun VolumeDeck(
    layout: Int,
    keys: VolumeDialogSliderComponent,
    keysStream: Int?,
    faders: List<VolumeDialogSliderComponent>,
    streams: List<Int>,
    expanded: Boolean,
    ringer: RingerViewModelState,
    captionsVisible: Boolean,
    captionsOn: Boolean,
    ink: Color?,
    hapticsViewModelFactory: SliderHapticsViewModel.Factory,
    onRingerMode: (RingerMode) -> Unit,
    onCaptions: () -> Unit,
    onSoundSettings: () -> Unit,
    onExpand: (Boolean) -> Unit,
    onAnchorHeight: (Int) -> Unit,
) {
    val progress = remember { Animatable(if (expanded) 1f else 0f) }
    LaunchedEffect(expanded) {
        val target = if (expanded) 1f else 0f
        progress.animateTo(
            target,
            tween((MORPH_MS * abs(target - progress.value)).roundToInt(), easing = LinearEasing),
        )
    }
    val text = ink ?: MaterialTheme.colorScheme.onSurface
    // "Volume panel on left" turns the dialog right-to-left to move it; the deck reads left to
    // right and mirrors only what hangs on the screen's edge.
    val left = LocalLayoutDirection.current == LayoutDirection.Rtl
    val deck =
        Deck(
            keys = keys,
            keysStream = keysStream,
            faders = faders,
            streams = streams,
            ringer = ringer,
            captionsVisible = captionsVisible,
            captionsOn = captionsOn,
            expanded = expanded,
            text = text,
            haptics = hapticsViewModelFactory,
            onRingerMode = onRingerMode,
            onCaptions = onCaptions,
            onSoundSettings = onSoundSettings,
            onExpand = onExpand,
            left = left,
            u = { progress.value },
        )
    val anchorHeight by rememberUpdatedState(onAnchorHeight)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        key(keysStream) {
            when (layout) {
                VolumePanelLayout.TOP_CANOPY -> TopCanopy(deck) { h -> anchorHeight(h) }
                VolumePanelLayout.DUO_RAIL -> DuoRail(deck)
                else -> PocketBento(deck)
            }
        }
    }
}

private class Deck(
    val keys: VolumeDialogSliderComponent,
    val keysStream: Int?,
    val faders: List<VolumeDialogSliderComponent>,
    val streams: List<Int>,
    val ringer: RingerViewModelState,
    val captionsVisible: Boolean,
    val captionsOn: Boolean,
    val expanded: Boolean,
    val text: Color,
    val haptics: SliderHapticsViewModel.Factory,
    val onRingerMode: (RingerMode) -> Unit,
    val onCaptions: () -> Unit,
    val onSoundSettings: () -> Unit,
    val onExpand: (Boolean) -> Unit,
    val left: Boolean,
    val u: () -> Float,
) {
    /** The mixer's other streams, beside the keys' one, in the full volume sheet's order. */
    val others: List<Pair<Int, VolumeDialogSliderComponent>> =
        streams.indices.filter { streams[it] != keysStream }.map { streams[it] to faders[it] }

    /** Every stream in the sheet's order, the keys' one on its own slider; first if not listed. */
    val all: List<Pair<Int, VolumeDialogSliderComponent>> =
        (if (keysStream in streams) emptyList() else listOf((keysStream ?: -1) to keys)) +
            streams.indices.map {
                streams[it] to if (streams[it] == keysStream) keys else faders[it]
            }
}

// The panel's parts. Per-stream parts are keyed by the stream: Tile, or a rail's four parts.
private enum class Part {
    Slider,
    Block,
    Badge,
    CaptionsCell,
    ExpandCell,
    Tune,
    ModesBacking,
    Modes,
    Captions,
    Title,
    Gear,
    Collapse,
    Chevron,
    Hero,
    Shield,
}

private enum class Rail {
    Level,
    Track,
    Icon,
    Label,
}

private data class StreamPart(val stream: Int, val part: Any)

/** Where a part sits in the panel at a point of the morph, in dp, and how opaque it is. */
private data class Slot(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val alpha: Float = 1f,
    val rotation: Float = 0f,
)

private fun centred(cx: Float, cy: Float, w: Float, h: Float, alpha: Float = 1f, rotation: Float = 0f) =
    Slot(cx - w / 2f, cy - h / 2f, w, h, alpha, rotation)

private class Frame(val width: Float, val height: Float, val slots: Map<Any, Slot>)

/**
 * Lays the parts out at the morph's progress, read at layout time so the morph runs without
 * recomposing: [arrange] gives the panel's size and each part's slot by its layout id. A part
 * without a slot, or faded out, is not placed, so it neither draws nor takes touches. While the
 * morph runs, nothing in the panel takes touches.
 */
@Composable
private fun Morph(
    u: () -> Float,
    arrange: (Float) -> Frame,
    content: @Composable () -> Unit,
) {
    val corner = dimensionResource(R.dimen.volume_dialog_background_corner_radius)
    Layout(
        content = {
            content()
            Box(
                Modifier.layoutId(Part.Shield).pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            )
        },
        modifier = Modifier.clip(RoundedCornerShape(corner)),
    ) { measurables, _ ->
        val progress = u()
        val frame = arrange(progress)
        val moving = progress > 0f && progress < 1f
        val parts =
            measurables.mapNotNull { measurable ->
                val id = measurable.layoutId
                val slot =
                    if (id == Part.Shield) {
                        if (moving) Slot(0f, 0f, frame.width, frame.height) else null
                    } else {
                        frame.slots[id]
                    }
                if (slot == null || slot.alpha <= 0.01f) return@mapNotNull null
                val w = slot.w.dp.roundToPx().coerceAtLeast(0)
                val h = slot.h.dp.roundToPx().coerceAtLeast(0)
                measurable.measure(Constraints.fixed(w, h)) to slot
            }
        val width = frame.width.dp.roundToPx()
        layout(width, frame.height.dp.roundToPx()) {
            parts.forEach { (part, slot) ->
                part.placeWithLayer(slot.x.dp.roundToPx(), slot.y.dp.roundToPx()) {
                    alpha = slot.alpha.coerceIn(0f, 1f)
                    rotationZ = slot.rotation
                }
            }
        }
    }
}

private fun sub(u: Float, from: Float, to: Float) =
    ((u - from) / (to - from).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)

private fun easeOut(t: Float) = 1f - (1f - t).pow(3)

private fun easeInOut(t: Float) =
    if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * Pocket bento: the keys' slider at the screen's edge beside a cell with the stream's level, the
 * sound modes on a cell under it and captions and the way into the mixer at its foot. Opening,
 * the modes glide up into the header, the keys' stream unfurls from the edge into a wide bar in
 * the companion, and the other streams deal in under it, two by two.
 */
@Composable
private fun PocketBento(d: Deck) {
    val compactW = dimensionResource(R.dimen.alpha_volume_bento_width).value
    val compactH = dimensionResource(R.dimen.alpha_volume_bento_height).value
    val mixerW = dimensionResource(R.dimen.alpha_volume_bento_mixer_width).value
    val others = d.others
    val rows = (others.size + 1) / 2
    val mixerH = BENTO_GRID_TOP + rows * (BENTO_CELL + GAP) - GAP + INSET
    val captions = d.captionsVisible
    val arrange = { u: Float ->
        val e = easeOut(sub(u, 0f, 0.85f))
        val pw = lerp(compactW, mixerW, e)
        val ph = lerp(compactH, mixerH, e)
        // Measured from the screen's edge, or from the panel's inner side.
        fun edge(x: Float, w: Float) = if (d.left) x else pw - x - w
        fun inner(x: Float, w: Float) = if (d.left) pw - x - w else x
        val slots = HashMap<Any, Slot>()
        val compact = 1f - easeOut(sub(u, 0f, 0.28f))
        slots[Part.Slider] = Slot(edge(INSET - THUMB_OVERHANG, THUMB), INSET, THUMB, 164f, compact)
        val bx = inner(INSET, 102f)
        slots[Part.Block] = Slot(bx, INSET, 102f, 66f, compact)
        if (captions) {
            slots[Part.CaptionsCell] = Slot(bx, 137f, 48f, 41f, compact)
            slots[Part.ExpandCell] = Slot(bx + 54f, 137f, 48f, 41f, compact)
        } else {
            slots[Part.ExpandCell] = Slot(bx, 137f, 102f, 41f, compact)
        }
        // The modes lead: they reach the header before the mixer arrives.
        val m = easeInOut(sub(u, 0.04f, 0.44f))
        val modes = Slot(lerp(bx, INSET, m), lerp(87f, 12f, m), lerp(102f, 114f, m), lerp(43f, 38f, m))
        slots[Part.ModesBacking] = modes.copy(alpha = 1f - m)
        slots[Part.Modes] = modes
        header(slots, pw, easeOut(sub(u, 0.42f, 0.82f)), captions)
        val hero = easeOut(sub(u, 0.34f, 0.78f))
        val heroW = lerp(136f, pw - 2 * INSET, hero)
        slots[Part.Hero] =
            Slot(edge(INSET, heroW), 58f, heroW, 54f, easeOut(sub(u, 0.34f, 0.68f)))
        val cellW = (pw - 2 * INSET - GAP) / 2f
        others.forEachIndexed { i, (stream, _) ->
            val start = 0.40f + i * 0.08f
            val dealt = easeOut(sub(u, start, start + 0.40f))
            slots[StreamPart(stream, Part.Hero)] =
                Slot(
                    INSET + (i % 2) * (cellW + GAP),
                    BENTO_GRID_TOP + (i / 2) * (BENTO_CELL + GAP) - (1f - dealt) * 14f,
                    cellW,
                    BENTO_CELL,
                    easeOut(sub(u, start, start + 0.32f)),
                )
        }
        Frame(pw, ph, slots)
    }
    Morph(d.u, arrange) {
        DeckSlider(d, d.keys, vertical = true, companion = false, Modifier.layoutId(Part.Slider))
        KeysBlock(d, Modifier.layoutId(Part.Block))
        if (captions) DeckCaptions(d, cell = true, Modifier.layoutId(Part.CaptionsCell))
        DeckButton(
            R.drawable.alpha_ic_volume_tune,
            stringResource(R.string.alpha_volume_expand),
            d,
            cell = true,
            onClick = { d.onExpand(true) },
            modifier = Modifier.layoutId(Part.ExpandCell),
        )
        Box(Modifier.layoutId(Part.ModesBacking).deckCell(cellShape(), d.text))
        Box(Modifier.layoutId(Part.Modes)) { ObliqueModes(d.ringer, d.text, d.onRingerMode) }
        Header(d)
        Box(Modifier.layoutId(Part.Hero)) {
            AnnexStreamSliderTile(d.keys, on = true, height = 54.dp, d.haptics, onSelect = {})
        }
        others.forEach { (stream, component) ->
            key(stream) {
                Box(Modifier.layoutId(StreamPart(stream, Part.Hero))) {
                    AnnexStreamSliderTile(
                        component,
                        on = false,
                        height = BENTO_CELL.dp,
                        d.haptics,
                        onSelect = {},
                        narrow = true,
                    )
                }
            }
        }
    }
}

/**
 * Top canopy: a horizontal bar centred across the screen and slightly above vertical centre so
 * both screen edges stay clear and the header stays in place as it unfolds downward into a
 * centred mixer: the modes slide over to the start, the chevron turns, and a row per stream drops
 * in under the header, one after another.
 */
@Composable
private fun TopCanopy(d: Deck, onAnchorHeight: (Int) -> Unit) {
    val margin = dimensionResource(R.dimen.alpha_volume_canopy_edge_margin).value
    val room = LocalConfiguration.current.screenWidthDp - 2 * margin
    val compactW = minOf(dimensionResource(R.dimen.alpha_volume_canopy_width).value, room)
    val compactH = dimensionResource(R.dimen.alpha_volume_canopy_height).value
    val mixerW = minOf(dimensionResource(R.dimen.alpha_volume_canopy_mixer_width).value, room)
    val rows = d.all
    val mixerH = CANOPY_ROWS_TOP + rows.size * (CANOPY_ROW + 6f) + 3f
    val mixerHeightPx = with(LocalDensity.current) { mixerH.dp.roundToPx() }
    LaunchedEffect(mixerHeightPx) { onAnchorHeight(mixerHeightPx) }
    val captions = d.captionsVisible
    val sliderW = compactW - if (captions) 256f else 228f
    val arrange = { u: Float ->
        val e = easeOut(sub(u, 0f, 0.76f))
        val pw = lerp(compactW, mixerW, e)
        val ph = lerp(compactH, mixerH, e)
        val slots = HashMap<Any, Slot>()
        val compact = 1f - easeOut(sub(u, 0f, 0.26f))
        slots[Part.Badge] = Slot(10f, 12f, 68f, 48f, compact)
        slots[Part.Slider] = Slot(88f, 13f, sliderW, 46f, compact)
        // The modes clear the title's place before it fades in.
        val m = easeInOut(sub(u, 0.03f, 0.48f))
        val modesX = 88f + sliderW + 8f
        slots[Part.Modes] = Slot(lerp(modesX, INSET, m), lerp(17f, 12f, m), lerp(96f, 114f, m), 38f)
        if (captions) {
            slots[Part.Captions] =
                centred(lerp(modesX + 113f, pw - 92f, m), lerp(36f, 31f, m), 34f, 34f)
        }
        slots[Part.Chevron] =
            centred(lerp(pw - 21f, pw - 24f, e), lerp(36f, 31f, e), 34f, 34f, rotation = lerp(90f, 270f, e))
        val title = easeOut(sub(u, 0.52f, 0.88f))
        slots[Part.Title] = Slot(138f, 12f, pw - 138f - 112f, 38f, title)
        slots[Part.Gear] = centred(pw - 56f, 31f, 34f, 34f, title)
        rows.forEachIndexed { i, (stream, _) ->
            val start = 0.14f + i * 0.10f
            val dropped = easeOut(sub(u, start, start + 0.42f))
            slots[StreamPart(stream, Part.Hero)] =
                Slot(
                    INSET,
                    CANOPY_ROWS_TOP + i * (CANOPY_ROW + 6f) - (1f - dropped) * 14f,
                    if (i == 0) lerp(220f, pw - 2 * INSET, dropped) else pw - 2 * INSET,
                    CANOPY_ROW,
                    easeOut(sub(u, start, start + 0.34f)),
                )
        }
        Frame(pw, ph, slots)
    }
    Morph(d.u, arrange) {
        KeysBadge(d, Modifier.layoutId(Part.Badge))
        DeckSlider(d, d.keys, vertical = false, companion = false, Modifier.layoutId(Part.Slider))
        Box(Modifier.layoutId(Part.Modes)) { ObliqueModes(d.ringer, d.text, d.onRingerMode) }
        if (captions) DeckCaptions(d, cell = false, Modifier.layoutId(Part.Captions))
        DeckChevron(
            d,
            stringResource(if (d.expanded) R.string.alpha_volume_collapse else R.string.alpha_volume_expand),
            onClick = { d.onExpand(!d.expanded) },
            modifier = Modifier.layoutId(Part.Chevron),
        )
        CanopyTitle(d, Modifier.layoutId(Part.Title))
        DeckButton(
            R.drawable.ic_settings,
            stringResource(R.string.accessibility_volume_settings),
            d,
            cell = false,
            onClick = d.onSoundSettings,
            modifier = Modifier.layoutId(Part.Gear),
        )
        rows.forEach { (stream, component) ->
            key(stream) {
                Box(Modifier.layoutId(StreamPart(stream, Part.Hero))) {
                    AnnexStreamSliderTile(
                        component,
                        on = stream == d.keysStream,
                        height = CANOPY_ROW.dp,
                        d.haptics,
                        onSelect = {},
                    )
                }
            }
        }
    }
}

/**
 * Duo rail: the keys' stream's slider at the screen's edge, in the companion, with Ring's beside
 * it (Media's while the keys move another stream), each with its level over it and its icon under
 * it; the sound modes over them and the way into the mixer at their foot. Opening, the two stay
 * under the thumb while the other streams fan out from under them, one beside the other.
 */
@Composable
private fun DuoRail(d: Deck) {
    val compactW = dimensionResource(R.dimen.alpha_volume_duo_width).value
    val compactH = dimensionResource(R.dimen.alpha_volume_duo_height).value
    val mixerH = dimensionResource(R.dimen.alpha_volume_duo_mixer_height).value
    val edge = dimensionResource(R.dimen.alpha_volume_oblique_edge_margin).value
    val screenW = LocalConfiguration.current.screenWidthDp.toFloat()
    val second =
        if (d.keysStream == AudioManager.STREAM_MUSIC) AudioManager.STREAM_RING
        else AudioManager.STREAM_MUSIC
    val secondRail = d.streams.indexOf(second).let { d.streams[it] to d.faders[it] }
    val rest = d.others.filter { it.first != second }
    val railCount = 2 + rest.size
    val column =
        minOf(
            dimensionResource(R.dimen.alpha_volume_duo_column).value,
            (screenW - 2f * edge - 2f * INSET) / railCount,
        )
    val keysEdge = INSET + column / 2f
    val secondTarget = keysEdge + column
    val mixerW = 2f * INSET + railCount * column
    val captions = d.captionsVisible
    val keysId = d.keysStream ?: -1
    val arrange = { u: Float ->
        val e = easeOut(sub(u, 0f, 0.72f))
        val pw = lerp(compactW, mixerW, e)
        val ph = lerp(compactH, mixerH, e)
        // A rail's centre from its distance to the screen's edge.
        fun x(fromEdge: Float) = if (d.left) fromEdge else pw - fromEdge
        val slots = HashMap<Any, Slot>()
        slots[Part.Modes] = Slot(lerp(9f, INSET, e), lerp(10f, 12f, e), 114f, 38f)
        val compact = 1f - easeOut(sub(u, 0f, 0.26f))
        if (captions) {
            slots[Part.Tune] = centred(x(92f), 275f, 40f, 36f, compact)
            slots[Part.CaptionsCell] = centred(x(40f), 275f, 34f, 32f, compact)
        } else {
            slots[Part.Tune] = centred(x(66f), 275f, 48f, 36f, compact)
        }
        header(slots, pw, easeOut(sub(u, 0.42f, 0.84f)), captions)
        val trackH = lerp(144f, 152f, e)
        val trackY = lerp(77f, 79f, e)
        val levelY = lerp(63f, 65f, e)
        val iconY = lerp(242f, 256f, e)
        val labels = easeOut(sub(u, 0.48f, 0.92f))
        fun rail(stream: Int, fromEdge: Float, alpha: Float) {
            val cx = x(fromEdge)
            slots[StreamPart(stream, Rail.Level)] = centred(cx, levelY, column, 20f, alpha)
            slots[StreamPart(stream, Rail.Track)] =
                Slot(cx - THUMB / 2f, trackY, THUMB, trackH, alpha)
            slots[StreamPart(stream, Rail.Icon)] = centred(cx, iconY, 44f, 38f, alpha)
            slots[StreamPart(stream, Rail.Label)] =
                centred(cx, 294f, column, 22f, alpha * labels)
        }
        rail(keysId, lerp(36f, keysEdge, e), 1f)
        val secondEdge = lerp(96f, secondTarget, e)
        rail(second, secondEdge, 1f)
        // Each fans out from under its neighbour toward the inner side, one after another.
        var from = secondEdge
        rest.forEachIndexed { i, (stream, _) ->
            val start = 0.08f + i * 0.14f
            val out = easeOut(sub(u, start, start + 0.48f))
            val at = lerp(from, secondTarget + column * (i + 1), out)
            rail(stream, at, easeOut(sub(u, start, start + 0.32f)))
            from = at
        }
        Frame(pw, ph, slots)
    }
    Morph(d.u, arrange) {
        Box(Modifier.layoutId(Part.Modes)) { ObliqueModes(d.ringer, d.text, d.onRingerMode) }
        DeckButton(
            R.drawable.alpha_ic_volume_tune,
            stringResource(R.string.alpha_volume_expand),
            d,
            cell = false,
            onClick = { d.onExpand(true) },
            modifier = Modifier.layoutId(Part.Tune),
        )
        if (captions) DeckCaptions(d, cell = false, Modifier.layoutId(Part.CaptionsCell))
        Header(d)
        // The furthest first, so each comes out from under its neighbour.
        rest.asReversed().forEach { (stream, component) ->
            key(stream) { DuoRailParts(d, stream, component, companion = false) }
        }
        key(second) { DuoRailParts(d, second, secondRail.second, companion = false) }
        key(keysId) { DuoRailParts(d, keysId, d.keys, companion = true) }
    }
}

/** A Duo rail's level, slider, icon (which mutes it) and name, each placed on its own. */
@Composable
private fun DuoRailParts(
    d: Deck,
    stream: Int,
    component: VolumeDialogSliderComponent,
    companion: Boolean,
) {
    val viewModel = component.sliderViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle(null)
    val model = state
    val ink = if (model?.isDisabled == true) d.text.copy(alpha = 0.38f) else d.text
    Box(Modifier.layoutId(StreamPart(stream, Rail.Level)), contentAlignment = Alignment.Center) {
        if (model != null) {
            Text(
                model.percent(),
                color = ink,
                style = TextStyle(textDirection = TextDirection.Ltr),
                fontSize = 13.sp,
                lineHeight = LINE,
                fontWeight = if (companion) FontWeight.ExtraBold else FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
    DeckSlider(d, component, vertical = true, companion, Modifier.layoutId(StreamPart(stream, Rail.Track)))
    Box(
        Modifier.layoutId(StreamPart(stream, Rail.Icon))
            .clip(cellShape())
            .then(
                if (model != null && !model.isDisabled) {
                    Modifier.clickable { viewModel.toggleMuted() }
                        .semantics {
                            role = Role.Button
                            contentDescription = model.label
                        }
                } else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (model != null) {
            val icon = remember(model.icon) { model.icon.ownCopy() }
            Icon(icon = icon, tint = ink, modifier = Modifier.size(20.dp))
        }
    }
    Box(Modifier.layoutId(StreamPart(stream, Rail.Label)), contentAlignment = Alignment.Center) {
        if (model != null) {
            Text(
                model.label,
                color =
                    if (model.isDisabled) ink
                    else if (companion) d.text else d.text.copy(alpha = 0.86f),
                fontSize = 12.sp,
                lineHeight = LINE,
                fontWeight = if (companion) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The mixer's header buttons at the panel's inner end: captions, Settings › Sound, collapse. */
private fun header(slots: HashMap<Any, Slot>, pw: Float, alpha: Float, captions: Boolean) {
    if (captions) slots[Part.Captions] = centred(pw - 92f, 31f, 34f, 34f, alpha)
    slots[Part.Gear] = centred(pw - 56f, 31f, 34f, 34f, alpha)
    slots[Part.Collapse] = centred(pw - 24f, 31f, 34f, 34f, alpha, rotation = 270f)
}

@Composable
private fun Header(d: Deck) {
    if (d.captionsVisible) DeckCaptions(d, cell = false, Modifier.layoutId(Part.Captions))
    DeckButton(
        R.drawable.ic_settings,
        stringResource(R.string.accessibility_volume_settings),
        d,
        cell = false,
        onClick = d.onSoundSettings,
        modifier = Modifier.layoutId(Part.Gear),
    )
    DeckChevron(
        d,
        stringResource(R.string.alpha_volume_collapse),
        onClick = { d.onExpand(false) },
        modifier = Modifier.layoutId(Part.Collapse),
    )
}

/** A slider of the applied style, with its thumb, in the companion for the keys' stream. */
@Composable
private fun DeckSlider(
    d: Deck,
    component: VolumeDialogSliderComponent,
    vertical: Boolean,
    companion: Boolean,
    modifier: Modifier,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        AlphaCompanion(enabled = companion) {
            VolumeDialogSlider(
                viewModel = component.sliderViewModel(),
                overscrollViewModel = component.overscrollViewModel(),
                hapticsViewModelFactory = d.haptics,
                isVolumeDialogVertical = vertical,
                showIcons = false,
                dimensions =
                    if (vertical) VolumeSliderDimensions.Vertical
                    else
                        VolumeSliderDimensions.Horizontal.copy(
                            trackSize = 36.dp,
                            thumbHeight = 46.dp,
                        ),
            )
        }
    }
}

/** Pocket bento's cell for the keys' stream: its icon and level, and its name; tapping mutes it. */
@Composable
private fun KeysBlock(d: Deck, modifier: Modifier) {
    val viewModel = d.keys.sliderViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle(null)
    val model = state
    val ink = cellInk(d.text, enabled = model?.isDisabled != true)
    Box(
        modifier
            .deckCell(cellShape(), d.text)
            .then(
                if (model != null && !model.isDisabled) {
                    Modifier.clickable { viewModel.toggleMuted() }
                } else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) {
        if (model != null) {
            val icon = remember(model.icon) { model.icon.ownCopy() }
            Icon(icon = icon, tint = ink, modifier = Modifier.size(19.dp).align(Alignment.TopStart))
            Text(
                model.percent(),
                color = ink,
                style = TextStyle(textDirection = TextDirection.Ltr),
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier.align(Alignment.TopEnd),
            )
            Text(
                model.label.uppercase(),
                color = ink.copy(alpha = ink.alpha * 0.8f),
                fontSize = 10.sp,
                lineHeight = LINE,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart),
            )
        }
    }
}

/** Top canopy's cell for the keys' stream: its icon and level; tapping mutes it. */
@Composable
private fun KeysBadge(d: Deck, modifier: Modifier) {
    val viewModel = d.keys.sliderViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle(null)
    val model = state
    val ink = cellInk(d.text, enabled = model?.isDisabled != true)
    Row(
        modifier
            .deckCell(cellShape(), d.text)
            .then(
                if (model != null && !model.isDisabled) {
                    Modifier.clickable { viewModel.toggleMuted() }
                } else Modifier
            )
            .padding(start = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (model != null) {
            val icon = remember(model.icon) { model.icon.ownCopy() }
            Icon(icon = icon, tint = ink, modifier = Modifier.size(18.5.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                model.percent(),
                color = ink,
                style = TextStyle(textDirection = TextDirection.Ltr),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

/** Top canopy's header: the mixer's title, and the stream the volume keys move. */
@Composable
private fun CanopyTitle(d: Deck, modifier: Modifier) {
    val state by d.keys.sliderViewModel().state.collectAsStateWithLifecycle(null)
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Text(
            stringResource(R.string.alpha_volume_mixer_title),
            color = d.text,
            fontSize = 12.sp,
            lineHeight = LINE,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        state?.let {
            Text(
                stringResource(R.string.alpha_volume_mixer_keys, it.label),
                color = d.text.copy(alpha = 0.72f),
                fontSize = 10.sp,
                lineHeight = LINE,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Captions, on the accent while on; bare on the panel, or on a cell, while off. */
@Composable
private fun DeckCaptions(d: Deck, cell: Boolean, modifier: Modifier) {
    val on = d.captionsOn
    val shape = cellShape()
    val ink = if (on) modeInk(true, d.text) else if (cell) cellInk(d.text) else d.text
    val label = stringResource(R.string.volume_odi_captions_tip)
    Box(
        modifier
            .then(
                if (on) Modifier.clip(shape).then(modeFace(true, shape, ink))
                else if (cell) Modifier.deckCell(shape, d.text)
                else Modifier.clip(shape)
            )
            .clickable(onClick = d.onCaptions)
            .semantics {
                role = Role.Switch
                selected = on
                contentDescription = label
            },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(
            painterResource(
                if (on) R.drawable.ic_volume_odi_captions
                else R.drawable.ic_volume_odi_captions_disabled
            ),
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(18.5.dp),
        )
    }
}

/** An icon button, bare on the panel or on a cell. */
@Composable
private fun DeckButton(
    icon: Int,
    label: String,
    d: Deck,
    cell: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val shape = cellShape()
    Box(
        modifier
            .then(if (cell) Modifier.deckCell(shape, d.text) else Modifier.clip(shape))
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = label
            },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(
            painterResource(icon),
            contentDescription = null,
            tint = if (cell) cellInk(d.text) else d.text,
            modifier = Modifier.size(18.5.dp),
        )
    }
}

/** A chevron pointing toward the panel's end; its slot turns it to point down or up. */
@Composable
private fun DeckChevron(d: Deck, label: String, onClick: () -> Unit, modifier: Modifier) {
    val ink = d.text
    Box(
        modifier
            .clip(cellShape())
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = label
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val s = 5.dp.toPx()
            val c = center
            val path =
                Path().apply {
                    moveTo(c.x - s * 0.42f, c.y - s)
                    lineTo(c.x + s * 0.52f, c.y)
                    lineTo(c.x - s * 0.42f, c.y + s)
                }
            drawPath(
                path,
                ink,
                style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

/** A cell on the panel, as the mixers' buttons are drawn: the style's face for a button. */
@Composable
private fun Modifier.deckCell(shape: Shape, text: Color): Modifier {
    val styled = hasAlphaSurface() || LocalAlphaQsPackage.current != null
    val face = if (styled) MaterialTheme.colorScheme.surfaceContainerHigh else text.copy(alpha = 0.08f)
    return clip(shape)
        .background(alphaSurfaceColor(face))
        .then(
            if (styled) {
                Modifier.alphaStyleSurface(shape, face, text, active = false, part = AlphaQsPart.Button)
            } else Modifier
        )
}

@Composable
private fun cellInk(text: Color, enabled: Boolean = true): Color {
    val native = if (enabled) text else text.copy(alpha = 0.38f)
    return if (hasAlphaSurface() || LocalAlphaQsPackage.current != null) {
        alphaQsInk(native, active = false, enabled = enabled, part = AlphaQsPart.Button)
    } else native
}

@Composable
private fun cellShape(): Shape = RoundedCornerShape(dimensionResource(InternalR.dimen.alpha_shape_control))

/** The panel's padding, and the gap between its cells. */
private const val INSET = 14f
private const val GAP = 8f
/** An upright slider's thumb, wider than its 40dp track by its overhang on each side. */
private const val THUMB = 52f
private const val THUMB_OVERHANG = 6f
private const val BENTO_GRID_TOP = 120f
private const val BENTO_CELL = 66f
private const val CANOPY_ROWS_TOP = 60f
private const val CANOPY_ROW = 47f
/**
 * The line of the deck's small text. Left alone it takes the body style's 24sp line, which
 * overflows the slots.
 */
private val LINE = 1.2.em
