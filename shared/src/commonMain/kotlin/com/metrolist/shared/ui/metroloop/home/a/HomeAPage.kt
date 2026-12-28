/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T59: style A's music side. One background that stays put on the screen, the top row (pinned while Your Mix shrinks,
 * then scrolling away with it), and the parts placed from [homeASections], each in its own slot (HomeASlots.kt). The
 * parts draw themselves (T60 to T62); this file only decides where each one goes.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.metrolist.shared.ui.metroloop.explore.MoreToExplore
import com.metrolist.shared.ui.metroloop.explore.moreToExploreHeight
import com.metrolist.shared.ui.metroloop.home.HOME_EMPTY_GAP
import com.metrolist.shared.ui.metroloop.home.HomeCoverTint
import com.metrolist.shared.ui.metroloop.home.HomeEmptyNoticeView
import com.metrolist.shared.ui.metroloop.home.HomeLoadingSign
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.LocalAnderHomeSideways
import com.metrolist.shared.ui.metroloop.home.b.statusShiftDp
import com.metrolist.shared.ui.metroloop.home.fadeUnderClock
import com.metrolist.shared.ui.metroloop.home.homeEmptyNotice
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.rememberTintSpec
import com.metrolist.shared.ui.metroloop.home.side.HomeSide
import com.metrolist.shared.ui.metroloop.recap.RecapCard
import com.metrolist.shared.ui.metroloop.recap.RecapCardMural
import com.metrolist.shared.ui.metroloop.recap.placeRecapA
import com.metrolist.shared.ui.metroloop.recap.rememberAdmittedRecap
import com.metrolist.shared.ui.metroloop.recap.rememberRecapSizes

/**
 * Style A's music page. [scroll] is owned by the caller, so the caller can restore it and scroll it to the top.
 * [bottomInset] is the space the bottom bar and mini player take. [animationsOn] is false when the phone's animations
 * are off.
 */
@Composable
fun HomeAPage(
    state: HomePicksState,
    look: HomeLook,
    actions: HomeAActions,
    topRow: HomeATopRow,
    topRowActions: HomeATopRowActions,
    scroll: ScrollState,
    bottomInset: Dp,
    animationsOn: Boolean,
    accountButton: @Composable (Modifier) -> Unit,
    // T90: [settled] is true once the first refresh has returned and [busy] while any refresh runs, quiet work included.
    // With no part to show the page says why instead of staying blank; [failed] adds a Try again button ([onRetry]).
    settled: Boolean = false,
    online: Boolean = true,
    busy: Boolean = false,
    failed: Boolean = false,
    onRetry: () -> Unit = {},
    // T109: opens Search from "More to explore" after the last part; null leaves that part out.
    onExplore: (() -> Unit)? = null,
    // T136: December's "Your year so far" card; null when it is not December, was swiped away, or has nothing to tell.
    recap: RecapCard? = null,
) {
    // MetroLoop: T138 a phone held sideways: the parts scroll on the left, Your Mix stands still on the right (T146).
    if (LocalAnderHomeSideways.current) {
        HomeASidewaysPage(
            state,
            look,
            actions,
            topRow,
            topRowActions,
            scroll,
            bottomInset,
            animationsOn,
            accountButton,
            settled,
            online,
            busy,
            failed,
            onRetry,
            onExplore,
        )
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        val pageWidth = maxWidth
        val metrics = remember(maxWidth) { homeAMetrics(maxWidth.value) }
        val density = LocalDensity.current
        val pxPerUnit = density.density * metrics.scale
        val layoutHolder = remember { arrayOfNulls<List<HomeASection>>(1) }
        // MetroLoop: T61 a dismissed Three for today card keeps its section while the replacement is on its way.
        val todayPending = HomeATodayPending.state.value != null
        // MetroLoop: T88 the web's card and trail grow with large text, so the part is as tall as they need.
        val webHeight = petalsBlockHeight(LocalDensity.current.fontScale, metrics.scale)
        val layout = stableHomeASections(layoutHolder[0], state, state.loading, todayPending, webHeight)
        layoutHolder[0] = layout
        // T136: December's recap card goes under Your Mix and moves the parts below it down.
        val recapCard = rememberAdmittedRecap(recap, scroll).takeIf { drawnHomeASections(layout, state, todayPending).isNotEmpty() }
        val recapPlace = recapCard?.let { placeRecapA(layout) }
        val drawn = drawnHomeASections(recapPlace?.sections ?: layout, state, todayPending)
        val contentEnd = maxOf(homeAContentEnd(drawn), (recapPlace?.end ?: 0f) + HOME_A_END_MARGIN)
        val hasMix = drawn.any { it.part == HomeAPart.MIX }
        val notice = homeEmptyNotice(settled, state.loading || busy, drawn.isNotEmpty(), online && !state.offline, failed) // MetroLoop: T90
        // Design y 0 is the top of the screen and its first 44 units are the status bar, so only a taller bar moves the page.
        val moreHeight = if (onExplore != null && drawn.isNotEmpty()) moreToExploreHeight(slate = false, density.fontScale) else 0f // T109
        val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val statusShift = statusShiftDp(statusInset.value, metrics.scale).dp
        val top = animateColorAsState(look.backgroundTop, rememberTintSpec(HomeCoverTint.mural, animationsOn), label = "homeATint")
        val scrollUnits: () -> Float = { scroll.value / pxPerUnit }
        val context = remember(state, look, actions) { HomeAMusicContext(state, look, actions) }
        Box(Modifier.fillMaxSize().homeABackground(look, { top.value }, pxPerUnit).fadeUnderClock { scroll.value }) {
            // The top row sits above the parts: still while Your Mix shrinks, then it leaves with the page. It is composed first
            // so TalkBack reads it first, drawn on top with zIndex, and a drag on it scrolls the page.
            Box(
                Modifier
                    .zIndex(1f)
                    .padding(top = statusShift)
                    .fillMaxWidth()
                    .scrollable(scroll, Orientation.Vertical)
                    .graphicsLayer { translationY = homeATopRowOffset(HomeSide.MUSIC, scrollUnits(), hasMix) * pxPerUnit },
            ) {
                HomeATopRowView(topRow, look, metrics, topRowActions, accountButton)
            }
            Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = viewportHeight)
                        .then(
                            if (notice ==
                                null
                            ) {
                                Modifier.height(metrics.dp(contentEnd + moreHeight) + statusShift + bottomInset)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    // MetroLoop: T90 no part to show: the line sits under the top row and the page is as tall as it needs
                    if (notice != null) {
                        HomeEmptyNoticeView(
                            notice,
                            look,
                            metrics.scale,
                            Modifier.padding(top = metrics.dp(HOME_A_TOP_ROW_HEIGHT + HOME_EMPTY_GAP) + statusShift, bottom = bottomInset),
                            onRetry = onRetry,
                            retryEnabled = !busy,
                        )
                    }
                    // MetroLoop: T140 no part yet and nothing to say: the load is still on its way
                    if (!settled && notice == null && drawn.isEmpty()) {
                        HomeLoadingSign(
                            look,
                            metrics.scale,
                            animationsOn,
                            Modifier.padding(top = metrics.dp(HOME_A_TOP_ROW_HEIGHT + HOME_EMPTY_GAP) + statusShift),
                        )
                    }
                    if (onExplore != null && moreHeight > 0f) {
                        MoreToExplore(
                            state,
                            look,
                            metrics.scale,
                            onExplore,
                            Modifier.offset(y = metrics.dp(contentEnd) + statusShift),
                        )
                    }
                    val drawCard: @Composable () -> Unit = {
                        if (recapCard != null && recapPlace != null) {
                            val top = metrics.dp(recapPlace.top) + statusShift
                            RecapCardMural(recapCard, rememberRecapSizes(pageWidth, look.style), Modifier.offset(y = top))
                        }
                    }
                    if (!hasMix) drawCard()
                    drawn.forEach { section ->
                        Box(
                            Modifier
                                .offset(y = metrics.dp(section.top) + statusShift)
                                .fillMaxWidth()
                                .height(metrics.dp(section.height)),
                        ) {
                            val area = HomeASlotArea(section.top, section.height, metrics, scrollUnits, animationsOn)
                            when (section.part) {
                                HomeAPart.MIX -> HomeAMixSlot(area, context)
                                HomeAPart.TODAY -> HomeATodaySlot(area, context)
                                HomeAPart.NEW -> HomeANewSlot(area, context)
                                HomeAPart.WEB -> HomeAWebSlot(area, context)
                                HomeAPart.USED -> HomeAUsedSlot(area, context)
                            }
                        }
                        // After Your Mix in reading order too.
                        if (section.part == HomeAPart.MIX) drawCard()
                    }
                }
            }
        }
    }
}
