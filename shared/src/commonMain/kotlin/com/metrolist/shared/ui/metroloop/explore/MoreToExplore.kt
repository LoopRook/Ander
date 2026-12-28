/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T109: the last part of both Home pages: "More to explore", one picture and one card that open Search.
 */

package com.metrolist.shared.ui.metroloop.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_explore_more_line
import com.metrolist.shared.generated.resources.metroloop_explore_more_title
import com.metrolist.shared.generated.resources.metroloop_explore_more_where
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.library.onSheet
import org.jetbrains.compose.resources.stringResource

private const val TOP_GAP = 26f
private const val HEADING_LINE = 32f

/** From this text size on the heading may need a second line. */
private const val TWO_LINES_FROM = 1.4f
private const val MURAL_BLOCK = 322f
private const val SLATE_BLOCK = 196f

/** Mural's card reaches its block's end, so the page goes on a little and the card stands clear of the mini player. */
private const val MURAL_END = 26f

/** The part's height in design units at the phone's text size. */
fun moreToExploreHeight(
    slate: Boolean,
    fontScale: Float,
): Float {
    val lines = if (fontScale >= TWO_LINES_FROM) 2 else 1
    return TOP_GAP + HEADING_LINE * lines * fontScale.coerceAtLeast(1f) + 14f + if (slate) SLATE_BLOCK else MURAL_BLOCK + MURAL_END
}

/** A cover for the picture: the charts' first once Search has been opened, else the last of Home's own new releases. */
@Composable
private fun moreCover(state: HomePicksState): String? {
    val explore by ExploreHolder.explore.state.collectAsState()
    val version by BlockedContent.version.collectAsState()
    val charts = remember(explore, version) { explore.allowed() }.ways.firstOrNull { it.kind == WayKind.CHARTS }
    return charts?.items?.first()?.displayThumbnailUrl
        ?: state.releases
            .lastOrNull()
            ?.album
            ?.thumbnail
        ?: state.used.lastOrNull()?.displayThumbnailUrl
        ?: state.leaders.lastOrNull()?.thumbnail
}

@Composable
fun MoreToExplore(
    state: HomePicksState,
    look: HomeLook,
    scale: Float,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val family = homeFontFamily()
    val titleFamily = homeTitleFamily(look.style)
    val fontScale = LocalDensity.current.fontScale
    val sizes =
        remember(scale, fontScale, family, titleFamily, look.style) {
            ExploreScale(scale, fontScale, family, titleFamily, look.style)
        }
    val heading = stringResource(Res.string.metroloop_explore_more_title)
    val line = stringResource(Res.string.metroloop_explore_more_line)
    val where = stringResource(Res.string.metroloop_explore_more_where)
    val cover = moreCover(state)
    Column(modifier.fillMaxWidth().padding(top = sizes.dp(TOP_GAP))) {
        ExploreHeading(heading, look, sizes)
        Box(
            Modifier
                .padding(top = sizes.dp(14f), start = sizes.dp(20f), end = sizes.dp(20f))
                .fillMaxWidth()
                .height(sizes.dp(if (look.isSlate) SLATE_BLOCK else MURAL_BLOCK))
                .clickable(role = Role.Button, onClick = onOpen)
                .semantics(mergeDescendants = true) { contentDescription = "$line, $where" },
        ) {
            if (look.isSlate) {
                SlateMore(cover, line, where, look, sizes)
            } else {
                ExploreCover(
                    cover,
                    look,
                    Modifier.offset(x = sizes.dp(30f)).size(sizes.dp(322f), sizes.dp(268f)),
                    RoundedCornerShape(sizes.dp(24f)),
                )
                val sheet = remember(look) { look.onSheet() }
                val shape = RoundedCornerShape(sizes.dp(20f))
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .width(sizes.dp(232f))
                        .shadow(sizes.dp(12f), shape)
                        .background(look.panel, shape)
                        .padding(start = sizes.dp(18f), end = sizes.dp(18f), top = sizes.dp(16f), bottom = sizes.dp(18f)),
                ) {
                    ExploreText(
                        line,
                        sheet.ink,
                        sizes.small(22f),
                        sizes,
                        weight = FontWeight.ExtraBold,
                        tracking = -0.03f,
                        title = true,
                        lineHeight = 1.1f,
                        maxLines = 4,
                    )
                    ExploreText(where, sheet.inkSoft, sizes.small(14.5f), sizes, Modifier.padding(top = sizes.dp(5f)))
                }
            }
        }
    }
}

@Composable
private fun SlateMore(
    cover: String?,
    line: String,
    where: String,
    look: HomeLook,
    sizes: ExploreScale,
) {
    val sheet = remember(look) { look.onSheet() }
    Box(Modifier.offset(x = sizes.dp(196f)).size(sizes.dp(150f)).homeBPanel(look, dark = true)) {
        ExploreCover(cover, look, Modifier.align(Alignment.BottomEnd).size(sizes.dp(96f)))
    }
    Column(
        Modifier
            .offset(y = sizes.dp(26f))
            .width(sizes.dp(226f))
            .heightIn(min = sizes.dp(140f))
            .homeBPanel(look)
            .padding(sizes.dp(16f)),
    ) {
        ExploreText(
            line,
            sheet.ink,
            sizes.big(27f),
            sizes,
            weight = FontWeight.Bold,
            tracking = -0.05f,
            title = true,
            lineHeight = 1f,
            maxLines = 3,
        )
        ExploreText(where, sheet.inkSoft, sizes.small(13f), sizes, Modifier.padding(top = sizes.dp(6f)))
    }
}
