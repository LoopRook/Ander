/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T106: the real settings, registered as on a phone and sorted onto our pages. No row may be lost, doubled or out of reach.
 */

package com.metrolist.shared.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.use
import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.settings.MetroLoopPresets
import com.metrolist.shared.settings.MiniPlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.applyMetroLoopStyle
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MetroLoopSettingsPagesTest {
    private var previousSettings: Settings? = null

    private val noFetcher =
        Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(LyricsFetcher::class.java),
        ) { _, _, _ -> error("not used here") } as LyricsFetcher

    @BeforeTest
    fun freshSettings() {
        previousSettings = Settings.sharedOverrideForTest()
        Settings.replaceSharedForTest(Settings(MapSettings()))
        // the lyrics pages ask the running app for these two; nothing here goes online
        startKoin {
            modules(
                module {
                    single { LyricsTranslationClient(HttpClient(MockEngine { error("no network in this test") })) }
                    single { LyricsRepository(noFetcher, get()) }
                },
            )
        }
    }

    @AfterTest
    fun restoreSettings() {
        stopKoin()
        Settings.replaceSharedForTest(previousSettings)
    }

    private fun host(platform: SettingsPlatform = SettingsPlatform.ANDROID) =
        SharedSettingsHost(
            platform = platform,
            onClose = {},
            availablePages =
                SettingsPageId.entries
                    .filterNot { it.name.startsWith("ANDER_") || it == SettingsPageId.CAR_LIGHTS }
                    .toSet(),
            fontPrimaryActions = listOf(SettingsHostAction("importFont", "Import font") {}),
            hostChoices =
                mapOf(
                    SettingsHostChoice.APP_ICON to listOf(SettingsChoice("a", "A")),
                    SettingsHostChoice.APP_LANGUAGE to listOf(SettingsChoice("system", "System")),
                    SettingsHostChoice.CONTENT_LANGUAGE to listOf(SettingsChoice("system", "System")),
                    SettingsHostChoice.CONTENT_COUNTRY to listOf(SettingsChoice("system", "System")),
                    SettingsHostChoice.LYRICS_TARGET_LANGUAGE to listOf(SettingsChoice("device", "Device")),
                ),
            homeSections = listOf("one", "two").map { SettingsHomeSection(it, it, "Section $it", "", true) },
        )

    private fun <T : Any> composed(
        ready: (T) -> Boolean,
        size: Int = 400,
        height: Int = size,
        content: @Composable () -> T,
    ): T {
        var value: T? = null
        ImageComposeScene(width = size, height = height) { value = content() }.use { scene ->
            val end = System.nanoTime() + 20_000_000_000L
            while (value?.let(ready) != true && System.nanoTime() < end) {
                scene.render(System.nanoTime())
                Thread.sleep(5)
            }
        }
        return assertNotNull(value).also { assertTrue(ready(it), "the words did not load") }
    }

    private fun SettingsUiRegistry.worded() = pages.all { it.title.isNotBlank() } && rootGroups.all { it.title.isNotBlank() }

    private fun sorted(
        platform: SettingsPlatform = SettingsPlatform.ANDROID,
        size: Int = 400,
        height: Int = size,
        host: SharedSettingsHost = host(platform),
    ): SettingsUiRegistry = composed(ready = { it.worded() }, size = size, height = height) { rememberMetrolistSettingsRegistry(host, 0) }

    /** T123: a phone held sideways, where Metrolist's screens are drawn whatever the home style. */
    private fun sideways(host: SharedSettingsHost = host()) = sorted(size = 700, height = 400, host = host)

    /** T123: every row that may leave Settings while Mural or Slate is on an upright phone, because it does nothing there. */
    private fun classicOnly(row: String) =
        row in
            setOf(
                "slimNavigation",
                "floatingNavigation",
                "forceBottomNavBar",
                "miniPlayerType",
                "miniPlayerBackground",
                "playerThumbnailStyle",
                "playerType",
                "playerActionsAtBottom",
                "immersivePlayer",
                "roundedPlayButton",
                "playerBackground",
                "sliderStyle",
                "sliderThickness",
            ) ||
            row.startsWith("homeSection:") ||
            row.startsWith("expressiveMiniPlayer") ||
            row.startsWith("showExpressiveMiniPlayer")

    /** What Metrolist and we register, before any sorting. */
    private fun registered(): SettingsUiRegistry =
        composed(ready = { it.worded() }) {
            val builder = SettingsUiRegistryBuilder()
            builder.registerAppearanceSettings(host())
            builder.registerPlaybackSettings(host())
            builder.registerContentSettings(host())
            builder.registerLyricsSettings(host())
            builder.registerPrivacySettings(host())
            builder.build()
        }

    private fun SettingsUiRegistry.rows() =
        pages.flatMap { page -> page.groups.flatMap { it.items } }.map { it.id }.filterNot { it.startsWith("subpage:") }

    private fun SettingsUiRegistry.pageOf(row: String) =
        pages
            .single { page ->
                page.groups.any { group ->
                    group.items.any {
                        it.id == row
                    }
                }
            }.id

    private fun SettingsUiRegistry.rowsOn(page: SettingsPageId) = assertNotNull(this[page]).groups.flatMap { it.items }.map { it.id }

    private fun everyHome(check: (String) -> Unit) {
        for (style in HomeStyle.entries) {
            for (theme in listOf(HomeThemeChoice.LIGHT, HomeThemeChoice.CUSTOM)) {
                Settings.shared.metroLoopHomeStyle = style
                Settings.shared.metroLoopHomeThemeA = theme
                Settings.shared.metroLoopHomeThemeB = theme
                check("$style $theme")
            }
        }
    }

    /** T123: upright with Mural or Slate, only rows that do nothing there may go; sideways and with the Classic look none. */
    @Test
    fun noRowIsLostOrDoubled() =
        everyHome { name ->
            val before = registered().rows()
            assertTrue(before.size > 100, "$name: only ${before.size} rows registered")
            assertEquals(before.sorted(), sideways().rows().sorted(), "$name sideways")
            val upright = sorted().rows()
            val kept =
                if (Settings.shared.metroLoopHomeStyle == HomeStyle.METROLIST) {
                    before
                } else {
                    before.filterNot { classicOnly(it) && it !in upright }
                }
            assertEquals(kept.sorted(), upright.sorted(), name)
        }

    /** T123: what Mural's and Slate's screens leave without effect is hidden upright, and only that. */
    @Test
    fun whatOurHomeLeavesWithoutEffectIsHiddenUpright() {
        val bar = listOf("slimNavigation", "floatingNavigation", "forceBottomNavBar", "miniPlayerType", "miniPlayerBackground")
        // the five rows the Ander player stands in for, and its own background and progress bar
        val anderPlayer =
            listOf("playerThumbnailStyle", "playerType", "playerActionsAtBottom", "immersivePlayer", "roundedPlayButton") +
                listOf("playerBackground", "sliderStyle", "sliderThickness")
        Settings.shared.miniPlayerType = MiniPlayerType.EXPRESSIVE
        Settings.shared.applyMetroLoopStyle(MetroLoopPresets.MetroLoop)
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            Settings.shared.metroLoopHomeStyle = style
            val upright = sorted()
            val rows = upright.rows()
            assertTrue((bar + anderPlayer + "homeSection:one").none { it in rows }, "$style: ${rows.filter(::classicOnly)}")
            assertTrue(rows.none { it.startsWith("showExpressiveMiniPlayer") }, "$style")
            assertNull(upright[SettingsPageId.ANDER_HOME_SECTIONS], "$style")
            assertTrue(
                assertNotNull(upright[SettingsPageId.ANDER_HOME]).groups.flatMap { it.items }.none {
                    it.destination == SettingsPageId.ANDER_HOME_SECTIONS
                },
                "$style",
            )
            assertEquals(listOf("layout"), assertNotNull(upright[SettingsPageId.PLAYER_STYLE]).groups.map { it.id }, "$style")
            // they still work sideways, where Metrolist's screens are drawn
            // (miniPlayerBackground is only registered for some mini player types)
            val sideways = sideways().rows()
            val registered = registered().rows()
            assertEquals(
                emptyList(),
                (bar + anderPlayer + "homeSection:one").filter { it in registered && it !in sideways },
                "$style sideways",
            )
        }
        // with Metrolist's own player the player rows work, so they stay even beside Mural
        Settings.shared.metroLoopHomeStyle = HomeStyle.HOME_A
        Settings.shared.applyMetroLoopStyle(MetroLoopPresets.Metrolist)
        assertTrue(anderPlayer.all { it in sorted().rows() })
        // and with the Classic look nothing goes
        Settings.shared.metroLoopHomeStyle = HomeStyle.METROLIST
        Settings.shared.applyMetroLoopStyle(MetroLoopPresets.MetroLoop)
        val classic = sorted().rows()
        val registered = registered().rows()
        assertEquals(emptyList(), (bar + anderPlayer + "homeSection:one").filter { it in registered && it !in classic })
    }

    @Test
    fun everyPageCanBeOpenedFromTheFront() =
        everyHome { name ->
            val registry = sorted()
            val reached = mutableSetOf<SettingsPageId>()
            val next = ArrayDeque(registry.rootGroups.flatMap { it.pages })
            while (next.isNotEmpty()) {
                val page = next.removeFirst()
                if (reached.add(page)) {
                    next +=
                        registry[page]
                            ?.groups
                            .orEmpty()
                            .flatMap { it.items }
                            .mapNotNull { it.destination }
                }
            }
            // opened from Updates and Devtools, whose own screens hold the link
            val inside = setOf(SettingsPageId.UPDATE_DETAILS, SettingsPageId.PLAYBACK_BENCHMARK)
            assertEquals(emptySet(), registry.pages.map { it.id }.toSet() - reached - inside, name)
            val known = registry.pages.map { it.id }.toSet()
            for (page in registry.pages.filterNot { it.custom }) {
                val links = page.groups.flatMap { it.items }.mapNotNull { it.destination }
                assertTrue((links - known - host().availablePages).isEmpty(), "$name: ${page.id} links to a page that is not there")
            }
        }

    @Test
    fun theFrontIsSortedAndTheThemePageSitsLow() {
        Settings.shared.metroLoopHomeStyle = HomeStyle.HOME_A
        val front = sorted().rootGroups
        assertEquals(listOf("Look", "Listening", "Your data", "App"), front.map { it.title })
        assertEquals(
            listOf(SettingsPageId.ANDER_HOME, SettingsPageId.ANDER_PLAYER, SettingsPageId.LYRICS, SettingsPageId.ANDER_TEXT),
            front[0].pages,
        )
        assertEquals(listOf(SettingsPageId.PLAYER, SettingsPageId.CONTENT), front[1].pages)
        assertEquals(listOf(SettingsPageId.PRIVACY, SettingsPageId.STORAGE, SettingsPageId.BACKUP_RESTORE), front[2].pages)
        assertEquals(
            listOf(
                SettingsPageId.UPDATES,
                SettingsPageId.ANDROID_AUTO,
                SettingsPageId.SUPPORTED_LINKS,
                SettingsPageId.APPEARANCE,
                SettingsPageId.ABOUT,
                SettingsPageId.DEVTOOLS,
            ),
            front[3].pages,
        )
    }

    @Test
    fun theThemeNoteShowsWithOurHomesAndThePageLeadsWithMetrolistsHome() {
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            Settings.shared.metroLoopHomeStyle = style
            assertNotNull(assertNotNull(sorted()[SettingsPageId.APPEARANCE]).groups.first().description, "$style")
        }
        Settings.shared.metroLoopHomeStyle = HomeStyle.METROLIST
        val registry = sorted()
        assertNull(assertNotNull(registry[SettingsPageId.APPEARANCE]).groups.single().description)
        assertEquals(
            SettingsPageId.APPEARANCE,
            registry.rootGroups
                .first()
                .pages
                .first(),
        )
        assertEquals(1, registry.rootGroups.flatMap { it.pages }.count { it == SettingsPageId.APPEARANCE })
    }

    /**
     * Our own bar replaces what these change, so they sit with Metrolist's look (sideways; upright they are hidden, T123); with
     * its Home they are back in their places.
     */
    @Test
    fun rowsOurBarReplacesSitWithMetrolistsLook() {
        val bar = listOf("slimNavigation", "floatingNavigation", "forceBottomNavBar", "miniPlayerType", "miniPlayerBackground")
        Settings.shared.miniPlayerType = MiniPlayerType.MODERN
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            Settings.shared.metroLoopHomeStyle = style
            val registry = sideways()
            assertEquals(
                bar,
                assertNotNull(registry[SettingsPageId.APPEARANCE])
                    .groups
                    .last()
                    .items
                    .map { it.id },
                "$style",
            )
            assertEquals(SettingsPageId.MINI_PLAYER_STYLE, registry.pageOf("playVideosInMiniPlayer"))
            assertEquals(SettingsPageId.ANDER_HOME_TABS, registry.pageOf("voiceSearch"))
        }
        Settings.shared.metroLoopHomeStyle = HomeStyle.METROLIST
        val registry = sorted()
        assertEquals(
            List(3) { SettingsPageId.ANDER_HOME_TABS } + List(2) { SettingsPageId.MINI_PLAYER_STYLE },
            bar.map { registry.pageOf(it) },
        )
    }

    /** A new install starts on the Expressive type, whose buttons our bar never reads. */
    @Test
    fun theMiniPlayerPageHoldsTheButtonsOurBarReads() {
        val ours = listOf("showMiniPlayerPlaylistButton", "showMiniPlayerLikeButton", "showMiniPlayerSubscribeButton")
        for (type in MiniPlayerType.entries) {
            Settings.shared.miniPlayerType = type
            Settings.shared.metroLoopHomeStyle = HomeStyle.HOME_A
            assertEquals(listOf("playVideosInMiniPlayer") + ours, sorted().rowsOn(SettingsPageId.MINI_PLAYER_STYLE), "$type")
        }
        Settings.shared.miniPlayerType = MiniPlayerType.EXPRESSIVE
        assertEquals(SettingsPageId.APPEARANCE, sideways().pageOf("showExpressiveMiniPlayerNextButton"))
        Settings.shared.metroLoopHomeStyle = HomeStyle.METROLIST
        val registry = sorted()
        assertEquals(SettingsPageId.MINI_PLAYER_STYLE, registry.pageOf("showExpressiveMiniPlayerNextButton"))
        assertTrue(ours.none { it in registry.rows() })
    }

    @Test
    fun lastFmShowsOnlyWithItsKey() {
        val sound = assertNotNull(sorted()[SettingsPageId.PLAYER])
        val both = listOf(SettingsPageId.LAST_FM, SettingsPageId.DISCORD)
        val registry = SettingsUiRegistry(both.map { sound.copy(id = it) }, listOf(SettingsRootGroupRegistration("Integrations", both)))
        assertEquals(registry, registry.withoutLastFmUnlessKeyed("key", "secret"))
        for ((key, secret) in listOf("" to "", "key" to "", "" to "secret")) {
            val without = registry.withoutLastFmUnlessKeyed(key, secret)
            assertEquals(listOf(SettingsPageId.DISCORD), without.pages.map { it.id })
            assertEquals(listOf(SettingsPageId.DISCORD), without.rootGroups.single().pages)
        }
    }

    @Test
    fun onATabletTheThemeLeadsWhateverTheHomeStyle() {
        Settings.shared.metroLoopHomeStyle = HomeStyle.HOME_A
        val registry = sorted(size = 900)
        assertEquals(
            SettingsPageId.APPEARANCE,
            registry.rootGroups
                .first()
                .pages
                .first(),
        )
        assertNull(assertNotNull(registry[SettingsPageId.APPEARANCE]).groups.single().description)
    }

    @Test
    fun aPageThatGoesLeavesTheStack() {
        val open = listOf("ANDER_HOME", "ANDER_HOME_SECTIONS")
        assertEquals(open, sideways().withoutMissingPages(open))
        val emptied = sideways(host = host().copy(homeSections = emptyList()))
        assertNull(emptied[SettingsPageId.ANDER_HOME_SECTIONS])
        assertEquals(listOf("ANDER_HOME"), emptied.withoutMissingPages(open))
    }

    @Test
    fun aBuildWithoutUpdatesAndDevtoolsDoesNotListThem() {
        val missing = setOf(SettingsPageId.UPDATES, SettingsPageId.DEVTOOLS)
        val registry = sorted(host = host().let { it.copy(availablePages = it.availablePages - missing) })
        assertTrue(registry.rootGroups.flatMap { it.pages }.none { it in missing })
    }

    @Test
    fun theRowsSitWhereTheApprovedPageShowedThem() {
        Settings.shared.metroLoopHomeStyle = HomeStyle.HOME_A
        val registry = sideways() // T123: every row shows sideways
        assertEquals(
            listOf(
                "metroloopPlayerStyle",
                "metroloopPlayerLayout",
                "metroloopImmersiveArtwork",
                "metroloopLiveBackground",
                "metroloopLiveBackgroundLook",
                "metroloopMovingBackground",
                "metroloopSongTransition",
                "metroloopPlayerMorph",
                "metroloopPressSquish",
                "metroloopTextBlurIn",
                "metroloopProgressBar",
                "miniPlayerStyle",
                "playerArtwork",
                "playerStyle",
                "subpage:ANDER_SWIPES",
            ),
            registry.rowsOn(SettingsPageId.ANDER_PLAYER),
        )
        val places =
            mapOf(
                "metroloopClipLength" to SettingsPageId.ANDER_HOME,
                "metroloopHomeBarShape" to SettingsPageId.ANDER_HOME,
                "metroloopHomeShowsLookA" to SettingsPageId.ANDER_HOME_SHOWS,
                "homeSection:one" to SettingsPageId.ANDER_HOME_SECTIONS,
                "defaultOpenTab" to SettingsPageId.ANDER_HOME_TABS,
                "playVideosInMiniPlayer" to SettingsPageId.MINI_PLAYER_STYLE,
                "swipeSensitivity" to SettingsPageId.ANDER_SWIPES,
                "haptics" to SettingsPageId.ANDER_SWIPES,
                "fonts" to SettingsPageId.ANDER_TEXT,
                "uiEnhancements" to SettingsPageId.ANDER_TEXT,
                "appIcon" to SettingsPageId.ANDER_TEXT,
                "themeMode" to SettingsPageId.APPEARANCE,
                "paletteStyle" to SettingsPageId.APPEARANCE,
                "showLiked" to SettingsPageId.CONTENT_HOME,
            )
        assertEquals(places, places.keys.associateWith { registry.pageOf(it) })
        assertEquals(listOf("layout", "background"), assertNotNull(registry[SettingsPageId.PLAYER_STYLE]).groups.map { it.id })
        assertEquals(
            listOf("themeMode", "materialYou", "themeColor", "dynamicTheme", "paletteStyle").filter { it in registry.rows() },
            assertNotNull(registry[SettingsPageId.APPEARANCE])
                .groups
                .first()
                .items
                .map { it.id },
        )
    }

    /** Slate has one podcast row on Home, so it stands on the page and no one-row page opens. */
    @Test
    fun aPageWithOneRowIsNotMade() {
        Settings.shared.metroLoopHomeStyle = HomeStyle.HOME_B
        val registry = sorted()
        assertNull(registry[SettingsPageId.ANDER_HOME_SHOWS])
        assertEquals(SettingsPageId.ANDER_HOME, registry.pageOf("metroloopHomeNewDays"))
    }

    @Test
    fun searchAndBackLeadToTheNewPages() {
        val registry = sorted()

        fun hit(query: String) = settingsSearchResults(registry, query, false).filter { it.item != null }.map { it.page.id to it.item?.id }
        assertTrue(SettingsPageId.APPEARANCE to "themeMode" in hit("theme mode"))
        assertTrue(SettingsPageId.ANDER_PLAYER to "metroloopLiveBackgroundLook" in hit("background look"))
        assertTrue(settingsSearchResults(registry, "appearance", false).any { it.page.id == SettingsPageId.ANDER_HOME && it.item == null })
        assertEquals(listOf("ANDER_TEXT", "FONTS"), registry.settingsPageStack(SettingsPageId.FONTS))
        assertEquals(listOf("ANDER_PLAYER", "PLAYER_ARTWORK"), registry.settingsPageStack(SettingsPageId.PLAYER_ARTWORK))
        assertEquals(listOf("ANDER_PLAYER", "ANDER_SWIPES"), registry.settingsPageStack(SettingsPageId.ANDER_SWIPES))
        assertEquals(listOf("APPEARANCE"), registry.settingsPageStack(SettingsPageId.APPEARANCE))
    }

    /** What a Metrolist update may bring: a row in a group we know, a new group, a new page on the front. */
    @Test
    fun whatMetrolistAddsLaterIsNeverLost() {
        fun row(id: String) = SettingsItemRegistration(id, id, control = SettingsControl.SWITCH)
        val sorted =
            composed(ready = { it.worded() }) {
                val registry = organizeSettingsRegistry(SettingsUiRegistryBuilder().also { it.registerAppearanceSettings(host()) }.build())
                val appearance = registry.pages.first { it.id == SettingsPageId.APPEARANCE }
                val grown =
                    appearance.copy(
                        groups =
                            appearance.groups.map { if (it.id == "theme") it.copy(items = it.items + row("newThemeRow")) else it } +
                                SettingsGroupRegistration("newGroup", "New", items = listOf(row("newGroupRow")), enabled = false),
                    )
                SettingsUiRegistry(
                    registry.pages - appearance + grown + grown.copy(id = SettingsPageId.DISCORD, groups = listOf(), custom = true),
                    listOf(SettingsRootGroupRegistration("New", listOf(SettingsPageId.APPEARANCE, SettingsPageId.DISCORD))),
                ).sortedForAnder(SettingsPlatform.ANDROID)
            }
        assertEquals(SettingsPageId.APPEARANCE, sorted.pageOf("newThemeRow"))
        assertEquals(SettingsPageId.ANDER_TEXT, sorted.pageOf("newGroupRow"))
        val moved =
            sorted.pages
                .flatMap { it.groups }
                .flatMap { it.items }
                .single { it.id == "newGroupRow" }
        assertEquals(false, moved.enabled, "a row keeps the state its group gave it")
        assertEquals(
            SettingsPageId.DISCORD,
            sorted.rootGroups
                .last()
                .pages
                .last(),
        )
    }

    @Test
    fun theDesktopKeepsMetrolistsPages() {
        val registry = sorted(SettingsPlatform.DESKTOP)
        assertTrue(registry.pages.none { it.id.name.startsWith("ANDER_") })
        assertEquals(
            SettingsPageId.APPEARANCE,
            registry.rootGroups
                .first()
                .pages
                .first(),
        )
    }
}
