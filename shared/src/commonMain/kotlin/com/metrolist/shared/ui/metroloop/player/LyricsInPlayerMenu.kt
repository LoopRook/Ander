/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T140: on the upright Ander player the lyrics options live in the player menu while lyrics are open, so the title row
 * keeps three buttons. The player provides the section; each platform's player menu draws it under its header.
 */

package com.metrolist.shared.ui.metroloop.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

/** The lyrics options the player menu shows under its header, or null outside lyrics. */
val LocalPlayerMenuLyrics = compositionLocalOf<(@Composable () -> Unit)?> { null }

/** True while the lyrics menu is drawn as a section of another sheet instead of opening its own. */
val LocalLyricsMenuEmbedded = compositionLocalOf { false }
