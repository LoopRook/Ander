// MetroLoop (Metrolist fork), GPL-3.0.
// Behaviour after Obsidian Music v3.5.1 by Varun (github.com/Varun7009): the display typeface (Inter, OFL-1.1).
package com.metrolist.shared.ui.metroloop.lyrics.core

import java.io.File
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Guards the bundled font files (Inter, and since T153 the title typefaces Geologica and Rubik): each must be a real font
 * of the right weight, small, and shipped with its licence.
 */
class InterFontFilesTest {
    private val fontDir = File("src/commonMain/composeResources/font")
    private val weights =
        mapOf(
            "inter_regular.ttf" to 400,
            "inter_medium.ttf" to 500,
            "inter_semibold.ttf" to 600,
            "inter_bold.ttf" to 700,
            "inter_extrabold.ttf" to 800,
            "inter_black.ttf" to 900,
        )
    private val titleWeights =
        mapOf(
            "geologica_extrabold.ttf" to 800,
            "geologica_black.ttf" to 900,
            "rubik_regular.ttf" to 400,
            "rubik_medium.ttf" to 500,
            "rubik_bold.ttf" to 700,
        )

    // Every letter Vietnamese adds to Latin-1 and Latin Extended-A.
    private val vietnamese = listOf(0x01A0, 0x01A1, 0x01AF, 0x01B0) + (0x1EA0..0x1EF9)

    private fun table(
        bytes: ByteArray,
        tag: String,
    ): Int? {
        val buffer = ByteBuffer.wrap(bytes)
        val tableCount = buffer.getShort(4).toInt() and 0xFFFF
        for (i in 0 until tableCount) {
            val entry = 12 + i * 16
            val name = String(bytes, entry, 4, Charsets.ISO_8859_1)
            if (name == tag) return buffer.getInt(entry + 8)
        }
        return null
    }

    @Test
    fun everyWeightIsAValidFontWithItsWeightClass() {
        for ((file, weight) in weights + titleWeights) {
            val bytes = File(fontDir, file).readBytes()
            assertEquals(0x00010000, ByteBuffer.wrap(bytes).getInt(0), "$file is a TrueType font")
            val os2 = table(bytes, "OS/2")
            assertTrue(os2 != null, "$file has an OS/2 table")
            assertEquals(weight, ByteBuffer.wrap(bytes).getShort(os2!! + 4).toInt() and 0xFFFF, "$file weight class")
        }
    }

    @Test
    fun theSixFilesStaySmall() {
        val sizes = weights.keys.map { File(fontDir, it).length() }
        assertTrue(sizes.all { it in 20_000..150_000 }, "each file is a Latin subset, not the full font: $sizes")
        assertTrue(sizes.sum() < 400_000, "all six together: ${sizes.sum()}")
    }

    @Test
    fun everyFontHasOutlinesAndACharacterMap() {
        for (file in weights.keys + titleWeights.keys) {
            val bytes = File(fontDir, file).readBytes()
            val cmap = table(bytes, "cmap")
            assertTrue(cmap != null, "$file has a character map")
            assertTrue(table(bytes, "glyf") != null, "$file has outlines")
        }
    }

    @Test
    fun theLicenceTextShipsWithTheFonts() {
        val licence = File("src/commonMain/composeResources/files/licenses/inter/OFL.txt").readText()
        assertTrue("SIL OPEN FONT LICENSE Version 1.1" in licence)
        assertTrue("The Inter Project Authors" in licence)
    }

    private fun bmpCodePoints(bytes: ByteArray): Set<Int> = bmpGlyphs(bytes).keys

    /** The glyph of every BMP code point in the font's (3,1) character map, read from its format 4 subtable. */
    private fun bmpGlyphs(bytes: ByteArray): Map<Int, Int> {
        val buffer = ByteBuffer.wrap(bytes)
        val cmap = table(bytes, "cmap")!!
        val subtables = buffer.getShort(cmap + 2).toInt() and 0xFFFF
        var subtable = -1
        for (i in 0 until subtables) {
            val record = cmap + 4 + i * 8
            val platform = buffer.getShort(record).toInt() and 0xFFFF
            val encoding = buffer.getShort(record + 2).toInt() and 0xFFFF
            if (platform == 3 && encoding == 1) subtable = cmap + buffer.getInt(record + 4)
        }
        assertTrue(subtable >= 0, "has a (3,1) character map")
        assertEquals(4, buffer.getShort(subtable).toInt() and 0xFFFF, "format 4")
        val segments = (buffer.getShort(subtable + 6).toInt() and 0xFFFF) / 2
        val endCodes = subtable + 14
        val startCodes = endCodes + segments * 2 + 2
        val deltas = startCodes + segments * 2
        val rangeOffsets = deltas + segments * 2
        val out = HashMap<Int, Int>()
        for (i in 0 until segments) {
            val end = buffer.getShort(endCodes + i * 2).toInt() and 0xFFFF
            val start = buffer.getShort(startCodes + i * 2).toInt() and 0xFFFF
            val offsetAt = rangeOffsets + i * 2
            for (code in start..end) {
                if (code == 0xFFFF) continue
                val rangeOffset = buffer.getShort(offsetAt).toInt() and 0xFFFF
                val glyph =
                    if (rangeOffset == 0) {
                        (code + buffer.getShort(deltas + i * 2)) and 0xFFFF
                    } else {
                        val at = offsetAt + rangeOffset + (code - start) * 2
                        val raw = buffer.getShort(at).toInt() and 0xFFFF
                        if (raw == 0) 0 else (raw + buffer.getShort(deltas + i * 2)) and 0xFFFF
                    }
                if (glyph != 0) out[code] = glyph
            }
        }
        return out
    }

    @Test
    fun theFontsCoverExactlyWhatTheFaceRuleSendsToInter() {
        for (file in weights.keys) {
            val covered = bmpCodePoints(File(fontDir, file).readBytes())
            for (letter in "AZaz09éÿŁžẠỹ") assertTrue(letter.code in covered, "$file has $letter")
            for (outside in listOf('Ж', 'Ω', '你', 'あ', '한', 'ا', 'न', 'ก')) assertTrue(outside.code !in covered, "$file has no $outside")
            // Every letter the rule lets Inter draw is in the font.
            for (range in LyricsTypeRules.InterSubsetRanges) {
                for (code in range) {
                    if (code.toChar().isLetter()) assertTrue(code in covered, "$file is missing U+${code.toString(16)}")
                }
            }
        }
    }

    @Test
    fun interDrawsAllOfVietnameseAndTheSchwa() {
        for (file in weights.keys) {
            val missing = vietnamese + "Əə".map { it.code } - bmpCodePoints(File(fontDir, file).readBytes())
            assertTrue(missing.isEmpty(), "$file is missing ${missing.map { it.toChar() }}")
        }
        assertEquals(LyricsFace.INTER, LyricsTypeRules.faceFor("Người ơi, mưa về"))
        assertEquals(LyricsFace.INTER, LyricsTypeRules.faceFor("Əlvida, gəl"))
    }

    @Test
    fun theTitleFontsDrawTheAlphabetsTheyShipFor() {
        for (file in titleWeights.keys) {
            val covered = bmpCodePoints(File(fontDir, file).readBytes())
            val needed = "AZaz09éÿŁžșț".map { it.code } + (0x0410..0x044F) + "ЁёЄєІіЇїҐґЎўЉљЊњЂђЋћЏџ".map { it.code }
            assertTrue(covered.containsAll(needed), "$file is missing ${(needed - covered).map { it.toChar() }}")
        }
        // Rubik itself has no Greek and not all of Vietnamese.
        for (file in titleWeights.keys.filter { it.startsWith("geologica") }) {
            val covered = bmpCodePoints(File(fontDir, file).readBytes())
            val needed = vietnamese + (0x0391..0x03A1) + (0x03A3..0x03CE) + "Əə".map { it.code }
            assertTrue(covered.containsAll(needed), "$file is missing ${(needed - covered).map { it.toChar() }}")
        }
    }

    private fun ByteBuffer.u16(at: Int): Int = getShort(at).toInt() and 0xFFFF

    /** What the font's `tnum` feature turns each of [glyphs] into; it holds single substitutions only. */
    private fun evenWidth(
        bytes: ByteArray,
        glyphs: List<Int>,
        file: String,
    ): List<Int> {
        val buffer = ByteBuffer.wrap(bytes)
        val gsub = table(bytes, "GSUB")
        assertTrue(gsub != null, "$file has substitutions")
        val features = gsub + buffer.u16(gsub + 6)
        val lookups = gsub + buffer.u16(gsub + 8)
        val records = (0 until buffer.u16(features)).map { features + 2 + it * 6 }
        val tnum = records.firstOrNull { String(bytes, it, 4, Charsets.ISO_8859_1) == "tnum" }
        assertTrue(tnum != null, "$file has tnum")
        val feature = features + buffer.u16(tnum + 4)
        val swaps = HashMap<Int, Int>()
        for (i in 0 until buffer.u16(feature + 2)) {
            val lookup = lookups + buffer.u16(lookups + 2 + buffer.u16(feature + 4 + i * 2) * 2)
            for (j in 0 until buffer.u16(lookup + 4)) {
                var subtable = lookup + buffer.u16(lookup + 6 + j * 2)
                var type = buffer.u16(lookup)
                if (type == 7) {
                    type = buffer.u16(subtable + 2)
                    subtable += buffer.getInt(subtable + 4)
                }
                assertEquals(1, type, "$file: tnum swaps one glyph for one")
                coveredGlyphs(buffer, subtable + buffer.u16(subtable + 2)).forEachIndexed { index, glyph ->
                    val swapped =
                        if (buffer.u16(subtable) == 1) {
                            (glyph + buffer.u16(subtable + 4)) and 0xFFFF
                        } else {
                            buffer.u16(subtable + 6 + index * 2)
                        }
                    swaps.putIfAbsent(glyph, swapped)
                }
            }
        }
        return glyphs.map { swaps[it] ?: it }
    }

    /** The glyphs of a coverage table, in order. */
    private fun coveredGlyphs(
        buffer: ByteBuffer,
        at: Int,
    ): List<Int> {
        val count = buffer.u16(at + 2)
        if (buffer.u16(at) == 1) return (0 until count).map { buffer.u16(at + 4 + it * 2) }
        return (0 until count).flatMap { buffer.u16(at + 4 + it * 6)..buffer.u16(at + 6 + it * 6) }
    }

    private fun advance(
        bytes: ByteArray,
        glyph: Int,
    ): Int {
        val buffer = ByteBuffer.wrap(bytes)
        val wide = buffer.u16(table(bytes, "hhea")!! + 34)
        return buffer.u16(table(bytes, "hmtx")!! + minOf(glyph, wide - 1) * 4)
    }

    @Test
    fun everyFontHasEqualWidthNumbers() {
        for (file in weights.keys + titleWeights.keys) {
            val bytes = File(fontDir, file).readBytes()
            val glyphs = bmpGlyphs(bytes)
            val digits = evenWidth(bytes, ('0'..'9').map { glyphs.getValue(it.code) }, file)
            assertEquals(10, digits.toSet().size, "$file: ten different digits")
            val widths = digits.map { advance(bytes, it) }
            assertTrue(widths.all { it > 0 }, "$file: $widths")
            // Geologica draws its even-width 6 a little wider itself: 1303 against 1296 in ExtraBold, 1304 in Black.
            val spare = if (file.startsWith("geologica")) widths.min() / 100 else 0
            assertTrue(widths.max() - widths.min() <= spare, "$file: $widths")
        }
    }

    /** The Windows English record [id] of the font's name table. */
    private fun name(
        bytes: ByteArray,
        id: Int,
    ): String? {
        val buffer = ByteBuffer.wrap(bytes)
        val names = table(bytes, "name")!!
        val strings = names + buffer.u16(names + 4)
        for (i in 0 until buffer.u16(names + 2)) {
            val record = names + 6 + i * 12
            if (buffer.u16(record) != 3 || buffer.u16(record + 4) != 0x409 || buffer.u16(record + 6) != id) continue
            return String(bytes, strings + buffer.u16(record + 10), buffer.u16(record + 8), Charsets.UTF_16BE)
        }
        return null
    }

    @Test
    fun everyFontNamesItsOwnWeight() {
        val styles = mapOf(400 to "Regular", 500 to "Medium", 600 to "SemiBold", 700 to "Bold", 800 to "ExtraBold", 900 to "Black")
        for ((file, weight) in weights + titleWeights) {
            val bytes = File(fontDir, file).readBytes()
            val family = file.substringBefore('_').replaceFirstChar { it.uppercase() }
            val style = styles.getValue(weight)
            val plain = weight == 400 || weight == 700
            assertEquals(if (plain) family else "$family $style", name(bytes, 1), "$file family")
            assertEquals(if (plain) style else "Regular", name(bytes, 2), "$file style")
            assertEquals("$family $style", name(bytes, 4), "$file full name")
            assertEquals("$family-$style", name(bytes, 6), "$file PostScript name")
        }
    }

    @Test
    fun theTitleFontsShipWithTheirLicences() {
        for ((family, authors) in mapOf("geologica" to "The Geologisk Project Authors", "rubik" to "The Rubik Project Authors")) {
            val licence = File("src/commonMain/composeResources/files/licenses/$family/OFL.txt").readText()
            assertTrue("SIL OPEN FONT LICENSE Version 1.1" in licence, family)
            assertTrue(authors in licence, family)
        }
    }
}
