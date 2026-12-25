/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T106: the one list of which setting sits on which page. To move a row, move its id here.
 */

@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.metrolist.shared.ui.settings

import androidx.compose.runtime.Composable
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.MetroLoopDevice
import com.metrolist.shared.settings.MetroLoopOverriddenRow
import com.metrolist.shared.settings.MetroLoopStyleOptions
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.isOverriddenByMetroLoop
import com.metrolist.shared.settings.metroLoopStyleOptions
import com.metrolist.shared.ui.icons.*
import com.metrolist.shared.ui.metroloop.home.LocalAnderHomeSideways
import com.metrolist.shared.ui.metroloop.home.LocalAnderHomeUpright
import com.metrolist.shared.ui.metroloop.home.LocalHomeLook
import org.jetbrains.compose.resources.stringResource

/** T138: it takes the side rail away, and Mural's and Slate's sideways Home with it, so there it still does something. */
private const val KEEP_BOTTOM_BAR = "forceBottomNavBar"

/** What Mural's and Slate's own bar replaces on an upright phone; sideways all but [KEEP_BOTTOM_BAR]. */
private val metrolistBarRows =
    listOf("slimNavigation", "floatingNavigation", KEEP_BOTTOM_BAR, "miniPlayerType", "miniPlayerBackground")

/**
 * MetroLoop: T123 Metrolist's player rows that a row lock can hand to the Ander player, by row id. The player background is not
 * here: the Ander player's buttons still read it (playerControlBlend), so it stays even when locked.
 */
private val playerRowsAnderReplaces =
    mapOf(
        "playerThumbnailStyle" to MetroLoopOverriddenRow.PLAYER_THUMBNAIL_STYLE,
        "playerType" to MetroLoopOverriddenRow.PLAYER_TYPE,
        // T128: Ander's layout draws its own top bar, whose collapse arrow always shows, so this switch does nothing there.
        "showPlayerCollapseButton" to MetroLoopOverriddenRow.PLAYER_TYPE,
        "playerActionsAtBottom" to MetroLoopOverriddenRow.PLAYER_ACTIONS_AT_BOTTOM,
        "immersivePlayer" to MetroLoopOverriddenRow.IMMERSIVE_PLAYER,
        "roundedPlayButton" to MetroLoopOverriddenRow.ROUNDED_PLAY_BUTTON,
        "sliderStyle" to MetroLoopOverriddenRow.SLIDER_STYLE,
        "sliderThickness" to MetroLoopOverriddenRow.SLIDER_THICKNESS,
    )

/** MetroLoop: T123 rows and whole groups left out of Settings. */
internal data class HiddenSettings(
    val rows: Set<String> = emptySet(),
    val groups: Set<String> = emptySet(),
)

/**
 * MetroLoop: T123 what does nothing while Mural or Slate is on screen ([ourHomeOnScreen]: chosen, and the app draws it here, see
 * [com.metrolist.shared.ui.metroloop.home.anderHomeUpright] and, for [sideways],
 * [com.metrolist.shared.ui.metroloop.home.anderHomeSideways]), so it is left out:
 * the classic Home's sections, the classic bar and its Expressive mini player, and each classic player row the Ander
 * player stands in for right now (the same rule that greys it out, [isOverriddenByMetroLoop]). A player row the Ander
 * player does not replace still works and stays. T138: on a phone held [sideways] the Ander player draws only in a window with
 * room for two columns ([device]), so in a smaller one the player rows stay; the row that keeps the bottom bar always does.
 * On a tablet or with the Classic look everything shows.
 */
internal fun hiddenWithOurHome(
    ourHomeOnScreen: Boolean,
    player: MetroLoopStyleOptions,
    sideways: Boolean = false,
    device: MetroLoopDevice = MetroLoopDevice.PhonePortrait,
): HiddenSettings {
    if (!ourHomeOnScreen) return HiddenSettings()
    val replacedPlayerRows = playerRowsAnderReplaces.filterValues { isOverriddenByMetroLoop(it, player, device = device) }.keys
    val barRows = if (sideways) metrolistBarRows - KEEP_BOTTOM_BAR else metrolistBarRows
    return HiddenSettings(
        rows = barRows.toSet() + replacedPlayerRows,
        groups = setOf("homeSections", "expressiveControls"),
    )
}

/** Android only, like the home styles: the other platforms keep Metrolist's pages. */
@Composable
internal fun SettingsUiRegistry.sortedForAnder(platform: SettingsPlatform): SettingsUiRegistry {
    if (!homeSettingsShown(platform)) return this
    val drawn = ourHomeIsDrawn(platform)
    val sideways = LocalAnderHomeSideways.current
    val device = if (sideways) metroLoopDevice() else MetroLoopDevice.PhonePortrait
    val hidden = hiddenWithOurHome(drawn, Settings.shared.metroLoopStyleOptions(), sideways, device)
    // MetroLoop: T133 on tablets the classic Home and bar are drawn, but in the style's colors: their rows stay, while the
    // classic look's page, which no longer colors the app there, keeps its low place and its note.
    val metrolistColors = !drawn && LocalHomeLook.current == null
    return arranged(anderSettingsLayout(metrolistHome = !drawn, metrolistColors = metrolistColors, hidden = hidden, sideways = sideways))
}

/**
 * MetroLoop: T131 Mural or Slate is chosen and the app draws it here, by the app's own rule
 * ([com.metrolist.shared.ui.metroloop.home.anderHomeUpright], and T138 for a phone held sideways
 * [com.metrolist.shared.ui.metroloop.home.anderHomeSideways]). On a tablet (also in split screen), in desk mode or on a TV the
 * classic screens are drawn: every row stays and Metrolist's look leads. Page order, hidden rows and bar-only rows all ask this.
 */
@Composable
internal fun ourHomeIsDrawn(platform: SettingsPlatform): Boolean =
    homeSettingsShown(platform) &&
        (LocalAnderHomeUpright.current || LocalAnderHomeSideways.current) &&
        Settings.shared.metroLoopHomeStyle != HomeStyle.METROLIST

/**
 * With [metrolistHome], Metrolist's Home and bar are on screen and their rows stand with the others. With [metrolistColors] its theme
 * settings colour the whole app, so their page leads; otherwise it sits near the bottom with a note. T138: [sideways] the row that
 * keeps the bottom bar still works beside our Home, so it stands with the tabs and not with what our bar replaces.
 */
@Composable
internal fun anderSettingsLayout(
    metrolistHome: Boolean,
    metrolistColors: Boolean = metrolistHome,
    hidden: HiddenSettings = HiddenSettings(),
    sideways: Boolean = false,
): SettingsLayout {
    val replacedBarRows =
        when {
            metrolistHome -> emptyList()
            sideways -> metrolistBarRows - KEEP_BOTTOM_BAR
            else -> metrolistBarRows
        }
    val more = stringResource(Res.string.metroloop_settings_more)
    val appearance = stringResource(Res.string.appearance_title)
    val home =
        SettingsLayoutPage(
            id = SettingsPageId.ANDER_HOME,
            title = stringResource(Res.string.home),
            subtitle = stringResource(Res.string.metroloop_settings_home_desc),
            icon = MetrolistIcons.Outlined.Home,
            tone = SettingsTone.ORANGE,
            searchTerms = listOf(appearance),
            sections =
                listOf(
                    SettingsSection(
                        "homeLook",
                        stringResource(Res.string.metroloop_settings_look),
                        listOf(
                            "metroloopHomeStyle",
                            "metroloopHomeThemeA",
                            "metroloopHomeTintFollowsA",
                            "metroloopHomeBackgroundA",
                            "metroloopHomeBackgroundAPicker",
                            "metroloopHomeLetteringA",
                            "metroloopHomeLetteringColorA",
                            "metroloopHomeLetteringColorAPicker",
                            "metroloopHomeThemeB",
                            "metroloopHomeWallB",
                            "metroloopHomeWallBPicker",
                            "metroloopHomeAccentB",
                            "metroloopHomeAccentBPicker",
                        ),
                    ),
                    SettingsSection(
                        "homePage",
                        stringResource(Res.string.metroloop_settings_on_the_page),
                        listOf(
                            "metroloopClipLength",
                            "metroloopHomePodcastsA",
                            "metroloopHomeTopButtonsB",
                            "metroloopHomeMixLookB",
                            "metroloopHomeCubeSidesB",
                            "metroloopHomePicksTest",
                        ),
                        groups = setOf("metroloopHome"),
                        links = listOf(SettingsPageId.ANDER_HOME_SECTIONS),
                    ),
                    SettingsSection(
                        "homeBar",
                        stringResource(Res.string.metroloop_settings_bottom_bar),
                        listOf(
                            "metroloopHomeBarShape",
                            "metroloopHomeBarMaterialA",
                            "metroloopHomeBarMaterialB",
                            "metroloopHomeBarNames",
                            "metroloopHomeOpenedTabs",
                        ),
                    ),
                    SettingsSection("homeMore", more, links = listOf(SettingsPageId.ANDER_HOME_SHOWS, SettingsPageId.ANDER_HOME_TABS)),
                ),
        )
    val shows =
        SettingsLayoutPage(
            id = SettingsPageId.ANDER_HOME_SHOWS,
            title = stringResource(Res.string.metroloop_settings_shows),
            subtitle = stringResource(Res.string.metroloop_settings_shows_desc),
            icon = MetrolistIcons.Outlined.Podcasts,
            tone = SettingsTone.ORANGE,
            sections =
                listOf(
                    SettingsSection(
                        "shows",
                        "",
                        listOf("metroloopHomeShowsLookA", "metroloopHomeNewDays", "metroloopHomePlayButtonsA", "metroloopHomeChipTintA"),
                    ),
                ),
        )
    val sections =
        SettingsLayoutPage(
            id = SettingsPageId.ANDER_HOME_SECTIONS,
            title = stringResource(Res.string.settings_home_sections),
            subtitle = stringResource(Res.string.metroloop_settings_sections_desc),
            icon = MetrolistIcons.Outlined.Home,
            tone = SettingsTone.ORANGE,
            sections = listOf(SettingsSection("sections", "", groups = setOf("homeSections"))),
        )
    val tabs =
        SettingsLayoutPage(
            id = SettingsPageId.ANDER_HOME_TABS,
            title = stringResource(Res.string.metroloop_settings_tabs),
            subtitle = stringResource(Res.string.metroloop_settings_tabs_desc),
            icon = MetrolistIcons.Outlined.Home,
            tone = SettingsTone.ORANGE,
            sections =
                listOf(
                    SettingsSection(
                        "tabs",
                        "",
                        listOf(
                            "defaultOpenTab",
                            "showHomeTab",
                            "showSearchTab",
                            "showLibraryTab",
                            "voiceSearch",
                            "floatingTopBar",
                        ) + (metrolistBarRows - replacedBarRows.toSet()),
                        groups = setOf("tabs"),
                    ),
                ),
        )
    val player =
        SettingsLayoutPage(
            id = SettingsPageId.ANDER_PLAYER,
            title = stringResource(Res.string.appearance_player),
            subtitle = stringResource(Res.string.metroloop_settings_player_desc),
            icon = MetrolistIcons.Outlined.MusicNote,
            tone = SettingsTone.ORANGE,
            searchTerms = listOf(appearance),
            sections =
                listOf(
                    SettingsSection(
                        "playerStyleAnder",
                        stringResource(Res.string.metroloop_settings_style),
                        listOf("metroloopPlayerStyle", "metroloopPlayerLayout", "metroloopImmersiveArtwork", "metroloopRestingPoster"),
                        groups = setOf("metroloopStyle", "metroloopLayout"),
                    ),
                    SettingsSection(
                        "playerBackgroundAnder",
                        stringResource(Res.string.metroloop_group_background),
                        listOf("metroloopLiveBackground", "metroloopLiveBackgroundLook", "metroloopMovingBackground"),
                        groups = setOf("metroloopBackground"),
                    ),
                    SettingsSection(
                        "playerMotionAnder",
                        stringResource(Res.string.metroloop_group_motion),
                        listOf("metroloopSongTransition", "metroloopPlayerMorph", "metroloopPressSquish", "metroloopTextBlurIn"),
                        groups = setOf("metroloopMotion"),
                    ),
                    SettingsSection(
                        "playerProgressAnder",
                        stringResource(Res.string.metroloop_group_progress_bar),
                        listOf("metroloopProgressBar"),
                        groups = setOf("metroloopProgressBar"),
                    ),
                    SettingsSection(
                        "playerMore",
                        more,
                        listOf("miniPlayerStyle", "playerArtwork", "playerStyle"),
                        groups = setOf("playerAppearance"),
                        links = listOf(SettingsPageId.ANDER_SWIPES),
                    ),
                ),
        )
    val swipes =
        SettingsLayoutPage(
            id = SettingsPageId.ANDER_SWIPES,
            title = stringResource(Res.string.metroloop_settings_swipes),
            subtitle = stringResource(Res.string.metroloop_settings_swipes_desc),
            icon = MetrolistIcons.Outlined.MusicNote,
            tone = SettingsTone.ORANGE,
            sections =
                listOf(
                    SettingsSection(
                        "swipes",
                        "",
                        listOf(
                            "swipeThumbnail",
                            "swipeSensitivity",
                            "swipeToSong",
                            "swipeToRemoveSong",
                            "swipeToRemoveFromQueue",
                            "haptics",
                        ),
                        groups = setOf("gestures", "misc"),
                    ),
                ),
        )
    val text =
        SettingsLayoutPage(
            id = SettingsPageId.ANDER_TEXT,
            title = stringResource(Res.string.metroloop_settings_text),
            subtitle = stringResource(Res.string.metroloop_settings_text_desc),
            icon = MetrolistIcons.Outlined.Tune,
            tone = SettingsTone.ORANGE,
            searchTerms = listOf(appearance),
            sections =
                listOf(
                    SettingsSection(
                        "text",
                        stringResource(Res.string.metroloop_settings_text_group),
                        listOf("fonts", "multilineSongTitles"),
                    ),
                    SettingsSection(
                        "display",
                        stringResource(Res.string.metroloop_settings_display_group),
                        listOf("densityScaleFactor", "enableLandscapeScaling", "libraryGridColumns", "appIcon"),
                    ),
                ),
        )
    val theme =
        SettingsLayoutPage(
            // Metrolist's own page id, so a link to its Appearance page still opens one
            id = SettingsPageId.APPEARANCE,
            title = stringResource(Res.string.metroloop_settings_theme),
            subtitle =
                stringResource(
                    if (metrolistColors) Res.string.metroloop_settings_theme_desc_all else Res.string.metroloop_settings_theme_desc,
                ),
            icon = MetrolistIcons.Outlined.Palette,
            tone = SettingsTone.ORANGE,
            searchTerms = listOf(appearance),
            sections =
                listOf(
                    SettingsSection(
                        "theme",
                        stringResource(Res.string.appearance_theme),
                        listOf("themeMode", "materialYou", "themeColor", "dynamicTheme", "paletteStyle"),
                        groups = setOf("theme"),
                        description = if (metrolistColors) null else stringResource(Res.string.metroloop_settings_theme_note),
                    ),
                ) +
                    if (metrolistHome) {
                        emptyList()
                    } else {
                        // our bar stands in for these, so beside our own rows they would look broken
                        listOf(
                            SettingsSection(
                                "replacedBar",
                                stringResource(Res.string.metroloop_settings_metrolist_bar),
                                replacedBarRows,
                                description = stringResource(Res.string.metroloop_settings_metrolist_bar_note),
                            ),
                            SettingsSection(
                                "replacedMiniPlayer",
                                stringResource(Res.string.metroloop_settings_metrolist_mini),
                                groups = setOf("expressiveControls"),
                            ),
                        )
                    },
        )
    val look = listOf(SettingsPageId.ANDER_HOME, SettingsPageId.ANDER_PLAYER, SettingsPageId.LYRICS, SettingsPageId.ANDER_TEXT)
    val app =
        listOf(
            SettingsPageId.UPDATES,
            SettingsPageId.ANDROID_AUTO,
            SettingsPageId.SUPPORTED_LINKS,
            SettingsPageId.APPEARANCE,
            SettingsPageId.ABOUT,
            SettingsPageId.DEVTOOLS,
        )
    return SettingsLayout(
        pages = listOf(home, shows, sections, tabs, player, swipes, text, theme),
        rest = SettingsPageId.ANDER_TEXT to "display",
        pulled = replacedBarRows.toSet(),
        pulledGroups = if (metrolistHome) emptySet() else setOf("expressiveControls"),
        hidden = hidden, // MetroLoop: T123
        joining = mapOf("playVideosInMiniPlayer" to (SettingsPageId.MINI_PLAYER_STYLE to "style")),
        words =
            mapOf(
                SettingsPageId.PLAYER to
                    SettingsPageWords(
                        stringResource(Res.string.metroloop_settings_sound),
                        stringResource(Res.string.metroloop_settings_sound_desc),
                    ),
                SettingsPageId.PLAYER_STYLE to
                    SettingsPageWords(
                        stringResource(Res.string.metroloop_settings_buttons),
                        stringResource(Res.string.metroloop_settings_buttons_desc),
                    ),
                SettingsPageId.CONTENT_HOME to
                    SettingsPageWords(
                        stringResource(Res.string.appearance_auto_playlists),
                        stringResource(Res.string.metroloop_settings_auto_playlists_desc),
                    ),
            ),
        front =
            listOf(
                SettingsRootGroupRegistration(
                    stringResource(Res.string.metroloop_settings_look),
                    if (metrolistColors) listOf(SettingsPageId.APPEARANCE) + look else look,
                ),
                SettingsRootGroupRegistration(
                    stringResource(Res.string.metroloop_settings_listening),
                    listOf(SettingsPageId.PLAYER, SettingsPageId.CONTENT),
                ),
                SettingsRootGroupRegistration(
                    stringResource(Res.string.metroloop_settings_data),
                    listOf(SettingsPageId.PRIVACY, SettingsPageId.STORAGE, SettingsPageId.BACKUP_RESTORE),
                ),
                SettingsRootGroupRegistration(
                    stringResource(Res.string.metroloop_settings_app),
                    if (metrolistColors) app - SettingsPageId.APPEARANCE else app,
                ),
            ),
        merged =
            listOf(
                SettingsMergedGroups(
                    SettingsPageId.PLAYER_STYLE,
                    listOf("background", "progress"),
                    stringResource(Res.string.metroloop_settings_buttons_plain),
                ),
            ),
    )
}
