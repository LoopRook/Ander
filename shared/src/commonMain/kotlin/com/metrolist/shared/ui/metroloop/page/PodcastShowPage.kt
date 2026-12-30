/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: a podcast show in Mural and Slate: the show leads, and play carries on the episode that was started or starts the
 * newest one. Its episodes follow.
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_download
import com.metrolist.shared.generated.resources.add_to_queue
import com.metrolist.shared.generated.resources.episode_actions
import com.metrolist.shared.generated.resources.mark_as_played
import com.metrolist.shared.generated.resources.mark_as_unplayed
import com.metrolist.shared.generated.resources.metroloop_homea_carry_on_show
import com.metrolist.shared.generated.resources.metroloop_no_episode_match
import com.metrolist.shared.generated.resources.metroloop_page_episode_about
import com.metrolist.shared.generated.resources.metroloop_page_newest_first
import com.metrolist.shared.generated.resources.metroloop_page_oldest_first
import com.metrolist.shared.generated.resources.metroloop_podcast_min_left
import com.metrolist.shared.generated.resources.play_latest
import com.metrolist.shared.generated.resources.play_next
import com.metrolist.shared.generated.resources.podcast_actions
import com.metrolist.shared.generated.resources.remove_from_saved_episodes
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.save_episode
import com.metrolist.shared.generated.resources.saved
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.show_less
import com.metrolist.shared.generated.resources.show_more
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PodcastPage
import com.metrolist.shared.ui.components.ExpandableText
import com.metrolist.shared.ui.components.episodeProgressFraction
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.library.ChoiceRow
import com.metrolist.shared.ui.metroloop.library.LibraryChoice
import com.metrolist.shared.ui.navigation.navigationPopupSource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

class PodcastShowState(
    val page: PodcastPage?,
    val loading: Boolean,
    val saving: Boolean,
    val error: String?,
    /** The episodes the search leaves, newest first. */
    val episodes: List<EpisodeItem>,
    /** What is searched for; blank while nothing is. */
    val query: String,
    val oldestFirst: Boolean,
    /** Whether the rest of the episodes is still to come. */
    val hasMore: Boolean,
    val bottom: Dp,
) {
    val searching: Boolean get() = query.isNotBlank()
}

class PodcastShowActions(
    val back: () -> Unit,
    val retry: () -> Unit,
    val playLatest: () -> Unit,
    val toggleSaved: () -> Unit,
    val menu: () -> Unit,
    val channel: ((String) -> Unit)?,
    val oldestFirst: (Boolean) -> Unit,
    val play: (EpisodeItem) -> Unit,
    val details: (EpisodeItem) -> Unit,
    val toggleEpisodeSaved: (EpisodeItem) -> Unit,
    val togglePlayed: (EpisodeItem, Boolean) -> Unit,
    val playNext: (EpisodeItem) -> Unit,
    val addToQueue: (EpisodeItem) -> Unit,
    val download: ((EpisodeItem) -> Unit)?,
    val share: (EpisodeItem) -> Unit,
)

@Composable
fun PodcastShowPage(
    kit: PageKit,
    state: PodcastShowState,
    actions: PodcastShowActions,
    list: LazyListState,
    /** One line about an episode: its date and how long it is. */
    facts: @Composable (EpisodeItem) -> String,
) {
    val page = state.page
    PageList(kit, list, state.bottom) {
        item(key = "top", contentType = "top") {
            PageTopRow(kit, actions.back) {
                if (page != null) {
                    PageIconButton(
                        kit,
                        MetrolistIcons.Default.MoreVert,
                        stringResource(Res.string.podcast_actions),
                        actions.menu,
                        Modifier.navigationPopupSource(),
                    )
                }
            }
        }
        if (page == null) {
            item(key = "waiting") {
                if (state.loading) {
                    PageLoading()
                } else {
                    PageFailed(kit, name = null, onRetry = actions.retry)
                }
            }
            return@PageList
        }
        if (!state.searching) {
            item(key = "lead", contentType = "lead") { ShowLead(kit, page, actions) }
            item(key = "choices", contentType = "choices") {
                Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = if (kit.slate) 12.dp else 4.dp)) {
                    ChoiceRow(
                        kit.look,
                        listOf(
                            LibraryChoice(
                                stringResource(if (page.saved) Res.string.saved else Res.string.save),
                                selected = page.saved,
                                onClick = { if (!state.saving) actions.toggleSaved() },
                            ),
                            LibraryChoice(
                                stringResource(
                                    if (state.oldestFirst) {
                                        Res.string.metroloop_page_oldest_first
                                    } else {
                                        Res.string.metroloop_page_newest_first
                                    },
                                ),
                                opens = true,
                                onClick = { actions.oldestFirst(!state.oldestFirst) },
                            ),
                        ),
                    )
                }
            }
            page.description?.takeIf(String::isNotBlank)?.let { about ->
                item(key = "about", contentType = "about") {
                    CompositionLocalProvider(LocalContentColor provides kit.look.ink) {
                        ExpandableText(
                            text = about,
                            collapsedMaxLines = 2,
                            showMoreText = stringResource(Res.string.show_more),
                            showLessText = stringResource(Res.string.show_less),
                            modifier = Modifier.padding(start = kit.headSide, end = 20.dp, top = 4.dp, bottom = 14.dp),
                        )
                    }
                }
            }
        }
        // The oldest are the last to arrive, so this order waits for all of them.
        val waitsForOldest = state.oldestFirst && state.hasMore && state.error == null
        if (!waitsForOldest) {
            if (state.episodes.isEmpty() && state.searching && !state.hasMore) {
                item(key = "nothing") { PageNoMatch(kit, stringResource(Res.string.metroloop_no_episode_match, state.query)) }
            }
            itemsIndexed(
                if (state.oldestFirst) state.episodes.asReversed() else state.episodes,
                key = { _, episode -> episode.id },
                contentType = { _, _ -> OnSheet("episodes", "episode") },
            ) { index, episode -> EpisodePageRow(kit, episode, index == 0, facts(episode), actions) }
        }
        when {
            state.error != null -> item(key = "error") { PageNotice(kit, state.error, stringResource(Res.string.retry), actions.retry) }
            state.hasMore && (state.loading || waitsForOldest) -> item(key = "more") { PageLoading() }
        }
    }
}

@Composable
private fun progressOf(episode: EpisodeItem): Float? =
    episodeProgressFraction(episode.id, episode.duration, if (episode.markedPlayed) 100 else episode.playbackProgressPercent)

/** "21 min left", for an episode that was started and not finished. */
@Composable
private fun leftOf(
    episode: EpisodeItem,
    progress: Float?,
): String? {
    val length = episode.duration ?: return null
    if (progress == null || progress <= 0f || progress >= 1f) return null
    return stringResource(Res.string.metroloop_podcast_min_left, (length * (1f - progress) / 60f).roundToInt().coerceAtLeast(1))
}

/** How many of the newest episodes are looked at for one to carry on with. */
private const val STARTED_AMONG = 20

@Composable
private fun ShowLead(
    kit: PageKit,
    page: PodcastPage,
    actions: PodcastShowActions,
) {
    val started =
        page.episodes.take(STARTED_AMONG).map { it to progressOf(it) }.firstOrNull { (_, progress) ->
            progress != null &&
                progress > 0f &&
                progress < 1f
        }
    val playable = page.episodes.any { !it.isUnavailable }
    val channel =
        (page.podcast.channelId ?: page.episodes.firstNotNullOfOrNull { e -> e.author?.id?.takeIf { it.startsWith("UC") } })
            ?.takeIf { actions.channel != null }
    PageLead(
        kit,
        PageLeadContent(
            cover = page.podcast.thumbnail,
            title = page.podcast.title,
            line =
                started?.let { (episode, progress) ->
                    listOfNotNull(stringResource(Res.string.metroloop_homea_carry_on_show, episode.title), leftOf(episode, progress))
                        .joinToString(", ")
                },
            onPlay =
                when {
                    started != null && !started.first.isUnavailable -> ({ actions.play(started.first) })
                    playable -> actions.playLatest
                    else -> null
                },
            playLabel =
                started?.let { stringResource(Res.string.metroloop_homea_carry_on_show, it.first.title) }
                    ?: stringResource(Res.string.play_latest),
            link = page.podcast.author,
            onLink = channel?.let { id -> { actions.channel?.invoke(id) } },
        ),
        mural = PageLeadSizes(260.dp, 42f, 0.dp),
        slate = PageLeadSizes(240.dp, 36f, 150.dp),
    )
}

@Composable
private fun EpisodePageRow(
    kit: PageKit,
    episode: EpisodeItem,
    first: Boolean,
    facts: String,
    actions: PodcastShowActions,
) {
    val progress = progressOf(episode)
    val isPlayed = episode.isPlayed || (progress != null && progress >= 1f)
    var showsMenu by remember { mutableStateOf(false) }
    PageRow(
        kit,
        title = episode.title,
        line = leftOf(episode, progress) ?: facts,
        onClick = { actions.play(episode) },
        cover = episode.thumbnail,
        first = first,
        enabled = !episode.isUnavailable,
        onLongClick = { actions.details(episode) },
        titleLines = 2,
        below =
            if (progress != null && progress > 0f) {
                { PageProgress(kit, progress, Modifier.padding(top = 6.dp, end = 8.dp)) }
            } else {
                null
            },
        trailing = {
            Box {
                PageIconButton(
                    kit,
                    MetrolistIcons.Default.MoreVert,
                    stringResource(Res.string.episode_actions),
                    { showsMenu = true },
                    Modifier.navigationPopupSource(),
                    tint = kit.sheet.ink,
                )
                EpisodeMenu(episode, isPlayed, showsMenu, { showsMenu = false }, actions)
            }
        },
    )
}

@Composable
private fun EpisodeMenu(
    episode: EpisodeItem,
    isPlayed: Boolean,
    shown: Boolean,
    onDismiss: () -> Unit,
    actions: PodcastShowActions,
) {
    val canTogglePlayed = !(if (isPlayed) episode.markUnplayedToken else episode.markPlayedToken).isNullOrBlank()
    DropdownMenu(shown, onDismiss) {
        @Composable
        fun choice(
            text: String,
            enabled: Boolean = true,
            action: () -> Unit,
        ) = DropdownMenuItem(
            text = { Text(text) },
            enabled = enabled,
            onClick = {
                onDismiss()
                action()
            },
        )
        choice(stringResource(Res.string.metroloop_page_episode_about)) { actions.details(episode) }
        choice(stringResource(if (episode.saved) Res.string.remove_from_saved_episodes else Res.string.save_episode)) {
            actions.toggleEpisodeSaved(episode)
        }
        if (canTogglePlayed) {
            choice(stringResource(if (isPlayed) Res.string.mark_as_unplayed else Res.string.mark_as_played)) {
                actions.togglePlayed(episode, !isPlayed)
            }
        }
        choice(stringResource(Res.string.play_next), !episode.isUnavailable) { actions.playNext(episode) }
        choice(stringResource(Res.string.add_to_queue), !episode.isUnavailable) { actions.addToQueue(episode) }
        actions.download?.let { download ->
            choice(stringResource(Res.string.action_download), !episode.isUnavailable) { download(episode) }
        }
        choice(stringResource(Res.string.share)) { actions.share(episode) }
    }
}

/** How far something is: an episode you started, a song on its way to the phone. */
@Composable
fun PageProgress(
    kit: PageKit,
    progress: Float,
    modifier: Modifier = Modifier,
    /** The page's own ink where no sheet lies under it. */
    ink: Color = kit.sheet.ink,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(kit.pieceShape)
            .background(ink.copy(alpha = 0.16f)),
    ) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp).background(ink))
    }
}
