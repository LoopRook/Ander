/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T131: the one "sideways" rule (the window is wider than tall) and what it does to the Ander Home gate.
 */

package com.metrolist.shared.ui.metroloop.home

import kotlin.test.Test
import kotlin.test.assertEquals

class AnderHomeUprightTest {
    private fun drawn(
        width: Int,
        height: Int,
        smallestWidthDp: Int = minOf(width, height),
    ) = anderHomeUpright(
        navigationBar = true,
        touch = true,
        desktopUi = false,
        desktopLayout = false,
        landscape = isSidewaysWindow(width, height),
        smallestScreenWidthDp = smallestWidthDp,
    )

    @Test
    fun onlyAnUprightPhoneShapedWindowDrawsAnderHome() {
        assertEquals(true, drawn(411, 891), "upright phone")
        assertEquals(false, drawn(891, 411), "sideways phone")
        assertEquals(false, drawn(800, 1280), "upright tablet")
        assertEquals(false, drawn(1280, 800), "sideways tablet")
        assertEquals(true, drawn(411, 440), "split screen, taller than wide")
        assertEquals(false, drawn(411, 380), "split screen, wider than tall")
        assertEquals(true, drawn(411, 411), "square window")
    }

    /** T133: the colors and fonts reach every touch screen; desk mode, a mouse and a TV keep Metrolist's. */
    @Test
    fun theLookIsWornOnAnyTouchScreen() {
        assertEquals(true, anderLookShown(touch = true, desktopUi = false, desktopLayout = false), "phone or tablet, any way round")
        assertEquals(false, anderLookShown(touch = false, desktopUi = false, desktopLayout = false), "TV or car")
        assertEquals(false, anderLookShown(touch = true, desktopUi = true, desktopLayout = true), "tablet with a mouse")
        assertEquals(false, anderLookShown(touch = true, desktopUi = false, desktopLayout = true), "phone in desk mode")
    }
}
