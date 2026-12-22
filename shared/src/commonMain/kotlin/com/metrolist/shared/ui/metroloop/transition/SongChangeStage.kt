// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.transition

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.toSize
import com.metrolist.shared.ui.metroloop.anderfx.SongChangeShader

/** How the background's panes trade places: the same way as the artwork's. */
internal sealed interface SongChangeLook {
    class Shader(
        val shader: SongChangeShader,
    ) : SongChangeLook

    /** No shader on this device. */
    data object Crossfade : SongChangeLook

    /** Classic. */
    data object Slide : SongChangeLook
}

/** The song change the artwork is playing. Every property is a state read. */
internal interface StagedChange {
    val look: SongChangeLook
    val direction: Int
    val progress: Float
    val outgoingUrl: String?
    val incomingUrl: String?
}

/**
 * MetroLoop: T129. Makes a song change one motion over the whole player. The artwork's transition leads: it owns the one
 * clock and reports its change here. The background follows with two panes of its own ([SongChangePanes]), drawn with that
 * same progress, and lends the wave its size, so the wave crosses the cover and the background as one.
 *
 * With nobody leading (lyrics open, video or animated covers, Metrolist's own transition, motion off) [change] stays null and
 * the background changes on its own, as it always did.
 */
@Stable
internal class SongChangeStage {
    /** The change on screen, or null at rest. */
    var change: StagedChange? by mutableStateOf(null)
        private set

    /** The background pane that shows the song at rest, and the outgoing song during a change. */
    var visiblePane: Int by mutableIntStateOf(0)
        private set

    private val leaders = mutableIntStateOf(0)

    /** An artwork transition is on screen and will announce the next change. */
    val led: Boolean get() = leaders.intValue > 0

    /** Whether the background has what it needs to show a cover's colours; null while no background follows. */
    private var follower: ((url: String?) -> Boolean)? by mutableStateOf(null)

    /** Where the following background is. Its size is the field the wave crosses. */
    var fieldCoordinates: LayoutCoordinates? = null

    /** The size of the whole field, or null when no background follows and a pane is a field of its own. */
    val field: Size? get() = fieldCoordinates?.takeIf { it.isAttached }?.size?.toSize()

    fun offsetInField(pane: LayoutCoordinates?): Offset {
        val root = fieldCoordinates
        if (root == null || pane == null || !root.isAttached || !pane.isAttached) return Offset.Zero
        return root.localPositionOf(pane, Offset.Zero)
    }

    /** [fromIncoming]: the running change was past halfway, so the pane it was revealing is now the outgoing one. */
    fun begin(
        next: StagedChange,
        fromIncoming: Boolean = false,
    ) {
        if (change != null && fromIncoming) visiblePane = 1 - visiblePane
        change = next
    }

    /**
     * Ends [ended]; a change that is no longer the running one is ignored. The background keeps the pane that filled most of
     * the screen, so a change cut short early fades on from the old colours instead of jumping to the new ones.
     */
    fun end(ended: StagedChange) {
        if (change !== ended) return
        if (ended.progress >= SONG_CHANGE_VISIBLE_PROGRESS) visiblePane = 1 - visiblePane
        change = null
    }

    fun lead() {
        leaders.intValue++
    }

    fun unlead() {
        leaders.intValue--
    }

    fun follow(ready: (url: String?) -> Boolean) {
        follower = ready
    }

    fun unfollow(ready: (url: String?) -> Boolean) {
        if (follower === ready) follower = null
    }

    fun backgroundReady(url: String?): Boolean = follower?.invoke(url) ?: true
}

/** What a background pane should show, or null for a pane that is off screen. */
internal data class PaneGoal(
    val url: String?,
)

/** During a change each pane keeps to its own side of it; at rest the visible one shows [restUrl]. */
internal fun SongChangeStage.goalOf(
    pane: Int,
    restUrl: () -> String?,
): PaneGoal? {
    val running = change
    return when {
        running == null -> if (pane == visiblePane) PaneGoal(restUrl()) else null
        pane == visiblePane -> PaneGoal(running.outgoingUrl)
        else -> PaneGoal(running.incomingUrl)
    }
}

/** Up to this progress no effect has brought the new song into view, so its pane may still change at once. */
internal const val SONG_CHANGE_HIDDEN_PROGRESS = 0.06f

/** Whether [pane] is the new song's and still out of sight. */
internal fun SongChangeStage.stillHidden(pane: Int): Boolean {
    val running = change ?: return pane != visiblePane
    return pane != visiblePane && running.progress <= SONG_CHANGE_HIDDEN_PROGRESS
}
