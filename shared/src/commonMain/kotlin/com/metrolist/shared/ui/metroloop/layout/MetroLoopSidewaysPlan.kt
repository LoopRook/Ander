/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0.
 */

package com.metrolist.shared.ui.metroloop.layout

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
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

/** Button sizes of the sideways deck. */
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
)

/**
 * Sizes that fit a deck [paneWidth] wide in a player [height] tall (both without cutouts and system bars) with [actions] buttons in
 * the action row. The upright sizes are the most it uses; a small phone or a short window gets smaller ones, never a cut button.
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
