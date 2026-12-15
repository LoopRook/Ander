// MetroLoop (Metrolist fork), GPL-3.0.
// Design by MetroLoop (T100): Timeline colours from the artwork.
package com.metrolist.shared.ui.metroloop.lyrics.timeline

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.metrolist.shared.ui.metroloop.background.hslToColor
import com.metrolist.shared.ui.metroloop.background.hueDistance
import com.metrolist.shared.ui.metroloop.background.rgbToHsl
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TimelinePaletteTest {
    private fun hsl(
        h: Float,
        s: Float,
        l: Float,
    ) = hslToColor(h, s, l)

    private fun hueOf(c: Color) = rgbToHsl(c.toArgb())[0]

    private fun satOf(c: Color) = rgbToHsl(c.toArgb())[1]

    private fun lightOf(c: Color) = rgbToHsl(c.toArgb())[2]

    private fun all(p: TimelinePalette) =
        listOf(p.accentStart, p.accentEnd, p.accentTertiary, p.nodeRing, p.nodeCore, p.haloGlow, p.ambientWashTop, p.ambientWashBottom)

    private fun distinct(
        a: Color,
        b: Color,
    ): Boolean {
        val coloured = satOf(a) >= 0.08f && satOf(b) >= 0.08f
        return (coloured && hueDistance(hueOf(a), hueOf(b)) >= 34f) || abs(a.luminance() - b.luminance()) >= 0.1f
    }

    private fun assertReadableAccents(
        p: TimelinePalette,
        name: String,
    ) {
        for ((part, c) in listOf(
            "start" to p.accentStart,
            "end" to p.accentEnd,
            "tertiary" to p.accentTertiary,
            "ring" to p.nodeRing,
        )) {
            val ratio = TimelinePaletteResolver.backdropContrast(c)
            assertTrue(ratio >= TimelinePaletteResolver.MIN_ACCENT_CONTRAST, "$name $part contrast $ratio")
        }
    }

    @Test
    fun aColourfulCoverGivesThreeDistinctReadableAccentsAndDarkWashes() {
        val mesh = listOf(Color(0xFF3A1F5C), Color(0xFFE0457B), Color(0xFF1B2A4A), Color(0xFF7FD1C7))
        val p = TimelinePaletteResolver.fromMeshColors(mesh)
        assertReadableAccents(p, "mesh")
        assertTrue(distinct(p.accentStart, p.accentEnd), "start and end alike")
        assertTrue(distinct(p.accentStart, p.accentTertiary), "start and tertiary alike")
        assertTrue(distinct(p.accentEnd, p.accentTertiary), "end and tertiary alike")
        assertTrue(p.nodeCore.luminance() < 0.02f, "core is dark")
        assertTrue(p.ambientWashTop.luminance() < 0.06f, "top wash ${p.ambientWashTop.luminance()}")
        assertTrue(p.ambientWashBottom.luminance() < 0.06f, "bottom wash ${p.ambientWashBottom.luminance()}")
        assertTrue(p.ambientWashBottom.luminance() <= p.ambientWashTop.luminance() + 0.02f)
        // Deterministic.
        assertEquals(p, TimelinePaletteResolver.fromMeshColors(mesh))
    }

    @Test
    fun aGreyCoverStaysNeutral() {
        val mesh = listOf(Color(0xFF222222), Color(0xFF777777), Color(0xFF444444), Color(0xFF999999))
        val p = TimelinePaletteResolver.fromMeshColors(mesh)
        for (c in listOf(p.accentStart, p.accentEnd, p.accentTertiary, p.nodeRing, p.haloGlow)) {
            assertTrue(satOf(c) < 0.05f, "grey cover stayed coloured: sat ${satOf(c)}")
            assertTrue(c.red == c.green && c.green == c.blue, "neutral channel value ${c.red}, ${c.green}, ${c.blue}")
        }
        assertEquals(3, listOf(p.accentStart, p.accentEnd, p.accentTertiary).map { it.toArgb() }.distinct().size)
        assertReadableAccents(p, "grey mesh")
        for (c in listOf(p.ambientWashTop, p.ambientWashBottom)) {
            assertTrue(satOf(c) < 0.05f, "grey wash stayed coloured")
            assertTrue(c.luminance() < 0.06f)
        }
    }

    @Test
    fun aCoverWithCloseColoursStillSpreadsItsAccentsApart() {
        val mesh = listOf(Color(0xFF1E3A8A), Color(0xFF1D4ED8), Color(0xFF2563EB), Color(0xFF172554))
        val p = TimelinePaletteResolver.fromMeshColors(mesh)
        assertReadableAccents(p, "close mesh")
        assertTrue(distinct(p.accentStart, p.accentEnd), "start and end alike")
        assertTrue(distinct(p.accentStart, p.accentTertiary), "start and tertiary alike")
        assertTrue(distinct(p.accentEnd, p.accentTertiary), "end and tertiary alike")
    }

    @Test
    fun emptyAndTinyCoversAreSafeAndDeterministic() {
        val empty = TimelinePaletteResolver.fromMeshColors(emptyList())
        assertEquals(empty, TimelinePaletteResolver.fromMeshColors(emptyList()))
        assertReadableAccents(empty, "empty")
        val one = TimelinePaletteResolver.fromMeshColors(listOf(Color(0xFFB3261E)))
        assertReadableAccents(one, "one colour")
        assertTrue(distinct(one.accentStart, one.accentEnd))
        assertTrue(distinct(one.accentStart, one.accentTertiary))
        assertTrue(distinct(one.accentEnd, one.accentTertiary))
        val two = TimelinePaletteResolver.fromMeshColors(listOf(Color(0xFF0B6E4F), Color(0xFFF4A261)))
        assertReadableAccents(two, "two colours")
        for (p in listOf(empty, one, two)) {
            for (c in all(p)) assertTrue(c.red.isFinite() && c.green.isFinite() && c.blue.isFinite() && c.alpha.isFinite())
        }
    }

    @Test
    fun aGreySwatchInAColourfulCoverNeverTurnsRed() {
        val mesh = listOf(Color(0xFF101010), Color(0xFF202020), Color(0xFF303030), Color(0xFF2A4055))
        val p = TimelinePaletteResolver.fromMeshColors(mesh)
        assertReadableAccents(p, "grey swatch mesh")
        assertTrue(distinct(p.accentStart, p.accentEnd), "start and end alike")
        assertTrue(distinct(p.accentStart, p.accentTertiary), "start and tertiary alike")
        assertTrue(distinct(p.accentEnd, p.accentTertiary), "end and tertiary alike")
        for (c in listOf(p.accentStart, p.accentEnd, p.accentTertiary, p.nodeRing, p.haloGlow)) {
            if (satOf(c) >= 0.08f) {
                assertTrue(hueDistance(hueOf(c), 0f) > 20f, "grey swatch became red: hue ${hueOf(c)}")
            }
        }
    }

    @Test
    fun greyThemeColoursDeriveMissingAccentsFromTheColourfulOne() {
        val art = TimelinePaletteResolver.fromMeshColors(listOf(Color(0xFF3A1F5C), Color(0xFFE0457B), Color(0xFF1B2A4A), Color(0xFF7FD1C7)))
        val primary = Color(0xFF0061A4)
        val p = TimelinePaletteResolver.fromThemeColors(primary, Color(0xFF777777), Color(0xFF444444), art)
        for (c in listOf(p.accentStart, p.accentEnd, p.accentTertiary, p.nodeRing, p.haloGlow)) {
            assertTrue(TimelinePaletteResolver.backdropContrast(c) >= TimelinePaletteResolver.MIN_ACCENT_CONTRAST)
            if (satOf(c) >= 0.08f) {
                assertTrue(hueDistance(hueOf(c), 0f) > 20f, "grey theme colour became red: hue ${hueOf(c)}")
            }
        }
        assertTrue(distinct(p.accentStart, p.accentEnd))
        assertTrue(distinct(p.accentStart, p.accentTertiary))
        assertTrue(distinct(p.accentEnd, p.accentTertiary))
    }

    @Test
    fun ringHaloAndCoreStayReadableAndDistinct() {
        val mesh = listOf(Color(0xFF3A1F5C), Color(0xFFE0457B), Color(0xFF1B2A4A), Color(0xFF7FD1C7))
        val p = TimelinePaletteResolver.fromMeshColors(mesh)
        assertTrue(TimelinePaletteResolver.backdropContrast(p.haloGlow) >= TimelinePaletteResolver.MIN_ACCENT_CONTRAST)
        assertTrue(distinct(p.nodeRing, p.accentEnd), "ring should stand out from the end accent")
        assertTrue(p.nodeCore.luminance() < 0.02f, "core stays dark")
        assertTrue(satOf(p.nodeCore) < 0.05f, "core stays neutral")
    }

    @Test
    fun phraseColourCyclesThroughTheThreeAccentsAndMatchesTheWordAccent() {
        val p = TimelinePaletteResolver.fromMeshColors(listOf(Color(0xFF3A1F5C), Color(0xFFE0457B), Color(0xFF1B2A4A), Color(0xFF7FD1C7)))
        val first = listOf(p.phraseColor(0), p.phraseColor(1), p.phraseColor(2))
        assertEquals(setOf(p.accentStart, p.accentEnd, p.accentTertiary), first.toSet())
        for (i in -3..9) {
            assertEquals(p.phraseColor(i), p.phraseColor(i + 3))
            assertEquals(p.phraseColor(i), p.wordAccent(i), "word accent of phrase $i")
        }
    }
}
