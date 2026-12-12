/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T62: the web slot of style A's music page. The slot is the page width by 756 design units in the mockup; until part 6
 * adds the song card and the trail, only its first 546 units are drawn (the web area ends there). The web's centre is at
 * (196, 184) from the slot's top-left corner.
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
