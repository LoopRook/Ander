/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: See all in Mural and Slate, opened from a heading on Home or an artist's page: the first one large, the rest three
 * to a line. A list of songs is rows with Play and Shuffle over them, a list of moods is rows that open.
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.browse
import com.metrolist.shared.generated.resources.nothing_to_show
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.BrowsePageData
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.playableSongs
import com.metrolist.shared.settings.displayTitle
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.explore.exploreLine
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.a.MixCoverShape
import com.metrolist.shared.ui.metroloop.home.a.MixShapeKind
import org.jetbrains.compose.resources.stringResource

private const val COVERS = 3

class BrowsePageState(
    val page: BrowsePageData,
    val title: String?,
    val loading: Boolean,
    val hasMore: Boolean,
    val error: String?,
    val currentSongId: String?,
    val isPlaying: Boolean,
    val bottom: Dp,
)

class BrowsePageActions(
    val back: () -> Unit,
    val retry: () -> Unit,
    val open: (YTItem, List<SongItem>) -> Unit,
    val menu: ((YTItem) -> Unit)?,
    val isEnabled: (YTItem) -> Boolean,
)

@Composable
fun BrowsePage(
    look: HomeLook,
    state: BrowsePageState,
    actions: BrowsePageActions,
    /** Play and Shuffle over a list of songs; it finds the page in [LocalCollectionPage]. */
    header: (@Composable () -> Unit)?,
    songContainer: @Composable (SongItem, @Composable () -> Unit) -> Unit,
    /** Loads the next part once it is on screen. */
    more: @Composable () -> Unit,
) {
    val sections = state.page.sections.filter { it.items.isNotEmpty() }
    val first =
        sections
            .firstOrNull()
            ?.items
            ?.firstOrNull()
            ?.takeIf { it !is BrowseItem && it !is SongItem && it !is EpisodeItem }
    // A list of songs with Play leads with its first song's cover, and that head holds Back and the title too.
    val songs = sections.firstOrNull()?.items?.firstOrNull() as? SongItem
    val head = header?.takeIf { songs != null }
    val kit = rememberPageKit(look, (first ?: songs)?.thumbnail)
    val name = state.title.orEmpty().ifBlank { stringResource(Res.string.browse) }
    val list = rememberLazyListState()
    PageBackground(kit) {
        PageList(kit, list, state.bottom) {
            if (head != null) {
                item(key = "head", contentType = "head") {
                    val page =
                        remember(kit, actions.back) {
                            CollectionPage(kit, actions.back, cover = songs?.thumbnail, sizes = CollectionSizes.Kept)
                        }
                    CompositionLocalProvider(LocalCollectionPage provides page) { head() }
                }
            } else {
                item(key = "top", contentType = "top") { PageTopRow(kit, actions.back) }
                item(key = "title", contentType = "title") { PageTitle(kit, name, Modifier.padding(bottom = 12.dp)) }
            }
            when {
                state.error != null && sections.isEmpty() -> {
                    item(key = "error") { PageNotice(kit, state.error, stringResource(Res.string.retry), actions.retry) }
                }

                state.loading && sections.isEmpty() -> {
                    item(key = "loading") { PageLoading() }
                }

                sections.isEmpty() && !state.hasMore -> {
                    item(key = "nothing") { PageNotice(kit, stringResource(Res.string.nothing_to_show)) }
                }

                else -> {
                    if (first != null) {
                        item(key = "lead", contentType = "lead") {
                            val songs = remember(sections) { sections.first().items.playableSongs() }
                            PageLead(
                                kit,
                                PageLeadContent(
                                    cover = first.thumbnail,
                                    title = first.displayTitle,
                                    line = browseLine(first),
                                    onClick = { actions.open(first, songs) },
                                    onLongClick = actions.menu?.let { menu -> { menu(first) } },
                                ),
                                mural = PageLeadSizes(210.dp, 34f, 0.dp),
                                slate = PageLeadSizes(180.dp, 34f, 124.dp),
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                    }
                    sections.forEachIndexed { index, section ->
                        val items = if (index == 0 && first != null) section.items.drop(1) else section.items
                        val showsTitle =
                            section.title.isNotBlank() && section.title != name && (sections.size > 1 || state.page.title.isNullOrBlank())
                        browseSection(kit, index, section, items, showsTitle, state, actions, songContainer)
                    }
                    if (state.error != null) {
                        item(key = "error") { PageNotice(kit, state.error, stringResource(Res.string.retry), actions.retry) }
                    }
                    item(key = "more") { more() }
                }
            }
        }
    }
}

private fun LazyListScope.browseSection(
    kit: PageKit,
    index: Int,
    section: HomeSection,
    items: List<YTItem>,
    showsTitle: Boolean,
    state: BrowsePageState,
    actions: BrowsePageActions,
    songContainer: @Composable (SongItem, @Composable () -> Unit) -> Unit,
) {
    if (showsTitle) item(key = "title_$index", contentType = "heading") { PageHeading(kit, section.title) }
    if (items.isEmpty()) return
    val songs = section.items.playableSongs()
    val rows = section.isListStyle || section.items.all { it is SongItem || it is EpisodeItem || it is BrowseItem }
    if (!rows) {
        items(
            items.chunked(COVERS),
            key = { line -> "covers_${index}_${line.first().id}" },
            contentType = { OnSheet("section_$index", "three") },
        ) { line ->
            PageThree(
                kit,
                line.map { item ->
                    PageCell(
                        key = "browse:${item.id}",
                        cover = item.thumbnail,
                        title = item.displayTitle,
                        line = browseLine(item),
                        onClick = { if (actions.isEnabled(item)) actions.open(item, songs) },
                        onLongClick = actions.menu?.let { menu -> { menu(item) } },
                        shape = if (item is ArtistItem) remember { MixCoverShape(MixShapeKind.FLOWER) } else null,
                    )
                },
            )
        }
        return
    }
    itemsIndexed(
        items,
        key = { at, item -> "row_${index}_${item.id}_$at" },
        contentType = { _, _ -> OnSheet("section_$index", "row") },
    ) { at, item ->
        val enabled = !item.isUnavailable && actions.isEnabled(item)
        val row: @Composable () -> Unit = {
            if (item is BrowseItem) {
                PageRow(
                    kit,
                    title = item.title,
                    line = item.subtitle,
                    onClick = { actions.open(item, songs) },
                    showCover = item.thumbnail != null,
                    cover = item.thumbnail,
                    first = at == 0,
                    trailing = {
                        Icon(
                            MetrolistIcons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = kit.sheet.ink,
                            modifier = Modifier.padding(end = 12.dp).size(24.dp),
                        )
                    },
                )
            } else {
                PageRow(
                    kit,
                    title = item.displayTitle,
                    line = (item as? EpisodeItem)?.publishDateText ?: exploreLine(item),
                    onClick = { actions.open(item, songs) },
                    modifier = Modifier,
                    cover = item.thumbnail,
                    first = at == 0,
                    onLongClick = actions.menu?.let { menu -> { menu(item) } },
                    onMenu = actions.menu?.let { menu -> { menu(item) } },
                    enabled = enabled,
                    playing = state.isPlaying.takeIf { item.id == state.currentSongId },
                )
            }
        }
        if (item is SongItem && enabled) songContainer(item, row) else row()
    }
}

/** What stands in place of a list: why it is empty, and what to do about it. */
@Composable
internal fun PageNotice(
    kit: PageKit,
    text: String,
    button: String? = null,
    onClick: () -> Unit = {},
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = kit.headSide, vertical = 12.dp)) {
        Text(text, style = kit.text(15.5f, kit.look.ink))
        if (button != null) PagePill(kit, button, onClick, Modifier.padding(top = 14.dp))
    }
}

@Composable
internal fun PageLoading() {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) { ContainedLoadingIndicator() }
}

/** Who made it; an artist's own albums leave that out, so there the year says more. */
private fun browseLine(item: YTItem): String? =
    exploreLine(item).ifBlank { (item as? AlbumItem)?.year.orEmpty() }.takeIf(String::isNotBlank)
