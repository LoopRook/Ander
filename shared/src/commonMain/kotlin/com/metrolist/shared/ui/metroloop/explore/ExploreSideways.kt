/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138: the Search page on a phone held sideways, in Mural and Slate: the title and the ways in on the left, the moods on the
 * right, a full list with its lead on the left, and the answers in two columns above the keyboard.
 */

package com.metrolist.shared.ui.metroloop.explore

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.SIDEWAYS_LIST_WIDTH
import com.metrolist.shared.ui.metroloop.home.SIDEWAYS_PAGE_WIDTH
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.fadeUnderClock
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.sidewaysScaleCap
import com.metrolist.shared.ui.metroloop.library.onSheet

/** Mural's moods as the mockup sets them sideways: the words and their row, and a lower card. */
internal data class MuralMoodSizes(
    val word: Float = 78f,
    val row: Float = 96f,
    val card: Float = 260f,
    val title: Float = 32f,
)

internal val SidewaysMoods = MuralMoodSizes(word = 70f, row = 80f, card = 170f, title = 28f)

/** One design unit in dp on a sideways page: as big as upright at most, and less where the page is narrower than drawn. */
internal fun exploreSidewaysScale(
    pageWidthDp: Float,
    windowHeightDp: Float,
): Float = minOf(sidewaysScaleCap(windowHeightDp), pageWidthDp / SIDEWAYS_PAGE_WIDTH)

/** The left part's width in dp: Home's list (T146), so the mini player's card stands under the right part on both pages. */
internal fun exploreSidewaysLeft(pageWidthDp: Float): Float = pageWidthDp * SIDEWAYS_LIST_WIDTH / SIDEWAYS_PAGE_WIDTH

/** Two parts side by side that scroll on their own: both keep their place for the life of the app. */
@Composable
internal fun ExploreSidewaysColumns(
    leftWidth: Dp,
    bottom: Dp,
    left: @Composable () -> Unit,
    right: @Composable () -> Unit,
) {
    val ways = rememberScrollState(ExploreHolder.scrollValue)
    LaunchedEffect(ways) { snapshotFlow { ways.value }.collect { ExploreHolder.scrollValue = it } }
    val moods = rememberScrollState(ExploreHolder.moodsScrollValue)
    LaunchedEffect(moods) { snapshotFlow { moods.value }.collect { ExploreHolder.moodsScrollValue = it } }
    Row(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .width(leftWidth)
                .fillMaxHeight()
                .fadeUnderClock { ways.value }
                .verticalScroll(ways)
                .padding(bottom = bottom),
        ) { left() }
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .fadeUnderClock { moods.value }
                .verticalScroll(moods)
                .padding(bottom = bottom),
        ) { right() }
    }
}

/** One line of the answers above the keyboard: something to open, or words to search for. */
private sealed interface Answer {
    data class Item(
        val item: YTItem,
    ) : Answer

    data class Words(
        val words: String,
    ) : Answer
}

/** One key per name, in order, the same while the name stays; a name that is there twice gets a number. */
internal fun answerKeys(names: List<String>): List<String> {
    val seen = HashMap<String, Int>()
    return names.map { name ->
        val before = seen[name] ?: 0
        seen[name] = before + 1
        "$before $name"
    }
}

private val Answer.name: String
    get() =
        when (this) {
            is Answer.Item -> "item ${item.id}"
            is Answer.Words -> "words $words"
        }

/**
 * The answers above the keyboard, in two columns: what was found first, then the words to search for. Slate lists them on its
 * white panel. [bottom] is the room of the field and the keyboard.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SidewaysAnswers(
    look: HomeLook,
    items: List<YTItem>,
    words: List<String>,
    line: (YTItem) -> String,
    bottom: Dp,
    onItem: (YTItem) -> Unit,
    onItemMenu: (YTItem) -> Unit,
    onWords: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val answers = remember(items, words) { items.map { Answer.Item(it) } + words.map { Answer.Words(it) } }
    if (answers.isEmpty()) return
    val pairs = remember(answers) { answers.chunked(2) }
    // A pair goes by its first answer, whose key no other has.
    val keys = remember(answers) { answerKeys(answers.map { it.name }).chunked(2) { it.first() } }
    val slate = look.isSlate
    val inks = remember(look) { if (slate) look.onSheet() else look }
    val family = homeFontFamily()
    val titleFamily = homeTitleFamily(look.style)
    val fontScale = LocalDensity.current.fontScale
    val sizes = remember(fontScale, family, titleFamily, look.style) { ExploreScale(1f, fontScale, family, titleFamily, look.style) }
    val state = rememberLazyListState()
    LaunchedEffect(answers) { state.scrollToItem(0) }
    Box(modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, bottom = bottom)) {
        LazyColumn(
            state = state,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(if (slate) Modifier.homeBPanel(look) else Modifier)
                    .clipToBounds(),
            contentPadding = if (slate) PaddingValues(horizontal = 12.dp, vertical = 4.dp) else PaddingValues(),
        ) {
            itemsIndexed(pairs, key = { index, _ -> keys[index] }) { _, pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { answer ->
                        AnswerRow(
                            answer = answer,
                            line = line,
                            look = look,
                            inks = inks,
                            sizes = sizes,
                            modifier =
                                Modifier.weight(1f).combinedClickable(
                                    role = Role.Button,
                                    onLongClick = (answer as? Answer.Item)?.let { { onItemMenu(it.item) } },
                                    onClick = {
                                        when (answer) {
                                            is Answer.Item -> onItem(answer.item)
                                            is Answer.Words -> onWords(answer.words)
                                        }
                                    },
                                ),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AnswerRow(
    answer: Answer,
    line: (YTItem) -> String,
    look: HomeLook,
    inks: HomeLook,
    sizes: ExploreScale,
    modifier: Modifier,
) {
    Row(
        modifier.heightIn(min = 58.dp).padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (answer) {
            is Answer.Item -> {
                val shape =
                    when {
                        look.isSlate -> RectangleShape
                        answer.item is ArtistItem -> CircleShape
                        else -> RoundedCornerShape(14.dp)
                    }
                ExploreCover(answer.item.displayThumbnailUrl, look, Modifier.size(44.dp), shape)
                Column(Modifier.weight(1f)) {
                    ExploreText(answer.item.title, inks.ink, sizes.small(15f), sizes, weight = FontWeight.Bold)
                    ExploreText(line(answer.item), inks.inkSoft, sizes.small(13f), sizes)
                }
            }

            is Answer.Words -> {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Icon(MetrolistIcons.Outlined.Search, contentDescription = null, tint = inks.inkSoft, modifier = Modifier.size(24.dp))
                }
                ExploreText(answer.words, inks.ink, sizes.small(15f), sizes, Modifier.weight(1f))
            }
        }
    }
}
