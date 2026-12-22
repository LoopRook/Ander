/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T130: "Add a song" as a round "+" ending a playlist's Shuffle / Play all row. The floating button waits until that row is gone.
 */

package com.metrolist.shared.ui.metroloop.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_a_song
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.tv.tvFocusHighlight
import org.jetbrains.compose.resources.stringResource

/**
 * The search button is laid out 48 dp wide around its 40 dp circle. The same width here puts both circles in one column in the
 * single-pane layout, where the search row is under this one; in two panes they are in different panes. The height is the row's own, so the row does not grow to the 48 dp touch size.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HeaderAddSongButton(
    onClick: () -> Unit,
    rowHeight: Dp,
) {
    Box(Modifier.width(48.dp).height(rowHeight), contentAlignment = Alignment.Center) {
        FilledTonalIconButton(
            onClick = onClick,
            modifier = Modifier.tvFocusHighlight(CircleShape),
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(MetrolistIcons.Default.Add, stringResource(Res.string.add_a_song))
        }
    }
}

/**
 * Whether any of the header's button row can be seen. All positions are window pixels. [scrolledPast] is true once a lazy list
 * has moved beyond the header item, which stops reporting positions then. A row not measured yet ([rowTop] is NaN) counts as
 * on screen, so the floating button does not flash while the page opens.
 */
internal fun isHeaderRowOnScreen(
    scrolledPast: Boolean,
    rowTop: Float,
    rowBottom: Float,
    viewTop: Float,
    viewBottom: Float,
): Boolean = !scrolledPast && (rowTop.isNaN() || (rowBottom > viewTop && rowTop < viewBottom))
