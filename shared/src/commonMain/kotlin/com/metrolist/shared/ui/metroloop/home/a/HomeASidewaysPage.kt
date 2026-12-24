/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138: Mural's Home on a phone held sideways. Music: Your Mix stands on the left, the other parts scroll on the right.
 * Podcasts: Carry on on the left, Your shows and the rest on the right. The parts are the upright ones; only their places and a
 * few sizes differ ([SidewaysArea]).
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_home_side_podcasts
import com.metrolist.shared.ui.metroloop.explore.MoreToExplore
import com.metrolist.shared.ui.metroloop.explore.moreToExploreHeight
import com.metrolist.shared.ui.metroloop.home.HomeEmptyNoticeView
import com.metrolist.shared.ui.metroloop.home.HomeLoadingSign
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.LOADING_SIGN_HEIGHT
import com.metrolist.shared.ui.metroloop.home.SIDEWAYS_BUTTON
import com.metrolist.shared.ui.metroloop.home.SIDEWAYS_LEFT_HEIGHT
import com.metrolist.shared.ui.metroloop.home.SIDEWAYS_LEFT_WIDTH
import com.metrolist.shared.ui.metroloop.home.SIDEWAYS_NEW_HEIGHT
import com.metrolist.shared.ui.metroloop.home.SidewaysColumns
import com.metrolist.shared.ui.metroloop.home.SidewaysNew
import com.metrolist.shared.ui.metroloop.home.SidewaysPage
import com.metrolist.shared.ui.metroloop.home.SidewaysPart
import com.metrolist.shared.ui.metroloop.home.SidewaysPiece
import com.metrolist.shared.ui.metroloop.home.SidewaysText
import com.metrolist.shared.ui.metroloop.home.homeEmptyNotice
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.sidewaysBelowButtons
import com.metrolist.shared.ui.metroloop.home.sidewaysButtonsWidth
import com.metrolist.shared.ui.metroloop.home.sidewaysStack
import org.jetbrains.compose.resources.stringResource

/** The upright parts bring a side padding of 20; moved this far out they line up with the column's own headings at 8. */
private const val UPRIGHT_PART_SHIFT = 12f
private const val NEW_GAP = 50f
private const val PART_GAP = 34f

private val NoScroll: () -> Float = { 0f }

/** The music side's right column: every upright part but Your Mix, with the sideways heights of the two that have their own. */
fun homeASidewaysParts(
    sections: List<HomeASection>,
    scale: Float,
): List<SidewaysPart<HomeAPart>> =
    sidewaysStack(
        sections.filter { it.part != HomeAPart.MIX }.map {
            when (it.part) {
                HomeAPart.TODAY -> SidewaysPiece(it.part, TODAY_A_SIDEWAYS_HEIGHT, PART_GAP, heading = 0f)
                HomeAPart.NEW -> SidewaysPiece(it.part, SIDEWAYS_NEW_HEIGHT, NEW_GAP, heading = 0f)
                HomeAPart.USED -> SidewaysPiece(it.part, it.height, PART_GAP, heading = 0f)
                else -> SidewaysPiece(it.part, it.height, PART_GAP, heading = null)
            }
        },
        scale,
    )

@Composable
internal fun HomeASidewaysPage(
    state: HomePicksState,
    look: HomeLook,
    actions: HomeAActions,
    topRow: HomeATopRow,
    topRowActions: HomeATopRowActions,
    scroll: ScrollState,
    bottomInset: Dp,
    animationsOn: Boolean,
    accountButton: @Composable (Modifier) -> Unit,
    settled: Boolean,
    online: Boolean,
    busy: Boolean,
    failed: Boolean,
    onRetry: () -> Unit,
    onExplore: (() -> Unit)?,
) {
    val density = LocalDensity.current
    val layoutHolder = remember { arrayOfNulls<List<HomeASection>>(1) }
    val todayPending = HomeATodayPending.state.value != null
    val layout = stableHomeASections(layoutHolder[0], state, state.loading, todayPending)
    layoutHolder[0] = layout
    val drawn = drawnHomeASections(layout, state, todayPending)
    val hasMix = drawn.any { it.part == HomeAPart.MIX }
    val notice = homeEmptyNotice(settled, state.loading || busy, drawn.isNotEmpty(), online && !state.offline, failed)
    val context = remember(state, look, actions) { HomeAMusicContext(state, look, actions) }
    val moreHeight = if (onExplore != null && drawn.isNotEmpty()) moreToExploreHeight(slate = false, density.fontScale) else 0f

    // The web's height follows its scale and the phone's text size, as upright.
    fun parts(scale: Float) =
        homeASidewaysParts(
            drawn.map { if (it.part == HomeAPart.WEB) it.copy(height = petalsBlockHeight(density.fontScale, scale)) else it },
            scale,
        )

    fun end(
        columns: SidewaysColumns,
        stack: List<SidewaysPart<HomeAPart>>,
    ) = stack.lastOrNull()?.end ?: sidewaysBelowButtons(columns.rightScale)
    // MetroLoop: T140 first load only: no part yet, and the first refresh has not returned
    val signing = !settled && notice == null && drawn.isEmpty()
    val signHeight = if (signing) LOADING_SIGN_HEIGHT else 0f
    SidewaysPage(
        bottomInset = bottomInset,
        scroll = scroll,
        parts = { parts(it.rightScale) },
        rightEnd = { columns, stack -> end(columns, stack) + signHeight + moreHeight + HOME_A_END_MARGIN },
        firstButton = { touch, scale -> HomeASidewaysAction(topRow.action, touch, (SIDEWAYS_BUTTON * scale).dp, topRowActions) },
        accountButton = accountButton,
        left =
            if (hasMix) {
                { columns ->
                    val metrics = HomeAMetrics(columns.leftScale)
                    HomeAMixSlot(
                        HomeASlotArea(0f, SIDEWAYS_LEFT_HEIGHT, metrics, NoScroll, animationsOn, SidewaysArea(SIDEWAYS_LEFT_WIDTH)),
                        context,
                    )
                }
            } else {
                null
            },
    ) { columns, stack ->
        val metrics = HomeAMetrics(columns.rightScale)
        val pxPerUnit = density.density * metrics.scale
        val scrollUnits: () -> Float = { if (pxPerUnit > 0f) scroll.value / pxPerUnit else 0f }
        stack.forEachIndexed { index, part ->
            val own = part.part == HomeAPart.TODAY || part.part == HomeAPart.NEW
            val shift = if (own) 0f else UPRIGHT_PART_SHIFT
            val reserve = if (index == 0) sidewaysButtonsWidth(columns.rightScale) else 0f
            Box(
                Modifier
                    .offset(x = metrics.dp(-shift), y = metrics.dp(part.top))
                    .size(metrics.dp(columns.rightUnits + shift), metrics.dp(part.height)),
            ) {
                val area =
                    HomeASlotArea(
                        part.top,
                        part.height,
                        metrics,
                        scrollUnits,
                        animationsOn,
                        SidewaysArea(columns.rightUnits, reserve),
                    )
                when (part.part) {
                    HomeAPart.TODAY -> {
                        SidewaysText(metrics.scale) { HomeATodaySlot(area, context) }
                    }

                    HomeAPart.NEW -> {
                        SidewaysText(metrics.scale) {
                            val heading = columns.rightUnits - UPRIGHT_PART_SHIFT - reserve
                            SidewaysNew(state.releases, look, metrics.scale, columns.rightUnits, heading, actions)
                        }
                    }

                    HomeAPart.WEB -> {
                        Box(Modifier.width(metrics.dp(HOME_A_DESIGN_WIDTH))) { HomeAWebSlot(area, context) }
                    }

                    HomeAPart.USED -> {
                        HomeAUsedSlot(area, context)
                    }

                    HomeAPart.MIX -> {}
                }
            }
        }
        if (signing) {
            HomeLoadingSign(look, metrics.scale, animationsOn, Modifier.padding(top = metrics.dp(sidewaysBelowButtons(metrics.scale))))
        }
        if (notice != null) {
            HomeEmptyNoticeView(
                notice,
                look,
                metrics.scale,
                Modifier.padding(top = metrics.dp(sidewaysBelowButtons(metrics.scale))),
                onRetry = onRetry,
                retryEnabled = !busy,
            )
        }
        if (onExplore != null && moreHeight > 0f) {
            MoreToExplore(state, look, metrics.scale, onExplore, Modifier.offset(y = metrics.dp(end(columns, stack))))
        }
    }
}

/** The podcast side's right column. Your shows comes first; with no show followed the new account part takes its place. */
fun homeAPodcastSidewaysParts(
    sections: List<HomeAPodcastSection>,
    scale: Float,
): List<SidewaysPart<HomeAPodcastPart>> {
    val order = listOf(HomeAPodcastPart.SHOWS, HomeAPodcastPart.NEW_ACCOUNT, HomeAPodcastPart.ALSO, HomeAPodcastPart.HOW_LONG)
    return sidewaysStack(
        order.mapNotNull { part -> sections.firstOrNull { it.part == part } }.map {
            // The new account part's heading may take two lines, so it goes under the buttons.
            SidewaysPiece(it.part, it.height, PART_GAP, heading = if (it.part == HomeAPodcastPart.NEW_ACCOUNT) null else 0f)
        },
        scale,
    )
}

/** What the page has worked out already is handed over as it is: [context] and [sections] are the upright page's own. */
@Composable
internal fun HomeAPodcastSidewaysPage(
    context: HomeAPodcastContext,
    sections: @Composable (HomeAMetrics, AEmptyLines) -> List<HomeAPodcastSection>,
    look: HomeLook,
    topRow: HomeATopRow,
    topRowActions: HomeATopRowActions,
    scroll: ScrollState,
    bottomInset: Dp,
    accountButton: @Composable (Modifier) -> Unit,
) {
    val density = LocalDensity.current
    val animationsOn = context.animationsOn
    // The How long panel is as tall as its measured text needs, as upright.
    val rightParts: @Composable (SidewaysColumns) -> Pair<AEmptyLines, List<SidewaysPart<HomeAPodcastPart>>> = { columns ->
        val metrics = HomeAMetrics(columns.rightScale)
        val lines = rememberAEmptyLines(ShowsMetrics(metrics.scale, density.fontScale), metrics)
        lines to homeAPodcastSidewaysParts(sections(metrics, lines), metrics.scale)
    }
    // MetroLoop: T140 first load
    val signing = !context.state.loaded && context.state.loading
    val signHeight = if (signing) LOADING_SIGN_HEIGHT else 0f
    SidewaysPage(
        bottomInset = bottomInset,
        scroll = scroll,
        parts = rightParts,
        rightEnd = { columns, (_, stack) ->
            (stack.lastOrNull()?.end ?: sidewaysBelowButtons(columns.rightScale)) + signHeight + HOME_A_END_MARGIN
        },
        firstButton = { touch, scale -> HomeASidewaysAction(topRow.action, touch, (SIDEWAYS_BUTTON * scale).dp, topRowActions) },
        accountButton = accountButton,
        left = { columns ->
            val metrics = HomeAMetrics(columns.leftScale)
            if (context.state.carryOn.isNotEmpty()) {
                PodcastACarryOnSideways(metrics, context)
            } else {
                HomeAPodcastSidewaysTitle(look, metrics)
            }
        },
    ) { columns, (lines, stack) ->
        val metrics = HomeAMetrics(columns.rightScale)
        val pxPerUnit = density.density * metrics.scale
        val scrollUnits: () -> Float = { if (pxPerUnit > 0f) scroll.value / pxPerUnit else 0f }
        val measured = remember(context, lines) { context.with(lines) }
        // MetroLoop: T140 first load: the lead shape, under the buttons
        if (signing) {
            HomeLoadingSign(look, metrics.scale, animationsOn, Modifier.padding(top = metrics.dp(sidewaysBelowButtons(metrics.scale))))
        }
        stack.forEachIndexed { index, part ->
            Box(
                Modifier
                    .offset(y = metrics.dp(part.top))
                    .width(metrics.dp(columns.rightUnits))
                    .height(metrics.dp(part.height)),
            ) {
                val reserve = if (index == 0) sidewaysButtonsWidth(columns.rightScale) else 0f
                val area =
                    HomeASlotArea(
                        part.top,
                        part.height,
                        metrics,
                        scrollUnits,
                        animationsOn,
                        SidewaysArea(columns.rightUnits, reserve),
                    )
                when (part.part) {
                    HomeAPodcastPart.SHOWS -> {
                        HomeAShowsSlot(area, context)
                    }

                    HomeAPodcastPart.ALSO -> {
                        HomeAAlsoSlot(area, context)
                    }

                    HomeAPodcastPart.NEW_ACCOUNT -> {
                        HomeANewAccountSlot(area, context)
                    }

                    HomeAPodcastPart.HOW_LONG -> {
                        HomeAHowLongSlot(area, measured)
                    }

                    HomeAPodcastPart.TITLE, HomeAPodcastPart.CARRY_ON -> {}
                }
            }
        }
    }
}

/** With nothing to carry on, the left column holds the side's name. */
@Composable
private fun HomeAPodcastSidewaysTitle(
    look: HomeLook,
    metrics: HomeAMetrics,
) {
    BasicText(
        text = stringResource(Res.string.metroloop_home_side_podcasts),
        modifier =
            Modifier
                .offset(metrics.dp(18f), metrics.dp(16f))
                .size(metrics.dp(352f), metrics.dp(92f))
                .semantics { heading() },
        style =
            TextStyle(
                color = look.accent,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Black,
                fontSize = 66.sp,
                letterSpacing = (-0.06).em,
            ),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 66.sp, stepSize = 2.sp),
    )
}
