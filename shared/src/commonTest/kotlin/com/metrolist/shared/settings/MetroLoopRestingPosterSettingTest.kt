// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.settings

import com.metrolist.shared.constants.MetroLoopRestingPosterKey
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** T147: the resting poster is on by default, can be turned off, and no preset touches it. */
class MetroLoopRestingPosterSettingTest {
    @Test
    fun itIsOnByDefaultAndWritesNothing() {
        val map = MapSettings()
        assertTrue(Settings(map).metroLoopRestingPoster)
        assertFalse(map.hasKey(MetroLoopRestingPosterKey))
    }

    @Test
    fun offIsKeptAndSurvivesEveryPreset() {
        val map = MapSettings()
        val settings = Settings(map)
        settings.metroLoopRestingPoster = false
        for (preset in listOf(PlayerStylePreset.METROLIST, PlayerStylePreset.METROLOOP)) {
            settings.applyMetroLoopStyle(checkNotNull(MetroLoopPresets.optionsFor(preset)))
            assertFalse(settings.metroLoopRestingPoster)
            assertEquals(preset, MetroLoopPresets.detect(settings.metroLoopStyleOptions()))
        }
        assertFalse(Settings(map).metroLoopRestingPoster)
    }
}
