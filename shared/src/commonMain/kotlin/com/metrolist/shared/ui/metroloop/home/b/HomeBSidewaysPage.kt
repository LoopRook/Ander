/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138, T146: Slate's Home on a phone held sideways. Music: the parts scroll on the left, Your Mix stands still on the right.
 * Podcasts: How long have you got and the rest on the left, the episode to carry on with on the right.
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
import androidx.compose.ui.geometry.Rect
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
import com.metrolist.shared.generated.resources.metroloop_homea_carry_on
import com.metrolist.shared.generated.resources.metroloop_homeb_web_heading
import com.metrolist.shared.generated.resources.metroloop_picks_used
import com.metrolist.shared.generated.resources.metroloop_podcast_dial_desc
import com.metrolist.shared.generated.resources.metroloop_podcast_dial_label
import com.metrolist.shared.generated.resources.metroloop_podcast_swap
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.settings.HomeCubeSides
import com.metrolist.shared.settings.HomeMixLook
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeTopButtons
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.metroloop.explore.MoreToExplore
import com.metrolist.shared.ui.metroloop.explore.moreToExploreHeight
import com.metrolist.shared.ui.metroloop.home.HomeEmptyNoticeView
import com.metrolist.shared.ui.metroloop.home.HomeLoadingSign
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.LOADING_SIGN_HEIGHT
import com.metrolist.shared.ui.metroloop.home.SIDEWAYS_HEADING_TOP
import com.metrolist.shared.ui.metroloop.home.SIDEWAYS_NEW_HEIGHT
import com.metrolist.shared.ui.metroloop.home.SidewaysColumns
import com.metrolist.shared.ui.metroloop.home.SidewaysNew
import com.metrolist.shared.ui.metroloop.home.SidewaysPage
import com.metrolist.shared.ui.metroloop.home.SidewaysPart
import com.metrolist.shared.ui.metroloop.home.SidewaysPiece
import com.metrolist.shared.ui.metroloop.home.SidewaysText
import com.metrolist.shared.ui.metroloop.home.homeEmptyNotice
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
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
import com.metrolist.shared.ui.metroloop.home.sidewaysStack
import com.metrolist.shared.ui.metroloop.home.sidewaysTouch
import org.jetbrains.compose.resources.stringResource

/** The upright parts are laid out from a side padding of 20; moved this far out they line up with the headings at 8. */
private const val UPRIGHT_PART_SHIFT = 12f
private const val NEW_GAP = 50f
private const val PART_GAP = 26f
private const val END_MARGIN = 12f

/** How much higher the middle of a sideways screen is than the 380 the upright scenes stand straight at. */
private const val MIDDLE_HIGHER = 180f

private val NoScroll: () -> Float = { 0f }

/** The music side's list: every upright part but Your Mix, with the sideways heights of the two that have their own. */
fun homeBSidewaysParts(sections: List<HomeBSection>): List<SidewaysPart<HomeBPart>> =
    sidewaysStack(
        sections.mapNotNull {
            when (it.part) {
                HomeBPart.TODAY -> SidewaysPiece(it.part, HOME_B_TODAY_SIDEWAYS_HEIGHT, PART_GAP, heading = 0f)
                HomeBPart.NEW -> SidewaysPiece(it.part, SIDEWAYS_NEW_HEIGHT, NEW_GAP, heading = 0f)
                HomeBPart.WEB -> SidewaysPiece(it.part, it.height, PART_GAP, heading = WEB_HEADING_TOP)
                HomeBPart.USED -> SidewaysPiece(it.part, it.height, PART_GAP, heading = USED_HEADING_TOP)
                HomeBPart.MIX -> null
            }
        },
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

    fun end(stack: List<SidewaysPart<HomeBPart>>) = stack.lastOrNull()?.end ?: SIDEWAYS_HEADING_TOP
    // MetroLoop: T140 first load only: no part yet, and the first refresh has not returned
    val signing = !settled && notice == null && drawn.isEmpty()
    val signHeight = if (signing) LOADING_SIGN_HEIGHT else 0f
    SidewaysPage(
        bottomInset = bottomInset,
        scroll = scroll,
        parts = { homeBSidewaysParts(drawn) },
        listEnd = { _, stack -> end(stack) + signHeight + moreHeight + END_MARGIN },
        firstButton = { _, _ -> HomeBHeart(look, actions.openLiked) },
        accountButton = accountButton,
        fixed =
            if (hasMix) {
                { columns ->
                    HomeBMix(
                        state,
                        look,
                        HomeBMetrics(columns.fixedScale),
                        0f,
                        NoScroll,
                        actions,
                        mixLook,
                        cubeSides,
                        titleEnd = columns.fixedTitleEnd,
                    )
                }
            } else {
                null
            },
    ) { columns, stack ->
        val metrics = HomeBMetrics(columns.listScale)
        val pxPerUnit = density.density * metrics.scale
        val scrollUnits: () -> Float = { if (pxPerUnit > 0f) scroll.value / pxPerUnit else 0f }
        stack.forEach { part ->
            val own = part.part == HomeBPart.TODAY || part.part == HomeBPart.NEW
            val shift = if (own) 0f else UPRIGHT_PART_SHIFT
            val width = if (own) columns.listUnits else HOME_B_DESIGN_WIDTH
            Box(
                Modifier
                    .offset(x = metrics.dp(-shift), y = metrics.dp(part.top))
                    .size(metrics.dp(width), metrics.dp(part.height)),
            ) {
                when (part.part) {
                    HomeBPart.TODAY -> {
                        val scene = SidewaysToday(columns.listUnits - TODAY_SIDES)
                        // The panels size their own text with the column, so only the phone's setting is capped here.
                        SidewaysText(1f) { HomeBToday(state, look, metrics, part.top, part.height, scrollUnits, actions, scene) }
                    }

                    HomeBPart.NEW -> {
                        SidewaysText(metrics.scale) {
                            SidewaysNew(state.releases, look, metrics.scale, columns.listUnits, actions)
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
                Modifier.padding(top = metrics.dp(SIDEWAYS_HEADING_TOP)),
            )
        }
        if (notice != null) {
            HomeEmptyNoticeView(
                notice,
                look,
                metrics.scale,
                Modifier.padding(top = metrics.dp(SIDEWAYS_HEADING_TOP)),
                onRetry = onRetry,
                retryEnabled = !busy,
            )
        }
        if (onExplore != null && moreHeight > 0f) {
            MoreToExplore(state, look, metrics.scale, onExplore, Modifier.offset(y = metrics.dp(end(stack))))
        }
    }
}

/** What the Today scene leaves free at the column's two sides. */
private const val TODAY_SIDES = 27f

/** The podcast side's list: How long have you got first, then Your shows (the owner's order). */
fun homeBPodcastSidewaysParts(sections: List<PodcastSection>): List<SidewaysPart<PodcastPart>> {
    val order = listOf(PodcastPart.TIME, PodcastPart.SHOWS, PodcastPart.NEW_ACCOUNT, PodcastPart.POPULAR)
    return sidewaysStack(
        order.mapNotNull { part -> sections.firstOrNull { it.part == part } }.map {
            val heading =
                when (it.part) {
                    PodcastPart.SHOWS, PodcastPart.POPULAR -> PODCAST_LIST_HEADING_TOP
                    PodcastPart.TIME -> PODCAST_TIME_HEADING_TOP
                    else -> null
                }
            SidewaysPiece(it.part, it.height, gap = 0f, heading = heading)
        },
    )
}

/** [sections] gives the upright page's parts at a scale; only their places are new. */
@Composable
internal fun HomeBPodcastSidewaysPage(
    state: PodcastHomeState,
    sections: (scale: Float) -> List<PodcastSection>,
    shows: ShowsPageContext,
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
        parts = { homeBPodcastSidewaysParts(sections(it.listScale)) },
        listEnd = { _, stack -> (stack.lastOrNull()?.end ?: SIDEWAYS_HEADING_TOP) + signHeight + END_MARGIN },
        firstButton = { _, _ -> HomeBSaved(look, actions.openSaved) },
        accountButton = accountButton,
        heading =
            if (state.carryOn.isNotEmpty()) {
                { columns -> CarryOnHeading(look, columns) }
            } else {
                null
            },
        fixed = { columns ->
            val metrics = HomeBMetrics(columns.fixedScale)
            if (state.carryOn.isEmpty()) {
                val text = stringResource(Res.string.metroloop_home_side_podcasts)
                val room = metrics.px((columns.fixedTitleEnd - TITLE_LEFT).coerceAtLeast(0f))
                val sp = rememberFittedSp(text, TITLE_SP, 16f, room, metrics.px(80f), 1, BIG_TITLE_LINE, -0.06f)
                BigTitleText(text, look.ink, sp, Modifier.offset(metrics.dp(TITLE_LEFT), metrics.dp(columns.fixedTitleLine - sp / 2f)))
            } else {
                PodcastCarrySideways(state.carryOn, look, metrics, actions, swipes, columns.fixedUnderButtons)
            }
        },
    ) { columns, stack ->
        val metrics = HomeBMetrics(columns.listScale)
        val pxPerUnit = density.density * metrics.scale
        // The scenes stand upright at the middle of the screen and lean above and below it; here the middle is higher up.
        val scrollUnits: () -> Float = { if (pxPerUnit > 0f) scroll.value / pxPerUnit - MIDDLE_HIGHER else 0f }
        // MetroLoop: T140 first load: the lead shape, at the top of the list
        if (signing) {
            HomeLoadingSign(
                look,
                metrics.scale,
                LocalHomeBAnimations.current,
                Modifier.padding(top = metrics.dp(SIDEWAYS_HEADING_TOP)),
            )
        }
        stack.forEach { part ->
            Box(
                Modifier
                    .offset(y = metrics.dp(part.top))
                    .size(metrics.dp(HOME_B_DESIGN_WIDTH), metrics.dp(part.height)),
            ) {
                when (part.part) {
                    PodcastPart.SHOWS -> {
                        PodcastShows(state, look, metrics, part.top, part.height, scrollUnits, shows)
                    }

                    PodcastPart.NEW_ACCOUNT -> {
                        PodcastNewAccount(state, look, metrics, actions)
                    }

                    PodcastPart.TIME -> {
                        PodcastTime(state, look, metrics, part.top, scrollUnits, actions, wholeWords = true)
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

/** "Podcasts" beside the round buttons, while there is nothing to carry on with. */
private const val TITLE_LEFT = 18f
private const val TITLE_SP = 56f

/** T146: where Slate's "Carry on" stands in the fixed column, in dp: [left] with its side padding, [end] of its words. */
internal data class CarryHeadingPlace(
    val left: Float,
    val end: Float,
)

/** The words start at the panel's edge and end before the round buttons; the heading brings its side padding at the list's scale. */
internal fun carryHeadingPlace(columns: SidewaysColumns): CarryHeadingPlace {
    val left = columns.fixedLeft + PANEL_LEFT * columns.fixedScale - HEADING_SIDE * columns.listScale
    return CarryHeadingPlace(left, maxOf(left, columns.fixedLeft + columns.fixedTitleEnd * columns.fixedScale))
}

/** T146: "Carry on" left of the round buttons, in the same size and on the same line as Your shows across the page. */
@Composable
private fun CarryOnHeading(
    look: HomeLook,
    columns: SidewaysColumns,
) {
    val scale = columns.listScale
    if (scale <= 0f) return
    val place = carryHeadingPlace(columns)
    val width = place.end - place.left
    Box(Modifier.offset(x = place.left.dp).width(width.dp)) {
        PodcastHeading(
            stringResource(Res.string.metroloop_homea_carry_on),
            look,
            HomeBMetrics(scale),
            top = 0f,
            width = width / scale,
            // The box ends where the words may, so the heading needs no side padding there.
            endReserve = -HEADING_SIDE,
            // The panel right under it stands still, so large text grows only as far as the panel's top.
            maxHeight = columns.fixedHeadingRoom / scale,
        )
    }
}

/** T146: the panel and its play button stand a little left of the column's middle, so the button keeps clear of the screen's edge. */
private const val PANEL_LEFT = 10f
private const val PANEL_BOTTOM = 324f
private const val PANEL_WIDTH = 340f
private const val PANEL_PAD = 18f
private const val COVER = 160f
private const val SWAP_COVER = 48f
private const val SWAP_GAP = 8f
private const val SWAP_TOUCH_DP = 48f
private val PLAY = Place(316f, 256f, 62f, 62f, 0f)

/** T146: how big the play button's touch area may get: from its middle to the screen's edge. */
private const val PLAY_TOUCH_MOST = 74f

/** T146: the play button's touch area at [scale], in the fixed column's units. */
internal fun carryPlayBox(scale: Float): Rect {
    val out = (sidewaysTouch(PLAY.width, scale, PLAY_TOUCH_MOST) - PLAY.width) / 2f
    return Rect(PLAY.left, PLAY.top, PLAY.left + PLAY.width, PLAY.top + PLAY.height).inflate(out)
}

/** The panel for one that starts at [top], and the big cover in its corner. */
internal fun carryPanel(top: Float) = Rect(PANEL_LEFT, top, PANEL_LEFT + PANEL_WIDTH, PANEL_BOTTOM)

internal fun carryCover() = carryPanel(0f).let { Rect(it.right - COVER, it.bottom - COVER, it.right, it.bottom) }

/** T146: a small cover's touch area: 48 dp, or in a split window as much as there is between the panel's top and the big cover. */
internal fun carrySwapTouch(
    scale: Float,
    top: Float,
): Float = sidewaysTouch(SWAP_COVER, scale, carryCover().top - top)

/** T146: from one small cover to the next: as drawn, or more where a finger needs it. */
internal fun carrySwapStep(
    scale: Float,
    top: Float,
): Float = maxOf(SWAP_COVER + SWAP_GAP, carrySwapTouch(scale, top))

/** Where a small cover is drawn, [fromLast] places left of the last one. */
internal fun carrySwapCover(
    scale: Float,
    top: Float,
    fromLast: Int,
): Rect {
    val right = PANEL_LEFT + PANEL_WIDTH - PANEL_PAD - fromLast * carrySwapStep(scale, top)
    return Rect(right - SWAP_COVER, top + PANEL_PAD, right, top + PANEL_PAD + SWAP_COVER)
}

/** Its touch area: around the cover's middle, moved in where it would leave the panel or reach the big cover. */
internal fun carrySwapBox(
    scale: Float,
    top: Float,
    fromLast: Int,
): Rect {
    val touch = carrySwapTouch(scale, top)
    val middle = carrySwapCover(scale, top, fromLast).center
    val left = minOf(middle.x - touch / 2f, carryPanel(top).right - touch)
    val y = (middle.y - touch / 2f).coerceIn(top, maxOf(top, carryCover().top - touch))
    return Rect(left, y, left + touch, y + touch)
}

private val SquareShape = RoundedCornerShape(2.dp)

/**
 * The episode to carry on with as one panel: its title, the minutes left written big, its cover and the red play button. The one
 * or two others that wait (cubes upright) are small covers in the panel's corner; a tap swaps one in. The panel starts at [top].
 */
@Composable
private fun PodcastCarrySideways(
    episodes: List<Episode>,
    look: HomeLook,
    metrics: HomeBMetrics,
    actions: HomeBPodcastActions,
    swipes: PlayedSwipeHolder,
    top: Float,
) {
    val topIds = carryIds(episodes)
    var order by remember(topIds) { mutableStateOf(topIds) }
    val shown = resolveCarry(episodes, order)
    val lead = shown.first()
    val others = shown.drop(1)
    val number = dialNumber(lead.leftMs)
    val canMark = canMarkPlayed(lead)
    val titleWidth = PANEL_WIDTH - 2 * PANEL_PAD - others.size * carrySwapStep(metrics.scale, top)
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
                .offset(metrics.dp(PANEL_LEFT), metrics.dp(top))
                .size(metrics.dp(PANEL_WIDTH), metrics.dp(PANEL_BOTTOM - top))
                .homeBPanel(look),
        ) {
            Text(
                text = title,
                color = PodcastInk,
                fontFamily = homeTitleFamily(HomeStyle.HOME_B),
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
            val box = carrySwapBox(metrics.scale, top, others.lastIndex - index)
            val cover = carrySwapCover(metrics.scale, top, others.lastIndex - index)
            Box(
                Modifier
                    .offset(metrics.dp(box.left), metrics.dp(box.top))
                    .size(metrics.dp(box.width))
                    .semantics { contentDescription = description }
                    .clickable(role = Role.Button) { order = swapLead(order, index + 1) },
            ) {
                AsyncImage(
                    url = episode.song.displayThumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .offset(metrics.dp(cover.left - box.left), metrics.dp(cover.top - box.top))
                            .size(metrics.dp(SWAP_COVER))
                            .clip(SquareShape)
                            .background(look.panelDark),
                )
            }
        }
        val playOut = PLAY.left - carryPlayBox(metrics.scale).left
        PodcastPlayButton(lead, PLAY, 0f, look, metrics, actions, iconSize = metrics.dp(30f), touchOut = playOut)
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
            fontFamily = homeTitleFamily(HomeStyle.HOME_B),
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
