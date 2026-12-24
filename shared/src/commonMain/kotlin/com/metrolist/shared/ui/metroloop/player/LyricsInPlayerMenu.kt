/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T140: on the upright Ander player the lyrics options live in the player menu while lyrics are open, so the title row
 * keeps three buttons. The player provides the section; each platform's player menu draws it under its header.
 */

package com.metrolist.shared.ui.metroloop.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/** The lyrics options the player menu shows under its header, or null outside lyrics. */
val LocalPlayerMenuLyrics = compositionLocalOf<(@Composable () -> Unit)?> { null }

/** True while the lyrics menu is drawn as a section of another sheet instead of opening its own. */
val LocalLyricsMenuEmbedded = compositionLocalOf { false }

/**
 * Gives [playerMenu] the lyrics section when [wanted] held as the menu opened. A rotation or lyrics closing under an open
 * menu keeps what it started with, so an editor opened from the section is not dropped.
 */
@Composable
internal fun LyricsSectionForMenu(
    wanted: Boolean,
    lyricsMenu: @Composable () -> Unit,
    playerMenu: @Composable () -> Unit,
) {
    val latest by rememberUpdatedState(lyricsMenu)
    val section: (@Composable () -> Unit)? =
        remember {
            val drawn: @Composable () -> Unit = {
                CompositionLocalProvider(LocalLyricsMenuEmbedded provides true) { latest() }
            }
            drawn.takeIf { wanted }
        }
    CompositionLocalProvider(LocalPlayerMenuLyrics provides section, content = playerMenu)
}
