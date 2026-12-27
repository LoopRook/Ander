/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: the pieces the opened pages of Mural and Slate are built from: the round or plain top buttons, the page title, the
 * lead (Mural's picture card, Slate's large panel), rows, three covers side by side, and the page's own buttons.
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.playlist_direction_ascending
import com.metrolist.shared.generated.resources.playlist_direction_descending
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.ui.components.AiBadge
import com.metrolist.shared.ui.components.LikedBadge
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.menuAnchorSemantics
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.ExpressiveSelectionMenu
import com.metrolist.shared.ui.menu.trackPressPosition
import com.metrolist.shared.ui.metroloop.PressWaits
import com.metrolist.shared.ui.metroloop.home.LocalHomeLook
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.b.splitsAWord
import com.metrolist.shared.ui.metroloop.home.fadeUnderClock
import com.metrolist.shared.ui.metroloop.home.readableInk
import com.metrolist.shared.ui.metroloop.home.scrolledPx
import com.metrolist.shared.ui.metroloop.library.libraryBackground
import com.metrolist.shared.ui.metroloop.library.libraryTopPadding
import com.metrolist.shared.ui.metroloop.movesWhileWaiting
import com.metrolist.shared.ui.navigation.navigationPopupSource
import org.jetbrains.compose.resources.stringResource

private val OnPicture = Color.White
private val InkOnWhite = Color(0xFF141416)

/** Where a row's content starts: 20 from the screen in Mural, 16 inside Slate's sheet. */
val PageKit.side: Dp get() = if (slate) 28.dp else 20.dp

/** Where headings and lines on the page itself start. */
val PageKit.headSide: Dp get() = if (slate) 28.dp else 20.dp

internal val PageKit.pieceShape: Shape get() = if (slate) RoundedCornerShape(2.dp) else CircleShape

internal fun PageKit.coverShape(radius: Dp = 15.dp): Shape = if (slate) RectangleShape else RoundedCornerShape(radius)

/** The page: its background, one list that fades out under the clock, and Slate's sheets behind the long lists. */
@Composable
fun PageList(
    kit: PageKit,
    state: LazyListState,
    bottom: Dp,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    LazyColumn(
        state = state,
        modifier = modifier.fillMaxSize().fadeUnderClock { state.scrolledPx() }.pageSheets(kit, state),
        contentPadding = PaddingValues(top = libraryTopPadding(), bottom = bottom + 28.dp),
        content = content,
    )
}

@Composable
fun PageBackground(
    kit: PageKit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.fillMaxSize().libraryBackground(kit.look)) {
        val box = this
        CompositionLocalProvider(LocalContentColor provides kit.look.ink) { box.content() }
    }
}

/** Back on the left, the page's own buttons on the right. There is no box around Slate's buttons, and none but Back's in Mural. */
@Composable
fun PageTopRow(
    kit: PageKit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PageBackButton(kit, onBack)
        Spacer(Modifier.weight(1f))
        actions()
    }
}

@Composable
fun PageBackButton(
    kit: PageKit,
    onBack: () -> Unit,
) {
    PageIconButton(
        kit,
        MetrolistIcons.AutoMirrored.Filled.ArrowBack,
        stringResource(Res.string.back),
        onBack,
        if (kit.slate) Modifier else Modifier.background(kit.look.panel, CircleShape),
    )
}

@Composable
fun PageIconButton(
    kit: PageKit,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = kit.look.ink,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(48.dp),
        colors = IconButtonDefaults.iconButtonColors(contentColor = tint, disabledContentColor = tint.copy(alpha = 0.4f)),
    ) { Icon(icon, contentDescription = label, modifier = Modifier.size(24.dp)) }
}

/** The page's name, as large as Library's and Settings', on one line that shrinks to fit. */
@Composable
fun PageTitle(
    kit: PageKit,
    text: String,
    modifier: Modifier = Modifier,
) {
    FittedText(
        text,
        kit.title(kit.big(if (kit.slate) 54f else 60f), kit.titleInk, if (kit.slate) -0.05f else -0.06f, black = true, line = 1.15f),
        smallest = kit.big(24f),
        maxLines = 1,
        modifier = modifier.fillMaxWidth().padding(horizontal = kit.headSide).semantics { heading() },
    )
}

/** A heading above a part of the page. */
@Composable
fun PageHeading(
    kit: PageKit,
    text: String,
    modifier: Modifier = Modifier,
    top: Dp = 28.dp,
) {
    Text(
        text,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = kit.headSide, end = 20.dp, top = top, bottom = if (kit.slate) 14.dp else 4.dp)
                .semantics { heading() },
        style = kit.title(if (kit.slate) 24.sp else 22.sp, kit.look.ink, -0.02f, line = 1.3f),
    )
}

/** One true line under the title. */
@Composable
fun PageFact(
    kit: PageKit,
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier = modifier.fillMaxWidth().padding(start = kit.headSide, end = 20.dp, top = 2.dp, bottom = 10.dp),
        style = kit.text(15f, kit.look.ink),
    )
}

/**
 * Text that shrinks from its style's size to [smallest] until it fits [maxLines] lines and no line ends inside a word.
 * At the smallest size the rest is cut off with dots.
 */
@Composable
fun FittedText(
    text: String,
    style: TextStyle,
    smallest: TextUnit,
    maxLines: Int,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val fitted =
            remember(text, style, smallest, maxLines, width, height, density) {
                var size = style.fontSize.value
                while (size > smallest.value) {
                    val laid =
                        measurer.measure(
                            text,
                            style.copy(fontSize = size.sp),
                            maxLines = maxLines,
                            softWrap = maxLines > 1,
                            constraints = Constraints(maxWidth = width),
                        )
                    val ends = (0 until laid.lineCount - 1).map { laid.getLineEnd(it) }
                    val fits = !laid.hasVisualOverflow && laid.size.height <= height && laid.size.width <= width
                    if (fits && !splitsAWord(text, ends)) break
                    size -= 1f
                }
                style.copy(fontSize = maxOf(size, smallest.value).sp)
            }
        Text(text, style = fitted, maxLines = maxLines, softWrap = maxLines > 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Starts the music: black on Mural's page, white on a picture, and the red square in Slate. [waitKey] is its name in
 * [PressWaits], so it moves while the music is on the way.
 */
@Composable
fun PagePlay(
    kit: PageKit,
    size: Dp,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = MetrolistIcons.Filled.PlayArrow,
    onPicture: Boolean = false,
    waitKey: String? = null,
    enabled: Boolean = true,
) {
    val look = kit.look
    val fill = if (onPicture) OnPicture else look.accent
    val tint =
        when {
            kit.slate -> look.onAccent
            onPicture -> InkOnWhite
            else -> look.onAccent
        }
    Box(
        modifier
            .movesWhileWaiting(waitKey != null && PressWaits.key == waitKey, kit.slate)
            .size(size)
            .then(if (kit.slate) Modifier.homeBPanel(look, fill = look.accent) else Modifier.background(fill, CircleShape))
            .clip(kit.pieceShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.alpha(if (enabled) 1f else 0.4f).size(size * 0.5f))
    }
}

/** What a lead shows and does. */
class PageLeadContent(
    val cover: String?,
    val title: String,
    val line: String?,
    /** Null leaves the play control out. */
    val onPlay: (() -> Unit)? = null,
    val playLabel: String? = null,
    val waitKey: String? = null,
    val onClick: (() -> Unit)? = null,
    val onLongClick: (() -> Unit)? = null,
    /** Names in [line] that can be opened (an album's artist) as a line of their own under the title. */
    val link: String? = null,
    val onLink: (() -> Unit)? = null,
)

/** A lead's sizes. [cover] is Slate's picture; one as tall as the panel stands beside the title instead of under it. */
class PageLeadSizes(
    val height: Dp,
    val title: Float,
    val cover: Dp,
    val play: Dp = 72.dp,
)

/** The one large thing on top of the page: Mural's picture card, or Slate's panel with the picture in its corner. */
@Composable
fun PageLead(
    kit: PageKit,
    content: PageLeadContent,
    mural: PageLeadSizes,
    slate: PageLeadSizes,
    modifier: Modifier = Modifier,
    picture: (@Composable (Modifier) -> Unit)? = null,
) {
    val draw = picture ?: { place -> AsyncImage(url = content.cover, modifier = place) }
    if (kit.slate) SlateLead(kit, content, slate, modifier, draw) else MuralLead(kit, content, mural, modifier, draw)
}

private fun Modifier.leadClick(content: PageLeadContent): Modifier =
    if (content.onClick == null && content.onLongClick == null) {
        this
    } else {
        combinedClickable(role = Role.Button, onLongClick = content.onLongClick, onClick = content.onClick ?: {})
    }

@Composable
private fun LeadLink(
    content: PageLeadContent,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val link = content.link ?: return
    Box(
        modifier
            .then(if (content.onLink != null) Modifier.clickable(role = Role.Button, onClick = content.onLink) else Modifier)
            .heightIn(min = if (content.onLink != null) 48.dp else 0.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Text(link, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

/** How far above a lead's title its picture starts to darken. */
private val LeadFadeReach = 64.dp

/** Darkens the picture behind a lead's words. It follows their height, so a long title reads on a pale cover too. */
private fun Modifier.leadFade(): Modifier =
    drawBehind {
        val title = (LeadFadeReach.toPx() / size.height).coerceIn(0f, 1f)
        drawRect(Brush.verticalGradient(0f to Color.Transparent, title to Color(0x9E000000), 1f to Color(0xD9000000)))
    }

@Composable
private fun MuralLead(
    kit: PageKit,
    content: PageLeadContent,
    sizes: PageLeadSizes,
    modifier: Modifier,
    picture: @Composable (Modifier) -> Unit,
) {
    val shape = RoundedCornerShape(32.dp)
    Box(
        modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .heightIn(min = sizes.height)
            .clip(shape)
            .background(kit.look.panelDark)
            .leadClick(content),
    ) {
        picture(Modifier.matchParentSize())
        Row(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .leadFade()
                .padding(start = 20.dp, end = 18.dp, top = LeadFadeReach, bottom = 18.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                FittedText(
                    content.title,
                    kit.title(kit.big(sizes.title), OnPicture, -0.04f),
                    smallest = kit.big(24f),
                    maxLines = 3,
                    modifier = Modifier.semantics { heading() },
                )
                LeadLink(content, kit.text(15f, OnPicture, FontWeight.Bold))
                content.line?.let {
                    Text(
                        it,
                        Modifier.padding(top = if (content.link == null) 5.dp else 0.dp),
                        style = kit.text(15f, OnPicture),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            content.onPlay?.let {
                PagePlay(
                    kit,
                    sizes.play,
                    content.playLabel ?: stringResource(Res.string.play),
                    it,
                    onPicture = true,
                    waitKey = content.waitKey,
                )
            }
        }
    }
}

@Composable
private fun SlateLead(
    kit: PageKit,
    content: PageLeadContent,
    sizes: PageLeadSizes,
    modifier: Modifier,
    picture: @Composable (Modifier) -> Unit,
) {
    val sheet = kit.sheet
    val beside = sizes.cover >= sizes.height - 24.dp
    val drop = 14.dp
    Box(modifier.padding(horizontal = 12.dp).fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(bottom = if (content.onPlay != null) drop else 0.dp)
                .heightIn(min = sizes.height)
                .homeBPanel(kit.look)
                .leadClick(content),
        ) {
            picture(Modifier.align(Alignment.BottomEnd).size(sizes.cover))
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 14.dp, end = if (beside) sizes.cover + 12.dp else 16.dp, bottom = 16.dp),
            ) {
                FittedLeadTitle(kit, content.title, sizes, beside)
                // Left of the picture, clear of the play square that overlaps its edge.
                Column(Modifier.padding(end = if (beside) 0.dp else sizes.cover - 4.dp)) {
                    LeadLink(content, kit.text(14.5f, sheet.ink, FontWeight.Bold))
                    content.line?.let {
                        Text(
                            it,
                            Modifier.padding(top = if (content.link == null) 8.dp else 0.dp),
                            style = kit.text(14.5f, sheet.inkSoft),
                        )
                    }
                    // The square reaches this far into the text's side of the panel.
                    if (content.onPlay != null) Spacer(Modifier.height(sizes.play - drop - 8.dp))
                }
            }
        }
        content.onPlay?.let {
            PagePlay(
                kit,
                sizes.play,
                content.playLabel ?: stringResource(Res.string.play),
                it,
                Modifier.align(Alignment.BottomEnd).padding(end = 0.dp).offset(x = -(sizes.cover - sizes.play / 2)),
                waitKey = content.waitKey,
            )
        }
    }
}

/** The panel's name above its picture, or beside one as tall as the panel. */
@Composable
private fun FittedLeadTitle(
    kit: PageKit,
    title: String,
    sizes: PageLeadSizes,
    beside: Boolean,
) {
    val room = if (beside) sizes.height * 0.55f else (sizes.height - sizes.cover - 18.dp).coerceAtLeast(56.dp)
    PanelTitle(kit, title, sizes.title, kit.sheet.ink, Modifier.heightIn(max = room))
}

/** A name on one of Slate's panels. */
@Composable
internal fun PanelTitle(
    kit: PageKit,
    title: String,
    size: Float,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 2,
) {
    FittedText(
        title,
        kit.title(kit.big(size), color, -0.035f),
        smallest = kit.big(18f),
        maxLines = maxLines,
        modifier = modifier.semantics { heading() },
    )
}

/** Metrolist's song marks in the colors of what they stand on: Slate's light sheet, or Mural's page. */
@Composable
internal fun RowMarks(
    kit: PageKit,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalHomeLook provides kit.sheet, LocalContentColor provides kit.listSoft, content = content)
}

/** One song, album or artist in a long list. */
@Composable
fun PageRow(
    kit: PageKit,
    title: String,
    line: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cover: String? = null,
    showCover: Boolean = true,
    coverShape: Shape = kit.coverShape(),
    /** Its place in a ranking, as a title. */
    rank: Int? = null,
    /** Its place on an album, small. */
    number: String? = null,
    /** The first row of a sheet has no line above it. */
    first: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onMenu: (() -> Unit)? = null,
    /** Null outside selection. */
    checked: Boolean? = null,
    isAiLabeled: Boolean = false,
    isLiked: Boolean = false,
    enabled: Boolean = true,
    /** Null unless this is the current song; false while it is paused. */
    playing: Boolean? = null,
    waitKey: String? = null,
    soft: Color = kit.listSoft,
    titleLines: Int = 1,
    below: (@Composable ColumnScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val ink = kit.sheet.ink
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = if (kit.slate) 12.dp else 0.dp)
            .drawBehind {
                if (checked == true) drawRect(ink.copy(alpha = 0.1f))
                if (kit.slate && !first) drawLine(ink.copy(alpha = 0.1f), Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
            }.combinedClickable(
                enabled = enabled,
                role = if (checked != null) Role.Checkbox else Role.Button,
                onLongClickLabel = if (onLongClick != null) stringResource(Res.string.more_options) else null,
                onLongClick = onLongClick,
                onClick = onClick,
            ).semantics { if (checked != null) selected = checked }
            .heightIn(min = if (kit.slate) 66.dp else 64.dp)
            .padding(start = if (kit.slate) 16.dp else 20.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (rank != null) {
            Text(
                rank.toString(),
                Modifier.widthIn(min = 26.dp),
                style = kit.title(kit.big(if (rank < 100) 22f else 17f), ink, -0.03f),
                maxLines = 1,
            )
        }
        if (number != null) Text(number, Modifier.widthIn(min = 28.dp), style = kit.text(15f, soft), maxLines = 1)
        if (showCover) {
            AsyncImage(
                url = cover,
                modifier =
                    Modifier
                        .movesWhileWaiting(waitKey != null && PressWaits.key == waitKey, kit.slate)
                        .size(52.dp)
                        .clip(coverShape),
            )
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (playing != null) NowPlayingBars(playing, ink, Modifier.padding(end = 6.dp).size(18.dp))
                Text(title, style = kit.text(15.5f, ink, FontWeight.Bold), maxLines = titleLines, overflow = TextOverflow.Ellipsis)
            }
            if (!line.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isAiLabeled) AiBadge(Modifier.padding(end = 4.dp))
                    if (isLiked) RowMarks(kit) { LikedBadge(Modifier.padding(end = 4.dp)) }
                    Text(line, style = kit.text(13f, soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            below?.invoke(this)
        }
        trailing?.invoke(this)
        when {
            checked != null -> {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Checkbox(
                        checked,
                        onCheckedChange = null,
                        colors =
                            CheckboxDefaults.colors(
                                checkedColor = ink,
                                uncheckedColor = ink,
                                checkmarkColor = if (kit.slate) kit.sheet.background else kit.look.background,
                            ),
                    )
                }
            }

            onMenu != null -> {
                PageIconButton(
                    kit,
                    MetrolistIcons.Default.MoreVert,
                    stringResource(Res.string.more_options),
                    onMenu,
                    Modifier.navigationPopupSource(),
                    tint = ink,
                )
            }

            trailing == null -> {
                Spacer(Modifier.width(2.dp))
            }
        }
    }
}

/** A button of the page's own: a black pill in Mural, a dark panel in Slate. */
@Composable
fun PagePill(
    kit: PageKit,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val fill = if (kit.slate) kit.look.panelDark else kit.look.ink
    val ink = if (kit.slate) readableInk(fill, InkOnWhite, OnPicture) else kit.look.background
    Row(
        modifier
            .alpha(if (enabled) 1f else 0.5f)
            .clip(kit.pieceShape)
            .background(fill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp)) }
        Text(text, style = kit.text(14.5f, ink, FontWeight.Bold))
    }
}

/** Metrolist's own parts in the page's inks, or in those of the [sheet] they stand on. */
@Composable
fun PageColors(
    kit: PageKit,
    sheet: Boolean = false,
    content: @Composable () -> Unit,
) {
    val look = if (sheet) kit.sheet else kit.look
    val soft = if (sheet) kit.listSoft else kit.soft
    val ground = if (sheet) look.panel else look.background
    MaterialTheme(
        colorScheme =
            MaterialTheme.colorScheme.copy(
                primary = look.ink,
                onPrimary = ground,
                primaryContainer = look.ink.copy(alpha = 0.1f),
                onPrimaryContainer = look.ink,
                onSurface = look.ink,
                onSurfaceVariant = soft,
                outlineVariant = look.ink.copy(alpha = 0.2f),
                surfaceContainerLowest = look.panel,
                surfaceContainerLow = look.panel,
                surfaceContainer = look.panel,
                surfaceContainerHigh = look.panel,
            ),
    ) { CompositionLocalProvider(LocalContentColor provides look.ink, content = content) }
}

/** Opens the full list. */
@Composable
fun PageLink(
    kit: PageKit,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = MetrolistIcons.AutoMirrored.Filled.KeyboardArrowRight,
    /** The page's own ink where no sheet lies under it. */
    ink: Color = kit.sheet.ink,
) {
    Row(
        modifier
            .padding(horizontal = if (kit.slate) 12.dp else 0.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = if (kit.slate) 16.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text, style = kit.text(14.5f, ink, FontWeight.Bold))
        icon?.let { Icon(it, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp)) }
    }
}

/** One of three covers standing side by side. */
class PageCell(
    val key: String,
    val cover: String?,
    val title: String,
    val line: String?,
    val onClick: () -> Unit,
    val onLongClick: (() -> Unit)? = null,
    /** An artist's own shape in Mural; null is the rounded square. */
    val shape: Shape? = null,
    val isLiked: Boolean = false,
)

/** Three covers to a line, on the page or on Slate's sheet. */
@Composable
fun PageThree(
    kit: PageKit,
    cells: List<PageCell>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = kit.side).padding(top = if (kit.slate) 12.dp else 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        cells.forEach { cell ->
            val area = if (kit.slate) RectangleShape else RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            Column(
                Modifier
                    .weight(1f)
                    .movesWhileWaiting(PressWaits.key == cell.key, kit.slate)
                    .clip(area)
                    .combinedClickable(role = Role.Button, onLongClick = cell.onLongClick, onClick = cell.onClick),
            ) {
                AsyncImage(
                    url = cell.cover,
                    modifier =
                        Modifier.fillMaxWidth().aspectRatio(1f).clip(cell.shape?.takeIf { !kit.slate } ?: kit.coverShape(16.dp)),
                )
                Text(
                    cell.title,
                    Modifier.padding(top = 7.dp),
                    style = kit.text(14f, kit.sheet.ink, FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                cell.line?.let {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (cell.isLiked) RowMarks(kit) { LikedBadge(Modifier.padding(end = 4.dp)) }
                        Text(it, style = kit.text(12.5f, kit.listSoft), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        repeat(3 - cells.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** One quiet line: what the list is sorted by, and which way. A tap opens the choices; the arrow turns the order around. */
@Composable
fun <T> PageSort(
    kit: PageKit,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    direction: SortDirection?,
    onDirection: (SortDirection) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    var expanded by remember { mutableStateOf(false) }
    var at by remember { mutableStateOf(IntOffset.Zero) }
    val labels = options.associateWith { label(it) }
    val ascending = direction == SortDirection.ASCENDING
    Row(
        // Slate's sheet starts right below, so its buttons need room of their own.
        modifier.fillMaxWidth().padding(start = kit.headSide, end = 8.dp, bottom = if (kit.slate) 8.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f, fill = false).trackPressPosition { at = it.round() }) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .clickable(enabled = enabled) { expanded = true }
                    .menuAnchorSemantics(expanded)
                    .heightIn(min = 48.dp)
                    .widthIn(min = 48.dp)
                    .padding(end = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    labels[selected] ?: label(selected),
                    style = kit.text(14.5f, kit.look.ink, FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ExpressiveSelectionMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                anchorOffset = at,
                options = options,
                selectedOption = selected,
                optionLabel = { labels.getValue(it) },
                onOptionSelected = onSelect,
            )
        }
        if (direction != null) {
            PageIconButton(
                kit,
                if (ascending) MetrolistIcons.Outlined.KeyboardArrowUp else MetrolistIcons.Outlined.KeyboardArrowDown,
                stringResource(if (ascending) Res.string.playlist_direction_ascending else Res.string.playlist_direction_descending),
                { onDirection(if (ascending) SortDirection.DESCENDING else SortDirection.ASCENDING) },
                enabled = enabled,
            )
        }
        Spacer(Modifier.weight(1f))
        trailing()
    }
}
