/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: an artist in Mural and Slate: the photo leads with the name and play on it, then Subscribe, Shuffle and Radio, the
 * top songs, and every other shelf as three covers. About the artist closes the page.
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.artist_about_title
import com.metrolist.shared.generated.resources.artist_actions
import com.metrolist.shared.generated.resources.artist_latest_release
import com.metrolist.shared.generated.resources.artist_subscriber_count
import com.metrolist.shared.generated.resources.metroloop_page_all_songs
import com.metrolist.shared.generated.resources.monthly_audience_short
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.radio
import com.metrolist.shared.generated.resources.see_all
import com.metrolist.shared.generated.resources.show_more
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.subscribe
import com.metrolist.shared.generated.resources.subscribed
import com.metrolist.shared.generated.resources.top_tracks
import com.metrolist.shared.generated.resources.unblock
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistPageResult
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.isVideoShelf
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.displayTitle
import com.metrolist.shared.state.AlbumLikeState
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.SubscribeConfetti
import com.metrolist.shared.ui.components.VideoShelf
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.isLikedAsState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.a.MixCoverShape
import com.metrolist.shared.ui.metroloop.home.a.MixShapeKind
import com.metrolist.shared.ui.metroloop.library.ChoiceRow
import com.metrolist.shared.ui.metroloop.library.LibraryChoice
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.utils.monthlyAudienceText
import com.metrolist.shared.utils.parseAudienceCount
import org.jetbrains.compose.resources.stringResource

private const val TOP_TRACKS = 5
private const val OTHER_TRACKS = 4
private const val COVERS = 3

/** What the artist page shows. */
class ArtistPageState(
    val artist: ArtistItem,
    /** Only the name and photo are known so far. */
    val isPlaceholder: Boolean,
    val page: ArtistPageResult,
    val currentSongId: String?,
    val isPlaying: Boolean,
    val loadable: Set<String>,
    val showSubscribe: Boolean,
    val isSubscribed: Boolean,
    val subscribeSuccessCount: Int,
    val description: String?,
    val aboutImage: String?,
    val padding: PaddingValues,
)

class ArtistPageActions(
    val back: () -> Unit,
    val menu: (() -> Unit)?,
    val play: () -> Unit,
    val shuffle: () -> Unit,
    val radio: () -> Unit,
    val subscribe: () -> Unit,
    val unblock: (() -> Unit)?,
    val about: (() -> Unit)?,
    val open: (String, YTItem) -> Unit,
    val openVideo: (String, YTItem) -> Unit,
    val itemMenu: (YTItem) -> Unit,
    val playItem: ((YTItem) -> Unit)?,
    val browse: ((String, String?, String) -> Unit)?,
    val browseVideos: ((String, String?, String) -> Unit)?,
    val seen: ((List<YTItem>) -> Unit)?,
)

@Composable
fun ArtistPage(
    look: HomeLook,
    state: ArtistPageState,
    actions: ArtistPageActions,
    list: LazyListState,
    songContainer: @Composable (SongItem, @Composable () -> Unit) -> Unit,
    continuation: (@Composable (String) -> Unit)?,
    videoLayer: (@Composable (Modifier) -> Unit)?,
    loading: @Composable () -> Unit,
) {
    val artist = state.artist
    val photo = artist.thumbnail ?: artist.banner
    val kit = rememberPageKit(look, photo)
    // The shelves without a page of their own that were opened up here.
    var opened by rememberSaveable(artist.id) { mutableStateOf(emptyList<String>()) }
    PageBackground(kit) {
        PageList(kit, list, bottom = state.padding.calculateBottomPadding()) {
            item(key = "top", contentType = "top") {
                PageTopRow(kit, actions.back) {
                    actions.menu?.let {
                        PageIconButton(
                            kit,
                            MetrolistIcons.Default.MoreVert,
                            stringResource(Res.string.artist_actions),
                            it,
                            Modifier.navigationPopupSource(),
                        )
                    }
                }
            }
            item(key = "artist_header", contentType = "header") {
                PageLead(
                    kit,
                    PageLeadContent(
                        cover = photo,
                        title = artist.displayTitle,
                        line = audienceLine(artist),
                        onPlay = actions.play.takeIf { !state.isPlaceholder },
                    ),
                    mural = PageLeadSizes(320.dp, 42f, 0.dp),
                    slate = PageLeadSizes(300.dp, 46f, 200.dp),
                    picture = { place -> videoLayer?.invoke(place) ?: AsyncImage(url = photo, modifier = place) },
                )
            }
            if (state.isPlaceholder) {
                item(key = "loading", contentType = "loading") { loading() }
                return@PageList
            }
            item(key = "buttons", contentType = "buttons") { ArtistButtons(kit, state, actions) }
            val library = state.page.librarySection
            state.page.sections.forEach { (title, items) ->
                if (title == library) about(kit, state, actions)
                if (items.isNotEmpty() && title != "header") {
                    shelf(
                        kit = kit,
                        state = state,
                        actions = actions,
                        title = title,
                        items = items,
                        isOpened = title in opened,
                        onOpenUp = { opened = opened + title },
                        songContainer = songContainer,
                        continuation = continuation?.takeIf { title in state.loadable },
                    )
                }
            }
            if (library == null) about(kit, state, actions)
        }
    }
}

@Composable
private fun audienceLine(artist: ArtistItem): String? {
    val subscribers = parseAudienceCount(artist.subscribers)?.withLabel { stringResource(Res.string.artist_subscriber_count, it) }
    val monthly = artist.monthlyListeners?.let { monthlyAudienceText(it, stringResource(Res.string.monthly_audience_short)) }
    return listOfNotNull(subscribers, monthly).filter(String::isNotBlank).joinToString(", ").takeIf(String::isNotBlank)
}

@Composable
private fun ArtistButtons(
    kit: PageKit,
    state: ArtistPageState,
    actions: ArtistPageActions,
) {
    val unblock = actions.unblock?.takeIf { BlockedContent.isArtistBlocked(state.artist.id) }
    val subscribe = stringResource(if (state.isSubscribed) Res.string.subscribed else Res.string.subscribe)
    val choices =
        listOfNotNull(
            unblock?.let { LibraryChoice(stringResource(Res.string.unblock), onClick = it) },
            if (state.showSubscribe && unblock == null) {
                LibraryChoice(subscribe, selected = state.isSubscribed, onClick = actions.subscribe)
            } else {
                null
            },
            LibraryChoice(stringResource(Res.string.shuffle), opens = true, onClick = actions.shuffle),
            LibraryChoice(stringResource(Res.string.radio), opens = true, onClick = actions.radio),
        )
    Box(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        ChoiceRow(kit.look, choices)
        SubscribeConfetti(state.subscribeSuccessCount, Modifier.matchParentSize())
    }
}

/** The photo of the artist's own page once more, with what is known about them. */
private fun LazyListScope.about(
    kit: PageKit,
    state: ArtistPageState,
    actions: ArtistPageActions,
) {
    val open = actions.about ?: return
    item(key = "artist_about", contentType = "about") {
        PageLead(
            kit,
            PageLeadContent(
                cover = state.aboutImage,
                title = stringResource(Res.string.artist_about_title),
                line = state.description?.replace('\n', ' ')?.let(::aboutStart),
                onClick = open,
            ),
            mural = PageLeadSizes(210.dp, 34f, 0.dp),
            slate = PageLeadSizes(180.dp, 34f, 124.dp),
            modifier = Modifier.padding(top = 28.dp),
        )
    }
}

/** About three lines beside a cover; the whole text is on the page behind it. */
private const val ABOUT_LETTERS = 110

/** The first words of [text], with dots when there is more. */
private fun aboutStart(text: String): String =
    if (text.length <= ABOUT_LETTERS) text else text.take(ABOUT_LETTERS).substringBeforeLast(' ').trimEnd(' ', ',', '.') + "…"

@Composable
private fun shelfTitle(
    title: String,
    isTop: Boolean,
): String =
    when {
        title == "latest_release" -> stringResource(Res.string.artist_latest_release)
        isTop -> stringResource(Res.string.top_tracks)
        else -> title
    }

private fun LazyListScope.shelf(
    kit: PageKit,
    state: ArtistPageState,
    actions: ArtistPageActions,
    title: String,
    items: List<YTItem>,
    isOpened: Boolean,
    onOpenUp: () -> Unit,
    songContainer: @Composable (SongItem, @Composable () -> Unit) -> Unit,
    continuation: (@Composable (String) -> Unit)?,
) {
    val isTop = title == state.page.topTracksSection
    val untypedVideos = title in state.page.videoSections
    val isVideos = items.isVideoShelf(allowUntypedSongs = untypedVideos)
    val target = state.page.sectionBrowseIds[title]
    val browse = if (isVideos) actions.browseVideos else actions.browse
    val browseId = target?.first
    item(key = "heading_$title", contentType = "heading") { PageHeading(kit, shelfTitle(title, isTop)) }

    if (isVideos) {
        item(key = "videos_$title", contentType = "videos") {
            VideoShelf(
                items = items,
                onItemClick = { actions.openVideo(title, it) },
                onItemLongClick = actions.itemMenu,
                isWide = false,
                contentPadding = PaddingValues(horizontal = kit.headSide),
                currentSongId = rememberUpdatedState(state.currentSongId),
                isPlaying = rememberUpdatedState(state.isPlaying),
                onItemsVisible = actions.seen,
                continuationContent = continuation?.let { more -> { more(title) } },
            )
        }
        if (browseId != null && browse != null) {
            item(key = "all_$title", contentType = "link") {
                val name = shelfTitle(title, isTop)
                PageLink(kit, stringResource(Res.string.see_all), { browse(browseId, target.second, name) }, ink = kit.look.ink)
            }
        }
        return
    }

    val isSongs = items.all { it is SongItem }
    val first =
        when {
            isTop -> TOP_TRACKS
            isSongs -> OTHER_TRACKS
            else -> COVERS
        }
    val shown = if (isOpened) items else items.take(first)
    val release = (items.singleOrNull() as? AlbumItem)?.takeIf { title == "latest_release" }
    when {
        release != null -> {
            item(key = "release", contentType = OnSheet(title, "row")) {
                PageRow(
                    kit,
                    title = release.title,
                    line = listOfNotNull(release.type, release.year).joinToString(", "),
                    onClick = { actions.open(title, release) },
                    cover = release.thumbnail,
                    first = true,
                    onLongClick = { actions.itemMenu(release) },
                    isLiked = AlbumLikeState.isLikedAsState(release.id),
                    trailing = {
                        actions.playItem?.let { play ->
                            PagePlay(kit, 48.dp, stringResource(Res.string.play), { play(release) })
                        }
                    },
                    onMenu = { actions.itemMenu(release) },
                )
            }
        }

        isSongs -> {
            itemsIndexed(
                shown,
                key = { index, item -> "$title:${item.id}:$index" },
                contentType = { _, _ -> OnSheet(title, "row") },
            ) { index, item ->
                val song = item as SongItem
                LaunchedEffect(song.id, song.duration) { actions.seen?.invoke(listOf(song)) }
                songContainer(song) {
                    PageRow(
                        kit,
                        title = song.title,
                        line = song.album?.name ?: song.artists.joinToString(", ") { it.name },
                        onClick = { actions.open(title, song) },
                        cover = song.previewThumbnailUrl,
                        first = index == 0,
                        onLongClick = { actions.itemMenu(song) },
                        onMenu = { actions.itemMenu(song) },
                        isLiked = SongLikeState.isLikedAsState(song.id),
                        playing = state.isPlaying.takeIf { song.id == state.currentSongId },
                    )
                }
            }
        }

        else -> {
            items(
                shown.chunked(COVERS),
                key = { line -> "$title:${line.first().id}" },
                contentType = { OnSheet(title, "three") },
            ) { line ->
                line.filterIsInstance<SongItem>().takeIf { it.isNotEmpty() }?.let { songs ->
                    LaunchedEffect(songs.map { it.id }) { actions.seen?.invoke(songs) }
                }
                PageThree(kit, line.map { cell(it, title, actions) })
            }
        }
    }

    // The shelf's own page if it has one; otherwise the rest opens here.
    if (browseId != null && browse != null) {
        item(key = "all_$title", contentType = OnSheet(title, "link")) {
            val name = shelfTitle(title, isTop)
            PageLink(
                kit,
                stringResource(if (isTop) Res.string.metroloop_page_all_songs else Res.string.see_all),
                { browse(browseId, target.second, name) },
            )
        }
    } else if (shown.size < items.size || (continuation != null && !isOpened)) {
        item(key = "more_$title", contentType = OnSheet(title, "link")) {
            PageLink(kit, stringResource(Res.string.show_more), onOpenUp, icon = MetrolistIcons.Outlined.KeyboardArrowDown)
        }
    } else if (continuation != null) {
        item(key = "continue_$title", contentType = OnSheet(title, "more")) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) { continuation(title) }
        }
    }
}

@Composable
private fun cell(
    item: YTItem,
    title: String,
    actions: ArtistPageActions,
): PageCell =
    PageCell(
        key = "artist:${item.id}",
        cover = item.thumbnail,
        title = item.displayTitle,
        line =
            when (item) {
                is AlbumItem -> listOfNotNull(item.year, item.type).joinToString(", ")
                is PlaylistItem -> item.songCount ?: item.author
                is SongItem -> item.artists.joinToString(", ") { it.name }
                else -> null
            },
        onClick = { actions.open(title, item) },
        onLongClick = { actions.itemMenu(item) },
        shape = if (item is ArtistItem) remember { MixCoverShape(MixShapeKind.FLOWER) } else null,
        isLiked = item is AlbumItem && AlbumLikeState.isLikedAsState(item.id),
    )
