/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T163: what Library says in Mural and Slate when a search finds nothing or the library could not be read. In Slate both
 * stand on the white sheet, so they take its inks.
 */

package com.metrolist.shared.ui.metroloop.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.library
import com.metrolist.shared.generated.resources.metroloop_no_match
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.page.PageFailed
import com.metrolist.shared.ui.metroloop.page.PageKit
import com.metrolist.shared.ui.metroloop.page.PageNoMatch
import com.metrolist.shared.ui.metroloop.page.rememberPageKit
import org.jetbrains.compose.resources.stringResource

@Composable
private fun listKit(look: HomeLook): PageKit =
    rememberPageKit(remember(look) { if (look.style == HomeStyle.HOME_B) look.onSheet() else look })

@Composable
internal fun LibraryNoMatch(
    look: HomeLook,
    query: String,
) {
    PageNoMatch(listKit(look), stringResource(Res.string.metroloop_no_match, query.trim()), side = 0.dp)
}

/** One quiet line where a part of Library has nothing in it. */
@Composable
fun LibraryNote(
    look: HomeLook,
    text: String,
) {
    PageNoMatch(listKit(look), text, side = libraryLabelSide())
}

@Composable
internal fun LibraryFailed(
    look: HomeLook,
    onRetry: (() -> Unit)?,
) {
    PageFailed(listKit(look), stringResource(Res.string.library), side = 0.dp, onRetry = onRetry ?: {})
}
