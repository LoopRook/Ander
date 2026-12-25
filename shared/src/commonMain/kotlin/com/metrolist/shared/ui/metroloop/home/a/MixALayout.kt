/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T60: the pure numbers of style A's Your Mix (research/style-a-measurements.md section 3): the open and shrunk slot tables,
 * the shrink progress, the order rule when a cover is tapped, and how a cover that is moving follows the shrink.
 */

package com.metrolist.shared.ui.metroloop.home.a

/** One cover's box: top-left corner and side, in design units from the slot's top-left, and the shape that box clips to. */
data class MixASlot(
    val x: Float,
    val y: Float,
    val size: Float,
    val shape: MixShapeKind,
)

/** How many covers Your Mix shows: the leader and four around it. */
const val MIX_A_COVERS = 5

private val OPEN =
    listOf(
        MixASlot(78f, 232f, 236f, MixShapeKind.COOKIE),
        MixASlot(12f, 268f, 92f, MixShapeKind.CIRCLE),
        MixASlot(286f, 214f, 92f, MixShapeKind.FLOWER),
        MixASlot(12f, 420f, 102f, MixShapeKind.FLOWER),
        MixASlot(284f, 420f, 96f, MixShapeKind.CAP),
    )

private val SHRUNK =
    listOf(
        MixASlot(190f, 100f, 178f, MixShapeKind.COOKIE),
        MixASlot(172f, 246f, 74f, MixShapeKind.CIRCLE),
        MixASlot(332f, 118f, 54f, MixShapeKind.FLOWER),
        MixASlot(254f, 268f, 62f, MixShapeKind.FLOWER),
        MixASlot(322f, 246f, 64f, MixShapeKind.CAP),
    )

/**
 * T138: everything that is somewhere else when the phone is held sideways, in design units of the 384 x 337 left column (the
 * approved mockup's numbers). Upright has the measured numbers of this file and the two tables above.
 */
class MixAPose(
    /** The covers' fixed places, or null for the open and shrunk tables above. */
    private val fixed: List<MixASlot>?,
    val covers: Int,
    val whyWidth: Float,
    val whyBottom: Float,
    val whyMaxHeight: Float,
    /** How far below [whyBottom] the text may reach when large text needs it. */
    val whySlide: Float,
    val ledSp: Float,
    val bodySp: Float,
    val numberLines: Int,
    val playLeft: Float,
    val playTop: Float,
    val playSize: Float,
    /** T146: how big the touch areas of the play button and of a cover may get; 0 leaves them as drawn. */
    val touchMost: Float = 0f,
) {
    val sideways: Boolean get() = fixed != null

    fun slot(
        progress: Float,
        position: Int,
    ): MixASlot = fixed?.get(position) ?: mixASlot(progress, position)
}

/** T138: the leader, a little under the title, and three around it, all clear of the title, the text and the play button. */
val MixASidewaysPose =
    MixAPose(
        fixed =
            listOf(
                MixASlot(98.5f, 93f, 189f, MixShapeKind.COOKIE),
                MixASlot(18f, 116f, 84f, MixShapeKind.CIRCLE),
                MixASlot(290f, 92f, 80f, MixShapeKind.FLOWER),
                MixASlot(296f, 190f, 70f, MixShapeKind.CIRCLE),
            ),
        covers = 4,
        whyWidth = 274f,
        whyBottom = 328f,
        whyMaxHeight = 46f, // up to the leader's cover
        whySlide = 7f,
        ledSp = 17f,
        bodySp = 13.5f,
        numberLines = 1,
        playLeft = 306f,
        playTop = 268f,
        playSize = 62f,
        touchMost = 74f, // from the button's middle to the screen's edge, and to the cover above it
    )

fun smoothstep(p: Float): Float = p * p * (3f - 2f * p)

/** The shrink, from how far the page is scrolled (design units): smoothstep over [HOME_A_MIX_SHRINK], 0 open and 1 shrunk. */
fun shrinkProgress(scroll: Float): Float = smoothstep((scroll / HOME_A_MIX_SHRINK).coerceIn(0f, 1f))

/**
 * How far the covers and the title are held against the page's scroll, in design units. In the mockup they sit inside the
 * sticky block (`.stick`, pinned at the top): for the first [HOME_A_MIX_SHRINK] of scroll they stay where the shrink puts them,
 * and after that they scroll away with the page, one for one. The "Led by" text and the play button are outside it and scroll
 * from the start. The slot scrolls with the page, so the pinned parts are moved down by this much to stand still.
 */
fun mixAPinOffset(scroll: Float): Float = scroll.coerceIn(0f, HOME_A_MIX_SHRINK)

private fun lerp(
    a: Float,
    b: Float,
    t: Float,
): Float = a + (b - a) * t

/** The slot of the cover in [position] (0 leads) at shrink [progress]; position and size are linear between the two tables. */
fun mixASlots(progress: Float): List<MixASlot> =
    OPEN.mapIndexed { index, open ->
        val shrunk = SHRUNK[index]
        MixASlot(lerp(open.x, shrunk.x, progress), lerp(open.y, shrunk.y, progress), lerp(open.size, shrunk.size, progress), open.shape)
    }

/**
 * The order after [tapped] (a cover's index) is tapped: it becomes the leader and the rest follow in their order; tapping the
 * leader itself sends it to the back, so the next one leads.
 */
fun mixAOrder(
    order: List<Int>,
    tapped: Int,
): List<Int> {
    if (tapped !in order) return order
    if (order.first() == tapped) return order.drop(1) + tapped
    return listOf(tapped) + order.filter { it != tapped }
}

/** How far a cover that has just been told to move is from where it now belongs: its box as it is drawn minus its new box. */
class MixAResidual(
    val dx: Float,
    val dy: Float,
    val dsize: Float,
) {
    companion object {
        val None = MixAResidual(0f, 0f, 0f)
    }
}

fun mixAResidual(
    drawn: MixASlot,
    target: MixASlot,
): MixAResidual = MixAResidual(drawn.x - target.x, drawn.y - target.y, drawn.size - target.size)

/**
 * A cover that moves to a new place over `.55s`: [moveWeight] is 1 when it starts and 0 when it arrives (the easing goes
 * below 0 on the way, which is the overshoot). The target is read at the shrink as it is now, so a cover that moves while
 * the page scrolls follows the shrink and never goes through the open layout.
 */
fun mixAMoving(
    target: MixASlot,
    residual: MixAResidual,
    moveWeight: Float,
): MixASlot =
    MixASlot(
        target.x + residual.dx * moveWeight,
        target.y + residual.dy * moveWeight,
        target.size + residual.dsize * moveWeight,
        target.shape,
    )

/** The "With ..." names: the covers after the leader, in order, at most two. */
fun mixAWithNames(
    names: List<String>,
    order: List<Int>,
): List<String> = order.drop(1).take(2).mapNotNull { names.getOrNull(it) }

// The text block and the play button (measurements section 3). The block is 104 tall when it holds one line for "Led by",
// two for "With ..." and one for the numbers; longer names end in an ellipsis rather than taking more lines.
const val MIX_A_WHY_LEFT = 20f
const val MIX_A_WHY_TOP = 550f
const val MIX_A_WHY_WIDTH = 254f
const val MIX_A_WHY_HEIGHT = 104f
const val MIX_A_PLAY_LEFT = 288f
const val MIX_A_PLAY_TOP = 574f
const val MIX_A_PLAY_SIZE = 84f

/** The text block's bottom edge (the slot's 676 less 22) and the highest its top may go: 13 units above the measured top, clear of every cover. */
const val MIX_A_WHY_BOTTOM = 654f
const val MIX_A_WHY_MAX_HEIGHT = MIX_A_WHY_BOTTOM - (MIX_A_WHY_TOP - 13f)
const val MIX_A_WHY_LED_GAP = 1f
const val MIX_A_WHY_NUMBERS_GAP = 5f

/** The measured upright places. */
val MixAUprightPose =
    MixAPose(
        fixed = null,
        covers = MIX_A_COVERS,
        whyWidth = MIX_A_WHY_WIDTH,
        whyBottom = MIX_A_WHY_BOTTOM,
        whyMaxHeight = MIX_A_WHY_MAX_HEIGHT,
        whySlide = 0f,
        ledSp = 19f,
        bodySp = 15f,
        numberLines = 2,
        playLeft = MIX_A_PLAY_LEFT,
        playTop = MIX_A_PLAY_TOP,
        playSize = MIX_A_PLAY_SIZE,
    )

/** Where the text block ends, how tall it may get, and what its text sizes are multiplied by. */
data class MixAWhyPlace(
    val bottom: Float,
    val maxHeight: Float,
    val text: Float,
)

/**
 * T138: the block for [text] units of lines and [gaps] between them. Sideways the cover right above it does not move, so large
 * text first reaches further down and then gets smaller. Upright nothing changes.
 */
fun mixAWhyPlace(
    pose: MixAPose,
    text: Float,
    gaps: Float,
): MixAWhyPlace {
    if (!pose.sideways) return MixAWhyPlace(pose.whyBottom, pose.whyMaxHeight, 1f)
    val slide = (text + gaps - pose.whyMaxHeight).coerceIn(0f, pose.whySlide)
    val room = pose.whyMaxHeight + slide
    return MixAWhyPlace(pose.whyBottom + slide, room, if (text > 0f) minOf(1f, (room - gaps) / text) else 1f)
}

/**
 * How many lines "With ..." may take (0 to [wanted]) so the block stays within [available] height. "Led by" and the
 * numbers line keep their [fixed] height first (with the gaps); the one-mix line gives way before them. All in one unit.
 */
fun mixAOneMixLines(
    available: Float,
    fixed: Float,
    lineHeight: Float,
    wanted: Int = 2,
): Int = if (lineHeight <= 0f) 0 else ((available - fixed) / lineHeight).toInt().coerceIn(0, wanted)

/**
 * The covers that are drawn, by artist id: the first five, except that the mix's own leader is always among them (first)
 * when it is one of the nine, so the part can show and play the mix on hand.
 */
fun mixACoverIds(
    ids: List<String>,
    mixLeaderId: String?,
    covers: Int = MIX_A_COVERS,
): List<String> {
    val top = ids.take(covers)
    if (mixLeaderId == null || mixLeaderId in top || mixLeaderId !in ids) return top
    return listOf(mixLeaderId) + ids.filter { it != mixLeaderId }.take(covers - 1)
}

/**
 * (songs, new to you) for the leader shown. As in style B it is null while the mix on hand belongs to another shown cover;
 * a mix whose leader is not a cover at all is used as it is, so the play button never waits for a mix that cannot come.
 * [settled] is false while the mix holds only history songs (T65): then it is not ready, whoever leads.
 */
fun mixANumbers(
    shownId: String,
    coverIds: List<String>,
    mixLeaderId: String?,
    songs: Int,
    newToYou: Int,
    settled: Boolean,
): Pair<Int, Int>? =
    when {
        mixLeaderId == null || !settled -> null
        mixLeaderId == shownId -> songs to newToYou
        mixLeaderId !in coverIds -> songs to newToYou
        else -> null
    }

/** Whether the mix may say it holds songs the owner hasn't heard: only when it is ready and really has some. */
fun mixPromisesNew(counts: Pair<Int, Int>?): Boolean = counts != null && counts.second > 0

/** One cover's box at shrink [progress], without building the whole table (it is read for every cover on every frame). */
fun mixASlot(
    progress: Float,
    position: Int,
): MixASlot {
    val open = OPEN[position]
    val shrunk = SHRUNK[position]
    return MixASlot(lerp(open.x, shrunk.x, progress), lerp(open.y, shrunk.y, progress), lerp(open.size, shrunk.size, progress), open.shape)
}
