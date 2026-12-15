/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T87: the trail of artists visited in the web since the app started. Pure, in memory only; Mural and Slate both draw it.
 */

package com.metrolist.shared.ui.metroloop.home.sound

/** One artist on the trail. [liked] is whether the owner has liked the artist's song (drawn as a ring). */
data class TrailArtist(
    val id: String,
    val name: String,
    val pictureUrl: String?,
    val liked: Boolean = false,
)

/** The trail never grows past this; the oldest artist is dropped first. */
const val WEB_TRAIL_LIMIT = 20

/**
 * Artists visited since the app started, oldest first, each once. Going back to an artist already on the trail moves
 * nothing: it only marks that artist as [currentId].
 */
data class WebTrail(
    val artists: List<TrailArtist> = emptyList(),
    val currentId: String? = null,
) {
    val current: TrailArtist? get() = artists.firstOrNull { it.id == currentId }

    /** The owner arrived at [artist] (a tap on a cover, or the first artist shown). */
    fun visit(artist: TrailArtist): WebTrail {
        val at = artists.indexOfFirst { it.id == artist.id }
        if (at >= 0) {
            // Nothing moves. Only a missing picture is filled in, so a late answer is not lost.
            val known = artists[at]
            val filled = if (known.pictureUrl == null && artist.pictureUrl != null) known.copy(pictureUrl = artist.pictureUrl) else known
            return copy(artists = artists.toMutableList().also { it[at] = filled }, currentId = artist.id)
        }
        return WebTrail((artists + artist).takeLast(WEB_TRAIL_LIMIT), artist.id)
    }

    /** The heart was pressed (or an answer about it arrived) for [id]. An artist not on the trail changes nothing. */
    fun withLiked(
        id: String,
        liked: Boolean,
    ): WebTrail {
        val at = artists.indexOfFirst { it.id == id }
        if (at < 0 || artists[at].liked == liked) return this
        return copy(artists = artists.toMutableList().also { it[at] = it[at].copy(liked = liked) })
    }
}
