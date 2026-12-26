/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138: "New this week" on a phone held sideways: a plain heading and a strip of wide pictures. As upright, a picture plays the
 * album and its caption card opens it. Mural rounds both; Slate keeps them square with its shadows.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import com.metrolist.shared.ui.metroloop.home.b.HomeBActions
import com.metrolist.shared.ui.metroloop.home.b.homeBShadow
import com.metrolist.shared.ui.metroloop.home.picks.NewRelease
import com.metrolist.shared.ui.metroloop.home.picks.describe
import com.metrolist.shared.ui.metroloop.movesWhileWaiting
import org.jetbrains.compose.resources.stringResource

/** The strip under its heading, in design units. */
private const val STRIP_TOP = 40f
private const val PICTURE_HEIGHT = 212f
private const val SLAB_HEIGHT = 238f

/** Heading, strip, and room for the shadow under the captions. */
const val SIDEWAYS_NEW_HEIGHT = STRIP_TOP + SLAB_HEIGHT

private const val LEFT = 8f

/** A picture is this much narrower than the column, so the next one looks in at the edge. */
private const val PICTURE_LESS = 66f
private const val PICTURE_MAX = 380f
private const val GAP = 16f
private const val CAPTION_WIDTH = 210f
private const val CAPTION_HEIGHT = 76f

private val CaptionLight = Color.White
private val CaptionDark = Color(0xFFF2F1EE)
private val CaptionTitle = Color(0xFF16171A)
private val CaptionReason = Color(0xFF4A4D55)
private val CaptionShadowLight = Color(0x382A2C33)
private val CaptionShadowDark = Color(0xAA000000)

/** A heading of the list: the style's own weight, one line. */
@Composable
internal fun SidewaysHeading(
    text: String,
    look: HomeLook,
    modifier: Modifier = Modifier,
) {
    val slate = look.style == HomeStyle.HOME_B
    Text(
        text = text,
        color = look.ink,
        fontFamily = homeTitleFamily(if (slate) HomeStyle.HOME_B else HomeStyle.HOME_A),
        fontWeight = if (slate) FontWeight.Bold else FontWeight.ExtraBold,
        fontSize = if (slate) 23.sp else 22.sp,
        lineHeight = 30.8.sp,
        letterSpacing = (if (slate) -0.04f else homeTitleSpacing(HomeStyle.HOME_A, -0.02f)).em,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.semantics { heading() },
    )
}

/** [width] is the column's width in design units and [scale] what one is in dp. */
@Composable
internal fun SidewaysNew(
    releases: List<NewRelease>,
    look: HomeLook,
    scale: Float,
    width: Float,
    actions: HomeBActions,
) {
    if (releases.isEmpty()) return

    fun units(value: Float): Dp = (value * scale).dp
    val listState = rememberLazyListState()
    val picture = minOf(width - PICTURE_LESS, PICTURE_MAX)
    Box(Modifier.fillMaxSize()) {
        SidewaysHeading(
            stringResource(Res.string.metroloop_homeb_new_heading).replaceFirstChar { it.titlecase() },
            look,
            Modifier.offset(x = units(LEFT)).width(units(width - 2 * LEFT)),
        )
        LazyRow(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.Start),
            contentPadding = PaddingValues(start = units(LEFT), end = units(LEFT + GAP)),
            horizontalArrangement = Arrangement.spacedBy(units(GAP)),
            modifier = Modifier.offset(y = units(STRIP_TOP)).fillMaxWidth().height(units(SLAB_HEIGHT)),
        ) {
            itemsIndexed(releases, key = { index, release -> "${release.album.id}_$index" }) { _, release ->
                Box(Modifier.width(units(picture)).fillMaxHeight()) { NewSidewaysSlab(release, look, scale, actions) }
            }
        }
    }
}

@Composable
private fun NewSidewaysSlab(
    release: NewRelease,
    look: HomeLook,
    scale: Float,
    actions: HomeBActions,
) {
    val slate = look.style == HomeStyle.HOME_B
    val reason = release.describe()
    val playLabel = stringResource(Res.string.metroloop_homeb_new_play_album, release.album.title)
    val openLabel = stringResource(Res.string.metroloop_homeb_new_open_album)
    val captionDesc = stringResource(Res.string.metroloop_homeb_new_caption_desc, release.album.title, reason)
    val pictureShape = RoundedCornerShape(if (slate) 2.dp else (26f * scale).dp)
    val captionShape = RoundedCornerShape(if (slate) 2.dp else (20f * scale).dp)
    val captionShadow =
        when {
            slate -> homeBShadow(look)
            look.isDark -> CaptionShadowDark
            else -> CaptionShadowLight
        }
    val captionColor =
        when {
            slate -> look.panel
            look.isDark -> CaptionDark
            else -> CaptionLight
        }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .movesWhileWaiting(PressWaits.key == release.album.id, slate = slate)
                .fillMaxWidth()
                .height((PICTURE_HEIGHT * scale).dp)
                .clip(pictureShape)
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
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .offset(x = ((if (slate) 20f else 14f) * scale).dp, y = (-6f * scale).dp)
                .size((CAPTION_WIDTH * scale).dp, (CAPTION_HEIGHT * scale).dp)
                .shadow((12f * scale).dp, captionShape, clip = false, ambientColor = captionShadow, spotColor = captionShadow)
                .background(captionColor, captionShape)
                .clip(captionShape)
                .semantics(mergeDescendants = true) {
                    contentDescription = captionDesc
                    role = Role.Button
                }.clickable(onClickLabel = openLabel) { actions.openAlbum(release.album.id) },
            contentAlignment = Alignment.CenterStart,
        ) {
            Column(Modifier.padding(horizontal = (16f * scale).dp)) {
                Text(
                    text = release.album.title,
                    color = CaptionTitle,
                    fontFamily = homeFontFamily(),
                    fontWeight = if (slate) FontWeight.Bold else FontWeight.ExtraBold,
                    fontSize = 19.sp,
                    lineHeight = 23.sp,
                    letterSpacing = (-0.03).em,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = reason,
                    color = CaptionReason,
                    fontFamily = homeFontFamily(),
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
