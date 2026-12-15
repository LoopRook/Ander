/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T91: the Discord button's old default text and address become Ander's at startup and when an older backup is restored.
 * A text or address the owner wrote stays.
 */

package com.metrolist.shared.settings

import com.metrolist.shared.discord.DiscordDefaults
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals

class MetroLoopDiscordDefaultsTest {
    private val oldLabel = "Visit Metrolist"
    private val oldUrl = "https://github.com/MetrolistGroup/Metrolist"

    @Test
    fun aFreshInstallGetsAnderDefaults() {
        val settings = Settings(MapSettings())
        assertEquals("Visit Ander", settings.discordButton2Text)
        assertEquals("https://github.com/LoopRook/Ander", settings.discordButton2Url)
    }

    @Test
    fun theOldDefaultsStoredByAnEarlierBuildBecomeAnders() {
        val map = MapSettings()
        map.putString("discordButton2Text", oldLabel)
        map.putString("discordButton2Url", oldUrl)
        val settings = Settings(map)
        assertEquals(DiscordDefaults.BUTTON2_LABEL, settings.discordButton2Text)
        assertEquals(DiscordDefaults.BUTTON2_URL, settings.discordButton2Url)
        assertEquals(DiscordDefaults.BUTTON2_LABEL, map.getString("discordButton2Text", ""))
    }

    @Test
    fun textTheOwnerWroteStays() {
        val map = MapSettings()
        map.putString("discordButton2Text", "My playlist")
        map.putString("discordButton2Url", "https://example.com/mine")
        val settings = Settings(map)
        assertEquals("My playlist", settings.discordButton2Text)
        assertEquals("https://example.com/mine", settings.discordButton2Url)
    }

    private fun backup(
        label: String,
        url: String,
    ) = PortableSettings(
        entries =
            listOf(
                PortableSetting("discordButton2Text", SettingType.STRING, label),
                PortableSetting("discordButton2Url", SettingType.STRING, url),
            ),
    )

    private fun assertRestored(
        label: String,
        url: String,
        expectedLabel: String,
        expectedUrl: String,
        restore: (Settings, PortableSettings) -> Unit,
    ) {
        val settings = Settings(MapSettings())
        restore(settings, backup(label, url))
        assertEquals(expectedLabel, settings.discordButton2Text)
        assertEquals(expectedUrl, settings.discordButton2Url)
    }

    @Test
    fun importingAnOlderBackupGetsAnderDefaults() =
        assertRestored(oldLabel, oldUrl, DiscordDefaults.BUTTON2_LABEL, DiscordDefaults.BUTTON2_URL) { s, b -> s.importBackupSettings(b) }

    @Test
    fun restoringAnOlderSnapshotGetsAnderDefaults() =
        assertRestored(oldLabel, oldUrl, DiscordDefaults.BUTTON2_LABEL, DiscordDefaults.BUTTON2_URL) { s, b ->
            s.restoreBackupSettingsSnapshot(b)
        }

    @Test
    fun aBackupKeepsTextTheOwnerWrote() =
        assertRestored("Hear my mixes", "https://example.com/a", "Hear my mixes", "https://example.com/a") { s, b ->
            s.importBackupSettings(b)
        }
}
