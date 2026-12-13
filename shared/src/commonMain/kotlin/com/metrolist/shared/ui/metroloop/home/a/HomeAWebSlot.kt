/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T62: the web slot of style A's music page. T71: the slot is the Petals web, 612 design units until the web's sound
 * part adds the song card and the trail (the mockup's block is 826; its foot starts at 612). The web's collage starts at
 * (196, 196) from the slot's top-left corner.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.runtime.Composable

@Composable
fun HomeAWebSlot(
    area: HomeASlotArea,
    context: HomeAMusicContext,
) {
    HomeAWeb(area, context.state, context.look, context.actions)
}
