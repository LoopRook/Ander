// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx round 4
package com.metrolist.shared.ui.metroloop.background

import androidx.compose.ui.graphics.ImageBitmap
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.metrolist.shared.ui.metroloop.immersive.ArtworkContent
import com.metrolist.shared.ui.metroloop.immersive.detectLetterbox
import com.metrolist.shared.ui.utils.configurePreparedArtwork
import com.metrolist.shared.ui.utils.pixelsToImageBitmap
import com.metrolist.shared.ui.utils.toImageBitmap
import com.metrolist.shared.utils.artworkColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** The blurred copies of a cover are this many pixels on each side; the blur leaves nothing finer to keep. */
internal const val MIST_GRID = 96

/** Blur widths (sigma, as a share of the cover's width), narrowest first. */
internal val MIST_BLURS = floatArrayOf(0.050f, 0.095f, 0.135f, 0.215f)

private const val MIST_CACHE_SIZE = 8

/** What Mist keeps of one cover, as plain numbers. */
internal class MistPixels(
    /** Opaque ARGB pixels, [MIST_GRID] on each side, one picture per entry of [MIST_BLURS]. */
    val blurs: List<IntArray>,
    /** Width over height of the picture the blurs were made from. */
    val aspect: Float,
    /** Direction and strength (OKLab a, b) of the cover's main colour. */
    val leadA: Float,
    val leadB: Float,
    /** 0 for a grey cover, 1 for a colourful one: how far the main colour may step in where colours cancel to mud. */
    val colourful: Float,
    /** 1, sinking to 0 for a cover that is mostly white or light grey: how far its few colours may spread over the page. */
    val tint: Float,
)

/** [MistPixels] with the pictures the shader reads. */
internal class MistCover(
    val pixels: MistPixels,
) {
    val blurs: List<ImageBitmap> = pixels.blurs.map { pixelsToImageBitmap(it, MIST_GRID, MIST_GRID) }
}

/** Per-URL cache, touched from the UI thread only. */
internal object MistCoverCache {
    private val entries = LinkedHashMap<String, MistCover>()

    /** Shown while there is no cover: plain dark grey. */
    val plain: MistCover by lazy { MistCover(mistPixels(intArrayOf(0xFF2A2A2E.toInt()), 1, 1)) }

    operator fun get(url: String?): MistCover? {
        if (url == null) return null
        val hit = entries.remove(url) ?: return null
        entries[url] = hit
        return hit
    }

    operator fun set(
        url: String,
        cover: MistCover,
    ) {
        entries.remove(url)
        entries[url] = cover
        while (entries.size > MIST_CACHE_SIZE) entries.remove(entries.keys.first())
    }
}

/** Loads [url] small (the request the palette uses, so the loader's cache is shared) and blurs it off the main thread. */
internal suspend fun loadMistCover(
    context: PlatformContext,
    url: String,
): MistCover? {
    val bitmap =
        withContext(Dispatchers.IO) {
            try {
                val request =
                    ImageRequest
                        .Builder(context)
                        .artworkColors(url)
                        .configurePreparedArtwork()
                        .build()
                (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toImageBitmap()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        } ?: return null
    return withContext(Dispatchers.Default) {
        val argb = IntArray(bitmap.width * bitmap.height)
        bitmap.readPixels(argb)
        val picture = detectLetterbox(bitmap.width, bitmap.height, argb, bitmap.width, bitmap.height)
        MistCover(mistPixels(argb, bitmap.width, bitmap.height, picture))
    }
}

internal fun mistPixels(
    argb: IntArray,
    width: Int,
    height: Int,
    picture: ArtworkContent = ArtworkContent.Full,
): MistPixels {
    val small = shrink(argb, width, height, picture)
    val lead = mistLead(small)
    return MistPixels(
        blurs = MIST_BLURS.map { gaussian(small, it * MIST_GRID) },
        aspect = width * (picture.right - picture.left) / (height * (picture.bottom - picture.top)),
        leadA = lead[0],
        leadB = lead[1],
        colourful = lead[2],
        tint = 1f - smooth(PLAIN_FROM, PLAIN_TO, plainShare(small)),
    )
}

/** Averages the picture down (or stretches it up) to the square grid: r, g, b per pixel, 0..1. */
private fun shrink(
    argb: IntArray,
    width: Int,
    height: Int,
    picture: ArtworkContent,
): FloatArray {
    val out = FloatArray(MIST_GRID * MIST_GRID * 3)
    val x0 = width * picture.left
    val y0 = height * picture.top
    val stepX = width * (picture.right - picture.left) / MIST_GRID
    val stepY = height * (picture.bottom - picture.top) / MIST_GRID
    for (y in 0 until MIST_GRID) {
        for (x in 0 until MIST_GRID) {
            val left = x0 + x * stepX
            val top = y0 + y * stepY
            var r = 0f
            var g = 0f
            var b = 0f
            var total = 0f
            for (sy in top.toInt()..min(height - 1, ceil(top + stepY).toInt() - 1)) {
                val high = min(top + stepY, sy + 1f) - max(top, sy.toFloat())
                for (sx in left.toInt()..min(width - 1, ceil(left + stepX).toInt() - 1)) {
                    val w = high * (min(left + stepX, sx + 1f) - max(left, sx.toFloat()))
                    if (w <= 0f) continue
                    val p = argb[sy * width + sx]
                    // A see-through cover lies on black, as it does in the player.
                    val lit = w * ((p ushr 24) and 0xFF) / 255f
                    r += lit * ((p shr 16) and 0xFF) / 255f
                    g += lit * ((p shr 8) and 0xFF) / 255f
                    b += lit * (p and 0xFF) / 255f
                    total += w
                }
            }
            if (total <= 0f) continue
            val at = (y * MIST_GRID + x) * 3
            out[at] = r / total
            out[at + 1] = g / total
            out[at + 2] = b / total
        }
    }
    return out
}

private fun reflected(index: Int): Int {
    var i = index
    while (i < 0 || i >= MIST_GRID) i = if (i < 0) -i - 1 else 2 * MIST_GRID - 1 - i
    return i
}

/** Gaussian blur with mirrored edges, so an edge row is never smeared. */
private fun gaussian(
    source: FloatArray,
    sigma: Float,
): IntArray {
    val radius = ceil(3f * sigma).toInt()
    val weights = FloatArray(2 * radius + 1) { exp(-((it - radius) * (it - radius)) / (2f * sigma * sigma)) }
    val sum = weights.sum()
    for (k in weights.indices) weights[k] /= sum
    val across = FloatArray(source.size)
    val down = FloatArray(source.size)
    for (y in 0 until MIST_GRID) {
        for (x in 0 until MIST_GRID) {
            val at = (y * MIST_GRID + x) * 3
            for (k in weights.indices) {
                val from = (y * MIST_GRID + reflected(x + k - radius)) * 3
                for (c in 0..2) across[at + c] += source[from + c] * weights[k]
            }
        }
    }
    val rowSize = MIST_GRID * 3
    for (y in 0 until MIST_GRID) {
        for (k in weights.indices) {
            val from = reflected(y + k - radius) * rowSize
            for (i in 0 until rowSize) down[y * rowSize + i] += across[from + i] * weights[k]
        }
    }
    return toArgb(down)
}

private fun toArgb(rgb: FloatArray): IntArray =
    IntArray(rgb.size / 3) {
        (0xFF shl 24) or (byteOf(rgb[it * 3]) shl 16) or (byteOf(rgb[it * 3 + 1]) shl 8) or byteOf(rgb[it * 3 + 2])
    }

private fun byteOf(value: Float): Int = (value * 255f).roundToInt().coerceIn(0, 255)

/** A pixel is plain when its channels lie this close together and it is not dark: black lets the colours beside it shine. */
private const val PLAIN_SPREAD = 24f / 255f
private const val PLAIN_LIGHT = 110f / 255f

/** A cover is coloured as its colours are up to the first share of plain pixels, and left grey from the second. */
private const val PLAIN_FROM = 0.3f
private const val PLAIN_TO = 0.6f

/** How much a row counts: the lower part of the cover more, because the background joins it there. */
private fun rowWeight(y: Int): Float = 0.25f + 2f * (y / (MIST_GRID - 1f)).pow(1.3f)

/** The share of the cover that is white or light grey. */
private fun plainShare(small: FloatArray): Float {
    var plain = 0f
    var all = 0f
    for (y in 0 until MIST_GRID) {
        val weight = rowWeight(y)
        for (x in 0 until MIST_GRID) {
            val at = (y * MIST_GRID + x) * 3
            val most = max(small[at], max(small[at + 1], small[at + 2]))
            val least = min(small[at], min(small[at + 1], small[at + 2]))
            all += weight
            if (most > PLAIN_LIGHT && most - least < PLAIN_SPREAD) plain += weight
        }
    }
    return plain / all
}

private const val DEG = (PI / 180.0).toFloat()

private class Lead(
    val lab: FloatArray,
) {
    val chroma = hypot(lab[1], lab[2])
    val hue = atan2(lab[2], lab[1])
}

/**
 * The cover's main colour: the clearest colour that covers the most, by [rowWeight]. Returns its deeper shade's a and b (OKLab), at a set strength, and how colourful the cover is.
 * A warm colour leans a little to red as it deepens, so orange turns to rust and not to brown.
 */
private fun mistLead(small: FloatArray): FloatArray {
    val sums = FloatArray(4096 * 3)
    val counts = IntArray(4096)
    val weights = FloatArray(4096)
    for (y in 0 until MIST_GRID) {
        val low = rowWeight(y)
        for (x in 0 until MIST_GRID) {
            val at = (y * MIST_GRID + x) * 3
            val bin = ((byteOf(small[at]) shr 4) shl 8) or ((byteOf(small[at + 1]) shr 4) shl 4) or (byteOf(small[at + 2]) shr 4)
            for (c in 0..2) sums[bin * 3 + c] += small[at + c]
            counts[bin]++
            weights[bin] += low
        }
    }
    var lead = Lead(floatArrayOf(0f, 0f, 0f))
    var best = -1f
    for (bin in counts.indices) {
        val n = counts[bin]
        if (n == 0) continue
        val found = Lead(srgbToOklab(sums[bin * 3] / n, sums[bin * 3 + 1] / n, sums[bin * 3 + 2] / n))
        val clear = weights[bin] * found.chroma * found.chroma * found.chroma
        if (clear > best) {
            best = clear
            lead = found
        }
    }
    val lightness = lead.lab[0]
    val pastel = lead.chroma > 0.035f && lightness > 0.78f
    val degrees = lead.hue / DEG
    val deepHue =
        when {
            lead.chroma <= 0.02f -> lead.hue
            degrees > 20f && degrees < 110f -> (20f + (degrees - 20f) * 0.9f) * DEG
            degrees < -120f -> lead.hue + 18f * DEG
            else -> lead.hue
        }
    val deepChroma = min(0.19f, lead.chroma * if (pastel) 1.85f else 1.15f)
    val deep = inSrgb(floatArrayOf((lightness - 0.20f).coerceIn(0.22f, 0.62f), deepChroma * cos(deepHue), deepChroma * sin(deepHue)))
    val strength = hypot(deep[1], deep[2])
    val scale = strength.coerceIn(0.085f, 0.13f) / max(strength, 0.01f)
    return floatArrayOf(deep[1] * scale, deep[2] * scale, smooth(0.028f, 0.055f, familyChroma(small, lead, pastel, deepChroma)))
}

/** Mean strength of the main colour and its close relatives in the cover; near zero for a grey cover. */
private fun familyChroma(
    small: FloatArray,
    lead: Lead,
    pastel: Boolean,
    deepChroma: Float,
): Float {
    val palette = selectMeshColors(quantizeMeshSwatches(toArgb(small)))
    val floor = max(0.018f, lead.chroma * if (pastel) 0.55f else 0.28f)
    val partners = ArrayList<Lead>()
    (0 until MESH_SLOT_COUNT)
        .map { slot -> Lead(srgbToOklab(palette[slot].red, palette[slot].green, palette[slot].blue)) }
        .filter { hueGap(it.hue, lead.hue) <= 60f * DEG && it.chroma >= floor && labGap(it.lab, lead.lab) > 0.05f }
        .sortedByDescending { it.chroma }
        .forEach { found -> if (partners.size < 2 && partners.all { labGap(it.lab, found.lab) > 0.055f }) partners += found }
    val middle = min(0.19f, lead.chroma * if (pastel) 1.60f else 1.08f)
    val light = min(0.20f, max(0.006f, lead.chroma * if (pastel) 1.10f else 0.85f))
    val shades = if (lead.lab[0] > 0.80f) listOf(deepChroma, middle, light) else listOf(deepChroma, light, middle)
    return (listOf(lead.chroma) + partners.map { it.chroma } + shades).take(4).sum() / 4f
}

private fun hueGap(
    a: Float,
    b: Float,
): Float {
    val gap = abs(a - b) % (360f * DEG)
    return min(gap, 360f * DEG - gap)
}

private fun labGap(
    a: FloatArray,
    b: FloatArray,
): Float = hypot(hypot(a[0] - b[0], a[1] - b[1]), a[2] - b[2])

private fun smooth(
    from: Float,
    to: Float,
    value: Float,
): Float {
    val t = ((value - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun toLinear(v: Float): Float = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)

private fun oklabOfLinear(
    r: Float,
    g: Float,
    b: Float,
): FloatArray {
    val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
    val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
    val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
    return floatArrayOf(
        0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s,
        1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s,
        0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s,
    )
}

private fun srgbToOklab(
    r: Float,
    g: Float,
    b: Float,
): FloatArray = oklabOfLinear(toLinear(r), toLinear(g), toLinear(b))

/** The nearest colour a screen can show, by cutting each channel. */
private fun inSrgb(lab: FloatArray): FloatArray {
    val l = (lab[0] + 0.3963377774f * lab[1] + 0.2158037573f * lab[2]).pow(3)
    val m = (lab[0] - 0.1055613458f * lab[1] - 0.0638541728f * lab[2]).pow(3)
    val s = (lab[0] - 0.0894841775f * lab[1] - 1.2914855480f * lab[2]).pow(3)
    return oklabOfLinear(
        (4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s).coerceIn(0f, 1f),
        (-1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s).coerceIn(0f, 1f),
        (-0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s).coerceIn(0f, 1f),
    )
}
