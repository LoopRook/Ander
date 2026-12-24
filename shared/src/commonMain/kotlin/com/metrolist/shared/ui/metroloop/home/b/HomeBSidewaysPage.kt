/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138: Slate's Home on a phone held sideways. Music: Your Mix stands on the left, the other parts scroll on the right.
 * Podcasts: the episode to carry on with on the left, Your shows and the rest on the right.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_home_side_podcasts
import com.metrolist.shared.generated.resources.metroloop_homeb_web_heading
import com.metrolist.shared.generated.resources.metroloop_picks_used
import com.metrolist.shared.generated.resources.metroloop_podcast_dial_desc
import com.metrolist.shared.generated.resources.metroloop_podcast_dial_label
import com.metrolist.shared.generated.resources.metroloop_podcast_swap
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.settings.HomeCubeSides
import com.metrolist.shared.settings.HomeMixLook
import com.metrolist.shared.settings.HomeTopButtons
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.metroloop.explore.MoreToExplore
import com.metrolist.shared.ui.metroloop.explore.moreToExploreHeight
import com.metrolist.shared.ui.metroloop.home.HomeEmptyNoticeView
import com.metrolist.shared.ui.metroloop.home.HomeLoadingSign
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.LOADING_SIGN_HEIGHT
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
import com.metrolist.shared.ui.metroloop.home.podcasts.Episode
import com.metrolist.shared.ui.metroloop.home.podcasts.PlayedSwipeHolder
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.canMarkPlayed
import com.metrolist.shared.ui.metroloop.home.podcasts.leftMs
import com.metrolist.shared.ui.metroloop.home.podcasts.markPlayedAction
import com.metrolist.shared.ui.metroloop.home.podcasts.swipeAwayToPlayed
import com.metrolist.shared.ui.metroloop.home.podcasts.swipeThresholdDp
import com.metrolist.shared.ui.metroloop.home.sidewaysBelowButtons
import com.metrolist.shared.ui.metroloop.home.sidewaysButtonsWidth
import com.metrolist.shared.ui.metroloop.home.sidewaysStack
import org.jetbrains.compose.resources.stringResource

/** The upright parts are laid out from a side padding of 20; moved this far out they line up with the headings at 8. */
private const val UPRIGHT_PART_SHIFT = 12f
private const val NEW_GAP = 50f
private const val PART_GAP = 26f
private const val END_MARGIN = 12f

/** How much higher the middle of a sideways screen is than the 380 the upright scenes stand straight at. */
private const val MIDDLE_HIGHER = 180f

private val NoScroll: () -> Float = { 0f }

/** The music side's right column: every upright part but Your Mix, with the sideways heights of the two that have their own. */
fun homeBSidewaysParts(
    sections: List<HomeBSection>,
    scale: Float,
): List<SidewaysPart<HomeBPart>> =
    sidewaysStack(
        sections.filter { it.part != HomeBPart.MIX }.map {
            when (it.part) {
                HomeBPart.TODAY -> SidewaysPiece(it.part, HOME_B_TODAY_SIDEWAYS_HEIGHT, PART_GAP, heading = 0f)
                HomeBPart.NEW -> SidewaysPiece(it.part, SIDEWAYS_NEW_HEIGHT, NEW_GAP, heading = 0f)
                else -> SidewaysPiece(it.part, it.height, PART_GAP, heading = null)
            }
        },
        scale,
    )

@Composable
internal fun HomeBSidewaysPage(
    state: HomePicksState,
    look: HomeLook,
    actions: HomeBActions,
    mixLook: HomeMixLook,
    cubeSides: HomeCubeSides,
    scroll: ScrollState,
    bottomInset: Dp,
    accountButton: @Composable (Modifier) -> Unit,
    settled: Boolean,
    online: Boolean,
    busy: Boolean,
    failed: Boolean,
    onRetry: () -> Unit,
    onExplore: (() -> Unit)?,
) {
    val density = LocalDensity.current
    val webHeading = stringResource(Res.string.metroloop_homeb_web_heading)
    val usedHeading = stringResource(Res.string.metroloop_picks_used)
    val top = HomeTopButtons.ICONS_ONLY
    val layoutHolder = remember(density.fontScale, webHeading, usedHeading) { arrayOfNulls<List<HomeBSection>>(1) }
    val layout = stableSections(layoutHolder[0], state, top, state.loading, density.fontScale, webHeading, usedHeading)
    layoutHolder[0] = layout
    val drawn = drawnSections(layout, state)
    val hasMix = drawn.any { it.part == HomeBPart.MIX }
    val notice = homeEmptyNotice(settled, state.loading || busy, drawn.isNotEmpty(), online && !state.offline, failed)
    val moreHeight = if (onExplore != null && drawn.isNotEmpty()) moreToExploreHeight(slate = true, density.fontScale) else 0f

    fun end(
        columns: SidewaysColumns,
        stack: List<SidewaysPart<HomeBPart>>,
    ) = stack.lastOrNull()?.end ?: sidewaysBelowButtons(columns.rightScale)
    // MetroLoop: T140 first load only: no part yet, and the first refresh has not returned
    val signing = !settled && notice == null && drawn.isEmpty()
    val signHeight = if (signing) LOADING_SIGN_HEIGHT else 0f
    SidewaysPage(
        bottomInset = bottomInset,
        scroll = scroll,
        parts = { homeBSidewaysParts(drawn, it.rightScale) },
        rightEnd = { columns, stack -> end(columns, stack) + signHeight + moreHeight + END_MARGIN },
        firstButton = { _, _ -> HomeBHeart(look, actions.openLiked) },
        accountButton = accountButton,
        left =
            if (hasMix) {
                { columns ->
                    HomeBMix(state, look, HomeBMetrics(columns.leftScale), 0f, NoScroll, actions, mixLook, cubeSides, sideways = true)
                }
            } else {
                null
            },
    ) { columns, stack ->
        val metrics = HomeBMetrics(columns.rightScale)
        val pxPerUnit = density.density * metrics.scale
        val scrollUnits: () -> Float = { if (pxPerUnit > 0f) scroll.value / pxPerUnit else 0f }
        stack.forEachIndexed { index, part ->
            val own = part.part == HomeBPart.TODAY || part.part == HomeBPart.NEW
            val shift = if (own) 0f else UPRIGHT_PART_SHIFT
            val width = if (own) columns.rightUnits else HOME_B_DESIGN_WIDTH
            val reserve = if (index == 0) sidewaysButtonsWidth(columns.rightScale) else 0f
            Box(
                Modifier
                    .offset(x = metrics.dp(-shift), y = metrics.dp(part.top))
                    .size(metrics.dp(width), metrics.dp(part.height)),
            ) {
                when (part.part) {
                    HomeBPart.TODAY -> {
                        val scene = SidewaysToday(columns.rightUnits - TODAY_SIDES, reserve)
                        // The panels size their own text with the column, so only the phone's setting is capped here.
                        SidewaysText(1f) { HomeBToday(state, look, metrics, part.top, part.height, scrollUnits, actions, scene) }
                    }

                    HomeBPart.NEW -> {
                        SidewaysText(metrics.scale) {
                            val heading = columns.rightUnits - UPRIGHT_PART_SHIFT - reserve
                            SidewaysNew(state.releases, look, metrics.scale, columns.rightUnits, heading, actions)
                        }
                    }

                    HomeBPart.WEB -> {
                        HomeBWeb(state, look, metrics, part.top, scrollUnits, actions)
                    }

                    HomeBPart.USED -> {
                        HomeBUsed(state, look, metrics, actions, part.height)
                    }

                    HomeBPart.MIX -> {}
                }
            }
        }
        if (signing) {
            HomeLoadingSign(
                look,
                metrics.scale,
                LocalHomeBAnimations.current,
                Modifier.padding(top = metrics.dp(sidewaysBelowButtons(metrics.scale))),
            )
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

/** What the Today scene leaves free at the column's two sides. */
private const val TODAY_SIDES = 27f

/** The podcast side's right column: Your shows first, as the approved mockup has it. */
fun homeBPodcastSidewaysParts(
    sections: List<PodcastSection>,
    scale: Float,
): List<SidewaysPart<PodcastPart>> {
    val order = listOf(PodcastPart.SHOWS, PodcastPart.NEW_ACCOUNT, PodcastPart.TIME, PodcastPart.POPULAR)
    return sidewaysStack(
        order.mapNotNull { part -> sections.firstOrNull { it.part == part } }.map {
            val heading = if (it.part == PodcastPart.SHOWS) PODCAST_LIST_HEADING_TOP else null
            SidewaysPiece(it.part, it.height, gap = 0f, heading = heading)
        },
        scale,
    )
}

/** [sections] gives the upright page's parts at a scale; only their places are new. */
@Composable
internal fun HomeBPodcastSidewaysPage(
    state: PodcastHomeState,
    sections: (scale: Float) -> List<PodcastSection>,
    shows: (sortShift: Float) -> ShowsPageContext,
    look: HomeLook,
    actions: HomeBPodcastActions,
    swipes: PlayedSwipeHolder,
    scroll: ScrollState,
    bottomInset: Dp,
    accountButton: @Composable (Modifier) -> Unit,
) {
    val density = LocalDensity.current
    // MetroLoop: T140 first load
    val signing = !state.loaded && state.loading
    val signHeight = if (signing) LOADING_SIGN_HEIGHT else 0f
    SidewaysPage(
        bottomInset = bottomInset,
        scroll = scroll,
        parts = { homeBPodcastSidewaysParts(sections(it.rightScale), it.rightScale) },
        rightEnd = { columns, stack -> (stack.lastOrNull()?.end ?: sidewaysBelowButtons(columns.rightScale)) + signHeight + END_MARGIN },
        firstButton = { _, _ -> HomeBSaved(look, actions.openSaved) },
        accountButton = accountButton,
        left = { columns ->
            val metrics = HomeBMetrics(columns.leftScale)
            if (state.carryOn.isEmpty()) {
                val text = stringResource(Res.string.metroloop_home_side_podcasts)
                val sp = rememberFittedSp(text, 56f, 24f, metrics.px(340f), metrics.px(300f), 1, BIG_TITLE_LINE, -0.06f)
                BigTitleText(text, look.ink, sp, Modifier.offset(metrics.dp(18f), metrics.dp(28f)))
            } else {
                PodcastCarrySideways(state.carryOn, look, metrics, actions, swipes)
            }
        },
    ) { columns, stack ->
        val metrics = HomeBMetrics(columns.rightScale)
        val pxPerUnit = density.density * metrics.scale
        // The scenes stand upright at the middle of the screen and lean above and below it; here the middle is higher up.
        val scrollUnits: () -> Float = { if (pxPerUnit > 0f) scroll.value / pxPerUnit - MIDDLE_HIGHER else 0f }
        // MetroLoop: T140 first load: the lead shape, under the buttons
        if (signing) {
            HomeLoadingSign(
                look,
                metrics.scale,
                LocalHomeBAnimations.current,
                Modifier.padding(top = metrics.dp(sidewaysBelowButtons(metrics.scale))),
            )
        }
        stack.forEachIndexed { index, part ->
            Box(
                Modifier
                    .offset(y = metrics.dp(part.top))
                    .size(metrics.dp(HOME_B_DESIGN_WIDTH), metrics.dp(part.height)),
            ) {
                when (part.part) {
                    PodcastPart.SHOWS -> {
                        val box = showsSortBox(ShowsMetrics(metrics.scale, density.fontScale))
                        val limit = columns.rightUnits - sidewaysButtonsWidth(columns.rightScale)
                        val shift = if (index == 0) maxOf(0f, box.left + box.size - limit) else 0f
                        PodcastShows(state, look, metrics, part.top, part.height, scrollUnits, shows(shift))
                    }

                    PodcastPart.NEW_ACCOUNT -> {
                        PodcastNewAccount(state, look, metrics, actions)
                    }

                    PodcastPart.TIME -> {
                        PodcastTime(state, look, metrics, part.top, scrollUnits, actions)
                    }

                    PodcastPart.POPULAR -> {
                        PodcastSuggested(state.suggested, look, metrics, part.top, part.height, scrollUnits, actions)
                    }

                    PodcastPart.TITLE, PodcastPart.CARRY_ON -> {}
                }
            }
        }
    }
}

private const val PANEL_LEFT = 16f
private const val PANEL_TOP = 30f
private const val PANEL_WIDTH = 340f
private const val PANEL_HEIGHT = 294f
private const val PANEL_PAD = 18f
private const val COVER = 186f
private const val SWAP_COVER = 48f
private const val SWAP_GAP = 8f
private val PLAY = Place(322f, 256f, 62f, 62f, 0f)
private val SquareShape = RoundedCornerShape(2.dp)

/**
 * The episode to carry on with as one panel: its title, the minutes left written big, its cover and the red play button. The one
 * or two others that wait (cubes upright) are small covers in the panel's corner; a tap swaps one in.
 */
@Composable
private fun PodcastCarrySideways(
    episodes: List<Episode>,
    look: HomeLook,
    metrics: HomeBMetrics,
    actions: HomeBPodcastActions,
    swipes: PlayedSwipeHolder,
) {
    val topIds = carryIds(episodes)
    var order by remember(topIds) { mutableStateOf(topIds) }
    val shown = resolveCarry(episodes, order)
    val lead = shown.first()
    val others = shown.drop(1)
    val number = dialNumber(lead.leftMs)
    val canMark = canMarkPlayed(lead)
    val titleWidth = PANEL_WIDTH - 2 * PANEL_PAD - others.size * (SWAP_COVER + SWAP_GAP)
    val title = lead.song.title
    val titleSp = rememberFittedSp(title, 30f, 16f, metrics.px(titleWidth), metrics.px(66f), 2, 1.02f, -0.05f)
    Box(
        Modifier
            .fillMaxSize()
            .swipeAwayToPlayed(
                enabled = canMark,
                resetKey = lead.song.id,
                thresholdDp = swipeThresholdDp(metrics.scale),
                animationsOn = LocalHomeBAnimations.current,
                onPlayed = { swipes.markPlayed(lead) },
            ).markPlayedAction(canMark) { swipes.markPlayed(lead) },
    ) {
        Box(
            Modifier
                .offset(metrics.dp(PANEL_LEFT), metrics.dp(PANEL_TOP))
                .size(metrics.dp(PANEL_WIDTH), metrics.dp(PANEL_HEIGHT))
                .homeBPanel(look),
        ) {
            Text(
                text = title,
                color = PodcastInk,
                fontFamily = homeFontFamily(),
                fontWeight = FontWeight.Bold,
                fontSize = titleSp.sp,
                lineHeight = (titleSp * 1.02f).sp,
                letterSpacing = (-0.05).em,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.offset(metrics.dp(PANEL_PAD), metrics.dp(14f)).width(metrics.dp(titleWidth)),
            )
            AsyncImage(
                url = lead.song.displayThumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.align(Alignment.BottomEnd).size(metrics.dp(COVER)).clip(SquareShape),
            )
            if (number != null) {
                CarryMinutes(number, metrics, Modifier.align(Alignment.BottomStart))
            }
        }
        others.forEachIndexed { index, episode ->
            val description = stringResource(Res.string.metroloop_podcast_swap, episode.song.title)
            val right = PANEL_LEFT + PANEL_WIDTH - PANEL_PAD + SWAP_GAP
            Box(
                Modifier
                    .offset(metrics.dp(right - (others.size - index) * (SWAP_COVER + SWAP_GAP)), metrics.dp(PANEL_TOP + 18f))
                    .size(metrics.dp(SWAP_COVER))
                    .clip(SquareShape)
                    .background(look.panelDark)
                    .semantics { contentDescription = description }
                    .clickable(role = Role.Button) { order = swapLead(order, index + 1) },
            ) {
                AsyncImage(
                    url = episode.song.displayThumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        PodcastPlayButton(lead, PLAY, 0f, look, metrics, actions, iconSize = metrics.dp(30f))
    }
}

/** The minutes left, as big as fits beside the cover, over their label. */
@Composable
private fun CarryMinutes(
    number: String,
    metrics: HomeBMetrics,
    modifier: Modifier,
) {
    val description = stringResource(Res.string.metroloop_podcast_dial_desc, number)
    val sp = rememberFittedSp(number, 92f, 30f, metrics.px(PANEL_WIDTH - COVER - PANEL_PAD - 8f), metrics.px(110f), 1, 1f, -0.06f)
    Box(
        modifier
            .size(metrics.dp(PANEL_WIDTH - COVER - 8f), metrics.dp(140f))
            .semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Text(
            text = number,
            color = PodcastInk,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Bold,
            fontSize = sp.sp,
            lineHeight = sp.sp,
            letterSpacing = (-0.06).em,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = metrics.dp(PANEL_PAD), bottom = metrics.dp(32f)),
        )
        Text(
            text = stringResource(Res.string.metroloop_podcast_dial_label),
            color = PodcastInkSoft,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = metrics.dp(PANEL_PAD), bottom = metrics.dp(14f)),
        )
    }
}
