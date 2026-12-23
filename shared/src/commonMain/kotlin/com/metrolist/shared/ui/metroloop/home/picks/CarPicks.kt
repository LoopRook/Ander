/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T137: what Android Auto shows of the day's picks. The car may ask at any moment and must never wait, so a part the new
 * day has not answered yet is filled from the day before. Once it is answered, the car and the phone's Home show the same.
 */

package com.metrolist.shared.ui.metroloop.home.picks

import com.metrolist.shared.model.SongItem

/** The songs of Your Mix and the picks of Three for today, in the order the phone shows them. */
data class CarPicks(
    val mix: List<SongItem> = emptyList(),
    val today: List<TodayPick> = emptyList(),
)

/** Exactly what the phone's Home shows. */
internal fun HomePicksState.carPicks(): CarPicks = CarPicks(mix = mix?.songs.orEmpty(), today = today)

/** The saved day, with the day before in the places that are not answered yet. */
internal fun SavedPicks.carPicks(): CarPicks = CarPicks(mix = carMix()?.songs.orEmpty(), today = carToday())

/** The mix of the day once it is settled; before that the last one that was. */
internal fun SavedPicks.carMix(): YourMix? {
    val own = mixOf(leaderId)?.takeIf { it.songs.isNotEmpty() }
    return own?.takeIf { leaderId in mixSettled } ?: previousMix?.takeIf { it.songs.isNotEmpty() } ?: own
}

/** One pick per kind. A kind answered today is today's own answer, also when that is nothing; the others are the last ones. */
internal fun SavedPicks.carToday(): List<TodayPick> =
    PickKind.entries
        .mapNotNull { kind ->
            today.firstOrNull { it.kind == kind }
                ?: previousToday
                    .takeUnless { madeKey(kind) in made }
                    ?.firstOrNull { it.kind == kind && !hidden.hides(it.item.id, day) && today.none { own -> own.item.id == it.item.id } }
        }
