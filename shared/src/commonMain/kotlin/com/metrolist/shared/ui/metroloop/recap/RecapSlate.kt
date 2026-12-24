/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: the recap's pages in Slate: panels on a wall that overlap, one dark panel with the number, red only on play.
 */

package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_recap_age
import com.metrolist.shared.generated.resources.metroloop_recap_age_average
import com.metrolist.shared.generated.resources.metroloop_recap_age_decade
import com.metrolist.shared.generated.resources.metroloop_recap_artists
import com.metrolist.shared.generated.resources.metroloop_recap_biggest_day
import com.metrolist.shared.generated.resources.metroloop_recap_finds
import com.metrolist.shared.generated.resources.metroloop_recap_hour
import com.metrolist.shared.generated.resources.metroloop_recap_hour_most
import com.metrolist.shared.generated.resources.metroloop_recap_listening_hours_label
import com.metrolist.shared.generated.resources.metroloop_recap_listening_minutes_label
import com.metrolist.shared.generated.resources.metroloop_recap_longest_episode
import com.metrolist.shared.generated.resources.metroloop_recap_minutes_a_day_label
import com.metrolist.shared.generated.resources.metroloop_recap_months
import com.metrolist.shared.generated.resources.metroloop_recap_music_from
import com.metrolist.shared.generated.resources.metroloop_recap_new_artists_label
import com.metrolist.shared.generated.resources.metroloop_recap_personality_second
import com.metrolist.shared.generated.resources.metroloop_recap_personality_short
import com.metrolist.shared.generated.resources.metroloop_recap_play_song
import com.metrolist.shared.generated.resources.metroloop_recap_plays_label
import com.metrolist.shared.generated.resources.metroloop_recap_plays_then_label
import com.metrolist.shared.generated.resources.metroloop_recap_podcasts
import com.metrolist.shared.generated.resources.metroloop_recap_session
import com.metrolist.shared.generated.resources.metroloop_recap_streak
import com.metrolist.shared.generated.resources.metroloop_recap_time
import com.metrolist.shared.generated.resources.metroloop_recap_title_three_lines
import com.metrolist.shared.generated.resources.metroloop_recap_top_album
import com.metrolist.shared.generated.resources.metroloop_recap_top_albums
import com.metrolist.shared.generated.resources.metroloop_recap_top_artist_time
import com.metrolist.shared.generated.resources.metroloop_recap_top_artists
import com.metrolist.shared.generated.resources.metroloop_recap_top_song
import com.metrolist.shared.generated.resources.metroloop_recap_top_songs
import com.metrolist.shared.generated.resources.metroloop_recap_year
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.b.homeBShadow
import com.metrolist.shared.ui.metroloop.home.mixSrgb
import com.metrolist.shared.ui.metroloop.home.monthName
import com.metrolist.shared.ui.metroloop.home.weekdayName
import com.metrolist.shared.ui.metroloop.movesWhileWaiting
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val SIDE = 20f
private const val TITLE_TOP = 118f
private const val PANEL_LEFT = 12f
private const val ROWS_TOP = 498f
private const val ROW_HEIGHT = 68f

private val SquareShape = RoundedCornerShape(2.dp)

/** The inks on the light and the dark panel; panels stay light or dark in every Slate theme. */
private val PanelInk = Color(0xFF141517)
private val PanelSoft = Color(0xFF55575C)
private val DarkInk = Color(0xFFF5F5F3)
private val DarkSoft = Color(0xFFC6C7CA)

@Composable
internal fun SlateRecapPage(
    chapter: RecapChapter,
    page: RecapPageContext,
) {
    when (chapter) {
        RecapChapter.COVER -> SlateOpening(page)
        RecapChapter.TIME -> SlateTime(page)
        RecapChapter.HOURS -> SlateHours(page)
        RecapChapter.TRACKS -> SlateSongs(page)
        RecapChapter.MONTHS -> SlateMonths(page)
        RecapChapter.STREAK -> SlateStreak(page)
        RecapChapter.ARTISTS -> SlateArtists(page)
        RecapChapter.MIX -> SlateCrowd(page)
        RecapChapter.FINDS -> SlateFinds(page)
        RecapChapter.DAY -> SlateDay(page)
        RecapChapter.ALBUMS -> SlateAlbums(page)
        RecapChapter.PODCASTS -> SlatePodcasts(page)
        RecapChapter.LISTENING_AGE -> SlateAge(page)
        RecapChapter.PERSONALITY -> SlatePersonality(page)
        RecapChapter.SUMMARY -> SlateSummary(page)
    }
}

@Composable
private fun SlateTitle(
    text: String,
    page: RecapPageContext,
    max: Float = 52f,
) {
    FittedText(
        text,
        page.sizes,
        max = max,
        min = 30f,
        width = 352f,
        lines = 1,
        color = page.look.ink,
        modifier = Modifier.at(page.sizes, SIDE, TITLE_TOP),
        weight = FontWeight.Bold,
        spacing = -0.06f,
        heading = true,
    )
}

@Composable
private fun SlatePanel(
    page: RecapPageContext,
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    order: Int,
    dark: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        Modifier
            .at(page.sizes, x, y)
            .settles(page, order)
            .sized(page.sizes, width, height)
            .then(if (page.asPicture) Modifier.recapShadow(14.dp, SquareShape, homeBShadow(page.look)) else Modifier)
            .homeBPanel(page.look, dark = dark, lifted = !page.asPicture),
        content = content,
    )
}

/** The dark panel: one number and what it counts. */
@Composable
private fun SlateNumber(
    page: RecapPageContext,
    number: String,
    label: String,
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    max: Float = 48f,
    order: Int = 2,
) {
    val sizes = page.sizes
    SlatePanel(page, x, y, width, height, order, dark = true) {
        Column(Modifier.padding(start = sizes.dp(15f), top = sizes.dp(14f), end = sizes.dp(10f))) {
            FittedText(number, sizes, max, 20f, width - 25f, 1, DarkInk, weight = FontWeight.Bold, spacing = -0.05f, lineHeight = 1.05f)
            FactText(label, sizes, 13f, DarkSoft, Modifier.padding(top = sizes.dp(5f)), lines = 4)
        }
    }
}

@Composable
private fun SlateCover(
    url: String?,
    name: String,
    page: RecapPageContext,
    letter: Float,
    modifier: Modifier,
    lift: Boolean = false,
) {
    // A picture that only decorates the page is left out when there is none.
    if (url == null && name.isEmpty()) return
    RecapCover(
        url,
        name,
        page.sizes,
        SquareShape,
        mixSrgb(PanelInk, page.look.panel, 0.16f),
        PanelInk,
        letter,
        modifier,
        if (lift) 14.dp else 0.dp,
    )
}

/** The red square: play, and nothing else in the recap is red but the small triangle in the header. */
@Composable
private fun SlatePlay(
    page: RecapPageContext,
    label: String,
    playing: Boolean,
    x: Float,
    y: Float,
    size: Float,
    enabled: Boolean = true,
    waiting: Boolean = false,
    onClick: () -> Unit,
) {
    val sizes = page.sizes
    Box(
        Modifier
            .at(sizes, x, y)
            .settles(page, 3)
            .movesWhileWaiting(waiting, true, page.animationsOn)
            .sized(sizes, size)
            .homeBPanel(page.look, highlight = false, fill = page.look.accent)
            .recapButton(label, enabled, SquareShape, onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (playing) MetrolistIcons.Filled.Pause else MetrolistIcons.Filled.PlayArrow,
            label,
            Modifier.size(sizes.dp(size * 0.56f)),
            tint = page.look.onAccent,
        )
    }
}

@Composable
private fun SlateOpening(page: RecapPageContext) {
    val sizes = page.sizes
    val story = page.story
    val others = story.openingCovers()
    others.getOrNull(0)?.let {
        SlateCover(it, "", page, 40f, Modifier.at(sizes, 268f, 384f).settles(page, 3).sized(sizes, 108f), lift = true)
    }
    SlatePanel(page, 16f, 150f, 292f, 438f, 0) {
        Column(Modifier.padding(start = sizes.dp(20f), top = sizes.dp(20f))) {
            FittedText(
                stringResource(Res.string.metroloop_recap_title_three_lines),
                sizes,
                52f,
                30f,
                214f,
                3,
                PanelInk,
                weight = FontWeight.Bold,
                spacing = -0.06f,
                lineHeight = 0.95f,
                heading = true,
            )
            FactText(
                story.datesText(),
                sizes,
                13f,
                PanelSoft,
                Modifier.padding(top = sizes.dp(12f)).width(sizes.dp(180f)),
                lines = 3,
            )
        }
        SlateCover(
            story.cover(RecapChapter.COVER),
            story.songs
                .firstOrNull()
                ?.title
                .orEmpty(),
            page,
            90f,
            Modifier.align(Alignment.BottomEnd).sized(sizes, 196f, 176f),
        )
    }
    SlateNumber(page, page.number(story.amount.value), amountLabel(story.amount), 252f, 226f, 128f, 136f)
    others.getOrNull(1)?.let {
        SlateCover(it, "", page, 40f, Modifier.at(sizes, 252f, 524f).settles(page, 4).sized(sizes, 124f), lift = true)
    }
    if (page.music != null) {
        val label = page.music.label(opening = true)
        SlatePlay(page, label, page.music.playing, 36f, 540f, 96f, page.music.ready, page.music.loading, page.music::tap)
        FactText(label, sizes, 20f, page.look.ink, Modifier.at(sizes, 36f, 656f).width(sizes.dp(330f)), FontWeight.Bold, spacing = -0.045f)
        FactText(
            stringResource(Res.string.metroloop_recap_music_from),
            sizes,
            13f,
            page.look.inkSoft,
            Modifier.at(sizes, 36f, 684f).width(sizes.dp(330f)),
        )
    }
}

/** The panel that leads a list: the name, who made it, and the cover in the corner. */
@Composable
private fun SlateLead(
    name: String,
    fact: String?,
    url: String?,
    page: RecapPageContext,
    height: Float = 272f,
    coverHeight: Float = 140f,
) {
    val sizes = page.sizes
    SlatePanel(page, PANEL_LEFT, 190f, 320f, height, 0) {
        SlateCover(url, name, page, 80f, Modifier.align(Alignment.BottomEnd).sized(sizes, 180f, coverHeight))
        Column(Modifier.padding(start = sizes.dp(20f), top = sizes.dp(20f))) {
            FittedText(name, sizes, 42f, 22f, 226f, 2, PanelInk, weight = FontWeight.Bold, spacing = -0.055f, lineHeight = 0.98f)
            if (fact != null) FactText(fact, sizes, 13f, PanelSoft, Modifier.padding(top = sizes.dp(8f)).width(sizes.dp(226f)))
        }
    }
}

private class SlateRow(
    val url: String?,
    val name: String,
    val fact: String,
)

/** The rest of a list on one sheet, a hairline between the rows. */
@Composable
private fun SlateRows(
    rows: List<SlateRow>,
    page: RecapPageContext,
    top: Float = ROWS_TOP,
) {
    if (rows.isEmpty()) return
    val sizes = page.sizes
    SlatePanel(page, PANEL_LEFT, top, 368f, rows.size * ROW_HEIGHT, 2) {
        Column {
            rows.forEachIndexed { index, row ->
                Row(
                    Modifier.fillMaxWidth().height(sizes.dp(ROW_HEIGHT)).padding(horizontal = sizes.dp(16f)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FactText(page.number(index + 2), sizes, 20f, PanelInk, Modifier.width(sizes.dp(30f)), FontWeight.Bold)
                    SlateCover(row.url, row.name, page, 22f, Modifier.sized(sizes, 48f))
                    Column(Modifier.padding(start = sizes.dp(14f)).weight(1f)) {
                        FactText(row.name, sizes, 18f, PanelInk, weight = FontWeight.Bold, spacing = -0.045f)
                        FactText(row.fact, sizes, 13f, PanelSoft)
                    }
                }
            }
        }
        for (index in 1 until rows.size) {
            Box(
                Modifier
                    .at(sizes, 0f, index * ROW_HEIGHT)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(PanelInk.copy(alpha = 0.12f)),
            )
        }
    }
}

/** How long the first of a list was heard, over the edge of its panel. */
@Composable
private fun SlateLeadAmount(
    timeMs: Long,
    plays: Int,
    page: RecapPageContext,
) {
    val amount = recapAmount(timeMs, plays)
    SlateNumber(page, page.number(amount.value), amountLabel(amount), 270f, 218f, 110f, 126f, max = 44f)
}

@Composable
private fun SlateSongs(page: RecapPageContext) {
    val songs = page.story.songs
    val lead = songs.first()
    SlateTitle(stringResource(Res.string.metroloop_recap_top_songs), page)
    SlateLead(lead.title, lead.artists, lead.thumbnailUrl, page)
    SlateLeadAmount(lead.playTimeMs, lead.playCount, page)
    page.playLead?.let {
        val label = stringResource(Res.string.metroloop_recap_play_song, lead.title)
        SlatePlay(page, label, page.leadPlaying, 30f, 398f, 76f, onClick = it)
    }
    SlateRows(
        songs.drop(1).take(LIST_ROWS).map {
            SlateRow(it.thumbnailUrl, it.title, page.byText(it.artists, it.playTimeMs, it.playCount))
        },
        page,
    )
}

@Composable
private fun SlateAlbums(page: RecapPageContext) {
    val albums = page.story.albums
    val lead = albums.first()
    SlateTitle(stringResource(Res.string.metroloop_recap_top_albums), page)
    SlateLead(lead.name, lead.artists, lead.thumbnailUrl, page)
    SlateLeadAmount(lead.playTimeMs, lead.playCount, page)
    SlateRows(
        albums.drop(1).take(LIST_ROWS).map {
            SlateRow(it.thumbnailUrl, it.name, page.byText(it.artists, it.playTimeMs, it.playCount))
        },
        page,
    )
}

@Composable
private fun SlateArtists(page: RecapPageContext) {
    val story = page.story
    val lead = story.artists.first()
    SlateTitle(stringResource(Res.string.metroloop_recap_top_artists), page)
    SlateLead(lead.name, null, story.artistCover(lead), page)
    SlateLeadAmount(lead.playTimeMs, lead.playCount, page)
    SlateRows(
        story.artists.drop(1).take(LIST_ROWS).map {
            SlateRow(story.artistCover(it), it.name, page.rankText(it.playTimeMs, it.playCount))
        },
        page,
    )
}

@Composable
private fun SlateTime(page: RecapPageContext) {
    val sizes = page.sizes
    val story = page.story
    SlateTitle(stringResource(Res.string.metroloop_recap_time), page)
    SlatePanel(page, PANEL_LEFT, 190f, 328f, 346f, 0) {
        SlateCover(
            story.cover(RecapChapter.TIME),
            "",
            page,
            40f,
            Modifier.align(Alignment.BottomEnd).sized(sizes, 214f, 164f),
        )
        Column(Modifier.padding(start = sizes.dp(20f), top = sizes.dp(14f))) {
            FittedText(
                page.number(story.amount.value),
                sizes,
                132f,
                56f,
                290f,
                1,
                PanelInk,
                weight = FontWeight.Bold,
                spacing = -0.07f,
                lineHeight = 0.96f,
            )
            FactText(amountLabel(story.amount), sizes, 16f, PanelSoft, Modifier.width(sizes.dp(290f)))
        }
    }
    if (story.minutesADay > 0) {
        SlateNumber(
            page,
            page.number(story.minutesADay),
            pluralStringResource(Res.plurals.metroloop_recap_minutes_a_day_label, story.minutesADay.toInt()),
            242f,
            488f,
            138f,
            136f,
        )
    }
    val note = page.timeNote()
    SlatePanel(page, PANEL_LEFT, 584f, 206f, 118f, 3) {
        Column(Modifier.fillMaxSize().padding(horizontal = sizes.dp(16f)), verticalArrangement = Arrangement.Center) {
            for (line in page.counts()) FactText(line, sizes, 17f, PanelInk, weight = FontWeight.Bold)
        }
    }
    note?.let { FactText(it, sizes, 13f, page.look.inkSoft, Modifier.at(sizes, SIDE, 722f).width(sizes.dp(352f)), lines = 2) }
}

@Composable
private fun SlateHours(page: RecapPageContext) {
    val sizes = page.sizes
    val hours = page.story.hours
    val peak = hours.indexOf(hours.max())
    SlateTitle(stringResource(Res.string.metroloop_recap_hour), page)
    SlatePanel(page, PANEL_LEFT, 190f, 368f, 384f, 0) {
        Column(Modifier.fillMaxSize().padding(sizes.dp(20f))) {
            FactText(stringResource(Res.string.metroloop_recap_hour_most), sizes, 14f, PanelSoft)
            FittedText(
                page.formatter.hour(peak),
                sizes,
                88f,
                44f,
                328f,
                1,
                PanelInk,
                Modifier.padding(bottom = sizes.dp(18f)),
                weight = FontWeight.Bold,
                spacing = -0.065f,
                lineHeight = 1.02f,
            )
            HourBars(page, PanelInk, PanelInk.copy(alpha = 0.22f), round = false, Modifier.fillMaxWidth().weight(1f))
            HourLabels(page, PanelSoft)
        }
    }
    SlateNumber(
        page,
        page.number(hours[peak]),
        pluralStringResource(Res.plurals.metroloop_recap_plays_then_label, hours[peak]),
        242f,
        562f,
        138f,
        126f,
    )
    SlateCover(
        page.story.cover(RecapChapter.HOURS),
        "",
        page,
        40f,
        Modifier.at(sizes, 28f, 592f).settles(page, 3).sized(sizes, 124f),
        lift = true,
    )
}

@Composable
private fun SlateStreak(page: RecapPageContext) {
    val sizes = page.sizes
    val (first, last) = page.story.streak ?: return
    val days = streakDays(first, last)
    SlateTitle(stringResource(Res.string.metroloop_recap_streak), page)
    SlateCover(
        page.story.cover(RecapChapter.STREAK),
        "",
        page,
        40f,
        Modifier.at(sizes, 40f, 452f).settles(page, 1).sized(sizes, 164f),
        lift = true,
    )
    SlatePanel(page, PANEL_LEFT, 190f, 368f, 244f, 0) {
        YearDots(
            page,
            lit = PanelInk,
            played = PanelInk.copy(alpha = 0.34f),
            off = PanelInk.copy(alpha = 0.09f),
            round = false,
            Modifier.fillMaxSize().padding(sizes.dp(20f)),
        )
    }
    SlateNumber(
        page,
        page.number(days),
        page.daysLabel(first, last),
        220f,
        412f,
        160f,
        168f,
        max = 76f,
    )
    page.sessionText()?.let {
        SlatePanel(page, 100f, 564f, 268f, 106f, 3) {
            Column(Modifier.padding(horizontal = sizes.dp(16f), vertical = sizes.dp(11f))) {
                FactText(stringResource(Res.string.metroloop_recap_session), sizes, 13f, PanelSoft)
                FactText(
                    it,
                    sizes,
                    18f,
                    PanelInk,
                    Modifier.padding(top = sizes.dp(3f)),
                    weight = FontWeight.Bold,
                    lines = 2,
                    spacing = -0.045f,
                )
            }
        }
    }
}

private const val MONTHS_TOP = 190f
private const val MONTHS_HEIGHT = 612f
private const val MONTH_LEAD = 128f

/** Every month's song on one sheet; the fullest month is a dark panel over it. */
@Composable
private fun SlateMonths(page: RecapPageContext) {
    val sizes = page.sizes
    val months = page.story.months
    val fullest = page.story.fullestMonth ?: return
    SlateTitle(stringResource(Res.string.metroloop_recap_months), page, max = 46f)
    val row = ((MONTHS_HEIGHT - MONTH_LEAD) / (months.size - 1).coerceAtLeast(1)).coerceAtMost(60f)
    SlatePanel(page, PANEL_LEFT, MONTHS_TOP, 352f, (months.size - 1) * row + MONTH_LEAD, 0) {
        Column {
            for (month in months) {
                if (month === fullest) {
                    Spacer(Modifier.height(sizes.dp(MONTH_LEAD)))
                    continue
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(sizes.dp(row))
                        .drawBehind {
                            if (month !== months.last()) {
                                val line = 1.dp.toPx()
                                drawRect(PanelInk.copy(alpha = 0.12f), Offset(0f, size.height - line), Size(size.width, line))
                            }
                        }.padding(horizontal = sizes.dp(16f)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FactText(page.shortMonth(month.month), sizes, 14f, PanelSoft, Modifier.width(sizes.dp(46f)))
                    FactText(month.song.title, sizes, 16.5f, PanelInk, Modifier.weight(1f), FontWeight.Bold, spacing = -0.035f)
                    SlateCover(
                        month.song.thumbnailUrl,
                        month.song.title,
                        page,
                        14f,
                        Modifier.padding(start = sizes.dp(12f)).sized(sizes, 30f),
                    )
                }
            }
        }
    }
    val leadTop = MONTHS_TOP + months.indexOf(fullest) * row + 2f
    SlatePanel(page, 24f, leadTop, 356f, 124f, 2, dark = true) {
        SlateCover(fullest.song.thumbnailUrl, "", page, 40f, Modifier.align(Alignment.TopEnd).sized(sizes, 124f))
        Column(
            Modifier.fillMaxHeight().padding(start = sizes.dp(16f)).width(sizes.dp(206f)),
            verticalArrangement = Arrangement.Center,
        ) {
            FactText(fullestText(fullest), sizes, 13f, DarkSoft)
            FittedText(
                fullest.song.title,
                sizes,
                28f,
                18f,
                206f,
                2,
                DarkInk,
                Modifier.padding(vertical = sizes.dp(5f)),
                FontWeight.Bold,
                -0.045f,
                1f,
            )
            FactText(page.thatMonthText(fullest), sizes, 13f, DarkSoft)
        }
    }
}

@Composable
private fun SlateFinds(page: RecapPageContext) {
    val sizes = page.sizes
    val story = page.story
    val lead = story.finds.first()
    SlateTitle(stringResource(Res.string.metroloop_recap_finds), page)
    SlatePanel(page, PANEL_LEFT, 190f, 290f, 280f, 0) {
        SlateCover(
            story.artistCover(lead.artist),
            lead.artist.name,
            page,
            80f,
            Modifier.align(Alignment.BottomEnd).sized(sizes, 190f, 142f),
        )
        Column(Modifier.padding(start = sizes.dp(20f), top = sizes.dp(20f))) {
            FactText(page.sinceText(lead), sizes, 13f, PanelSoft, Modifier.width(sizes.dp(206f)))
            FittedText(
                lead.artist.name,
                sizes,
                42f,
                22f,
                206f,
                2,
                PanelInk,
                Modifier.padding(top = sizes.dp(8f)),
                FontWeight.Bold,
                -0.055f,
                0.98f,
            )
        }
    }
    SlateNumber(
        page,
        page.number(story.finds.size),
        pluralStringResource(Res.plurals.metroloop_recap_new_artists_label, story.finds.size),
        244f,
        222f,
        136f,
        150f,
        max = 58f,
    )
    SlateRows(
        story.finds
            .drop(1)
            .take(FIND_ROWS)
            .map { SlateRow(story.artistCover(it.artist), it.artist.name, page.sinceText(it)) },
        page,
        top = 504f,
    )
}

@Composable
private fun SlatePodcasts(page: RecapPageContext) {
    val sizes = page.sizes
    val podcasts = page.story.podcasts ?: return
    val lead = podcasts.shows.first()
    SlateTitle(stringResource(Res.string.metroloop_recap_podcasts), page)
    SlateLead(lead.name, page.episodesText(lead), lead.thumbnailUrl, page, height = 262f, coverHeight = 134f)
    val amount = recapAmount(lead.timeMs, 0)
    SlateNumber(
        page,
        page.number(amount.value),
        pluralStringResource(
            if (amount.unit == RecapUnit.HOURS) {
                Res.plurals.metroloop_recap_listening_hours_label
            } else {
                Res.plurals.metroloop_recap_listening_minutes_label
            },
            amount.value.toInt(),
        ),
        270f,
        218f,
        110f,
        126f,
        max = 44f,
    )
    val rows = podcasts.shows.drop(1).take(SHOW_ROWS)
    SlateRows(rows.map { SlateRow(it.thumbnailUrl, it.name, page.showText(it)) }, page, top = 484f)
    val episode = podcasts.episode
    // With fewer shows the episode moves up.
    SlatePanel(page, 72f, 646f - (SHOW_ROWS - rows.size) * ROW_HEIGHT, 308f, 128f, 3, dark = true) {
        SlateCover(episode.thumbnailUrl, "", page, 40f, Modifier.align(Alignment.BottomEnd).sized(sizes, 92f))
        Column(Modifier.fillMaxHeight().padding(start = sizes.dp(16f)), verticalArrangement = Arrangement.Center) {
            FactText(stringResource(Res.string.metroloop_recap_longest_episode), sizes, 13f, DarkSoft, Modifier.width(sizes.dp(276f)))
            FittedText(
                episode.title,
                sizes,
                26f,
                17f,
                192f,
                2,
                DarkInk,
                Modifier.padding(vertical = sizes.dp(5f)),
                FontWeight.Bold,
                -0.045f,
                1.02f,
            )
            FactText(page.rankText(episode.playTimeMs, episode.playCount), sizes, 13f, DarkSoft, Modifier.width(sizes.dp(192f)))
        }
    }
}

@Composable
private fun SlatePersonality(page: RecapPageContext) {
    val sizes = page.sizes
    val personality = page.story.personality ?: return
    // Larger text takes its room from the cover, and makes the dark panel taller.
    val more = sizes.growth - 1f
    SlateTitle(stringResource(Res.string.metroloop_recap_personality_short), page, max = 44f)
    SlatePanel(page, PANEL_LEFT, 190f, 330f, 376f, 0) {
        SlateCover(
            page.story.cover(RecapChapter.PERSONALITY),
            "",
            page,
            40f,
            Modifier.align(Alignment.BottomEnd).sized(sizes, 226f, 140f - 100f * more),
        )
        Column(Modifier.padding(start = sizes.dp(20f), top = sizes.dp(20f))) {
            FittedText(
                stringResource(personality.first.type.name),
                sizes,
                84f,
                36f,
                294f,
                2,
                PanelInk,
                weight = FontWeight.Bold,
                spacing = -0.06f,
                lineHeight = 0.88f,
            )
            FactText(
                page.lineText(personality.first),
                sizes,
                16f,
                PanelInk,
                Modifier.padding(top = sizes.dp(14f)).width(sizes.dp(250f)),
                lines = 3,
            )
        }
    }
    personality.second?.let { second ->
        SlatePanel(page, 128f, 540f, 252f, 146f + 170f * more, 2, dark = true) {
            Column(Modifier.padding(horizontal = sizes.dp(18f), vertical = sizes.dp(16f))) {
                FactText(stringResource(Res.string.metroloop_recap_personality_second), sizes, 14f, DarkSoft)
                FittedText(
                    stringResource(second.type.name),
                    sizes,
                    38f,
                    20f,
                    216f,
                    1,
                    DarkInk,
                    Modifier.padding(top = sizes.dp(6f), bottom = sizes.dp(10f)),
                    FontWeight.Bold,
                    -0.045f,
                    1f,
                )
                FactText(page.lineText(second), sizes, 14f, DarkSoft, lines = 3)
            }
        }
    }
}

/** Where each picture of the crowd hangs: left, top, size. The first ones are the most played. */
private val CROWD =
    listOf(
        Triple(24f, 470f, 150f),
        Triple(240f, 196f, 136f),
        Triple(12f, 196f, 214f),
        Triple(188f, 350f, 180f),
        Triple(250f, 556f, 126f),
        Triple(150f, 604f, 116f),
        Triple(36f, 640f, 96f),
    )

/** The artist with the most plays gets the largest picture, though the pictures are hung in the order above. */
private val CROWD_RANK = listOf(3, 4, 0, 1, 2, 5, 6)

@Composable
private fun SlateCrowd(page: RecapPageContext) {
    val story = page.story
    SlateTitle(page.counted(Res.plurals.metroloop_recap_artists, story.artists.size.toLong()), page)
    CROWD.forEachIndexed { index, (x, y, size) ->
        val artist = story.artists.getOrNull(CROWD_RANK[index]) ?: return@forEachIndexed
        SlateCover(
            story.artistCover(artist),
            artist.name,
            page,
            size * 0.42f,
            Modifier.at(page.sizes, x, y).settles(page, CROWD_RANK[index]).sized(page.sizes, size),
            lift = true,
        )
    }
}

@Composable
private fun SlateDay(page: RecapPageContext) {
    val sizes = page.sizes
    val (day, plays) = page.story.biggestDay ?: return
    SlateTitle(stringResource(Res.string.metroloop_recap_biggest_day), page)
    SlatePanel(page, PANEL_LEFT, 190f, 300f, 372f, 0) {
        Column(Modifier.padding(start = sizes.dp(20f), top = sizes.dp(18f))) {
            FactText(weekdayName(day.dayOfWeek), sizes, 20f, PanelInk, weight = FontWeight.Bold)
            FittedText(
                page.number(day.day),
                sizes,
                190f,
                90f,
                260f,
                1,
                PanelInk,
                weight = FontWeight.Bold,
                spacing = -0.07f,
                lineHeight = 1f,
            )
            FittedText(monthName(day.month), sizes, 42f, 24f, 250f, 1, PanelInk, weight = FontWeight.Bold, spacing = -0.055f)
        }
    }
    SlateCover(
        page.story.cover(RecapChapter.DAY),
        "",
        page,
        40f,
        Modifier.at(sizes, 40f, 528f).settles(page, 3).sized(sizes, 172f),
        lift = true,
    )
    SlateNumber(
        page,
        page.number(plays),
        pluralStringResource(Res.plurals.metroloop_recap_plays_label, plays),
        240f,
        426f,
        140f,
        140f,
        max = 56f,
    )
}

@Composable
private fun SlateAge(page: RecapPageContext) {
    val sizes = page.sizes
    val age = page.story.age ?: return
    SlateTitle(stringResource(Res.string.metroloop_recap_age), page)
    SlatePanel(page, PANEL_LEFT, 190f, 320f, 372f, 0) {
        SlateCover(
            page.story.cover(RecapChapter.LISTENING_AGE),
            "",
            page,
            40f,
            Modifier.align(Alignment.BottomEnd).sized(sizes, 200f, 150f),
        )
        Column(Modifier.padding(start = sizes.dp(20f), top = sizes.dp(12f))) {
            FittedText(
                page.number(age.age),
                sizes,
                180f,
                90f,
                280f,
                1,
                PanelInk,
                weight = FontWeight.Bold,
                spacing = -0.07f,
                lineHeight = 0.98f,
            )
        }
    }
    SlatePanel(page, 172f, 516f, 208f, 178f, 2, dark = true) {
        Column(Modifier.padding(horizontal = sizes.dp(16f), vertical = sizes.dp(15f))) {
            FactText(
                stringResource(Res.string.metroloop_recap_age_decade, age.decade.toString()),
                sizes,
                20f,
                DarkInk,
                weight = FontWeight.Bold,
                spacing = -0.045f,
                lines = 2,
            )
            FactText(
                stringResource(Res.string.metroloop_recap_age_average, age.averageYear.toString()),
                sizes,
                13f,
                DarkSoft,
                Modifier.padding(top = sizes.dp(6f)),
                lines = 3,
            )
        }
    }
}

/** A small panel on the last page: what it is, its name, its cover in the corner. */
@Composable
private fun SlateTop(
    label: String,
    name: String,
    url: String?,
    page: RecapPageContext,
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    max: Float,
    cover: Float,
    textWidth: Float,
    lines: Int,
    order: Int,
) {
    val sizes = page.sizes
    SlatePanel(page, x, y, width, height, order) {
        SlateCover(url, name, page, cover * 0.4f, Modifier.align(Alignment.BottomEnd).sized(sizes, cover))
        Column(Modifier.padding(start = sizes.dp(14f), top = sizes.dp(13f))) {
            FactText(label, sizes, 13f, PanelSoft)
            FittedText(
                name,
                sizes,
                max,
                16f,
                textWidth,
                lines,
                PanelInk,
                Modifier.padding(top = sizes.dp(4f)),
                FontWeight.Bold,
                -0.05f,
                1f,
            )
        }
    }
}

@Composable
private fun SlateSummary(page: RecapPageContext) {
    val sizes = page.sizes
    val story = page.story
    SlateTitle(stringResource(Res.string.metroloop_recap_year, story.year.toString()), page)
    story.artists.firstOrNull()?.let { artist ->
        SlatePanel(page, PANEL_LEFT, 192f, 264f, 312f, 0) {
            SlateCover(
                story.artistCover(artist),
                artist.name,
                page,
                80f,
                Modifier.align(Alignment.BottomEnd).sized(sizes, 184f, 164f),
            )
            Column(Modifier.padding(start = sizes.dp(18f), top = sizes.dp(18f))) {
                FactText(
                    stringResource(Res.string.metroloop_recap_top_artist_time, page.amountText(artist.playTimeMs, artist.playCount)),
                    sizes,
                    13f,
                    PanelSoft,
                    Modifier.width(sizes.dp(212f)),
                )
                FittedText(
                    artist.name,
                    sizes,
                    42f,
                    22f,
                    212f,
                    2,
                    PanelInk,
                    Modifier.padding(top = sizes.dp(8f)),
                    FontWeight.Bold,
                    -0.055f,
                    0.98f,
                )
            }
        }
    }
    SlateNumber(
        page,
        page.number(story.amount.value),
        if (story.amount.unit == RecapUnit.PLAYS) amountLabel(story.amount) else page.totalsLabel(),
        250f,
        214f,
        130f,
        150f,
    )
    story.albums.firstOrNull()?.let {
        SlateTop(
            stringResource(Res.string.metroloop_recap_top_album),
            it.name,
            it.thumbnailUrl,
            page,
            188f,
            400f,
            192f,
            140f,
            max = 24f,
            cover = 68f,
            textWidth = 162f,
            lines = if (it.name.length > 14) 2 else 1,
            order = 3,
        )
    }
    story.songs.firstOrNull()?.let {
        SlateTop(
            stringResource(Res.string.metroloop_recap_top_song),
            it.title,
            it.thumbnailUrl,
            page,
            PANEL_LEFT,
            530f,
            250f,
            124f,
            max = 26f,
            cover = 76f,
            textWidth = 152f,
            lines = 2,
            order = 4,
        )
    }
    if (page.asPicture) return
    val save = page.save
    Row(Modifier.at(sizes, PANEL_LEFT, 700f), horizontalArrangement = Arrangement.spacedBy(sizes.dp(12f))) {
        if (save != null) {
            SlateButton(
                page.saveLabel(),
                if (page.saveState == RecapSave.SAVED) MetrolistIcons.Filled.Check else MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                page,
                232f,
                dark = true,
                enabled = page.saveState != RecapSave.SAVING,
                onClick = save,
            )
        }
        SlateButton(stringResource(Res.string.share), RecapShareIcon, page, 124f, dark = false, onClick = page.share)
    }
}

@Composable
private fun SlateButton(
    text: String,
    icon: ImageVector,
    page: RecapPageContext,
    width: Float,
    dark: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val sizes = page.sizes
    val ink = if (dark) DarkInk else PanelInk
    Row(
        Modifier.sized(sizes, width, 60f).homeBPanel(page.look, dark = dark).recapButton(null, enabled, SquareShape, onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(sizes.dp(21f)), tint = ink)
        Spacer(Modifier.width(sizes.dp(8f)))
        FactText(text, sizes, 16f, ink, weight = FontWeight.Bold)
    }
}
