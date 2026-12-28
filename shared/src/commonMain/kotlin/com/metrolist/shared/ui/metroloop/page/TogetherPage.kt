/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: Listen Together in Mural and Slate. The first page asks one question: start a room or join one. In a room its code
 * is the title, and the people stand under it.
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.edit
import com.metrolist.shared.generated.resources.listen_together
import com.metrolist.shared.generated.resources.listen_together_host_action
import com.metrolist.shared.generated.resources.listen_together_join_tab
import com.metrolist.shared.generated.resources.metroloop_page_room_ask
import com.metrolist.shared.generated.resources.metroloop_page_room_join
import com.metrolist.shared.generated.resources.metroloop_page_room_start
import com.metrolist.shared.generated.resources.metroloop_page_set_name
import com.metrolist.shared.generated.resources.metroloop_page_you_are
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import org.jetbrains.compose.resources.stringResource

/** Mural's card with a question, white on dark blue in both light and dark. */
private val AskBlue = Color(0xFF23394B)
private val AskPiece = Color(0x24FFFFFF)
private val AskInk = Color(0xFF141416)

/** The first page: who you are, and the question. [content] is what the chosen answer needs, on the card or Slate's sheet. */
@Composable
internal fun TogetherQuestion(
    kit: PageKit,
    name: String,
    onName: () -> Unit,
    join: Boolean,
    onJoin: (Boolean) -> Unit,
    onDoubleTapTitle: (() -> Unit)?,
    content: @Composable (PageKit) -> Unit,
) {
    Column {
        PageTitle(
            kit,
            stringResource(Res.string.listen_together),
            if (onDoubleTapTitle != null) {
                Modifier.pointerInput(onDoubleTapTitle) { detectTapGestures(onDoubleTap = { onDoubleTapTitle() }) }
            } else {
                Modifier
            },
        )
        Row(
            Modifier
                .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.edit), onClick = onName)
                .heightIn(min = 48.dp)
                .padding(start = kit.headSide, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                if (name.isBlank()) {
                    stringResource(Res.string.metroloop_page_set_name)
                } else {
                    stringResource(Res.string.metroloop_page_you_are, name)
                },
                style = kit.text(15f, kit.look.ink),
            )
            Icon(MetrolistIcons.Outlined.Edit, contentDescription = null, tint = kit.look.ink, modifier = Modifier.size(18.dp))
        }
        if (kit.slate) SlateQuestion(kit, join, onJoin, content) else MuralQuestion(kit, join, onJoin, content)
    }
}

@Composable
private fun MuralQuestion(
    kit: PageKit,
    join: Boolean,
    onJoin: (Boolean) -> Unit,
    content: @Composable (PageKit) -> Unit,
) {
    val look = kit.look
    val card =
        PageKit(
            look.copy(ink = Color.White, inkSoft = Color.White, background = AskBlue, backgroundTop = AskBlue, panel = AskBlue),
            kit,
        )
    Column(
        Modifier
            .padding(
                start = 12.dp,
                end = 12.dp,
                top = 8.dp,
            ).fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(AskBlue)
            .padding(20.dp),
    ) {
        Text(
            stringResource(Res.string.metroloop_page_room_ask),
            Modifier.semantics { heading() },
            style = kit.title(kit.big(28f), Color.White, -0.025f, line = 1.15f),
        )
        Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to Res.string.listen_together_host_action, true to Res.string.listen_together_join_tab).forEach { (joins, label) ->
                val on = joins == join
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (on) Color.White else AskPiece)
                        .selectable(on, role = Role.RadioButton) { onJoin(joins) }
                        .heightIn(min = 72.dp)
                        .padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(label), style = kit.text(16f, if (on) AskInk else Color.White, FontWeight.Bold)) }
            }
        }
        PageColors(card) { content(card) }
    }
}

/** Two panels, the chosen one dark, larger and in front, and the rest on a sheet under them. */
@Composable
private fun SlateQuestion(
    kit: PageKit,
    join: Boolean,
    onJoin: (Boolean) -> Unit,
    content: @Composable (PageKit) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 8.dp).height(150.dp)) {
        val large = (maxWidth - 24.dp) * 0.53f
        val small = maxWidth - 32.dp - large + 12.dp
        listOf(false, true).forEach { joins ->
            val on = joins == join
            val inks = if (on) kit.onDarkPanel() else kit.sheet
            val width = if (on) large else small
            Column(
                Modifier
                    .zIndex(if (on) 1f else 0f)
                    .offset(
                        x =
                            when {
                                joins && on -> maxWidth - 12.dp - width
                                joins -> maxWidth - 20.dp - width
                                on -> 12.dp
                                else -> 20.dp
                            },
                        y = if (on) 0.dp else 14.dp,
                    ).width(width)
                    .height(if (on) 140.dp else 122.dp)
                    .homeBPanel(kit.look, dark = on)
                    .selectable(on, role = Role.RadioButton) { onJoin(joins) }
                    .padding(start = if (joins && !on) 28.dp else 16.dp, top = 14.dp, end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PanelTitle(
                    kit,
                    stringResource(if (joins) Res.string.listen_together_join_tab else Res.string.listen_together_host_action),
                    if (on) 38f else 32f,
                    inks.ink,
                    maxLines = 1,
                )
                Text(
                    stringResource(if (joins) Res.string.metroloop_page_room_join else Res.string.metroloop_page_room_start),
                    style = kit.text(13.5f, inks.inkSoft),
                )
            }
        }
    }
    Column(
        Modifier
            .padding(start = 12.dp, end = 12.dp, top = 8.dp)
            .fillMaxWidth()
            .homeBPanel(kit.look)
            .padding(16.dp),
    ) {
        PageColors(kit, sheet = true) { content(kit) }
    }
}

/** The boxes for a room's code: their fill and shape on the question's card. */
internal fun PageKit.codeBox() =
    if (slate) {
        sheet.ink.copy(alpha = 0.09f) to RoundedCornerShape(2.dp)
    } else {
        AskPiece to
            RoundedCornerShape(16.dp)
    }

/** Shares the room's link; [onHold] shares the other kind of link. */
@Composable
internal fun TogetherShare(
    kit: PageKit,
    label: String,
    onClick: () -> Unit,
    onHold: () -> Unit,
) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).combinedClickable(role = Role.Button, onLongClick = onHold, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(MetrolistIcons.Outlined.Share, contentDescription = label, tint = kit.look.ink, modifier = Modifier.size(24.dp)) }
}
