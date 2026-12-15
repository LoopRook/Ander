// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.background

import androidx.compose.ui.graphics.Color
import com.metrolist.shared.settings.LiveBackgroundLook
import com.metrolist.shared.ui.metroloop.anderfx.ANDER_FX_BLOOM_SOURCE
import com.metrolist.shared.ui.metroloop.anderfx.shaderSource
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.log
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * CPU reference of the three Live Background looks and the readable() ceiling. Checks that white text on top keeps
 * at least 4.5:1 contrast with awkward palettes (all white, all black, all yellow and neon).
 */
class BackgroundLookTest {
    private data class Rgb(
        val r: Float,
        val g: Float,
        val b: Float,
    ) {
        fun color(): Color = Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f))
    }

    private val palettes =
        mapOf(
            "white" to List(4) { Rgb(1f, 1f, 1f) },
            "black" to List(4) { Rgb(0f, 0f, 0f) },
            "yellow" to List(4) { Rgb(1f, 1f, 0f) },
            "neon" to
                listOf(
                    Rgb(1f, 0f, 1f),
                    Rgb(0f, 1f, 0f),
                    Rgb(0f, 1f, 1f),
                    Rgb(1f, 0f, 0f),
                ),
            "awkward-mix" to
                listOf(
                    Rgb(1f, 1f, 1f),
                    Rgb(1f, 1f, 0f),
                    Rgb(0f, 1f, 0f),
                    Rgb(0f, 0f, 0f),
                ),
        )

    private fun mix(
        a: Rgb,
        b: Rgb,
        f: Float,
    ): Rgb {
        val t = f.coerceIn(0f, 1f)
        return Rgb(a.r + (b.r - a.r) * t, a.g + (b.g - a.g) * t, a.b + (b.b - a.b) * t)
    }

    private fun smoothstep(
        e0: Float,
        e1: Float,
        x: Float,
    ): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun modf(
        x: Float,
        y: Float,
    ): Float = x - y * floor(x / y)

    private fun turn(x: Float): Float = modf(x, 6.2831853f)

    private fun rotate(
        a: Float,
        v: Pair<Float, Float>,
    ): Pair<Float, Float> {
        val c = cos(a)
        val s = sin(a)
        return c * v.first - s * v.second to s * v.first + c * v.second
    }

    private fun shear(
        q: Pair<Float, Float>,
        angle: Float,
        freq: Float,
        amp: Float,
        phase: Float,
    ): Pair<Float, Float> {
        val dx = cos(angle)
        val dy = sin(angle)
        val k = amp * sin((dx * q.first + dy * q.second) * freq + phase)
        return q.first - dy * k to q.second + dx * k
    }

    private fun hook(
        q: Pair<Float, Float>,
        px: Float,
        py: Float,
        radius: Float,
        strength: Float,
    ): Pair<Float, Float> {
        val dx = q.first - px
        val dy = q.second - py
        val ang = strength * exp(-(dx * dx + dy * dy) / (radius * radius))
        val r = rotate(ang, dx to dy)
        return px + r.first to py + r.second
    }

    private fun flowColor(
        colors: List<Rgb>,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        time: Float,
    ): Rgb {
        val tau = time * 0.5f * 0.90f
        var q = ((x - 0.5f * w) / h / 0.752f) to ((y - 0.5f * h) / h / 0.752f)
        val a1 = 0.42f + turn(tau * 0.104f)
        q = shear(q, a1, 2.05f, 0.64f, turn(tau * 0.49f))
        q =
            hook(
                q,
                0.54f * sin(turn(tau * 0.29f) + 0.5f),
                0.35f * cos(turn(tau * 0.22f) + 1.2f),
                0.66f,
                2.015f * (0.82f + 0.18f * sin(turn(tau * 0.19f))),
            )
        val a2 = a1 + 1.28f + 0.34f * sin(turn(tau * 0.13f))
        q = shear(q, a2, 2.48f, 0.52f, turn(-tau * 0.44f) + 1.8f)
        q =
            hook(
                q,
                -0.56f * cos(turn(tau * 0.25f) + 2.1f),
                -0.37f * sin(turn(tau * 0.20f) + 0.4f),
                0.70f,
                -1.575f * (0.80f + 0.20f * cos(turn(tau * 0.16f))),
            )
        val a3 = a2 + 1.10f + 0.22f * cos(turn(tau * 0.12f))
        q = shear(q, a3, 2.85f, 0.16f, turn(tau * 0.35f) + 3.4f)
        val m = rotate(0.28f + turn(tau * 0.058f), q)
        val bandCoord =
            (m.first * 0.84f + m.second * -0.54f) * 2.045f +
                0.38f * sin((m.first * 0.54f + m.second * 0.84f) * 1.45f + turn(tau * 0.28f)) +
                modf(tau * 0.355f, 4f)
        val wrapped = modf(bandCoord, 4f)
        val sA = floor(wrapped)
        val f = smoothstep(0.16f, 0.84f, wrapped - sA)

        fun stopAt(k: Float): Rgb =
            when {
                k < 0.5f -> colors[0]
                k < 1.5f -> colors[2]
                k < 2.5f -> colors[1]
                else -> colors[3]
            }
        val band = mix(stopAt(sA), stopAt(modf(sA + 1f, 4f)), f)
        val canvasPhase =
            (m.first * 2.38f + m.second * 2.58f) +
                0.46f * sin((m.first * -1.60f + m.second * 1.30f) + turn(tau * 0.27f)) -
                turn(tau * 0.32f)
        val wave = 0.5f + 0.5f * sin(canvasPhase + 0.52f * sin(canvasPhase))
        val cut = -0.14f + (0.74f - -0.14f) * 0.30f
        val ink = smoothstep(cut - 0.16f, cut + 0.30f, wave)
        val sum = colors.reduce { a, b -> Rgb(a.r + b.r, a.g + b.g, a.b + b.b) }
        val canvas = Rgb(sum.r * 0.25f * 0.26f, sum.g * 0.25f * 0.26f, sum.b * 0.25f * 0.26f)
        return mix(canvas, band, ink)
    }

    private fun carry(
        p: Pair<Float, Float>,
        step: Float,
        phase: Float,
    ): Pair<Float, Float> {
        val ax = p.first + phase
        val ay = p.second + (1.7f - phase * 0.6f)
        return (p.first + step * sin(ax) * cos(ay)) to (p.second + step * -cos(ax) * sin(ay))
    }

    private fun creamColor(
        colors: List<Rgb>,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        time: Float,
    ): Rgb {
        var px = ((x - 0.5f * w) / h) * 5.2f
        var py = ((y - 0.5f * h) / h) * 5.2f
        val f1 = turn(time * 0.110f)
        val f2 = 2f + turn(time * -0.131f)
        val nx = 0.866f * px + 0.5f * py + 0.35f * sin(py * 0.9f + f2)
        val ny = 0.866f * py - 0.5f * px + 0.35f * cos(px * 0.8f + f1)
        var p = nx to ny
        repeat(5) { p = carry(p, 0.72f, f1) }
        p = (0.60f * p.first - 1.176f * p.second) to (1.176f * p.first + 0.60f * p.second)
        repeat(2) { p = carry(p, 0.42f, f2) }
        var u = 0.5f + 0.5f * sin(p.first * 0.62f + turn(time * 0.09f))
        var v = 0.5f + 0.5f * sin(p.second * 0.62f - turn(time * 0.07f) + 1f)
        u = smoothstep(0.15f, 0.85f, u)
        v = smoothstep(0.15f, 0.85f, v)
        val c = mix(mix(colors[0], colors[1], u), mix(colors[3], colors[2], u), v)
        val deep = 0.5f + 0.5f * sin((p.first + p.second) * 0.62f + 0.6f)
        val dim = 0.22f + (1.10f - 0.22f) * smoothstep(0.05f, 0.80f, deep)
        return Rgb(c.r * dim, c.g * dim, c.b * dim)
    }

    private fun whirlColor(
        colors: List<Rgb>,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        time: Float,
    ): Rgb {
        var zx = (x - 0.5f * w) / h
        var zy = (y - 0.5f * h) / h
        val sx = 0.055f * sin(zy * 7f + turn(time * 0.21f))
        val sy = 0.055f * sin(zx * 8f - turn(time * 0.17f) + 2f)
        zx += sx
        zy += sy
        val ax = 0.13f * sin(turn(time * 0.083f))
        val ay = -0.25f + 0.10f * cos(turn(time * 0.061f))
        val bx = -0.15f * sin(turn(time * 0.071f) + 1.1f)
        val by = 0.27f + 0.09f * sin(turn(time * 0.053f))
        val ux = zx - ax
        val uy = zy - ay
        val vx = zx - bx
        val vy = zy - by
        val ru = ux * ux + uy * uy
        val rv = vx * vx + vy * vy
        val far = 0.5f * (log(ru + 0.0010f) - log(rv + 0.0010f))
        val round = atan2(uy, ux) - atan2(vy, vx)
        val flow = round + far * 1.95f + turn(time * 0.24f)
        val fold = round - far * 0.85f - turn(time * 0.15f) + 1.3f
        val k = modf(flow / 6.2831853f, 1f) * 4f
        val i = floor(k)
        val f = smoothstep(0.10f, 0.90f, k - i)
        val c =
            when {
                i < 0.5f -> mix(colors[0], colors[1], f)
                i < 1.5f -> mix(colors[1], colors[2], f)
                i < 2.5f -> mix(colors[2], colors[3], f)
                else -> mix(colors[3], colors[0], f)
            }
        val light = 0.5f + 0.5f * sin(fold + 0.6f * sin(flow))
        val dim = 0.20f + (1.10f - 0.20f) * smoothstep(0f, 0.85f, light)
        val lit = Rgb(c.r * dim, c.g * dim, c.b * dim)
        val eye = smoothstep(0f, 0.0026f, ru) * smoothstep(0f, 0.0026f, rv)
        val sum = colors.reduce { a, b -> Rgb(a.r + b.r, a.g + b.g, a.b + b.b) }
        val deep = Rgb(sum.r * 0.14f, sum.g * 0.14f, sum.b * 0.14f)
        return mix(deep, lit, eye)
    }

    @Test
    fun everyLookKeepsWhiteTextAtLeast4Point5To1WithAwkwardPalettes() {
        val looks: Map<LiveBackgroundLook, (List<Rgb>, Float, Float, Float, Float, Float) -> Rgb> =
            mapOf(
                LiveBackgroundLook.FLOW to ::flowColor,
                LiveBackgroundLook.CREAM to ::creamColor,
                LiveBackgroundLook.TWIN_WHIRL to ::whirlColor,
            )
        val width = 390f
        val height = 844f
        for ((look, colorAt) in looks) {
            for ((paletteName, colors) in palettes) {
                for (time in listOf(0f, 7.3f, 21.1f, 60.0f)) {
                    for (gy in 0 until 7) {
                        for (gx in 0 until 7) {
                            val x = width * (gx + 0.5f) / 7f
                            val y = height * (gy + 0.5f) / 7f
                            val raw = colorAt(colors, x, y, width, height, time)
                            val shown = readableBackgroundColor(raw.color())
                            val contrast = whiteTextContrast(shown)
                            assertTrue(
                                contrast >= 4.5,
                                "$look $paletteName t=$time at ($gx,$gy): contrast=$contrast raw=$raw shown=$shown",
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun theGradientFallbackIsReadableOnItsOwn() {
        val sampleColors =
            listOf(
                Color.White,
                Color.Black,
                Color.Yellow,
                Color.Magenta,
                Color.Cyan,
                Color.Green,
                Color.Red,
                Color(0xFF7FFF00),
                Color(0xFFFF00FF),
                Color(0xFF00FF7F),
            )
        for (color in sampleColors) {
            val shown = readableBackgroundColor(color)
            assertTrue(whiteTextContrast(shown) >= 4.5, "$color -> $shown: ${whiteTextContrast(shown)}")
        }
        // Blending two readable gradient stops keeps luminance below the ceiling (convex luminance in sRGB).
        for (a in sampleColors) {
            for (b in sampleColors) {
                val ca = readableBackgroundColor(a)
                val cb = readableBackgroundColor(b)
                for (step in 0..10) {
                    val f = step / 10f
                    val mid = Color(ca.red + (cb.red - ca.red) * f, ca.green + (cb.green - ca.green) * f, ca.blue + (cb.blue - ca.blue) * f)
                    assertTrue(whiteTextContrast(mid) >= 4.5, "blend $a->$b at $f: ${whiteTextContrast(mid)}")
                }
            }
        }
    }

    @Test
    fun everyBackgroundLookHasAShaderAndOnlyReadsItsColours() {
        for (look in LiveBackgroundLook.entries) {
            val source = look.shaderSource
            assertTrue(source.contains("uniform float2 uSize;"), "$look uSize")
            assertTrue(source.contains("uniform float uTime;"), "$look uTime")
            for (i in 0..3) {
                assertTrue(source.contains("layout(color) uniform half4 uColor$i;"), "$look uColor$i")
            }
            assertTrue(source.contains("readable("), "$look readable")
            assertTrue(source.contains("half4 main(float2 fragCoord)"), "$look main")
            assertFalse(source.contains("#version"), "$look #version")
            assertFalse(Regex("(?<![A-Za-z0-9_])vec[234]\\(").containsMatchIn(source), "$look vec types")
            assertFalse(source.contains("%"), "$look percent")
            assertFalse(source.contains("texture("), "$look texture")
            assertFalse(source.contains("uniform shader"), "$look shader input")
            assertFalse(Regex("dFd[xy]").containsMatchIn(source), "$look derivatives")
        }
        assertTrue(LiveBackgroundLook.FLOW.shaderSource.contains("MPL-2.0", ignoreCase = true))
    }

    @Test
    fun bloomShaderIsAValidAglslPort() {
        val source = ANDER_FX_BLOOM_SOURCE
        assertTrue(source.contains("uniform float2 uSize;"))
        assertTrue(source.contains("uniform float uProgress;"))
        assertTrue(source.contains("uniform float2 uOrigin;"))
        assertTrue(source.contains("layout(color) uniform half4 uColorA;"))
        assertTrue(source.contains("layout(color) uniform half4 uColorB;"))
        assertTrue(source.contains("half4 main(float2 fragCoord)"))
        assertFalse(source.contains("#version"))
        assertFalse(Regex("(?<![A-Za-z0-9_])vec[234]\\(").containsMatchIn(source))
        assertFalse(source.contains("%"))
        assertFalse(source.contains("texture("))
        assertFalse(source.contains("uniform shader"))
        // life = smoothstep(0, 0.12, p) * (1 - smoothstep(0.42, 1, p)) is zero at both ends.
        assertTrue(source.contains("smoothstep(0.0, 0.12, p)"))
        assertTrue(source.contains("smoothstep(0.42, 1.0, p)"))
    }
}
