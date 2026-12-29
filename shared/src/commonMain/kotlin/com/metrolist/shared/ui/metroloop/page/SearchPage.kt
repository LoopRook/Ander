/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: search in Mural and Slate once the box is open: what you opened and searched for lately, what you may mean while you
 * type, and the results with the best one leading.
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_page_more_of
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.search_load_more_failed
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.displayTitle
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.isAiLabeled
import com.metrolist.shared.ui.components.isLikedAsState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.a.MixCoverShape
import com.metrolist.shared.ui.metroloop.home.a.MixShapeKind
import com.metrolist.shared.ui.metroloop.library.ChoiceRow
import com.metrolist.shared.ui.metroloop.library.LibraryChoice
import org.jetbrains.compose.resources.stringResource

/** A line of words to search for. Holding it down removes it, where it can be removed. */
@Composable
private fun WordsRow(
    kit: PageKit,
    icon: ImageVector,
    words: String,
    first: Boolean,
    insertLabel: String,
    onClick: () -> Unit,
    onInsert: () -> Unit,
    onHoldLabel: String? = null,
    onHold: (() -> Unit)? = null,
) {
    val ink = kit.sheet.ink
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = if (kit.slate) 12.dp else 0.dp)
            .drawBehind {
                if (kit.slate && !first) drawLine(ink.copy(alpha = 0.1f), Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
            }.combinedClickable(role = Role.Button, onLongClickLabel = onHoldLabel, onLongClick = onHold, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(start = if (kit.slate) 16.dp else 20.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(22.dp))
        Text(
            words,
            Modifier.weight(1f),
            style = kit.text(15.5f, ink, FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        PageIconButton(
            kit,
            MetrolistIcons.AutoMirrored.Filled.ArrowBack,
            insertLabel,
            onInsert,
            Modifier.rotate(45f),
            tint = ink,
        )
    }
}

/** The labels of the box's own page. */
internal class SearchIdleText(
    val opened: String,
    val searches: String,
    val clear: String,
    val insert: String,
    val remove: String,
    val empty: String,
)

@Composable
internal fun SearchIdlePage(
    look: HomeLook,
    opened: List<YTItem>,
    searches: List<String>,
    /** What is being cleared right now, in place of the button that clears. */
    clearing: String?,
    text: SearchIdleText,
    line: (YTItem) -> String,
    bottom: Dp,
    onItem: (YTItem) -> Unit,
    onHoldItem: (YTItem) -> Unit,
    onClearItems: () -> Unit,
    onWords: (String) -> Unit,
    onInsert: (String) -> Unit,
    onHoldWords: (String) -> Unit,
    onClearWords: () -> Unit,
) {
    val kit = rememberPageKit(look)
    PageBackground(kit) {
        PageList(kit, rememberLazyListState(), bottom) {
            if (opened.isNotEmpty()) {
                item(key = "opened", contentType = "heading") { PageHeading(kit, text.opened, top = 14.dp) }
                covers(kit, "opened", opened.take(OPENED_SHOWN), line, onItem, onHoldItem)
                item(key = "opened_clear", contentType = OnSheet("opened", "link")) { PageLink(kit, text.clear, onClearItems, icon = null) }
            }
            if (searches.isNotEmpty() || clearing != null) {
                item(
                    key = "searches",
                    contentType = "heading",
                ) { PageHeading(kit, text.searches, top = if (opened.isEmpty()) 14.dp else 28.dp) }
                itemsIndexed(searches, key = {
                    _,
                    it,
                    ->
                    "words_$it"
                }, contentType = { _, _ -> OnSheet("searches", "words") }) { index, words ->
                    WordsRow(
                        kit,
                        MetrolistIcons.Outlined.History,
                        words,
                        index == 0,
                        text.insert,
                        onClick = { onWords(words) },
                        onInsert = { onInsert(words) },
                        onHoldLabel = text.remove,
                        onHold = { onHoldWords(words) },
                    )
                }
                item(key = "searches_clear", contentType = OnSheet("searches", "link")) {
                    PageLink(kit, clearing ?: text.clear, { if (clearing == null) onClearWords() }, icon = null)
                }
            } else if (opened.isEmpty()) {
                item(key = "empty") { PageNotice(kit, text.empty) }
            }
        }
    }
}

@Composable
internal fun SearchTypingPage(
    look: HomeLook,
    words: List<String>,
    items: List<YTItem>,
    wordsTitle: String,
    itemsTitle: String,
    insertLabel: String,
    line: (YTItem) -> String,
    bottom: Dp,
    onWords: (String) -> Unit,
    onInsert: (String) -> Unit,
    onItem: (YTItem) -> Unit,
    onMenu: (YTItem) -> Unit,
) {
    val kit = rememberPageKit(look)
    PageBackground(kit) {
        PageList(kit, rememberLazyListState(), bottom) {
            if (words.isNotEmpty()) {
                item(key = "words", contentType = "heading") { PageHeading(kit, wordsTitle, top = 14.dp) }
                itemsIndexed(words, key = {
                    index,
                    it,
                    ->
                    "${it}_$index"
                }, contentType = { _, _ -> OnSheet("words", "words") }) { index, it ->
                    WordsRow(
                        kit,
                        MetrolistIcons.Default.Search,
                        it,
                        index == 0,
                        insertLabel,
                        onClick = { onWords(it) },
                        onInsert = { onInsert(it) },
                    )
                }
            }
            if (items.isNotEmpty()) {
                item(key = "items", contentType = "heading") { PageHeading(kit, itemsTitle, top = if (words.isEmpty()) 14.dp else 28.dp) }
                itemsIndexed(items, key = {
                    index,
                    it,
                    ->
                    "${it.id}_$index"
                }, contentType = { _, _ -> OnSheet("items", "row") }) { index, item ->
                    PageRow(
                        kit,
                        title = item.displayTitle,
                        line = line(item),
                        onClick = { onItem(item) },
                        cover = item.thumbnail,
                        first = index == 0,
                        onLongClick = { onMenu(item) },
                        isAiLabeled = item.isAiLabeled(),
                    )
                }
            }
        }
    }
}

/** One part of the results. [more] shows all of its kind. */
internal class SearchPart(
    val title: String,
    val items: List<YTItem>,
    val onItem: (YTItem) -> Unit,
    val more: (() -> Unit)? = null,
)

internal class SearchResultsState(
    val filters: List<Pair<String, SearchFilter?>>,
    val filter: SearchFilter?,
    val loading: Boolean,
    /** Why the search failed. */
    val error: String?,
    /** Said when nothing was found. */
    val nothing: String?,
    /** The best result, with what belongs to it. */
    val top: List<YTItem>,
    val parts: List<SearchPart>,
    val loadingMore: Boolean,
    val moreFailed: Boolean,
    val currentSongId: String?,
    val isPlaying: Boolean,
    val bottom: Dp,
)

internal class SearchResultsActions(
    val filter: (SearchFilter?) -> Unit,
    val retry: () -> Unit,
    val retryMore: () -> Unit,
    val open: (YTItem) -> Unit,
    val menu: (YTItem) -> Unit,
)

/** What the best result's buttons do. [extra] is a second button under it. */
internal class SearchLeadActions(
    val play: () -> Unit,
    val playLabel: String,
    val extra: Pair<String, () -> Unit>? = null,
)

@Composable
internal fun SearchResultsPage(
    look: HomeLook,
    list: LazyListState,
    state: SearchResultsState,
    actions: SearchResultsActions,
    leadActions: @Composable (YTItem) -> SearchLeadActions,
    line: (YTItem) -> String,
    leadLine: (YTItem) -> String,
    songContainer: @Composable (YTItem, @Composable () -> Unit) -> Unit,
) {
    val lead = state.top.firstOrNull().takeIf { !state.loading }
    val kit = rememberPageKit(look, lead?.thumbnail)
    PageBackground(kit) {
        PageList(kit, list, state.bottom) {
            item(key = "filters", contentType = "filters") {
                Column(Modifier.padding(top = 8.dp, bottom = 12.dp)) {
                    ChoiceRow(
                        kit.look,
                        state.filters.map { (label, filter) ->
                            LibraryChoice(label, selected = filter == state.filter) { actions.filter(filter) }
                        },
                    )
                }
            }
            if (state.loading) {
                item(key = "loading") { PageLoading() }
                return@PageList
            }
            if (state.error != null) item(key = "error") { PageFailed(kit, stringResource(Res.string.search), onRetry = actions.retry) }
            state.nothing?.let {
                item(key = "nothing") { PageNotice(kit, it) }
                return@PageList
            }
            if (lead != null) {
                item(key = "lead", contentType = "lead") {
                    val buttons = leadActions(lead)
                    Column {
                        PageLead(
                            kit,
                            PageLeadContent(
                                cover = lead.thumbnail,
                                title = lead.displayTitle,
                                line = leadLine(lead),
                                onPlay = buttons.play,
                                playLabel = buttons.playLabel,
                                onClick = { actions.open(lead) },
                                onLongClick = { actions.menu(lead) },
                            ),
                            mural = PageLeadSizes(230.dp, 40f, 0.dp),
                            slate = PageLeadSizes(210.dp, 40f, 150.dp),
                        )
                        buttons.extra?.let { (label, act) ->
                            PagePill(
                                kit,
                                label,
                                act,
                                Modifier.padding(start = kit.headSide, top = if (kit.slate) 24.dp else 12.dp, bottom = 12.dp),
                            )
                        }
                    }
                }
                rows(kit, "top", state.top.drop(1), state, actions.open, actions.menu, line, songContainer)
            }
            state.parts.forEachIndexed { index, part ->
                val group = "part_$index"
                if (part.title.isNotBlank()) {
                    item(key = "${group}_title", contentType = "heading") { PageHeading(kit, part.title) }
                }
                if (part.items.all { it.isCover }) {
                    covers(kit, group, part.items, line, part.onItem, actions.menu)
                } else {
                    rows(kit, group, part.items, state, part.onItem, actions.menu, line, songContainer)
                }
                part.more?.let { more ->
                    item(key = "${group}_more", contentType = OnSheet(group, "link")) {
                        PageLink(kit, stringResource(Res.string.metroloop_page_more_of, part.title), more)
                    }
                }
            }
            if (state.moreFailed) {
                item(key = "more_failed") {
                    PageNotice(kit, stringResource(Res.string.search_load_more_failed), stringResource(Res.string.retry), actions.retryMore)
                }
            }
            if (state.loadingMore) item(key = "more_loading") { PageLoading() }
        }
    }
}

private const val OPENED_SHOWN = 9

/** Known by its picture, so it stands as a cover rather than a row. */
private val YTItem.isCover: Boolean
    get() = this is AlbumItem || this is ArtistItem || this is PlaylistItem || this is PodcastItem

private fun LazyListScope.covers(
    kit: PageKit,
    group: String,
    items: List<YTItem>,
    line: (YTItem) -> String,
    onItem: (YTItem) -> Unit,
    onHold: (YTItem) -> Unit,
) {
    itemsIndexed(items.chunked(3), key = {
        at,
        it,
        ->
        "${group}_${at}_${it.first().id}"
    }, contentType = { _, _ -> OnSheet(group, "three") }) { _, three ->
        PageThree(
            kit,
            three.map { item ->
                PageCell(
                    key = "search:${item.id}",
                    cover = item.thumbnail,
                    title = item.displayTitle,
                    line = line(item).takeIf(String::isNotBlank),
                    onClick = { onItem(item) },
                    onLongClick = { onHold(item) },
                    shape = if (item is ArtistItem) remember { MixCoverShape(MixShapeKind.FLOWER) } else null,
                )
            },
        )
    }
}

private fun LazyListScope.rows(
    kit: PageKit,
    group: String,
    items: List<YTItem>,
    state: SearchResultsState,
    onItem: (YTItem) -> Unit,
    onMenu: (YTItem) -> Unit,
    line: (YTItem) -> String,
    songContainer: @Composable (YTItem, @Composable () -> Unit) -> Unit,
) {
    itemsIndexed(items, key = { at, it -> "${group}_${it.id}_$at" }, contentType = { _, _ -> OnSheet(group, "row") }) { at, item ->
        songContainer(item) {
            PageRow(
                kit,
                title = item.displayTitle,
                line = line(item),
                onClick = { onItem(item) },
                cover = item.thumbnail,
                first = at == 0,
                onLongClick = { onMenu(item) },
                onMenu = if (item is BrowseItem) null else ({ onMenu(item) }),
                isAiLabeled = item.isAiLabeled(),
                isLiked = item is SongItem && SongLikeState.isLikedAsState(item.id),
                playing = state.isPlaying.takeIf { item.id == state.currentSongId },
            )
        }
    }
}
