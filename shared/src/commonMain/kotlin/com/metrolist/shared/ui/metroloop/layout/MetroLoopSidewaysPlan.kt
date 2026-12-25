/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0.
 */

package com.metrolist.shared.ui.metroloop.layout

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.player.PlayerLayoutMode
import com.metrolist.shared.ui.player.playerLayoutMode

/*
 * MetroLoop: T134, the Ander player on a phone held sideways: the artwork on one side, the deck on the other, inside Metrolist's
 * two-column player. The pure rules are here; ui/metroloop/player/MetroLoopSideways.kt draws them.
 */

/** Where the heart sits in the sideways player. */
internal enum class SidewaysLikeSpot {
    /** At the end of the title row, as with Immersive upright. */
    TITLE_ROW,

    /** First button of the action row under the controls. */
    ACTION_ROW,
}

/** Where the codec and bitrate sit in the sideways player. */
internal enum class SidewaysCodecSpot {
    /** Between the elapsed and the total time under the seek bar, where it takes no height of its own. */
    SEEK_BAR,

    /** Its own line under the artist. */
    UNDER_ARTIST,
}

/** The two choices for the owner's design check. Change one here and the player follows. */
internal val SidewaysLike = SidewaysLikeSpot.TITLE_ROW
internal val SidewaysCodec = SidewaysCodecSpot.SEEK_BAR

/**
 * The window is a sideways phone's two-column player. Shorter (under 320 dp) or narrower (under 600 dp) windows keep one column
 * with Metrolist's own controls (T131): the Ander deck does not fit beside or under anything there.
 */
internal fun sidewaysTwoColumns(
    phoneSized: Boolean,
    width: Dp,
    height: Dp,
): Boolean = phoneSized && width > height && playerLayoutMode(width, height) == PlayerLayoutMode.LANDSCAPE

/**
 * The buttons under the controls. The player menu is always the last one: sideways the title row has no room for it beside the
 * lyrics buttons, and a button should not move when the lyrics open. Cast comes before it when there is a cast button.
 */
internal fun planSidewaysRow(
    isListenTogetherGuest: Boolean,
    castAvailable: Boolean,
    like: SidewaysLikeSpot = SidewaysLike,
): List<MetroLoopRowAction> =
    buildList {
        if (like == SidewaysLikeSpot.ACTION_ROW) add(MetroLoopRowAction.LIKE)
        add(MetroLoopRowAction.LYRICS)
        add(if (isListenTogetherGuest) MetroLoopRowAction.MUTE else MetroLoopRowAction.SLEEP_TIMER)
        add(MetroLoopRowAction.QUEUE)
        if (castAvailable && !isListenTogetherGuest) add(MetroLoopRowAction.CAST)
        add(MetroLoopRowAction.MENU)
    }

/** The buttons at the end of the title row: the heart, after the lyrics buttons while the lyrics are open. */
internal fun planSidewaysTitleActions(
    isLyricsVisible: Boolean,
    canExpandLyrics: Boolean,
    like: SidewaysLikeSpot = SidewaysLike,
): List<MetroLoopTitleAction> =
    buildList {
        if (isLyricsVisible && canExpandLyrics) add(MetroLoopTitleAction.LYRICS_EXPAND)
        if (isLyricsVisible) add(MetroLoopTitleAction.LYRICS_MENU)
        if (like == SidewaysLikeSpot.TITLE_ROW) add(MetroLoopTitleAction.LIKE)
    }

/**
 * The cover beside the title while the queue is open. Metrolist's 160 dp cover above the title leaves a sideways phone no room for
 * the controls; this one takes what the seek bar, the controls, the action row and the gaps between them (44) leave of [height], and
 * at most 30% of [paneWidth], so the title keeps its room.
 */
internal fun sidewaysQueueCover(
    paneWidth: Dp,
    height: Dp,
    sizes: SidewaysDeckSizes,
    density: Density,
): Dp =
    minOf(height - sidewaysSeekBarHeight(density) - sizes.play - sizes.action - 44.dp, paneWidth * 0.3f)
        .coerceIn(56.dp, 96.dp)

/** The seek bar with its row of times: 48 dp and a 16.4 dp line, measured on a phone. The line grows with the font size. */
internal fun sidewaysSeekBarHeight(density: Density): Dp = 48.dp + with(density) { 16.4.sp.toDp() }

/** MetroLoop: T147 the words of the sideways deck. [codec] null keeps the badge's own size. */
internal data class SidewaysDeckText(
    val title: TextUnit,
    val titleLine: TextUnit,
    val artist: TextUnit,
    val artistLine: TextUnit,
    val time: TextUnit,
    val timeLine: TextUnit,
    val codec: TextUnit?,
)

/** Metrolist's sizes for a short window: titleLarge, bodyMedium and labelLarge. */
private val HandText = SidewaysDeckText(22.sp, 28.sp, 14.sp, 20.sp, 14.sp, 20.sp, codec = null)

/** MetroLoop: T147 about a quarter bigger, to be read from a desk. */
private val DeskText = SidewaysDeckText(28.sp, 34.sp, 18.sp, 22.sp, 16.sp, 20.sp, codec = 14.sp)

/** Sizes of the sideways deck. */
internal data class SidewaysDeckSizes(
    val play: Dp,
    /** Previous and next. */
    val skip: Dp,
    /** Shuffle and repeat. */
    val mode: Dp,
    val action: Dp,
    val actionGap: Dp,
    /** Round buttons beside the title. */
    val title: Dp,
    /** MetroLoop: T147 the words, in the bigger sizes ([large]) or Metrolist's. */
    val text: SidewaysDeckText = HandText,
    /** MetroLoop: T147 the room kept for the Next line under the action row; 0 where it does not fit. */
    val next: Dp = 0.dp,
) {
    val large: Boolean get() = text === DeskText
}

/**
 * Sizes that fit a deck [paneWidth] wide in a player [height] tall (both without cutouts and system bars) with [actions] buttons in
 * the action row, at most the upright ones; a small phone or a short window gets smaller ones, never a cut button. The deck beside
 * the open queue uses these; the full player starts from them ([sidewaysFullDeckSizes]).
 */
internal fun sidewaysDeckSizes(
    paneWidth: Dp,
    height: Dp,
    actions: Int,
): SidewaysDeckSizes {
    val small = height < 320.dp || paneWidth < 300.dp
    val play = if (small) 56.dp else 72.dp
    // Four side buttons share what the play button leaves, 56 : 52 as upright.
    val scale = ((paneWidth - play) / (56.dp * 2 + 52.dp * 2)).coerceIn(0.5f, 1f)
    val gap = if (small) 6.dp else 16.dp
    val count = actions.coerceAtLeast(1)
    return SidewaysDeckSizes(
        play = play,
        skip = 56.dp * scale,
        mode = 52.dp * scale,
        action = ((paneWidth - gap * (count - 1)) / count).coerceIn(32.dp, if (small) 44.dp else 52.dp),
        actionGap = gap,
        title = if (small) 40.dp else 44.dp,
    )
}

/** MetroLoop: T147 a narrower pane has no room for bigger buttons beside each other. */
private val DESK_MIN_PANE = 320.dp

/** From this height on Metrolist spaces the sideways player out more (`compactHeight` in LandscapePlayerContent). */
private val ROOMY_HEIGHT = 520.dp
private const val ROOMY_EXTRA = 44

private val NEXT_MAX = 40.dp

/** The Next line's own size, and the least room it takes: its line and 6 above and below. */
internal val SidewaysNextText = 14.sp
internal val SidewaysNextLine = 18.sp

private fun Density.nextMin(): Dp = SidewaysNextLine.toDp() + 12.dp

/**
 * MetroLoop: T147. How tall the deck is from the title to the action row, with Metrolist's gaps: 8 above the seek bar, 12 below it,
 * 8 around the artist, 8 around the action row and 16 for the player's own padding.
 */
internal fun sidewaysDeckHeight(
    sizes: SidewaysDeckSizes,
    height: Dp,
    density: Density,
): Dp =
    with(density) {
        val words = sizes.text.titleLine.toDp() + sizes.text.artistLine.toDp() + 8.dp
        val seekBar = 48.dp + sizes.text.timeLine.toDp()
        val gaps = 8.dp + 12.dp + 8.dp + 16.dp + if (height >= ROOMY_HEIGHT) ROOMY_EXTRA.dp else 0.dp
        maxOf(words, sizes.title) + seekBar + sizes.play + sizes.action + gaps
    }

/**
 * MetroLoop: T147. The deck of the full sideways player: a quarter bigger than [sidewaysDeckSizes] where the whole deck fits [height]
 * that way, so nothing scrolls, and otherwise those sizes. Room that is left goes to the Next line, if [showsNext]; the room is kept
 * while there is no next song, so the buttons do not move.
 */
internal fun sidewaysFullDeckSizes(
    paneWidth: Dp,
    height: Dp,
    actions: Int,
    density: Density,
    showsNext: Boolean,
): SidewaysDeckSizes {
    val hand = sidewaysDeckSizes(paneWidth, height, actions)
    val desk =
        if (paneWidth < DESK_MIN_PANE) {
            hand
        } else {
            val play = 88.dp
            val scale = ((paneWidth - play) / (68.dp * 2 + 60.dp * 2)).coerceAtMost(1f)
            val count = actions.coerceAtLeast(1)
            hand.copy(
                play = play,
                skip = 68.dp * scale,
                mode = 60.dp * scale,
                action = ((paneWidth - hand.actionGap * (count - 1)) / count).coerceIn(32.dp, 57.6.dp),
                title = 52.dp,
                text = DeskText,
            )
        }
    val sizes = if (sidewaysDeckHeight(desk, height, density) <= height) desk else hand
    val left = height - sidewaysDeckHeight(sizes, height, density)
    val next = if (showsNext && left >= with(density) { nextMin() }) minOf(left, NEXT_MAX) else 0.dp
    return sizes.copy(next = next)
}
