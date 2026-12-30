/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0.
 */

package com.metrolist.shared.ui.metroloop.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import com.metrolist.shared.ui.player.PlayerArtworkCrossfade
import com.metrolist.shared.ui.theme.contrastRatio
import com.russhwolf.settings.MapSettings
import org.jetbrains.skia.Bitmap
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** T166: the frame shows the whole cover in its own shape, measured in pixels. */
class StyleCoverTest {
    private val files = mutableListOf<File>()

    @BeforeTest
    fun setUp() = Settings.replaceSharedForTest(Settings(MapSettings()))

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
        files.forEach { it.delete() }
    }

    /** A blue picture with a green edge of a sixteenth on every side, inside black bars of [bar] pixels above and below. */
    private fun picture(
        width: Int,
        height: Int,
        bar: Int = 0,
    ): String {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        val edge = width / 16
        for (y in bar until height - bar) {
            for (x in 0 until width) {
                val inside = x in edge until width - edge && y in bar + edge until height - bar - edge
                image.setRGB(x, y, if (inside) 0x2040E0 else 0x20C040)
            }
        }
        val file = File.createTempFile("t166", ".png").also(files::add)
        ImageIO.write(image, "png", file)
        return file.toURI().toString().replace("file:/", "file:///")
    }

    private fun cover(
        style: HomeStyle,
        kind: StyleCoverKind,
    ) = StyleCover(kind, resolveHomeLook(HomeLookInput(style = style)), null, pageColors = true, motionEnabled = false, StyleCoverState())

    private fun shoot(
        cover: StyleCover,
        width: Int = 363,
        height: Int = 420,
        content: @Composable () -> Unit,
    ): Bitmap {
        val owner =
            object : LifecycleOwner {
                override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
            }
        return ImageComposeScene(width, height, Density(1f)) {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                Box(Modifier.fillMaxSize().background(Color.Red), contentAlignment = Alignment.Center) { content() }
            }
        }.use { scene ->
            var last: Bitmap? = null
            // The picture is read off the main thread, so give it real time.
            repeat(90) { frame ->
                last = Bitmap.makeFromImage(scene.render(frame * 16_000_000L))
                Thread.sleep(10)
            }
            assertTrue(cover.state.frame.width > 0f)
            checkNotNull(last)
        }
    }

    @Composable
    private fun Framed(
        cover: StyleCover,
        url: String?,
    ) {
        Box(cover.framePosition().then(cover.frame(url, squarePicture = false))) {
            cover.MetrolistPanes(url, PlayerArtworkCrossfade())
        }
    }

    private fun Bitmap.isGreen(
        x: Int,
        y: Int,
    ): Boolean {
        val color = getColor(x, y)
        return abs((color shr 16 and 0xFF) - 0x20) < 30 && abs((color shr 8 and 0xFF) - 0xC0) < 30
    }

    private fun Bitmap.assertWholeEdge(
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        val x = (left + right) / 2
        val y = (top + bottom) / 2
        assertTrue(isGreen(left + 5, y), "left edge")
        assertTrue(isGreen(right - 6, y), "right edge")
        assertTrue(isGreen(x, top + 5), "top edge")
        assertTrue(isGreen(x, bottom - 6), "bottom edge")
    }

    @Test
    fun aSquareCoverIsWhole() {
        val cover = cover(HomeStyle.HOME_A, StyleCoverKind.BLUR)
        val url = picture(480, 480)
        val shot = shoot(cover) { Framed(cover, url) }
        assertEquals(363f to 363f, cover.state.frame.run { width to height })
        shot.assertWholeEdge(0, 28, 363, 391)
    }

    @Test
    fun aWideVideoPictureKeepsItsShapeAndIsWhole() {
        for ((style, kind, width) in listOf(
            Triple(HomeStyle.HOME_A, StyleCoverKind.BLUR, 363f),
            Triple(HomeStyle.HOME_B, StyleCoverKind.PAPER, 359f),
        )) {
            val cover = cover(style, kind)
            val url = picture(640, 360)
            val shot = shoot(cover) { Framed(cover, url) }
            assertEquals(width, cover.state.frame.width)
            assertEquals(width * 9f / 16f, cover.state.frame.height, 1f)
            val left = if (kind == StyleCoverKind.PAPER) 2 - 14 else 0
            val top = ((420 - cover.state.frame.height) / 2).toInt()
            if (kind == StyleCoverKind.BLUR) {
                shot.assertWholeEdge(
                    left,
                    top,
                    left + width.toInt(),
                    top +
                        cover.state.frame.height
                            .toInt(),
                )
            }
        }
    }

    @Test
    fun theBlackBarsOfAVideoPictureAreCutAway() {
        val cover = cover(HomeStyle.HOME_A, StyleCoverKind.BLUR)
        val url = picture(480, 360, bar = 45)
        val shot = shoot(cover) { Framed(cover, url) }
        // Sampled at 128 by 96 the bars are 12 rows, and one more row goes with each: 70 rows of picture stay.
        assertEquals(363f * 70f / 128f, cover.state.frame.height, 1f)
        val top = ((420 - cover.state.frame.height) / 2).toInt()
        shot.assertWholeEdge(
            0,
            top,
            363,
            top +
                cover.state.frame.height
                    .toInt(),
        )
    }

    @Test
    fun aLowRoomShrinksTheCoverAndNothingIsCut() {
        val cover = cover(HomeStyle.HOME_A, StyleCoverKind.BLUR)
        val url = picture(480, 480)
        val shot = shoot(cover, height = 160) { Framed(cover, url) }
        assertEquals(160f to 160f, cover.state.frame.run { width to height })
        shot.assertWholeEdge(102, 0, 262, 160)
    }

    @Test
    fun buttonsReadOnTheCardOfAnyCover() {
        val look = resolveHomeLook(HomeLookInput(style = HomeStyle.HOME_A))
        val steps = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        for (r in steps) {
            for (g in steps) {
                for (b in steps) {
                    val card = muralCardColor(Color(r, g, b), look.background)
                    val scheme = plateScheme(look.onCard(card), lightColorScheme())
                    // On dark the button is drawn at half strength.
                    val button = scheme.secondaryContainer.copy(alpha = 0.5f).compositeOver(card)
                    assertEquals(Color.White, scheme.onSecondaryContainer)
                    assertTrue(contrastRatio(scheme.onSecondaryContainer, button) >= 3.5, "the dots on the card of $r $g $b")
                }
            }
        }
    }

    @Test
    fun aSongWithoutACoverGetsAQuietSquare() {
        val cover = cover(HomeStyle.HOME_A, StyleCoverKind.BLUR)
        val shot = shoot(cover) { Framed(cover, null) }
        assertEquals(363f to 363f, cover.state.frame.run { width to height })
        assertTrue(
            shot.getColor(60, 210) !=
                Color.Red.value
                    .shr(32)
                    .toInt(),
            "the frame is filled",
        )
    }
}
