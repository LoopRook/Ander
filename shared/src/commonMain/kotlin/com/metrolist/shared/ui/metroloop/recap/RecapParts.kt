/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: what the recap's Mural and Slate pages share: the sizes, texts that fit their place, covers, the two charts, and
 * how things come in.
 */

package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_recap_albums
import com.metrolist.shared.generated.resources.metroloop_recap_artists
import com.metrolist.shared.generated.resources.metroloop_recap_by
import com.metrolist.shared.generated.resources.metroloop_recap_dates
import com.metrolist.shared.generated.resources.metroloop_recap_day
import com.metrolist.shared.generated.resources.metroloop_recap_day_year
import com.metrolist.shared.generated.resources.metroloop_recap_days_label
import com.metrolist.shared.generated.resources.metroloop_recap_episodes
import com.metrolist.shared.generated.resources.metroloop_recap_fullest_month
import com.metrolist.shared.generated.resources.metroloop_recap_hours
import com.metrolist.shared.generated.resources.metroloop_recap_hours_label
import com.metrolist.shared.generated.resources.metroloop_recap_hours_of_music
import com.metrolist.shared.generated.resources.metroloop_recap_hours_only
import com.metrolist.shared.generated.resources.metroloop_recap_minutes
import com.metrolist.shared.generated.resources.metroloop_recap_minutes_label
import com.metrolist.shared.generated.resources.metroloop_recap_minutes_of_music
import com.metrolist.shared.generated.resources.metroloop_recap_minutes_only
import com.metrolist.shared.generated.resources.metroloop_recap_open_playlist
import com.metrolist.shared.generated.resources.metroloop_recap_pause_music
import com.metrolist.shared.generated.resources.metroloop_recap_play_song
import com.metrolist.shared.generated.resources.metroloop_recap_plays
import com.metrolist.shared.generated.resources.metroloop_recap_plays_label
import com.metrolist.shared.generated.resources.metroloop_recap_save
import com.metrolist.shared.generated.resources.metroloop_recap_save_failed
import com.metrolist.shared.generated.resources.metroloop_recap_session_on
import com.metrolist.shared.generated.resources.metroloop_recap_show_fact
import com.metrolist.shared.generated.resources.metroloop_recap_since
import com.metrolist.shared.generated.resources.metroloop_recap_that_month
import com.metrolist.shared.generated.resources.metroloop_recap_time_known
import com.metrolist.shared.generated.resources.metroloop_recap_title_three_lines
import com.metrolist.shared.generated.resources.metroloop_recap_title_two_lines
import com.metrolist.shared.generated.resources.metroloop_recap_under_a_minute
import com.metrolist.shared.generated.resources.metroloop_recap_update_playlist
import com.metrolist.shared.generated.resources.metroloop_recap_year
import com.metrolist.shared.generated.resources.metroloop_recap_year_over
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.materialSymbol
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.fitTextSize
import com.metrolist.shared.ui.metroloop.home.darkenUntilReadable
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.home.isTitle
import com.metrolist.shared.ui.metroloop.home.monthName
import com.metrolist.shared.ui.metroloop.home.styleType
import com.metrolist.shared.ui.metroloop.home.walkTowards
import com.metrolist.shared.ui.statistics.StatisticsFormatter
import com.metrolist.shared.ui.statistics.rememberStatisticsFormatter
import com.metrolist.shared.ui.theme.contrastRatio
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

internal const val RECAP_DESIGN_WIDTH = 392f

/** Facts grow with the phone's text size up to here; they stand in panels of a fixed size. */
private const val FACT_GROWTH = 1.3f

/** Design units (a 392 wide phone) to dp and text sizes. Titles already fill their place, so they do not grow. */
@Stable
internal class RecapSizes(
    val scale: Float,
    private val density: Density,
    val family: FontFamily,
    val titleFamily: FontFamily,
    val style: HomeStyle,
) {
    fun dp(design: Float): Dp = (design * scale).dp

    /** How much larger than drawn the facts are: 1 to [FACT_GROWTH]. */
    val growth: Float = density.fontScale.coerceIn(1f, FACT_GROWTH)

    fun title(design: Float): TextUnit = with(density) { (design * scale).dp.toSp() }

    fun fact(design: Float): TextUnit = title(design * density.fontScale.coerceAtMost(FACT_GROWTH))
}

@Composable
internal fun rememberRecapSizes(
    width: Dp,
    style: HomeStyle,
): RecapSizes {
    val density = LocalDensity.current
    val family = homeFontFamily()
    val titleFamily = homeTitleFamily(style)
    return remember(width, density, family, titleFamily, style) {
        RecapSizes(width.value / RECAP_DESIGN_WIDTH, density, family, titleFamily, style)
    }
}

/** What the last page's Save button says. */
internal enum class RecapSave { READY, SAVING, SAVED, FAILED, UPDATE, UPDATING }

/** One page's surroundings: whom it draws for, and what its buttons do. */
@Stable
internal class RecapPageContext(
    val story: RecapStory,
    val look: HomeLook,
    val sizes: RecapSizes,
    val formatter: StatisticsFormatter,
    /** Null only where there is no player (pictures). */
    val music: RecapMusic?,
    val animationsOn: Boolean,
    /** From 0 to 1 while the page comes in; read while drawing. */
    val entering: () -> Float,
    val leadPlaying: Boolean,
    /** Plays the year's first song in the app's own player; null when it cannot be played. */
    val playLead: (() -> Unit)?,
    /** Null when there is no song to save. */
    val save: (() -> Unit)?,
    val saveState: RecapSave,
    val share: () -> Unit,
    /** The page is drawn into a picture to share, wider than the page itself, with nothing to tap. */
    val asPicture: Boolean = false,
) {
    fun number(value: Long): String = formatter.number(value)

    fun number(value: Int): String = formatter.number(value.toLong())
}

/** Places something at a design position. */
internal fun Modifier.at(
    sizes: RecapSizes,
    x: Float,
    y: Float,
): Modifier = offset(sizes.dp(x), sizes.dp(y))

internal fun Modifier.sized(
    sizes: RecapSizes,
    width: Float,
    height: Float = width,
): Modifier = size(sizes.dp(width), sizes.dp(height))

// ---- coming in ----

internal const val RECAP_ENTER_MS = 900
private const val STAGGER_MS = 70f
private const val POP_MS = 520f
private const val SETTLE_MS = 440f
private const val POP_FROM = 0.84f
private const val SETTLE_FROM = 18f
private val PopEasing = CubicBezierEasing(0.2f, 1.5f, 0.4f, 1f)
private val CalmEasing = CubicBezierEasing(0.22f, 0.8f, 0.26f, 1f)

private fun RecapPageContext.partOf(
    order: Int,
    duration: Float,
): Float = ((entering() * RECAP_ENTER_MS - order * STAGGER_MS) / duration).coerceIn(0f, 1f)

/** Mural: grows into its place and a little past it. Nothing is ever hidden, so a page that is being swiped is not empty. */
internal fun Modifier.pops(
    page: RecapPageContext,
    order: Int,
): Modifier =
    if (!page.animationsOn) {
        this
    } else {
        graphicsLayer {
            val by = POP_FROM + (1f - POP_FROM) * PopEasing.transform(page.partOf(order, POP_MS))
            scaleX = by
            scaleY = by
        }
    }

/** Slate: slides up into its place and stops there. */
internal fun Modifier.settles(
    page: RecapPageContext,
    order: Int,
): Modifier =
    if (!page.animationsOn) {
        this
    } else {
        graphicsLayer {
            translationY = (1f - CalmEasing.transform(page.partOf(order, SETTLE_MS))) * page.sizes.dp(SETTLE_FROM).toPx()
        }
    }

/** Gives way a little while pressed. */
@Composable
internal fun Modifier.recapButton(
    label: String?,
    enabled: Boolean,
    shape: Shape,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    return graphicsLayer {
        val by = if (pressed) 0.96f else 1f
        scaleX = by
        scaleY = by
        alpha = if (enabled) 1f else 0.5f
    }.clip(shape).clickable(source, null, enabled, label, Role.Button, onClick)
}

// ---- texts ----

private val CenteredLine = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/**
 * A name or title in the largest size from [max] down to [min] at which it fits [width] and [lines] with no word broken. The
 * lines stand closer than the letters are tall, so what sticks out is drawn rather than cut.
 */
@Composable
internal fun FittedText(
    text: String,
    sizes: RecapSizes,
    max: Float,
    min: Float,
    width: Float,
    lines: Int,
    color: Color,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Black,
    spacing: Float = -0.065f,
    lineHeight: Float = 0.92f,
    heading: Boolean = false,
) {
    val measurer = rememberTextMeasurer()
    val room = with(LocalDensity.current) { sizes.dp(width).roundToPx() }

    fun style(design: Float) =
        TextStyle(
            color = color,
            fontFamily = sizes.titleFamily,
            fontWeight = weight,
            fontSize = sizes.title(design),
            letterSpacing = homeTitleSpacing(sizes.style, spacing).em,
            lineHeight = lineHeight.em,
            lineHeightStyle = CenteredLine,
        )

    fun fits(design: Float): Boolean {
        val style = style(design)
        if (text.split(' ', '\n').any { measurer.measure(it, style, softWrap = false).size.width > room }) return false
        return measurer.measure(text, style, constraints = Constraints(maxWidth = room)).lineCount <= lines
    }
    val (size, whole, count) =
        remember(text, room, sizes, max, min, lines, weight, spacing, lineHeight) {
            val found = fitTextSize(max, min, 2f, ::fits)
            val drawn = measurer.measure(text, style(found), constraints = Constraints(maxWidth = room)).lineCount
            Triple(found, fits(found), drawn.coerceAtMost(lines))
        }
    Text(
        text,
        modifier
            .width(sizes.dp(width))
            .then(if (heading) Modifier.semantics { heading() } else Modifier)
            .lineBoxes(sizes.dp(size * lineHeight), sizes.dp(size * (lineHeight / 2f + BASELINE_BELOW_MIDDLE)), count),
        style = style(size),
        maxLines = lines,
        overflow = if (whole) TextOverflow.Visible else TextOverflow.Ellipsis,
    )
}

/** How far a letter's baseline stands under the middle of its line, as a share of its size (Inter's own metrics). */
private const val BASELINE_BELOW_MIDDLE = 0.364f

/**
 * Gives a text exactly [count] lines of [line] height with its first baseline at [baseline], as the pictures were drawn. Phones
 * and the PC each add their own room to a line that is shorter than its letters, which would move everything under it.
 */
private fun Modifier.lineBoxes(
    line: Dp,
    baseline: Dp,
    count: Int,
): Modifier =
    layout { measurable, constraints ->
        val text = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val first = text[FirstBaseline]
        layout(text.width, (line * count).roundToPx()) {
            text.place(0, if (first == AlignmentLine.Unspecified) 0 else baseline.roundToPx() - first)
        }
    }

/** How much closer than usual the letters of a bold line stand. */
internal const val BOLD_SPACING = -0.03f

/** A plain line of text. A large, heavy one is a title and takes the style's title typeface. */
@Composable
internal fun FactText(
    text: String,
    sizes: RecapSizes,
    size: Float,
    color: Color,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    lines: Int = 1,
    spacing: Float = if (weight.weight >= FontWeight.Bold.weight) BOLD_SPACING else 0f,
) {
    val title = styleType(sizes.style).isTitle(size, weight)
    Text(
        text,
        modifier,
        color = color,
        fontFamily = if (title) sizes.titleFamily else sizes.family,
        fontWeight = weight,
        fontSize = sizes.fact(size),
        lineHeight = 1.28.em,
        letterSpacing = (if (title) homeTitleSpacing(sizes.style, spacing) else spacing).em,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The plural [text] for [count], with the number written the way the phone writes numbers. */
@Composable
internal fun RecapPageContext.counted(
    text: PluralStringResource,
    count: Long,
    vararg more: String,
): String = counted(text, count, formatter, *more)

@Composable
internal fun counted(
    text: PluralStringResource,
    count: Long,
    formatter: StatisticsFormatter,
    vararg more: String,
): String = pluralStringResource(text, count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), formatter.number(count), *more)

/** "206 hours of music". */
@Composable
internal fun amountOfMusic(
    amount: RecapAmount,
    formatter: StatisticsFormatter = rememberStatisticsFormatter(),
): String =
    counted(
        when (amount.unit) {
            RecapUnit.HOURS -> Res.plurals.metroloop_recap_hours_of_music
            RecapUnit.MINUTES -> Res.plurals.metroloop_recap_minutes_of_music
            RecapUnit.PLAYS -> Res.plurals.metroloop_recap_plays
        },
        amount.value,
        formatter,
    )

/** "hours of music", to stand under the number. */
@Composable
internal fun amountLabel(amount: RecapAmount): String =
    pluralStringResource(
        when (amount.unit) {
            RecapUnit.HOURS -> Res.plurals.metroloop_recap_hours_label
            RecapUnit.MINUTES -> Res.plurals.metroloop_recap_minutes_label
            RecapUnit.PLAYS -> Res.plurals.metroloop_recap_plays_label
        },
        amount.value.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
    )

/** "38 hours". */
@Composable
internal fun RecapPageContext.amountText(
    timeMs: Long,
    plays: Int,
): String = amountText(recapAmount(timeMs, plays))

/** "38 hours", for a row of a ranked list. */
@Composable
internal fun RecapPageContext.rankText(
    timeMs: Long,
    plays: Int,
): String = recapRankAmount(timeMs, plays)?.let { amountText(it) } ?: stringResource(Res.string.metroloop_recap_under_a_minute)

/** "Dune Telegraph. 5 hours." */
@Composable
internal fun RecapPageContext.byText(
    artists: String,
    timeMs: Long,
    plays: Int,
): String = stringResource(Res.string.metroloop_recap_by, artists, rankText(timeMs, plays))

@Composable
private fun RecapPageContext.amountText(amount: RecapAmount): String =
    counted(
        when (amount.unit) {
            RecapUnit.HOURS -> Res.plurals.metroloop_recap_hours
            RecapUnit.MINUTES -> Res.plurals.metroloop_recap_minutes
            RecapUnit.PLAYS -> Res.plurals.metroloop_recap_plays
        },
        amount.value,
    )

/** "22 December". */
@Composable
internal fun dayText(day: LocalDate): String = stringResource(Res.string.metroloop_recap_day, day.day, monthName(day.month)).keptTogether()

/** Never broken over two lines. */
private fun String.keptTogether(): String = replace(' ', '\u00A0')

@Composable
internal fun RecapStory.openingTitle(): String =
    stringResource(if (wholeYear) Res.string.metroloop_recap_title_two_lines else Res.string.metroloop_recap_title_three_lines)

/** "Your 2026", or "2026 so far" before December. */
@Composable
internal fun RecapStory.yearText(): String =
    stringResource(if (wholeYear) Res.string.metroloop_recap_year_over else Res.string.metroloop_recap_year, year.toString())

@Composable
internal fun RecapStory.datesText(): String =
    stringResource(
        Res.string.metroloop_recap_dates,
        dayText(range.start),
        stringResource(Res.string.metroloop_recap_day_year, range.end.day, monthName(range.end.month), year.toString()).keptTogether(),
    )

/** "3 March to 25 March", or the one day. */
@Composable
internal fun daysText(
    first: LocalDate,
    last: LocalDate,
): String = if (first == last) dayText(first) else stringResource(Res.string.metroloop_recap_dates, dayText(first), dayText(last))

@Composable
internal fun RecapPageContext.saveLabel(): String =
    stringResource(
        when (saveState) {
            RecapSave.READY, RecapSave.SAVING -> Res.string.metroloop_recap_save
            RecapSave.SAVED -> Res.string.metroloop_recap_open_playlist
            RecapSave.FAILED -> Res.string.metroloop_recap_save_failed
            RecapSave.UPDATE, RecapSave.UPDATING -> Res.string.metroloop_recap_update_playlist
        },
    )

/** What the play button on the top song's cover does. */
@Composable
internal fun RecapPageContext.leadLabel(song: String): String =
    if (leadPlaying) stringResource(Res.string.metroloop_recap_pause_music) else stringResource(Res.string.metroloop_recap_play_song, song)

/** Playlist with a play sign once the button opens it. */
internal fun RecapPageContext.saveIcon(): ImageVector =
    if (saveState == RecapSave.SAVED) {
        MetrolistIcons.AutoMirrored.Filled.PlaylistPlay
    } else {
        MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd
    }

/** False while the playlist is being written. */
internal val RecapPageContext.canSave: Boolean get() = saveState != RecapSave.SAVING && saveState != RecapSave.UPDATING

/** An arrow up out of a tray, as in the approved picture. */
internal val RecapShareIcon: ImageVector by lazy {
    materialSymbol(
        name = "Recap.Share",
        pathData =
            "M240-160q-33 0-56.5-23.5T160-240v-200h80v200h480v-200h80v200q0 33-23.5 56.5T720-160H240Z" +
                "m200-160v-366L336-582l-56-58 200-200 200 200-56 58-104-104v366h-80Z",
    )
}

// ---- pictures ----

/** A cover or an artist's picture. Without one, the first letter of [name] stands on [fill]. */
@Composable
internal fun RecapCover(
    url: String?,
    name: String,
    sizes: RecapSizes,
    shape: Shape,
    fill: Color,
    ink: Color,
    letter: Float,
    modifier: Modifier = Modifier,
    lift: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit = {},
) {
    Box(
        modifier
            .then(if (lift > 0.dp) Modifier.recapShadow(lift, shape) else Modifier)
            .clip(shape)
            .background(fill),
        contentAlignment = Alignment.Center,
    ) {
        val pictures = LocalRecapPictures.current
        val picture = url?.let { pictures?.get(it) }
        if (picture != null) {
            Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else if (url != null && pictures == null) {
            AsyncImage(url, Modifier.fillMaxSize())
        } else {
            Text(
                name.trim().take(1).uppercase(),
                color = ink,
                fontFamily = if (styleType(sizes.style).isTitle(letter, FontWeight.Bold)) sizes.titleFamily else sizes.family,
                fontWeight = FontWeight.Bold,
                fontSize = sizes.title(letter),
            )
        }
        content()
    }
}

internal val Shade = Color(0x80000000)

/**
 * The shadow under what is [lift] above the page. The system works its own out from where a thing stands on the screen, which
 * goes wrong in a picture that is never on it, so there the shadow is painted.
 */
@Composable
internal fun Modifier.recapShadow(
    lift: Dp,
    shape: Shape,
    color: Color = Shade,
): Modifier =
    if (LocalRecapPictures.current == null) {
        shadow(lift, shape, clip = false, ambientColor = color, spotColor = color)
    } else {
        val soft = color.copy(alpha = color.alpha * 0.5f)
        dropShadow(shape, Shadow(radius = lift * 1.6f, color = soft, offset = DpOffset(0.dp, lift * 0.6f)))
    }

// ---- charts ----

/** The plays of each hour of the day as 24 bars; the strongest hour stands out. They grow as the page comes in. */
@Composable
internal fun HourBars(
    page: RecapPageContext,
    peak: Color,
    rest: Color,
    round: Boolean,
    modifier: Modifier = Modifier,
) {
    val hours = page.story.hours
    val most = hours.max().coerceAtLeast(1)
    val strongest = hours.indexOf(hours.max())
    val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier) {
        val step = size.width / hours.size
        val bar = step * 0.68f
        val grown = if (page.animationsOn) CalmEasing.transform(page.entering()) else 1f
        hours.forEachIndexed { index, plays ->
            val height = maxOf(bar * 0.5f, size.height * plays / most * grown)
            val x = (if (rightToLeft) hours.size - 1 - index else index) * step + (step - bar) / 2f
            drawRoundRect(
                if (index == strongest) peak else rest,
                Offset(x, size.height - height),
                Size(bar, height),
                if (round) CornerRadius(minOf(bar, height) / 2f) else CornerRadius.Zero,
            )
        }
    }
}

private const val MONTHS_ACROSS = 4
private const val DAYS_ACROSS = 7

/** The year as twelve months of small days: the longest streak in [lit], other days with music in [played], the rest in [off]. */
@Composable
internal fun YearDots(
    page: RecapPageContext,
    lit: Color,
    played: Color,
    off: Color,
    round: Boolean,
    modifier: Modifier = Modifier,
) {
    val days = remember(page.story) { page.story.days.mapTo(HashSet()) { it.first } }
    val streak = page.story.streak
    val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier) {
        val gap = size.width * 0.05f
        val monthWidth = (size.width - gap * (MONTHS_ACROSS - 1)) / MONTHS_ACROSS
        val step = monthWidth / DAYS_ACROSS
        val rowGap = (size.height - step * 15) / 2f
        Month.entries.forEach { month ->
            val column = month.ordinal % MONTHS_ACROSS
            val left = (if (rightToLeft) MONTHS_ACROSS - 1 - column else column) * (monthWidth + gap)
            val top = (month.ordinal / MONTHS_ACROSS) * (step * 5 + rowGap)
            var day = LocalDate(page.story.year, month, 1)
            while (day.month == month) {
                val index = day.day - 1
                val color =
                    when {
                        streak != null && day in streak.first..streak.second -> lit
                        day in days -> played
                        else -> off
                    }
                val across = index % DAYS_ACROSS
                val at = Offset(left + (if (rightToLeft) DAYS_ACROSS - 1 - across else across) * step, top + index / DAYS_ACROSS * step)
                val dot = step * 0.74f
                drawRoundRect(color, at, Size(dot, dot), if (round) CornerRadius(dot / 2f) else CornerRadius.Zero)
                day = day.plus(1, DateTimeUnit.DAY)
            }
        }
    }
}

// ---- facts both styles write the same way ----

/** How many rows follow the lead in a list. */
internal const val LIST_ROWS = 4

/** T139: how many rows follow the lead under New finds and Top podcasts. */
internal const val FIND_ROWS = 3
internal const val SHOW_ROWS = 2

/** "Jun". */
internal fun RecapPageContext.shortMonth(month: Month): String = formatter.month(LocalDate(story.year, month, 1))

/** "June, your fullest month". */
@Composable
internal fun fullestText(month: RecapMonth): String = stringResource(Res.string.metroloop_recap_fullest_month, monthName(month.month))

/** "2 hours that month", of the month's song. */
@Composable
internal fun RecapPageContext.thatMonthText(month: RecapMonth): String =
    stringResource(Res.string.metroloop_recap_that_month, rankText(month.song.playTimeMs, month.song.playCount))

/** "Since March, 29 hours". */
@Composable
internal fun RecapPageContext.sinceText(find: RecapFind): String =
    stringResource(Res.string.metroloop_recap_since, monthName(find.since), rankText(find.artist.playTimeMs, find.artist.playCount))

@Composable
internal fun RecapPageContext.episodesText(show: RecapShow): String = counted(Res.plurals.metroloop_recap_episodes, show.episodes.toLong())

/** "9 hours, 16 episodes". */
@Composable
internal fun RecapPageContext.showText(show: RecapShow): String =
    stringResource(Res.string.metroloop_recap_show_fact, rankText(show.timeMs, 0), episodesText(show))

/** The sentence that explains a listening type. */
@Composable
internal fun RecapPageContext.lineText(trait: RecapTrait): String {
    val numbers =
        trait.numbers.map {
            when (it) {
                is RecapNumber.Percent -> number(it.value) + "%"
                is RecapNumber.Count -> number(it.value)
                is RecapNumber.Year -> it.value.toString()
                is RecapNumber.Hour -> formatter.hour(it.value).keptTogether()
            }
        }
    return when (val line = trait.line) {
        is RecapLine.Plain -> {
            stringResource(line.text, *numbers.toTypedArray())
        }

        is RecapLine.Counted -> {
            val count = (trait.numbers.first() as RecapNumber.Count).value
            pluralStringResource(line.text, count.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), *numbers.toTypedArray())
        }
    }
}

/** "3,412 plays", "612 artists", "148 albums". */
@Composable
internal fun RecapPageContext.counts(): List<String> =
    listOfNotNull(
        counted(Res.plurals.metroloop_recap_plays, story.plays.toLong()),
        counted(Res.plurals.metroloop_recap_artists, story.artists.size.toLong()).takeIf { story.artists.isNotEmpty() },
        counted(Res.plurals.metroloop_recap_albums, story.albums.size.toLong()).takeIf { story.albums.isNotEmpty() },
    )

/** "206 hours, 3,412 plays". */
@Composable
internal fun RecapPageContext.totalsLine(): String {
    val plays = counted(Res.plurals.metroloop_recap_plays, story.plays.toLong())
    return if (story.amount.unit == RecapUnit.PLAYS) plays else amountText(story.timeMs, story.plays) + ", " + plays
}

/** Some plays have no known length (imported history); the page says so instead of passing the time off as all of it. */
@Composable
internal fun RecapPageContext.timeNote(): String? =
    if (story.measuredPlays >= story.plays) {
        null
    } else {
        stringResource(Res.string.metroloop_recap_time_known, number(story.measuredPlays), number(story.plays))
    }

internal fun streakDays(
    first: LocalDate,
    last: LocalDate,
): Int = first.daysUntil(last) + 1

/** "days, 3 March to 25 March", to stand under the number. */
@Composable
internal fun RecapPageContext.daysLabel(
    first: LocalDate,
    last: LocalDate,
): String = pluralStringResource(Res.plurals.metroloop_recap_days_label, streakDays(first, last)) + ", " + daysText(first, last)

/** The longest session: "4 hours on 12 June". */
@Composable
internal fun RecapPageContext.sessionText(): String? {
    val session = story.snapshot.longestSession ?: return null
    if (session.playTimeMs < 60_000) return null
    val day = remember(session) { Instant.fromEpochMilliseconds(session.startMs).toLocalDateTime(TimeZone.currentSystemDefault()).date }
    return stringResource(Res.string.metroloop_recap_session_on, amountText(session.playTimeMs, session.playCount), dayText(day))
}

/** Midnight, six, noon and six under the bars. */
@Composable
internal fun HourLabels(
    page: RecapPageContext,
    color: Color,
) {
    Row(Modifier.fillMaxWidth().padding(top = page.sizes.dp(10f))) {
        for (hour in 0 until 24 step 6) FactText(page.formatter.hour(hour), page.sizes, 13f, color, Modifier.weight(1f))
    }
}

/** A cover's color as a mark on [card], moved towards [ink] until it is clear to see. */
internal fun recapMark(
    cover: Color,
    card: Color,
    ink: Color,
): Color = walkTowards(cover, ink) { contrastRatio(it, card) >= MARK_CONTRAST }

/** A cover's color dark enough to carry white text. */
internal fun recapDeep(cover: Color): Color = darkenUntilReadable(cover, Color.White, DEEP_CONTRAST)

private const val MARK_CONTRAST = 3.0
private const val DEEP_CONTRAST = 6.0

/** "hours, 3,412 plays", to stand under the hours. */
@Composable
internal fun RecapPageContext.totalsLabel(): String =
    pluralStringResource(
        if (story.amount.unit == RecapUnit.HOURS) Res.plurals.metroloop_recap_hours_only else Res.plurals.metroloop_recap_minutes_only,
        story.amount.value
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt(),
    ) + ", " + counted(Res.plurals.metroloop_recap_plays, story.plays.toLong()).keptTogether()
