/*
 * MetroLoop (Metrolist fork) (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.state

import com.metrolist.shared.model.SongItem

/**
 * Puts [extra] ids into [ordered] beside the neighbors they have in [previous] (T156): above the next one that
 * [ordered] knows, or below the one before when that next one has moved up past it. An id [previous] doesn't
 * know goes to the front.
 */
internal fun placeByNeighbors(
    ordered: List<String>,
    extra: Collection<String>,
    previous: List<String>,
): List<String> {
    val places = HashMap<String, Int>(ordered.size * 2)
    ordered.forEachIndexed { index, id -> places.getOrPut(id) { index } }
    val missing = extra.filterTo(linkedSetOf()) { it !in places }
    if (missing.isEmpty()) return ordered
    val slots = HashMap<Int, MutableList<String>>()
    val known = previous.toHashSet()
    missing.filterTo(slots.getOrPut(0) { mutableListOf() }) { it !in known }
    var above: Int? = null
    val waiting = mutableListOf<String>()

    fun settle(below: Int?) {
        if (waiting.isEmpty()) return
        val last = above
        val slot =
            when {
                below != null && (last == null || below > last) -> below
                last != null -> last + 1
                else -> 0
            }
        slots.getOrPut(slot) { mutableListOf() } += waiting
        waiting.clear()
    }
    previous.distinct().forEach { id ->
        val place = places[id]
        if (place != null) {
            settle(place)
            above = place
        } else if (id in missing) {
            waiting += id
        }
    }
    settle(null)
    return buildList(ordered.size + missing.size) {
        for (index in 0..ordered.size) {
            slots[index]?.let(::addAll)
            ordered.getOrNull(index)?.let(::add)
        }
    }
}

/** The songs whose id is in [order], in that order. */
internal fun List<SongItem>.inOrderOf(order: List<String>): List<SongItem> {
    val byId = associateBy(SongItem::id)
    return order.mapNotNull(byId::get)
}

/**
 * The one-time repair of the Liked order (T156): ids that still wait for the account's answer move to the place
 * their like date has in [newestFirst]. An id without a known date stays where it is.
 */
internal fun placeWaitingLikesByDate(
    order: List<String>,
    waiting: Set<String>,
    newestFirst: List<String>,
): List<String> {
    val dated = newestFirst.toHashSet()
    val moving = order.filter { it in waiting && it in dated }
    return placeByNeighbors(order - moving.toSet(), moving, newestFirst)
}
