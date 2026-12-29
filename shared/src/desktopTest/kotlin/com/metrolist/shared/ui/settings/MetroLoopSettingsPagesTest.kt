/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T106: the real settings, registered as on a phone and sorted onto our pages. No row may be lost, doubled or out of reach.
 */

package com.metrolist.shared.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.use
import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.scrobble.ScrobbleProvider
import com.metrolist.shared.settings.BetweenSongs
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.HomeThemeChoice
import com.metrolist.shared.settings.MetroLoopDevice
import com.metrolist.shared.settings.MetroLoopOverriddenRow
import com.metrolist.shared.settings.MetroLoopPlayerLayout
import com.metrolist.shared.settings.MetroLoopPresets
import com.metrolist.shared.settings.MiniPlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.applyMetroLoopStyle
import com.metrolist.shared.settings.isOverriddenByMetroLoop
import com.metrolist.shared.settings.metroLoopBetweenSongs
import com.metrolist.shared.settings.metroLoopStyleOptions
import com.metrolist.shared.ui.metroloop.home.HomeLookInput
import com.metrolist.shared.ui.metroloop.home.LocalAnderHomeSideways
import com.metrolist.shared.ui.metroloop.home.LocalAnderHomeUpright
import com.metrolist.shared.ui.metroloop.home.LocalHomeLook
import com.metrolist.shared.ui.metroloop.home.anderHomeSideways
import com.metrolist.shared.ui.metroloop.home.anderHomeUpright
import com.metrolist.shared.ui.metroloop.home.isSidewaysWindow
import com.metrolist.shared.ui.metroloop.home.resolveHomeLook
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
        upright: Boolean = false,
        ourSideways: Boolean = false,
        content: @Composable () -> T,
    ): T {
        var value: T? = null
        // T123: the app tells Settings whether it draws Mural or Slate right now
        ImageComposeScene(width = size, height = height) {
            CompositionLocalProvider(LocalAnderHomeUpright provides upright, LocalAnderHomeSideways provides ourSideways) {
                value = content()
            }
        }.use { scene ->
            val end = System.nanoTime() + 20_000_000_000L
            while (value?.let(ready) != true && System.nanoTime() < end) {
                scene.render(System.nanoTime())
                Thread.sleep(5)
            }
        }
        return assertNotNull(value).also { assertTrue(ready(it), "the words did not load") }
    }

    private fun SettingsUiRegistry.worded() = pages.all { it.title.isNotBlank() } && rootGroups.all { it.title.isNotBlank() }

    /**
     * Settings in a [size] by [height] window, an upright phone (400 by 800) unless told otherwise. T123: whether Mural or Slate is
     * drawn comes from the app's own rule, fed what Android reports: [smallestScreenWidthDp] is the device's (a tablet in split
     * screen keeps its own), [deskMode] a mouse or a desk dock.
     */
    private fun sorted(
        platform: SettingsPlatform = SettingsPlatform.ANDROID,
        size: Int = 400,
        height: Int = 800,
        host: SharedSettingsHost = host(platform),
        smallestScreenWidthDp: Int = minOf(size, height),
        deskMode: Boolean = false,
    ): SettingsUiRegistry {
        val upright =
            anderHomeUpright(
                navigationBar = true,
                touch = true,
                desktopUi = false,
                desktopLayout = deskMode,
                landscape = isSidewaysWindow(size, height),
                smallestScreenWidthDp = smallestScreenWidthDp,
            )
        // T138: the app gives this only while Mural or Slate is chosen
        val ourSideways =
            Settings.shared.metroLoopHomeStyle != HomeStyle.METROLIST &&
                anderHomeSideways(
                    navigationRail = true,
                    touch = true,
                    desktopUi = false,
                    desktopLayout = deskMode,
                    landscape = isSidewaysWindow(size, height),
                    smallestScreenWidthDp = smallestScreenWidthDp,
                )
        return composed(ready = { it.worded() }, size = size, height = height, upright = upright, ourSideways = ourSideways) {
            rememberMetrolistSettingsRegistry(host, 0)
        }
    }

    /** A phone held sideways: with Mural or Slate their own Home, rail and mini player (T138), with the Classic look Metrolist's. */
    private fun sideways() = sorted(size = 700, height = 400)

    /** A tablet, where Metrolist's screens are drawn whatever the home style. */
    private fun tablet(host: SharedSettingsHost = host()) = sorted(size = 1200, height = 800, host = host)

    /** T123: the classic bar's rows, which Mural's and Slate's own bar replaces upright. */
    private val barRows = setOf("slimNavigation", "floatingNavigation", "forceBottomNavBar", "miniPlayerType", "miniPlayerBackground")

    /**
     * T123: the classic player rows the Ander player can stand in for, each with its lock (written out here, not read from the code
     * under test). The player background is not one of them: the Ander player's buttons read it.
     */
    private val playerRowLocks =
        mapOf(
            "playerThumbnailStyle" to MetroLoopOverriddenRow.PLAYER_THUMBNAIL_STYLE,
            "playerType" to MetroLoopOverriddenRow.PLAYER_TYPE,
            // T128: Ander's layout draws its own top bar, whose collapse arrow always shows
            "showPlayerCollapseButton" to MetroLoopOverriddenRow.PLAYER_TYPE,
            "playerActionsAtBottom" to MetroLoopOverriddenRow.PLAYER_ACTIONS_AT_BOTTOM,
            "immersivePlayer" to MetroLoopOverriddenRow.IMMERSIVE_PLAYER,
            "roundedPlayButton" to MetroLoopOverriddenRow.ROUNDED_PLAY_BUTTON,
            "sliderStyle" to MetroLoopOverriddenRow.SLIDER_STYLE,
            "sliderThickness" to MetroLoopOverriddenRow.SLIDER_THICKNESS,
        )

    /** T123: every row that may leave Settings while Mural or Slate is on an upright phone, at most. */
    private fun classicOnly(row: String) =
        row in barRows ||
            row in playerRowLocks ||
            row.startsWith("homeSection:") ||
            row == "showOnlySelectedHomeSections" ||
            row.startsWith("expressiveMiniPlayer") ||
            row.startsWith("showExpressiveMiniPlayer")

    /** T123: of those, the ones that do nothing with the player options set now: an unlocked player row still works. */
    private fun withoutEffectUpright(row: String): Boolean {
        val lock = playerRowLocks[row] ?: return classicOnly(row)
        return isOverriddenByMetroLoop(lock, Settings.shared.metroLoopStyleOptions())
    }

    /**
     * T138: the same on a phone held sideways. The row that keeps the bottom bar takes our rail away there, and the player is the
     * Ander one (T134) only with [twoColumns]; a smaller window has the classic one but for its progress bar.
     */
    private fun withoutEffectSideways(
        row: String,
        twoColumns: Boolean = true,
    ): Boolean {
        if (row == "forceBottomNavBar") return false
        val lock = playerRowLocks[row] ?: return classicOnly(row)
        val device = MetroLoopDevice(phone = true, portrait = false, twoColumns = twoColumns)
        return isOverriddenByMetroLoop(lock, Settings.shared.metroLoopStyleOptions(), device = device)
    }

    /** T123: the player looks a user can have beside Mural or Slate, the two presets and two Custom mixes. */
    private val playerLooks =
        mapOf(
            "Ander" to MetroLoopPresets.MetroLoop,
            "Classic" to MetroLoopPresets.Metrolist,
            "Ander layout, no immersive artwork" to MetroLoopPresets.MetroLoop.copy(immersiveArtwork = false),
            "classic layout, Ander progress bar" to MetroLoopPresets.MetroLoop.copy(layout = MetroLoopPlayerLayout.METROLIST),
        )

    /** What Metrolist and we register, before any sorting, in a [size] by [height] window (some rows depend on the width). */
    private fun registered(
        size: Int = 400,
        height: Int = size,
        upright: Boolean = false,
        ourSideways: Boolean = false,
    ): SettingsUiRegistry =
        composed(ready = { it.worded() }, size = size, height = height, upright = upright, ourSideways = ourSideways) {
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

    /**
     * T123: upright with Mural or Slate, exactly the rows that do nothing there go (an unlocked player row that went would fail
     * here), and T138 the same sideways; with the Classic look none.
     */
    @Test
    fun noRowIsLostOrDoubled() =
        everyHome { name ->
            for ((look, options) in playerLooks) {
                Settings.shared.applyMetroLoopStyle(options)
                // T131: some rows are registered only while Mural or Slate is drawn, so each screen has its own "before"
                val classic = registered().rows()
                assertTrue(classic.size > 100, "$name $look: only ${classic.size} rows registered")
                val ours = Settings.shared.metroLoopHomeStyle != HomeStyle.METROLIST
                val lying = registered(700, 400, ourSideways = ours).rows()
                val left = if (ours) lying.filterNot { withoutEffectSideways(it) } else lying
                assertEquals(left.sorted(), sideways().rows().sorted(), "$name $look sideways")
                val low = registered(700, 300, ourSideways = ours).rows()
                val leftLow = if (ours) low.filterNot { withoutEffectSideways(it, twoColumns = false) } else low
                assertEquals(leftLow.sorted(), sorted(size = 700, height = 300).rows().sorted(), "$name $look low sideways")
                val before = registered(upright = true).rows()
                val kept =
                    if (Settings.shared.metroLoopHomeStyle == HomeStyle.METROLIST) {
                        before
                    } else {
                        before.filterNot(::withoutEffectUpright)
                    }
                assertEquals(kept.sorted(), sorted().rows().sorted(), "$name $look")
            }
        }

    /**
     * T123: the app draws the classic screens on a tablet (also in a narrow split-screen pane, which keeps the tablet's smallest
     * width) and in desk mode or with a mouse, so no row goes there whatever the home style.
     */
    @Test
    fun whereTheClassicScreensAreDrawnNothingIsHidden() {
        Settings.shared.applyMetroLoopStyle(MetroLoopPresets.MetroLoop)
        // each screen with its window size, which some rows are registered by (T107 mini player buttons)
        val screens =
            mapOf(
                "tablet, split screen" to ((400 to 750) to { sorted(size = 400, height = 750, smallestScreenWidthDp = 800) }),
                "tablet, upright" to ((900 to 1200) to { sorted(size = 900, height = 1200) }),
                "phone, desk mode" to ((400 to 800) to { sorted(deskMode = true) }),
            )
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            Settings.shared.metroLoopHomeStyle = style
            for ((screen, setup) in screens) {
                val (window, settings) = setup
                val before = registered(window.first, window.second).rows()
                assertTrue(before.any(::classicOnly), "$style, $screen: no classic-only row registered")
                assertEquals(before.sorted(), settings().rows().sorted(), "$style, $screen")
            }
        }
    }

    /** T123: with a Custom mix only the player rows the Ander player really stands in for go upright. */
    @Test
    fun aCustomPlayerMixHidesOnlyTheRowsItReplaces() {
        Settings.shared.metroLoopHomeStyle = HomeStyle.HOME_A
        // Mural with the classic player layout: its buttons, thumbnail and background work, the Ander progress bar replaces the slider
        Settings.shared.applyMetroLoopStyle(MetroLoopPresets.MetroLoop.copy(layout = MetroLoopPlayerLayout.METROLIST))
        val classicLayout = sorted().rows()
        val stays =
            listOf("playerThumbnailStyle", "playerType", "showPlayerCollapseButton", "playerActionsAtBottom", "immersivePlayer") +
                "roundedPlayButton"
        assertEquals(emptyList(), (stays + "playerBackground").filterNot { it in classicLayout })
        assertEquals(emptyList(), listOf("sliderStyle", "sliderThickness").filter { it in classicLayout })
        // the Ander layout without immersive artwork: the thumbnail rows work, the layout rows do not
        Settings.shared.applyMetroLoopStyle(MetroLoopPresets.MetroLoop.copy(immersiveArtwork = false))
        val noImmersive = sorted().rows()
        assertEquals(emptyList(), listOf("playerThumbnailStyle", "immersivePlayer", "playerBackground").filterNot { it in noImmersive })
        val layoutRows = listOf("playerType", "showPlayerCollapseButton", "playerActionsAtBottom", "roundedPlayButton")
        assertEquals(emptyList(), layoutRows.filter { it in noImmersive })
    }

    /** T123: what Mural's and Slate's screens leave without effect is hidden upright, and only that. */
    @Test
    fun whatOurHomeLeavesWithoutEffectIsHiddenUpright() {
        val bar = listOf("slimNavigation", "floatingNavigation", "forceBottomNavBar", "miniPlayerType", "miniPlayerBackground")
        // the five rows the Ander player stands in for, its own collapse arrow (T128) and its own progress bar
        val anderPlayer =
            listOf("playerThumbnailStyle", "playerType", "playerActionsAtBottom", "immersivePlayer", "roundedPlayButton") +
                listOf("showPlayerCollapseButton", "sliderStyle", "sliderThickness")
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
            // the player background stays: the Ander player's buttons read it (T123)
            assertTrue("playerBackground" in rows, "$style")
            assertEquals(
                listOf("layout", "background"),
                assertNotNull(upright[SettingsPageId.PLAYER_STYLE]).groups.map { it.id },
                "$style",
            )
            // T138: sideways our Home, rail, mini player and (T134) player are there too
            val sideways = sideways()
            val lying = sideways.rows()
            val gone = (bar - "forceBottomNavBar") + "homeSection:one" + anderPlayer
            assertEquals(emptyList(), gone.filter { it in lying }, "$style sideways")
            assertTrue(lying.none { it.startsWith("showExpressiveMiniPlayer") }, "$style sideways")
            assertNull(sideways[SettingsPageId.ANDER_HOME_SECTIONS], "$style sideways")
            assertEquals(emptyList(), listOf("forceBottomNavBar", "playerBackground").filterNot { it in lying }, "$style sideways")
            // a window too low for two columns keeps the classic player with our progress bar, so its rows stay
            val low = sorted(size = 700, height = 300).rows()
            val stays = (anderPlayer - "sliderStyle" - "sliderThickness") + "forceBottomNavBar" + "playerBackground"
            assertEquals(emptyList(), stays.filterNot { it in low }, "$style low sideways")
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

    /** T133: on a tablet Mural colors the app over Metrolist's bar: that bar's rows stay with the tabs, the classic look sits low. */
    @Test
    fun onATabletInMuralTheClassicLookSitsLowAndItsBarRowsStay() {
        Settings.shared.metroLoopHomeStyle = HomeStyle.HOME_A
        val mural = resolveHomeLook(HomeLookInput(HomeStyle.HOME_A))
        val registry =
            composed(ready = { it.worded() }, size = 1200, height = 800) {
                var inner: SettingsUiRegistry? = null
                CompositionLocalProvider(LocalHomeLook provides mural) { inner = rememberMetrolistSettingsRegistry(host(), 0) }
                assertNotNull(inner)
            }
        assertEquals(
            SettingsPageId.ANDER_HOME,
            registry.rootGroups
                .first()
                .pages
                .first(),
        )
        assertTrue(SettingsPageId.APPEARANCE in registry.rootGroups.last().pages)
        assertNotNull(assertNotNull(registry[SettingsPageId.APPEARANCE]).groups.single().description)
        assertEquals(SettingsPageId.ANDER_HOME_TABS, registry.pageOf("slimNavigation"))
        assertEquals(tablet().rows().sorted(), registry.rows().sorted())
    }

    /** T138: a phone held sideways has our Home and rail: the one bar row that still works there stands with the tabs. */
    @Test
    fun sidewaysOurHomeKeepsTheBottomBarRowWithTheTabs() {
        for (style in listOf(HomeStyle.HOME_A, HomeStyle.HOME_B)) {
            Settings.shared.metroLoopHomeStyle = style
            val registry = sideways()
            assertEquals(SettingsPageId.ANDER_HOME_TABS, registry.pageOf("forceBottomNavBar"), "$style")
            assertEquals(SettingsPageId.ANDER_HOME_TABS, registry.pageOf("voiceSearch"), "$style")
            assertTrue(SettingsPageId.APPEARANCE in registry.rootGroups.last().pages, "$style")
            assertEquals(listOf("theme"), assertNotNull(registry[SettingsPageId.APPEARANCE]).groups.map { it.id }, "$style")
        }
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

    /** T131: on a tablet Metrolist's screens are drawn whatever the style, so these sit where they do with its Home. */
    @Test
    fun onATabletTheBarRowsSitInTheirUsualPlaces() {
        val bar = listOf("slimNavigation", "floatingNavigation", "forceBottomNavBar", "miniPlayerType", "miniPlayerBackground")
        Settings.shared.miniPlayerType = MiniPlayerType.MODERN
        for (style in HomeStyle.entries) {
            Settings.shared.metroLoopHomeStyle = style
            val registry = tablet()
            assertEquals(
                List(3) { SettingsPageId.ANDER_HOME_TABS } + List(2) { SettingsPageId.MINI_PLAYER_STYLE },
                bar.map { registry.pageOf(it) },
                "$style",
            )
            assertEquals(SettingsPageId.MINI_PLAYER_STYLE, registry.pageOf("playVideosInMiniPlayer"))
            assertEquals(SettingsPageId.ANDER_HOME_TABS, registry.pageOf("voiceSearch"))
        }
    }

    /** A new install starts on the Expressive type, whose buttons our bar never reads. */
    @Test
    fun theMiniPlayerPageHoldsTheButtonsOurBarReads() {
        val ours = listOf("showMiniPlayerPlaylistButton", "showMiniPlayerLikeButton", "showMiniPlayerSubscribeButton")
        for (type in MiniPlayerType.entries) {
            Settings.shared.miniPlayerType = type
            Settings.shared.metroLoopHomeStyle = HomeStyle.HOME_A
            assertEquals(listOf("playVideosInMiniPlayer") + ours, sorted().rowsOn(SettingsPageId.MINI_PLAYER_STYLE), "$type")
            // T138: our mini player is there sideways too
            assertEquals(listOf("playVideosInMiniPlayer") + ours, sideways().rowsOn(SettingsPageId.MINI_PLAYER_STYLE), "$type sideways")
        }
        Settings.shared.miniPlayerType = MiniPlayerType.EXPRESSIVE
        val tablet = tablet()
        assertEquals(SettingsPageId.MINI_PLAYER_STYLE, tablet.pageOf("showExpressiveMiniPlayerNextButton"))
        Settings.shared.metroLoopHomeStyle = HomeStyle.METROLIST
        val registry = sorted()
        assertEquals(SettingsPageId.MINI_PLAYER_STYLE, registry.pageOf("showExpressiveMiniPlayerNextButton"))
        assertTrue(ours.none { it in registry.rows() })
    }

    @Test
    fun lastFmShowsOnlyWithItsKey() {
        assertEquals(ScrobbleProvider.entries, offeredScrobbleProviders("key", "secret"))
        for ((key, secret) in listOf("" to "", "key" to "", "" to "secret")) {
            assertEquals(ScrobbleProvider.entries - ScrobbleProvider.LAST_FM, offeredScrobbleProviders(key, secret))
        }
    }

    @Test
    fun inDeskModeTheThemeLeadsWhateverTheHomeStyle() {
        Settings.shared.metroLoopHomeStyle = HomeStyle.HOME_A
        val registry = sorted(size = 900, height = 1200, deskMode = true)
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
        assertEquals(open, tablet().withoutMissingPages(open))
        val emptied = tablet(host = host().copy(homeSections = emptyList()))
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
        val registry = tablet() // T123, T138: every row shows on a tablet
        assertEquals(
            listOf(
                "metroloopPlayerStyle",
                "metroloopPlayerLayout",
                "metroloopImmersiveArtwork",
                "metroloopRestingPoster",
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

    /**
     * T161: one mobile data row, ours in place of Metrolist's Mix row, under Between songs whatever is chosen
     * there. It starts off and search finds it once.
     */
    @Test
    fun oneMobileDataRowShowsWhateverPlaysBetweenSongsAndSearchFindsItOnce() {
        val row = "automixMobileData"
        for (style in HomeStyle.entries) {
            for (between in BetweenSongs.entries) {
                Settings.shared.metroLoopHomeStyle = style
                Settings.shared.metroLoopBetweenSongs = between
                val registry = sorted()
                val name = "$style $between"
                assertEquals(1, registry.rows().count { it == row }, name)
                val items = assertNotNull(registry[SettingsPageId.PLAYER]).groups.flatMap { it.items }
                val ids = items.map { it.id }
                assertTrue(ids.indexOf(row) > ids.indexOf("crossfadeEnabled"), "$name: $ids")
                val item = items.single { it.id == row }
                assertEquals("Analyze songs on mobile data", item.title, name)
                assertEquals(false, item.checked, name)
                for (query in listOf("analyze songs", "mobile data", "downloaded songs")) {
                    val found = settingsSearchResults(registry, query, false).count { it.item?.id == row }
                    assertEquals(1, found, "$name: $query")
                }
                assertTrue(
                    settingsSearchResults(registry, "data for mix", false).none { it.item != null },
                    "$name: Metrolist's row is still there",
                )
            }
        }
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
