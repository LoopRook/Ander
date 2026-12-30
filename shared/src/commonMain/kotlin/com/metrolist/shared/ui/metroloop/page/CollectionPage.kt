/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: albums, playlists and the lists the app keeps, in Mural and Slate (owner, album option A: the cover leads). The
 * pages stay Metrolist's own, with all they can do: where [LocalCollectionPage] holds a page, their header, sort line and
 * song rows are drawn here instead.
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_download
import com.metrolist.shared.generated.resources.add_a_song
import com.metrolist.shared.generated.resources.add_to_favorites
import com.metrolist.shared.generated.resources.add_to_playlist
import com.metrolist.shared.generated.resources.metroloop_no_liked_match
import com.metrolist.shared.generated.resources.metroloop_no_song_match
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.n_song
import com.metrolist.shared.generated.resources.remove_download
import com.metrolist.shared.generated.resources.remove_from_favorites
import com.metrolist.shared.generated.resources.show_less
import com.metrolist.shared.generated.resources.show_more
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PlaylistSongSort
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.allowsReordering
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.ui.components.AlbumHeaderArtwork
import com.metrolist.shared.ui.components.EpisodePlayedIndicator
import com.metrolist.shared.ui.components.ExpandableText
import com.metrolist.shared.ui.components.ItemStatusBadges
import com.metrolist.shared.ui.components.MixToggle
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.shared.ui.components.PlaylistHeaderArtwork
import com.metrolist.shared.ui.components.PlaylistOrderControlsText
import com.metrolist.shared.ui.components.ReorderToggleButton
import com.metrolist.shared.ui.components.UnavailableSongTaps
import com.metrolist.shared.ui.components.albumMetadataText
import com.metrolist.shared.ui.components.currentSongSemantics
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.libraryCover
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.fadeUnderClock
import com.metrolist.shared.ui.metroloop.home.scrolledPx
import com.metrolist.shared.ui.metroloop.library.libraryTopPadding
import com.metrolist.shared.ui.navigation.navigationPopupSource
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What the host adds to Metrolist's page. */
class CollectionPage(
    val kit: PageKit,
    val onBack: () -> Unit,
    /** The picture that leads, where it is not the page's own. */
    val cover: String? = null,
    val isDownloaded: Boolean = false,
    val onDownload: (() -> Unit)? = null,
    val onAddToPlaylist: (() -> Unit)? = null,
    /** Asked for from the three dots on an album; a playlist keeps its sort line in view. */
    val showsSort: Boolean = true,
    val sizes: CollectionSizes = CollectionSizes.Playlist,
    /** The artist every row has in common, so the rows leave it out. */
    val commonArtist: String? = null,
    /** Names this page's play buttons in PressWaits. */
    val waitKey: String? = null,
    /** The page's own buttons at the top right. */
    val topActions: @Composable RowScope.() -> Unit = {},
)

/** How large the lead is, by the mockups. */
enum class CollectionSizes(
    internal val mural: PageLeadSizes,
    internal val slate: PageLeadSizes,
) {
    Album(PageLeadSizes(300.dp, 42f, 0.dp), PageLeadSizes(280.dp, 46f, 200.dp)),
    Kept(PageLeadSizes(240.dp, 42f, 0.dp), PageLeadSizes(220.dp, 46f, 140.dp)),
    Playlist(PageLeadSizes(250.dp, 42f, 0.dp), PageLeadSizes(230.dp, 36f, 130.dp)),
}

/** The page a long list of songs is drawn on, or null for Metrolist's own. */
val LocalCollectionPage = staticCompositionLocalOf<CollectionPage?> { null }

/** Puts [page]'s background behind [content] and has Metrolist's page drawn its way; null leaves everything as it is. */
@Composable
fun CollectionPageGround(
    page: CollectionPage?,
    content: @Composable BoxScope.() -> Unit,
) {
    if (page == null) {
        Box(Modifier.fillMaxSize(), content = content)
    } else {
        PageBackground(page.kit) { CompositionLocalProvider(LocalCollectionPage provides page) { content() } }
    }
}

/** Where a row stands on its sheet. */
private class RowPlace(
    val first: Boolean,
    val selected: Boolean,
)

private val LocalRowPlace = compositionLocalOf { RowPlace(first = false, selected = false) }

/** The list's own ground: it fades out under the clock and Slate's sheets lie behind the songs. */
@Composable
internal fun Modifier.collectionGround(
    page: CollectionPage?,
    state: LazyListState,
): Modifier = if (page == null) this else fadeUnderClock { state.scrolledPx() }.pageSheets(page.kit, state)

/** [classic] gives way to the page's own top, unless a bar stands above the list already. */
@Composable
internal fun collectionPadding(
    page: CollectionPage?,
    classic: PaddingValues,
): PaddingValues {
    if (page == null) return classic
    val bar = classic.calculateTopPadding()
    return PaddingValues(top = if (bar > 0.dp) bar + 8.dp else libraryTopPadding(), bottom = classic.calculateBottomPadding() + 28.dp)
}

/** The content type of the page's songs: one sheet in Slate. */
internal fun CollectionPage?.songs(type: String = "song"): Any = if (this == null) type else OnSheet("songs", type)

/** Back, the picture with the name and play on it, and the row of buttons. While a search is on only Back stays. */
@Composable
internal fun CollectionHead(
    page: CollectionPage,
    title: String,
    line: String,
    searching: Boolean,
    picture: @Composable (Modifier) -> Unit,
    onPlay: (() -> Unit)?,
    onShuffle: (() -> Unit)?,
    isFavorite: Boolean,
    onFavorite: (() -> Unit)?,
    onMore: (() -> Unit)?,
    modifier: Modifier = Modifier,
    link: String? = null,
    onLink: (() -> Unit)? = null,
    description: String? = null,
    below: (@Composable () -> Unit)? = null,
) {
    val kit = page.kit
    Column(modifier.fillMaxWidth()) {
        PageTopRow(kit, page.onBack, actions = page.topActions)
        if (searching) return@Column
        PageLead(
            kit,
            PageLeadContent(
                cover = page.cover,
                title = title,
                line = line,
                onPlay = onPlay,
                waitKey = page.waitKey,
                link = link,
                onLink = onLink,
            ),
            mural = page.sizes.mural,
            slate = page.sizes.slate,
            picture = if (page.cover != null) null else picture,
        )
        Row(
            Modifier.fillMaxWidth().padding(start = if (kit.slate) 16.dp else 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            onShuffle?.let { PageIconButton(kit, MetrolistIcons.Default.Shuffle, stringResource(Res.string.shuffle), it) }
            onFavorite?.let {
                PageIconButton(
                    kit,
                    if (isFavorite) MetrolistIcons.Filled.Favorite else MetrolistIcons.Default.FavoriteBorder,
                    stringResource(if (isFavorite) Res.string.remove_from_favorites else Res.string.add_to_favorites),
                    it,
                    tint = if (isFavorite) kit.look.heart else kit.look.ink,
                )
            }
            page.onDownload?.let {
                PageIconButton(
                    kit,
                    if (page.isDownloaded) MetrolistIcons.Outlined.OfflinePin else MetrolistIcons.Default.Download,
                    stringResource(if (page.isDownloaded) Res.string.remove_download else Res.string.action_download),
                    it,
                )
            }
            page.onAddToPlaylist?.let {
                PageIconButton(kit, MetrolistIcons.AutoMirrored.Filled.PlaylistAdd, stringResource(Res.string.add_to_playlist), it)
            }
            Spacer(Modifier.weight(1f))
            onMore?.let {
                PageIconButton(
                    kit,
                    MetrolistIcons.Default.MoreVert,
                    stringResource(Res.string.more_options),
                    it,
                    Modifier.navigationPopupSource(),
                )
            }
        }
        below?.let { Column(Modifier.padding(start = kit.headSide, end = 20.dp, bottom = 8.dp)) { it() } }
        description?.takeIf(String::isNotBlank)?.let {
            CompositionLocalProvider(LocalContentColor provides kit.look.ink) {
                ExpandableText(
                    text = it,
                    collapsedMaxLines = 2,
                    showMoreText = stringResource(Res.string.show_more),
                    showLessText = stringResource(Res.string.show_less),
                    modifier = Modifier.padding(start = kit.headSide, end = 20.dp, bottom = 12.dp),
                )
            }
        }
    }
}

/** What the songs are sorted by, and the handle for moving them. */
@Composable
internal fun CollectionOrder(
    page: CollectionPage,
    text: PlaylistOrderControlsText,
    sort: PlaylistSongSort,
    direction: SortDirection,
    reorderMode: Boolean,
    canReorder: Boolean,
    onSort: (PlaylistSongSort) -> Unit,
    onDirection: (SortDirection) -> Unit,
    onReorderMode: (Boolean) -> Unit,
) {
    PageSort(
        page.kit,
        options = text.sortLabels.keys.toList(),
        selected = sort,
        label = { text.sortLabels.getValue(it) },
        onSelect = onSort,
        direction = direction.takeIf { sort != PlaylistSongSort.ORIGINAL },
        onDirection = onDirection,
        enabled = !reorderMode,
    ) {
        if (canReorder) {
            ReorderToggleButton(
                reorderMode = reorderMode,
                canReorder = sort.allowsReordering(),
                onReorderModeChange = onReorderMode,
                reorderLabel = text.reorder,
                lockLabel = text.lock,
            )
        }
    }
}

/** Metrolist's grouped row without its rounded ground: the page or the sheet is the ground here. */
@Composable
internal fun CollectionRowGround(
    index: Int,
    isSelected: Boolean,
    modifier: Modifier,
    container: @Composable (@Composable () -> Unit) -> Unit,
    content: @Composable () -> Unit,
) {
    Box(modifier) {
        CompositionLocalProvider(LocalRowPlace provides RowPlace(first = index == 0, selected = isSelected)) { container(content) }
    }
}

/** One song of the page. It takes what Metrolist's row takes. */
@Composable
internal fun CollectionSongRow(
    page: CollectionPage,
    song: SongItem,
    index: Int?,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isDownloaded: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onShowMenu: () -> Unit,
    modifier: Modifier,
    leadingContent: (@Composable () -> Unit)?,
    trailingContent: (@Composable () -> Unit)?,
) {
    val kit = page.kit
    val place = LocalRowPlace.current
    val ink = kit.sheet.ink
    val soft = kit.listSoft
    val shown = SongMetadataState.displayed(song)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = if (kit.slate) 12.dp else 0.dp)
            .drawBehind {
                if (place.selected) drawRect(ink.copy(alpha = 0.1f))
                if (kit.slate && !place.first) drawLine(ink.copy(alpha = 0.1f), Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
            }.currentSongSemantics(isCurrent, isPlaying)
            .combinedClickable(
                role = Role.Button,
                onLongClick = onLongClick,
                onClick = {
                    if (enabled) {
                        onClick()
                    } else if (song.isUnavailable) {
                        UnavailableSongTaps.tapped()
                    }
                },
            ).semantics { if (place.selected) selected = true }
            .heightIn(min = if (kit.slate) 66.dp else 64.dp)
            .padding(start = if (kit.slate) 16.dp else 20.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fade = Modifier.alpha(if (enabled) 1f else 0.5f)
        leadingContent?.let {
            CompositionLocalProvider(
                LocalContentColor provides ink,
            ) { Box(Modifier.width(44.dp), contentAlignment = Alignment.CenterStart) { it() } }
        }
        if (index != null) {
            Text((index + 1).toString(), fade.widthIn(min = 42.dp), style = kit.text(15f, soft), maxLines = 1)
        } else {
            AsyncImage(url = song.previewThumbnailUrl, modifier = fade.padding(end = 14.dp).size(52.dp).clip(kit.coverShape()))
        }
        Column(fade.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isCurrent) NowPlayingBars(isPlaying, ink, Modifier.padding(end = 6.dp).size(18.dp))
                Text(
                    shown.title,
                    style = kit.text(15.5f, ink, FontWeight.Bold),
                    maxLines = if (!shown.isPodcast && Settings.shared.multilineSongTitles) 3 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val artists = shown.artists.joinToString(", ") { it.name }.takeIf { it.isNotBlank() && it != page.commonArtist }
            val length = shown.duration?.let { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowMarks(kit) { ItemStatusBadges(shown, isDownloaded) }
                artists?.let {
                    Text(it, Modifier.weight(1f, fill = false), style = kit.text(13f, soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                length?.let { Text(if (artists == null) it else " · $it", style = kit.text(13f, soft), maxLines = 1, softWrap = false) }
            }
            if (song.isPodcast) EpisodePlayedIndicator(song.id, song.duration)
        }
        CompositionLocalProvider(LocalContentColor provides ink) {
            if (trailingContent != null) {
                trailingContent()
            } else {
                PageIconButton(
                    kit,
                    MetrolistIcons.Default.MoreVert,
                    stringResource(Res.string.more_options),
                    onShowMenu,
                    Modifier.navigationPopupSource(),
                    tint = ink,
                )
            }
        }
    }
}

/** The first row of a playlist you can change. */
@Composable
internal fun CollectionAddSong(
    page: CollectionPage,
    onClick: () -> Unit,
) {
    val kit = page.kit
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = if (kit.slate) 12.dp else 0.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = if (kit.slate) 16.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(MetrolistIcons.Default.Add, contentDescription = null, tint = kit.sheet.ink, modifier = Modifier.size(22.dp))
        Text(stringResource(Res.string.add_a_song), style = kit.text(16f, kit.sheet.ink, FontWeight.Bold))
    }
}

/** Three other versions of an album to a line. */
@Composable
internal fun CollectionAlbums(
    page: CollectionPage,
    albums: List<AlbumItem>,
    onOpen: (AlbumItem) -> Unit,
) {
    PageThree(
        page.kit,
        albums.map { PageCell(key = "version:${it.id}", cover = it.thumbnail, title = it.title, line = it.year, onClick = { onOpen(it) }) },
    )
}

/** The room beside Metrolist's rows; the page's own rows bring theirs. */
internal fun CollectionPage?.side(classic: Dp): Dp = if (this == null) classic else 0.dp

/** An album's cover with its name, its artist and play on it. */
@Composable
internal fun AlbumLead(
    page: CollectionPage,
    album: AlbumItem,
    songs: List<SongItem>,
    description: String?,
    searching: Boolean,
    onPlay: (() -> Unit)?,
    onShuffle: (() -> Unit)?,
    isFavorite: Boolean,
    onFavorite: (() -> Unit)?,
    onMore: (() -> Unit)?,
    onArtistClick: (String) -> Unit,
) {
    val artist = album.artists.firstOrNull { it.id != null }
    CollectionHead(
        page = page,
        title = album.title,
        line = albumMetadataText(album, songs),
        searching = searching,
        picture = { AlbumHeaderArtwork(album, it, if (page.kit.slate) 0.dp else 32.dp) },
        onPlay = onPlay,
        onShuffle = onShuffle,
        isFavorite = isFavorite,
        onFavorite = onFavorite,
        onMore = onMore,
        link = album.artists.joinToString(", ") { it.name }.takeIf(String::isNotBlank),
        onLink = artist?.id?.let { id -> { onArtistClick(id) } },
        description = description,
    )
}

/** A playlist's cover with its name, who made it and play on it. */
@Composable
internal fun PlaylistLead(
    page: CollectionPage,
    playlist: PlaylistItem?,
    cover: DrawableResource?,
    previewThumbnail: String?,
    fallbackIcon: ImageVector?,
    line: String,
    searching: Boolean,
    onPlay: (() -> Unit)?,
    onShuffle: (() -> Unit)?,
    isFavorite: Boolean,
    onFavorite: (() -> Unit)?,
    onMore: (() -> Unit)?,
    onAuthorClick: ((String) -> Unit)?,
    isMixed: Boolean,
    onMixedChange: ((Boolean) -> Unit)?,
) {
    val authorId = playlist?.authorId
    CollectionHead(
        page = page,
        title = playlist?.title.orEmpty(),
        line = line,
        searching = searching,
        picture = {
            PlaylistHeaderArtwork(
                playlist = playlist,
                cover = cover ?: playlist?.let(::libraryCover),
                previewThumbnail = previewThumbnail,
                fallbackIcon = fallbackIcon,
                modifier = it,
            )
        },
        onPlay = onPlay,
        onShuffle = onShuffle,
        isFavorite = isFavorite,
        onFavorite = onFavorite,
        onMore = onMore,
        link = playlist?.author?.takeIf(String::isNotBlank),
        onLink = if (authorId != null && onAuthorClick != null) ({ onAuthorClick(authorId) }) else null,
        description = playlist?.description,
        below = onMixedChange?.let { change -> { MixToggle(isMixed, change) } },
    )
}

/** The head of a plain list of songs (Your Mix): it leads with the first song's cover, like Liked. */
@Composable
fun SongListHead(
    page: CollectionPage,
    title: String,
    count: Int,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    CollectionHead(
        page = page,
        title = title,
        line = pluralStringResource(Res.plurals.n_song, count, count),
        searching = false,
        picture = {},
        onPlay = onPlay,
        onShuffle = onShuffle,
        isFavorite = false,
        onFavorite = null,
        onMore = null,
    )
}

/** T163: the search left no song: one plain line where the songs stood. */
@Composable
fun CollectionNoMatch(
    page: CollectionPage,
    query: String,
    liked: Boolean = false,
) {
    val words = if (liked) Res.string.metroloop_no_liked_match else Res.string.metroloop_no_song_match
    PageNoMatch(page.kit, stringResource(words, query.trim()))
}

/** T163: a list of songs with nothing in it yet, in Mural and Slate; nothing elsewhere. */
@Composable
fun CollectionEmpty(
    title: String,
    line: String,
) {
    LocalCollectionPage.current?.let { PageMessage(it.kit, title, line) }
}
