/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0.
 */

package com.metrolist.shared.ui.metroloop.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album_art
import com.metrolist.shared.generated.resources.unknown
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.CrossfadeArtwork
import com.metrolist.shared.ui.components.LocalPlayerAdaptiveBackdrop
import com.metrolist.shared.ui.components.PlayerControlColors
import com.metrolist.shared.ui.components.rememberTrackMarquee
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.a.homeABackground
import com.metrolist.shared.ui.metroloop.home.b.HomeBRoom
import com.metrolist.shared.ui.metroloop.home.b.drawHomeBSidewaysWall
import com.metrolist.shared.ui.metroloop.home.b.homeBShadow
import com.metrolist.shared.ui.metroloop.home.b.rememberCoverColour
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.home.mixSrgb
import com.metrolist.shared.ui.metroloop.home.muralTop
import com.metrolist.shared.ui.metroloop.home.rememberHomeLook
import com.metrolist.shared.ui.metroloop.home.toColorScheme
import com.metrolist.shared.ui.metroloop.immersive.ArtworkContent
import com.metrolist.shared.ui.metroloop.immersive.rememberArtworkContent
import com.metrolist.shared.ui.metroloop.library.onSheet
import com.metrolist.shared.ui.player.LocalPlayerContentActive
import com.metrolist.shared.ui.player.PlayerArtistLine
import com.metrolist.shared.ui.player.PlayerArtworkCrossfade
import com.metrolist.shared.viewmodels.PlayerViewModel
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/*
 * T166: the upright player with Immersive artwork off, in Mural and Slate. The rules are in StyleCoverPlan.kt. The cover is
 * still drawn by the song-change transition inside Metrolist's swipe box; this file gives it a frame of its own shape, puts the
 * card or the sheets of paper and the song's name around it, and draws the style's page behind it all.
 */

private val MuralCoverCorner = 20.dp
private val MuralCardCorner = 32.dp
private val MuralCardPadding = 12.dp
private val PaperCorner = 2.dp
private val PaperLift = 14.dp

/** Where cover, card and name meet: the cover is laid out after the name, and the card is drawn after both. */
@Stable
internal class StyleCoverState {
    /** The cover on screen now; it changes when a song change reveals the next one. Null while no cover is composed. */
    var visibleUrl by mutableStateOf<String?>(null)

    /** The cover's size in pixels. */
    var frame by mutableStateOf(Size.Zero)
    var boxHeight by mutableIntStateOf(0)
    var nameHeight by mutableIntStateOf(0)

    /** The last cover color that was read, so the card never flashes grey while the next one loads. */
    var color by mutableStateOf<Color?>(null)
}

/** The look of the cover for this moment, or null where the player keeps its own. */
@Immutable
internal class StyleCover(
    val kind: StyleCoverKind,
    val look: HomeLook,
    /** The cover's color, null until one has been read. */
    val coverColor: Color?,
    /** Text and controls take the style's own colors, see [styleCoverPageColors]. */
    val pageColors: Boolean,
    val motionEnabled: Boolean,
    val state: StyleCoverState,
) {
    val slate: Boolean get() = look.style == HomeStyle.HOME_B
    val shape: Shape get() = if (slate) RectangleShape else RoundedCornerShape(MuralCoverCorner)
}

/** Resolves the cover's look, following the cover that is on screen rather than the song that is already playing. */
@Composable
internal fun rememberStyleCover(
    applies: Boolean,
    liveBackground: Boolean,
    style: MetroLoopStyle,
    artworkUrl: String?,
): StyleCover? {
    val state = remember { StyleCoverState() }
    if (!applies) return null
    val shownUrl = if (artworkUrl == null) null else state.visibleUrl ?: artworkUrl
    // Read ahead of the change, so the card turns together with the cover.
    if (artworkUrl != null) rememberCoverColour(artworkUrl, Color.Unspecified)
    val read = if (shownUrl == null) null else rememberCoverColour(shownUrl, Color.Unspecified).takeIf { it != Color.Unspecified }
    LaunchedEffect(read, shownUrl == null) { if (read != null || shownUrl == null) state.color = read }
    val coverColor = read ?: state.color.takeIf { shownUrl != null }
    val look = rememberHomeLook(lookShown = true, cover = coverColor) ?: return null
    val kind = styleCoverKind(look.style, liveBackground, style.style.backgroundLook)
    val pageColors = styleCoverPageColors(liveBackground, style.style.backgroundLook)
    return remember(kind, look, coverColor, pageColors, style.motionEnabled) {
        StyleCover(kind, look, coverColor, pageColors, style.motionEnabled, state)
    }
}

private fun <T> StyleCover.motion(spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> = if (motionEnabled) spec else snap()

private const val COLOR_MS = 500

// region The cover

/** Mural's frame settles with a hint of a bounce, Slate's slides like a sheet of paper. */
private val MuralFrameEasing = CubicBezierEasing(0.3f, 1.25f, 0.4f, 1f)

/** Moves Slate's cover off the middle and keeps Mural's card clear of the top bar. Goes before the shared element. */
internal fun StyleCover.framePosition(): Modifier =
    when (kind) {
        StyleCoverKind.CARD -> Modifier.padding(top = 4.dp)
        StyleCoverKind.PAPER -> Modifier.offset(x = -SLATE_COVER_SHIFT_DP.dp)
        StyleCoverKind.BLUR -> Modifier
    }

/**
 * The cover's frame: as large as the room allows in the shape of the cover on screen. [squarePicture] is true while a moving
 * cover plays that is square whatever the still one is.
 */
@Composable
internal fun StyleCover.frame(
    artworkUrl: String?,
    squarePicture: Boolean,
): Modifier {
    val url = state.visibleUrl ?: artworkUrl
    val content = url?.let { rememberArtworkContent(it) }
    val aspect by animateFloatAsState(
        targetValue = if (squarePicture) 1f else coverAspect(url, content),
        animationSpec = motion(if (slate) tween(400, easing = FastOutSlowInEasing) else tween(500, easing = MuralFrameEasing)),
        label = "styleCoverAspect",
    )
    val shadow = homeBShadow(look)
    return Modifier
        .layout { measurable, constraints ->
            // A shared element in motion dictates the size.
            if (constraints.hasFixedWidth && constraints.hasFixedHeight) {
                val placeable = measurable.measure(constraints)
                return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
            val inset = if (kind == StyleCoverKind.PAPER) SLATE_COVER_INSET_DP.dp.toPx() else 0f
            val size = fitCover(constraints.maxWidth - inset, constraints.maxHeight.toFloat(), aspect)
            state.frame = size
            val placeable = measurable.measure(Constraints.fixed(size.width.toInt(), size.height.toInt()))
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }.then(
            if (slate) {
                Modifier.shadow(PaperLift, RectangleShape, clip = false, ambientColor = shadow, spotColor = shadow)
            } else {
                Modifier
            },
        ).clip(shape)
        // Two covers fading over each other are see-through; the sheets behind must not show.
        .then(if (slate) Modifier.background(look.panel) else Modifier)
}

/** The same frame for the cover beside this one, seen while a swipe pulls it in. */
@Composable
internal fun StyleCover.neighbourFrame(url: String?): Modifier {
    val aspect = coverAspect(url, url?.let { rememberArtworkContent(it) })
    return Modifier.layout { measurable, constraints ->
        val inset = if (kind == StyleCoverKind.PAPER) SLATE_COVER_INSET_DP.dp.toPx() else 0f
        val size = fitCover(constraints.maxWidth - inset, constraints.maxHeight.toFloat(), aspect)
        val placeable = measurable.measure(Constraints.fixed(size.width.toInt(), size.height.toInt()))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

/** One cover, whole and in its own shape, without a video picture's black bars. */
@Composable
internal fun StyleCoverPane(
    url: String?,
    shape: Shape,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    if (url == null) {
        StyleCoverMissing(modifier.clip(shape))
        return
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        val content = rememberArtworkContent(url)
        val aspect = coverAspect(url, content)
        Box(
            Modifier
                .layout { measurable, constraints ->
                    val room = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
                    val fitted = fitCover(room.width, room.height, aspect)
                    // A pixel of rounding is not a different shape.
                    val fills = room.width - fitted.width <= ROUNDING_PX && room.height - fitted.height <= ROUNDING_PX
                    val size = if (fills) room else fitted
                    val placeable = measurable.measure(Constraints.fixed(size.width.toInt(), size.height.toInt()))
                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                }.clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            CrossfadeArtwork(
                animate = LocalPlayerContentActive.current,
                currentUrl = url,
                nextUrl = null,
                progress = { 0f },
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize().withoutBars(content),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

private const val ROUNDING_PX = 3f

/** Lays the whole image out larger than its box, so that only the picture between the black bars is inside it. */
private fun Modifier.withoutBars(content: ArtworkContent?): Modifier =
    if (content == null || content.isFull) {
        this
    } else {
        clipToBounds().layout { measurable, constraints ->
            val width = constraints.maxWidth / (content.right - content.left)
            val height = constraints.maxHeight / (content.bottom - content.top)
            val placeable = measurable.measure(Constraints.fixed(width.roundToInt(), height.roundToInt()))
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeable.place(-(width * content.left).roundToInt(), -(height * content.top).roundToInt())
            }
        }
    }

/** Metrolist's plain cross-fade with whole covers, for the Metrolist song change and for motion off. */
@Composable
internal fun StyleCover.MetrolistPanes(
    artworkUrl: String?,
    crossfade: PlayerArtworkCrossfade,
) {
    val description = stringResource(Res.string.album_art)
    LaunchedEffect(artworkUrl) { state.visibleUrl = artworkUrl }
    val next = crossfade.nextArtworkUrl
    StyleCoverPane(
        url = artworkUrl,
        shape = shape,
        modifier =
            Modifier.fillMaxSize().graphicsLayer {
                alpha = if (next == null) 1f else 1f - crossfade.progressProvider().coerceIn(0f, 1f)
            },
        contentDescription = description,
    )
    if (next != null) {
        StyleCoverPane(next, shape, Modifier.fillMaxSize().graphicsLayer { alpha = crossfade.progressProvider().coerceIn(0f, 1f) })
    }
}

/** What stands in the frame when a song has no cover: a quiet field with a note. */
@Composable
private fun StyleCoverMissing(modifier: Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = MetrolistIcons.Outlined.MusicNote,
            contentDescription = stringResource(Res.string.album_art),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(72.dp),
        )
    }
}

/** Forgets the cover on screen when the frame leaves, so a song that changed meanwhile does not come back in its shape. */
@Composable
internal fun StyleCover.ForgetWhenGone() {
    DisposableEffect(state) { onDispose { state.visibleUrl = null } }
}

// endregion

// region The name

/** The room each look leaves for the name; more when the text is larger. */
private val StyleCoverKind.nameHeight: Dp
    get() =
        when (this) {
            StyleCoverKind.CARD -> 92.dp
            StyleCoverKind.PAPER -> 84.dp
            StyleCoverKind.BLUR -> 78.dp
        }

/** The height the name takes, for a neighbour that has to leave it free. */
@Composable
internal fun StyleCover?.nameRoom(): Dp =
    if (this == null) 0.dp else maxOf(kind.nameHeight, with(LocalDensity.current) { state.nameHeight.toDp() })

private val NoCoverCard = Color(0xFF55585E)

/** Card and sheets reach under the cover, so they are drawn behind it; the name on them is not covered. */
@Composable
internal fun StyleCover.Name(
    song: PlayerViewModel.SongUiModel?,
    scene: MetroLoopScene,
    textColor: Color,
    /** How far the cover is moved while no lyric line shows. */
    shift: () -> Float,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    actions: @Composable () -> Unit,
) {
    val cardColor by animateColorAsState(
        targetValue = muralCardColor(coverColor ?: NoCoverCard, look.background),
        animationSpec = motion(tween(COLOR_MS)),
        label = "muralCard",
    )
    val sheet = remember(look) { look.onSheet() }
    val titleColor =
        when (kind) {
            StyleCoverKind.CARD -> Color.White
            StyleCoverKind.PAPER -> sheet.ink
            StyleCoverKind.BLUR -> textColor
        }
    val artistColor =
        when (kind) {
            StyleCoverKind.CARD -> Color.White.copy(alpha = 0.87f)
            StyleCoverKind.PAPER -> sheet.inkSoft
            StyleCoverKind.BLUR -> look.inkSoft
        }
    val plates =
        when (kind) {
            StyleCoverKind.CARD -> Modifier.muralCardBehind(state) { cardColor }
            StyleCoverKind.PAPER -> Modifier.slateSheetsBehind(state, look, LocalLayoutDirection.current == LayoutDirection.Rtl)
            StyleCoverKind.BLUR -> Modifier
        }
    val edges =
        when (kind) {
            StyleCoverKind.CARD -> Modifier.padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            StyleCoverKind.PAPER -> Modifier.padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
            StyleCoverKind.BLUR -> Modifier.padding(vertical = 4.dp)
        }
    Box(
        modifier =
            Modifier
                .zIndex(-1f)
                .fillMaxWidth()
                .onSizeChanged { state.nameHeight = it.height }
                .graphicsLayer {
                    // While a video gets ready its surface makes the swipe box taller than the cover.
                    val gap = if (kind == StyleCoverKind.BLUR) 0f else (state.boxHeight - state.frame.height - 4.dp.toPx()) / 2f
                    translationY = shift() - if (gap > ROUNDING_PX) gap else 0f
                }.then(plates),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = kind.nameHeight).then(edges),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NameLines(song, scene, titleColor, artistColor, onNavigateToAlbum, onNavigateToArtist, Modifier.weight(1f))
            Box(Modifier.padding(start = 12.dp)) {
                when (kind) {
                    StyleCoverKind.CARD -> OnPlate(remember(look, cardColor) { look.onCard(cardColor) }, actions)
                    StyleCoverKind.PAPER -> OnPlate(sheet, actions)
                    StyleCoverKind.BLUR -> actions()
                }
            }
        }
    }
}

internal fun HomeLook.onCard(card: Color): HomeLook =
    copy(
        isDark = true,
        background = card,
        backgroundTop = card,
        wallLight = card,
        floor = card,
        deep = card,
        ink = Color.White,
        inkSoft = Color.White,
        accent = Color.White,
    )

/** A button on [plate]: a light veil of the ink on it, and the icon in the ink. The app draws the veil at half strength on dark. */
internal fun plateScheme(
    plate: HomeLook,
    base: ColorScheme,
): ColorScheme =
    plate.toColorScheme(base).copy(
        secondaryContainer = mixSrgb(plate.ink, plate.background, if (plate.isDark) 2f * PLATE_BUTTON_VEIL else PLATE_BUTTON_VEIL),
        onSecondaryContainer = plate.ink,
    )

private const val PLATE_BUTTON_VEIL = 0.13f

/** Buttons on a card or sheet take the colors that read there, whatever is behind the player. */
@Composable
private fun OnPlate(
    plate: HomeLook,
    content: @Composable () -> Unit,
) {
    val base = MaterialTheme.colorScheme
    PlayerControlColors(
        LocalPlayerAdaptiveBackdrop provides false,
        darkBackdrop = plate.isDark,
        colorScheme = remember(plate, base) { plateScheme(plate, base) },
        content = content,
    )
}

@Composable
private fun StyleCover.NameLines(
    song: PlayerViewModel.SongUiModel?,
    scene: MetroLoopScene,
    titleColor: Color,
    artistColor: Color,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    modifier: Modifier,
) {
    val family = homeTitleFamily(look.style)
    val titleStyle =
        remember(family, slate) {
            TextStyle(
                fontFamily = family,
                fontWeight = if (slate) FontWeight.Normal else FontWeight.ExtraBold,
                letterSpacing = homeTitleSpacing(look.style, if (slate) -0.03f else -0.04f).em,
                lineHeight = 1.16.em,
            )
        }
    val artistStyle = TextStyle(fontFamily = homeFontFamily(), fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 1.35.em)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val room = maxWidth.value
        AnimatedContent(
            targetState = song?.id,
            transitionSpec = {
                metroLoopTitleTransition(scene) ?: (fadeIn() togetherWith fadeOut()).using(SizeTransform(clip = false))
            },
            contentAlignment = Alignment.CenterStart,
            label = "styleCoverName",
        ) { shownId ->
            // As in the player's own title: the id is animated, the details may change under it.
            val last = remember { arrayOf(song) }
            if (shownId == song?.id) last[0] = song
            val shown = last[0]
            val title = shown?.title ?: stringResource(Res.string.unknown)
            val size =
                remember(title, titleStyle, room, density) {
                    val measuredStyle = titleStyle.copy(fontSize = with(density) { MEASURED_DP.dp.toSp() })
                    val measured = measurer.measure(title, measuredStyle, softWrap = false, maxLines = 1)
                    val widthPerDp =
                        with(density) {
                            measured.size.width
                                .toDp()
                                .value
                        } / MEASURED_DP
                    with(density) { styleTitleDp(if (slate) 38f else 40f, density.fontScale, widthPerDp, room).dp.toSp() }
                }
            Column(modifier = scene.titleBlurIn(shown?.id)) {
                Text(
                    text = title,
                    style = titleStyle.copy(fontSize = size),
                    color = titleColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier =
                        Modifier
                            .clickable(enabled = shown?.albumId != null) { shown?.albumId?.let(onNavigateToAlbum) }
                            .then(
                                shown?.let {
                                    rememberTrackMarquee(
                                        trackId = it.id,
                                        enabled = LocalPlayerContentActive.current,
                                        initialDelayMillis = 3000L,
                                    )
                                } ?: Modifier,
                            ),
                )
                PlayerArtistLine(
                    artists = shown?.artists,
                    isExplicit = shown?.isExplicit == true,
                    onNavigateToArtist = onNavigateToArtist,
                    iterations = if (LocalPlayerContentActive.current) 1 else 0,
                    style = artistStyle,
                    color = artistColor,
                )
            }
        }
    }
}

private const val MEASURED_DP = 40f

private fun Modifier.muralCardBehind(
    state: StyleCoverState,
    color: () -> Color,
): Modifier =
    drawWithCache {
        val corner = CornerRadius(MuralCardCorner.toPx())
        val padding = MuralCardPadding.toPx()
        onDrawBehind {
            val card = muralCard(state.frame, size, padding)
            drawRoundRect(color(), card.topLeft, card.size, corner)
        }
    }

/** Two sheets with the style's shadow, each in a layer of its own because they overlap. */
private fun Modifier.slateSheetsBehind(
    state: StyleCoverState,
    look: HomeLook,
    rtl: Boolean,
): Modifier =
    drawWithCache {
        val back = obtainGraphicsLayer()
        val front = obtainGraphicsLayer()
        val shadow = homeBShadow(look)

        fun GraphicsLayer.sheet(
            area: Rect,
            color: Color,
        ) {
            record(size = IntSize(area.width.roundToInt().coerceAtLeast(1), area.height.roundToInt().coerceAtLeast(1))) { drawRect(color) }
            topLeft = IntOffset(area.left.roundToInt(), area.top.roundToInt())
            setRoundRectOutline(cornerRadius = PaperCorner.toPx())
            clip = true
            shadowElevation = PaperLift.toPx()
            ambientShadowColor = shadow
            spotShadowColor = shadow
        }
        // Read here and not while drawing, so a new size gets fresh layers and the old shadows go.
        val frame = state.frame
        val offCenter = SLATE_COVER_SHIFT_DP.dp.toPx() * if (rtl) 1f else -1f
        val sheets = slateSheets(frame, (size.width - frame.width) / 2f + offCenter, size, density, rtl)
        back.sheet(sheets.back, look.panelDark)
        front.sheet(sheets.front, look.panel)
        onDrawBehind {
            drawLayer(back)
            drawLayer(front)
        }
    }

// endregion

// region The page

/** The style's own page behind the player, as on Home: Mural's tint from the cover, Slate's wall and floor. */
@Composable
internal fun StyleCover.Page() {
    val density = LocalDensity.current.density
    if (slate) {
        val wall by pageColor(look.background)
        val light by pageColor(look.wallLight)
        val floor by pageColor(look.floor)
        val deep by pageColor(look.deep)
        Canvas(Modifier.fillMaxSize()) {
            val area = IntSize(size.width.roundToInt(), size.height.roundToInt())
            drawHomeBSidewaysWall(HomeBRoom(wall, light, floor, deep), area, Offset.Zero)
        }
    } else {
        val top = pageColor(coverColor?.let { muralTop(look, it) } ?: look.backgroundTop)
        Box(Modifier.fillMaxSize().homeABackground(look, { top.value }, density))
    }
}

@Composable
private fun StyleCover.pageColor(color: Color) = animateColorAsState(color, motion(tween(COLOR_MS)), label = "styleCoverPage")

/** The page's color over Mist, so that text in the style's colors reads on any cover; even while the lyrics are open. */
@Composable
internal fun StyleCover.MistPage(lyricsOpen: Boolean) {
    val wash = remember(slate, look.isDark) { mistWash(slate, look.isDark) }
    val color by pageColor(
        if (slate && look.isDark) {
            look.floor
        } else if (slate) {
            look.deep
        } else {
            look.background
        },
    )
    val even by animateFloatAsState(if (lyricsOpen) 1f else 0f, motion(tween(400)), label = "mistWash")
    Canvas(Modifier.fillMaxSize()) {
        val strongest = maxOf(wash.top, wash.bottom)

        fun at(alpha: Float) = color.copy(alpha = alpha + (strongest - alpha) * even)
        val height = size.height.coerceAtLeast(1f)
        val topEnd = (104.dp.toPx() / height).coerceIn(0f, 0.3f)
        val bottomStart = (1f - 350.dp.toPx() / height).coerceIn(topEnd + 0.2f, 1f)
        val middleStart = (190.dp.toPx() / height).coerceIn(topEnd, bottomStart)
        val middleEnd = (1f - 430.dp.toPx() / height).coerceIn(middleStart, bottomStart)
        drawRect(
            Brush.verticalGradient(
                0f to at(wash.top),
                topEnd to at(wash.top),
                middleStart to at(wash.middle),
                middleEnd to at(wash.middle),
                bottomStart to at(wash.bottom),
                1f to at(wash.bottom),
            ),
        )
    }
}

// endregion

// region The row under the cover

/** How far the lyrics view is on its way out of the player's side margins, so the card is not cut while it fades. */
private val PlayerSideMargin = 24.dp

/** Lets the switching cover and lyrics reach the screen's edges; [insideBleed] gives the content its margins back. */
internal fun Modifier.bleedToEdges(): Modifier =
    layout { measurable, constraints ->
        val margin = PlayerSideMargin.roundToPx()
        val wide = constraints.maxWidth + 2 * margin
        val placeable = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
        layout(constraints.maxWidth, placeable.height) { placeable.place(-margin, 0) }
    }

internal fun Modifier.insideBleed(): Modifier = padding(horizontal = PlayerSideMargin)

/** The player's own title row and the space above it: gone while the name stands on the cover, back with the lyrics. */
@Composable
internal fun StyleCover?.titleRow(nameOnCover: Boolean): Modifier {
    if (this == null) return Modifier
    val shown by animateFloatAsState(if (nameOnCover) 0f else 1f, motion(tween(400, easing = FastOutSlowInEasing)), label = "titleRow")
    return Modifier
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val height = (placeable.height * shown).roundToInt()
            // Held at its lower edge, so the row fades in where it stays and nothing is cut.
            layout(placeable.width, height) { if (shown > 0f) placeable.place(0, height - placeable.height) }
        }.graphicsLayer { alpha = shown }
}

// endregion
