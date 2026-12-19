/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T88: Mural's web with sound, the parts under the collage: the song card (title, artist, heart, Full song), the trail of
 * artists visited, and the line that draws itself round the middle cover. The numbers are round 17's Petals (design units,
 * a 392 wide phone) less the 40 units of the removed help line.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homea_web_card_artist
import com.metrolist.shared.generated.resources.metroloop_homea_web_full_song
import com.metrolist.shared.generated.resources.metroloop_homea_web_full_song_desc
import com.metrolist.shared.generated.resources.metroloop_homea_web_full_song_on
import com.metrolist.shared.generated.resources.metroloop_homea_web_full_song_on_desc
import com.metrolist.shared.generated.resources.metroloop_homea_web_full_song_paused
import com.metrolist.shared.generated.resources.metroloop_homea_web_full_song_paused_desc
import com.metrolist.shared.generated.resources.metroloop_homea_web_like
import com.metrolist.shared.generated.resources.metroloop_homea_web_like_desc
import com.metrolist.shared.generated.resources.metroloop_homea_web_liked
import com.metrolist.shared.generated.resources.metroloop_homea_web_no_sample
import com.metrolist.shared.generated.resources.metroloop_homea_web_trail_back
import com.metrolist.shared.generated.resources.metroloop_homea_web_trail_here
import com.metrolist.shared.generated.resources.metroloop_homea_web_trail_liked
import com.metrolist.shared.generated.resources.metroloop_homea_web_trail_many
import com.metrolist.shared.generated.resources.metroloop_homea_web_trail_one
import com.metrolist.shared.generated.resources.metroloop_homea_web_unlike_desc
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.HomeBCoverImage
import com.metrolist.shared.ui.metroloop.home.b.HomeBMissingCover
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.sound.LineKind
import com.metrolist.shared.ui.metroloop.home.sound.TrailArtist
import com.metrolist.shared.ui.metroloop.home.sound.WebCardView
import com.metrolist.shared.ui.metroloop.home.sound.WebTrail
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** The card: 360 wide (16 each side), 92 tall, corner 26, text from 16 in. */
private const val CARD_SIDE = 16f
private const val CARD_CORNER = 26f
private const val CARD_PAD_X = 16f
private const val CARD_TITLE_SP = 20f
private const val CARD_ARTIST_SP = 14f
private const val CARD_STATUS_SP = 13f
private const val CARD_BAR_HEIGHT = 4f

/** Heart and Full song: both at least 48 tall; the heart column is 56 wide as in the mockup. */
private const val CARD_TARGET = 48f
private const val CARD_HEART_WIDTH = 56f
private const val CARD_HEART_ICON = 30f
private const val CARD_PILL_PAD = 14f

/** The trail: a caption of 14, then a row of 48 by 52 buttons holding 40 pictures. */
private const val TRAIL_CAPTION_SP = 14f
private const val TRAIL_ITEM_WIDTH = 48f
private const val TRAIL_ITEM_HEIGHT = 52f
private const val TRAIL_PICTURE = 40f
private const val TRAIL_RING = 3f
private const val TRAIL_NOW_RING = 2f
private val TrailLikedRing = Color(0xFFFF7A90)
private val HeartRed = Color(0xFFF2486A)

/** The line round the middle cover stands this far off its edge (the mockup's ring is 14 wider than the cover). */
private const val LINE_GAP = 7f
private const val LINE_WIDTH = 3f
private const val LINE_FAINT_ALPHA = 0.25f

/** While a clip loads the line is only a faint start: this share of the outline. */
private const val LINE_FAINT_START = 0.04f

/** A design size as dp, never under Android's 48 dp touch minimum, also on a phone narrower than the 392 design. */
private fun target(
    area: HomeASlotArea,
    design: Float,
): Dp = maxOf(area.metrics.dp(design), 48.dp)

/** What the card asks of the session. */
internal class HomeAWebCardActions(
    val openArtist: () -> Unit,
    val heart: () -> Unit,
    val fullSong: () -> Unit,
    val fullSongProgress: () -> Float,
)

/**
 * The song card. Empty and calm while a tap waits for its web. [heightUnits] is the card's height in design units (it grows
 * with large text, see petalsCardHeight). An artist with no song keeps its name and says so, with no heart and no Full song.
 */
@Composable
internal fun HomeAWebCard(
    view: WebCardView,
    look: HomeLook,
    area: HomeASlotArea,
    heightUnits: Float,
    animating: Boolean,
    actions: HomeAWebCardActions,
    modifier: Modifier = Modifier,
) {
    val widthScale = area.metrics.scale
    val corner = RoundedCornerShape(area.metrics.dp(CARD_CORNER))
    Box(
        modifier
            .fillMaxWidth()
            .height(area.metrics.dp(heightUnits))
            .clip(corner)
            .background(look.panel, corner)
            .semantics { isTraversalGroup = true },
    ) {
        if (view.hasCard) {
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = area.metrics.dp(CARD_PAD_X)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = area.metrics.dp(8f)), verticalArrangement = Arrangement.Center) {
                    // The title and the artist are one target, so the card stays low and still gives 48 dp to touch.
                    val openLabel = stringResource(Res.string.metroloop_homea_web_card_artist, view.artistName.orEmpty())
                    Column(
                        Modifier
                            .heightIn(min = target(area, CARD_TARGET))
                            .widthIn(min = target(area, CARD_TARGET))
                            .clickable(role = Role.Button, onClickLabel = openLabel, onClick = actions.openArtist),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (view.noSample) {
                            WholeWordText(
                                text = stringResource(Res.string.metroloop_homea_web_no_sample),
                                baseSp = CARD_TITLE_SP * widthScale,
                                minShare = 0.6f,
                                maxLines = 2,
                                color = look.ink,
                                fontWeight = FontWeight.Bold,
                                lineRatio = 1.15f,
                            )
                        } else {
                            WholeWordText(
                                text = view.songTitle.orEmpty(),
                                baseSp = CARD_TITLE_SP * widthScale,
                                minShare = 0.6f,
                                maxLines = 2,
                                color = look.ink,
                                fontWeight = FontWeight.Bold,
                                lineRatio = 1.15f,
                                letterSpacing = (-0.02).em,
                            )
                        }
                        WholeWordText(
                            text = view.artistName.orEmpty(),
                            baseSp = CARD_ARTIST_SP * widthScale,
                            minShare = 0.7f,
                            maxLines = 1,
                            color = look.inkSoft,
                            fontWeight = FontWeight.Normal,
                            lineRatio = 1.3f,
                        )
                    }
                    if (view.fullSongOn) {
                        WholeWordText(
                            text =
                                stringResource(
                                    if (view.fullSongPaused) {
                                        Res.string.metroloop_homea_web_full_song_paused
                                    } else {
                                        Res.string.metroloop_homea_web_full_song_on
                                    },
                                ),
                            baseSp = CARD_STATUS_SP * widthScale,
                            minShare = 0.7f,
                            maxLines = 1,
                            color = look.inkSoft,
                            fontWeight = FontWeight.Normal,
                            lineRatio = 1.2f,
                        )
                    }
                }
                if (!view.noSample) {
                    HeartButton(view, look, area, actions.heart)
                    FullSongButton(view, look, area, actions.fullSong)
                }
            }
            if (view.fullSongOn) FullSongBar(look, area, animating, actions.fullSongProgress)
        }
    }
}

/**
 * Text that is made smaller before any word is cut: from [baseSp] down to [minShare] of it until every word fits the width
 * and the text fits [maxLines]. Only below that does it end with an ellipsis. The size is measured again when the text, the
 * width or the text setting changes.
 */
@Composable
internal fun WholeWordText(
    text: String,
    baseSp: Float,
    minShare: Float,
    maxLines: Int,
    color: Color,
    fontWeight: FontWeight,
    lineRatio: Float,
    modifier: Modifier = Modifier,
    fontFamily: FontFamily = homeFontFamily(),
    // Never left unspecified: the app theme's own spacing would then be drawn but not measured.
    letterSpacing: TextUnit = 0.sp,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val widthPx = constraints.maxWidth
        val sp =
            remember(text, baseSp, minShare, maxLines, widthPx, fontFamily, fontWeight, letterSpacing) {
                if (widthPx <= 0 || widthPx == Constraints.Infinity) {
                    baseSp
                } else {
                    fitSp(baseSp, minShare) { size ->
                        val style =
                            TextStyle(
                                fontFamily = fontFamily,
                                fontWeight = fontWeight,
                                fontSize = size.sp,
                                lineHeight = (size * lineRatio).sp,
                                letterSpacing = letterSpacing,
                            )
                        val whole = measurer.measure(text, style, maxLines = maxLines, constraints = Constraints(maxWidth = widthPx))
                        !whole.didOverflowHeight &&
                            !whole.didOverflowWidth &&
                            text.split(' ', '\n').filter { it.isNotBlank() }.all {
                                measurer.measure(it, style, maxLines = 1, softWrap = false).size.width <= widthPx
                            }
                    }
                }
            }
        Text(
            text = text,
            color = color,
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontSize = sp.sp,
            lineHeight = (sp * lineRatio).sp,
            letterSpacing = letterSpacing,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HeartButton(
    view: WebCardView,
    look: HomeLook,
    area: HomeASlotArea,
    onClick: () -> Unit,
) {
    val label = stringResource(if (view.liked) Res.string.metroloop_homea_web_liked else Res.string.metroloop_homea_web_like)
    val desc = stringResource(if (view.liked) Res.string.metroloop_homea_web_unlike_desc else Res.string.metroloop_homea_web_like_desc)
    val ink = look.ink
    Column(
        Modifier
            .widthIn(min = target(area, CARD_HEART_WIDTH))
            .heightIn(min = target(area, CARD_TARGET))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = desc
                selected = view.liked
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(area.metrics.dp(CARD_HEART_ICON))
                .drawBehind { drawHeart(if (view.liked) HeartRed else ink, view.liked) },
        )
        Text(
            text = label,
            modifier = Modifier.clearAndSetSemantics { },
            color = ink,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Medium,
            fontSize = (13f * area.metrics.scale).sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun FullSongButton(
    view: WebCardView,
    look: HomeLook,
    area: HomeASlotArea,
    onClick: () -> Unit,
) {
    val name = view.artistName.orEmpty()
    val desc =
        if (view.fullSongPaused) {
            stringResource(Res.string.metroloop_homea_web_full_song_paused_desc, name)
        } else if (view.fullSongOn) {
            stringResource(Res.string.metroloop_homea_web_full_song_on_desc, name)
        } else {
            stringResource(Res.string.metroloop_homea_web_full_song_desc, name)
        }
    val shape = RoundedCornerShape(percent = 50)
    val on = view.fullSongOn
    Box(
        Modifier
            .heightIn(min = target(area, CARD_TARGET))
            .clip(shape)
            .background(if (on) look.ink else Color.Transparent, shape)
            .border(area.metrics.dp(1.5f), look.ink, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = area.metrics.dp(CARD_PILL_PAD))
            .semantics(mergeDescendants = true) {
                contentDescription = desc
                selected = on
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(Res.string.metroloop_homea_web_full_song),
            modifier = Modifier.clearAndSetSemantics { },
            color = if (on) look.panel else look.ink,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = (14f * area.metrics.scale).sp,
            maxLines = 1,
        )
    }
}

/** The Full song's own progress along the card's foot, read in the draw phase only. */
@Composable
private fun FullSongBar(
    look: HomeLook,
    area: HomeASlotArea,
    animating: Boolean,
    progress: () -> Float,
) {
    val tick = rememberFrameTick(animating, area.animationsOn)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(area.metrics.dp(CARD_BAR_HEIGHT))
                .drawBehind {
                    tick.value
                    drawRect(look.ink, size = Size(size.width * progress().coerceIn(0f, 1f), size.height))
                },
        )
    }
}

/** A state that changes every frame while [on]; only a draw block reads it, so nothing recomposes. */
@Composable
internal fun rememberFrameTick(
    on: Boolean,
    animationsOn: Boolean,
): MutableLongState {
    val tick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(on, animationsOn) {
        if (!on) return@LaunchedEffect
        // With animations off the line still must show where it is, but only about every quarter second.
        while (true) {
            withFrameNanos { tick.longValue = it }
            if (!animationsOn) delay(250)
        }
    }
    return tick
}

private fun DrawScope.drawHeart(
    colour: Color,
    filled: Boolean,
) {
    val w = size.width
    val h = size.height
    // The mockup's heart, a 24 unit path scaled to the box.
    val path =
        Path().apply {
            moveTo(0.5f * w, 0.8583f * h)
            cubicTo(0.225f * w, 0.654f * h, 0.1167f * w, 0.5208f * h, 0.1167f * w, 0.3708f * h)
            cubicTo(0.1167f * w, 0.2542f * h, 0.2042f * w, 0.175f * h, 0.3042f * w, 0.175f * h)
            cubicTo(0.3833f * w, 0.175f * h, 0.4542f * w, 0.2208f * h, 0.5f * w, 0.3f * h)
            cubicTo(0.5458f * w, 0.2208f * h, 0.6167f * w, 0.175f * h, 0.6958f * w, 0.175f * h)
            cubicTo(0.7958f * w, 0.175f * h, 0.8833f * w, 0.2542f * h, 0.8833f * w, 0.3708f * h)
            cubicTo(0.8833f * w, 0.5208f * h, 0.775f * w, 0.654f * h, 0.5f * w, 0.8583f * h)
            close()
        }
    if (filled) drawPath(path, colour, style = Fill)
    drawPath(path, colour, style = Stroke(width = w * 0.0867f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** The trail's caption and row. Hidden when the owner has seen no artist yet. */
@Composable
internal fun HomeAWebTrail(
    trail: WebTrail,
    look: HomeLook,
    area: HomeASlotArea,
    animationsOn: Boolean,
    heightUnits: Float,
    onGoBack: (TrailArtist) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (trail.artists.isEmpty()) return
    val scale = area.metrics.scale
    val listState = rememberLazyListState()
    val currentIndex = trail.artists.indexOfFirst { it.id == trail.currentId }
    LaunchedEffect(trail.currentId, trail.artists.size) {
        if (currentIndex < 0) return@LaunchedEffect
        if (animationsOn) listState.animateScrollToItem(currentIndex) else listState.scrollToItem(currentIndex)
    }
    Column(modifier.fillMaxWidth().height(area.metrics.dp(heightUnits)).semantics { isTraversalGroup = true }) {
        val newCount = trail.artists.size - 1
        if (newCount >= 1) {
            val first = trail.artists.first().name
            WholeWordText(
                text =
                    if (newCount == 1) {
                        stringResource(Res.string.metroloop_homea_web_trail_one, first)
                    } else {
                        stringResource(Res.string.metroloop_homea_web_trail_many, newCount, first)
                    },
                baseSp = TRAIL_CAPTION_SP * scale,
                minShare = 0.7f,
                maxLines = 1,
                color = look.inkSoft,
                fontWeight = FontWeight.Normal,
                lineRatio = 1.4f,
                modifier = Modifier.padding(bottom = area.metrics.dp(4f)),
            )
        }
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth().heightIn(min = target(area, TRAIL_ITEM_HEIGHT)),
            horizontalArrangement = Arrangement.spacedBy(area.metrics.dp(2f)),
        ) {
            itemsIndexed(trail.artists, key = { _, artist -> artist.id }) { _, artist ->
                TrailItem(artist, artist.id == trail.currentId, look, area) { onGoBack(artist) }
            }
        }
    }
}

@Composable
private fun TrailItem(
    artist: TrailArtist,
    here: Boolean,
    look: HomeLook,
    area: HomeASlotArea,
    onClick: () -> Unit,
) {
    val base =
        if (here) {
            stringResource(Res.string.metroloop_homea_web_trail_here, artist.name)
        } else {
            stringResource(Res.string.metroloop_homea_web_trail_back, artist.name)
        }
    val liked = stringResource(Res.string.metroloop_homea_web_trail_liked, base)
    val desc = if (artist.liked) liked else base
    val ink = look.ink
    val pictureDp = area.metrics.dp(TRAIL_PICTURE)
    var failed by remember(artist.pictureUrl) { mutableStateOf(false) }
    Box(
        Modifier
            .size(target(area, TRAIL_ITEM_WIDTH), target(area, TRAIL_ITEM_HEIGHT))
            .clickable(role = Role.Button, enabled = !here, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = desc
                selected = here
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(pictureDp)
                .graphicsLayer { alpha = if (here || artist.liked) 1f else 0.5f }
                .drawBehind {
                    // The current artist, if also liked, gets an outer ring in the ink beside the pink one.
                    if (here && artist.liked) {
                        val width = TRAIL_NOW_RING * area.metrics.scale * density
                        drawCircle(ink, radius = size.minDimension / 2f + width / 2f + 1f, style = Stroke(width))
                    }
                }.clip(CircleShape),
        ) {
            if (artist.pictureUrl.isNullOrBlank() || failed) {
                HomeBMissingCover(artist.name, look, CircleShape, pictureDp, Modifier.fillMaxSize())
            } else {
                HomeBCoverImage(
                    url = artist.pictureUrl,
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = null,
                    onError = { failed = true },
                )
            }
            val pinkOrInk =
                if (artist.liked) {
                    TrailLikedRing
                } else if (here) {
                    ink
                } else {
                    null
                }
            if (pinkOrInk != null) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .border(area.metrics.dp(TRAIL_RING), pinkOrInk, CircleShape),
                )
            }
        }
    }
}

/**
 * The line that draws itself round the middle cover's own outline, from the top, clockwise. [progress] is read in the draw
 * block only, and the frame tick makes that block run each frame; nothing recomposes. The box is the biggest cover's box;
 * the cover is drawn in the middle of it at [coverSize] (read in the draw block, so it follows the cover's own animation).
 * A faint start shows while the clip loads.
 */
@Composable
internal fun PetalsLine(
    shape: PetalsShape,
    kind: LineKind,
    coverSize: () -> Float,
    colour: Color,
    animationsOn: Boolean,
    animating: Boolean,
    progress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val tick = rememberFrameTick(animating && kind == LineKind.CLIP, animationsOn)
    Box(
        modifier.drawBehind {
            tick.longValue
            if (kind == LineKind.NONE || kind == LineKind.FULL) return@drawBehind
            val unit = size.width / PETALS_MAX_COVER
            val ringSize = (coverSize() + 2f * LINE_GAP) * unit
            val outline = lobedCoverPath(shape.lobes, shape.depth, ringSize)
            val stroke = LINE_WIDTH * unit
            val clip = kind == LineKind.CLIP
            val reached = if (clip) progress().coerceIn(0f, 1f) else LINE_FAINT_START
            val measure = PathMeasure().apply { setPath(outline, true) }
            val part = Path()
            for ((from, to) in petalsLineParts(measure.length, reached)) measure.getSegment(from, to, part, true)
            val corner = (size.width - ringSize) / 2f
            translate(corner, corner) {
                if (clip) drawPath(outline, colour.copy(alpha = LINE_FAINT_ALPHA), style = Stroke(stroke, join = StrokeJoin.Round))
                drawPath(
                    part,
                    if (clip) colour else colour.copy(alpha = LINE_FAINT_ALPHA * 2f),
                    style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        },
    )
}
