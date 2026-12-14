/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T77: the numbers of the new account page ("Find your first show", a search box, picks from YouTube Music), for both home
 * styles. Every position is a design unit from a 392 wide phone, measured from the top of the part. Texts are design sp
 * that [ShowsMetrics] scales with the layout (never below 12.5 sp) and then with the phone's text size, and every box is
 * measured from the text in it, so a narrow phone or large text makes boxes taller instead of cutting text.
 */

package com.metrolist.shared.ui.metroloop.home.podcasts

/** Mural draws the headline bare with the picks in a sideways row; Slate puts headline and search in one panel, picks in panels. */
enum class NewAccountStyle { MURAL, SLATE }

const val NEW_ACCOUNT_HEADING_LINE = 1.05f
const val TITLE_LINE = 1.15f
const val AUTHOR_LINE = 1.3f
private const val SEARCH_LINE = 1.4f
private const val LABEL_LINE = 1.4f

/** The headline never grows past this share of normal text size, so two lines are always enough. */
const val NEW_ACCOUNT_HEADING_MAX_FONT = 1.3f

private const val SEARCH_MIN = 52f
private const val SEARCH_SP = 16f
private const val LABEL_SP = 13f
private const val TITLE_SP = 15f
private const val AUTHOR_SP = 12.5f
private const val FOLLOW_SP = 14f
private const val FOLLOW_MIN = 48f
private const val END_MARGIN = 24f

private const val SIDE = 20f
private const val CARD_GAP = 12f
private const val MURAL_CARD = 142f
private const val SLATE_CARD = 170f
private const val SLATE_PAD = 8f
private const val PANEL_PAD = 16f

/** Where everything of the new account page goes. [labelTop] and [picksTop] are null (and [rows] 0) when there are no picks. */
data class NewAccountLayout(
    val style: NewAccountStyle,
    val side: Float,
    val headingDesignSp: Float,
    val headingFontScale: Float,
    val headingLines: Int,
    val headingTop: Float,
    val headingHeight: Float,
    val searchTop: Float,
    val searchHeight: Float,
    /** Slate: the panel round the headline and the search box (0 for Mural, which has none). */
    val panelHeight: Float,
    val labelTop: Float?,
    val labelHeight: Float,
    val picksTop: Float?,
    val cardWidth: Float,
    val coverSize: Float,
    val cardHeight: Float,
    val cardGap: Float,
    val cardPad: Float,
    val columns: Int,
    val rows: Int,
    val followHeight: Float,
    val titleDesignSp: Float,
    val authorDesignSp: Float,
    /** The sp each text is drawn at (before the phone's text size), by name. */
    val texts: Map<String, Float>,
    val height: Float,
)

/** The layout for [picks] picks at [m]. */
fun newAccountLayout(
    m: ShowsMetrics,
    style: NewAccountStyle,
    picks: Int,
): NewAccountLayout {
    val slate = style == NewAccountStyle.SLATE
    val headingSp = if (slate) 28f else 34f
    val headingFont = minOf(m.fontScale, NEW_ACCOUNT_HEADING_MAX_FONT)
    val headingMetrics = ShowsMetrics(m.scale, headingFont)
    val headingHeight = 2 * headingMetrics.lineUnits(headingSp, NEW_ACCOUNT_HEADING_LINE)
    val searchHeight = m.tap(maxOf(SEARCH_MIN, m.lineUnits(SEARCH_SP, SEARCH_LINE) + 28f))
    val gapHeadingSearch = if (slate) 12f else 14f
    val headingTop = if (slate) PANEL_PAD else 0f
    val searchTop = headingTop + headingHeight + gapHeadingSearch
    val panelHeight = if (slate) searchTop + searchHeight + PANEL_PAD else 0f
    val partsEnd = if (slate) panelHeight else searchTop + searchHeight

    val followHeight = m.tap(FOLLOW_MIN)
    val titleLine = m.lineUnits(TITLE_SP, TITLE_LINE)
    val authorLine = m.lineUnits(AUTHOR_SP, AUTHOR_LINE)
    val cardPad = if (slate) SLATE_PAD else 0f
    val cardWidth = if (slate) SLATE_CARD else MURAL_CARD
    val cover = cardWidth - 2 * cardPad
    val cardHeight = cardPad + cover + 8f + 2 * titleLine + 2f + authorLine + 10f + followHeight + cardPad
    val columns = if (slate) 2 else picks
    val rows =
        when {
            picks <= 0 -> 0
            slate -> (picks + 1) / 2
            else -> 1
        }

    val labelHeight = m.lineUnits(LABEL_SP, LABEL_LINE)
    val labelGap = if (slate) 22f else 26f
    val picksGap = if (slate) 8f else 10f
    val labelTop: Float? = if (picks > 0) partsEnd + labelGap else null
    val picksTop: Float? = labelTop?.let { it + labelHeight + picksGap }
    val slateTail = if (slate) CARD_GAP else 0f
    val end = if (picksTop != null) picksTop + rows * cardHeight + (rows - 1) * CARD_GAP + slateTail else partsEnd
    return NewAccountLayout(
        style = style,
        side = SIDE,
        headingDesignSp = headingSp,
        headingFontScale = headingFont,
        headingLines = 2,
        headingTop = headingTop,
        headingHeight = headingHeight,
        searchTop = searchTop,
        searchHeight = searchHeight,
        panelHeight = panelHeight,
        labelTop = labelTop,
        labelHeight = if (picks > 0) labelHeight else 0f,
        picksTop = picksTop,
        cardWidth = cardWidth,
        coverSize = cover,
        cardHeight = cardHeight,
        cardGap = CARD_GAP,
        cardPad = cardPad,
        columns = columns,
        rows = rows,
        followHeight = followHeight,
        titleDesignSp = TITLE_SP,
        authorDesignSp = AUTHOR_SP,
        texts =
            mapOf(
                "heading" to headingMetrics.sp(headingSp),
                "search" to m.sp(SEARCH_SP),
                "label" to m.sp(LABEL_SP),
                "title" to m.sp(TITLE_SP),
                "author" to m.sp(AUTHOR_SP),
                "follow" to m.sp(FOLLOW_SP),
            ),
        height = end + END_MARGIN,
    )
}
