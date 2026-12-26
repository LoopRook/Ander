/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T61: "New this week" in style A (measurements section 5): giant light words that slide a word at a time behind a
 * snapping strip of slabs, each picture and caption moving at its own speed. A picture plays the album, its white card
 * opens the album page. The light spot of the mockup is a hover effect and is left out.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homeb_new_caption_desc
import com.metrolist.shared.generated.resources.metroloop_homeb_new_heading
import com.metrolist.shared.generated.resources.metroloop_homeb_new_open_album
import com.metrolist.shared.generated.resources.metroloop_homeb_new_play_album
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.metroloop.PressWaits
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.home.picks.NewRelease
import com.metrolist.shared.ui.metroloop.home.picks.describe
import com.metrolist.shared.ui.metroloop.movesWhileWaiting
import org.jetbrains.compose.resources.stringResource

private const val GIANT_SIZE_SP = 104f
private const val GIANT_LINE_FACTOR = 1.1f
private const val GIANT_LETTER = -0.07f
private const val GIANT_LEFT = 20f
private const val STRIP_TOP = 118f
private const val STRIP_END = 60f
private const val SLAB_WIDTH = 312f
private const val SLAB_HEIGHT = 350f
private const val SLAB_GAP = 26f
private const val SLAB_BOTTOM_BLEED = 22f
private const val PICTURE_SIZE = 282f
private const val PICTURE_IMAGE_WIDTH = 322f
private const val PICTURE_SLACK = 20f
private const val PICTURE_RADIUS = 10f
private const val CAPTION_WIDTH = 214f
private const val CAPTION_BOTTOM = 8f
private const val CAPTION_SIDE = 18f
private const val CAPTION_TOP = 16f
private const val CAPTION_BOTTOM_PAD = 18f
private const val CAPTION_RADIUS = 10f
private const val CAPTION_TITLE_SP = 22f
private const val CAPTION_TITLE_LINE = 1.1f
private const val CAPTION_TITLE_MAX_LINES = 2
private const val CAPTION_REASON_SP = 13.5f
private const val CAPTION_REASON_LINE = 1.4f
private const val CAPTION_REASON_MAX_LINES = 2
private const val HORIZONTAL_CLIP_VERTICAL_BLEED = 1000f

private val CaptionLight = Color.White
private val CaptionDark = Color(0xFFF2F1EE)
private val CaptionTitle = Color(0xFF16171A)
private val CaptionReason = Color(0xFF4A4D55)
private val CaptionShadowLight = Color(0x382A2C33)
private val CaptionShadowDark = Color(0xAA000000)

@Composable
fun HomeANew(
    area: HomeASlotArea,
    context: HomeAMusicContext,
) {
    val releases = context.state.releases
    if (releases.isEmpty()) return
    val metrics = area.metrics
    val look = context.look
    val actions = context.actions
    val density = LocalDensity.current
    val pxPerUnit = density.density * metrics.scale
    val pitchPx = NEW_A_PITCH * pxPerUnit
    val listState = rememberLazyListState()
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState, snapPosition = SnapPosition.Start)
    val heading = stringResource(Res.string.metroloop_homeb_new_heading)
    val words = remember(heading) { heading.split(' ').filter { it.isNotEmpty() } }
    val headingText = remember(words) { words.joinToString(" ") }
    val wordCharStarts =
        remember(words) {
            buildList(words.size) {
                var position = 0
                words.forEachIndexed { index, word ->
                    add(position)
                    position += word.length + if (index < words.lastIndex) 1 else 0
                }
            }
        }
    var wordStarts by remember(headingText, pxPerUnit) { mutableStateOf<List<Float>>(emptyList()) }
    val stripScroll: () -> Float =
        remember(listState, pitchPx, pxPerUnit) {
            {
                (listState.firstVisibleItemIndex * pitchPx + listState.firstVisibleItemScrollOffset) / pxPerUnit
            }
        }
    val giantColor =
        look.ink.copy(
            alpha =
                when {
                    look.isCustom -> 1f
                    look.isDark -> 0.85f
                    else -> 0.88f
                },
        )

    // Clip horizontally at the page edge, like the mockup's overflow, while shadows may still fall below the strip.
    Box(
        Modifier
            .fillMaxSize()
            .drawWithContent {
                clipRect(
                    left = 0f,
                    top = -HORIZONTAL_CLIP_VERTICAL_BLEED,
                    right = size.width,
                    bottom = size.height + HORIZONTAL_CLIP_VERTICAL_BLEED,
                ) {
                    this@drawWithContent.drawContent()
                }
            },
    ) {
        Box(Modifier.padding(start = metrics.dp(GIANT_LEFT))) {
            Text(
                text = headingText,
                color = giantColor,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Normal,
                fontSize = GIANT_SIZE_SP.sp,
                letterSpacing = GIANT_LETTER.em,
                lineHeight = (GIANT_SIZE_SP * GIANT_LINE_FACTOR).sp,
                maxLines = 1,
                softWrap = false,
                onTextLayout = { result ->
                    wordStarts =
                        wordCharStarts.map { charIndex ->
                            result.getHorizontalPosition(charIndex, usePrimaryDirection = true) / pxPerUnit
                        }
                },
                modifier =
                    Modifier
                        .wrapContentWidth(unbounded = true, align = Alignment.Start)
                        .graphicsLayer {
                            translationX = newGiantOffset(stripScroll(), wordStarts) * pxPerUnit
                        }.semantics { heading() },
            )
        }
        LazyRow(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(start = metrics.dp(GIANT_LEFT), end = metrics.dp(STRIP_END)),
            horizontalArrangement = Arrangement.spacedBy(metrics.dp(SLAB_GAP)),
            modifier =
                Modifier
                    .padding(top = metrics.dp(STRIP_TOP))
                    .fillMaxWidth()
                    .height(metrics.dp(SLAB_HEIGHT + SLAB_BOTTOM_BLEED)),
        ) {
            itemsIndexed(
                items = releases,
                key = { index, release -> "${release.album.id}_$index" },
            ) { index, release ->
                NewSlab(release, index, look, metrics, pxPerUnit, stripScroll, actions)
            }
        }
    }
}

@Composable
private fun NewSlab(
    release: NewRelease,
    index: Int,
    look: HomeLook,
    metrics: HomeAMetrics,
    pxPerUnit: Float,
    stripScroll: () -> Float,
    actions: HomeAActions,
) {
    val reason = release.describe()
    val playLabel = stringResource(Res.string.metroloop_homeb_new_play_album, release.album.title)
    val openLabel = stringResource(Res.string.metroloop_homeb_new_open_album)
    val captionDesc = stringResource(Res.string.metroloop_homeb_new_caption_desc, release.album.title, reason)
    val fontFamily = homeFontFamily()
    val titleFamily = homeTitleFamily(HomeStyle.HOME_A)
    val shape = RoundedCornerShape(metrics.dp(CAPTION_RADIUS))
    val captionColor = if (look.isDark) CaptionDark else CaptionLight
    val shadowColor = if (look.isDark) CaptionShadowDark else CaptionShadowLight

    Box(Modifier.size(width = metrics.dp(SLAB_WIDTH), height = metrics.dp(SLAB_HEIGHT))) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .movesWhileWaiting(PressWaits.key == release.album.id, slate = false)
                .size(metrics.dp(PICTURE_SIZE))
                .clip(RoundedCornerShape(metrics.dp(PICTURE_RADIUS)))
                .background(look.panel)
                .semantics {
                    contentDescription = playLabel
                    role = Role.Button
                }.clickable(onClickLabel = playLabel) { actions.playAlbum(release.album) },
        ) {
            AsyncImage(
                url = release.album.displayThumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .requiredSize(width = metrics.dp(PICTURE_IMAGE_WIDTH), height = metrics.dp(PICTURE_SIZE))
                        .graphicsLayer {
                            val shift = newPictureShift(index, stripScroll()).coerceIn(-PICTURE_SLACK, PICTURE_SLACK)
                            translationX = shift * pxPerUnit
                        },
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = metrics.dp(CAPTION_BOTTOM))
                .graphicsLayer {
                    translationX = newCaptionShift(index, stripScroll()) * pxPerUnit
                }.width(metrics.dp(CAPTION_WIDTH))
                .shadow(
                    elevation = metrics.dp(14f),
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Transparent,
                    spotColor = shadowColor,
                ).background(captionColor, shape)
                .clip(shape)
                .semantics(mergeDescendants = true) {
                    contentDescription = captionDesc
                    role = Role.Button
                }.clickable(onClickLabel = openLabel) { actions.openAlbum(release.album.id) },
        ) {
            Column(
                Modifier.padding(
                    start = metrics.dp(CAPTION_SIDE),
                    top = metrics.dp(CAPTION_TOP),
                    end = metrics.dp(CAPTION_SIDE),
                    bottom = metrics.dp(CAPTION_BOTTOM_PAD),
                ),
            ) {
                Text(
                    text = release.album.title,
                    color = CaptionTitle,
                    fontFamily = titleFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = CAPTION_TITLE_SP.sp,
                    letterSpacing = homeTitleSpacing(HomeStyle.HOME_A, -0.03f).em,
                    lineHeight = (CAPTION_TITLE_SP * CAPTION_TITLE_LINE).sp,
                    maxLines = CAPTION_TITLE_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = reason,
                    color = CaptionReason,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = CAPTION_REASON_SP.sp,
                    lineHeight = (CAPTION_REASON_SP * CAPTION_REASON_LINE).sp,
                    maxLines = CAPTION_REASON_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
