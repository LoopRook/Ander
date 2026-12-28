/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: what the opened pages (History, Statistics, an album ...) take from Mural and Slate: the look with inks that read
 * everywhere on the page, and the white sheets Slate lays its long lists on. Upright phones only; anywhere else the look
 * is null and Metrolist's own page stands there.
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.LocalAnderHomeUpright
import com.metrolist.shared.ui.metroloop.home.LocalHomeLook
import com.metrolist.shared.ui.metroloop.home.TEXT_CONTRAST
import com.metrolist.shared.ui.metroloop.home.b.rememberCoverColour
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.home.muralTop
import com.metrolist.shared.ui.metroloop.home.walkTowards
import com.metrolist.shared.ui.metroloop.library.drawSheet
import com.metrolist.shared.ui.metroloop.library.onSheet
import com.metrolist.shared.ui.theme.contrastRatio

/** The look an opened page is drawn in, or null where Metrolist's page stays: another look, sideways, a tablet, TV, desktop. */
@Composable
fun openedPageLook(): HomeLook? =
    LocalHomeLook.current?.takeIf {
        LocalAnderHomeUpright.current && (it.style == HomeStyle.HOME_A || it.style == HomeStyle.HOME_B)
    }

/** A look with everything a page's parts need beside it. */
@Immutable
class PageKit(
    val look: HomeLook,
    val titleFamily: FontFamily,
    val textFamily: FontFamily,
    private val fontScale: Float,
) {
    /** The same fonts and sizes with another [look], for what stands on a colored band. */
    constructor(look: HomeLook, other: PageKit) : this(look, other.titleFamily, other.textFamily, other.fontScale)

    val slate: Boolean = look.style == HomeStyle.HOME_B

    /** The look as seen on Slate's white sheet; the page's own in Mural, which has none. */
    val sheet: HomeLook = if (slate) look.onSheet() else look

    /** Small text on the page itself. */
    val soft: Color = pageSoftInk(look)

    /** Small text where the long lists stand. */
    val listSoft: Color = if (slate) sheet.inkSoft else soft

    /** Titles take Mural's lettering color. */
    val titleInk: Color = if (slate) look.ink else look.accent

    /** The inks on Slate's dark panel. */
    fun onDarkPanel(): HomeLook = look.copy(panel = look.panelDark, panelDark = look.panel).onSheet()

    /** Text drawn large keeps its size when the phone's text size goes up. */
    fun big(size: Float): TextUnit = (size / fontScale.coerceAtLeast(1f)).sp

    fun text(
        size: Float,
        color: Color,
        weight: FontWeight = FontWeight.Normal,
        line: Float = 1.3f,
    ): TextStyle =
        TextStyle(
            color = color,
            fontFamily = textFamily,
            fontWeight = weight,
            fontSize = size.sp,
            lineHeight = line.em,
            letterSpacing = 0.sp,
        )

    /** A title of [size] units. [black] is Mural's heaviest weight, for page titles and the one big number. */
    fun title(
        size: TextUnit,
        color: Color,
        tracking: Float,
        black: Boolean = false,
        line: Float = 1.08f,
    ): TextStyle =
        TextStyle(
            color = color,
            fontFamily = titleFamily,
            fontWeight =
                when {
                    slate -> FontWeight.Bold
                    black -> FontWeight.Black
                    else -> FontWeight.ExtraBold
                },
            fontSize = size,
            lineHeight = line.em,
            letterSpacing = homeTitleSpacing(look.style, tracking).em,
        )
}

/** The page's small text reads on every part of the background, Mural's tinted top and Slate's lit wall included. */
internal fun pageSoftInk(look: HomeLook): Color =
    walkTowards(look.inkSoft, look.ink) { ink ->
        listOf(look.background, look.backgroundTop, look.wallLight).all { contrastRatio(ink, it) >= TEXT_CONTRAST }
    }

/** [cover] is the picture that leads the page: Mural's top takes its color. Null keeps the color the app already wears. */
@Composable
fun rememberPageKit(
    look: HomeLook,
    cover: String? = null,
): PageKit {
    val tint = if (look.style == HomeStyle.HOME_A && cover != null) rememberCoverColour(cover, Color.Unspecified) else Color.Unspecified
    val titles = homeTitleFamily(look.style)
    val texts = homeFontFamily()
    val fontScale = LocalDensity.current.fontScale
    return remember(look, tint, titles, texts, fontScale) {
        PageKit(if (tint == Color.Unspecified) look else look.copy(backgroundTop = muralTop(look, tint)), titles, texts, fontScale)
    }
}

/**
 * The content type of a list item that stands on one of Slate's sheets. Neighbors with the same [group] share one sheet;
 * for reusing items only [type] counts.
 */
@Stable
class OnSheet(
    val group: Any,
    private val type: String,
) {
    override fun equals(other: Any?): Boolean = other is OnSheet && other.type == type

    override fun hashCode(): Int = type.hashCode()
}

/** One list item on screen: the sheet it stands on, if any, and its edges in pixels. */
internal data class SheetPiece(
    val group: Any?,
    val top: Float,
    val bottom: Float,
)

/**
 * The top and bottom of every sheet on screen. A sheet cut off by the screen carries on [overshoot] past it, so its edge
 * and shadow show only where it really ends.
 */
internal fun pageSheetSpans(
    pieces: List<SheetPiece>,
    height: Float,
    overshoot: Float,
): List<Pair<Float, Float>> {
    val spans = mutableListOf<Pair<Float, Float>>()
    var start = 0
    while (start < pieces.size) {
        val group = pieces[start].group
        var end = start
        while (end + 1 < pieces.size && pieces[end + 1].group == group) end++
        if (group != null) {
            val top = pieces[start].top
            val bottom = pieces[end].bottom
            val cutAbove = start == 0 && top <= 0f
            val cutBelow = end == pieces.lastIndex && bottom >= height
            spans += (if (cutAbove) minOf(top, -overshoot) else top) to (if (cutBelow) maxOf(bottom, height + overshoot) else bottom)
        }
        start = end + 1
    }
    return spans
}

/** How far a sheet reaches past its first and last row. */
val PAGE_SHEET_EDGE: Dp = 4.dp

/** Slate's sheets behind the items whose content type is [OnSheet]. Read while drawing, so they never trail the rows. */
internal fun Modifier.pageSheets(
    kit: PageKit,
    state: LazyListState,
): Modifier {
    if (!kit.slate) return this
    return drawBehind {
        val layout = state.layoutInfo
        val start = -layout.viewportStartOffset
        val pieces =
            layout.visibleItemsInfo.map {
                val top = (start + it.offset).toFloat()
                SheetPiece((it.contentType as? OnSheet)?.group, top, top + it.size)
            }
        val edge = PAGE_SHEET_EDGE.toPx()
        pageSheetSpans(pieces, size.height, overshoot = 60.dp.toPx()).forEach { (top, bottom) ->
            drawSheet(kit.look, top - edge, bottom + edge)
        }
    }
}
