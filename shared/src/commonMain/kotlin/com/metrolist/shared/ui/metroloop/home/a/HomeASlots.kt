/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T59: the slot API of style A's page. HomeAPage and HomeAPodcastPage place one box per part at its measured page y and
 * height, and call one slot function for it. Each slot function lives in its own file, owned by one task:
 *
 *   HomeAMixSlot.kt            T60   Your Mix
 *   HomeATodaySlots.kt         T61   Three for today, New this week, It's been a while
 *   HomeAWebSlot.kt            T62   the web
 *   HomeAPodcastSlots.kt       T63   Carry on, Also unfinished, How long, Your shows
 *
 * To fill a slot, replace the placeholder call in that function with the real part; do not edit the page files, so four
 * builders can work at once without touching the same lines. The part is drawn inside a box that is exactly the page
 * width and [HomeASlotArea.height] tall, so a part lays itself out in design units from its own top-left corner.
 */

package com.metrolist.shared.ui.metroloop.home.a

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.metrolist.shared.settings.HomeShowsLookA
import com.metrolist.shared.settings.HomeShowsOrderB
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.HomeBActions
import com.metrolist.shared.ui.metroloop.home.b.HomeBPodcastActions
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.podcasts.PlayedSwipeHolder
import com.metrolist.shared.ui.metroloop.home.podcasts.PodcastHomeState
import com.metrolist.shared.ui.metroloop.home.podcasts.ShowsInputs

/** What the music parts can ask the app to do: the same set style B uses (play, open, Not today, lead, go to). */
typealias HomeAActions = HomeBActions

/** What the podcast parts can ask the app to do: the same set style B uses. */
typealias HomeAPodcastActions = HomeBPodcastActions

/**
 * Where a part sits. [top] and [height] are design units (a 392 wide phone) from the top of the scroll content; use
 * [metrics] to turn a design number into dp. [scrollUnits] is how far the page is scrolled, in design units: read it only
 * inside a graphics layer, a draw block or a snapshot flow, never in composition, so scrolling does not recompose the part.
 * [animationsOn] is false when the phone's animations are off: then nothing may move over time.
 */
class HomeASlotArea(
    val top: Float,
    val height: Float,
    val metrics: HomeAMetrics,
    val scrollUnits: () -> Float,
    val animationsOn: Boolean,
    /** T138: null upright; on a phone held sideways, how the part draws itself there. */
    val sideways: SidewaysArea? = null,
)

/**
 * T138: what a part needs to know in a sideways page: the column's [width] in design units. T146: in the fixed column, also how far
 * a title may reach beside the round buttons ([titleEnd]) and the line it stands on ([titleLine]).
 */
class SidewaysArea(
    val width: Float,
    val titleEnd: Float = 0f,
    val titleLine: Float = 0f,
)

/** What every music slot gets besides its [HomeASlotArea]: the picks, the colours and the actions. */
class HomeAMusicContext(
    val state: HomePicksState,
    val look: HomeLook,
    val actions: HomeAActions,
)

/** What every podcast slot gets besides its [HomeASlotArea]: the podcast state, the colours and the actions. */
class HomeAPodcastContext(
    val state: PodcastHomeState,
    val look: HomeLook,
    val actions: HomeAPodcastActions,
    /** T76: how Your shows is drawn. */
    val showsLook: HomeShowsLookA = HomeShowsLookA.LIST,
    /** T80: the order, the "New episodes count for" window and the day Your shows is built from. */
    val inputs: ShowsInputs = ShowsInputs(),
    val onShowsOrder: (HomeShowsOrderB) -> Unit = {},
    /** T80: rows get a play button and a tap opens the show. */
    val playButtons: Boolean = false,
    /** T80: Library chips take a wash of their cover. */
    val chipTint: Boolean = false,
    /** T80: marking a part-played item as played, and its Undo. */
    val swipes: PlayedSwipeHolder = PlayedSwipeHolder(null),
    val animationsOn: Boolean = true,
    /** T77: how many lines the empty How long message and Try label really take (measured by the page). */
    val emptyLines: AEmptyLines = AEmptyLines(1),
) {
    /** T138: the sideways page knows its scale, and so the lines, only once it has split its columns. */
    internal fun with(lines: AEmptyLines) =
        HomeAPodcastContext(
            state,
            look,
            actions,
            showsLook,
            inputs,
            onShowsOrder,
            playButtons,
            chipTint,
            swipes,
            animationsOn,
            lines,
        )
}

/**
 * The plain labelled box a slot draws until its part is built: the part's name in the look's ink on a faint panel that
 * fills the slot's real bounds, so the frame can be checked against the measurements by eye.
 */
@Composable
fun HomeAPlaceholder(
    label: String,
    area: HomeASlotArea,
    look: HomeLook,
) {
    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(area.metrics.dp(16f)))
            .background(look.ink.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = look.inkSoft,
            fontFamily = homeFontFamily(),
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
        )
    }
}
