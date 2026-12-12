/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T63: the podcast side's slots of style A. The frame (HomeAPodcastPage) draws the top row and the "Podcasts" title and
 * places one box per part; each slot here fills its box with the part drawn in HomeAPodcastParts.kt. Each slot is the
 * page width by its [HomeASlotArea.height]; for Also unfinished, How long have you got?, New episodes and Your shows the
 * slot starts at the part's heading.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.runtime.Composable

@Composable
fun HomeACarryOnSlot(
    area: HomeASlotArea,
    context: HomeAPodcastContext,
) {
    PodcastACarryOn(area, context)
}

@Composable
fun HomeAAlsoSlot(
    area: HomeASlotArea,
    context: HomeAPodcastContext,
) {
    PodcastAAlso(area, context)
}

@Composable
fun HomeAHowLongSlot(
    area: HomeASlotArea,
    context: HomeAPodcastContext,
) {
    PodcastAHowLong(area, context)
}

@Composable
fun HomeANewEpisodesSlot(
    area: HomeASlotArea,
    context: HomeAPodcastContext,
) {
    PodcastANew(area, context)
}

@Composable
fun HomeAShowsSlot(
    area: HomeASlotArea,
    context: HomeAPodcastContext,
) {
    PodcastAShows(area, context)
}
