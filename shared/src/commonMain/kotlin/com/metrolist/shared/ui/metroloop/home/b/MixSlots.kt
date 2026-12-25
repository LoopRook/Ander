/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T50: where each leader's cover goes in Your Mix. Pure. Numbers are the mockup's final screen numbers (design units,
 * the 392 x 692 box), so a cover drawn at [CoverSlot.size] and centred at ([CoverSlot.x], [CoverSlot.y]) is where the
 * picture has it.
 */

package com.metrolist.shared.ui.metroloop.home.b

import com.metrolist.shared.settings.HomeMixLook
import com.metrolist.shared.ui.metroloop.home.picks.YourMix
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** One cover's place. [z] only decides which cover is in front; [rotateY] is the cube turn of a front cover. */
data class CoverSlot(
    val x: Float,
    val y: Float,
    val size: Float,
    val z: Float,
    val shown: Boolean,
    val blurred: Boolean,
    val rotateY: Float = 0f,
)

private fun slot(
    x: Float,
    y: Float,
    size: Float,
    z: Float,
    shown: Boolean = true,
    rotateY: Float = 0f,
) = CoverSlot(x, y, size, z, shown, blurred = z < BLUR_BELOW_Z, rotateY = rotateY)

private const val BLUR_BELOW_Z = -100f

/** The leader's cover. */
const val MIX_LEAD_SIZE = 232f
private val Lead = slot(196f, 320f, MIX_LEAD_SIZE, 10f)
private val Back0 = slot(344f, 318f, 100f, -60f)
private val Back1 = slot(352f, 214f, 76f, -120f)

// With three back covers, BACK2 and BACK3 are hidden slots that still keep their place.
private val Back2 = slot(290f, 140f, 80f, -170f, shown = false)
private val Back3 = slot(38f, 334f, 60f, -130f, shown = false)
private val Back4 = slot(46f, 250f, 112f, -70f)
private val Hid0 = slot(352f, 96f, 50f, -200f, shown = false)
private val Hid1 = slot(14f, 372f, 44f, -200f, shown = false)
private val Hid2 = slot(60f, 388f, 44f, -220f, shown = false)
private val FloatingFront =
    listOf(
        slot(70f, 552f, 90f, 20f),
        slot(194f, 556f, 118f, 56f),
        slot(320f, 554f, 94f, 32f),
    )
private val CubeFront =
    listOf(
        slot(78f, 552f, 66f, 40f, rotateY = 24f),
        slot(196f, 566f, 66f, 40f, rotateY = -14f),
        slot(314f, 552f, 66f, 40f, rotateY = -30f),
    )

// T138: the same places in the 384 x 337 fixed column of a phone held sideways, from the approved mockup: the leader, one cover
// behind it, and in Floating panels and Cubes three front covers beside it where Names has its wheel.
private const val SIDEWAYS_LEAD_SIZE = 180f
private val SidewaysLead = slot(120f, 184f, SIDEWAYS_LEAD_SIZE, 10f)
private val SidewaysBack = slot(44f, 154f, 100f, -70f)
private val SidewaysHidden = slot(120f, 184f, 60f, -200f, shown = false)

// T146: below the round buttons, down the column's right side beside the panel (MixBSidewaysFronts).
private val SidewaysFloatingFront =
    listOf(
        slot(342f, 118f, 60f, 20f),
        slot(264f, 150f, 66f, 32f),
        slot(342f, 218f, 60f, 26f),
    )
private val SidewaysCubeFront =
    listOf(
        slot(342f, 118f, 48f, 40f, rotateY = 24f),
        slot(264f, 142f, 48f, 40f, rotateY = -14f),
        slot(342f, 232f, 48f, 40f, rotateY = -30f),
    )

/** T146: how big a sideways cover's touch area may get: two of them, or one and the round buttons, never meet. */
internal const val MIX_SIDEWAYS_COVER_TOUCH_MOST = 72f

/** T138: how wide the name under a sideways front cover may get: narrow enough that no cover or other name stands on it. */
internal const val MIX_SIDEWAYS_LABEL_WIDTH = 76f

/** T138: that name's own line height in sp: the theme's is much taller than the words and would reach the panel under them. */
internal const val MIX_SIDEWAYS_LABEL_LINE = 15.6f

/** T138: how much lower that shorter line starts, so the words stand where they were drawn. */
internal const val MIX_SIDEWAYS_LABEL_LOWER = 4.2f

/** T138: [mixSlots] for a phone held sideways. */
fun mixSidewaysSlots(
    look: HomeMixLook,
    count: Int,
    leader: Int,
    order: List<Int>,
): List<CoverSlot> {
    if (count <= 0) return emptyList()
    val names = look == HomeMixLook.NAMES
    return List(count) { index ->
        val position = if (names) (index - leader + count) % count else order.indexOf(index)
        when {
            position == 0 -> SidewaysLead
            names -> if (position == count - 1) SidewaysBack else SidewaysHidden
            position in 1..MIX_FRONT_COUNT -> (if (look == HomeMixLook.CUBES) SidewaysCubeFront else SidewaysFloatingFront)[position - 1]
            position == MIX_FRONT_COUNT + 1 -> SidewaysBack
            else -> SidewaysHidden
        }
    }
}

/** How many front covers Floating panels and Cubes show. */
const val MIX_FRONT_COUNT = 3

/** The slot of a cover that stands at [position] in the order (Floating panels and Cubes). */
private fun orderedSlot(
    look: HomeMixLook,
    position: Int,
): CoverSlot =
    when (position) {
        0 -> Lead
        1, 2, 3 -> (if (look == HomeMixLook.CUBES) CubeFront else FloatingFront)[position - 1]
        4 -> Back4
        5 -> Back0
        6 -> Back1
        7 -> Back3
        else -> Back2
    }

/** The slot of a cover [o] places behind the leader in Names (the wheel's offset rule). */
private fun namedSlot(
    o: Int,
    count: Int,
): CoverSlot =
    when {
        o == 0 -> Lead
        o == 1 -> Back0
        o == 2 -> Back1
        o == 3 -> Back2
        o == count - 1 -> Back4
        o == count - 2 -> Back3
        o == 4 -> Hid0
        o == count - 3 -> Hid1
        else -> Hid2
    }

/**
 * One slot per leader index. In Names the leader and the offset rule decide; in Floating panels and Cubes [order]
 * does (position 0 leads, 1 to 3 are the front covers), and [leader] is not used.
 */
fun mixSlots(
    look: HomeMixLook,
    count: Int,
    leader: Int,
    order: List<Int>,
): List<CoverSlot> {
    if (count <= 0) return emptyList()
    if (look == HomeMixLook.NAMES) {
        return List(count) { i -> namedSlot((i - leader + count) % count, count) }
    }
    val positionOf = IntArray(count) { count }
    order.forEachIndexed { position, index -> if (index in 0 until count) positionOf[index] = position }
    return List(count) { i -> orderedSlot(look, positionOf[i]) }
}

/** The order after [tapped] takes the lead: [tapped], the rest in their order, then the old leader. */
fun nextOrder(
    order: List<Int>,
    tapped: Int,
): List<Int> {
    if (order.isEmpty() || order[0] == tapped || tapped !in order) return order
    val oldLead = order[0]
    return buildList {
        add(tapped)
        order.forEach { if (it != tapped && it != oldLead) add(it) }
        add(oldLead)
    }
}

private const val WHEEL_MAX_DISTANCE = 2.2f

internal fun wheelScale(distance: Float): Float = 1f - 0.17f * min(WHEEL_MAX_DISTANCE, abs(distance))

internal fun wheelAlpha(distance: Float): Float = max(0.4f, 1f - 0.28f * min(WHEEL_MAX_DISTANCE, abs(distance)))

/** Scale and opacity of a wheel row [distance] rows from the centre. */
fun wheelRow(distance: Float): Pair<Float, Float> = wheelScale(distance) to wheelAlpha(distance)

/** (songs, new to you) for [selected], or null while the mix on hand belongs to another leader or is not settled. */
fun mixCounts(
    selected: String,
    mix: YourMix?,
    settled: Boolean,
): Pair<Int, Int>? = if (settled && mix != null && mix.leaderId == selected) mix.songs.size to mix.newToYou else null

/**
 * Which leader the page should show now, from what was asked for ([requestedId], null before anything was asked) and the
 * leader the mix on hand belongs to ([mixLeaderId]). Null means keep what is shown. Before anything was asked the page
 * takes the mix's leader; once asked, it waits while picks load, and when loading is over and the mix is still another
 * leader's (the asking failed), it goes back to that leader.
 */
fun mixFollowTarget(
    requestedId: String?,
    mixLeaderId: String?,
    loading: Boolean,
): String? =
    when {
        mixLeaderId == null -> null
        requestedId == null -> mixLeaderId
        requestedId == mixLeaderId -> null
        loading -> null
        else -> mixLeaderId
    }
