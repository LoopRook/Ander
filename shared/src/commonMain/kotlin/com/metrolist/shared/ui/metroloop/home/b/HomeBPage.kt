/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T49: style B's Home page. One background, the top row, and four fixed-height parts placed from [homeBSections].
 * The parts draw themselves (T50 to T52); this file only decides where each one goes.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_home_liked_music
import com.metrolist.shared.generated.resources.metroloop_homeb_web_heading
import com.metrolist.shared.generated.resources.metroloop_picks_used
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeCubeSides
import com.metrolist.shared.settings.HomeMixLook
import com.metrolist.shared.settings.HomeTopButtons
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.explore.MoreToExplore
import com.metrolist.shared.ui.metroloop.explore.moreToExploreHeight
import com.metrolist.shared.ui.metroloop.home.HOME_EMPTY_GAP
import com.metrolist.shared.ui.metroloop.home.HomeEmptyNoticeView
import com.metrolist.shared.ui.metroloop.home.HomeLoadingSign
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.LocalAnderHomeSideways
import com.metrolist.shared.ui.metroloop.home.fadeUnderClock
import com.metrolist.shared.ui.metroloop.home.homeEmptyNotice
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.picks.PickKind
import com.metrolist.shared.ui.metroloop.home.picks.WebMoveResult
import com.metrolist.shared.ui.metroloop.home.picks.YourMix
import com.metrolist.shared.ui.metroloop.recap.RecapCard
import com.metrolist.shared.ui.metroloop.recap.RecapCardSlate
import com.metrolist.shared.ui.metroloop.recap.placeRecapB
import com.metrolist.shared.ui.metroloop.recap.rememberAdmittedRecap
import com.metrolist.shared.ui.metroloop.recap.rememberRecapSizes
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** False when the phone's animations are off: parts then do not tilt and move at once. Provided by the app. */
val LocalHomeBAnimations = staticCompositionLocalOf { true }

/** What the page's parts can ask the app to do. */
class HomeBActions(
    /** Plays [songs] from [start], then opens the full player. */
    val playSongs: (songs: List<SongItem>, start: Int) -> Unit,
    /** Plays an album, then opens the full player. */
    val playAlbum: (AlbumItem) -> Unit,
    val openAlbum: (String) -> Unit,
    val openArtist: (String) -> Unit,
    val openLiked: () -> Unit,
    val seeSongs: (YourMix) -> Unit,
    val notToday: (PickKind) -> Unit,
    val lead: (String) -> Unit,
    /** Moves the web to the artist; calls the second argument on finish with the outcome. */
    val goTo: (ArtistItem, done: (WebMoveResult) -> Unit) -> Unit,
    /** Starts loading the current web's outer artist pages and clip details in the background. */
    val prefetchWeb: () -> Unit,
)

private const val ROW_SIDE = 20f
private const val ROW_ICON_GAP = 4f

/** What the Today part's height effect reads: the wanted height, where the part starts, and the viewport, in design units. */
private data class TodayView(
    val wanted: Float?,
    val top: Float,
    val viewport: Float,
)

/**
 * Style B's page: the top row, then the parts that have something to show. [scroll] is owned by the caller, so the
 * caller can restore it and scroll it to the top. [bottomInset] is the space the bottom bar and mini player take.
 */
@Composable
fun HomeBPage(
    state: HomePicksState,
    look: HomeLook,
    actions: HomeBActions,
    top: HomeTopButtons,
    mixLook: HomeMixLook,
    cubeSides: HomeCubeSides,
    scroll: ScrollState,
    bottomInset: Dp,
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
        HomeBSidewaysPage(
            state,
            look,
            actions,
            mixLook,
            cubeSides,
            scroll,
            bottomInset,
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
        val metrics = remember(maxWidth) { homeBMetrics(maxWidth.value) }
        val density = LocalDensity.current
        val fontScale = density.fontScale
        val webHeading = stringResource(Res.string.metroloop_homeb_web_heading)
        val usedHeading = stringResource(Res.string.metroloop_picks_used)
        // The layout last used, so sections do not move while picks are still arriving.
        val layoutHolder = remember(top, fontScale, webHeading, usedHeading) { arrayOfNulls<List<HomeBSection>>(1) }
        val layout = stableSections(layoutHolder[0], state, top, state.loading, fontScale, webHeading, usedHeading)
        layoutHolder[0] = layout
        val iconsOnly = top == HomeTopButtons.ICONS_ONLY
        // Design y 0 is the top of the screen and its first 44 units are the status bar, so only a taller bar moves the page.
        val realStatusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val pxPerUnit = density.density * metrics.scale
        val room = rememberHomeBRoom(look, LocalHomeBAnimations.current)
        // The Today part's height follows its cards but never moves what the reader is looking at (see planTodayHeight).
        val wantedToday = layout.firstOrNull { it.part == HomeBPart.TODAY }?.height
        var todayShown by remember { mutableFloatStateOf(-1f) }
        val shownToday = if (wantedToday != null && todayShown >= 0f) todayShown else wantedToday
        val drawnLayout = if (shownToday != null) withTodayHeight(layout, shownToday) else layout
        // T136: December's recap card goes under Your Mix and moves the parts below it down.
        val recapCard = rememberAdmittedRecap(recap, scroll).takeIf { drawnSections(drawnLayout, state).isNotEmpty() }
        val recapPlace = recapCard?.let { placeRecapB(drawnLayout) }
        val placement =
            homeBPagePlacement(recapPlace?.sections ?: drawnLayout, state, top, realStatusBar.value, metrics.scale).let {
                if (recapPlace == null) it else it.copy(contentEnd = maxOf(it.contentEnd, recapPlace.end + it.statusShift))
            }
        val scrollUnits: () -> Float = { scroll.value / pxPerUnit }
        // MetroLoop: T90
        val hasParts = placement.sections.isNotEmpty()
        val moreHeight = if (onExplore != null && hasParts) moreToExploreHeight(slate = true, fontScale) else 0f // T109
        val notice = homeEmptyNotice(settled, state.loading || busy, hasParts, online && !state.offline, failed)
        val todayTop = placement.sections.firstOrNull { it.section.part == HomeBPart.TODAY }?.top ?: 0f
        val view by rememberUpdatedState(TodayView(wantedToday, todayTop, viewportHeight.value / metrics.scale))
        LaunchedEffect(pxPerUnit) {
            snapshotFlow {
                val wanted = view.wanted
                val shown = if (todayShown < 0f) wanted else todayShown
                val zone =
                    if (wanted != null && shown != null) {
                        todayZone(view.top, shown, scroll.value / pxPerUnit, view.viewport)
                    } else {
                        null
                    }
                wanted to zone
            }.distinctUntilChanged().collect { (wanted, _) ->
                if (wanted == null) {
                    todayShown = -1f
                    return@collect
                }
                val shown = if (todayShown < 0f) wanted else todayShown
                val plan = planTodayHeight(shown, wanted, view.top, scroll.value / pxPerUnit, view.viewport)
                if (plan.action == TodayHeightAction.HOLD) return@collect
                todayShown = wanted
                if (plan.scrollDelta != 0f) {
                    // Only raw deltas: they never take the scroll's mutex, so a fling cannot cancel or be stopped by this.
                    val target = scroll.value + (plan.scrollDelta * pxPerUnit).roundToInt()
                    scroll.dispatchRawDelta(plan.scrollDelta * pxPerUnit)
                    // Once the page has been laid out at its new height, move any part the old height had clamped.
                    withFrameNanos { }
                    val rest = target - scroll.value
                    if (rest != 0) scroll.dispatchRawDelta(rest.toFloat())
                }
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .homeBBackground(room, pxPerUnit) { scroll.value }
                .fadeUnderClock { scroll.value }
                .verticalScroll(scroll),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = viewportHeight)
                    .then(if (notice == null) Modifier.height(metrics.dp(placement.contentEnd + moreHeight) + bottomInset) else Modifier),
            ) {
                // MetroLoop: T90 no part to show: the line sits under the top row and the page is as tall as it needs
                if (notice != null) {
                    HomeEmptyNoticeView(
                        notice,
                        look,
                        metrics.scale,
                        Modifier.padding(top = metrics.dp(placement.contentEnd + HOME_EMPTY_GAP), bottom = bottomInset),
                        onRetry = onRetry,
                        retryEnabled = !busy,
                    )
                }
                // MetroLoop: T140 no part yet and nothing to say: the load is still on its way
                if (!settled && notice == null && !hasParts) {
                    HomeLoadingSign(
                        look,
                        metrics.scale,
                        LocalHomeBAnimations.current,
                        // Under the top row: the reserved Your Mix slot makes contentEnd a whole screen down.
                        Modifier.padding(top = metrics.dp(placement.topRowTop + HOME_B_TOP_ROW_BAND_HEIGHT + HOME_EMPTY_GAP)),
                    )
                }
                if (onExplore != null && moreHeight > 0f) {
                    MoreToExplore(state, look, metrics.scale, onExplore, Modifier.offset(y = metrics.dp(placement.contentEnd)))
                }
                val drawCard: @Composable () -> Unit = {
                    if (recapCard != null && recapPlace != null) {
                        val cardTop = metrics.dp(recapPlace.top + placement.statusShift)
                        RecapCardSlate(recapCard, look, rememberRecapSizes(pageWidth, look.style), Modifier.offset(y = cardTop))
                    }
                }
                if (placement.sections.none { it.section.part == HomeBPart.MIX }) drawCard()
                placement.sections.forEach { drawn ->
                    val sceneTop = drawn.top
                    Box(
                        Modifier
                            .offset(y = metrics.dp(sceneTop))
                            .fillMaxWidth()
                            .height(metrics.dp(drawn.section.height)),
                    ) {
                        when (drawn.section.part) {
                            HomeBPart.MIX -> HomeBMix(state, look, metrics, sceneTop, scrollUnits, actions, mixLook, cubeSides)
                            HomeBPart.TODAY -> HomeBToday(state, look, metrics, sceneTop, drawn.section.height, scrollUnits, actions)
                            HomeBPart.NEW -> HomeBNew(state, look, metrics, sceneTop, scrollUnits, actions)
                            HomeBPart.WEB -> HomeBWeb(state, look, metrics, sceneTop, scrollUnits, actions)
                            HomeBPart.USED -> HomeBUsed(state, look, metrics, actions, drawn.section.height)
                        }
                    }
                    // After Your Mix in reading order too.
                    if (drawn.section.part == HomeBPart.MIX) drawCard()
                }
                HomeBTopRow(look, metrics, iconsOnly, placement.topRowTop, actions, accountButton)
            }
        }
    }
}

@Composable
private fun HomeBTopRow(
    look: HomeLook,
    metrics: HomeBMetrics,
    iconsOnly: Boolean,
    bandTop: Float,
    actions: HomeBActions,
    accountButton: @Composable (Modifier) -> Unit,
) {
    val label = stringResource(Res.string.metroloop_home_liked_music)
    Box(
        Modifier
            .offset(y = metrics.dp(bandTop))
            .fillMaxWidth()
            .height(metrics.dp(HOME_B_TOP_ROW_BAND_HEIGHT))
            .padding(horizontal = metrics.dp(ROW_SIDE)),
    ) {
        if (iconsOnly) {
            Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
                LikedButton(look, label, actions.openLiked, withName = false)
                Box(Modifier.width(metrics.dp(ROW_ICON_GAP)))
                accountButton(Modifier.size(metrics.dp(HOME_B_TOP_ROW_BAND_HEIGHT)))
            }
        } else {
            LikedButton(look, label, actions.openLiked, withName = true, modifier = Modifier.align(Alignment.CenterStart))
            // The app wraps its button in its own Box, so an align passed to it would land on a child of that Box and do nothing.
            Box(Modifier.align(Alignment.CenterEnd)) { accountButton(Modifier.size(metrics.dp(HOME_B_TOP_ROW_BAND_HEIGHT))) }
        }
    }
}

/** T138: the heart alone, for the sideways page. */
@Composable
internal fun HomeBHeart(
    look: HomeLook,
    onClick: () -> Unit,
) = LikedButton(look, stringResource(Res.string.metroloop_home_liked_music), onClick, withName = false)

/** The red heart, with "Liked music" beside it when [withName]. At least 48 dp tall and wide. */
@Composable
private fun LikedButton(
    look: HomeLook,
    label: String,
    onClick: () -> Unit,
    withName: Boolean,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "likedPress")
    Row(
        modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .graphicsLayer {
                scaleX = press
                scaleY = press
            }.clip(RoundedCornerShape(2.dp))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            MetrolistIcons.Filled.Favorite,
            contentDescription = if (withName) null else label,
            tint = look.heart,
            modifier = Modifier.padding(horizontal = if (withName) 0.dp else 11.5.dp).size(if (withName) 21.dp else 25.dp),
        )
        if (withName) {
            Text(
                label,
                modifier = Modifier.padding(start = 10.dp, end = 8.dp),
                color = look.ink,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                letterSpacing = (-0.03).em,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The plain label the stub parts draw, so the page can be seen before the real parts exist. */
@Composable
internal fun HomeBStubLabel(
    text: String,
    look: HomeLook,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = look.inkSoft, fontFamily = homeFontFamily(), fontWeight = FontWeight.Medium, fontSize = 20.sp)
    }
}
