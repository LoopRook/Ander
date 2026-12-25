/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T138: how the Search page splits and how big it gets on a phone held sideways.
 */

package com.metrolist.shared.ui.metroloop.explore

import com.metrolist.shared.ui.metroloop.home.sidewaysColumns
import com.metrolist.shared.ui.metroloop.home.sidewaysScaleCap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExploreSidewaysTest {
    @Test
    fun theMockupPhoneIsDrawnAsItIs() {
        assertEquals(1f, exploreSidewaysScale(795f, 411f), 0.01f)
        // T146: Home's list is on the left, so Search splits there too and the mini player stands under the right part.
        assertEquals(411f, exploreSidewaysLeft(795f), 0.01f)
    }

    @Test
    fun aLongerPhoneGetsRoomNotBiggerThingsAndANarrowOneShrinks() {
        assertEquals(1f, exploreSidewaysScale(950f, 411f), 0.01f)
        assertEquals(544f / 795f, exploreSidewaysScale(544f, 360f), 0.01f)
    }

    @Test
    fun onEveryPhoneBothSidesHoldWhatWasDrawnForThem() {
        for (width in 456..1100 step 4) {
            for (height in 320..480 step 10) {
                val scale = exploreSidewaysScale(width.toFloat(), height.toFloat())
                val left = exploreSidewaysLeft(width.toFloat())
                assertTrue(scale > 0f && scale <= sidewaysScaleCap(height.toFloat()), "$width x $height: $scale")
                assertTrue(411f * scale <= left + 0.01f, "$width x $height: the left side")
                assertTrue(384f * scale <= width - left + 0.01f, "$width x $height: the right side")
                val home = sidewaysColumns(width.toFloat(), height.toFloat(), statusBarDp = 24f, bottomDp = 76f)
                assertEquals(home.list, left, 0.01f, "$width x $height: the same split as Home")
            }
        }
    }

    @Test
    fun theCoversFetchedAheadAreAsBigAsTheCard() {
        assertEquals(368f to 260f, moodCoverSize(slate = false, column = 392f, MuralMoodSizes()), "upright")
        assertEquals(360f to 170f, moodCoverSize(slate = false, column = 384f, SidewaysMoods), "sideways")
        assertEquals(150f to 150f, moodCoverSize(slate = true, column = 384f, SidewaysMoods), "Slate's square")
    }

    @Test
    fun everyAnswerHasItsOwnKeyThatStaysWithIt() {
        val keys = answerKeys(listOf("item a", "words a", "item a", "item b"))
        assertEquals(4, keys.toSet().size)
        assertEquals(keys[3], answerKeys(listOf("item b", "item a")).first(), "wherever it stands")
    }
}
