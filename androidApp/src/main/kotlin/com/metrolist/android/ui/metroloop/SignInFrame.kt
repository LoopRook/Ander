/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T163: Sign in and Switch channel in Mural and Slate. Only the top row is the app's; the page below it is Google's, in a
 * frame of the style's shape.
 */

package com.metrolist.android.ui.metroloop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_page_did_not_load
import com.metrolist.shared.generated.resources.try_again
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.library.libraryTopPadding
import com.metrolist.shared.ui.metroloop.page.PageBackButton
import com.metrolist.shared.ui.metroloop.page.PageKit
import com.metrolist.shared.ui.metroloop.page.PageMessage
import com.metrolist.shared.ui.metroloop.page.PagePill
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SignInTopRow(
    kit: PageKit,
    title: String,
    onBack: () -> Unit,
    /** Shown while Google's page may never say that it is done. */
    finish: String?,
    finishEnabled: Boolean,
    onFinish: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = libraryTopPadding())
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PageBackButton(kit, onBack)
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = kit.title(kit.big(if (kit.slate) 24f else 22f), kit.look.ink, -0.02f, line = 1.3f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        finish?.let { PagePill(kit, it, onFinish, enabled = finishEnabled) }
    }
}

@Composable
internal fun Modifier.signInFrame(kit: PageKit): Modifier {
    val shape = RoundedCornerShape(if (kit.slate) 2.dp else 32.dp)
    return padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp)
        .then(if (kit.slate) Modifier.homeBPanel(kit.look) else Modifier.background(kit.look.panel, shape))
        .clip(shape)
}

@Composable
internal fun SignInFailed(
    kit: PageKit,
    error: String,
    onRetry: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(kit.look.background)) {
        PageMessage(
            kit = kit,
            title = stringResource(Res.string.metroloop_page_did_not_load),
            line = error,
            button = stringResource(Res.string.try_again),
            side = 20.dp,
            onClick = onRetry,
        )
    }
}
