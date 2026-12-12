/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T59: the Three for today, New this week and You used to play these slots of style A's music page. T61 owns this file
 * and draws the real parts; each slot is the page width by its [HomeASlotArea.height], starting at the part's heading.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.runtime.Composable

@Composable
fun HomeATodaySlot(
    area: HomeASlotArea,
    context: HomeAMusicContext,
) {
    HomeAToday(area, context)
}

@Composable
fun HomeANewSlot(
    area: HomeASlotArea,
    context: HomeAMusicContext,
) {
    HomeANew(area, context)
}

@Composable
fun HomeAUsedSlot(
    area: HomeASlotArea,
    context: HomeAMusicContext,
) {
    HomeAUsed(area, context)
}
