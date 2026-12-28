/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T57: style B's podcast side. One background, the top row, and up to four parts placed from [podcastSections]. The
 * parts draw themselves (PodcastCarryOn, PodcastTime, PodcastShows); this file decides where each one goes.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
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
import androidx.compose.ui.zIndex
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_home_side_podcasts
import com.metrolist.shared.generated.resources.metroloop_podcast_friday
import com.metrolist.shared.generated.resources.metroloop_podcast_monday
import com.metrolist.shared.generated.resources.metroloop_podcast_saturday
import com.metrolist.shared.generated.resources.metroloop_podcast_saved
import com.metrolist.shared.generated.resources.metroloop_podcast_sunday
import com.metrolist.shared.generated.resources.metroloop_podcast_thursday
import com.metrolist.shared.generated.resources.metroloop_podcast_today
import com.metrolist.shared.generated.resources.metroloop_podcast_tuesday
import com.metrolist.shared.generated.resources.metroloop_podcast_wednesday
import com.metrolist.shared.generated.resources.metroloop_podcast_yesterday
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeCubeSides
import com.metrolist.shared.settings.HomeShowsOrderB
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeTopButtons
import com.metrolist.shared.state.PlayedProgressWriter
import com.metrolist.shared.ui.metroloop.home.HomeLoadingSign
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.LocalAnderHomeSideways
import com.metrolist.shared.ui.metroloop.home.fadeUnderClock
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.loadingSignDue
import com.metrolist.shared.ui.metroloop.home.podcasts.Episode
import com.metrolist.shared.ui.metroloop.home.podcasts.NEWS_DAYS
import com.metrolist.shared.ui.metroloop.home.podcasts.PlayedUndoBar
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsInputs
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsMetrics
import com.metrolist.shared.ui.metroloop.home.podcasts.TimeChoice
import com.metrolist.shared.ui.metroloop.home.podcasts.rememberPlayedSwipes
import com.metrolist.shared.ui.metroloop.home.podcasts.undoBarLookFor
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

/** What the podcast side's parts can ask the app to do. */
class HomeBPodcastActions(
    /** Plays the episode alone (a one-item queue), then opens the full player. */
    val play: (SongItem) -> Unit,
    /** Opens a show's page. */
    val openShow: (String) -> Unit,
    /** Opens the saved episodes list. */
    val openSaved: () -> Unit,
    /** Told when a time panel is chosen. */
    val choose: (TimeChoice) -> Unit,
    /** The episode a time panel offers, or null when nothing fits. */
    val fits: (TimeChoice) -> Episode?,
    /** T77: opens the app's own search (the new account page's search box). */
    val openSearch: () -> Unit = {},
    /** T77: follows (saves) a show picked from YouTube Music's Podcasts page. */
    val follow: (PodcastItem) -> Unit = {},
    /** T77: true while that show is being saved, so its Follow button is disabled. */
    val isFollowing: (String) -> Boolean = { false },
)

private const val ROW_SIDE = 20f
private const val ROW_NAMES_BAND_TOP = 44f
private const val ROW_ICONS_ONLY_BAND_TOP = 72f
private const val ROW_BAND_HEIGHT = 48f
private const val ROW_ICON_GAP = 4f
private const val ANDROID_CAMERA_UNIT = 72f

/**
 * Style B's podcast page: the top row, then the parts that have something to show. [scroll] is owned by the caller, so
 * the caller can restore it and scroll it to the top. [bottomInset] is the space the bottom bar and mini player take.
 */
@Composable
fun HomeBPodcastPage(
    state: PodcastHomeState,
    look: HomeLook,
    actions: HomeBPodcastActions,
    top: HomeTopButtons,
    cubeSides: HomeCubeSides,
    scroll: ScrollState,
    bottomInset: Dp,
    accountButton: @Composable (Modifier) -> Unit,
    showsOrder: HomeShowsOrderB = HomeShowsOrderB.NEW_FIRST,
    onShowsOrder: (HomeShowsOrderB) -> Unit = {},
    // MetroLoop: T80 "New episodes count for" (days) and the one queue that marks an episode played (and takes it back).
    newDays: Int = NEWS_DAYS,
    progress: PlayedProgressWriter? = null,
) {
    val swipes = rememberPlayedSwipes(progress)
    // The state without what was just swiped away: every part below reads this one, so the episode leaves them all at once.
    val page = swipes.apply(state)
    val today =
        remember(state) {
            Clock.System
                .now()
                .toLocalDateTime(TimeZone.currentSystemDefault())
                .date
        }
    val inputs = remember(showsOrder, newDays, today) { ShowsInputs(showsOrder, newDays, today) }
    // MetroLoop: T138 a phone held sideways: the episode to carry on with stands still on the right, the rest scrolls on the left (T146).
    if (LocalAnderHomeSideways.current) {
        val fontScale = LocalDensity.current.fontScale
        val holder = remember(top) { arrayOfNulls<List<PodcastSection>>(1) }
        Box(Modifier.fillMaxSize()) {
            HomeBPodcastSidewaysPage(
                state = page,
                sections = { scale ->
                    val layout = stablePodcastSections(holder[0], page, top, page.loading, ShowsMetrics(scale, fontScale), inputs)
                    holder[0] = layout
                    drawnPodcastSections(layout, page)
                },
                shows = ShowsPageContext(inputs, onShowsOrder, swipes, actions),
                look = look,
                actions = actions,
                swipes = swipes,
                scroll = scroll,
                bottomInset = bottomInset,
                accountButton = accountButton,
            )
            PlayedUndoBar(
                holder = swipes,
                look = undoBarLookFor(look, 2.dp),
                bottomInset = bottomInset,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        val metrics = remember(maxWidth) { homeBMetrics(maxWidth.value) }
        val density = LocalDensity.current
        // The layout last used, so parts do not move while the page is still filling.
        val layoutHolder = remember(top) { arrayOfNulls<List<PodcastSection>>(1) }
        val layout = stablePodcastSections(layoutHolder[0], page, top, page.loading, ShowsMetrics(metrics.scale, density.fontScale), inputs)
        layoutHolder[0] = layout
        val sections = drawnPodcastSections(layout, page)
        val iconsOnly = top == HomeTopButtons.ICONS_ONLY
        val realStatusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val statusInset = statusShiftDp(realStatusBar.value, metrics.scale).dp
        val rowEnd = if (iconsOnly) PODCAST_ICONS_ONLY_ROW_END else PODCAST_NAMES_ROW_END
        // The page is never shorter than the viewport (heightIn(min = viewportHeight)), so this end plus the insets is enough.
        val contentEnd =
            maxOf(
                layout.maxOfOrNull { it.top + it.height } ?: 0f,
                rowEnd,
            )
        val pxPerUnit = density.density * metrics.scale
        val room = rememberHomeBRoom(look, LocalHomeBAnimations.current)
        val scrollUnits: () -> Float = { scroll.value / pxPerUnit }
        Box(
            Modifier
                .fillMaxSize()
                .podcastBackground(room, pxPerUnit) { scroll.value }
                .fadeUnderClock { scroll.value }
                .verticalScroll(scroll),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = viewportHeight)
                    .height(statusInset + metrics.dp(contentEnd) + bottomInset),
            ) {
                Box(Modifier.fillMaxWidth().offset(y = statusInset)) {
                    // First in the tree, so TalkBack reads it first; drawn over the parts by its depth.
                    PodcastTopRow(look, metrics, iconsOnly, actions, accountButton, Modifier.zIndex(TOP_ROW_Z))
                    // MetroLoop: T140 first load: the title and the lead shape, where the parts will be
                    if (!page.loaded && page.loading) {
                        val shift = if (iconsOnly) PODCAST_ICONS_ONLY_SHIFT else 0f
                        if (loadingSignDue()) {
                            Box(Modifier.offset(y = metrics.dp(-shift))) { PodcastBareTitle(look, metrics) }
                        }
                        HomeLoadingSign(
                            look,
                            metrics.scale,
                            LocalHomeBAnimations.current,
                            Modifier.offset(y = metrics.dp(PODCAST_TITLE_CONTENT_TOP - shift)),
                        )
                    }
                    sections.forEach { section ->
                        Box(
                            Modifier
                                .offset(y = metrics.dp(section.top))
                                .fillMaxWidth()
                                .height(metrics.dp(section.height)),
                        ) {
                            when (section.part) {
                                PodcastPart.TITLE -> {
                                    PodcastBareTitle(look, metrics)
                                }

                                PodcastPart.CARRY_ON -> {
                                    PodcastCarryOn(page.carryOn, look, metrics, section.top, scrollUnits, actions, cubeSides, swipes)
                                }

                                PodcastPart.NEW_ACCOUNT -> {
                                    PodcastNewAccount(page, look, metrics, actions)
                                }

                                PodcastPart.TIME -> {
                                    PodcastTime(page, look, metrics, section.top, scrollUnits, actions)
                                }

                                PodcastPart.SHOWS -> {
                                    PodcastShows(
                                        state = page,
                                        look = look,
                                        metrics = metrics,
                                        sectionTop = section.top,
                                        sectionHeight = section.height,
                                        scroll = scrollUnits,
                                        page = ShowsPageContext(inputs, onShowsOrder, swipes, actions),
                                    )
                                }

                                PodcastPart.POPULAR -> {
                                    PodcastSuggested(page.suggested, look, metrics, section.top, section.height, scrollUnits, actions)
                                }
                            }
                        }
                    }
                }
            }
        }
        PlayedUndoBar(
            holder = swipes,
            look = undoBarLookFor(look, 2.dp),
            bottomInset = bottomInset,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

private const val TOP_ROW_Z = 5f

/** The one background of the side (measurements section 1): wall, floor, deep, and one glow behind Carry on. */
internal fun Modifier.podcastBackground(
    room: () -> HomeBRoom,
    scale: Float,
    scrolled: () -> Int,
): Modifier =
    drawBackdrop(room, 780f * scale, scrolled) { look ->
        val gradientEnd = 780f * scale
        drawRect(
            brush =
                Brush.verticalGradient(
                    0f to look.background,
                    470f / 780f to look.background,
                    600f / 780f to look.floor,
                    1f to look.deep,
                    startY = 0f,
                    endY = gradientEnd,
                ),
            size = Size(size.width, gradientEnd),
        )
        ellipseGlow(look.wallLight, 196f * scale, 282f * scale, 470f * scale, 436f * scale, 0.72f)
    }

@Composable
private fun PodcastTopRow(
    look: HomeLook,
    metrics: HomeBMetrics,
    iconsOnly: Boolean,
    actions: HomeBPodcastActions,
    accountButton: @Composable (Modifier) -> Unit,
    modifier: Modifier,
) {
    val label = stringResource(Res.string.metroloop_podcast_saved)
    val bandTop = if (iconsOnly) ROW_ICONS_ONLY_BAND_TOP else ROW_NAMES_BAND_TOP
    Box(
        modifier
            .offset(y = metrics.dp(bandTop))
            .fillMaxWidth()
            .height(maxOf(48.dp, metrics.dp(ROW_BAND_HEIGHT)))
            .padding(horizontal = metrics.dp(ROW_SIDE)),
    ) {
        val button = maxOf(48.dp, metrics.dp(ROW_BAND_HEIGHT))
        if (iconsOnly) {
            Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
                SavedButton(look, label, actions.openSaved, withName = false)
                Box(Modifier.width(metrics.dp(ROW_ICON_GAP)))
                accountButton(Modifier.size(button))
            }
        } else {
            SavedButton(look, label, actions.openSaved, withName = true, modifier = Modifier.align(Alignment.CenterStart))
            Box(Modifier.align(Alignment.CenterEnd)) { accountButton(Modifier.size(button)) }
        }
    }
}

/** T138: the bookmark alone, for the sideways page. */
@Composable
internal fun HomeBSaved(
    look: HomeLook,
    onClick: () -> Unit,
) = SavedButton(look, stringResource(Res.string.metroloop_podcast_saved), onClick, withName = false)

/** The bookmark in ink, with "Saved episodes" beside it when [withName]. At least 48 dp tall and wide. */
@Composable
private fun SavedButton(
    look: HomeLook,
    label: String,
    onClick: () -> Unit,
    withName: Boolean,
    modifier: Modifier = Modifier,
) {
    val source = remember { MutableInteractionSource() }
    val press by rememberPressScale(source)
    Row(
        modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .graphicsLayer {
                scaleX = press
                scaleY = press
            }.clip(RoundedCornerShape(2.dp))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { if (!withName) contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookmarkIcon(look, Modifier.padding(horizontal = if (withName) 0.dp else 12.dp).size(if (withName) 21.dp else 24.dp))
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

/** A filled bookmark in the look's ink (the app's icon set has none, so it is drawn). */
@Composable
private fun BookmarkIcon(
    look: HomeLook,
    modifier: Modifier,
) {
    Canvas(modifier) {
        val k = size.width / 24f
        val path =
            Path().apply {
                moveTo(6f * k, 2f * k)
                lineTo(18f * k, 2f * k)
                lineTo(19f * k, 3f * k)
                lineTo(19f * k, 22f * k)
                lineTo(12f * k, 18.5f * k)
                lineTo(5f * k, 22f * k)
                lineTo(5f * k, 3f * k)
                close()
            }
        drawPath(path, look.ink)
    }
}

/** The press spring every tappable thing here uses: down to 95 percent, back with a little overshoot. */
@Composable
internal fun rememberPressScale(source: MutableInteractionSource): State<Float> {
    val pressed by source.collectIsPressedAsState()
    val animationsOn = LocalHomeBAnimations.current
    val target = if (pressed && animationsOn) 0.95f else 1f
    return animateFloatAsState(target, spring(dampingRatio = 0.5f, stiffness = 500f), label = "podcastPress")
}

/**
 * Places a box of a scene at its [place] (design units) and scales it about the scene's perspective origin by its
 * depth, so it lands where the mockup's 3D put it at zero tilt. [z] may change while it animates.
 */
internal fun Modifier.podcastDepth(
    place: Place,
    originY: Float,
    metrics: HomeBMetrics,
    z: () -> Float = { place.z },
): Modifier =
    this
        .offset(x = metrics.dp(place.left), y = metrics.dp(place.top))
        .size(width = metrics.dp(place.width), height = metrics.dp(place.height))
        .graphicsLayer {
            val s = depthScale(z())
            scaleX = s
            scaleY = s
            transformOrigin =
                TransformOrigin((PODCAST_ORIGIN_X - place.left) / place.width, (originY - place.top) / place.height)
        }

/** A scene's tilt with scroll, as part 3's scenes do it; none with animations off. */
internal fun Modifier.podcastSceneTilt(
    sceneTop: Float,
    sceneHeight: Float,
    scroll: () -> Float,
    animationsOn: Boolean,
    metrics: HomeBMetrics,
    /** T76: the caught-up panel's scene is flat and tilts a quarter as much. */
    flat: Boolean = false,
): Modifier =
    graphicsLayer {
        rotationX =
            if (flat) {
                flatSceneTilt(sceneTop, sceneHeight, scroll(), animationsOn)
            } else {
                sceneTiltX(sceneTop, sceneHeight, scroll(), animationsOn)
            }
        cameraDistance = (PODCAST_PERSPECTIVE / ANDROID_CAMERA_UNIT) * metrics.scale * density
        transformOrigin = TransformOrigin(0.5f, 0.5f)
    }

/**
 * The largest size from [maxSp] down in one sp steps at which [text] fits [widthPx] by [heightPx] in [maxLines] lines,
 * at the phone's current font scale. Single lines never wrap.
 */
@Composable
internal fun rememberFittedSp(
    text: String,
    maxSp: Float,
    minSp: Float,
    widthPx: Int,
    heightPx: Int,
    maxLines: Int,
    lineHeightFactor: Float,
    letterSpacingEm: Float,
    weight: FontWeight = FontWeight.Bold,
    family: FontFamily = homeTitleFamily(HomeStyle.HOME_B),
): Float {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(text, maxSp, minSp, widthPx, heightPx, maxLines, lineHeightFactor, density.density, density.fontScale, family) {
        fitTextSize(maxSp, minSp, 1f) { sp ->
            val result =
                measurer.measure(
                    text = text,
                    style =
                        TextStyle(
                            fontFamily = family,
                            fontWeight = weight,
                            fontSize = sp.sp,
                            letterSpacing = letterSpacingEm.em,
                            lineHeight = if (lineHeightFactor > NATURAL_LINE) (sp * lineHeightFactor).sp else TextUnit.Unspecified,
                        ),
                    maxLines = maxLines,
                    softWrap = maxLines > 1,
                    constraints = Constraints(maxWidth = widthPx.coerceAtLeast(1)),
                )
            !result.hasVisualOverflow && !result.didOverflowWidth && result.size.height <= heightPx
        }
    }
}

/** T146: for [rememberFittedSp]: the line as tall as the words' own font makes it, also in a script with taller letters. */
private const val NATURAL_LINE = 0f

/** Design units to whole pixels, for [rememberFittedSp]. */
@Composable
internal fun HomeBMetrics.px(design: Float): Int = with(LocalDensity.current) { dp(design).roundToPx() }

internal fun Episode.showName(): String =
    song.album?.name ?: song.artists
        .firstOrNull()
        ?.name
        .orEmpty()

@Composable
internal fun dayWordText(word: DayWord): String =
    when (word) {
        DayWord.Today -> {
            stringResource(Res.string.metroloop_podcast_today)
        }

        DayWord.Yesterday -> {
            stringResource(Res.string.metroloop_podcast_yesterday)
        }

        is DayWord.Weekday -> {
            stringResource(
                when (word.day) {
                    DayOfWeek.MONDAY -> Res.string.metroloop_podcast_monday
                    DayOfWeek.TUESDAY -> Res.string.metroloop_podcast_tuesday
                    DayOfWeek.WEDNESDAY -> Res.string.metroloop_podcast_wednesday
                    DayOfWeek.THURSDAY -> Res.string.metroloop_podcast_thursday
                    DayOfWeek.FRIDAY -> Res.string.metroloop_podcast_friday
                    DayOfWeek.SATURDAY -> Res.string.metroloop_podcast_saturday
                    DayOfWeek.SUNDAY -> Res.string.metroloop_podcast_sunday
                },
            )
        }
    }

/** The day of [LocalDate] as a calendar number for a day of Your shows. */
internal fun LocalDate.dayNumber(): Int = day

/** The title when Carry on is missing: the same "Podcasts", flat, at the place Carry on's lands at zero tilt. */
@Composable
private fun PodcastBareTitle(
    look: HomeLook,
    metrics: HomeBMetrics,
) {
    val text = stringResource(Res.string.metroloop_home_side_podcasts)
    val sp = rememberFittedSp(text, 56f, 30f, metrics.px(PODCAST_TITLE_WIDTH), metrics.px(300f), 1, BIG_TITLE_LINE, -0.06f)
    BigTitleText(
        text = text,
        color = look.ink,
        sp = sp,
        modifier = Modifier.offset(x = metrics.dp(PODCAST_TITLE_LEFT), y = metrics.dp(PODCAST_TITLE_TOP)),
    )
}

/** A section heading (24 sp bold) at [left] and [top] design units, one line that shrinks to fit, with a right margin. */
@Composable
internal fun PodcastHeading(
    text: String,
    look: HomeLook,
    metrics: HomeBMetrics,
    top: Float,
    /** T80: design units kept free at the right for the sort icon, so the heading and the icon never cross. */
    endReserve: Float = 0f,
    /** T146: the units down to what stands right under it, or null where it may push that down. Large text grows only that far. */
    maxHeight: Float? = null,
    /** The units its box is wide. */
    width: Float = HOME_B_DESIGN_WIDTH,
    minSp: Float = 14f,
) {
    val sp =
        rememberFittedSp(
            text,
            24f,
            minSp,
            metrics.px((width - 2 * HEADING_SIDE - endReserve).coerceAtLeast(40f)),
            metrics.px(maxHeight ?: 60f),
            1,
            if (maxHeight == null) 1.4f else NATURAL_LINE,
            -0.04f,
        )
    Text(
        text = text,
        color = look.ink,
        fontFamily = homeTitleFamily(HomeStyle.HOME_B),
        fontWeight = FontWeight.Bold,
        fontSize = sp.sp,
        letterSpacing = (-0.04).em,
        // The theme's line is 24 sp, this heading's size as drawn; where its height counts the line gets smaller with the words.
        lineHeight = if (maxHeight == null) TextUnit.Unspecified else sp.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .padding(start = metrics.dp(HEADING_SIDE), top = metrics.dp(top), end = metrics.dp(HEADING_SIDE + endReserve))
                .semantics { heading() },
    )
}

internal const val HEADING_SIDE = 20f
