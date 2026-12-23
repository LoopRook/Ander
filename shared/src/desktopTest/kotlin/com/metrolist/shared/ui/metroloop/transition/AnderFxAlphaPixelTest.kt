// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.transition

import com.metrolist.shared.ui.metroloop.anderfx.ANDER_FX_SONG_CHANGE_HEAD
import com.metrolist.shared.ui.metroloop.anderfx.SongChangeEffect
import com.metrolist.shared.ui.metroloop.anderfx.shaderSource
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Renders the real SkSL/AGSL song-change shader sources with Skia on the desktop and checks the transparent-bottom
 * contract: plain old/new panes at the ends transparent included, bright background through the transparent bottom
 * (no black square), no pop near the end, and different old/new cover transparency. The "before" render uses the
 * same effect bodies with the old head, which forced the outgoing pane's alpha to 1.
 */
class AnderFxAlphaPixelTest {
    private val width = 96
    private val height = 96
    private val info = ImageInfo.makeN32Premul(width, height)

    /** The pre-fix head: the outgoing pane is always opaque and cover() drops the input alpha. */
    private val oldHead =
        """
        uniform shader uCover;
        uniform float2 uSize;
        uniform float uProgress;
        uniform float uDirection;
        uniform float uRole;
        float3 cover(float2 px) { return float3(uCover.eval(clamp(px, float2(0.5), uSize - 0.5)).rgb); }
        float3 coverOr(float2 at, float3 own) { return cover(at); }
        float4 paneColor(float3 color, float newCoverage, float2 px) {
          float a = uRole > 0.5 ? newCoverage : 1.0;
          return float4(clamp(color, 0.0, 1.0) * a, a);
        }
        """

    private fun oldSource(effect: SongChangeEffect): String = effect.shaderSource.replace(ANDER_FX_SONG_CHANGE_HEAD, oldHead)

    private fun packRgba(
        bytes: ByteArray,
        offset: Int,
        r: Int,
        g: Int,
        b: Int,
        a: Int,
    ) {
        val bgra = info.colorType == ColorType.BGRA_8888
        bytes[offset] = (if (bgra) b else r).toByte()
        bytes[offset + 1] = g.toByte()
        bytes[offset + 2] = (if (bgra) r else b).toByte()
        bytes[offset + 3] = a.toByte()
    }

    private fun unpackRgba(
        bytes: ByteArray,
        offset: Int,
    ): IntArray {
        val bgra = info.colorType == ColorType.BGRA_8888
        val c0 = bytes[offset].toInt() and 0xFF
        val c1 = bytes[offset + 1].toInt() and 0xFF
        val c2 = bytes[offset + 2].toInt() and 0xFF
        val a = bytes[offset + 3].toInt() and 0xFF
        return intArrayOf(if (bgra) c2 else c0, c1, if (bgra) c0 else c2, a)
    }

    private fun coverBytes(
        variant: Int,
        transparentBottom: Boolean,
        empty: Boolean = false,
    ): ByteArray {
        val bytes = ByteArray(width * height * 4)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val stripe = if ((x / 12 + y / 16 + variant) % 3 == 0) 255 else 35
                val r = if (variant == 0) stripe else (x * 255 / width)
                val g = if (variant == 0) 60 + y * 140 / height else stripe
                val b = if (variant == 0) 255 - x * 180 / width else 80 + ((x + y) % 64) * 2
                val alpha =
                    when {
                        empty -> 0
                        !transparentBottom -> 255
                        y < height * 0.58 -> 255
                        y < height * 0.72 -> ((height * 0.72 - y) / (height * 0.14) * 255).roundToInt().coerceIn(0, 255)
                        else -> 0
                    }
                packRgba(
                    bytes,
                    (y * width + x) * 4,
                    (r * alpha + 127) / 255,
                    (g * alpha + 127) / 255,
                    (b * alpha + 127) / 255,
                    alpha,
                )
            }
        }
        return bytes
    }

    /** One flat light colour, opaque or with the faded bottom. */
    private fun flatCover(faded: Boolean): ByteArray {
        val shape = coverBytes(variant = 0, transparentBottom = faded)
        for (i in 0 until width * height) {
            val alpha = shape[i * 4 + 3].toInt() and 0xFF
            val light = (220 * alpha + 127) / 255
            packRgba(shape, i * 4, light, light, light, alpha)
        }
        return shape
    }

    private fun makeImage(bytes: ByteArray): Image = Image.makeRaster(info, bytes, width * 4)

    private fun renderEffect(
        source: String,
        image: Image,
        progress: Float,
        role: Int,
        stacked: Boolean = false,
    ): ByteArray {
        val runtime = RuntimeEffect.makeForShader(source)
        val builder =
            RuntimeShaderBuilder(runtime).apply {
                uniform("uSize", width.toFloat(), height.toFloat())
                uniform("uField", width.toFloat(), height.toFloat())
                uniform("uOffset", 0f, 0f)
                if (source.contains("uCalmTop")) uniform("uCalmTop", height * 2f)
                if (source.contains("uCalmHead")) uniform("uCalmHead", -height.toFloat())
                uniform("uProgress", progress)
                uniform("uDirection", 1f)
                uniform("uRole", role.toFloat())
                if (source.contains("uStacked")) uniform("uStacked", if (stacked) 1f else 0f)
            }
        image.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR).use { coverShader ->
            builder.child("uCover", coverShader)
            builder.makeShader().use { shader ->
                val surface = Surface.makeRasterN32Premul(width, height)
                try {
                    surface.canvas.clear(0)
                    surface.canvas.drawRect(
                        Rect.makeWH(width.toFloat(), height.toFloat()),
                        Paint().apply { this.shader = shader },
                    )
                    return pixelsOf(surface)
                } finally {
                    surface.close()
                }
            }
        }
    }

    private fun pixelsOf(surface: Surface): ByteArray {
        val snapshot = surface.makeImageSnapshot()
        try {
            val pixmap = snapshot.peekPixels() ?: error("no pixels")
            try {
                val raw = pixmap.buffer.bytes
                val rowBytes = pixmap.rowBytes
                val out = ByteArray(width * height * 4)
                for (y in 0 until height) {
                    System.arraycopy(raw, y * rowBytes, out, y * width * 4, width * 4)
                }
                return out
            } finally {
                pixmap.close()
            }
        } finally {
            snapshot.close()
        }
    }

    // Bright warm background a black or empty pane would be obvious against.
    private val bgR = 250
    private val bgG = 240
    private val bgB = 80
    private val bgArgb = (0xFF shl 24) or (bgR shl 16) or (bgG shl 8) or bgB

    private fun backgroundSurface(): Surface = Surface.makeRasterN32Premul(width, height).also { surface -> surface.canvas.clear(bgArgb) }

    private fun drawPane(
        surface: Surface,
        pane: ByteArray,
        blend: BlendMode,
    ) {
        Image.makeRaster(info, pane, width * 4).use { image ->
            Paint().use { paint ->
                paint.blendMode = blend
                surface.canvas.drawImage(image, 0f, 0f, paint)
            }
        }
    }

    private fun overBackground(premultiplied: ByteArray): ByteArray {
        val out = ByteArray(width * height * 4)
        for (i in 0 until width * height) {
            val p = unpackRgba(premultiplied, i * 4)
            val a = p[3]
            val r = p[0] + bgR * (255 - a) / 255
            val g = p[1] + bgG * (255 - a) / 255
            val b = p[2] + bgB * (255 - a) / 255
            packRgba(out, i * 4, min(255, r), min(255, g), min(255, b), 255)
        }
        return out
    }

    /**
     * The fixed pipeline as Compose draws it: both pane layers output their own coverage, are summed with
     * BlendMode.Plus in an offscreen layer, and the layer is drawn over the background. Skia does the blending so
     * the comparison uses the same rounding as the real graphics layer, not a second hand-written blend formula.
     */
    private fun composeNew(
        effect: SongChangeEffect,
        oldImage: Image,
        newImage: Image,
        progress: Float,
    ): ByteArray {
        val oldPane = renderEffect(effect.shaderSource, oldImage, progress, role = 0)
        val newPane = renderEffect(effect.shaderSource, newImage, progress, role = 1)
        val layer = Surface.makeRasterN32Premul(width, height)
        try {
            layer.canvas.clear(0)
            drawPane(layer, oldPane, BlendMode.PLUS)
            drawPane(layer, newPane, BlendMode.PLUS)
            val combined = pixelsOf(layer)
            val shown = backgroundSurface()
            try {
                drawPane(shown, combined, BlendMode.SRC_OVER)
                return pixelsOf(shown)
            } finally {
                shown.close()
            }
        } finally {
            layer.close()
        }
    }

    /** The pre-fix pipeline: the opaque outgoing pane is drawn, then the incoming one over it with SrcOver. */
    private fun composeOld(
        effect: SongChangeEffect,
        oldImage: Image,
        newImage: Image,
        progress: Float,
    ): ByteArray {
        val source = oldSource(effect)
        val oldPane = renderEffect(source, oldImage, progress, role = 0)
        val newPane = renderEffect(source, newImage, progress, role = 1)
        val shown = backgroundSurface()
        try {
            drawPane(shown, oldPane, BlendMode.SRC_OVER)
            drawPane(shown, newPane, BlendMode.SRC_OVER)
            return pixelsOf(shown)
        } finally {
            shown.close()
        }
    }

    /** The stacked pipeline used by the full-bleed host, where each pane carries its own opaque bleed background. */
    private fun composeStacked(
        effect: SongChangeEffect,
        oldImage: Image,
        newImage: Image,
        progress: Float,
    ): ByteArray {
        val oldPane = renderEffect(effect.shaderSource, oldImage, progress, role = 0, stacked = true)
        val newPane = renderEffect(effect.shaderSource, newImage, progress, role = 1, stacked = true)
        val shown = backgroundSurface()
        try {
            drawPane(shown, oldPane, BlendMode.SRC_OVER)
            drawPane(shown, newPane, BlendMode.SRC_OVER)
            return pixelsOf(shown)
        } finally {
            shown.close()
        }
    }

    private fun plainPane(image: Image): ByteArray {
        val shown = backgroundSurface()
        try {
            shown.canvas.drawImage(image, 0f, 0f)
            return pixelsOf(shown)
        } finally {
            shown.close()
        }
    }

    private fun maxDiff(
        a: ByteArray,
        b: ByteArray,
    ): Int {
        var worst = 0
        for (i in a.indices) {
            if (i % 4 == 3) continue
            worst = max(worst, abs((a[i].toInt() and 0xFF) - (b[i].toInt() and 0xFF)))
        }
        return worst
    }

    private fun isBrightBackground(
        pixelOffset: Int,
        bytes: ByteArray,
    ): Boolean {
        val p = unpackRgba(bytes, pixelOffset)
        return abs(p[0] - bgR) <= 2 && abs(p[1] - bgG) <= 2 && abs(p[2] - bgB) <= 2
    }

    @Test
    fun opaqueCoversMatchTheOldOutputAtEveryProgress() {
        val oldImage = makeImage(coverBytes(variant = 0, transparentBottom = false))
        val newImage = makeImage(coverBytes(variant = 1, transparentBottom = false))
        for (effect in SongChangeEffect.entries) {
            for (p in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
                val before = composeOld(effect, oldImage, newImage, p)
                val after = composeNew(effect, oldImage, newImage, p)
                val diff = maxDiff(before, after)
                assertTrue(diff <= 1, "$effect p=$p opaque output changed by $diff/255")
                val stacked = composeStacked(effect, oldImage, newImage, p)
                val stackedDiff = maxDiff(before, stacked)
                assertTrue(stackedDiff <= 1, "$effect p=$p stacked opaque output changed by $stackedDiff/255")
            }
        }
    }

    @Test
    fun transparentBottomEndsArePlainPanesAndMidTransitionShowsTheBrightBackground() {
        val oldImage = makeImage(coverBytes(variant = 0, transparentBottom = true))
        val newImage = makeImage(coverBytes(variant = 1, transparentBottom = true))
        val oldPlain = plainPane(oldImage)
        val newPlain = plainPane(newImage)
        for (effect in SongChangeEffect.entries) {
            val start = composeNew(effect, oldImage, newImage, 0f)
            val end = composeNew(effect, oldImage, newImage, 1f)
            assertTrue(maxDiff(start, oldPlain) <= 1, "$effect start differs from plain old pane: ${maxDiff(start, oldPlain)}")
            assertTrue(maxDiff(end, newPlain) <= 1, "$effect end differs from plain new pane: ${maxDiff(end, newPlain)}")
            for (p in listOf(0.25f, 0.5f, 0.75f)) {
                val frame = composeNew(effect, oldImage, newImage, p)
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        val offset = (y * width + x) * 4
                        if (y >= height * 0.74) {
                            assertTrue(isBrightBackground(offset, frame), "$effect p=$p transparent bottom not background at $x,$y")
                        }
                    }
                }
            }
            // No pop when the old pane is removed at the end.
            val almost = composeNew(effect, oldImage, newImage, 0.999f)
            assertTrue(maxDiff(almost, end) <= 4, "$effect pop before end: ${maxDiff(almost, end)}")
        }
    }

    @Test
    fun differentOldAndNewTransparencyStaysCleanAndEndsOnThePlainNewCover() {
        val oldImage = makeImage(coverBytes(variant = 0, transparentBottom = false))
        val newImage = makeImage(coverBytes(variant = 1, transparentBottom = true))
        val newPlain = plainPane(newImage)
        for (effect in SongChangeEffect.entries) {
            val start = composeNew(effect, oldImage, newImage, 0f)
            val end = composeNew(effect, oldImage, newImage, 1f)
            assertTrue(maxDiff(start, plainPane(oldImage)) <= 1, "$effect opaque start")
            assertTrue(maxDiff(end, newPlain) <= 1, "$effect end on transparent new cover: ${maxDiff(end, newPlain)}")
            for (p in listOf(0.25f, 0.5f, 0.75f)) {
                val frame = composeNew(effect, oldImage, newImage, p)
                var black = 0
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        val offset = (y * width + x) * 4
                        val rgba = unpackRgba(frame, offset)
                        if (rgba[0] < 8 && rgba[1] < 8 && rgba[2] < 8 && y < height * 0.55) black++
                    }
                }
                assertTrue(black == 0, "$effect p=$p has $black black pixels with a transparent new bottom")
            }
        }
    }

    @Test
    fun theFadedPartOfACoverNeverLendsBlackToItsNeighbours() {
        val whole = makeImage(flatCover(faded = false))
        val faded = makeImage(flatCover(faded = true))
        for (effect in SongChangeEffect.entries) {
            for (role in 0..1) {
                for (step in 1..19) {
                    val p = step / 20f
                    val expected = renderEffect(effect.shaderSource, whole, p, role)
                    val actual = renderEffect(effect.shaderSource, faded, p, role)
                    var worst = 0
                    for (i in 0 until width * height) {
                        val a = unpackRgba(actual, i * 4)
                        val e = unpackRgba(expected, i * 4)
                        if (a[3] < 64 || e[3] < 64) continue
                        for (c in 0..2) worst = max(worst, e[c] * 255 / e[3] - a[c] * 255 / a[3])
                    }
                    assertTrue(worst <= 12, "$effect role=$role p=$p is $worst darker beside the faded bottom")
                }
            }
        }
    }

    /** Fine stripes must vanish in the middle of Soft colours: pools of plain colour, not a bent copy of the picture. */
    @Test
    fun softColoursMeltIntoPlainPoolsWithoutPictureDetail() {
        val stripes = coverBytes(variant = 0, transparentBottom = false)
        for (i in 0 until width * height) {
            val light = if ((i % width) / 2 % 2 == 0) 230 else 25
            packRgba(stripes, i * 4, light, light, light, 255)
        }
        val image = makeImage(stripes)
        val frame = composeNew(SongChangeEffect.SOFT_COLOURS, image, image, 0.5f)
        val window = width / 10
        for (y in 0 until height) {
            val steps =
                IntArray(width - 1) { x ->
                    abs(unpackRgba(frame, (y * width + x + 1) * 4)[0] - unpackRgba(frame, (y * width + x) * 4)[0])
                }
            val calmest = (0..steps.size - window).minOf { from -> (from until from + window).maxOf { steps[it] } }
            assertTrue(calmest <= 12, "row $y still shows picture detail in the pools, step $calmest")
        }
    }

    @Test
    fun aMissingNewCoverKeepsTheOldCoverUntilTheWavePassesWithoutBlack() {
        val oldImage = makeImage(coverBytes(variant = 0, transparentBottom = false))
        val missing = makeImage(coverBytes(variant = 1, transparentBottom = true, empty = true))
        val oldPlain = plainPane(oldImage)
        for (effect in SongChangeEffect.entries) {
            val start = composeNew(effect, oldImage, missing, 0f)
            assertTrue(maxDiff(start, oldPlain) <= 1, "$effect missing new starts plain old")
            val quarter = composeNew(effect, oldImage, missing, 0.25f)
            val mid = composeNew(effect, oldImage, missing, 0.5f)
            assertTrue(countOldPixels(quarter) > width * height / 2, "$effect missing new old cover vanished at quarter")
            assertTrue(countBlack(quarter) == 0, "$effect missing new has black pixels at quarter")
            assertTrue(countBlack(mid) == 0, "$effect missing new has black pixels at mid")
            // With no new cover, every pixel is either the old cover or the bright background. Thick Glass has
            // already swept about three quarters of the frame by progress 0.5, so the old cover still has to
            // cover at least a fifth there rather than vanishing away from the wave.
            val stillOld = countOldPixels(mid)
            assertTrue(stillOld > width * height / 5, "$effect missing new old cover vanished early: $stillOld pixels")
        }
    }

    private fun countOldPixels(frame: ByteArray): Int {
        var old = 0
        for (i in 0 until width * height) {
            if (!isBrightBackground(i * 4, frame)) old++
        }
        return old
    }

    private fun countBlack(frame: ByteArray): Int {
        var black = 0
        for (i in 0 until width * height) {
            val px = unpackRgba(frame, i * 4)
            if (px[0] < 8 && px[1] < 8 && px[2] < 8) black++
        }
        return black
    }

    @Test
    fun thePlainCrossfadeFallbackDoesNotDipOrPop() {
        val oldBytes = coverBytes(variant = 0, transparentBottom = true)
        val newBytes = coverBytes(variant = 1, transparentBottom = true)
        val oldPlain = plainPane(makeImage(oldBytes))
        val newPlain = plainPane(makeImage(newBytes))
        for (step in 0..20) {
            val p = step / 20f
            val frame = ByteArray(width * height * 4)
            for (i in 0 until width * height) {
                val o = unpackRgba(oldBytes, i * 4)
                val n = unpackRgba(newBytes, i * 4)
                val wOld = ((1f - p) * 255f).roundToInt()
                val wNew = (p * 255f).roundToInt()
                val a = min(255, o[3] * wOld / 255 + n[3] * wNew / 255)
                val r = min(a, o[0] * wOld / 255 + n[0] * wNew / 255)
                val g = min(a, o[1] * wOld / 255 + n[1] * wNew / 255)
                val b = min(a, o[2] * wOld / 255 + n[2] * wNew / 255)
                packRgba(frame, i * 4, r, g, b, a)
            }
            val shown = overBackground(frame)
            if (step == 0) assertTrue(maxDiff(shown, oldPlain) <= 2, "crossfade start is not the old pane")
            if (step == 20) assertTrue(maxDiff(shown, newPlain) <= 2, "crossfade end is not the new pane")
            for (i in 0 until width * height) {
                val px = unpackRgba(shown, i * 4)
                assertTrue(!(px[0] < 8 && px[1] < 8 && px[2] < 8), "crossfade p=$p dips to black at $i")
            }
        }
    }

    @Test
    fun renderContactSheetsWhenRequested() {
        val dir = System.getenv("T101_ALPHA_SHEET_DIR") ?: return
        val folder = File(dir)
        folder.mkdirs()
        val beforeSheet = renderSheet(true)
        val afterSheet = renderSheet(false)
        try {
            File(folder, "alpha-sheet-before.png").writeBytes(png(beforeSheet))
            File(folder, "alpha-sheet-after.png").writeBytes(png(afterSheet))
            val combined = Surface.makeRasterN32Premul(width * 5 * 2, height * 8)
            try {
                combined.canvas.clear(0xFF202020.toInt())
                val beforeImage = beforeSheet.makeImageSnapshot()
                val afterImage = afterSheet.makeImageSnapshot()
                try {
                    combined.canvas.drawImage(beforeImage, 0f, 0f)
                    combined.canvas.drawImage(afterImage, (width * 5).toFloat(), 0f)
                } finally {
                    beforeImage.close()
                    afterImage.close()
                }
                val divider =
                    Paint().apply {
                        color = 0xFFFFFFFF.toInt()
                    }
                combined.canvas.drawRect(Rect.makeXYWH((width * 5 - 1).toFloat(), 0f, 2f, (height * 8).toFloat()), divider)
                File(folder, "alpha-sheet.png").writeBytes(png(combined))
            } finally {
                combined.close()
            }
        } finally {
            beforeSheet.close()
            afterSheet.close()
        }
        File(folder, "alpha-metrics.txt").writeText(metrics())
    }

    private fun renderSheet(before: Boolean): Surface {
        val cols = 5
        val rows = 8
        val progressValues = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        val sheet = Surface.makeRasterN32Premul(width * cols, height * rows)
        sheet.canvas.clear(0xFF202020.toInt())
        var row = 0
        for (transparent in listOf(false, true)) {
            val oldImage = makeImage(coverBytes(variant = 0, transparentBottom = transparent))
            val newImage = makeImage(coverBytes(variant = 1, transparentBottom = transparent))
            for (effect in SongChangeEffect.entries) {
                for ((col, p) in progressValues.withIndex()) {
                    val frame =
                        if (before) {
                            composeOld(effect, oldImage, newImage, p)
                        } else {
                            composeNew(effect, oldImage, newImage, p)
                        }
                    Image.makeRaster(info, frame, width * 4).use { img ->
                        sheet.canvas.drawImageRect(
                            img,
                            Rect.makeXYWH((col * width).toFloat(), (row * height).toFloat(), width.toFloat(), height.toFloat()),
                        )
                    }
                }
                row++
            }
        }
        return sheet
    }

    private fun png(surface: Surface): ByteArray {
        val image = surface.makeImageSnapshot()
        try {
            val data = image.encodeToData(EncodedImageFormat.PNG, 100) ?: error("png encode failed")
            return data.bytes
        } finally {
            image.close()
        }
    }

    private fun metrics(): String {
        val progressValues = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        val out = StringBuilder()
        val opaqueOld = makeImage(coverBytes(variant = 0, transparentBottom = false))
        val opaqueNew = makeImage(coverBytes(variant = 1, transparentBottom = false))
        var worstOpaque = 0
        var worstStacked = 0
        for (effect in SongChangeEffect.entries) {
            var effectWorst = 0
            var effectStacked = 0
            for (p in progressValues) {
                val before = composeOld(effect, opaqueOld, opaqueNew, p)
                val diff = maxDiff(before, composeNew(effect, opaqueOld, opaqueNew, p))
                val stackedDiff = maxDiff(before, composeStacked(effect, opaqueOld, opaqueNew, p))
                effectWorst = max(effectWorst, diff)
                worstOpaque = max(worstOpaque, diff)
                effectStacked = max(effectStacked, stackedDiff)
                worstStacked = max(worstStacked, stackedDiff)
            }
            out.appendLine("opaque $effect max_diff=$effectWorst/255 stacked_max_diff=$effectStacked/255")
        }
        out.appendLine("opaque max_diff=$worstOpaque/255 stacked_max_diff=$worstStacked/255")
        val transparentOld = makeImage(coverBytes(variant = 0, transparentBottom = true))
        val transparentNew = makeImage(coverBytes(variant = 1, transparentBottom = true))
        val oldPlain = plainPane(transparentOld)
        val newPlain = plainPane(transparentNew)
        for (effect in SongChangeEffect.entries) {
            val start = maxDiff(composeNew(effect, transparentOld, transparentNew, 0f), oldPlain)
            val end = maxDiff(composeNew(effect, transparentOld, transparentNew, 1f), newPlain)
            val pop = maxDiff(composeNew(effect, transparentOld, transparentNew, 0.999f), newPlain)
            out.appendLine("transparent $effect start_diff=$start end_diff=$end pop_diff=$pop/255")
        }
        val oldOpaque = makeImage(coverBytes(variant = 0, transparentBottom = false))
        val missing = makeImage(coverBytes(variant = 1, transparentBottom = true, empty = true))
        for (effect in SongChangeEffect.entries) {
            val quarter = composeNew(effect, oldOpaque, missing, 0.25f)
            val mid = composeNew(effect, oldOpaque, missing, 0.5f)
            out.appendLine(
                "missing_new $effect quarter_old_px=${countOldPixels(
                    quarter,
                )} mid_old_px=${countOldPixels(mid)} black_px=${countBlack(quarter) + countBlack(mid)}",
            )
        }
        val oldT = coverBytes(variant = 0, transparentBottom = true)
        val newT = coverBytes(variant = 1, transparentBottom = true)
        var crossBlack = 0
        var crossWorstStart = 0
        var crossWorstEnd = 0
        val cfOldPlain = plainPane(makeImage(oldT))
        val cfNewPlain = plainPane(makeImage(newT))
        for (step in 0..20) {
            val p = step / 20f
            val frame = ByteArray(width * height * 4)
            for (i in 0 until width * height) {
                val o = unpackRgba(oldT, i * 4)
                val n = unpackRgba(newT, i * 4)
                val wOld = ((1f - p) * 255f).roundToInt()
                val wNew = (p * 255f).roundToInt()
                val a = min(255, o[3] * wOld / 255 + n[3] * wNew / 255)
                val r = min(a, o[0] * wOld / 255 + n[0] * wNew / 255)
                val g = min(a, o[1] * wOld / 255 + n[1] * wNew / 255)
                val b = min(a, o[2] * wOld / 255 + n[2] * wNew / 255)
                packRgba(frame, i * 4, r, g, b, a)
            }
            val shown = overBackground(frame)
            crossBlack += countBlack(shown)
            if (step == 0) crossWorstStart = maxDiff(shown, cfOldPlain)
            if (step == 20) crossWorstEnd = maxDiff(shown, cfNewPlain)
        }
        out.appendLine("crossfade start_diff=$crossWorstStart end_diff=$crossWorstEnd black_px=$crossBlack")
        return out.toString()
    }
}
