// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.settings

import com.metrolist.shared.constants.MetroLoopMovingBackgroundKey
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** T104: the Moving background switch is its own key, on by default and outside the presets. */
class MetroLoopMovingBackgroundSettingTest {
    @Test
    fun itIsOnByDefaultAndWritesNothing() {
        val map = MapSettings()
        assertTrue(Settings(map).metroLoopMovingBackground)
        assertFalse(map.hasKey(MetroLoopMovingBackgroundKey))
    }

    @Test
    fun choosingAPresetNeverChangesItAndItNeverMakesAPresetCustom() {
        val settings = Settings(MapSettings())
        settings.metroLoopMovingBackground = false
        for (preset in listOf(PlayerStylePreset.METROLIST, PlayerStylePreset.METROLOOP)) {
            settings.applyMetroLoopStyle(checkNotNull(MetroLoopPresets.optionsFor(preset)))
            assertFalse(settings.metroLoopMovingBackground)
            assertEquals(preset, MetroLoopPresets.detect(settings.metroLoopStyleOptions()))
        }
    }
}
