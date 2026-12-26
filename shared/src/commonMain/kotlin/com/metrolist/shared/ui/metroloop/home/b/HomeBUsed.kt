/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T102: "It's been a while" in Slate, the one sheet of big titles from the mockup without the "Play all four" button.
 * Up to four songs in one light sheet, each row a tap that plays the list from that row, the same as Mural.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homea_row_desc
import com.metrolist.shared.generated.resources.metroloop_homeb_new_play_album
import com.metrolist.shared.generated.resources.metroloop_picks_used
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.a.usedSongLine
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import org.jetbrains.compose.resources.stringResource

/** "It's been a while" shows up to four songs. */
const val HOME_B_USED_MAX = 4

/** The part's design numbers, from the u3 mockup (without the Play all four button). */
const val USED_HEADING_LEFT = 24f
const val USED_HEADING_TOP = 30f
const val USED_HEADING_SP = 24f
const val USED_HEADING_LINE = 1.25f
const val USED_HEADING_WIDTH = 344f
const val USED_SHEET_LEFT = 16f
const val USED_SHEET_TOP = 78f
const val USED_SHEET_WIDTH = 360f
const val USED_ROW_HEIGHT = 77f
const val USED_BOTTOM_MARGIN = 22f
const val USED_ROW_SEPARATOR = 1f
const val USED_TITLE_LEFT = 16f
const val USED_TITLE_TOP = 14f
const val USED_TITLE_WIDTH = 258f
const val USED_TITLE_FIT_WIDTH = 256f
const val USED_TITLE_HEIGHT = 34f
const val USED_TITLE_MAX_SP = 28f
const val USED_TITLE_MIN_SP = 18f
const val USED_TITLE_LINE = 1.15f
const val USED_SUBTITLE_LEFT = 16f
const val USED_SUBTITLE_TOP = 48f
const val USED_SUBTITLE_WIDTH = 250f
const val USED_SUBTITLE_BOTTOM_PAD = 6f
const val USED_SUBTITLE_MAX_SP = 13f
const val USED_SUBTITLE_MIN_SP = 8f
const val USED_SUBTITLE_LINE = 1.3f
const val USED_COVER_LEFT = 283f
const val USED_COVER_SIZE = 77f

private val UsedSeparator = Color(0x22141517)

/** One row's texts. */
data class HomeBUsedRowText(
    val title: String,
    val subtitle: String,
)

/** One row's drawn boxes, in the sheet's own coordinates from its top left corner. */
data class HomeBUsedRowLayout(
    val index: Int,
    val row: WebBox,
    val title: WebBox,
    val titleSp: Float,
    val titleLines: Int,
    val titleEllipsized: Boolean,
    val subtitle: WebBox,
    val subtitleSp: Float,
    val subtitleLines: Int,
    val subtitleEllipsized: Boolean,
    val cover: WebBox,
)

/** How many rows the sheet shows for [used] songs. */
fun homeBUsedRowCount(used: List<SongItem>): Int = used.size.coerceAtMost(HOME_B_USED_MAX)

/** The gap between the heading's line box and the sheet at normal text, the mockup's 18. */
private const val USED_HEADING_GAP = USED_SHEET_TOP - USED_HEADING_TOP - USED_HEADING_SP * USED_HEADING_LINE

/** The drawn line height of the used heading in design units at [fontScale]. */
fun homeBUsedHeadingLineHeight(
    heading: String,
    fontScale: Float,
): Float = webHeadingLineHeight(heading, USED_HEADING_WIDTH, USED_HEADING_SP, USED_HEADING_LINE, fontScale)

/** Where the sheet starts: the mockup's 78 at normal text, lower when a larger heading line box needs the room. */
fun homeBUsedSheetTop(
    heading: String,
    fontScale: Float,
): Float = maxOf(USED_SHEET_TOP, USED_HEADING_TOP + homeBUsedHeadingLineHeight(heading, fontScale) + USED_HEADING_GAP)

/** The part's height for [rows] rows at the mockup's sheet top: heading and sheet, then the 22 unit bottom margin. */
fun homeBUsedHeight(rows: Int): Float = homeBUsedHeight(rows, USED_SHEET_TOP)

/** The part's height for [rows] rows, with the sheet starting at [sheetTop]. */
fun homeBUsedHeight(
    rows: Int,
    sheetTop: Float,
): Float {
    val count = rows.coerceIn(0, HOME_B_USED_MAX)
    return if (count == 0) 0f else sheetTop + count * USED_ROW_HEIGHT + USED_BOTTOM_MARGIN
}

/** How many rows the sheet may draw inside a held slot of [slotHeight] design units that starts it at [sheetTop]. */
fun homeBUsedRowsInSlot(
    slotHeight: Float,
    sheetTop: Float,
): Int {
    val room = slotHeight - sheetTop - USED_BOTTOM_MARGIN
    if (room <= 0f) return 0
    return ((room + 0.001f) / USED_ROW_HEIGHT).toInt().coerceIn(0, HOME_B_USED_MAX)
}

/**
 * Fits each row's title and subtitle at [fontScale]. Titles shrink from 28 sp down to 18 sp to fit one line, and only a
 * title still too long at 18 sp ends in an ellipsis; a large text setting may lower the size further so the line always
 * fits above its subtitle. Subtitles stay below the title and inside the row.
 */
fun homeBUsedRowLayouts(
    texts: List<HomeBUsedRowText>,
    fontScale: Float,
    measureTitle: WebMeasure,
    measureSubtitle: WebMeasure,
): List<HomeBUsedRowLayout> {
    val fs = fontScale.coerceAtLeast(0.1f)
    return texts.take(HOME_B_USED_MAX).mapIndexed { index, text ->
        val rowTop = index * USED_ROW_HEIGHT
        val titleMaxByHeight = (USED_TITLE_HEIGHT / (USED_TITLE_LINE * fs)).coerceAtLeast(0.25f)
        val titleMax = minOf(USED_TITLE_MAX_SP, titleMaxByHeight)
        val titleFloor = minOf(USED_TITLE_MIN_SP / fs.coerceAtLeast(1f), titleMax)
        val titleFit =
            fitWebText(
                text = text.title,
                width = USED_TITLE_FIT_WIDTH,
                height = USED_TITLE_HEIGHT,
                maxSp = titleMax,
                minSp = titleFloor,
                maxLines = 1,
                lineFactor = USED_TITLE_LINE,
                fontScale = fs,
                measure = measureTitle,
                allowEllipsis = true,
            )
        val titleLine = titleFit.sp * USED_TITLE_LINE * fs
        val subtitleRoom = (USED_ROW_HEIGHT - USED_SUBTITLE_TOP - USED_SUBTITLE_BOTTOM_PAD).coerceAtLeast(0.25f)
        val subtitleMaxByHeight = (subtitleRoom / (USED_SUBTITLE_LINE * fs)).coerceAtLeast(0.25f)
        val subtitleMax = minOf(USED_SUBTITLE_MAX_SP, subtitleMaxByHeight)
        val subtitleFloor = minOf(USED_SUBTITLE_MIN_SP / fs.coerceAtLeast(1f), subtitleMax)
        val subtitleFit =
            fitWebText(
                text = text.subtitle,
                width = USED_SUBTITLE_WIDTH,
                height = subtitleRoom,
                maxSp = subtitleMax,
                minSp = subtitleFloor,
                maxLines = 1,
                lineFactor = USED_SUBTITLE_LINE,
                fontScale = fs,
                measure = measureSubtitle,
                allowEllipsis = false,
            )
        val subtitleLine = subtitleFit.sp * USED_SUBTITLE_LINE * fs
        HomeBUsedRowLayout(
            index = index,
            row = WebBox(0f, rowTop, USED_SHEET_WIDTH, USED_ROW_HEIGHT),
            title = WebBox(USED_TITLE_LEFT, rowTop + USED_TITLE_TOP, USED_TITLE_WIDTH, titleLine),
            titleSp = titleFit.sp,
            titleLines = titleFit.lines.coerceAtLeast(1),
            titleEllipsized = titleFit.ellipsized,
            subtitle =
                WebBox(
                    USED_SUBTITLE_LEFT,
                    rowTop + USED_SUBTITLE_TOP,
                    USED_SUBTITLE_WIDTH,
                    if (text.subtitle.isEmpty()) 0f else subtitleLine,
                ),
            subtitleSp = subtitleFit.sp,
            subtitleLines = subtitleFit.lines,
            subtitleEllipsized = subtitleFit.ellipsized,
            cover = WebBox(USED_COVER_LEFT, rowTop, USED_COVER_SIZE, USED_COVER_SIZE),
        )
    }
}

@Composable
fun HomeBUsed(
    state: HomePicksState,
    look: HomeLook,
    metrics: HomeBMetrics,
    actions: HomeBActions,
    slotHeight: Float = Float.MAX_VALUE,
) {
    val all = state.used
    if (all.isEmpty()) return
    val heading = stringResource(Res.string.metroloop_picks_used)
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val sheetTop = homeBUsedSheetTop(heading, fontScale)
    val count = minOf(homeBUsedRowCount(all), homeBUsedRowsInSlot(slotHeight, sheetTop))
    if (count <= 0) return
    val rows = remember(all, count) { all.take(count) }
    val pxPerDesign = density.density * metrics.scale
    val family = homeFontFamily()
    val titleFamily = homeTitleFamily(HomeStyle.HOME_B)
    val titleStyle =
        TextStyle(
            fontFamily = titleFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (USED_TITLE_MAX_SP * metrics.scale).sp,
            letterSpacing = (-0.05).em,
        )
    val subtitleStyle =
        TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = (USED_SUBTITLE_MAX_SP * metrics.scale).sp,
            letterSpacing = 0.01.em,
        )
    val baseTitle = rememberWordMeasure(titleStyle, pxPerDesign)
    val baseSubtitle = rememberWordMeasure(subtitleStyle, pxPerDesign)
    val measureTitle: WebMeasure = remember(baseTitle) { { text, sp -> baseTitle(text) * sp / USED_TITLE_MAX_SP } }
    val measureSubtitle: WebMeasure = remember(baseSubtitle) { { text, sp -> baseSubtitle(text) * sp / USED_SUBTITLE_MAX_SP } }
    val texts = remember(rows) { rows.map { HomeBUsedRowText(it.title, usedSongLine(it)) } }
    val layouts =
        remember(texts, fontScale, measureTitle, measureSubtitle) {
            homeBUsedRowLayouts(texts, fontScale, measureTitle, measureSubtitle)
        }

    val headingSp = webHeadingSp(heading, USED_HEADING_WIDTH, USED_HEADING_SP, fontScale)
    Text(
        text = heading,
        color = look.ink,
        fontFamily = titleFamily,
        fontWeight = FontWeight.Bold,
        fontSize = (headingSp * metrics.scale).sp,
        letterSpacing = (-0.04).em,
        lineHeight = (headingSp * USED_HEADING_LINE * metrics.scale).sp,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .offset(x = metrics.dp(USED_HEADING_LEFT), y = metrics.dp(USED_HEADING_TOP))
                .width(metrics.dp(USED_HEADING_WIDTH))
                .semantics { heading() },
    )
    val sheetShape = RoundedCornerShape(2.dp)
    Box(
        Modifier
            .offset(x = metrics.dp(USED_SHEET_LEFT), y = metrics.dp(sheetTop))
            .size(metrics.dp(USED_SHEET_WIDTH), metrics.dp(count * USED_ROW_HEIGHT))
            .homeBPanel(look)
            .clip(sheetShape)
            .semantics { isTraversalGroup = true },
    ) {
        rows.forEachIndexed { index, song ->
            val layout = layouts[index]
            val subtitle = texts[index].subtitle
            val rowDesc =
                if (subtitle.isEmpty()) song.title else stringResource(Res.string.metroloop_homea_row_desc, song.title, subtitle)
            val playLabel = stringResource(Res.string.metroloop_homeb_new_play_album, song.title)
            val source = remember { MutableInteractionSource() }
            var coverFailed by remember(song.displayThumbnailUrl) { mutableStateOf(false) }
            val missingCover = song.displayThumbnailUrl.isNullOrBlank() || coverFailed
            val rowTop = layout.row.top
            Box(
                Modifier
                    .offset(y = metrics.dp(rowTop))
                    .size(metrics.dp(USED_SHEET_WIDTH), metrics.dp(USED_ROW_HEIGHT))
                    .then(
                        if (index > 0) {
                            Modifier.drawBehind {
                                drawLine(
                                    UsedSeparator,
                                    Offset(0f, 0f),
                                    Offset(size.width, 0f),
                                    strokeWidth =
                                        USED_ROW_SEPARATOR * density.density,
                                )
                            }
                        } else {
                            Modifier
                        },
                    ).clickable(
                        interactionSource = source,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = playLabel,
                        onClick = { actions.playSongs(rows, index) },
                    ).semantics(mergeDescendants = true) {
                        contentDescription = rowDesc
                        role = Role.Button
                    },
            ) {
                Text(
                    text = song.title,
                    color = WebPanelInk,
                    fontFamily = titleFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (layout.titleSp * metrics.scale).sp,
                    letterSpacing = (-0.05).em,
                    lineHeight = (layout.titleSp * USED_TITLE_LINE * metrics.scale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .offset(x = metrics.dp(layout.title.left), y = metrics.dp(layout.title.top - rowTop))
                            .width(metrics.dp(layout.title.width))
                            .clearAndSetSemantics { },
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        color = WebPanelInkSoft,
                        fontFamily = family,
                        fontWeight = FontWeight.Medium,
                        fontSize = (layout.subtitleSp * metrics.scale).sp,
                        letterSpacing = 0.01.em,
                        lineHeight = (layout.subtitleSp * USED_SUBTITLE_LINE * metrics.scale).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier
                                .offset(x = metrics.dp(layout.subtitle.left), y = metrics.dp(layout.subtitle.top - rowTop))
                                .width(metrics.dp(layout.subtitle.width))
                                .clearAndSetSemantics { },
                    )
                }
                Box(
                    Modifier
                        .offset(x = metrics.dp(layout.cover.left), y = metrics.dp(layout.cover.top - rowTop))
                        .size(metrics.dp(layout.cover.width), metrics.dp(layout.cover.height)),
                ) {
                    if (missingCover) {
                        HomeBMissingCover(
                            name = song.title,
                            look = look,
                            shape = RectangleShape,
                            boxSize = metrics.dp(layout.cover.width),
                            modifier = Modifier.fillMaxSize().clearAndSetSemantics { },
                        )
                    } else {
                        HomeBCoverImage(
                            url = song.displayThumbnailUrl.orEmpty(),
                            modifier = Modifier.fillMaxSize(),
                            contentDescription = null,
                            shape = null,
                            loadSize = metrics.dp(layout.cover.width),
                            onError = { coverFailed = true },
                        )
                    }
                }
            }
        }
    }
}
