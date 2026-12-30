/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: music recognition in Mural and Slate. One large button leads; under it stand the songs it found before, and all of
 * them are a page of their own.
 */

package com.metrolist.android.ui.metroloop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.android.recognition.MusicRecognitionService
import com.metrolist.shared.db.entities.RecognitionHistory
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.clear
import com.metrolist.shared.generated.resources.delete
import com.metrolist.shared.generated.resources.listening
import com.metrolist.shared.generated.resources.metroloop_no_song_match
import com.metrolist.shared.generated.resources.metroloop_page_all_found
import com.metrolist.shared.generated.resources.metroloop_page_found_before
import com.metrolist.shared.generated.resources.no_recognized_songs_hint
import com.metrolist.shared.generated.resources.no_recognized_songs_yet
import com.metrolist.shared.generated.resources.recognition
import com.metrolist.shared.generated.resources.recognition_history
import com.metrolist.shared.generated.resources.recognize
import com.metrolist.shared.generated.resources.search_recognized_songs
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.page.OnSheet
import com.metrolist.shared.ui.metroloop.page.PageBackground
import com.metrolist.shared.ui.metroloop.page.PageColors
import com.metrolist.shared.ui.metroloop.page.PageHeading
import com.metrolist.shared.ui.metroloop.page.PageIconButton
import com.metrolist.shared.ui.metroloop.page.PageKit
import com.metrolist.shared.ui.metroloop.page.PageLink
import com.metrolist.shared.ui.metroloop.page.PageList
import com.metrolist.shared.ui.metroloop.page.PageMessage
import com.metrolist.shared.ui.metroloop.page.PageNoMatch
import com.metrolist.shared.ui.metroloop.page.PageRow
import com.metrolist.shared.ui.metroloop.page.PageTitle
import com.metrolist.shared.ui.metroloop.page.PageTopRow
import com.metrolist.shared.ui.metroloop.page.rememberPageKit
import com.metrolist.shared.ui.navigation.Screen
import kotlinx.coroutines.delay
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.jetbrains.compose.resources.stringResource
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** How many of the songs found before stand under the button. */
private const val FOUND_SHOWN = 3

/** [icon] is null once a song is found: the song takes the button's place. [content] says how it is going. */
@Composable
internal fun RecognitionPage(
    look: HomeLook,
    icon: ImageVector?,
    canPress: Boolean,
    isListening: Boolean,
    onPress: () -> Unit,
    found: List<RecognitionHistory>,
    onBack: () -> Unit,
    onAllFound: () -> Unit,
    onPlay: (RecognitionHistory) -> Unit,
    content: @Composable () -> Unit,
) {
    val kit = rememberPageKit(look)
    val bottom = openedPageBottom(searches = false)
    PageBackground(kit) {
        PageList(kit, rememberLazyListState(), bottom) {
            item(key = "top", contentType = "top") {
                PageTopRow(kit, onBack) {
                    PageIconButton(kit, MetrolistIcons.Outlined.History, stringResource(Res.string.recognition_history), onAllFound)
                }
            }
            item(key = "title", contentType = "title") { PageTitle(kit, stringResource(Res.string.recognition)) }
            item(key = "button", contentType = "button") {
                Column(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (icon != null) RecognizeButton(kit, icon, canPress, isListening, onPress)
                    if (isListening) ListeningTime(kit)
                    PageColors(kit, content = content)
                }
            }
            if (found.isNotEmpty() && !isListening) {
                item(key = "found", contentType = "heading") {
                    PageHeading(kit, stringResource(Res.string.metroloop_page_found_before), top = 12.dp)
                }
                itemsIndexed(
                    found.take(FOUND_SHOWN),
                    key = { _, it -> it.id },
                    contentType = { _, _ -> OnSheet("found", "row") },
                ) { index, entry -> FoundRow(kit, entry, index == 0, showsDay = true, onPlay) }
                if (found.size > FOUND_SHOWN) {
                    item(key = "all", contentType = OnSheet("found", "link")) {
                        PageLink(kit, stringResource(Res.string.metroloop_page_all_found, found.size), onAllFound)
                    }
                }
            }
        }
    }
}

/** Black and round in Mural, a dark panel in Slate, where red only means play. It grows a little with the sound it hears. */
@Composable
private fun RecognizeButton(
    kit: PageKit,
    icon: ImageVector,
    canPress: Boolean,
    isListening: Boolean,
    onPress: () -> Unit,
) {
    val label = stringResource(if (isListening) Res.string.cancel else Res.string.recognize)
    val level = MusicRecognitionService.audioLevel.collectAsState()
    val fill = if (kit.slate) kit.look.panelDark else kit.look.ink
    val ink = if (kit.slate) kit.onDarkPanel().ink else kit.look.background
    Box(
        Modifier
            .size(196.dp)
            .graphicsLayer {
                val scale = if (isListening) 1f + level.value.coerceIn(0f, 1f) * 0.06f else 1f
                scaleX = scale
                scaleY = scale
            }.clip(if (kit.slate) RoundedCornerShape(2.dp) else CircleShape)
            .background(fill)
            .then(
                if (canPress) {
                    Modifier.semantics { contentDescription = label }.clickable(role = Role.Button, onClick = onPress)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(84.dp)) }
}

@Composable
private fun ListeningTime(kit: PageKit) {
    var seconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            seconds++
        }
    }
    val time = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(Res.string.listening), style = kit.title(kit.big(24f), kit.look.ink, -0.02f))
        Text(time, Modifier.clearAndSetSemantics { }, style = kit.text(15f, kit.soft))
    }
}

/** A song found before. A tap plays it when the app knows it. */
@Composable
private fun FoundRow(
    kit: PageKit,
    entry: RecognitionHistory,
    first: Boolean,
    showsDay: Boolean,
    onPlay: (RecognitionHistory) -> Unit,
    modifier: Modifier = Modifier,
    onDelete: ((RecognitionHistory) -> Unit)? = null,
) {
    val time =
        remember(entry.recognizedAt, showsDay) {
            val at = Instant.ofEpochMilli(entry.recognizedAt.toInstant(TimeZone.UTC).toEpochMilliseconds()).atZone(ZoneId.systemDefault())
            val format =
                if (showsDay) {
                    DateTimeFormatter.ofLocalizedDate(
                        FormatStyle.MEDIUM,
                    )
                } else {
                    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
                }
            format.format(at)
        }
    val playable = remember(entry) { entry.toSongItem() != null }
    PageRow(
        kit,
        title = entry.title,
        line = listOfNotNull(entry.artist, entry.album.takeIf { !showsDay }, time).filter { it.isNotBlank() }.joinToString(", "),
        onClick = { onPlay(entry) },
        modifier = modifier,
        cover = entry.coverArtHqUrl ?: entry.coverArtUrl,
        first = first,
        enabled = playable,
        trailing =
            onDelete?.let { delete ->
                {
                    PageIconButton(
                        kit,
                        MetrolistIcons.Outlined.Delete,
                        stringResource(Res.string.delete),
                        { delete(entry) },
                        tint = kit.sheet.ink,
                    )
                }
            },
    )
}

/** Every song found before, by day. [days] pairs a heading with its songs. */
@Composable
internal fun RecognitionHistoryPage(
    look: HomeLook,
    days: List<Pair<String, List<RecognitionHistory>>>,
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onPlay: (RecognitionHistory) -> Unit,
    onDelete: (RecognitionHistory) -> Unit,
) {
    val kit = rememberPageKit(look)
    val bottom = openedPageBottom(searches = true)
    PageBackground(kit) {
        PageList(kit, rememberLazyListState(), bottom) {
            item(key = "top", contentType = "top") {
                PageTopRow(kit, onBack) {
                    PageIconButton(
                        kit,
                        MetrolistIcons.Outlined.Delete,
                        stringResource(Res.string.clear),
                        onClear,
                        enabled = days.isNotEmpty(),
                    )
                }
            }
            item(key = "title", contentType = "title") { PageTitle(kit, stringResource(Res.string.recognition_history)) }
            if (days.isEmpty()) {
                item(key = "empty") {
                    if (query.isNotBlank()) {
                        PageNoMatch(kit, stringResource(Res.string.metroloop_no_song_match, query.trim()))
                    } else {
                        PageMessage(
                            kit,
                            title = stringResource(Res.string.no_recognized_songs_yet),
                            line = stringResource(Res.string.no_recognized_songs_hint),
                        )
                    }
                }
            }
            days.forEach { (day, entries) ->
                item(key = "day_$day", contentType = "heading") { PageHeading(kit, day) }
                itemsIndexed(entries, key = { _, it -> it.id }, contentType = { _, _ -> OnSheet(day, "row") }) { index, entry ->
                    FoundRow(kit, entry, index == 0, showsDay = false, onPlay, Modifier.animateItem(), onDelete)
                }
            }
        }
        OpenedPageSearch(
            look = look,
            place = Screen.RecognitionHistory,
            hint = stringResource(Res.string.search_recognized_songs),
            query = query,
            onQueryChange = onQueryChange,
        )
    }
}
