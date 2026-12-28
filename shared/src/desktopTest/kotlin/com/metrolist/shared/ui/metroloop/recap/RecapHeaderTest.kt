// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.playback.PlaybackUiState
import com.metrolist.shared.ui.wrapped.WrappedAudioLibrary
import com.metrolist.shared.ui.wrapped.WrappedAudioPlayer
import com.metrolist.shared.ui.wrapped.WrappedSoundtrack
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** T148: the words on the header's buttons are never cut, however large the text. */
@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class RecapHeaderTest {
    @BeforeTest
    fun setUp() = Settings.replaceSharedForTest(Settings(MapSettings()))

    @AfterTest
    fun tearDown() = Settings.replaceSharedForTest(null)

    private object Files : WrappedAudioLibrary {
        override suspend fun prepare(song: SongItem) = song.id

        override fun activate() = Unit

        override fun close() = Unit
    }

    /** Makes no sound. */
    private object Silent : WrappedAudioPlayer {
        override suspend fun prepare(path: String) = Unit

        override fun play() = Unit

        override fun pause() = Unit

        override fun setVolume(volume: Float) = Unit

        override fun close() = Unit
    }

    private val state = MutableStateFlow(PlaybackUiState())
    private val controller =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(PlaybackController::class.java)) { proxy, method, args ->
            when (method.name) {
                "getState", "getPresentationState" -> state
                "getPlaybackVolume" -> MutableStateFlow(1f)
                "getPlaybackCommandGeneration", "getPlaybackReplacementGeneration", "currentPositionMs" -> 0L
                "hashCode" -> 1
                "equals" -> proxy === args[0]
                else -> if (method.isDefault) InvocationHandler.invokeDefault(proxy, method, *(args ?: emptyArray())) else null
            }
        } as PlaybackController

    /** The words on the last page's header, each with whether it is whole. */
    private fun words(
        style: HomeStyle,
        width: Int,
        font: Float,
        paused: Boolean,
    ): Map<String, Boolean> {
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val songs = listOf(SongItem("s1", "Glass Weather", null, emptyList(), null))
        val soundtrack = WrappedSoundtrack(controller, { songs }, scope, { Files }, { _, _, _, _ -> Silent })
        soundtrack.setAllowed(true)
        val music = RecapMusic(soundtrack, controller, RecapBlend(20, null)) { false }
        music.tap()
        if (paused) music.tap()
        assertEquals(!paused, music.playing)
        val look = resolveHomeLook(HomeLookInput(style = style))
        val scene =
            ImageComposeScene(width, 200, Density(1f, font)) {
                MaterialTheme {
                    BoxWithConstraints {
                        RecapHeader(
                            15,
                            14,
                            { 1f },
                            look,
                            style == HomeStyle.HOME_B,
                            rememberRecapSizes(maxWidth, style),
                            music,
                            false,
                            {},
                            null,
                            watchAgain = {},
                        )
                    }
                }
            }
        try {
            repeat(3) { scene.render(it * 16_000_000L).close() }

            fun SemanticsNode.all(): List<SemanticsNode> = listOf(this) + children.flatMap { it.all() }
            return scene.semanticsOwners
                .flatMap { it.unmergedRootSemanticsNode.all() }
                .mapNotNull { node ->
                    val text =
                        node.config
                            .getOrNull(SemanticsProperties.Text)
                            ?.firstOrNull()
                            ?.text ?: return@mapNotNull null
                    val layout = mutableListOf<TextLayoutResult>()
                    node.config
                        .getOrNull(SemanticsActions.GetTextLayoutResult)
                        ?.action
                        ?.invoke(layout)
                    text to (layout.single().run { multiParagraph.intrinsics.maxIntrinsicWidth <= size.width + 1 })
                }.toMap()
        } finally {
            scene.close()
            scope.cancel()
        }
    }

    @Test
    fun theLargestTextOnANarrowPhoneSaysPauseAndPlay() {
        assertEquals(mapOf("Pause" to true, "Watch again" to true), words(HomeStyle.HOME_A, 360, 1.3f, paused = false))
        assertEquals(mapOf("Play" to true, "Watch again" to true), words(HomeStyle.HOME_A, 360, 1.3f, paused = true))
        assertEquals(mapOf("Pause music" to true, "Watch again" to true), words(HomeStyle.HOME_B, 360, 1.3f, paused = false))
    }

    @Test
    fun theUsualTextSaysItInFull() {
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            for (width in listOf(360, 392)) {
                assertEquals(setOf("Pause music", "Watch again"), words(style, width, 1f, paused = false).keys)
                assertEquals(setOf("Play music", "Watch again"), words(style, width, 1f, paused = true).keys)
                assertFalse(false in words(style, width, 1f, paused = false).values)
            }
        }
    }
}
