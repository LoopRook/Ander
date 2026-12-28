/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T108: what the Library page takes from Mural and Slate: colours, sides, shapes, the page background and, in Slate, the
 * one white sheet behind the covers. With neither style on, every value here is Metrolist's own.
 */

package com.metrolist.shared.ui.metroloop.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.metroloop.home.HomeCoverTint
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.LocalAnderHomeSideways
import com.metrolist.shared.ui.metroloop.home.LocalHomeLook
import com.metrolist.shared.ui.metroloop.home.a.homeABackground
import com.metrolist.shared.ui.metroloop.home.a.topRowFill
import com.metrolist.shared.ui.metroloop.home.b.homeBBackground
import com.metrolist.shared.ui.metroloop.home.b.homeBShadow
import com.metrolist.shared.ui.metroloop.home.b.rememberHomeBRoom
import com.metrolist.shared.ui.metroloop.home.isSidewaysWindow
import com.metrolist.shared.ui.metroloop.home.readableInk
import com.metrolist.shared.ui.metroloop.home.rememberTintSpec
import com.metrolist.shared.ui.metroloop.home.softInk
import com.metrolist.shared.ui.metroloop.home.toColorScheme
import com.metrolist.shared.ui.navigation.AdaptiveHeightBreakpoint
import com.metrolist.shared.ui.navigation.heightBreakpoint
import com.metrolist.shared.ui.theme.contrastRatio
import com.metrolist.shared.ui.theme.gridCellInset
import com.metrolist.shared.ui.theme.gridCellShape
import kotlin.math.roundToInt

private val InkDark = Color(0xFF141517)
private val InkLight = Color(0xFFF3F3F1)
private const val DESIGN_WIDTH = 392f
private const val MIN_FILL_CONTRAST = 1.05
private val STATUS_BAND = 44.dp
private val LOW_STATUS_BAND = 16.dp

/** How far the title, filters and sort row stand from the screen's edge. */
internal val LIBRARY_HEADER_SIDE = 20.dp

// Slate's sheet: its distance from the screen's edge, and its covers' distance from its own edge.
private val SHEET_SIDE = 12.dp
private val SHEET_INSET = 16.dp
private val SHEET_TOP = 4.dp
private val SHEET_BOTTOM = 18.dp
private val SHADOW_DROP = 6.dp
private const val SHADOW_LAYERS = 5
private const val SHADOW_LAYER_ALPHA = 0.05f

/** Slate's sheet's distance from the screen's edge. */
internal fun librarySheetSide(): Dp = SHEET_SIDE

/** How many covers stand beside each other on an upright phone until the owner pinches the grid to another number. */
internal const val LIBRARY_COLUMNS = 3

/** The room an upright phone's columns share out, as in Metrolist's own wide grid: a cover never gets narrower than its part of it. */
private const val COLUMNS_SHARE_DP = 360f

// T133: how narrow and how wide a cover may get on a wide page.
private const val WIDE_COVER_MIN_DP = 80f
private const val WIDE_COVER_MAX_DP = 240f

/** T133: a page with room for one more cover than an upright phone shows. */
internal fun isWideLibraryGrid(
    width: Dp,
    gap: Dp,
): Boolean = width.value + gap.value >= (LIBRARY_COLUMNS + 1) * (COLUMNS_SHARE_DP / LIBRARY_COLUMNS + gap.value)

/** T133: the numbers of covers a pinch can reach on a wide page. */
internal fun libraryWideColumns(
    width: Dp,
    gap: Dp,
): IntRange {
    val room = width.value + gap.value
    val fewest = (room / (WIDE_COVER_MAX_DP + gap.value)).toInt().coerceAtLeast(2)
    return fewest..(room / (WIDE_COVER_MIN_DP + gap.value)).toInt().coerceAtLeast(fewest)
}

/** T133: what is saved after a pinch on a wide page: how wide, in dp, one of [columns] covers is there. */
internal fun libraryCoverWidth(
    width: Dp,
    gap: Dp,
    columns: Int,
): Int = ((width.value + gap.value) / columns - gap.value).roundToInt()

/**
 * T133: how many covers fit beside each other in [width] with [gap] between them. An upright phone gets [chosen] (the pinched
 * number, or [LIBRARY_COLUMNS]). On a wide page ([isWideLibraryGrid]) covers are about [coverWidth] dp wide, as pinched there, or
 * with none saved (0) about as wide as [chosen] makes them upright.
 */
internal fun libraryColumnCount(
    width: Dp,
    gap: Dp,
    chosen: Int,
    coverWidth: Int = 0,
): Int {
    val columns = chosen.coerceAtLeast(1)
    if (!isWideLibraryGrid(width, gap)) return columns
    val room = width.value + gap.value
    val fitting =
        if (coverWidth > 0) {
            (room / (coverWidth + gap.value)).roundToInt()
        } else {
            maxOf(columns, (room / (COLUMNS_SHARE_DP / columns + gap.value)).toInt())
        }
    return fitting.coerceIn(libraryWideColumns(width, gap))
}

/** T133: the Library's grid, [libraryColumnCount] columns for the room it is given. */
internal data class AnderLibraryCells(
    private val chosen: Int,
    private val coverWidth: Int,
) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(
        availableSize: Int,
        spacing: Int,
    ): List<Int> {
        val cells = GridCells.Fixed(libraryColumnCount(availableSize.toDp(), spacing.toDp(), chosen, coverWidth))
        return with(cells) { calculateCrossAxisCellSizes(availableSize, spacing) }
    }
}

/** T133: a phone held sideways (or as low a window): the title and the filters share one line to leave room for covers. */
@Composable
internal fun isLowSidewaysWindow(): Boolean {
    val window = LocalWindowInfo.current
    val density = LocalDensity.current
    val low =
        remember(window, density) {
            derivedStateOf {
                val size = window.containerSize
                val height = with(density) { size.height.toDp() }
                isSidewaysWindow(size.width, size.height) && height.heightBreakpoint == AdaptiveHeightBreakpoint.COMPACT
            }
        }
    return low.value
}

// T133: a tablet's page background is drawn no larger than for a page this wide.
private const val BACKGROUND_MAX_WIDTH_DP = 600f

/**
 * T133: design units to pixels for the page background. It follows the window's shorter side, up to
 * [BACKGROUND_MAX_WIDTH_DP]: an upright phone's is its width, as before, and a wide window's heights do not grow with its width.
 */
internal fun libraryBackgroundScale(
    widthPx: Int,
    heightPx: Int,
    density: Float,
): Float = minOf(widthPx.toFloat(), heightPx.toFloat(), BACKGROUND_MAX_WIDTH_DP * density) / DESIGN_WIDTH

private val LOW_TITLE_MAX_WIDTH = 220.dp
private val LOW_FILTERS_MIN_WIDTH = 200.dp
private const val LOW_TITLE_MIN_SHARE = 0.35f

/** T133: how wide the title may get where it shares a [line] with the filters: they keep [LOW_FILTERS_MIN_WIDTH], or most of it. */
internal fun lowTitleMaxWidth(line: Dp): Dp = minOf(LOW_TITLE_MAX_WIDTH, maxOf(line - LOW_FILTERS_MIN_WIDTH, line * LOW_TITLE_MIN_SHARE))

/** T133: whether Back ends the search instead of leaving the filter: a search field that is [open], or words still filtering. */
fun libraryBackEndsSearch(
    styled: Boolean,
    podcasts: Boolean,
    open: Boolean,
    query: String,
): Boolean = styled && !podcasts && (open || query.isNotEmpty())

/** The look the Library is drawn in, or null for Metrolist's own page. */
@Composable
fun libraryLook(): HomeLook? = LocalHomeLook.current?.takeIf { it.style == HomeStyle.HOME_A || it.style == HomeStyle.HOME_B }

/** The covers' distance from the screen's edge. */
internal fun librarySide(look: HomeLook): Dp = if (look.style == HomeStyle.HOME_B) SHEET_SIDE + SHEET_INSET else LIBRARY_HEADER_SIDE

/** The room between covers side by side; null leaves Metrolist's. */
internal fun libraryColumnGap(look: HomeLook?): Dp? = if (look == null) null else 12.dp

/** The room between one line of covers, or one row, and the next; null leaves Metrolist's. */
internal fun libraryRowGap(
    look: HomeLook?,
    isGridView: Boolean,
): Dp? =
    when {
        look == null -> null
        isGridView -> 16.dp
        else -> 4.dp
    }

/** The page starts right below the status bar: there is no top bar over it. */
@Composable
fun libraryTopPadding(): Dp =
    maxOf(if (isLowSidewaysWindow()) LOW_STATUS_BAND else STATUS_BAND, WindowInsets.statusBars.asPaddingValues().calculateTopPadding())

/** Slate's look as seen on its white sheet, so text and icons there take the ink that reads on the sheet, not on the wall. */
internal fun HomeLook.onSheet(): HomeLook {
    val sheetInk = readableInk(panel, InkDark, InkLight)
    return copy(
        isDark = sheetInk.luminance() > panel.luminance(),
        background = panel,
        backgroundTop = panel,
        wallLight = panel,
        floor = panel,
        deep = panel,
        ink = sheetInk,
        inkSoft = softInk(sheetInk, panel),
        panel = panelDark,
    )
}

/** The colour of filters and the search field: the panel's, or a light wash of the ink where the panel would vanish into the page. */
internal fun libraryFill(look: HomeLook): Color =
    if (contrastRatio(look.panel, look.background) >= MIN_FILL_CONTRAST) {
        look.panel
    } else {
        look.topRowFill().compositeOver(look.background)
    }

/** The search field's shape and colour on the Library page; null anywhere else. */
class LibraryFieldLook(
    val shape: Shape,
    val color: Color,
)

val LocalLibraryFieldLook = compositionLocalOf<LibraryFieldLook?> { null }

/** The box the Library's content sits in. In Slate the theme inside is the sheet's. */
@Composable
fun LibraryFrame(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val look = libraryLook()
    if (look == null) {
        Box(modifier, content = content)
        return
    }
    val slate = look.style == HomeStyle.HOME_B
    val base = MaterialTheme.colorScheme
    val scheme = remember(look, base) { if (slate) look.onSheet().toColorScheme(base) else base }
    val field = remember(look) { LibraryFieldLook(if (slate) RoundedCornerShape(2.dp) else CircleShape, libraryFill(look)) }
    MaterialTheme(
        colorScheme = scheme,
        motionScheme = MaterialTheme.motionScheme,
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography,
    ) {
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface, LocalLibraryFieldLook provides field) {
            Box(modifier, content = content)
        }
    }
}

/** The search field's look where it stands on Slate's sheet instead of on the wall. */
@Composable
fun LibraryFieldOnSheet(content: @Composable () -> Unit) {
    val look = libraryLook()
    val field = LocalLibraryFieldLook.current
    if (look?.style != HomeStyle.HOME_B || field == null) {
        content()
        return
    }
    val onSheet =
        remember(look, field) {
            val sheet = look.onSheet()
            LibraryFieldLook(field.shape, sheet.topRowFill().compositeOver(sheet.background))
        }
    CompositionLocalProvider(LocalLibraryFieldLook provides onSheet, content = content)
}

/**
 * The page background, the same one Home has; it stays put while the covers scroll over it. T138: on a phone held sideways the app
 * draws one wall behind the page and the rail (`sidewaysWall`), so the page adds none.
 */
@Composable
fun Modifier.libraryBackground(look: HomeLook?): Modifier {
    if (look == null || LocalAnderHomeSideways.current) return this
    val window = LocalWindowInfo.current
    val density = LocalDensity.current.density
    val scaleState =
        remember(window, density) {
            derivedStateOf { libraryBackgroundScale(window.containerSize.width, window.containerSize.height, density) }
        }
    val scale = scaleState.value
    if (scale <= 0f) return this // MetroLoop: T133 no window size yet
    if (look.style == HomeStyle.HOME_B) return homeBBackground(rememberHomeBRoom(look, animationsOn = true), scale)
    // Read while drawing, so a fading tint does not rebuild the page.
    val top = animateColorAsState(look.backgroundTop, rememberTintSpec(HomeCoverTint.mural, true), label = "libraryTint")
    return homeABackground(look, { top.value }, scale)
}

/** A cover's shape: artists are round in Mural; Slate keeps every cover square. */
internal fun libraryCoverShape(
    look: HomeLook,
    isArtist: Boolean,
    radius: Dp,
): Shape =
    when {
        look.style == HomeStyle.HOME_B -> RectangleShape
        isArtist -> CircleShape
        else -> RoundedCornerShape(radius)
    }

/** The touch area of one cell. The lower corners stay tight so they never cut into the name under the cover. */
@Composable
fun libraryCellShape(): Shape {
    val look = libraryLook() ?: return gridCellShape()
    if (look.style == HomeStyle.HOME_B) return RectangleShape
    return RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 4.dp, bottomStart = 4.dp)
}

@Composable
fun libraryCellInset(): Dp = if (libraryLook() == null) gridCellInset() else 0.dp

/** The podcast rows: cards in Metrolist, plain rows on the page (Mural) or on the sheet (Slate). */
@Composable
fun libraryRowColor(): Color = if (libraryLook() == null) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent

@Composable
fun libraryRowShape(): Shape =
    when (libraryLook()?.style) {
        null -> RoundedCornerShape(18.dp)
        HomeStyle.HOME_B -> RectangleShape
        else -> RoundedCornerShape(20.dp)
    }

@Composable
fun libraryRowCoverShape(): Shape = libraryLook()?.let { libraryCoverShape(it, isArtist = false, radius = 16.dp) } ?: gridCellShape()

/** The space beside a podcast row; the row's own 12 dp of padding comes on top. */
@Composable
fun libraryRowSide(): Dp = libraryLook()?.let { librarySide(it) - 12.dp } ?: 12.dp

/** The space beside a heading, the sort row and the search field among the podcast rows. */
@Composable
fun libraryLabelSide(): Dp = libraryLook()?.let(::librarySide) ?: 16.dp

/** Where the sheet starts and ends on the screen, in pixels. */
internal data class SheetSpan(
    val top: Float,
    val bottom: Float,
)

/** One item on screen: its place in the list and its edges in pixels. */
internal data class SheetItem(
    val index: Int,
    val top: Float,
    val bottom: Float,
)

/**
 * The sheet runs from item [firstIndex] to the last of [total] items, and ends under the lowest one: covers in the last
 * line can differ in height. A part scrolled out of view carries on [overshoot] past the screen, so the sheet's edge and
 * shadow are only seen where it really ends. Null while the sheet is not reached.
 */
internal fun sheetSpan(
    visible: List<SheetItem>,
    firstIndex: Int,
    total: Int,
    height: Float,
    overshoot: Float,
): SheetSpan? {
    val lastIndex = visible.maxOfOrNull { it.index } ?: return null
    if (lastIndex < firstIndex) return null
    val top = visible.firstOrNull { it.index == firstIndex }?.top ?: -overshoot
    val bottom = if (lastIndex == total - 1) visible.maxOf { it.bottom } else height + overshoot
    return SheetSpan(top, bottom)
}

/** Draws Slate's sheet behind a grid whose covers start at item [firstIndex]. Nothing in the other styles. */
internal fun Modifier.librarySheet(
    look: HomeLook?,
    state: LazyGridState,
    firstIndex: Int,
): Modifier =
    sheet(look, firstIndex) {
        val layout = state.layoutInfo
        val start = -layout.viewportStartOffset
        layout.totalItemsCount to
            layout.visibleItemsInfo.map {
                SheetItem(it.index, (start + it.offset.y).toFloat(), (start + it.offset.y + it.size.height).toFloat())
            }
    }

/** The same sheet behind a list of rows. */
fun Modifier.librarySheet(
    look: HomeLook?,
    state: LazyListState,
    firstIndex: Int,
): Modifier =
    sheet(look, firstIndex) {
        val layout = state.layoutInfo
        val start = -layout.viewportStartOffset
        layout.totalItemsCount to
            layout.visibleItemsInfo.map {
                SheetItem(it.index, (start + it.offset).toFloat(), (start + it.offset + it.size).toFloat())
            }
    }

/** [items] is read while drawing, so scrolling only redraws the sheet and it never trails the covers. */
private fun Modifier.sheet(
    look: HomeLook?,
    firstIndex: Int,
    items: () -> Pair<Int, List<SheetItem>>,
): Modifier {
    if (look?.style != HomeStyle.HOME_B) return this
    return drawBehind {
        val (total, visible) = items()
        val span = sheetSpan(visible, firstIndex, total, size.height, overshoot = 60.dp.toPx()) ?: return@drawBehind
        drawSheet(look, span.top - SHEET_TOP.toPx(), span.bottom + SHEET_BOTTOM.toPx())
    }
}

internal fun DrawScope.drawSheet(
    look: HomeLook,
    top: Float,
    bottom: Float,
) {
    // One pixel in from the bar's edge: the same edge on both would let the light sheet's softened rim show beside the bar.
    val left = SHEET_SIDE.toPx() + 1f
    val width = size.width - left * 2
    val shadow = homeBShadow(look).copy(alpha = SHADOW_LAYER_ALPHA)
    for (layer in SHADOW_LAYERS downTo 1) {
        val spread = layer * 2.5.dp.toPx()
        drawRoundRect(
            color = shadow,
            topLeft = Offset(left - spread, top - spread + SHADOW_DROP.toPx()),
            size = Size(width + spread * 2, bottom - top + spread * 2),
            cornerRadius = CornerRadius(spread + 2.dp.toPx()),
        )
    }
    drawRoundRect(look.panel, Offset(left, top), Size(width, bottom - top), CornerRadius(2.dp.toPx()))
}
