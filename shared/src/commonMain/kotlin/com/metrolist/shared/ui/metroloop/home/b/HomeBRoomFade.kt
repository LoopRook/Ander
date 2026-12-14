/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T84: Slate's From cover colour fades inside the page only. The app-wide theme takes the settled colour with no animation
 * (animating the colour scheme would redraw everything); the page's four background colours move here and are read while
 * drawing, so a fade redraws the background and recomposes nothing.
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.animation.core.animateColorAsState
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.ui.metroloop.home.CoverTintHolder
import com.metrolist.shared.ui.metroloop.home.HomeCoverTint
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.rememberTintSpec

/** The four colours Slate's page background is drawn from. */
class HomeBRoom(
    val background: Color,
    val wallLight: Color,
    val floor: Color,
    val deep: Color,
)

/** The room as the look holds it, with nothing moving (tests and previews). */
fun HomeLook.toRoom(): HomeBRoom = HomeBRoom(background, wallLight, floor, deep)

/**
 * The page's room colours, moving towards [look]'s over the shared fade ([rememberTintSpec] of Slate's holder). Read the
 * returned function only while drawing. With any theme but From cover the look never changes, so nothing moves.
 */
@Composable
fun rememberHomeBRoom(
    look: HomeLook,
    animationsOn: Boolean,
    holder: CoverTintHolder = HomeCoverTint.slate,
): () -> HomeBRoom {
    val spec = rememberTintSpec(holder, animationsOn)
    val background = animateColorAsState(look.background, spec, label = "homeBWall")
    val wallLight = animateColorAsState(look.wallLight, spec, label = "homeBWallLight")
    val floor = animateColorAsState(look.floor, spec, label = "homeBFloor")
    val deep = animateColorAsState(look.deep, spec, label = "homeBDeep")
    return { HomeBRoom(background.value, wallLight.value, floor.value, deep.value) }
}
