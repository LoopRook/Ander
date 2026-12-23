/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T39: the home styles' stored values. New keys, so a fresh install reads Mural (T90: the default style) and Light and
 * nothing is written; the ordinals and key strings are frozen for existing installs and backups; none of it joins the presets.
 */

package com.metrolist.shared.settings

import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MetroLoopHomeStoredValuesTest {
    @Test
    fun defaultsAreMuralAndLight() {
        val map = MapSettings()
        val settings = Settings(map)
        assertEquals(HomeStyle.HOME_A, settings.metroLoopHomeStyle)
        assertEquals(HomeThemeChoice.LIGHT, settings.metroLoopHomeThemeA)
        assertEquals(HomeThemeChoice.LIGHT, settings.metroLoopHomeThemeB)
        assertEquals(HomeLettering.PLAIN, settings.metroLoopHomeLetteringA)
        assertEquals(0xF6EFE2L, settings.metroLoopHomeBackgroundA)
        assertEquals(0x1C6B45L, settings.metroLoopHomeLetteringColorA)
        assertEquals(0xB9C8DAL, settings.metroLoopHomeWallB)
        assertEquals(0xE4354AL, settings.metroLoopHomeAccentB)
        assertEquals(HomeBarShape.FLOATING, settings.metroLoopHomeBarShape)
        assertEquals(HomeBarMaterial.FROSTED, settings.metroLoopHomeBarMaterialA)
        assertEquals(HomeBarMaterial.PAPER, settings.metroLoopHomeBarMaterialB)
        assertEquals(OpenedPageTabs.SHRINK_NOW, settings.metroLoopHomeOpenedTabs)
        assertEquals(false, settings.metroLoopHomeBarNames)
        assertEquals(HomeTopButtons.WITH_NAMES, settings.metroLoopHomeTopButtonsB)
        assertEquals(HomeMixLook.NAMES, settings.metroLoopHomeMixLookB)
        assertEquals(HomeCubeSides.ACRYLIC, settings.metroLoopHomeCubeSidesB)
        assertEquals(HomeAPodcasts.SWITCH_AT_TOP, settings.metroLoopHomePodcastsA)
        assertEquals(HomeShowsLookA.LIST, settings.metroLoopHomeShowsLookA)
        assertEquals(HomeShowsOrderB.NEW_FIRST, settings.metroLoopHomeShowsOrderB)
        assertEquals(HomeShowsOrderB.NEW_FIRST, settings.metroLoopHomeShowsOrderA)
        assertEquals(HomeNewDays.DAYS_7, settings.metroLoopHomeNewDays)
        assertEquals(7, settings.metroLoopHomeNewDays.days)
        assertFalse(settings.metroLoopHomePlayButtonsA)
        assertFalse(settings.metroLoopHomeChipTintA)
        assertEquals(15, settings.metroLoopSampleSeconds)
        assertEquals(0, settings.metroLoopLibraryCoverWidth)
        assertTrue(settings.metroLoopHomeTintFollowsA)
        for (key in HOME_KEYS) {
            assertNull(map.getIntOrNull(key), key)
            assertNull(map.getLongOrNull(key), key)
        }
    }

    @Test
    fun aStoredMuralFromCoverReadsAsDarkWithTheSwitchOn() {
        val map =
            MapSettings().apply {
                putInt("metroloop_home_theme_a", 2)
                putBoolean("metroloop_home_tint_follows_a", false)
            }
        val settings = Settings(map)
        // rewritten at startup, before anything reads it, so an export shows what the app uses
        assertEquals(1, map.getInt("metroloop_home_theme_a", -1))
        assertEquals(true, map.getBooleanOrNull("metroloop_home_tint_follows_a"))
        assertEquals(HomeThemeChoice.DARK, settings.metroLoopHomeThemeA)
        assertTrue(settings.metroLoopHomeTintFollowsA)
        // Slate keeps its From cover
        map.putInt("metroloop_home_theme_b", 2)
        assertEquals(HomeThemeChoice.FROM_COVER, Settings(map).metroLoopHomeThemeB)
        // choosing another theme afterwards sticks
        settings.metroLoopHomeThemeA = HomeThemeChoice.LIGHT
        assertEquals(HomeThemeChoice.LIGHT, settings.metroLoopHomeThemeA)
        settings.metroLoopHomeTintFollowsA = false
        assertFalse(Settings(map).metroLoopHomeTintFollowsA)
    }

    private fun olderBackup() =
        PortableSettings(
            entries =
                listOf(
                    PortableSetting("metroloop_home_theme_a", SettingType.INT, "2"),
                    PortableSetting("metroloop_home_theme_b", SettingType.INT, "2"),
                    PortableSetting("metroloop_home_dark_tint_a", SettingType.INT, "25"),
                ),
        )

    private fun assertOlderBackupRestored(restore: (Settings) -> Unit) {
        val map = MapSettings()
        val settings = Settings(map)
        settings.metroLoopHomeTintFollowsA = false
        restore(settings)
        assertEquals(1, map.getInt("metroloop_home_theme_a", -1))
        assertEquals(HomeThemeChoice.DARK, settings.metroLoopHomeThemeA)
        assertTrue(settings.metroLoopHomeTintFollowsA)
        assertEquals(HomeThemeChoice.FROM_COVER, settings.metroLoopHomeThemeB)
        assertFalse(map.hasKey("metroloop_home_dark_tint_a"))
        // turning the switch off afterwards survives a restart
        settings.metroLoopHomeTintFollowsA = false
        assertFalse(Settings(map).metroLoopHomeTintFollowsA)
    }

    @Test
    fun importingAnOlderBackupConvertsMuralFromCover() = assertOlderBackupRestored { it.importBackupSettings(olderBackup()) }

    @Test
    fun restoringAnOlderSnapshotConvertsMuralFromCover() = assertOlderBackupRestored { it.restoreBackupSettingsSnapshot(olderBackup()) }

    // T90: Mural is the default only for a key that was never written; a stored choice, Metrolist included, is never replaced.
    @Test
    fun aStoredChoiceBeatsTheMuralDefault() {
        for (style in HomeStyle.entries) {
            val map = MapSettings().apply { putInt("metroloop_home_style", style.ordinal) }
            assertEquals(style, Settings(map).metroLoopHomeStyle)
        }
        // an unknown ordinal (a newer build's) falls back to the default, not to a crash
        assertEquals(HomeStyle.HOME_A, Settings(MapSettings().apply { putInt("metroloop_home_style", 9) }).metroLoopHomeStyle)
    }

    @Test
    fun backupsKeepOrGiveTheRightStyle() {
        val metrolistChoice = PortableSettings(entries = listOf(PortableSetting("metroloop_home_style", SettingType.INT, "0")))
        val noChoice = PortableSettings(entries = listOf(PortableSetting("metroloop_home_bar_shape", SettingType.INT, "1")))
        // a backup that names Metrolist keeps it, merged or restored whole
        val merged = Settings(MapSettings()).apply { importBackupSettings(metrolistChoice) }
        assertEquals(HomeStyle.METROLIST, merged.metroLoopHomeStyle)
        val restored =
            Settings(
                MapSettings().apply { putInt("metroloop_home_style", 2) },
            ).apply { restoreBackupSettingsSnapshot(metrolistChoice) }
        assertEquals(HomeStyle.METROLIST, restored.metroLoopHomeStyle)
        // a backup without the key (upstream Metrolist, or ours from before the styles) merged: the phone keeps what it has
        val keeps = Settings(MapSettings().apply { putInt("metroloop_home_style", 2) }).apply { importBackupSettings(noChoice) }
        assertEquals(HomeStyle.HOME_B, keeps.metroLoopHomeStyle)
        val fresh = Settings(MapSettings()).apply { importBackupSettings(noChoice) }
        assertEquals(HomeStyle.HOME_A, fresh.metroLoopHomeStyle)
        // restored whole, the key is removed and the default shows
        val whole = Settings(MapSettings().apply { putInt("metroloop_home_style", 2) }).apply { restoreBackupSettingsSnapshot(noChoice) }
        assertEquals(HomeStyle.HOME_A, whole.metroLoopHomeStyle)
    }

    @Test
    fun ordinalsNeverMove() {
        val map =
            MapSettings().apply {
                putInt("metroloop_home_style", 2)
                putInt("metroloop_home_theme_a", 4)
                putInt("metroloop_home_theme_b", 2)
                putInt("metroloop_home_lettering_a", 2)
                putInt("metroloop_home_bar_shape", 1)
                putInt("metroloop_home_bar_material_a", 2)
                putInt("metroloop_home_bar_material_b", 3)
                putInt("metroloop_home_opened_tabs", 3)
                putInt("metroloop_home_top_buttons_b", 1)
                putInt("metroloop_home_mix_look_b", 2)
                putInt("metroloop_home_cube_sides_b", 2)
                putInt("metroloop_home_podcasts_a", 1)
                putInt("metroloop_home_shows_order_a", 1)
                putInt("metroloop_home_new_days", 3)
                putBoolean("metroloop_home_play_buttons_a", true)
                putBoolean("metroloop_home_chip_tint_a", true)
            }
        val settings = Settings(map)
        assertEquals(HomeStyle.HOME_B, settings.metroLoopHomeStyle)
        assertEquals(HomeThemeChoice.CUSTOM, settings.metroLoopHomeThemeA)
        assertEquals(HomeThemeChoice.FROM_COVER, settings.metroLoopHomeThemeB)
        assertEquals(HomeLettering.OWN, settings.metroLoopHomeLetteringA)
        assertEquals(HomeBarShape.EDGE, settings.metroLoopHomeBarShape)
        assertEquals(HomeBarMaterial.MICA, settings.metroLoopHomeBarMaterialA)
        assertEquals(HomeBarMaterial.SOLID, settings.metroLoopHomeBarMaterialB)
        assertEquals(OpenedPageTabs.HIDE, settings.metroLoopHomeOpenedTabs)
        assertEquals(HomeTopButtons.ICONS_ONLY, settings.metroLoopHomeTopButtonsB)
        assertEquals(HomeMixLook.CUBES, settings.metroLoopHomeMixLookB)
        assertEquals(HomeCubeSides.COVER_ART, settings.metroLoopHomeCubeSidesB)
        assertEquals(HomeAPodcasts.BUTTON_IN_BAR, settings.metroLoopHomePodcastsA)
        assertEquals(HomeShowsOrderB.TIME_LEFT, settings.metroLoopHomeShowsOrderA)
        assertEquals(HomeNewDays.DAYS_30, settings.metroLoopHomeNewDays)
        assertEquals(30, settings.metroLoopHomeNewDays.days)
        assertTrue(settings.metroLoopHomePlayButtonsA)
        assertTrue(settings.metroLoopHomeChipTintA)
        assertEquals(listOf("METROLIST", "HOME_A", "HOME_B"), HomeStyle.entries.map { it.name })
        assertEquals(listOf("LIGHT", "DARK", "FROM_COVER", "SYSTEM", "CUSTOM"), HomeThemeChoice.entries.map { it.name })
        assertEquals(listOf("PLAIN", "FROM_COVER", "OWN"), HomeLettering.entries.map { it.name })
        assertEquals(listOf("FLOATING", "EDGE"), HomeBarShape.entries.map { it.name })
        assertEquals(listOf("FROSTED", "ACRYLIC", "MICA", "SOLID", "PAPER"), HomeBarMaterial.entries.map { it.name })
        assertEquals(listOf("SHRINK_NOW", "STAY", "SHRINK_ON_SCROLL", "HIDE"), OpenedPageTabs.entries.map { it.name })
        assertEquals(listOf("WITH_NAMES", "ICONS_ONLY"), HomeTopButtons.entries.map { it.name })
        assertEquals(listOf("NAMES", "FLOATING", "CUBES"), HomeMixLook.entries.map { it.name })
        assertEquals(listOf("ACRYLIC", "PLAIN", "COVER_ART"), HomeCubeSides.entries.map { it.name })
        assertEquals(listOf("SWITCH_AT_TOP", "BUTTON_IN_BAR"), HomeAPodcasts.entries.map { it.name })
        assertEquals(listOf("LIST", "ROW"), HomeShowsLookA.entries.map { it.name })
        assertEquals(listOf("NEW_FIRST", "TIME_LEFT"), HomeShowsOrderB.entries.map { it.name })
        assertEquals(listOf("DAYS_3", "DAYS_7", "DAYS_14", "DAYS_30"), HomeNewDays.entries.map { it.name })
        assertEquals(listOf(3, 7, 14, 30), HomeNewDays.entries.map { it.days })
    }

    @Test
    fun homeSettingsAreNotPartOfThePresets() {
        val map = MapSettings()
        val settings = Settings(map)
        val before = MetroLoopPresets.detect(settings.metroLoopStyleOptions())
        settings.metroLoopHomeStyle = HomeStyle.HOME_A
        settings.metroLoopHomeThemeA = HomeThemeChoice.CUSTOM
        settings.metroLoopHomeThemeB = HomeThemeChoice.DARK
        settings.metroLoopHomeBackgroundA = 0xFFF6EFE2L
        settings.metroLoopHomeLetteringA = HomeLettering.OWN
        settings.metroLoopHomeLetteringColorA = 0xFFB4541AL
        settings.metroLoopHomeWallB = 0xFF2C3A55L
        settings.metroLoopHomeAccentB = 0xFFF2C230L
        settings.metroLoopHomeBarShape = HomeBarShape.EDGE
        settings.metroLoopHomeBarMaterialA = HomeBarMaterial.MICA
        settings.metroLoopHomeBarMaterialB = HomeBarMaterial.SOLID
        settings.metroLoopHomeOpenedTabs = OpenedPageTabs.HIDE
        settings.metroLoopHomeBarNames = true
        settings.metroLoopHomeTopButtonsB = HomeTopButtons.ICONS_ONLY
        settings.metroLoopHomeMixLookB = HomeMixLook.CUBES
        settings.metroLoopHomeCubeSidesB = HomeCubeSides.COVER_ART
        settings.metroLoopHomePodcastsA = HomeAPodcasts.BUTTON_IN_BAR
        settings.metroLoopHomeShowsLookA = HomeShowsLookA.ROW
        settings.metroLoopHomeShowsOrderB = HomeShowsOrderB.TIME_LEFT
        settings.metroLoopHomeShowsOrderA = HomeShowsOrderB.TIME_LEFT
        settings.metroLoopHomeNewDays = HomeNewDays.DAYS_14
        settings.metroLoopHomePlayButtonsA = true
        settings.metroLoopHomeChipTintA = true
        settings.metroLoopSampleSeconds = 30
        assertEquals(30, settings.metroLoopSampleSeconds)
        assertEquals(HomeNewDays.DAYS_14, settings.metroLoopHomeNewDays)
        assertEquals(HomeShowsLookA.ROW, settings.metroLoopHomeShowsLookA)
        assertEquals(HomeShowsOrderB.TIME_LEFT, settings.metroLoopHomeShowsOrderB)
        settings.metroloopHomePodcastsJson = "{}"
        settings.metroloopKeptQueueJson = "{}" // T87
        assertEquals("{}", settings.metroloopKeptQueueJson)
        assertEquals(before, MetroLoopPresets.detect(settings.metroLoopStyleOptions()))
        assertFalse("metroloopHomePodcastsJson" in METROLOOP_STYLE_KEYS)
        assertFalse("metroloopKeptQueueJson" in METROLOOP_STYLE_KEYS)
        for (key in HOME_KEYS) {
            assertFalse(key in METROLOOP_STYLE_KEYS, key)
        }
    }

    @Test
    fun theKeysAreTheOnesTheBackupsAndTheDocsName() {
        assertEquals("metroloop_home_style", com.metrolist.shared.constants.MetroLoopHomeStyleKey)
        assertEquals("metroloop_home_theme_a", com.metrolist.shared.constants.MetroLoopHomeThemeAKey)
        assertEquals("metroloop_home_theme_b", com.metrolist.shared.constants.MetroLoopHomeThemeBKey)
        assertEquals("metroloop_home_background_a", com.metrolist.shared.constants.MetroLoopHomeBackgroundAKey)
        assertEquals("metroloop_home_lettering_a", com.metrolist.shared.constants.MetroLoopHomeLetteringAKey)
        assertEquals("metroloop_home_lettering_color_a", com.metrolist.shared.constants.MetroLoopHomeLetteringColorAKey)
        assertEquals("metroloop_home_wall_b", com.metrolist.shared.constants.MetroLoopHomeWallBKey)
        assertEquals("metroloop_home_accent_b", com.metrolist.shared.constants.MetroLoopHomeAccentBKey)
        assertEquals("metroloop_home_bar_shape", com.metrolist.shared.constants.MetroLoopHomeBarShapeKey)
        assertEquals("metroloop_home_bar_material_a", com.metrolist.shared.constants.MetroLoopHomeBarMaterialAKey)
        assertEquals("metroloop_home_bar_material_b", com.metrolist.shared.constants.MetroLoopHomeBarMaterialBKey)
        assertEquals("metroloop_home_opened_tabs", com.metrolist.shared.constants.MetroLoopHomeOpenedTabsKey)
        assertEquals("metroloop_home_bar_names", com.metrolist.shared.constants.MetroLoopHomeBarNamesKey)
        assertEquals("metroloop_home_top_buttons_b", com.metrolist.shared.constants.MetroLoopHomeTopButtonsBKey)
        assertEquals("metroloop_home_mix_look_b", com.metrolist.shared.constants.MetroLoopHomeMixLookBKey)
        assertEquals("metroloop_home_cube_sides_b", com.metrolist.shared.constants.MetroLoopHomeCubeSidesBKey)
        assertEquals("metroloop_home_podcasts_a", com.metrolist.shared.constants.MetroLoopHomePodcastsAKey)
        assertEquals("metroloop_home_shows_look_a", com.metrolist.shared.constants.MetroLoopHomeShowsLookAKey)
        assertEquals("metroloop_home_shows_order_b", com.metrolist.shared.constants.MetroLoopHomeShowsOrderBKey)
        assertEquals("metroloop_home_shows_order_a", com.metrolist.shared.constants.MetroLoopHomeShowsOrderAKey)
        assertEquals("metroloop_home_new_days", com.metrolist.shared.constants.MetroLoopHomeNewDaysKey)
        assertEquals("metroloop_home_play_buttons_a", com.metrolist.shared.constants.MetroLoopHomePlayButtonsAKey)
        assertEquals("metroloop_home_chip_tint_a", com.metrolist.shared.constants.MetroLoopHomeChipTintAKey)
        assertEquals("metroloop_sample_seconds", com.metrolist.shared.constants.MetroLoopSampleSecondsKey)
        assertEquals("metroloop_library_cover_width", com.metrolist.shared.constants.MetroLoopLibraryCoverWidthKey)
        assertEquals("metroloop_home_tint_follows_a", com.metrolist.shared.constants.MetroLoopHomeTintFollowsAKey)
    }

    private companion object {
        val HOME_KEYS =
            listOf(
                "metroloop_home_style",
                "metroloop_home_tint_follows_a",
                "metroloop_home_theme_a",
                "metroloop_home_theme_b",
                "metroloop_home_background_a",
                "metroloop_home_lettering_a",
                "metroloop_home_lettering_color_a",
                "metroloop_home_wall_b",
                "metroloop_home_accent_b",
                "metroloop_home_bar_shape",
                "metroloop_home_bar_material_a",
                "metroloop_home_bar_material_b",
                "metroloop_home_opened_tabs",
                "metroloop_home_bar_names",
                "metroloop_home_top_buttons_b",
                "metroloop_home_mix_look_b",
                "metroloop_home_cube_sides_b",
                "metroloop_home_podcasts_a",
                "metroloop_home_shows_look_a",
                "metroloop_home_shows_order_b",
                "metroloop_home_shows_order_a",
                "metroloop_home_new_days",
                "metroloop_home_play_buttons_a",
                "metroloop_home_chip_tint_a",
                "metroloop_sample_seconds",
                "metroloop_library_cover_width",
            )
    }
}
