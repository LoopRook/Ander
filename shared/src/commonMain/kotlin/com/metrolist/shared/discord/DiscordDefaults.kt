package com.metrolist.shared.discord

import com.metrolist.shared.BuildConfig

expect val platformOs: String

fun resolveDiscordButtonLabel(
    configured: String,
    default: String,
    localized: String,
): String = if (configured.isEmpty() || configured == default) localized else configured

object DiscordDefaults {
    const val YOUTUBE_WATCH_URL = "https://music.youtube.com/watch?v="

    const val BUTTON1_LABEL = "Listen on YouTube Music"
    const val BUTTON1_URL_TEMPLATE = "{song.url}"

    const val BUTTON2_LABEL = "Visit Ander"
    private const val PROJECT_URL = "https://github.com/LoopRook/Ander"
    const val BUTTON2_URL = PROJECT_URL

    // What earlier builds stored as the default; see currentDiscordButton2Text.
    const val LEGACY_BUTTON2_LABEL = "Visit Metrolist"
    const val LEGACY_BUTTON2_URL = "https://github.com/MetrolistGroup/Metrolist"

    const val STATE_TEMPLATE = "{artist.name}"
    const val DETAILS_TEMPLATE = "{song.name}"
    const val ALBUM_TEMPLATE = "{album.name}"

    internal const val DISCORD_APP_ID = "1447278780795064401"
    internal const val API = "https://discord.com/api/v10"
    internal val userAgent = "DiscordBot ($PROJECT_URL, ${BuildConfig.APP_VERSION})"

    const val DISCORD_OAUTH_AUTHORIZE = "https://discord.com/oauth2/authorize"
    const val DISCORD_OAUTH_TOKEN = "$API/oauth2/token"
    const val DISCORD_REDIRECT_URI = "metrolist-auth://discord/callback"

    const val DISCORD_SCOPES = "openid sdk.social_layer_presence"
}

/** The Discord button's old default text becomes Ander's; a text the owner wrote stays. */
fun currentDiscordButton2Text(stored: String): String =
    if (stored ==
        DiscordDefaults.LEGACY_BUTTON2_LABEL
    ) {
        DiscordDefaults.BUTTON2_LABEL
    } else {
        stored
    }

/** The Discord button's old default address becomes Ander's; an address the owner wrote stays. */
fun currentDiscordButton2Url(stored: String): String =
    if (stored ==
        DiscordDefaults.LEGACY_BUTTON2_URL
    ) {
        DiscordDefaults.BUTTON2_URL
    } else {
        stored
    }
