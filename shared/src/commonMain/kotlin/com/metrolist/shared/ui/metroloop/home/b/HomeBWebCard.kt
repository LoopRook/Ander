/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T89: what Slate's web draws under and on its scene for sound: the song card, the trail and the red line round the big
 * panel. Drawing only. The numbers are the pure ones in WebLayout.kt; what is shown comes in as plain data, so the same
 * code draws invented data in tests and the real session's state in the app.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homea_web_full_song_on_desc
import com.metrolist.shared.generated.resources.metroloop_homea_web_full_song_paused_desc
import com.metrolist.shared.generated.resources.metroloop_homea_web_no_sample
import com.metrolist.shared.generated.resources.metroloop_homeb_web_card_like
import com.metrolist.shared.generated.resources.metroloop_homeb_web_card_unlike
import com.metrolist.shared.generated.resources.metroloop_homeb_web_full_song
import com.metrolist.shared.generated.resources.metroloop_homeb_web_full_song_play
import com.metrolist.shared.generated.resources.metroloop_homeb_web_open_artist
import com.metrolist.shared.generated.resources.metroloop_homeb_web_trail_back
import com.metrolist.shared.generated.resources.metroloop_homeb_web_trail_back_liked
import com.metrolist.shared.generated.resources.metroloop_homeb_web_trail_empty
import com.metrolist.shared.generated.resources.metroloop_homeb_web_trail_now
import com.metrolist.shared.generated.resources.metroloop_homeb_web_trail_since
import com.metrolist.shared.generated.resources.metroloop_homeb_web_whole_song
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.sound.ClipPhase
import com.metrolist.shared.ui.metroloop.home.sound.TrailArtist
import com.metrolist.shared.ui.metroloop.home.sound.WebTrail
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The song the card shows under the big panel's artist. */
data class WebCardUi(
    val title: String,
    val artistId: String?,
    val artistName: String,
    val liked: Boolean,
    /** The artist has no song to play: the card says so and has no heart and no Full song (the same state as Mural). */
    val noSample: Boolean = false,
    /** The Full song is paused: the words and the label say paused. */
    val fullSongPaused: Boolean = false,
)

/**
 * What the web draws of the sound, nothing more: the phase, whether a Full song is paused, whether clips are allowed
 * at all (the middle does nothing when they are not), the card (null while no song is known) and the trail.
 */
data class HomeBWebUi(
    val phase: ClipPhase = ClipPhase.IDLE,
    val fullSongPaused: Boolean = false,
    val clipsAllowed: Boolean = true,
    val card: WebCardUi? = null,
    val trail: WebTrail = WebTrail(),
) {
    val fullSong: Boolean get() = phase == ClipPhase.FULL_SONG
}

/** What a tap on the card, the middle or the trail asks for. The page gives them real work; tests give them nothing. */
class HomeBWebTaps(
    val onMiddle: () -> Unit = {},
    val onArtist: (String) -> Unit = {},
    val onLike: () -> Unit = {},
    val onFullSong: () -> Unit = {},
    val onTrail: (TrailArtist) -> Unit = {},
)

private val CardShape = RoundedCornerShape(2.dp)
private val TileShape = RoundedCornerShape(2.dp)

/** A measured width is made 2 % wider, so a line that only just fits is wrapped rather than cut. */
internal const val WORD_MEASURE_SLACK = 1.02f

/** The width of a text in design units, set by the drawing's own font; for [fitWholeWords]. */
@Composable
internal fun rememberWordMeasure(
    style: TextStyle,
    pxPerDesign: Float,
): TextWidth {
    val measurer = rememberTextMeasurer()
    return remember(measurer, style, pxPerDesign) {
        { line -> measurer.measure(line, style, softWrap = false).size.width / pxPerDesign * WORD_MEASURE_SLACK }
    }
}

/** A text style and the width of its words, both made smaller by the same share. */
private class ShrunkText(
    val style: TextStyle,
    val measure: TextWidth,
)

/**
 * [style] made smaller (down to [minShare]) so the longest word of [text] fits [width] units, with [measure] following. A
 * word is made smaller before it is ever cut (M4); a text of several words still wraps or shortens between words.
 */
private fun shrunk(
    style: TextStyle,
    text: String,
    width: Float,
    minShare: Float,
    measure: TextWidth,
): ShrunkText {
    val share = wordFitShare(text, width, minShare) { measure(it) }
    if (share >= 1f) return ShrunkText(style, measure)
    val line = if (style.lineHeight.isSpecified) style.lineHeight * share else style.lineHeight
    return ShrunkText(style.copy(fontSize = style.fontSize * share, lineHeight = line)) { measure(it) * share }
}

/** A tap without Material's ripple, as the other Slate parts do it. */
@Composable
private fun Modifier.webTap(onClick: () -> Unit): Modifier =
    clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick)

/** A dp size that is at least [WEB_MIN_TARGET_DP]. */
private fun targetDp(
    units: Float,
    metrics: HomeBMetrics,
): Dp = webTargetDp(units, metrics.scale).dp

/**
 * The song card: the title, the artist's name (opens the artist), the heart and the Full song button. [fullSong] is true
 * while the song plays as a full song: the button then says so and is drawn dark instead of red.
 */
@Composable
internal fun HomeBWebCard(
    card: WebCardUi,
    fullSong: Boolean,
    look: HomeLook,
    metrics: HomeBMetrics,
    pxPerDesign: Float,
    fontScale: Float,
    taps: HomeBWebTaps,
) {
    val layout = WebCardLayout
    val family = homeFontFamily()
    val titleStyle =
        TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = (WEB_CARD_TITLE_SP * metrics.scale).sp,
            lineHeight = (WEB_CARD_TITLE_SP * WEB_CARD_TITLE_LINE * metrics.scale).sp,
            letterSpacing = (-0.03).em,
        )
    val artistStyle = TextStyle(fontFamily = family, fontWeight = FontWeight.Medium, fontSize = (WEB_CARD_ARTIST_SP * metrics.scale).sp)
    val buttonStyle =
        TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = (WEB_CARD_BUTTON_SP * metrics.scale).sp,
            lineHeight = (WEB_CARD_BUTTON_SP * WEB_CARD_BUTTON_LINE * metrics.scale).sp,
        )
    val titleMeasure = rememberWordMeasure(titleStyle, pxPerDesign)
    val artistMeasure = rememberWordMeasure(artistStyle, pxPerDesign)
    val buttonMeasure = rememberWordMeasure(buttonStyle, pxPerDesign)
    val fullLabel =
        stringResource(if (fullSong) Res.string.metroloop_homeb_web_whole_song else Res.string.metroloop_homeb_web_full_song)
    val noSampleText = stringResource(Res.string.metroloop_homea_web_no_sample)
    val titleText = if (card.noSample) noSampleText else card.title
    val titleShrunk = shrunk(titleStyle, titleText, layout.title.width, 0.6f, titleMeasure)
    val title = fitWholeWords(titleText, layout.title.width, webCardTitleLines(fontScale), titleShrunk.measure)
    val artistShrunk = shrunk(artistStyle, card.artistName, layout.artist.width, 0.7f, artistMeasure)
    val artist = fitWholeWords(card.artistName, layout.artist.width, 1, artistShrunk.measure)
    val buttonWidth = layout.fullSong.width - BUTTON_PAD * 2f
    val buttonShrunk = shrunk(buttonStyle, fullLabel, buttonWidth, 0.7f, buttonMeasure)
    val button = fitWholeWords(fullLabel, buttonWidth, 2, buttonShrunk.measure)
    val openArtist = stringResource(Res.string.metroloop_homeb_web_open_artist, card.artistName)
    val likeLabel =
        stringResource(if (card.liked) Res.string.metroloop_homeb_web_card_unlike else Res.string.metroloop_homeb_web_card_like)
    val fullDescription =
        when {
            fullSong && card.fullSongPaused -> stringResource(Res.string.metroloop_homea_web_full_song_paused_desc, card.artistName)
            fullSong -> stringResource(Res.string.metroloop_homea_web_full_song_on_desc, card.artistName)
            else -> stringResource(Res.string.metroloop_homeb_web_full_song_play, card.artistName)
        }

    Box(
        Modifier
            .offset(x = metrics.dp(WEB_CARD_SIDE), y = metrics.dp(WEB_CARD_TOP))
            .size(metrics.dp(WEB_CARD_WIDTH), metrics.dp(WEB_CARD_HEIGHT))
            .homeBPanel(look)
            .clip(CardShape),
    ) {
        Text(
            text = title.text,
            modifier =
                Modifier
                    .offset(metrics.dp(layout.title.left), metrics.dp(layout.title.top))
                    .width(metrics.dp(layout.title.width)),
            style = titleShrunk.style,
            color = WebPanelInk,
            maxLines = title.lines.coerceAtLeast(1),
        )
        // The artist's name opens the artist's page; its box is at least 48 dp tall.
        Box(
            Modifier
                .offset(metrics.dp(layout.artist.left), metrics.dp(layout.artist.top))
                .size(metrics.dp(layout.artist.width), targetDp(layout.artist.height, metrics))
                .webTap { card.artistId?.let(taps.onArtist) }
                .semantics(mergeDescendants = true) { contentDescription = openArtist },
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = artist.text,
                modifier = Modifier.clearAndSetSemantics { },
                style = artistShrunk.style,
                color = WebPanelInkSoft,
                maxLines = 1,
            )
        }
        // The heart: the same like as the player's. Not drawn when there is no song: no button that does nothing.
        if (!card.noSample) {
            Box(
                Modifier
                    .offset(metrics.dp(layout.heart.left), metrics.dp(layout.heart.top))
                    .size(targetDp(layout.heart.width, metrics), targetDp(layout.heart.height, metrics))
                    .webTap(taps.onLike)
                    .semantics(mergeDescendants = true) {
                        contentDescription = likeLabel
                        selected = card.liked
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (card.liked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    tint = if (card.liked) look.heart else WebPanelInk,
                    modifier = Modifier.size(metrics.dp(HEART_ICON)),
                )
            }
        }
        // Full song: red while it is not playing, dark with "Whole song" while it is. It grows upwards if its label wraps.
        if (!card.noSample) {
            Box(
                Modifier
                    .offset(metrics.dp(layout.fullSongRoom.left), metrics.dp(layout.fullSongRoom.top))
                    .size(metrics.dp(layout.fullSongRoom.width), metrics.dp(layout.fullSongRoom.height)),
            ) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .heightIn(min = targetDp(layout.fullSong.height, metrics))
                        .homeBPanel(look, fill = if (fullSong) look.panelDark else look.accent, highlight = false)
                        .clip(CardShape)
                        .webTap(taps.onFullSong)
                        .semantics(mergeDescendants = true) { contentDescription = fullDescription }
                        .padding(horizontal = metrics.dp(BUTTON_PAD)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = button.text,
                        modifier = Modifier.clearAndSetSemantics { },
                        style = buttonShrunk.style,
                        color = if (fullSong) WebPanelDarkInk else look.onAccent,
                        textAlign = TextAlign.Center,
                        maxLines = button.lines.coerceAtLeast(1),
                    )
                }
            }
        }
    }
}

private const val BUTTON_PAD = 8f
private const val HEART_ICON = 28f

/**
 * The trail: a caption and one row of small pictures, oldest first, that scrolls sideways. A tap goes back to that
 * artist. A liked artist has a red ring, the artist you are at has an ink ring, the rest are dimmed.
 */
@Composable
internal fun HomeBWebTrail(
    trail: WebTrail,
    look: HomeLook,
    metrics: HomeBMetrics,
    animationsOn: Boolean,
    fontScale: Float,
    pxPerDesign: Float,
    onTrail: (TrailArtist) -> Unit,
) {
    val count = trail.artists.size
    val caption =
        if (count < 2) {
            stringResource(Res.string.metroloop_homeb_web_trail_empty)
        } else {
            pluralStringResource(Res.plurals.metroloop_homeb_web_trail_since, count - 1, count - 1, trail.artists.first().name)
        }
    // The caption is one line that never reaches the tiles: it shrinks and drops whole words, and the row starts under it.
    val captionStyle =
        TextStyle(
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Normal,
            fontSize = (WEB_TRAIL_CAPTION_SP * metrics.scale).sp,
            lineHeight = (WEB_TRAIL_CAPTION_SP * TRAIL_CAPTION_LINE * metrics.scale).sp,
        )
    val captionMeasure = rememberWordMeasure(captionStyle, pxPerDesign)
    val captionWidth = WEB_CARD_WIDTH
    val captionShrunk = shrunk(captionStyle, caption, captionWidth, 0.7f, captionMeasure)
    val captionFit = fitWholeWords(caption, captionWidth, 1, captionShrunk.measure)
    val scroll = rememberScrollState()
    // A new stop on the trail scrolls into view once the row has been laid out.
    LaunchedEffect(count) {
        if (count > 0) {
            withFrameNanos { }
            if (animationsOn) scroll.animateScrollTo(scroll.maxValue, tween(TRAIL_SCROLL_MS)) else scroll.scrollTo(scroll.maxValue)
        }
    }
    Box(
        Modifier
            .offset(y = metrics.dp(WEB_TRAIL_TOP))
            .fillMaxWidth()
            .height(metrics.dp(WEB_TRAIL_HEIGHT)),
    ) {
        Text(
            text = captionFit.text,
            modifier = Modifier.offset(x = metrics.dp(WEB_CARD_SIDE)),
            style = captionShrunk.style,
            color = look.inkSoft,
            maxLines = 1,
        )
        Row(
            Modifier
                .offset(y = metrics.dp(webTrailRowTop(fontScale)))
                .fillMaxWidth()
                .horizontalScroll(scroll)
                .padding(horizontal = metrics.dp(WEB_CARD_SIDE)),
            horizontalArrangement = Arrangement.spacedBy(metrics.dp(WEB_TRAIL_TILE_GAP)),
        ) {
            trail.artists.forEach { artist ->
                TrailTile(artist, current = artist.id == trail.currentId, look = look, metrics = metrics) { onTrail(artist) }
            }
        }
    }
}

private const val TRAIL_CAPTION_LINE = 1.4f
private const val TRAIL_SCROLL_MS = 300

@Composable
private fun TrailTile(
    artist: TrailArtist,
    current: Boolean,
    look: HomeLook,
    metrics: HomeBMetrics,
    onClick: () -> Unit,
) {
    val label =
        when {
            current -> stringResource(Res.string.metroloop_homeb_web_trail_now, artist.name)
            artist.liked -> stringResource(Res.string.metroloop_homeb_web_trail_back_liked, artist.name)
            else -> stringResource(Res.string.metroloop_homeb_web_trail_back, artist.name)
        }
    val ring =
        when {
            current -> look.ink
            artist.liked -> look.accent
            else -> Color.Transparent
        }
    val picture = metrics.dp(WEB_TRAIL_PICTURE)
    var failed by remember(artist.pictureUrl) { mutableStateOf(false) }
    Box(
        Modifier
            .size(targetDp(WEB_TRAIL_TILE_WIDTH, metrics), targetDp(WEB_TRAIL_TILE_HEIGHT, metrics))
            .then(if (current) Modifier else Modifier.webTap(onClick))
            .semantics(mergeDescendants = true) {
                contentDescription = label
                // Where you are now is not a button: tapping it would only start a move to the same artist.
                if (!current) role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(picture + metrics.dp(WEB_TRAIL_RING) * 2)
                .background(ring, TileShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(picture)
                    .alpha(if (current || artist.liked) 1f else WEB_TRAIL_DIM)
                    .clip(TileShape),
            ) {
                if (artist.pictureUrl.isNullOrBlank() || failed) {
                    HomeBMissingCover(
                        name = artist.name,
                        look = look,
                        shape = RectangleShape,
                        boxSize = picture,
                        modifier = Modifier.fillMaxSize().clearAndSetSemantics { },
                    )
                } else {
                    HomeBCoverImage(
                        url = artist.pictureUrl,
                        modifier = Modifier.fillMaxSize(),
                        contentDescription = null,
                        shape = null,
                        onError = { failed = true },
                    )
                }
            }
        }
    }
}

/**
 * The red line that draws itself along the edge of the big panel while a clip plays, clockwise from the top left. It
 * reads [progress] in the draw phase only, so nothing recomposes while it moves; it sits inside the panel, so it leans
 * and scales with it. During Full song the line is a bar along the bottom of the panel instead.
 */
internal fun Modifier.webProgressLine(
    color: Color,
    scale: Float,
    bar: Boolean,
    progress: () -> Float,
    tick: () -> Long = { 0L },
): Modifier {
    val parts = FloatArray(LINE_PARTS * 4)
    return drawWithContent {
        drawContent()
        // Reading the frame tick here, in the draw phase, redraws the line each frame without recomposing.
        tick()
        val stroke = WEB_LINE_STROKE * scale * density
        val p = progress()
        if (bar) {
            val width = fullSongBarWidth(size.width, p)
            if (width > 0f) {
                drawLine(color, Offset(0f, size.height - stroke / 2f), Offset(width, size.height - stroke / 2f), strokeWidth = stroke)
            }
        } else {
            val count = fillEdgeLine(parts, size.width, size.height, stroke / 2f, p)
            for (i in 0 until count) {
                drawLine(
                    color,
                    Offset(parts[i * 4], parts[i * 4 + 1]),
                    Offset(parts[i * 4 + 2], parts[i * 4 + 3]),
                    strokeWidth = stroke,
                    cap = StrokeCap.Square,
                )
            }
        }
    }
}

private const val LINE_PARTS = 4
