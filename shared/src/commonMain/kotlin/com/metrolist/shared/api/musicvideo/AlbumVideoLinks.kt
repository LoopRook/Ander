/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T156: which song a music video belongs to, read from the song's album page.
 */

package com.metrolist.shared.api.musicvideo

import com.metrolist.shared.model.isVideoType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private const val TRACK_CREDITS_PREFIX = "MPTC"
private const val MUSIC_VIDEO_TYPE_ATV = "MUSIC_VIDEO_TYPE_ATV"

/**
 * An album page plays a track's music video where it has one, yet "View song credits" in that row's menu still names the
 * song itself. So the row holds both ids. Null when [response] has no track rows, which is no answer at all.
 */
internal fun parseAlbumVideoLinks(response: JsonObject): List<MusicVideoCounterpart>? {
    val rows = response.findAll("musicResponsiveListItemRenderer").filterIsInstance<JsonObject>().toList()
    if (rows.isEmpty()) return null
    return rows.flatMap { row ->
        val video = (row["playlistItemData"] as? JsonObject)?.text("videoId")
        val type =
            row["flexColumns"]?.findAll("musicVideoType")?.firstNotNullOfOrNull { (it as? JsonPrimitive)?.contentOrNull }
        val song =
            row["menu"]
                ?.findAll("browseId")
                ?.firstNotNullOfOrNull { id -> (id as? JsonPrimitive)?.contentOrNull?.takeIf { it.startsWith(TRACK_CREDITS_PREFIX) } }
                ?.removePrefix(TRACK_CREDITS_PREFIX)
        if (video == null || song.isNullOrBlank() || song == video || !isVideoType(type)) {
            emptyList()
        } else {
            listOf(
                MusicVideoCounterpart(song, video, type, positionMap = null),
                MusicVideoCounterpart(video, song, MUSIC_VIDEO_TYPE_ATV, positionMap = null),
            )
        }
    }
}

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)

private fun JsonElement.findAll(key: String): Sequence<JsonElement> =
    sequence {
        when (val element = this@findAll) {
            is JsonObject -> {
                element.forEach { (name, value) -> if (name == key) yield(value) else yieldAll(value.findAll(key)) }
            }

            is JsonArray -> {
                element.forEach { yieldAll(it.findAll(key)) }
            }

            else -> {
                Unit
            }
        }
    }
