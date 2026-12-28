/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T147: the resting poster. While music plays and nobody touches a phone held sideways, the controls make way for the whole
 * cover, the song's name very large, the artist, a thin progress line and the time left. The rules are in RestingPosterPlan.kt.
 */

package com.metrolist.shared.ui.metroloop.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_show_controls
import com.metrolist.shared.generated.resources.metroloop_time_left
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.CrossfadeArtwork
import com.metrolist.shared.ui.metroloop.home.b.fitTextSize
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.home.isTitle
import com.metrolist.shared.ui.metroloop.home.styleType
import com.metrolist.shared.utils.formatDuration
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private const val REST_MS = 900
private const val WAKE_MS = 260

/** Whether the player rests, and how far the change to the poster has come. One per player; read the progress in draw blocks. */
@Stable
internal class RestingPosterState {
    var resting by mutableStateOf(false)
        private set

    /** 0 = the controls, 1 = the poster. */
    val progress = Animatable(0f)

    private var touches by mutableIntStateOf(0)
    private var held by mutableStateOf(false)

    /** The finger that ended the rest is still down: nothing below may answer to it. */
    private var waking by mutableStateOf(false)
    private var restedMs by mutableLongStateOf(0L)

    /** The song [resting] belongs to. */
    private var restingSong: Any? = null

    /** The key that ended the rest is still down: its repeats and its release belong to that press. */
    private var wakingKey: Key? = null

    /** Something of the poster is there: it shows, fades, or still swallows a touch. False means there is nothing to compose. */
    val onScreen: Boolean by derivedStateOf { resting || waking || progress.value > 0f }

    /** The poster takes every touch while it shows, and the rest of the touch that sent it away. */
    val blocksTouch: Boolean get() = resting || waking

    /** In dp, growing with [progress], so the cover never jumps. */
    val drift: Offset get() = restingDrift(restedMs).let { (x, y) -> Offset(x, y) * progress.value }

    /**
     * The player rests on this very song. When a new song starts, its name arrives a moment before the rest ends; until this is true
     * again the poster keeps what it showed.
     */
    fun restsOn(songKey: Any?): Boolean = resting && restingSong == songKey

    /** Someone is there: the controls come back and the wait starts again. */
    fun touched() {
        if (resting) waking = held
        touches++
        resting = false
    }

    /** Sees every touch on the player on its way down, and takes none. */
    val watch: Modifier =
        Modifier.pointerInput(this) {
            try {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        held = event.changes.any { it.pressed }
                        if (event.type == PointerEventType.Press || event.type == PointerEventType.Scroll) touched()
                        if (!held) waking = false
                    }
                }
            } finally {
                held = false
                waking = false
            }
        }

    /**
     * A key ends the rest as well. The one that would press a hidden button does nothing else, however long it is held. The volume keys
     * leave the poster alone (decided with T147): at a desk the volume is changed without wanting the buttons back.
     */
    fun onKey(event: KeyEvent): Boolean {
        val key = event.key
        if (key in VolumeKeys) return false
        if (event.type != KeyEventType.KeyDown) {
            val swallowed = key == wakingKey || (resting && key in PressKeys)
            if (key == wakingKey) wakingKey = null
            return swallowed
        }
        val rested = resting
        touched()
        if (rested && key in PressKeys) wakingKey = key
        return key == wakingKey
    }

    /** The window lost the keyboard: the release of a held key goes elsewhere. */
    fun forgetKey() {
        wakingKey = null
    }

    /**
     * Runs the wait and the change. [trackKey] is the song: a new one brings the controls back. With [present] false (upright, or the
     * player is gone) the controls are simply there; [motionEnabled] false switches at once.
     */
    @Composable
    fun Run(
        allowed: Boolean,
        present: Boolean,
        trackKey: Any?,
        motionEnabled: Boolean,
    ) {
        val accessibility = LocalAccessibilityManager.current
        LaunchedEffect(allowed, trackKey, touches, held) {
            resting = false
            if (!allowed || held) return@LaunchedEffect
            delay(
                accessibility?.calculateRecommendedTimeoutMillis(
                    RESTING_AFTER_MS,
                    containsIcons = true,
                    containsText = true,
                    containsControls = true,
                ) ?: RESTING_AFTER_MS,
            )
            restingSong = trackKey
            resting = true
        }
        LaunchedEffect(resting, present, motionEnabled) {
            val target = if (resting) 1f else 0f
            if (!present || !motionEnabled) {
                progress.snapTo(target)
            } else {
                progress.animateTo(target, tween(if (resting) REST_MS else WAKE_MS, easing = FastOutSlowInEasing))
            }
        }
        LaunchedEffect(resting) {
            while (resting) {
                delay(RESTING_DRIFT_STEP_MS)
                restedMs += RESTING_DRIFT_STEP_MS
            }
        }
    }
}

private val PressKeys = setOf(Key.Enter, Key.NumPadEnter, Key.Spacebar, Key.DirectionCenter)
private val VolumeKeys = setOf(Key.VolumeUp, Key.VolumeDown, Key.VolumeMute)

/** What the poster says about the song [key], the one the state is told about. [timed] is false for a live stream. */
internal class RestingWords(
    val key: Any?,
    val title: String,
    val artist: String,
    val coverUrl: String?,
    val timed: Boolean,
)

/** How one Home style draws the poster (design-language.md, "Resting poster"). */
internal class RestingLook(
    /** Whose typefaces the words take; the classic Home keeps one typeface for all of them (T153). */
    val style: HomeStyle,
    /** The cover as a panel of its own, or null while the player's full-bleed cover stays. */
    val panelShape: Shape?,
    val panelShadow: Dp,
    val titleSize: Float,
    val titleWeight: FontWeight,
    val titleSpacing: Float,
    val titleLine: Float,
    val artistSize: Float,
    val factSize: Float,
    val titleGap: Dp,
    val line: Dp,
    val lineRound: Boolean,
    /** Null takes the color of the words. */
    val lineColor: Color?,
)

/**
 * Mural: type and one picture; the classic [style] gets it too. [cardShape] is the player's own cover card, where no
 * full-bleed cover is out.
 */
internal fun muralResting(
    cardShape: Shape?,
    style: HomeStyle = HomeStyle.HOME_A,
): RestingLook =
    RestingLook(
        style = style,
        panelShape = cardShape,
        panelShadow = 0.dp,
        titleSize = 66f,
        titleWeight = FontWeight.Black,
        titleSpacing = -0.06f,
        titleLine = 0.96f,
        artistSize = 28f,
        factSize = 18f,
        titleGap = 9.dp,
        line = 4.dp,
        lineRound = true,
        lineColor = null,
    )

/** Slate: the cover is a square panel with its shadow, and the progress the thin red line of its bar. */
internal fun slateResting(accent: Color): RestingLook =
    RestingLook(
        style = HomeStyle.HOME_B,
        panelShape = RoundedCornerShape(2.dp),
        panelShadow = 24.dp,
        titleSize = 52f,
        titleWeight = FontWeight.Bold,
        titleSpacing = -0.05f,
        titleLine = 1.04f,
        artistSize = 24f,
        factSize = 16f,
        titleGap = 7.dp,
        line = 3.dp,
        lineRound = false,
        lineColor = accent,
    )

internal const val TITLE_MIN = 26f
private const val TITLE_LINES = 2
private const val WORDS_MAX_FONT_SCALE = 1.3f
private const val WORDS_LINE = 1.25f

/** What the poster last showed while it rested. */
private class ShownSong(
    var words: RestingWords,
) {
    var progress = 0f
    var left: Long? = null
}

/** Fills the whole window, over the player. [coverInset] and [deckInset] as in [restingFrame]. */
@Composable
internal fun RestingPoster(
    state: RestingPosterState,
    look: RestingLook,
    words: RestingWords,
    contentColor: Color,
    coverInset: Dp,
    deckInset: Dp,
    songProgress: () -> Float,
    secondsLeft: () -> Long?,
) {
    val last = remember { ShownSong(words) }
    // While it leaves, the poster keeps the song it showed, with its progress; the controls already name the new one.
    if (state.restsOn(words.key)) last.words = words
    val shown = last.words
    val shownProgress = {
        if (state.restsOn(words.key)) last.progress = songProgress()
        last.progress
    }
    val shownLeft = {
        if (state.restsOn(words.key)) last.left = secondsLeft()
        last.left
    }
    val wakeLabel = stringResource(Res.string.metroloop_show_controls)
    // A tool that presses things for someone finds one action here, should the poster ever be up while it is on.
    val wake =
        if (state.resting) {
            Modifier.semantics(mergeDescendants = true) {
                onClick(wakeLabel) {
                    state.touched()
                    true
                }
            }
        } else {
            Modifier
        }
    val touch =
        if (state.blocksTouch) {
            Modifier.pointerInput(state) {
                awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
            }
        } else {
            Modifier
        }
    BoxWithConstraints(Modifier.fillMaxSize().then(wake).then(touch)) {
        val visible by remember(state) { derivedStateOf { state.progress.value > 0f } }
        if (!visible) return@BoxWithConstraints
        val frame = restingFrame(maxWidth, maxHeight, coverInset, deckInset)
        val drifting =
            Modifier.graphicsLayer {
                alpha = restingPosterAlpha(state.progress.value)
                translationX =
                    state.drift.x.dp
                        .toPx()
                translationY =
                    state.drift.y.dp
                        .toPx()
            }
        Box(Modifier.fillMaxSize().then(drifting)) {
            if (look.panelShape != null && shown.coverUrl != null) {
                CrossfadeArtwork(
                    currentUrl = shown.coverUrl,
                    nextUrl = null,
                    progress = { 0f },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    animate = false,
                    modifier =
                        Modifier
                            .offset(frame.panelStart, frame.panelTop)
                            .size(frame.panelSize)
                            .shadow(look.panelShadow, look.panelShape)
                            .clip(look.panelShape),
                )
            }
            PosterWords(look, shown, frame, contentColor, shownProgress, shownLeft)
        }
    }
}

@Composable
private fun PosterWords(
    look: RestingLook,
    words: RestingWords,
    frame: RestingFrame,
    contentColor: Color,
    songProgress: () -> Float,
    secondsLeft: () -> Long?,
) {
    val density = LocalDensity.current
    val font = homeFontFamily()
    val titleFont = homeTitleFamily(look.style)
    val artistFont = if (styleType(look.style).isTitle(look.artistSize, FontWeight.Medium)) titleFont else font
    val titleSpacing = homeTitleSpacing(look.style, look.titleSpacing)
    // The small words follow the font size up to a point; the title is as large as fits, whatever the font size is.
    val growth = density.fontScale.coerceIn(1f, WORDS_MAX_FONT_SCALE) * frame.scale
    val artistColor = contentColor.copy(alpha = 0.9f)
    val artist = posterStyle(artistFont, look.artistSize * growth, FontWeight.Medium, -0.01f, 1.2f, density, artistColor)
    val fact = posterStyle(font, look.factSize * growth, FontWeight.Medium, 0f, 1.2f, density, contentColor.copy(alpha = 0.85f))
    val titleGap = look.titleGap * frame.scale
    val lineGap = 26.dp * frame.scale
    val below =
        (if (words.artist.isEmpty()) 0.dp else titleGap + (look.artistSize * growth * WORDS_LINE).dp) +
            (if (words.timed) lineGap + look.line + 8.dp + (look.factSize * growth * WORDS_LINE).dp else 0.dp)
    val measurer = rememberTextMeasurer()
    val title =
        remember(words.title, look, frame, below, titleFont, density) {
            // Heading: Android makes the two lines about as long as each other, so no short word stands alone.
            fun style(size: Float) =
                posterStyle(titleFont, size, look.titleWeight, titleSpacing, look.titleLine, density, Color.Unspecified)
                    .copy(lineBreak = LineBreak.Heading)
            val width = with(density) { frame.textWidth.roundToPx() }
            val room = with(density) { (frame.textHeight - below).toPx() }
            style(posterTitleSize(words.title, look.titleSize * frame.scale, width, room, measurer, ::style))
        }
    Column(
        modifier = Modifier.offset(x = frame.textStart).width(frame.textWidth).fillMaxSize(),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(words.title, color = contentColor, style = title, maxLines = TITLE_LINES, overflow = TextOverflow.Ellipsis)
        if (words.artist.isNotEmpty()) {
            Spacer(Modifier.height(titleGap))
            Text(words.artist, style = artist, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (words.timed) {
            Spacer(Modifier.height(lineGap))
            PosterLine(look, contentColor, songProgress)
            Spacer(Modifier.height(8.dp))
            val left = secondsLeft()?.let { formatDuration(it * 1000L) }
            if (left != null) Text(stringResource(Res.string.metroloop_time_left, left), style = fact, maxLines = 1)
        }
    }
}

/** The largest title from [max] dp down that stands in [width] and [room] px on two lines without a break inside a word. */
internal fun posterTitleSize(
    title: String,
    max: Float,
    width: Int,
    room: Float,
    measurer: TextMeasurer,
    style: (Float) -> TextStyle,
): Float =
    fitTextSize(max, TITLE_MIN, 1f) { size ->
        val laid = measurer.measure(title, style(size), maxLines = TITLE_LINES, constraints = Constraints(maxWidth = width))
        !laid.hasVisualOverflow && laid.size.height <= room && (0 until laid.lineCount).none { breaksAWord(title, laid.getLineEnd(it)) }
    }

@Composable
private fun PosterLine(
    look: RestingLook,
    contentColor: Color,
    songProgress: () -> Float,
) {
    val played = look.lineColor ?: contentColor
    Spacer(
        Modifier.fillMaxWidth().height(look.line).drawBehind {
            val round = if (look.lineRound) CornerRadius(size.height / 2f) else CornerRadius.Zero
            val width = size.width * songProgress().coerceIn(0f, 1f)
            val start = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
            drawRoundRect(contentColor.copy(alpha = 0.25f), cornerRadius = round)
            drawRoundRect(played, topLeft = Offset(start, 0f), size = Size(width, size.height), cornerRadius = round)
        },
    )
}

/** [size] is in dp: the poster decides itself how far the phone's font size reaches. */
private fun posterStyle(
    font: FontFamily?,
    size: Float,
    weight: FontWeight,
    spacing: Float,
    line: Float,
    density: Density,
    color: Color,
): TextStyle {
    val sp = with(density) { size.dp.toSp() }
    return TextStyle(
        fontFamily = font,
        fontSize = sp,
        fontWeight = weight,
        letterSpacing = spacing.em,
        lineHeight = line.em,
        color = color,
    )
}
