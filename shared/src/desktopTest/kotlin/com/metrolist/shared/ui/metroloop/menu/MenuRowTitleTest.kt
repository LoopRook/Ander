/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T144: a menu row whose second line would be blank has none, so its title stands in the middle of the row.
 */

package com.metrolist.shared.ui.metroloop.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuActionGroup
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.LyricsMenu
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import com.metrolist.shared.ui.metroloop.player.LocalLyricsMenuEmbedded
import com.metrolist.shared.ui.theme.contrastRatio
import com.metrolist.shared.viewmodels.LyricsUiState
import com.russhwolf.settings.MapSettings
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

private const val WIDTH = 300
private const val HEIGHT = 500
private const val ROW = 56

class MenuRowTitleTest {
    @BeforeTest
    fun useEmptySettings() = Settings.replaceSharedForTest(Settings(MapSettings()))

    @AfterTest
    fun restoreSettings() = Settings.replaceSharedForTest(null)

    /** Mural's light menu with [content] standing on the bottom edge, one pixel per dp. */
    private fun menu(content: @Composable () -> Unit): PixelMap =
        ImageComposeScene(WIDTH, HEIGHT, Density(1f)) {
            MenuLookTheme(resolveHomeLook(HomeLookInput(style = HomeStyle.HOME_A))) {
                Box(Modifier.fillMaxSize().background(LocalMenuLook.current!!.background), Alignment.BottomStart) { content() }
            }
        }.use { scene ->
            repeat(5) { scene.render(it * 16_000_000L) }
            scene.render(100_000_000L).toComposeImageBitmap().toPixelMap()
        }

    /** The middle of the words in the row that is [fromBottom] rows above the last one, from the row's top. */
    private fun PixelMap.wordsMiddle(fromBottom: Int): Float {
        val top = HEIGHT - ROW * (fromBottom + 1)
        val ground = this[WIDTH - 1, top]
        val inked = (0 until ROW).filter { y -> (70 until WIDTH - 10).any { x -> contrastRatio(this[x, top + y], ground) > 2.0 } }
        assertTrue(inked.isNotEmpty(), "no words in row $fromBottom from the bottom")
        return (inked.first() + inked.last()) / 2f
    }

    private fun lyricsMenu(lyrics: List<LyricsEntry>): PixelMap =
        menu {
            CompositionLocalProvider(LocalLyricsMenuEmbedded provides true) {
                LyricsMenu(
                    song = SongItem("s", "Dune Telegraph", null, emptyList(), null),
                    lyricsUiState = LyricsUiState(lyrics = lyrics),
                    onDismiss = {},
                    onRefetch = { _, _ -> },
                    onLoadProviders = { _, _ -> },
                    onSelectProvider = {},
                    onShowLyricsOffset = {},
                    onLyricsChanged = {},
                    onTranslate = { _, _ -> },
                    onOpenLyricsSettings = {},
                    onCopied = {},
                )
            }
        }

    @Test
    fun copyStandsInTheMiddleOfItsRowWithoutLyrics() {
        for (lyrics in listOf(emptyList(), listOf(LyricsEntry(0L, "")))) {
            // "Lyrics settings" is the last row and has no second line; "Copy" is the one above it.
            val drawn = lyricsMenu(lyrics)
            val copy = drawn.wordsMiddle(1)
            val settings = drawn.wordsMiddle(0)
            assertTrue(abs(copy - settings) <= 2f, "Copy at $copy, Lyrics settings at $settings, with $lyrics")
        }
    }

    @Test
    fun anActionWithABlankSecondLineStandsInTheMiddleToo() {
        fun middle(description: String?) =
            menu {
                PlayerMenuActionGroup(listOf(PlayerMenuAction(MetrolistIcons.Outlined.Album, "View album", description) {}))
            }.wordsMiddle(0)
        assertTrue(abs(middle("") - middle(null)) < 0.5f)
    }
}
