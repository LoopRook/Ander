/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T156 "Tidy doubles": songs liked twice, side by side, with a button to unlike one copy.
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)
@file:Suppress("FunctionName", "ktlint:standard:no-wildcard-imports")

package com.metrolist.shared.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.model.MusicVideoType
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.model.parseMusicVideoType
import com.metrolist.shared.state.LikedDouble
import com.metrolist.shared.state.LikedDoubles
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.utils.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource

/** The row on the Content page that opens Tidy doubles. */
@Composable
internal fun SettingsPageRegistryBuilder.likedDoublesRow(host: SharedSettingsHost) {
    if (SettingsPageId.LIKED_DOUBLES !in host.availablePages) return
    group("likedDoubles", stringResource(Res.string.liked_songs)) {
        navigation(
            id = "likedDoubles",
            title = stringResource(Res.string.metroloop_doubles_title),
            destination = SettingsPageId.LIKED_DOUBLES,
            description = stringResource(Res.string.metroloop_doubles_desc),
        )
    }
}

/**
 * Not restartable, and all state is read here, outside the page: the list arrives later, and restarting only this function
 * would add to a builder that has already been built.
 */
@Composable
@NonRestartableComposable
internal fun SettingsUiRegistryBuilder.registerLikedDoubles(host: SharedSettingsHost) {
    if (SettingsPageId.LIKED_DOUBLES !in host.availablePages) return
    var unliking by remember { mutableStateOf<SongItem?>(null) }
    // The list is only worked out once its page is open; every other settings page skips the work.
    var opened by remember { mutableStateOf(false) }
    val doubles by produceState<List<LikedDouble>?>(null, opened) {
        if (!opened) return@produceState
        LikedDoubles.checkInBackground()
        combine(SongLikeState.likedSongsFlow, LikedDoubles.linksFlow()) { songs, _ -> songs }
            .conflate()
            .map(LikedDoubles::find)
            .flowOn(Dispatchers.Default)
            .collect { value = it }
    }
    val (linked, sameName) = doubles.orEmpty().partition(LikedDouble::linked)
    val noneFound = doubles?.isEmpty() == true
    val checking = LikedDoubles.isChecking
    page(
        id = SettingsPageId.LIKED_DOUBLES,
        title = stringResource(Res.string.metroloop_doubles_title),
        subtitle = stringResource(Res.string.metroloop_doubles_desc),
        icon = MetrolistIcons.Outlined.FavoriteBorder,
        tone = SettingsTone.CYAN,
    ) {
        group(
            "doublesAbout",
            "",
            footer = stringResource(Res.string.metroloop_doubles_checking).takeIf { checking },
        ) {
            custom("doublesAbout", stringResource(Res.string.metroloop_doubles_title)) {
                LaunchedEffect(Unit) { opened = true }
                Text(
                    text =
                        stringResource(
                            if (noneFound) Res.string.metroloop_doubles_empty else Res.string.metroloop_doubles_about,
                        ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = settingsLookMetrics().rowSide, vertical = 12.dp),
                    style = settingsRowTextStyle(MaterialTheme.typography.bodyMedium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (linked.isNotEmpty()) {
            group(
                "doublesLinked",
                stringResource(Res.string.metroloop_doubles_linked),
                description = stringResource(Res.string.metroloop_doubles_linked_desc),
            ) {
                linked.forEach { double(it) { song -> unliking = song } }
            }
        }
        if (sameName.isNotEmpty()) {
            group(
                "doublesSameName",
                stringResource(Res.string.metroloop_doubles_same_name),
                description = stringResource(Res.string.metroloop_doubles_same_name_desc),
            ) {
                sameName.forEach { double(it) { song -> unliking = song } }
            }
        }
    }
    unliking?.let { song ->
        SettingsConfirmDialog(
            title = stringResource(Res.string.metroloop_doubles_confirm_title),
            message = stringResource(Res.string.metroloop_doubles_confirm, copyKind(song), song.title, song.artistLine()),
            confirmLabel = stringResource(Res.string.unlike),
            onConfirm = { val _ = SongLikeState.removeLike(song.id) },
            onDismiss = { unliking = null },
        )
    }
}

private fun SongItem.artistLine(): String = artists.joinToString { it.name }

private fun SettingsGroupRegistryBuilder.double(
    double: LikedDouble,
    onUnlike: (SongItem) -> Unit,
) = custom(
    id = "double:${double.copies.joinToString(":", transform = SongItem::id)}",
    title = double.copies.first().title,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = settingsLookMetrics().rowSide, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        double.copies.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { song ->
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(2.dp)) { Copy(song, onUnlike) }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** One liked copy: its picture, what it is, its name, artist and length, and the button that asks to unlike it. */
@Composable
private fun ColumnScope.Copy(
    song: SongItem,
    onUnlike: (SongItem) -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val small = settingsRowTextStyle(MaterialTheme.typography.bodyMedium)
    val kind = copyKind(song)
    AsyncImage(
        url = song.displayThumbnailUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(if (LocalSettingsLook.current == null) RoundedCornerShape(12.dp) else settingsCoverShape()),
    )
    Text(
        listOfNotNull(kind, song.duration?.takeIf { it > 0 }?.let { formatDuration(it * 1_000) }).joinToString(", "),
        Modifier.padding(top = 6.dp),
        style = small,
        color = muted,
    )
    Text(song.title, style = settingsRowTitleStyle(MaterialTheme.typography.bodyLarge), maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(song.artistLine(), style = small, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.weight(1f))
    val spoken = stringResource(Res.string.metroloop_doubles_unlike_spoken, kind, song.title)
    OutlinedButton(
        onClick = { onUnlike(song) },
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .heightIn(min = 48.dp)
                .semantics { contentDescription = spoken },
        shape = settingsShape(CircleShape),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    ) {
        Text(stringResource(Res.string.unlike), maxLines = 1)
    }
}

@Composable
private fun copyKind(song: SongItem): String =
    stringResource(
        when {
            song.isVideoSong -> Res.string.metroloop_doubles_video
            parseMusicVideoType(song.musicVideoType) == MusicVideoType.ATV -> Res.string.metroloop_doubles_album_version
            else -> Res.string.song
        },
    )
