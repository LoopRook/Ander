/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T113: the thing that was pressed moves a little while its music is still on the way, so a slow answer never looks like a
 * failed tap. Mural bounces; Slate lifts off the wall and settles. Nothing moves when the answer is quick, and it stops when
 * the music starts or the try fails.
 */

package com.metrolist.shared.ui.metroloop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max

/** What was pressed last and is still waiting. Used from the main thread only. */
object PressWaits {
    private var turn = 0

    /** The pressed thing's own key, or null when nothing waits. */
    var key by mutableStateOf<String?>(null)
        private set

    /** [key] waits until [work] ends, however it ends. A later press takes over, and the older one's end changes nothing. */
    suspend fun hold(
        key: String,
        work: suspend () -> Unit,
    ) {
        val mine = ++turn
        this.key = key
        try {
            work()
        } finally {
            if (turn == mine) this.key = null
        }
    }
}

/** False when the phone's animations are off: the waiting thing fades a little instead of moving. */
val LocalPressMotion = staticCompositionLocalOf { true }

/** A wait shorter than this shows nothing. */
internal const val PRESS_WAIT_MS = 200L
private const val BOUNCE_MS = 950f
private const val LIFT_MS = 1100f
private const val SETTLE_MS = 180f
private const val STILL_ALPHA = 0.6f

/** How much larger a thing [width] dp wide gets: a button a tenth, a wide picture only a few dp. */
internal fun pressGrowth(width: Float): Float = if (width <= 0f) 0f else (8f / width).coerceAtMost(0.1f)

private val BOUNCE = listOf(0f to 0f, 0.2f to 1f, 0.42f to -0.45f, 0.6f to 0.25f, 0.75f to 0f, 1f to 0f)

/** Mural: out, a little too far back, and still. [phase] goes from 0 to 1; the answer is a share of [pressGrowth]. */
internal fun bounceAt(phase: Float): Float {
    val at = phase.coerceIn(0f, 1f)
    val next = BOUNCE.indexOfFirst { it.first >= at }.coerceAtLeast(1)
    val (startAt, from) = BOUNCE[next - 1]
    val (endAt, to) = BOUNCE[next]
    return from + (to - from) * smooth((at - startAt) / (endAt - startAt))
}

/** Slate: off the wall and back, with no overshoot. 1 is furthest from the wall. */
internal fun liftAt(phase: Float): Float {
    val at = phase.coerceIn(0f, 1f)
    return if (at < LIFT_TOP) smooth(at / LIFT_TOP) else 1f - smooth((at - LIFT_TOP) / (1f - LIFT_TOP))
}

private const val LIFT_TOP = 0.45f

private fun smooth(part: Float): Float = (1f - cos(part * PI.toFloat())) / 2f

/** Moves this while [waiting], after a short moment, and lets it settle when the wait is over. Nothing is recomposed. */
@Composable
internal fun Modifier.movesWhileWaiting(
    waiting: Boolean,
    slate: Boolean,
    animationsOn: Boolean = LocalPressMotion.current,
): Modifier {
    val phase = remember { mutableFloatStateOf(0f) }
    val amount = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(waiting, slate, animationsOn) {
        if (waiting) {
            delay(PRESS_WAIT_MS)
            amount.floatValue = 1f
            if (!animationsOn) return@LaunchedEffect
            val start = withFrameNanos { it }
            while (true) {
                withFrameNanos { phase.floatValue = (it - start) / NANOS_PER_MS / (if (slate) LIFT_MS else BOUNCE_MS) % 1f }
            }
        } else if (amount.floatValue > 0f) {
            val from = amount.floatValue
            val start = withFrameNanos { it }
            while (animationsOn && amount.floatValue > 0f) {
                withFrameNanos { amount.floatValue = from * (1f - (it - start) / NANOS_PER_MS / SETTLE_MS).coerceAtLeast(0f) }
            }
            amount.floatValue = 0f
            phase.floatValue = 0f
        }
    }
    return graphicsLayer {
        val share = amount.floatValue
        when {
            share == 0f -> Unit
            !animationsOn -> alpha = STILL_ALPHA
            slate -> lift(liftAt(phase.floatValue) * share)
            else -> grow(bounceAt(phase.floatValue) * share)
        }
    }
}

private const val NANOS_PER_MS = 1_000_000f

private fun GraphicsLayerScope.grow(share: Float) {
    val by = 1f + pressGrowth(max(size.width, size.height) / density) * share
    scaleX = by
    scaleY = by
}

private fun GraphicsLayerScope.lift(share: Float) {
    grow(share * 0.6f)
    translationX = -2f * density * share
    translationY = -5f * density * share
    shadowElevation = 12f * density * share
}
