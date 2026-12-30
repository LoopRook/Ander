/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0.
 */

package com.metrolist.shared.ui.metroloop.transition

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import kotlin.test.Test
import kotlin.test.assertEquals

/** T166: the player's frame takes the shape of the new cover while Classic slides it in. */
class ClassicFrameSizeTest {
    @Test
    fun theCoverStaysInAFrameThatChangesShape() {
        var song by mutableIntStateOf(0)
        var height by mutableStateOf(360.dp)
        var frameTop = 0f
        var coverTop = 0f
        ImageComposeScene(400, 400, Density(1f)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(Modifier.requiredSize(360.dp, height).onGloballyPositioned { frameTop = it.positionInRoot().y }) {
                    AnimatedContent(targetState = song, transitionSpec = { classicArtworkTransform(1) }) { shown ->
                        Box(Modifier.fillMaxSize().onGloballyPositioned { if (shown == song) coverTop = it.positionInRoot().y })
                    }
                }
            }
        }.use { scene ->
            var time = 0L

            fun frames(count: Int) =
                repeat(count) {
                    scene.render(time)
                    time += 16_000_000L
                }
            frames(3)
            song = 1
            // The slide with its small growth is over before the shape has settled.
            repeat(60) { step ->
                height = (360 - 156 * minOf(1f, step / 50f)).dp
                frames(1)
                if (step > 35) assertEquals(frameTop, coverTop, 2f, "frame $step")
            }
        }
    }
}
