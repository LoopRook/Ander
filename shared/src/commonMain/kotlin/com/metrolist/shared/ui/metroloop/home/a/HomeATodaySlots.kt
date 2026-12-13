/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T59: the Three for today, New this week and You used to play these slots of style A's music page. T61 owns this file
 * and draws the real parts; each slot is the page width by its [HomeASlotArea.height], starting at the part's heading.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf

/**
 * T61: the card that is waiting for its replacement after "Not today". The page's section checks read it, so a one-card
 * deck does not lose the whole section while the picks fetch; the timeout inside the card clears it again.
 */
internal object HomeATodayPending {
    val state = mutableStateOf<TodayPending?>(null)
}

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
