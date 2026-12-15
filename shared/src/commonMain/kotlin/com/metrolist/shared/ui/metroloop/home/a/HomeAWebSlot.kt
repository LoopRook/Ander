/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T62: the web slot of style A's music page. T71: the slot is the Petals web. T88: with sound, the song card and the trail the
 * block is 786 design units (the mockup's 826 less the 40 of the removed help line). The collage starts at (0, 156) from
 * the slot's top-left corner, the card at 572 and the trail at 682.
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
