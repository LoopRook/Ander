/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T108: one thing in the Library in Mural and Slate, as a cover with its name under it or as a row.
 */

package com.metrolist.shared.ui.metroloop.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.filter_downloaded
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.Artwork
import com.metrolist.shared.ui.icons.SongStatusIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** What one cell shows. */
internal class LibraryCellContent(
    val title: String,
    val subtitle: String,
    val thumbnail: String?,
    val cover: DrawableResource?,
    val localArtwork: List<String>?,
    val aspectRatio: Float,
    val isArtist: Boolean,
    val isPlaylist: Boolean,
    val isDownloaded: Boolean,
    val isCurrent: Boolean,
    val isPlaying: Boolean,
)

@Composable
internal fun LibraryCell(
    look: HomeLook,
    content: LibraryCellContent,
    isGridView: Boolean,
    artworkModifier: Modifier,
    reorderHandle: (@Composable (Modifier) -> Unit)?,
) {
    if (isGridView) {
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                CellCover(look, content, Modifier.fillMaxWidth().aspectRatio(content.aspectRatio).then(artworkModifier), big = true)
                if (content.isDownloaded) DownloadedMark(look, Modifier.align(Alignment.TopEnd).padding(6.dp))
                reorderHandle?.invoke(Modifier.align(Alignment.TopStart))
            }
            CellText(content, Modifier.padding(top = 7.dp), titleSize = 14f)
        }
    } else {
        Row(Modifier.fillMaxWidth().heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                CellCover(look, content, Modifier.fillMaxWidth().aspectRatio(content.aspectRatio).then(artworkModifier), big = false)
            }
            CellText(content, Modifier.weight(1f).padding(start = 14.dp, end = 4.dp), titleSize = 15.5f)
            if (content.isDownloaded) DownloadedMark(look, Modifier.padding(horizontal = 8.dp))
            reorderHandle?.invoke(Modifier)
        }
    }
}

@Composable
private fun CellCover(
    look: HomeLook,
    content: LibraryCellContent,
    modifier: Modifier,
    big: Boolean,
) {
    val radius = if (big) 16.dp else 15.dp
    Artwork(
        thumbnail = content.thumbnail,
        icon = null,
        modifier = modifier,
        iconSize = 24.dp,
        cornerRadius = radius,
        shape = libraryCoverShape(look, content.isArtist, radius),
        cover = content.cover,
        localArtwork = content.localArtwork,
        isPlaylistArtwork = content.isPlaylist,
        isCurrent = content.isCurrent,
        isPlaying = content.isPlaying,
    )
}

@Composable
private fun CellText(
    content: LibraryCellContent,
    modifier: Modifier,
    titleSize: Float,
) {
    Column(modifier) {
        Text(
            content.title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = titleSize.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (content.subtitle.isNotEmpty()) {
            Text(
                content.subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A small mark that reads on any cover. */
@Composable
private fun DownloadedMark(
    look: HomeLook,
    modifier: Modifier,
) {
    Box(
        modifier
            .background(MaterialTheme.colorScheme.surface, if (look.style == HomeStyle.HOME_B) RectangleShape else CircleShape)
            .padding(3.dp),
    ) {
        Icon(
            SongStatusIcons.Downloaded,
            contentDescription = stringResource(Res.string.filter_downloaded),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp),
        )
    }
}
