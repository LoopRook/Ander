/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T143: the line at the bottom of the story that names the playing song and opens its menu, and how the pages make room for it.
 */

package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_recap_now_playing
import com.metrolist.shared.generated.resources.metroloop_recap_now_playing_song
import com.metrolist.shared.generated.resources.metroloop_recap_paused
import com.metrolist.shared.generated.resources.metroloop_recap_paused_by
import com.metrolist.shared.generated.resources.metroloop_recap_paused_song
import com.metrolist.shared.generated.resources.now_playing
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.mobile.MobilePlaylistActions
import com.metrolist.shared.ui.mobile.rememberMobilePlaylistWorkflow
import org.jetbrains.compose.resources.stringResource

/** Opens the app's menu for the song and tells the story what is done there. */
typealias RecapSongMenu = (song: SongItem, story: RecapMenuStory) -> Unit

/** What the story that waits under the menu needs to know. */
interface RecapMenuStory {
    /** The menu is gone. [goOn] is false when the user leaves the story from it; what they chose has to be started before. */
    fun menuClosed(goOn: Boolean)

    /** Runs [add], which puts a song into the user's own queue. */
    fun addToQueue(add: () -> Unit)

    /** The phone's share sheet opened. The story waits until the user is back, whether the menu is still open or not. */
    fun shareSheetOpened()
}

/** What the line shows and does. */
internal class RecapNowPlaying(
    val song: SongItem,
    /** T148: the line stays while the music is paused, and says so. */
    val paused: Boolean = false,
    val openMenu: () -> Unit,
)

internal const val LINE_IN_MS = 260

private const val LINE_HEIGHT = 56f
private const val LINE_SIDE = 12f
private const val LINE_BELOW = 10f
private const val LINE_ABOVE = 8f

/** What a finger needs, whatever the screen's width. */
private val LEAST_TOUCH = 48.dp

internal val MuralLineFill = Color.White
internal val LineInk = Color(0xFF141416)
internal val LineSoft = Color(0xFF55565A)
private val MuralLineShape = RoundedCornerShape(28.dp)
private val SlateLineShape = RoundedCornerShape(2.dp)

private fun lineHeight(sizes: RecapSizes): Dp = maxOf(sizes.dp(LINE_HEIGHT), LEAST_TOUCH)

/** From the end of a page's content to the navigation bar. */
private fun lineRoom(sizes: RecapSizes): Dp = lineHeight(sizes) + sizes.dp(LINE_BELOW + LINE_ABOVE)

// ---- the pages' room ----

/** A page is made no smaller than this; what still does not fit is scrolled to. */
private const val LEAST_FIT = 0.86f

/** How far a page's bands and covers run on past its sides, in design units, so a smaller page still reaches the screen's edges. */
internal const val PAGE_BESIDE = 34f

/** Where the content of the longest pages ends, and how much further the personality's text reaches in the largest size. */
private const val CONTENT_END = 812f
private const val PERSONALITY_MORE = 60f
private const val LARGEST_GROWTH = 0.3f
private val FADE_OUT_OVER = 24.dp

internal fun recapPageEnd(
    chapter: RecapChapter,
    sizes: RecapSizes,
): Float = if (chapter == RecapChapter.PERSONALITY) CONTENT_END + PERSONALITY_MORE * (sizes.growth - 1f) / LARGEST_GROWTH else CONTENT_END

/** How large a page is drawn so that [content] fits [room], both under the header. */
internal fun recapFit(
    room: Dp,
    content: Dp,
): Float = (room / content).coerceIn(LEAST_FIT, 1f)

/**
 * The height of a page, [viewport] or more. As the line comes in ([lineIn] from 0 to 1) the page gets smaller towards its
 * header, so that its content ends above the line. A page that is still too long scrolls that far.
 */
internal fun Modifier.aboveLine(
    sizes: RecapSizes,
    viewport: Dp,
    shift: Dp,
    foot: Dp,
    end: Float,
    lineIn: () -> Float,
): Modifier {
    val header = shift + sizes.dp(HEADER_END)
    val smallest = recapFit(viewport - header - foot - lineRoom(sizes), sizes.dp(CONTENT_END - HEADER_END))
    return layout { measurable, constraints ->
        val line = lineIn()
        val fit = lerp(1f, smallest, line)
        val content = sizes.dp(lerp(PAGE_HEIGHT, end, line) - HEADER_END) * fit
        val height = maxOf(viewport, header + content + foot + lineRoom(sizes) * line).roundToPx()
        val page = measurable.measure(Constraints.fixed(constraints.maxWidth, maxOf(viewport, sizes.dp(end) + shift + foot).roundToPx()))
        layout(page.width, height) {
            page.placeWithLayer(0, 0) {
                scaleX = fit
                scaleY = fit
                transformOrigin = TransformOrigin(0.5f, header.toPx() / page.height.coerceAtLeast(1))
            }
        }
    }
}

/**
 * Where there is more of the page to scroll to, it fades out above the line instead of running under it. [strength], from 0 to 1,
 * is given the height of the fade in pixels.
 */
internal fun Modifier.fadeAboveLine(
    sizes: RecapSizes,
    foot: Dp,
    strength: (over: Float) -> Float,
): Modifier =
    graphicsLayer {
        compositingStrategy = if (strength(FADE_OUT_OVER.toPx()) > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }.drawWithContent {
        drawContent()
        val over = FADE_OUT_OVER.toPx()
        val by = strength(over)
        if (by <= 0f) return@drawWithContent
        val gone = size.height - (foot + lineRoom(sizes)).toPx()
        val from = gone - over
        drawRect(
            Brush.verticalGradient(listOf(Color.Black, Color.Black.copy(alpha = 1f - by)), startY = from, endY = gone),
            topLeft = Offset(0f, from),
            size = Size(size.width, size.height - from),
            blendMode = BlendMode.DstIn,
        )
    }

// ---- the line ----

/** "Now playing", the song and its artist. It stands over the pages, so a tap on it never turns one. */
@Composable
internal fun RecapNowPlayingLine(
    /** Null while there is no music; the line then goes away. */
    nowPlaying: RecapNowPlaying?,
    look: HomeLook,
    slate: Boolean,
    sizes: RecapSizes,
    animationsOn: Boolean,
    /** The navigation bar's height. */
    foot: Dp,
    modifier: Modifier = Modifier,
) {
    // What it said last, while it goes.
    var last by remember { mutableStateOf(nowPlaying) }
    if (nowPlaying != null) last = nowPlaying
    AnimatedVisibility(
        visible = nowPlaying != null,
        modifier = modifier,
        enter = if (animationsOn) fadeIn(tween(LINE_IN_MS)) + slideInVertically(tween(LINE_IN_MS)) { it / 2 } else EnterTransition.None,
        exit = if (animationsOn) fadeOut(tween(LINE_IN_MS)) + slideOutVertically(tween(LINE_IN_MS)) { it / 2 } else ExitTransition.None,
    ) {
        last?.let {
            // A tap that just misses the line is not a tap on the page.
            Box(
                Modifier
                    .then(if (nowPlaying != null) Modifier.pointerInput(Unit) { detectTapGestures {} } else Modifier)
                    .padding(top = sizes.dp(LINE_ABOVE), bottom = foot),
            ) { Line(it, nowPlaying != null, look, slate, sizes) }
        }
    }
}

@Composable
private fun Line(
    nowPlaying: RecapNowPlaying,
    enabled: Boolean,
    look: HomeLook,
    slate: Boolean,
    sizes: RecapSizes,
) {
    val song = SongMetadataState.displayed(nowPlaying.song)
    val artists = song.artists.joinToString { it.displayName }
    val label =
        if (artists.isBlank()) {
            stringResource(
                if (nowPlaying.paused) Res.string.metroloop_recap_paused_song else Res.string.metroloop_recap_now_playing_song,
                song.title,
            )
        } else {
            stringResource(
                if (nowPlaying.paused) Res.string.metroloop_recap_paused_by else Res.string.metroloop_recap_now_playing,
                song.title,
                artists,
            )
        }
    val shape = if (slate) SlateLineShape else MuralLineShape
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        Modifier
            .padding(start = sizes.dp(LINE_SIDE), end = sizes.dp(LINE_SIDE), bottom = sizes.dp(LINE_BELOW))
            .fillMaxWidth()
            .height(lineHeight(sizes))
            .graphicsLayer {
                val by = if (pressed) 0.98f else 1f
                scaleX = by
                scaleY = by
            }.then(if (slate) Modifier.homeBPanel(look) else Modifier.recapShadow(10.dp, shape).background(MuralLineFill, shape))
            .clip(shape)
            .clickable(source, null, enabled, role = Role.Button, onClick = nowPlaying.openMenu)
            .semantics { contentDescription = label },
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .clearAndSetSemantics {}
                .padding(start = sizes.dp(8f), end = sizes.dp(12f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RecapCover(
                song.thumbnail,
                song.title,
                sizes,
                if (slate) RoundedCornerShape(1.dp) else CircleShape,
                LineInk.copy(alpha = 0.12f),
                LineInk,
                18f,
                Modifier.sized(sizes, 40f),
            )
            Column(Modifier.weight(1f).padding(horizontal = sizes.dp(12f))) {
                FactText(
                    stringResource(if (nowPlaying.paused) Res.string.metroloop_recap_paused else Res.string.now_playing),
                    sizes,
                    12f,
                    LineSoft,
                )
                FactText(
                    if (artists.isBlank()) song.title else "${song.title} \u00B7 $artists",
                    sizes,
                    15f,
                    LineInk,
                    weight = FontWeight.Bold,
                )
            }
            Icon(MetrolistIcons.Filled.MoreVert, null, Modifier.size(sizes.dp(24f)), tint = LineInk)
        }
    }
}

/**
 * Puts a song in a playlist, as the song menu does everywhere, and calls [closed] when the choice is made or left: the story waits
 * under the list of playlists as it does under the menu.
 */
@Composable
fun rememberRecapPlaylistPicker(
    database: MusicDatabase,
    closed: () -> Unit,
): (SongItem) -> Unit {
    val workflow = rememberMobilePlaylistWorkflow(database, rememberCoroutineScope())
    var picking by remember { mutableStateOf(false) }
    val showing = workflow.song != null || workflow.creating
    if (showing) MobilePlaylistActions(workflow, database)
    LaunchedEffect(showing) {
        if (picking && !showing) {
            picking = false
            closed()
        }
    }
    return { song ->
        picking = true
        workflow.select(song)
    }
}
