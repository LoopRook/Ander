/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T156: Tidy doubles shows both kinds of double, and nothing is unliked before the confirm button is pressed.
 */

package com.metrolist.shared.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.state.VideoLinks
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.LocalHomeLook
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import com.metrolist.shared.ui.metroloop.home.toColorScheme
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalComposeUiApi::class, ExperimentalCoroutinesApi::class, InternalComposeUiApi::class)
class LikedDoublesPageTest {
    private fun song(
        id: String,
        title: String,
        type: String,
        vararg artists: String = arrayOf("Night Ferry"),
    ) = SongItem(id, title, null, artists.map { ArtistTiny(null, it) }, null, duration = 201, musicVideoType = "MUSIC_VIDEO_TYPE_$type")

    private val liked =
        listOf(
            song("s", "Harbour Lights Out", "ATV"),
            song("v", "Night Ferry - Harbour Lights Out (Official Video)", "OMV"),
            song("a", "Tide", "ATV"),
            song("b", "Tide", "ATV", "Night Ferry", "The Long Named Orchestra of the North"),
            song("c", "Tide", "ATV"),
        )

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher()) // the covers' placeholder needs one; without it the page stops drawing
        Settings.replaceSharedForTest(Settings(MapSettings()))
        SongLikeState.refreshFromSettings()
        SongLikeState.activateCurrentAccount()
        SongLikeState.replaceLikesLocally(liked)
        // Everything is asked already, so the page has no question for YouTube: nothing here goes online.
        Settings.shared.metroLoopVideoLinksJson =
            Json.encodeToString(VideoLinks(mapOf("v" to "s"), liked.map(SongItem::id).toSet()))
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        Settings.replaceSharedForTest(null)
        SongLikeState.refreshFromSettings()
    }

    private class Page(
        look: HomeLookInput?,
        size: Pair<Int, Int> = 392 to 2_200,
        fontScale: Float = 1f,
    ) : AutoCloseable {
        private var frame = 0L
        private val host =
            SharedSettingsHost(SettingsPlatform.ANDROID, onClose = {}, availablePages = setOf(SettingsPageId.LIKED_DOUBLES))
        val scene =
            ImageComposeScene(size.first, size.second, Density(1f, fontScale)) {
                val home = look?.let { resolveHomeLook(it) }
                val base = lightColorScheme()
                MaterialTheme(home?.toColorScheme(base) ?: base) {
                    CompositionLocalProvider(LocalHomeLook provides home) {
                        ProvideSettingsLook {
                            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                                val builder = SettingsUiRegistryBuilder()
                                builder.registerLikedDoubles(host)
                                SettingsPageScreen(builder.build().pages.single(), onNavigateBack = {})
                            }
                        }
                    }
                }
            }

        private fun SemanticsNode.all(): List<SemanticsNode> = listOf(this) + children.flatMap { it.all() }

        /** Unmerged: while a dialog fades in, the merged tree leaves out what is in it. */
        fun nodes(): List<SemanticsNode> = scene.semanticsOwners.map { it.unmergedRootSemanticsNode }.flatMap { it.all() }

        /** What [node] and everything in it says. */
        fun words(node: SemanticsNode): String =
            node
                .all()
                .map { it.config }
                .flatMap { config ->
                    config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                        config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
                }.joinToString(" ")

        fun buttons(label: String): List<SemanticsNode> =
            nodes().filter { it.config.getOrNull(SemanticsActions.OnClick) != null && words(it).startsWith(label) }

        fun until(ready: () -> Boolean) {
            val end = System.nanoTime() + 20_000_000_000L
            do {
                scene.render(++frame * 16_000_000L)
                Thread.sleep(5)
            } while (!ready() && System.nanoTime() < end)
            assertTrue(ready(), "the page did not get there: ${nodes().map(::words).filter(String::isNotBlank)}")
        }

        fun press(node: SemanticsNode) {
            val _ =
                node.config[SemanticsActions.OnClick]
                    .action!!
                    .invoke()
        }

        override fun close() = scene.close()
    }

    @Test
    fun onlyTheConfirmButtonUnlikesAndOnlyThePickedCopy() =
        Page(HomeLookInput(style = HomeStyle.HOME_A)).use { page ->
            page.until { page.buttons("Unlike").size == liked.size }
            assertEquals(1, page.buttons("Unlike Music video").size)
            page.press(page.buttons("Unlike Music video").single())
            page.until { page.buttons("Cancel").isNotEmpty() }
            assertEquals(liked.map(SongItem::id).toSet(), SongLikeState.likedSongIds.value, "asking changes nothing")
            page.press(page.buttons("Cancel").single())
            page.until { page.buttons("Cancel").isEmpty() }
            assertEquals(liked.map(SongItem::id).toSet(), SongLikeState.likedSongIds.value, "nor does Cancel")
            assertTrue(Settings.shared.pendingSongVotesJson.let { it.isBlank() || it == "{}" })

            page.press(page.buttons("Unlike Music video").single())
            page.until { page.buttons("Cancel").isNotEmpty() }
            page.press(page.nodes().last { it.config.getOrNull(SemanticsActions.OnClick) != null && page.words(it) == "Unlike" })
            page.until { page.buttons("Cancel").isEmpty() && page.buttons("Unlike").size == 3 }
            assertEquals(setOf("s", "a", "b", "c"), SongLikeState.likedSongIds.value)
            assertEquals("""{"v":"INDIFFERENT"}""", Settings.shared.pendingSongVotesJson)
        }

    @Test
    fun everyButtonIsBigEnoughAndTheCopiesStandSideBySideInEveryStyle() {
        val looks =
            listOf(null) +
                listOf(HomeStyle.HOME_A, HomeStyle.HOME_B).flatMap { style ->
                    listOf(HomeThemeChoice.LIGHT, HomeThemeChoice.DARK).map { HomeLookInput(style, themeA = it, themeB = it) }
                }
        for (look in looks) {
            for (fontScale in listOf(1f, 1.5f)) {
                Page(look, fontScale = fontScale).use { page ->
                    val name = "${look?.style} ${look?.themeA} $fontScale"
                    page.until { page.buttons("Unlike").size == liked.size }
                    val buttons = page.buttons("Unlike").map { it.boundsInRoot }
                    assertTrue(buttons.all { it.height >= 48f }, "$name: $buttons")
                    val (left, right) = buttons.take(2)
                    assertEquals(left.top, right.top, "$name: the buttons of a pair stand on one line")
                    assertTrue(left.right < right.left, "$name: $left $right")
                }
            }
        }
    }
}
