/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: the recap's pages in Mural: very large titles, one picture that leads, bands in the colors of the covers.
 */

package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_recap_age
import com.metrolist.shared.generated.resources.metroloop_recap_age_average
import com.metrolist.shared.generated.resources.metroloop_recap_age_decade
import com.metrolist.shared.generated.resources.metroloop_recap_artists
import com.metrolist.shared.generated.resources.metroloop_recap_biggest_day
import com.metrolist.shared.generated.resources.metroloop_recap_hour
import com.metrolist.shared.generated.resources.metroloop_recap_hour_most
import com.metrolist.shared.generated.resources.metroloop_recap_minutes_a_day
import com.metrolist.shared.generated.resources.metroloop_recap_play_song
import com.metrolist.shared.generated.resources.metroloop_recap_plays
import com.metrolist.shared.generated.resources.metroloop_recap_plays_then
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
import com.metrolist.shared.generated.resources.metroloop_recap_year_two_lines
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.a.MixCoverShape
import com.metrolist.shared.ui.metroloop.home.a.MixShapeKind
import com.metrolist.shared.ui.metroloop.home.a.podcastAWash
import com.metrolist.shared.ui.metroloop.home.b.rememberCoverColour
import com.metrolist.shared.ui.metroloop.home.mixSrgb
import com.metrolist.shared.ui.metroloop.home.monthName
import com.metrolist.shared.ui.metroloop.home.weekdayName
import com.metrolist.shared.ui.metroloop.movesWhileWaiting
import com.metrolist.shared.ui.wrapped.WrappedChapter
import org.jetbrains.compose.resources.stringResource

private const val SIDE = 20f
private const val TITLE_TOP = 118f
private const val CARD_INSET = 12f
private const val CARD_WIDTH = 368f
private const val TITLE_WIDTH = 352f
private const val BANDS_TOP = 492f
private const val BAND_HEIGHT = 80f

/** More than any phone has under the last row; the screen cuts it off. */
private val BELOW_LAST = 1000.dp
private val BESIDE = 100.dp

private val CardShape = RoundedCornerShape(32.dp)
private val MediumShape = RoundedCornerShape(20.dp)
private val SmallShape = RoundedCornerShape(15.dp)
private val PillShape = RoundedCornerShape(50)
private val Petals = MixCoverShape(MixShapeKind.FLOWER)

/** A quiet fill on the page: the approved gray button in light, a lighter gray in dark, a mix on a color of one's own. */
private fun HomeLook.quietFill(): Color = mixSrgb(ink, background, if (isDark) 0.16f else 0.09f)

@Composable
internal fun MuralRecapPage(
    chapter: WrappedChapter,
    page: RecapPageContext,
) {
    when (chapter) {
        WrappedChapter.COVER -> MuralOpening(page)
        WrappedChapter.TIME -> MuralTime(page)
        WrappedChapter.HOURS -> MuralHours(page)
        WrappedChapter.TRACKS -> MuralSongs(page)
        WrappedChapter.STREAK -> MuralStreak(page)
        WrappedChapter.ARTISTS -> MuralArtists(page)
        WrappedChapter.MIX -> MuralCrowd(page)
        WrappedChapter.DAY -> MuralDay(page)
        WrappedChapter.ALBUMS -> MuralAlbums(page)
        WrappedChapter.LISTENING_AGE -> MuralAge(page)
        WrappedChapter.SUMMARY -> MuralSummary(page)
    }
}

@Composable
private fun MuralTitle(
    text: String,
    page: RecapPageContext,
) {
    FittedText(
        text,
        page.sizes,
        max = 66f,
        min = 34f,
        width = TITLE_WIDTH,
        lines = 1,
        color = page.look.ink,
        modifier = Modifier.at(page.sizes, SIDE, TITLE_TOP),
        heading = true,
    )
}

@Composable
private fun MuralCover(
    url: String?,
    name: String,
    page: RecapPageContext,
    shape: Shape,
    letter: Float,
    modifier: Modifier,
    lift: Dp = 0.dp,
) {
    // A picture that only decorates the page is left out when there is none.
    if (url == null && name.isEmpty()) return
    val fill = page.look.quietFill()
    RecapCover(url, name, page.sizes, shape, fill, page.look.ink, letter, modifier, lift)
}

/** The black pill, or the gray one when [quiet]. */
@Composable
private fun MuralPill(
    text: String,
    icon: ImageVector,
    page: RecapPageContext,
    modifier: Modifier,
    enabled: Boolean = true,
    quiet: Boolean = false,
    onClick: () -> Unit,
) {
    val look = page.look
    val ink = if (quiet) look.ink else look.background
    Row(
        modifier.recapButton(null, enabled, PillShape, onClick).background(if (quiet) look.quietFill() else look.ink),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(page.sizes.dp(21f)), tint = ink)
        Spacer(Modifier.width(page.sizes.dp(8f)))
        FactText(text, page.sizes, 16f, ink, weight = FontWeight.Bold)
    }
}

@Composable
private fun MuralOpening(page: RecapPageContext) {
    val sizes = page.sizes
    val story = page.story
    val look = page.look
    val lead = story.songs.firstOrNull()
    val others = story.openingCovers()
    MuralCover(
        story.cover(WrappedChapter.COVER),
        lead?.title.orEmpty(),
        page,
        CardShape,
        120f,
        Modifier.at(sizes, 104f, 318f).pops(page, 0).sized(sizes, 268f),
        lift = 18.dp,
    )
    others.getOrNull(0)?.let {
        MuralCover(it, "", page, MediumShape, 40f, Modifier.at(sizes, 24f, 494f).pops(page, 2).sized(sizes, 116f), lift = 18.dp)
    }
    others.getOrNull(1)?.let {
        MuralCover(
            it,
            "",
            page,
            RoundedCornerShape(18.dp),
            32f,
            Modifier.at(sizes, 282f, 250f).pops(page, 3).sized(sizes, 84f),
            lift = 18.dp,
        )
    }
    FittedText(
        stringResource(Res.string.metroloop_recap_title_three_lines),
        sizes,
        max = 84f,
        min = 44f,
        width = TITLE_WIDTH,
        lines = 3,
        color = look.ink,
        modifier = Modifier.at(sizes, SIDE, 119f),
        lineHeight = 0.88f,
        heading = true,
    )
    FactText(
        amountOfMusic(story.amount, page.formatter),
        sizes,
        22f,
        look.ink,
        Modifier.at(sizes, SIDE, 636f).width(sizes.dp(TITLE_WIDTH)),
        FontWeight.ExtraBold,
    )
    FactText(story.datesText(), sizes, 15f, look.inkSoft, Modifier.at(sizes, SIDE, 668f).width(sizes.dp(TITLE_WIDTH)))
    if (page.music != null) {
        MuralPill(
            page.music.label(opening = true),
            if (page.music.playing) MetrolistIcons.Filled.Pause else MetrolistIcons.Filled.PlayArrow,
            page,
            Modifier.at(sizes, SIDE, 718f).movesWhileWaiting(page.music.loading, false, page.animationsOn).sized(sizes, 220f, 56f),
            enabled = page.music.ready,
            onClick = page.music::tap,
        )
    }
}

/** The picture that leads a list, with its name on the darkened lower part. */
@Composable
private fun MuralLead(
    url: String?,
    name: String,
    fact: String,
    page: RecapPageContext,
    button: Boolean,
) {
    val sizes = page.sizes
    // Without a picture the name still stands on something dark.
    RecapCover(
        url,
        "",
        sizes,
        CardShape,
        LeadFill,
        Color.White,
        1f,
        Modifier.at(sizes, CARD_INSET, 196f).pops(page, 0).sized(sizes, CARD_WIDTH, 276f),
        18.dp,
    ) {
        Box(Modifier.fillMaxSize().background(LeadShade))
        Column(Modifier.align(Alignment.BottomStart).padding(start = sizes.dp(22f), end = sizes.dp(22f), bottom = sizes.dp(22f))) {
            FittedText(name, sizes, 36f, 24f, 324f, 2, Color.White, spacing = -0.055f, lineHeight = 1f)
            FactText(fact, sizes, 15.5f, Color.White.copy(alpha = 0.88f), Modifier.padding(top = sizes.dp(6f)))
        }
        val play = page.playLead
        if (button && play != null) {
            val label = stringResource(Res.string.metroloop_recap_play_song, name)
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = sizes.dp(20f), end = sizes.dp(20f))
                    .sized(sizes, 60f)
                    .recapButton(label, true, CircleShape, play)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (page.leadPlaying) MetrolistIcons.Filled.Pause else MetrolistIcons.Filled.PlayArrow,
                    label,
                    Modifier.size(sizes.dp(32f)),
                    tint = Color.Black,
                )
            }
        }
    }
}

private val LeadFill = Color(0xFF2A2B30)
private val LeadShade =
    Brush.verticalGradient(0f to Color.Transparent, 0.34f to Color.Transparent, 0.72f to Color(0xB3000000), 1f to Color(0xF2000000))

/** One full-width band in a thin wash of its cover's color. */
@Composable
private fun MuralBand(
    rank: Int?,
    url: String?,
    name: String,
    fact: String,
    top: Float,
    height: Float,
    page: RecapPageContext,
    coverShape: Shape = SmallShape,
    factFirst: Boolean = false,
    /** The last row of a full list: its color runs on to the bottom edge of the screen. */
    toBottom: Boolean = false,
) {
    val sizes = page.sizes
    val look = page.look
    val wash = podcastAWash(rememberCoverColour(url, look.quietFill()), look)
    Row(
        Modifier
            .at(sizes, 0f, top)
            .fillMaxWidth()
            .height(sizes.dp(height))
            // One pixel more than its height, so rounding leaves no line of the page between two rows.
            .drawBehind {
                // A picture to share is wider than the page; the band runs on to its edges.
                val beside = if (page.asPicture) BESIDE.toPx() else 0f
                val height = if (toBottom) size.height + BELOW_LAST.toPx() else size.height + 1f
                drawRect(wash, Offset(-beside, 0f), Size(size.width + 2 * beside, height))
            }
            .padding(horizontal = sizes.dp(SIDE)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rank != null) {
            FactText(page.number(rank), sizes, 22f, look.ink, Modifier.width(sizes.dp(34f)), FontWeight.ExtraBold)
        }
        MuralCover(url, name, page, coverShape, 24f, Modifier.pops(page, rank ?: 2).sized(sizes, 54f))
        Column(Modifier.padding(start = sizes.dp(14f)).weight(1f)) {
            val nameText: @Composable () -> Unit = {
                FactText(
                    name,
                    sizes,
                    20f,
                    look.ink,
                    weight = FontWeight.ExtraBold,
                    spacing = -0.045f,
                )
            }
            val factText: @Composable () -> Unit = { FactText(fact, sizes, 13.5f, mixSrgb(look.ink, look.inkSoft, 0.35f)) }
            if (factFirst) {
                factText()
                nameText()
            } else {
                nameText()
                factText()
            }
        }
    }
}

@Composable
private fun MuralSongs(page: RecapPageContext) {
    val songs = page.story.songs
    val lead = songs.first()
    MuralTitle(stringResource(Res.string.metroloop_recap_top_songs), page)
    MuralLead(
        lead.thumbnailUrl,
        lead.title,
        page.byText(lead.artists, lead.playTimeMs, lead.playCount),
        page,
        button = true,
    )
    songs.drop(1).take(LIST_ROWS).forEachIndexed { index, song ->
        MuralBand(
            index + 2,
            song.thumbnailUrl,
            song.title,
            page.byText(song.artists, song.playTimeMs, song.playCount),
            BANDS_TOP + index * BAND_HEIGHT,
            BAND_HEIGHT,
            page,
            toBottom = index == LIST_ROWS - 1,
        )
    }
}

@Composable
private fun MuralAlbums(page: RecapPageContext) {
    val albums = page.story.albums
    val lead = albums.first()
    MuralTitle(stringResource(Res.string.metroloop_recap_top_albums), page)
    MuralLead(
        lead.thumbnailUrl,
        lead.name,
        page.byText(lead.artists, lead.playTimeMs, lead.playCount),
        page,
        button = false,
    )
    albums.drop(1).take(LIST_ROWS).forEachIndexed { index, album ->
        MuralBand(
            index + 2,
            album.thumbnailUrl,
            album.name,
            page.byText(album.artists, album.playTimeMs, album.playCount),
            BANDS_TOP + index * BAND_HEIGHT,
            BAND_HEIGHT,
            page,
            toBottom = index == LIST_ROWS - 1,
        )
    }
}

/** A person in petals with a white card over the lower left, as on the last page. */
@Composable
private fun MuralPerson(
    url: String?,
    name: String,
    fact: String,
    page: RecapPageContext,
    x: Float,
    y: Float,
    size: Float,
    cardTop: Float,
) {
    val sizes = page.sizes
    val look = page.look
    MuralCover(url, name, page, Petals, 120f, Modifier.at(sizes, x, y).pops(page, 0).sized(sizes, size))
    // The card stands on its lower edge, so a name on two lines grows upwards, away from the bands.
    Box(Modifier.at(sizes, SIDE, cardTop - 80f).height(sizes.dp(158f)), contentAlignment = Alignment.BottomStart) {
        Column(
            Modifier
                .pops(page, 2)
                .widthIn(min = sizes.dp(206f), max = sizes.dp(312f))
                .shadow(14.dp, RoundedCornerShape(24.dp), clip = false, ambientColor = Shade, spotColor = Shade)
                .background(look.panel, RoundedCornerShape(24.dp))
                .padding(horizontal = sizes.dp(18f), vertical = sizes.dp(15f)),
        ) {
            val ink = if (look.isDark) Color.White else look.ink
            FactText(fact, sizes, 13.5f, if (look.isDark) ink.copy(alpha = 0.78f) else look.inkSoft)
            FactText(name, sizes, 23f, ink, weight = FontWeight.ExtraBold, spacing = -0.05f, lines = 2)
        }
    }
}

@Composable
private fun MuralArtists(page: RecapPageContext) {
    val story = page.story
    val lead = story.artists.first()
    MuralTitle(stringResource(Res.string.metroloop_recap_top_artists), page)
    MuralPerson(
        story.artistCover(lead),
        lead.name,
        page.rankText(lead.playTimeMs, lead.playCount),
        page,
        x = 110f,
        y = 192f,
        size = 262f,
        cardTop = 384f,
    )
    story.artists.drop(1).take(LIST_ROWS).forEachIndexed { index, artist ->
        MuralBand(
            index + 2,
            story.artistCover(artist),
            artist.name,
            page.rankText(artist.playTimeMs, artist.playCount),
            BANDS_TOP + index * BAND_HEIGHT,
            BAND_HEIGHT,
            page,
            toBottom = index == LIST_ROWS - 1,
            coverShape = CircleShape,
        )
    }
}

/** Where each picture of the crowd stands: left, top, size. The first ones are the most played. */
private val CROWD =
    listOf(
        Triple(150f, 214f, 222f),
        Triple(16f, 372f, 158f),
        Triple(196f, 452f, 146f),
        Triple(24f, 222f, 112f),
        Triple(62f, 548f, 124f),
        Triple(296f, 590f, 84f),
        Triple(204f, 616f, 78f),
        Triple(14f, 688f, 72f),
        Triple(104f, 690f, 80f),
        Triple(306f, 694f, 66f),
    )
private val CROWD_SHAPES =
    listOf(MixShapeKind.FLOWER, MixShapeKind.CIRCLE, MixShapeKind.COOKIE, MixShapeKind.CAP, MixShapeKind.FLOWER, MixShapeKind.CIRCLE)

@Composable
private fun MuralCrowd(page: RecapPageContext) {
    val story = page.story
    MuralTitle(page.counted(Res.plurals.metroloop_recap_artists, story.artists.size.toLong()), page)
    story.artists.take(CROWD.size).forEachIndexed { index, artist ->
        val (x, y, size) = CROWD[index]
        MuralCover(
            story.artistCover(artist),
            artist.name,
            page,
            MixCoverShape(CROWD_SHAPES[index % CROWD_SHAPES.size]),
            size * 0.42f,
            Modifier.at(page.sizes, x, y).pops(page, index % 6).sized(page.sizes, size),
        )
    }
}

/** A number as large as the page allows, with what it counts under it. */
@Composable
private fun MuralNumber(
    number: String,
    label: String,
    page: RecapPageContext,
    top: Float,
    max: Float,
) {
    val sizes = page.sizes
    Column(Modifier.at(sizes, SIDE, top)) {
        FittedText(number, sizes, max, 60f, TITLE_WIDTH, 1, page.look.ink, spacing = -0.075f, lineHeight = 0.86f)
        FactText(label, sizes, 22f, page.look.ink, Modifier.width(sizes.dp(TITLE_WIDTH)), FontWeight.ExtraBold, lines = 2)
    }
}

/** Two lines at the foot of a page. */
@Composable
private fun MuralFacts(
    first: String,
    second: String?,
    page: RecapPageContext,
    top: Float,
) {
    val sizes = page.sizes
    Column(Modifier.at(sizes, SIDE, top).width(sizes.dp(TITLE_WIDTH))) {
        FactText(first, sizes, 18f, page.look.ink, weight = FontWeight.ExtraBold, lines = 2)
        if (second != null) FactText(second, sizes, 15f, page.look.inkSoft, Modifier.padding(top = sizes.dp(3f)), lines = 2)
    }
}

@Composable
private fun MuralTime(page: RecapPageContext) {
    val story = page.story
    val sizes = page.sizes
    MuralTitle(stringResource(Res.string.metroloop_recap_time), page)
    MuralCover(
        story.cover(WrappedChapter.TIME),
        "",
        page,
        CardShape,
        40f,
        Modifier.at(sizes, 112f, 392f).pops(page, 0).sized(sizes, 260f),
        lift = 18.dp,
    )
    MuralNumber(page.number(story.amount.value), amountLabel(story.amount), page, top = 202f, max = 176f)
    val counts = page.counts().joinToString(", ")
    val aDay = story.minutesADay.takeIf { it > 0 }?.let { page.counted(Res.plurals.metroloop_recap_minutes_a_day, it) }
    MuralFacts(
        aDay ?: counts,
        counts.takeIf { aDay != null },
        page,
        top = 670f,
    )
    page.timeNote()?.let {
        FactText(it, sizes, 13f, page.look.inkSoft, Modifier.at(sizes, SIDE, 738f).width(sizes.dp(TITLE_WIDTH)), lines = 2)
    }
}

/** A white card that holds a chart. */
@Composable
private fun MuralChartCard(
    page: RecapPageContext,
    top: Float,
    height: Float,
    content: @Composable () -> Unit,
) {
    val sizes = page.sizes
    Box(
        Modifier
            .at(sizes, CARD_INSET, top)
            .pops(page, 0)
            .sized(sizes, CARD_WIDTH, height)
            .shadow(14.dp, CardShape, clip = false, ambientColor = Shade, spotColor = Shade)
            .background(page.look.panel, CardShape)
            .padding(sizes.dp(22f)),
    ) { content() }
}

/** The color the chart's strongest marks take: the page's cover, moved until it stands off the card. */
@Composable
private fun RecapPageContext.markColor(chapter: WrappedChapter): Color =
    recapMark(rememberCoverColour(story.cover(chapter), look.ink), look.panel, if (look.isDark) Color.White else Color.Black)

@Composable
private fun MuralHours(page: RecapPageContext) {
    val sizes = page.sizes
    val look = page.look
    val hours = page.story.hours
    val peak = hours.indexOf(hours.max())
    val cardInk = if (look.isDark) Color.White else look.ink
    MuralTitle(stringResource(Res.string.metroloop_recap_hour), page)
    FactText(
        stringResource(Res.string.metroloop_recap_hour_most),
        sizes,
        18f,
        look.ink,
        Modifier.at(sizes, SIDE, 200f).width(sizes.dp(TITLE_WIDTH)),
        FontWeight.ExtraBold,
    )
    FittedText(
        page.formatter.hour(peak),
        sizes,
        132f,
        56f,
        TITLE_WIDTH,
        1,
        look.ink,
        Modifier.at(sizes, SIDE, 232f),
        spacing = -0.055f,
    )
    MuralChartCard(page, top = 372f, height = 290f) {
        Column {
            HourBars(
                page,
                page.markColor(WrappedChapter.HOURS),
                mixSrgb(cardInk, look.panel, 0.2f),
                round = true,
                Modifier.fillMaxWidth().weight(1f),
            )
            HourLabels(page, if (look.isDark) cardInk.copy(alpha = 0.78f) else look.inkSoft)
        }
    }
    MuralFacts(page.counted(Res.plurals.metroloop_recap_plays_then, hours[peak].toLong()), null, page, top = 690f)
}

@Composable
private fun MuralStreak(page: RecapPageContext) {
    val look = page.look
    val story = page.story
    val (first, last) = story.streak ?: return
    val cardInk = if (look.isDark) Color.White else look.ink
    MuralTitle(stringResource(Res.string.metroloop_recap_streak), page)
    MuralNumber(page.number(streakDays(first, last)), page.daysLabel(first, last), page, top = 200f, max = 150f)
    MuralChartCard(page, top = 392f, height = 236f) {
        YearDots(
            page,
            lit = page.markColor(WrappedChapter.STREAK),
            played = mixSrgb(cardInk, look.panel, 0.34f),
            off = mixSrgb(cardInk, look.panel, 0.1f),
            round = true,
            Modifier.fillMaxSize(),
        )
    }
    page.sessionText()?.let { MuralFacts(stringResource(Res.string.metroloop_recap_session), it, page, top = 662f) }
}

@Composable
private fun MuralDay(page: RecapPageContext) {
    val sizes = page.sizes
    val look = page.look
    val (day, plays) = page.story.biggestDay ?: return
    val fill = recapDeep(rememberCoverColour(page.story.cover(WrappedChapter.DAY), LeadFill))
    MuralTitle(stringResource(Res.string.metroloop_recap_biggest_day), page)
    Column(
        Modifier
            .at(sizes, CARD_INSET, 200f)
            .pops(page, 0)
            .sized(sizes, CARD_WIDTH, 320f)
            .shadow(18.dp, CardShape, clip = false, ambientColor = Shade, spotColor = Shade)
            .background(fill, CardShape)
            .padding(horizontal = sizes.dp(24f), vertical = sizes.dp(22f)),
    ) {
        FactText(weekdayName(day.dayOfWeek), sizes, 20f, Color.White, weight = FontWeight.ExtraBold)
        FittedText(page.number(day.day), sizes, 200f, 100f, 320f, 1, Color.White, spacing = -0.075f, lineHeight = 0.96f)
        FittedText(monthName(day.month), sizes, 40f, 24f, 200f, 1, Color.White, spacing = -0.055f)
    }
    MuralCover(
        page.story.cover(WrappedChapter.DAY),
        "",
        page,
        CardShape,
        40f,
        Modifier.at(sizes, 212f, 432f).pops(page, 2).sized(sizes, 156f),
        lift = 18.dp,
    )
    FittedText(
        page.counted(Res.plurals.metroloop_recap_plays, plays.toLong()),
        sizes,
        60f,
        34f,
        TITLE_WIDTH,
        1,
        look.ink,
        Modifier.at(sizes, SIDE, 622f),
    )
}

@Composable
private fun MuralAge(page: RecapPageContext) {
    val sizes = page.sizes
    val age = page.story.age ?: return
    MuralTitle(stringResource(Res.string.metroloop_recap_age), page)
    MuralCover(
        page.story.cover(WrappedChapter.LISTENING_AGE),
        "",
        page,
        Petals,
        40f,
        Modifier.at(sizes, 96f, 356f).pops(page, 0).sized(sizes, 280f),
    )
    FittedText(
        page.number(age.age),
        sizes,
        240f,
        120f,
        TITLE_WIDTH,
        1,
        page.look.ink,
        Modifier.at(sizes, SIDE, 196f),
        spacing = -0.075f,
        lineHeight = 0.86f,
    )
    MuralFacts(
        stringResource(Res.string.metroloop_recap_age_decade, age.decade.toString()),
        stringResource(Res.string.metroloop_recap_age_average, age.averageYear.toString()),
        page,
        top = 670f,
    )
}

@Composable
private fun MuralSummary(page: RecapPageContext) {
    val sizes = page.sizes
    val story = page.story
    val artist = story.artists.firstOrNull()
    if (artist != null) {
        MuralPerson(
            story.artistCover(artist),
            artist.name,
            stringResource(Res.string.metroloop_recap_top_artist_time, page.amountText(artist.playTimeMs, artist.playCount)),
            page,
            x = 100f,
            y = 232f,
            size = 272f,
            cardTop = 430f,
        )
    }
    FittedText(
        stringResource(Res.string.metroloop_recap_year_two_lines, story.year.toString()),
        sizes,
        72f,
        40f,
        TITLE_WIDTH,
        2,
        page.look.ink,
        Modifier.at(sizes, SIDE, 120f),
        lineHeight = 0.88f,
        heading = true,
    )
    var top = 536f
    story.songs.firstOrNull()?.let {
        MuralBand(null, it.thumbnailUrl, it.title, stringResource(Res.string.metroloop_recap_top_song), top, 72f, page, factFirst = true)
        top += 72f
    }
    story.albums.firstOrNull()?.let {
        MuralBand(null, it.thumbnailUrl, it.name, stringResource(Res.string.metroloop_recap_top_album), top, 72f, page, factFirst = true)
    }
    FactText(
        page.totalsLine(),
        sizes,
        15.5f,
        page.look.ink,
        Modifier.at(sizes, SIDE, 690f).width(sizes.dp(TITLE_WIDTH)),
        FontWeight.Bold,
    )
    val save = page.save
    Row(Modifier.at(sizes, SIDE, 728f), horizontalArrangement = Arrangement.spacedBy(sizes.dp(10f))) {
        if (save != null) {
            MuralPill(
                page.saveLabel(),
                if (page.saveState == RecapSave.SAVED) MetrolistIcons.Filled.Check else MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                page,
                Modifier.sized(sizes, 222f, 56f),
                enabled = page.saveState != RecapSave.SAVING,
                onClick = save,
            )
        }
        MuralPill(
            stringResource(Res.string.share),
            RecapShareIcon,
            page,
            Modifier.sized(sizes, 120f, 56f),
            quiet = true,
            onClick = page.share,
        )
    }
}
