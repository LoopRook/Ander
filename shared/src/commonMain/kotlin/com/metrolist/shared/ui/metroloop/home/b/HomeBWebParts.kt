/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T102: drawing parts of Slate's web: the big panel with its song, Like and Full song, the suggestion panels, the trail
 * and the red progress line. The numbers are the pure ones in WebLayout.kt and WebFit.kt; what is shown comes in as plain
 * data, so the same code draws invented data in tests and the real session's state in the app.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homea_web_full_song_on_desc
import com.metrolist.shared.generated.resources.metroloop_homea_web_full_song_paused
import com.metrolist.shared.generated.resources.metroloop_homea_web_full_song_paused_desc
import com.metrolist.shared.generated.resources.metroloop_homea_web_no_sample
import com.metrolist.shared.generated.resources.metroloop_homeb_web_card_like
import com.metrolist.shared.generated.resources.metroloop_homeb_web_card_unlike
import com.metrolist.shared.generated.resources.metroloop_homeb_web_full_song
import com.metrolist.shared.generated.resources.metroloop_homeb_web_full_song_play
import com.metrolist.shared.generated.resources.metroloop_homeb_web_go_similar
import com.metrolist.shared.generated.resources.metroloop_homeb_web_middle_hear_again
import com.metrolist.shared.generated.resources.metroloop_homeb_web_middle_pause_full
import com.metrolist.shared.generated.resources.metroloop_homeb_web_middle_resume_full
import com.metrolist.shared.generated.resources.metroloop_homeb_web_middle_stop
import com.metrolist.shared.generated.resources.metroloop_homeb_web_open_artist
import com.metrolist.shared.generated.resources.metroloop_homeb_web_trail_back
import com.metrolist.shared.generated.resources.metroloop_homeb_web_trail_back_liked
import com.metrolist.shared.generated.resources.metroloop_homeb_web_trail_empty
import com.metrolist.shared.generated.resources.metroloop_homeb_web_trail_now
import com.metrolist.shared.generated.resources.metroloop_homeb_web_trail_since
import com.metrolist.shared.generated.resources.metroloop_homeb_web_whole_song
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.sound.ClipPhase
import com.metrolist.shared.ui.metroloop.home.sound.TrailArtist
import com.metrolist.shared.ui.metroloop.home.sound.WebTrail
import com.metrolist.shared.ui.metroloop.movesWhileWaiting
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What the big panel shows of the song for the artist in the middle. */
data class WebCardUi(
    val title: String,
    val artistId: String?,
    val artistName: String,
    val liked: Boolean,
    /** The artist has no song to play: the panel says so and has no heart and no Full song (Mural's no-song state). */
    val noSample: Boolean = false,
    /** The Full song is paused: the words and the labels say paused. */
    val fullSongPaused: Boolean = false,
)

/**
 * What the web draws of the sound, nothing more: the phase, whether a Full song is paused, whether clips are allowed
 * at all, the song (null while no song is known) and the trail.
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

/** What a tap on the big panel, its controls, a suggestion or the trail asks for. The page gives them real work. */
class HomeBWebTaps(
    val onMiddle: () -> Unit = {},
    val onArtist: (String) -> Unit = {},
    val onLike: () -> Unit = {},
    val onFullSong: () -> Unit = {},
    val onTrail: (TrailArtist) -> Unit = {},
)

/** What the big panel's own tap says and does. */
enum class WebMiddleAction { HEAR_AGAIN, STOP_SAMPLE, PAUSE_FULL, RESUME_FULL, PLAIN }

/** What the Full song button shows. */
enum class WebFullSongButton { HIDDEN, PLAY, PLAYING, PAUSED }

/** The sign on the Full song button: play while paused, pause while it plays. */
enum class WebFullSongSign { NONE, PLAY, PAUSE }

/** The big panel's whole state, pure so every case can be checked without drawing. */
data class WebHeroPresentation(
    val middleAction: WebMiddleAction,
    val panelEnabled: Boolean,
    val artistEnabled: Boolean,
    val showSong: Boolean,
    val showNoSample: Boolean,
    val showControls: Boolean,
    val fullButton: WebFullSongButton,
    val fullSign: WebFullSongSign,
    val liked: Boolean,
    val lineVisible: Boolean,
    val lineLoading: Boolean,
    val lineBar: Boolean,
)

/**
 * The state the big panel draws for [ui] on the artist [heroArtistId]. While a tap moves to another artist ([moving])
 * the panel shows only the loading look; when the card belongs to another artist it shows no song, Like or Full song at
 * all, so nothing of the previous artist can leak through, even for one frame.
 */
fun webHeroPresentation(
    ui: HomeBWebUi,
    moving: Boolean,
    heroArtistId: String? = ui.card?.artistId,
): WebHeroPresentation {
    val belongs = ui.card != null && heroArtistId != null && ui.card.artistId == heroArtistId
    if (!belongs || moving) {
        val loading = moving
        return WebHeroPresentation(
            middleAction = if (loading) WebMiddleAction.STOP_SAMPLE else WebMiddleAction.PLAIN,
            panelEnabled = loading,
            artistEnabled = true,
            showSong = false,
            showNoSample = false,
            showControls = false,
            fullButton = WebFullSongButton.HIDDEN,
            fullSign = WebFullSongSign.NONE,
            liked = false,
            lineVisible = loading,
            lineLoading = loading,
            lineBar = false,
        )
    }
    val card = ui.card!!
    val noSample = card.noSample
    val fullSong = ui.phase == ClipPhase.FULL_SONG
    val controls = !noSample
    val panelEnabled = fullSong || (ui.clipsAllowed && !noSample)
    val middleAction =
        when {
            fullSong -> if (ui.fullSongPaused) WebMiddleAction.RESUME_FULL else WebMiddleAction.PAUSE_FULL
            !ui.clipsAllowed || noSample -> WebMiddleAction.PLAIN
            ui.phase == ClipPhase.PLAYING || ui.phase == ClipPhase.LOADING -> WebMiddleAction.STOP_SAMPLE
            else -> WebMiddleAction.HEAR_AGAIN
        }
    val fullButton =
        when {
            !controls -> WebFullSongButton.HIDDEN
            fullSong -> if (ui.fullSongPaused) WebFullSongButton.PAUSED else WebFullSongButton.PLAYING
            else -> WebFullSongButton.PLAY
        }
    val fullSign =
        when (fullButton) {
            WebFullSongButton.PAUSED -> WebFullSongSign.PLAY
            WebFullSongButton.PLAYING -> WebFullSongSign.PAUSE
            else -> WebFullSongSign.NONE
        }
    return WebHeroPresentation(
        middleAction = middleAction,
        panelEnabled = panelEnabled,
        artistEnabled = true,
        showSong = !noSample,
        showNoSample = noSample,
        showControls = controls,
        fullButton = fullButton,
        fullSign = fullSign,
        liked = card.liked && controls,
        lineVisible = ui.phase != ClipPhase.IDLE,
        lineLoading = ui.phase == ClipPhase.LOADING,
        lineBar = fullSong,
    )
}

/** Text on the panels: the mockup's fixed panel ink, because style B's panels are light in every theme. */
internal val WebPanelInk = Color(0xFF141517)
internal val WebPanelInkSoft = Color(0xA3141517)
internal val WebPanelDarkInk = Color(0xFFF1F1EF)

private val PanelShape = RoundedCornerShape(2.dp)
private val TileShape = RoundedCornerShape(2.dp)

/** A measured width is made 2 % wider, so a line that only just fits is wrapped rather than cut. */
internal const val WORD_MEASURE_SLACK = 1.02f

/** The width of a text in design units, set by the drawing's own font. */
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

/** A width measure at any design size from one measured at [baseSp]; text widths grow in proportion to the size. */
@Composable
internal fun rememberWebMeasure(
    style: TextStyle,
    baseSp: Float,
    pxPerDesign: Float,
): WebMeasure {
    val base = rememberWordMeasure(style, pxPerDesign)
    return remember(base, baseSp) { { text, sp -> base(text) * sp / baseSp } }
}

/** A tap without Material's ripple, as the other Slate parts do it. */
@Composable
internal fun Modifier.webTap(onClick: () -> Unit): Modifier =
    clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick)

/** A dp size that is at least [WEB_MIN_TARGET_DP]. */
internal fun targetDp(
    units: Float,
    metrics: HomeBMetrics,
): Dp = webTargetDp(units, metrics.scale).dp

/** The red line on the big panel: along its edge for a clip, along its bottom for a Full song. */
internal class PanelLine(
    val bar: Boolean,
    val progress: () -> Float,
    /** The frame time, read only while drawing, so the line moves without recomposing. */
    val tick: () -> Long,
)

internal val LoadingLine: () -> Float = { WEB_LINE_LOADING }

private const val PRESS_MS = 120
private const val PRESS_SCALE = 0.98f
private const val HEART_ICON = 28f

/** The big panel: its cover, name, song, artist button, Like and Full song, all inside the one surface. */
@Composable
internal fun HomeBWebHero(
    artist: ArtistItem,
    card: WebCardUi?,
    presentation: WebHeroPresentation,
    look: HomeLook,
    metrics: HomeBMetrics,
    fontScale: Float,
    pxPerDesign: Float,
    animationsOn: Boolean,
    /** T113: its web or its sample is still on the way. */
    waiting: Boolean,
    line: PanelLine?,
    taps: HomeBWebTaps,
    traversalBase: Float,
) {
    val family = homeFontFamily()
    val titleFamily = homeTitleFamily(HomeStyle.HOME_B)
    val nameStyle =
        TextStyle(
            fontFamily = titleFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (WEB_HERO_NAME_MAX_SP * metrics.scale).sp,
            letterSpacing = (-0.05).em,
        )
    val songBaseStyle =
        TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = (WEB_SONG_SP * metrics.scale).sp,
            lineHeight = (WEB_SONG_SP * WEB_SONG_LINE * metrics.scale).sp,
            letterSpacing = (-0.03).em,
        )
    val buttonStyle =
        TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = (WEB_BUTTON_SP * metrics.scale).sp,
            lineHeight = (WEB_BUTTON_SP * WEB_BUTTON_LINE * metrics.scale).sp,
            letterSpacing = 0.sp,
        )
    val nameMeasure = rememberWebMeasure(nameStyle, WEB_HERO_NAME_MAX_SP, pxPerDesign)
    val songMeasure = rememberWebMeasure(songBaseStyle, WEB_SONG_SP, pxPerDesign)
    val buttonMeasure = rememberWebMeasure(buttonStyle, WEB_BUTTON_SP, pxPerDesign)
    val noSampleText = stringResource(Res.string.metroloop_homea_web_no_sample)
    val titleText =
        when {
            presentation.showNoSample -> noSampleText
            presentation.showSong -> card?.title.orEmpty()
            else -> null
        }
    val layout =
        remember(artist.title, titleText, fontScale, metrics.scale, nameMeasure, songMeasure, presentation.showNoSample) {
            webHeroLayout(
                artist.title,
                titleText,
                fontScale,
                metrics.scale,
                nameMeasure,
                songMeasure,
                noSample = presentation.showNoSample,
            )
        }
    val songStyle =
        TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = (layout.songSp * metrics.scale).sp,
            lineHeight = (layout.songSp * WEB_SONG_LINE * metrics.scale).sp,
            letterSpacing = (-0.03).em,
        )
    val songAtSp: TextWidth = remember(songMeasure, layout.songSp) { { text -> songMeasure(text, layout.songSp) } }
    val titleFit =
        remember(titleText, layout.songMaxLines, songAtSp) {
            if (titleText.isNullOrEmpty() || layout.songMaxLines <= 0) {
                null
            } else {
                fitWholeWords(titleText, WEB_SONG_WIDTH, layout.songMaxLines, songAtSp)
            }
        }
    val panelLabel =
        when (presentation.middleAction) {
            WebMiddleAction.HEAR_AGAIN -> stringResource(Res.string.metroloop_homeb_web_middle_hear_again, artist.title)
            WebMiddleAction.STOP_SAMPLE -> stringResource(Res.string.metroloop_homeb_web_middle_stop, artist.title)
            WebMiddleAction.PAUSE_FULL -> stringResource(Res.string.metroloop_homeb_web_middle_pause_full, artist.title)
            WebMiddleAction.RESUME_FULL -> stringResource(Res.string.metroloop_homeb_web_middle_resume_full, artist.title)
            WebMiddleAction.PLAIN -> artist.title
        }
    val openArtist = stringResource(Res.string.metroloop_homeb_web_open_artist, artist.title)
    val likeLabel =
        stringResource(if (presentation.liked) Res.string.metroloop_homeb_web_card_unlike else Res.string.metroloop_homeb_web_card_like)
    val fullLabel =
        when (presentation.fullButton) {
            WebFullSongButton.PLAY -> stringResource(Res.string.metroloop_homeb_web_full_song)
            WebFullSongButton.PLAYING -> stringResource(Res.string.metroloop_homeb_web_whole_song)
            WebFullSongButton.PAUSED -> stringResource(Res.string.metroloop_homea_web_full_song_paused)
            WebFullSongButton.HIDDEN -> ""
        }
    val fullDescription =
        when (presentation.fullButton) {
            WebFullSongButton.PAUSED -> stringResource(Res.string.metroloop_homea_web_full_song_paused_desc, artist.title)
            WebFullSongButton.PLAYING -> stringResource(Res.string.metroloop_homea_web_full_song_on_desc, artist.title)
            else -> stringResource(Res.string.metroloop_homeb_web_full_song_play, artist.title)
        }
    var coverFailed by remember(artist.thumbnail) { mutableStateOf(false) }
    val missingCover = artist.thumbnail.isNullOrBlank() || coverFailed
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) PRESS_SCALE else 1f,
        animationSpec = if (animationsOn) tween(PRESS_MS) else snap(),
        label = "webHeroPress",
    )
    val backgroundBase =
        Modifier
            .fillMaxSize()
            .homeBPanel(look)
            .clip(PanelShape)
            .then(
                if (presentation.lineVisible && line != null) {
                    Modifier.webProgressLine(look.accent, metrics.scale, line.bar, line.progress, line.tick)
                } else {
                    Modifier
                },
            )
    val backgroundModifier =
        if (presentation.panelEnabled) {
            backgroundBase
                .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = taps.onMiddle)
                .semantics(mergeDescendants = true) {
                    contentDescription = panelLabel
                    role = Role.Button
                    traversalIndex = traversalBase + 4f
                }
        } else {
            backgroundBase.semantics(mergeDescendants = true) {
                contentDescription = panelLabel
                traversalIndex = traversalBase + 4f
            }
        }
    Box(
        Modifier
            .offset(x = metrics.dp(WEB_HERO_LEFT))
            .size(metrics.dp(WEB_HERO_WIDTH), metrics.dp(WEB_HERO_HEIGHT))
            .movesWhileWaiting(waiting, slate = true, animationsOn)
            .graphicsLayer {
                scaleX = press
                scaleY = press
            },
    ) {
        Box(backgroundModifier) {
            Box(
                Modifier
                    .offset(x = metrics.dp(layout.cover.left), y = metrics.dp(layout.cover.top))
                    .size(metrics.dp(layout.cover.width), metrics.dp(layout.cover.height)),
            ) {
                if (missingCover) {
                    HomeBMissingCover(
                        name = artist.title,
                        look = look,
                        shape = RectangleShape,
                        boxSize = metrics.dp(layout.cover.width),
                        modifier = Modifier.fillMaxSize().clearAndSetSemantics { },
                    )
                } else {
                    HomeBCoverImage(
                        url = artist.thumbnail.orEmpty(),
                        modifier = Modifier.fillMaxSize(),
                        contentDescription = null,
                        shape = null,
                        loadSize = metrics.dp(WEB_HERO_COVER_SIZE),
                        onError = { coverFailed = true },
                    )
                }
            }
        }
        if (titleFit != null) {
            Text(
                text = titleFit.text,
                color = WebPanelInk,
                style = songStyle,
                maxLines = layout.songMaxLines.coerceAtLeast(1),
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .offset(x = metrics.dp(layout.song.left), y = metrics.dp(layout.song.top))
                        .width(metrics.dp(layout.song.width))
                        .semantics { traversalIndex = traversalBase }
                        .then(Modifier),
            )
        }
        Text(
            text = artist.title,
            color = WebPanelInk,
            fontFamily = titleFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (layout.nameSp * metrics.scale).sp,
            lineHeight = (layout.nameSp * WEB_HERO_NAME_LINE * metrics.scale).sp,
            letterSpacing = (-0.05).em,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .offset(x = metrics.dp(layout.name.left), y = metrics.dp(layout.name.top))
                    .width(metrics.dp(layout.name.width))
                    .clearAndSetSemantics { },
        )
        if (presentation.artistEnabled) {
            val artistSource = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .offset(x = metrics.dp(layout.artistTouch.left), y = metrics.dp(layout.artistTouch.top))
                    .size(metrics.dp(layout.artistTouch.width), metrics.dp(layout.artistTouch.height))
                    .clickable(
                        interactionSource = artistSource,
                        indication = null,
                        role = Role.Button,
                        onClick = { taps.onArtist(artist.id) },
                    ).semantics(mergeDescendants = true) {
                        contentDescription = openArtist
                        role = Role.Button
                        traversalIndex = traversalBase + 1f
                    },
            )
        }
        if (presentation.showControls) {
            Box(
                Modifier
                    .offset(x = metrics.dp(layout.likeTouch.left), y = metrics.dp(layout.likeTouch.top))
                    .size(metrics.dp(layout.likeTouch.width), metrics.dp(layout.likeTouch.height))
                    .webTap(taps.onLike)
                    .semantics(mergeDescendants = true) {
                        contentDescription = likeLabel
                        role = Role.Button
                        selected = presentation.liked
                        traversalIndex = traversalBase + 2f
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (presentation.liked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    tint = if (presentation.liked) look.heart else WebPanelInk,
                    modifier = Modifier.size(metrics.dp(HEART_ICON)),
                )
            }
            val fullTouch = layout.fullSongTouch
            val labelWidth = webFullSongLabelWidth(fullTouch.width, hasSign = presentation.fullSign != WebFullSongSign.NONE)
            val buttonFit =
                remember(fullLabel, labelWidth, fullTouch.height, fontScale, buttonMeasure) {
                    fitWebButtonLabel(fullLabel, labelWidth, fullTouch.height, fontScale, buttonMeasure)
                }
            val on = presentation.fullButton != WebFullSongButton.PLAY
            val fullSource = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .offset(x = metrics.dp(fullTouch.left), y = metrics.dp(fullTouch.top))
                    .size(metrics.dp(fullTouch.width), metrics.dp(fullTouch.height))
                    .homeBPanel(look, fill = if (on) look.panelDark else look.accent, highlight = false)
                    .clip(PanelShape)
                    .clickable(
                        interactionSource = fullSource,
                        indication = null,
                        role = Role.Button,
                        onClick = taps.onFullSong,
                    ).semantics(mergeDescendants = true) {
                        contentDescription = fullDescription
                        role = Role.Button
                        traversalIndex = traversalBase + 3f
                    }.padding(horizontal = metrics.dp(WEB_BUTTON_PAD)),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(metrics.dp(WEB_BUTTON_ICON_GAP)),
                ) {
                    if (presentation.fullSign != WebFullSongSign.NONE) {
                        Icon(
                            imageVector =
                                if (presentation.fullSign ==
                                    WebFullSongSign.PLAY
                                ) {
                                    MetrolistIcons.Filled.PlayArrow
                                } else {
                                    MetrolistIcons.Filled.Pause
                                },
                            contentDescription = null,
                            tint = WebPanelDarkInk,
                            modifier = Modifier.size(metrics.dp(WEB_BUTTON_ICON)),
                        )
                    }
                    Text(
                        text = fullLabel,
                        modifier = Modifier.clearAndSetSemantics { },
                        color = if (on) WebPanelDarkInk else look.onAccent,
                        fontFamily = family,
                        fontWeight = FontWeight.Bold,
                        fontSize = (buttonFit.sp * metrics.scale).sp,
                        lineHeight = (buttonFit.sp * WEB_BUTTON_LINE * metrics.scale).sp,
                        letterSpacing = 0.sp,
                        textAlign = TextAlign.Center,
                        maxLines = buttonFit.lines.coerceAtLeast(1),
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** One suggestion panel, at [rect] in web-part design units from its top left; fading panels take no taps. */
@Composable
internal fun HomeBWebSuggestionPanel(
    artist: ArtistItem,
    rect: WebBox,
    contentWidth: Float,
    contentHeight: Float,
    coverSize: Float,
    dark: Boolean,
    alpha: Float,
    fading: Boolean,
    heroTop: Float,
    centreName: String,
    look: HomeLook,
    metrics: HomeBMetrics,
    fontScale: Float,
    pxPerDesign: Float,
    animationsOn: Boolean,
    traversalIndex: Float,
    onClick: (ArtistItem) -> Unit,
) {
    val family = homeFontFamily()
    val titleFamily = homeTitleFamily(HomeStyle.HOME_B)
    val nameStyle =
        TextStyle(
            fontFamily = titleFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (WEB_SUGGESTION_NAME_MAX_SP * metrics.scale).sp,
            letterSpacing = (-0.05).em,
        )
    val nameMeasure = rememberWebMeasure(nameStyle, WEB_SUGGESTION_NAME_MAX_SP, pxPerDesign)
    // Fitted to the panel's target box once; while the box animates to it, the drawn content is simply scaled.
    val content =
        remember(contentWidth, contentHeight, coverSize, artist.title, fontScale, nameMeasure) {
            webSuggestionContent(contentWidth, contentHeight, coverSize, artist.title, fontScale, nameMeasure)
        }
    val label = stringResource(Res.string.metroloop_homeb_web_go_similar, artist.title, centreName)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed && !fading) PRESS_SCALE else 1f,
        animationSpec = if (animationsOn) tween(PRESS_MS) else snap(),
        label = "webSuggestionPress",
    )
    var coverFailed by remember(artist.thumbnail) { mutableStateOf(false) }
    val missingCover = artist.thumbnail.isNullOrBlank() || coverFailed
    val base =
        Modifier
            .offset(x = metrics.dp(rect.left), y = metrics.dp(rect.top - heroTop))
            .size(metrics.dp(rect.width), metrics.dp(rect.height))
            .graphicsLayer {
                scaleX = press
                scaleY = press
                this.alpha = alpha
            }.homeBPanel(look, dark = dark)
            .clip(PanelShape)
    val modifier =
        if (fading) {
            base
        } else {
            base
                .clickable(
                    interactionSource = source,
                    indication = null,
                    role = Role.Button,
                    onClick = { onClick(artist) },
                ).semantics(mergeDescendants = true) {
                    contentDescription = label
                    role = Role.Button
                    this.traversalIndex = traversalIndex
                }
        }
    Box(modifier) {
        Box(
            Modifier
                .requiredSize(metrics.dp(contentWidth), metrics.dp(contentHeight))
                .graphicsLayer {
                    scaleX = if (contentWidth > 0f) rect.width / contentWidth else 1f
                    scaleY = if (contentHeight > 0f) rect.height / contentHeight else 1f
                    transformOrigin = TransformOrigin(0f, 0f)
                },
        ) {
            Box(
                Modifier
                    .offset(x = metrics.dp(content.cover.left), y = metrics.dp(content.cover.top))
                    .size(metrics.dp(content.cover.width), metrics.dp(content.cover.height)),
            ) {
                if (missingCover) {
                    HomeBMissingCover(
                        name = artist.title,
                        look = look,
                        shape = RectangleShape,
                        boxSize = metrics.dp(content.cover.width),
                        modifier = Modifier.fillMaxSize().clearAndSetSemantics { },
                    )
                } else {
                    HomeBCoverImage(
                        url = artist.thumbnail.orEmpty(),
                        modifier = Modifier.fillMaxSize(),
                        contentDescription = null,
                        shape = null,
                        loadSize = metrics.dp(maxOf(coverSize, 64f)),
                        onError = { coverFailed = true },
                    )
                }
            }
            Text(
                text = artist.title,
                color = if (dark) WebPanelDarkInk else WebPanelInk,
                fontFamily = titleFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (content.nameSp * metrics.scale).sp,
                lineHeight = (content.nameSp * WEB_SUGGESTION_NAME_LINE * metrics.scale).sp,
                letterSpacing = (-0.05).em,
                maxLines = content.nameLines.coerceAtLeast(1),
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .offset(x = metrics.dp(content.name.left), y = metrics.dp(content.name.top))
                        .width(metrics.dp(content.name.width))
                        .clearAndSetSemantics { },
            )
        }
    }
}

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
    topOffset: Float = 0f,
    onTrail: (TrailArtist) -> Unit,
) {
    val count = trail.artists.size
    val caption =
        if (count < 2) {
            stringResource(Res.string.metroloop_homeb_web_trail_empty)
        } else {
            pluralStringResource(Res.plurals.metroloop_homeb_web_trail_since, count - 1, count - 1, trail.artists.first().name)
        }
    val family = homeFontFamily()
    val captionBaseStyle =
        TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (WEB_TRAIL_CAPTION_SP * metrics.scale).sp,
            lineHeight = (WEB_TRAIL_CAPTION_SP * 1.4f * metrics.scale).sp,
            letterSpacing = 0.sp,
        )
    val captionMeasure = rememberWebMeasure(captionBaseStyle, WEB_TRAIL_CAPTION_SP, pxPerDesign)
    val rowTop = webTrailRowTop(fontScale, metrics.scale)
    val captionShare = webTrailCaptionShare(fontScale, metrics.scale)
    val captionRoom = (rowTop - 4f).coerceAtLeast(1f)
    val captionFit =
        remember(caption, metrics.scale, fontScale, captionShare, captionRoom, captionMeasure) {
            fitWebText(
                text = caption,
                width = WEB_WIDTH,
                height = captionRoom,
                maxSp = WEB_TRAIL_CAPTION_SP * captionShare,
                minSp = 4f,
                maxLines = 1,
                lineFactor = 1.4f,
                fontScale = fontScale,
                measure = captionMeasure,
            )
        }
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
            .offset(y = metrics.dp(WEB_TRAIL_TOP + topOffset))
            .fillMaxWidth()
            .height(metrics.dp(WEB_TRAIL_HEIGHT)),
    ) {
        Text(
            text = caption,
            modifier =
                Modifier
                    .offset(x = metrics.dp(WEB_SIDE))
                    .width(metrics.dp(WEB_WIDTH)),
            color = look.inkSoft,
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (captionFit.sp * metrics.scale).sp,
            lineHeight = (captionFit.sp * 1.4f * metrics.scale).sp,
            letterSpacing = 0.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
        Row(
            Modifier
                .offset(y = metrics.dp(rowTop))
                .fillMaxWidth()
                .horizontalScroll(scroll)
                .padding(horizontal = metrics.dp(WEB_SIDE)),
            horizontalArrangement = Arrangement.spacedBy(metrics.dp(WEB_TRAIL_TILE_GAP)),
        ) {
            trail.artists.forEach { artist ->
                TrailTile(artist, current = artist.id == trail.currentId, look = look, metrics = metrics) { onTrail(artist) }
            }
        }
    }
}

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
