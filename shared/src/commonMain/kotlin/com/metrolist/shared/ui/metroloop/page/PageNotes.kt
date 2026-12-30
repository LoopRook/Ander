/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T163: what the rarely seen pages say and offer: the message where a page has nothing to show, the one button that goes
 * with it, and the colored card with the one thing that matters now. The message looks like Home's (HomeEmptyNoticeView).
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_check_connection
import com.metrolist.shared.generated.resources.metroloop_did_not_load
import com.metrolist.shared.generated.resources.metroloop_page_did_not_load
import com.metrolist.shared.generated.resources.try_again
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.InkA
import com.metrolist.shared.ui.metroloop.home.InkALight
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.readableInk
import org.jetbrains.compose.resources.stringResource

/** The now card's own color in Mural; Slate has its dark panel for it. */
private val NowBlue = Color(0xFF23394B)
private val NowButton = Color(0xFFF5F5F3)

/** The page's main button: Mural's pill in the ink, Slate's square panel that stands out from the wall. Never red. */
@Composable
fun PageButton(
    kit: PageKit,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** On Slate's white sheet the panel is dark in every theme. */
    onSheet: Boolean = false,
) {
    val look = kit.look
    val fill =
        when {
            !kit.slate -> look.ink
            look.isDark && !onSheet -> look.panel
            else -> look.panelDark
        }
    ButtonOn(kit, text, fill, onClick, modifier, enabled)
}

@Composable
private fun ButtonOn(
    kit: PageKit,
    text: String,
    fill: Color,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean = true,
) {
    val shape = if (kit.slate) RoundedCornerShape(2.dp) else CircleShape
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.5f)
            .then(if (kit.slate) Modifier.homeBPanel(kit.look, fill = fill) else Modifier.background(fill, shape))
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = kit.text(15f, readableInk(fill, InkA, InkALight), FontWeight.Bold), textAlign = TextAlign.Center)
    }
}

/** Why a page is empty and what to do about it: a title, a line and at most one button, at the page's left side. */
@Composable
fun PageMessage(
    kit: PageKit,
    title: String,
    line: String,
    modifier: Modifier = Modifier,
    button: String? = null,
    top: Dp = 20.dp,
    side: Dp = kit.headSide,
    onClick: () -> Unit = {},
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(start = side, end = side, top = top, bottom = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(
            title,
            style = kit.title(kit.big(28f), kit.look.ink, -0.04f, line = 1.1f),
            modifier = Modifier.semantics { heading() },
        )
        Text(line, style = kit.text(16f, kit.look.ink, FontWeight.Medium, 1.4f), modifier = Modifier.padding(top = 10.dp))
        if (button != null) PageButton(kit, button, onClick, Modifier.padding(top = 18.dp))
    }
}

/** A page that could not be read. [name] is what it is about, so the message says which page it was. */
@Composable
fun PageFailed(
    kit: PageKit,
    name: String?,
    modifier: Modifier = Modifier,
    top: Dp = 20.dp,
    side: Dp = kit.headSide,
    onRetry: () -> Unit,
) {
    PageMessage(
        kit = kit,
        title =
            if (name.isNullOrBlank()) {
                stringResource(Res.string.metroloop_page_did_not_load)
            } else {
                stringResource(Res.string.metroloop_did_not_load, name)
            },
        line = stringResource(Res.string.metroloop_check_connection),
        modifier = modifier,
        button = stringResource(Res.string.try_again),
        top = top,
        side = side,
        onClick = onRetry,
    )
}

/** The whole page where an artist, an album or a playlist could not be read. */
@Composable
fun FailedPage(
    look: HomeLook,
    name: String?,
    bottom: Dp,
    onBack: (() -> Unit)?,
    onRetry: () -> Unit,
) {
    val kit = rememberPageKit(look)
    PageBackground(kit) {
        PageList(kit, rememberLazyListState(), bottom) {
            onBack?.let { item(key = "top") { PageTopRow(kit, it) } }
            item(key = "failed") { PageFailed(kit, name, onRetry = onRetry) }
        }
    }
}

/** A search inside a page that found nothing: one quiet line, so the page does not jump. */
@Composable
fun PageNoMatch(
    kit: PageKit,
    text: String,
    modifier: Modifier = Modifier,
    side: Dp = kit.headSide,
) {
    Text(
        text,
        style = kit.text(15.5f, kit.look.ink),
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = side, vertical = 16.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** The colored card with what matters now: a small line, the name, a line below it and one white button. */
@Composable
fun NowCard(
    kit: PageKit,
    name: String,
    button: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    above: String? = null,
    below: String? = null,
) {
    val ink = if (kit.slate) readableInk(kit.look.panelDark, InkA, InkALight) else Color.White
    val small = kit.text(14.5f, ink, line = 1.4f)
    Column(
        modifier
            .fillMaxWidth()
            .then(
                if (kit.slate) {
                    Modifier.homeBPanel(kit.look, dark = true)
                } else {
                    Modifier.background(NowBlue, RoundedCornerShape(32.dp))
                },
            ).padding(20.dp),
    ) {
        above?.let { Text(it, style = small) }
        Text(
            name,
            style = kit.title(kit.big(if (kit.slate) 32f else 28f), ink, if (kit.slate) -0.035f else -0.025f, line = 1.15f),
            modifier = Modifier.padding(vertical = 2.dp).semantics { heading() },
        )
        below?.let { Text(it, style = small) }
        ButtonOn(kit, button, if (kit.slate) NowButton else Color.White, onClick, Modifier.padding(top = 14.dp))
    }
}

/** Text or numbers that belong together: on one of Slate's white sheets, bare on Mural's page. */
@Composable
fun PageSheetBox(
    kit: PageKit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val place =
        if (kit.slate) {
            Modifier
                .padding(horizontal = 12.dp)
                .fillMaxWidth()
                .homeBPanel(kit.look)
                .padding(16.dp)
        } else {
            Modifier.padding(horizontal = 20.dp).fillMaxWidth()
        }
    Column(modifier.then(place), content = content)
}

/** Points below each other, each behind its [marks] entry ("1.") or a dot. */
@Composable
fun PagePoints(
    kit: PageKit,
    points: List<AnnotatedString>,
    marks: List<String>? = null,
) {
    val style = kit.text(16f, kit.sheet.ink, line = 1.45f)
    points.forEachIndexed { index, point ->
        Row(Modifier.fillMaxWidth().padding(top = if (index == 0) 0.dp else 9.dp)) {
            Text(marks?.getOrNull(index) ?: "\u2022", style = style, modifier = Modifier.widthIn(min = 18.dp).padding(end = 4.dp))
            Text(point, style = style, modifier = Modifier.weight(1f))
        }
    }
}

/** Bold words with a small icon after them: Show more, Read more on Last.fm. */
@Composable
fun PageTextAction(
    kit: PageKit,
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text, style = kit.text(14.5f, kit.sheet.ink, FontWeight.Bold))
        Icon(icon, contentDescription = null, tint = kit.sheet.ink, modifier = Modifier.size(18.dp))
    }
}
