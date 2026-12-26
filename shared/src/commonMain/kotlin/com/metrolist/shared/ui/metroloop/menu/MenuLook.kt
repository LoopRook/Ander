/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T141: the media menus (songs, albums, playlists, the player) in Mural and Slate, owner's option A: Mural's rows stand
 * on the sheet with their icons in circles, Slate's on one white panel per group. Every piece here draws only where
 * [LocalMenuLook] holds a look, and only the menu sheet provides it, so other pages that use Metrolist's menu pieces
 * (About, the equalizer) keep them as they were.
 */

package com.metrolist.shared.ui.metroloop.menu

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.percent_symbol
import com.metrolist.shared.generated.resources.volume
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.AutoPlaylistThumbnail
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.Material3MenuItemData
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuActionIcon
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.isAutoPlaylistIcon
import com.metrolist.shared.ui.components.playbackMarquee
import com.metrolist.shared.ui.components.playerMenuActionClickable
import com.metrolist.shared.ui.components.squareArtworkSlot
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.MediaMenuExplicitBadge
import com.metrolist.shared.ui.menu.MediaMenuHeaderAction
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.HomeLookTheme
import com.metrolist.shared.ui.metroloop.home.InkA
import com.metrolist.shared.ui.metroloop.home.InkALight
import com.metrolist.shared.ui.metroloop.home.TEXT_CONTRAST
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.heartOn
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.home.mixSrgb
import com.metrolist.shared.ui.metroloop.home.moveUntilReadable
import com.metrolist.shared.ui.metroloop.home.readableInk
import com.metrolist.shared.ui.metroloop.home.softInk
import com.metrolist.shared.ui.metroloop.home.walkTowards
import com.metrolist.shared.ui.metroloop.library.onSheet
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.settings.LocalSettingsLook
import com.metrolist.shared.ui.settings.SettingsLookStyle
import com.metrolist.shared.ui.settings.SettingsSheetTheme
import com.metrolist.shared.ui.settings.SettingsSlider
import com.metrolist.shared.ui.settings.settingsLookStyle
import com.metrolist.shared.ui.theme.contrastRatio
import com.metrolist.shared.ui.utils.artistArtworkShape
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** The look the open menu sheet is drawn in, or null for Metrolist's menus. Only [MenuLookTheme] provides it. */
val LocalMenuLook = compositionLocalOf<HomeLook?> { null }

private val HomeLook.slate: Boolean get() = style == HomeStyle.HOME_B

/** How far each layer of a dark Mural menu steps towards the ink from the one below it. */
private const val RAISE_SHARE = 0.08f
private const val LINE_ALPHA = 0x22 / 255f
private const val HANDLE_ALPHA = 0.3f
private const val DISABLED_ALPHA = 0.6f

private val HandleRoom = 26.dp
private val WallLightReach = 350.dp
private val MenuSide = 12.dp
private val MenuGap = 16.dp
private val PieceGap = 8.dp
private val RowMinHeight = 56.dp
private val PairIcon = 22.dp
private val PairIconGap = 10.dp

/** Mural's icon circles and header start 20 from the screen's edge, 8 inside the sheet's 12. */
private val MuralInset = 8.dp

/**
 * A home look as its menus wear it, or null where the menus stay Metrolist's. A dark Mural menu is raised
 * from the page ([raisedMural]). In Slate the header stands where the wall is lightest, so the small words and the heart
 * there have to show on it too.
 */
fun menuLookFor(look: HomeLook?): HomeLook? =
    when {
        look == null || settingsLookStyle(look) == SettingsLookStyle.CLASSIC -> null
        look.slate -> look.copy(inkSoft = wallSoftInk(look), heart = heartOn(look.ink, listOf(look.wallLight, look.background)))
        !look.isDark -> look
        else -> raisedMural(look)
    }

/**
 * A dark Mural menu's sheet stands lighter than the page, so its edge shows: the panel color, or for a color of the
 * owner's own a step from it towards the ink, which keeps its hue. Circles and pills step a little lighter in turn, but only
 * as far as the words still read on them. On a middle tone the raised sheet may need the dark ink.
 */
private fun raisedMural(look: HomeLook): HomeLook {
    val sheet = if (look.isCustom) mixSrgb(look.ink, look.background, RAISE_SHARE) else look.panel
    val ink = readableInk(sheet, InkA, InkALight)
    val piece = walkTowards(mixSrgb(look.ink, sheet, RAISE_SHARE), sheet) { contrastRatio(ink, it) >= TEXT_CONTRAST }
    val raised = look.copy(background = sheet, backgroundTop = sheet, panel = piece, ink = ink, heart = heartOn(ink, listOf(piece)))
    if (!look.isCustom) return raised
    val accent = if (look.accent == look.ink) ink else moveUntilReadable(look.accent, sheet, TEXT_CONTRAST).color
    return raised.copy(
        isDark = ink.luminance() > sheet.luminance(),
        inkSoft = softInk(ink, sheet),
        accent = accent,
        onAccent = readableInk(accent, InkA, InkALight),
    )
}

private fun wallSoftInk(look: HomeLook): Color =
    walkTowards(look.inkSoft, look.ink) {
        contrastRatio(it, look.wallLight) >= TEXT_CONTRAST && contrastRatio(it, look.background) >= TEXT_CONTRAST
    }

/** Everything a menu sheet draws, in [look]'s colors and font; null leaves the theme alone. */
@Composable
fun MenuLookTheme(
    look: HomeLook?,
    content: @Composable () -> Unit,
) {
    val menuLook = remember(look) { menuLookFor(look) }
    if (menuLook == null) {
        content()
    } else {
        HomeLookTheme(menuLook) {
            CompositionLocalProvider(LocalMenuLook provides menuLook, content = content)
        }
    }
}

/** The sheet's top corners: 32 in Mural, 2 in Slate, else [classic]. */
@Composable
fun menuSheetShape(classic: Shape): Shape {
    val look = LocalMenuLook.current ?: return classic
    val corner = if (look.slate) 2.dp else 32.dp
    return RoundedCornerShape(topStart = corner, topEnd = corner)
}

/** The wall's light, falling from the sheet's top edge; [above] is the part already drawn above this piece. */
private fun Modifier.menuWall(
    look: HomeLook,
    above: Dp,
): Modifier =
    if (!look.slate) {
        this
    } else {
        drawWithCache {
            val start = -above.toPx()
            val light =
                Brush.verticalGradient(listOf(look.wallLight, look.background), startY = start, endY = start + WallLightReach.toPx())
            onDrawBehind { drawRect(light) }
        }
    }

/** The sheet's handle, or [classic]. */
@Composable
fun MenuLookHandle(classic: @Composable () -> Unit) {
    val look = LocalMenuLook.current ?: return classic()
    Box(Modifier.fillMaxWidth().menuWall(look, 0.dp).height(HandleRoom), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(36.dp, 4.dp)
                .clip(if (look.slate) RectangleShape else CircleShape)
                .background(look.ink.copy(alpha = HANDLE_ALPHA)),
        )
    }
}

/** What stands under the handle: Slate's wall behind [content]. */
@Composable
fun ColumnScope.MenuLookBody(content: @Composable ColumnScope.() -> Unit) {
    val look = LocalMenuLook.current ?: return content()
    CompositionLocalProvider(LocalContentColor provides look.ink) {
        Column(Modifier.fillMaxWidth().menuWall(look, HandleRoom), content = content)
    }
}

/** A menu's distance from the screen's edge. */
@Composable
fun menuSide(classic: Dp): Dp = if (LocalMenuLook.current != null) MenuSide else classic

/** The room between two groups of a menu. */
@Composable
fun menuGap(classic: Dp): Dp = if (LocalMenuLook.current != null) MenuGap else classic

/** The header's place in a menu whose content is not inset yet: [classic] keeps its own sides. */
@Composable
fun menuHeaderModifier(classic: Modifier): Modifier =
    if (LocalMenuLook.current != null) Modifier.padding(horizontal = MenuSide) else classic

/** A group heading in a menu (the player menu's "Lyrics"): Mural ExtraBold 22, Slate Bold 24, else [classic]. */
@Composable
fun menuHeadingStyle(classic: TextStyle): TextStyle {
    val look = LocalMenuLook.current ?: return classic
    val style = if (look.slate) HomeStyle.HOME_B else HomeStyle.HOME_A
    val title = classic.copy(fontFamily = homeTitleFamily(style), letterSpacing = homeTitleSpacing(style, -0.02f).em)
    return if (look.slate) {
        title.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp)
    } else {
        title.copy(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 27.5.sp)
    }
}

/** The heading's distance from the menu's side. */
@Composable
fun menuHeadingInset(): Dp =
    when (LocalMenuLook.current?.slate) {
        null -> 0.dp
        true -> 4.dp
        false -> MuralInset
    }

/** The words of two short actions side by side. */
@Composable
fun menuPairLabelStyle(classic: TextStyle): TextStyle =
    if (LocalMenuLook.current != null) {
        classic.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp, lineHeight = 19.sp)
    } else {
        classic
    }

/** The room between the two actions of a pair. */
@Composable
fun menuPairGap(classic: Dp): Dp = if (LocalMenuLook.current != null) PieceGap else classic

/** What a pair's action takes beside its words: both sides, the icon and the gap after it. */
@Composable
fun menuPairInset(classic: Dp): Dp = LocalMenuLook.current?.let { pairSide(it) * 2 + PairIcon + PairIconGap } ?: classic

private fun pairSide(look: HomeLook): Dp = if (look.slate) 16.dp else 18.dp

@Composable
private fun rowTitleStyle(): TextStyle =
    MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp, lineHeight = 21.sp)

@Composable
private fun rowTextStyle(): TextStyle =
    MaterialTheme.typography.bodyMedium.copy(
        fontSize = 13.sp,
        letterSpacing = 0.sp,
        lineHeight = 17.5.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

/** The menu's header: the cover, the name on one line that scrolls sideways when it is too long, and the round or square buttons. */
@Composable
internal fun MenuLookHeader(
    look: HomeLook,
    title: String,
    subtitle: String?,
    thumbnail: String?,
    modifier: Modifier,
    thumbnailAspectRatio: Float,
    fallbackIcon: ImageVector?,
    isExplicit: Boolean,
    artistId: String?,
    actions: List<MediaMenuHeaderAction>,
    subtitleLinks: AnnotatedString?,
) {
    val slate = look.slate
    val sheet = remember(look) { look.onSheet() }
    val coverSize = if (slate) 72.dp else 64.dp
    val coverShape =
        when {
            slate -> RectangleShape
            artistId != null -> artistArtworkShape(artistId)
            else -> RoundedCornerShape(16.dp)
        }
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = if (slate) 0.dp else MuralInset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            thumbnail.isAutoPlaylistIcon() -> {
                AutoPlaylistThumbnail(thumbnail, Modifier.size(coverSize), coverShape)
            }

            thumbnail != null -> {
                AsyncImage(
                    url = thumbnail,
                    contentDescription = null,
                    modifier = Modifier.squareArtworkSlot(coverSize, thumbnailAspectRatio).clip(coverShape),
                    contentScale = ContentScale.Crop,
                )
            }

            fallbackIcon != null -> {
                Box(
                    Modifier
                        .size(
                            coverSize,
                        ).then(if (slate) Modifier.homeBPanel(look) else Modifier.clip(coverShape).background(look.panel)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(fallbackIcon, null, Modifier.size(28.dp), tint = if (slate) sheet.ink else look.ink)
                }
            }
        }
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val marquee = Modifier.playbackMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
            val showsSubtitle = !subtitle.isNullOrBlank()
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isExplicit && !showsSubtitle) {
                    MediaMenuExplicitBadge()
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = title,
                    style =
                        MaterialTheme.typography.titleLarge.copy(
                            // Mural's name is too small for its title typeface (T153).
                            fontFamily = if (slate) homeTitleFamily(HomeStyle.HOME_B) else MaterialTheme.typography.titleLarge.fontFamily,
                            fontSize = if (slate) 22.sp else 20.sp,
                            fontWeight = if (slate) FontWeight.Bold else FontWeight.ExtraBold,
                            letterSpacing = if (slate) (-0.04).em else (-0.02).em,
                            lineHeight = 1.2.em,
                        ),
                    color = look.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).then(marquee),
                )
            }
            if (showsSubtitle) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isExplicit) {
                        MediaMenuExplicitBadge()
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = subtitleLinks ?: AnnotatedString(subtitle.orEmpty()),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, letterSpacing = 0.sp),
                        color = look.inkSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).then(if (subtitleLinks == null) marquee else Modifier),
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            actions.forEach { MenuLookHeaderButton(look, it) }
        }
    }
}

/** An action that cannot be used dims its icon and words; the panel, circle or pill they stand on stays whole. */
private fun Modifier.dimmedUnless(enabled: Boolean): Modifier = if (enabled) this else alpha(DISABLED_ALPHA)

/** Play is the style's own play control (Mural a round one in the ink, Slate the red square); the others stay quiet. */
@Composable
private fun MenuLookHeaderButton(
    look: HomeLook,
    action: MediaMenuHeaderAction,
) {
    val slate = look.slate
    val shape = if (slate) RoundedCornerShape(2.dp) else CircleShape
    val size = if (action.isPrimary) 56.dp else 48.dp
    val fill =
        when {
            slate && action.isPrimary -> Modifier.homeBPanel(look, fill = look.accent)
            slate -> Modifier
            else -> Modifier.background(if (action.isPrimary) look.accent else look.panel, CircleShape)
        }
    val tint =
        when {
            action.isPrimary -> look.onAccent
            action.isChecked && action.icon == MetrolistIcons.Filled.Favorite -> look.heart
            else -> look.ink
        }
    Box(
        modifier =
            Modifier
                .size(size)
                .then(fill)
                .clip(shape)
                .clickable(
                    enabled = action.enabled,
                    role = if (action.isToggle) Role.Checkbox else Role.Button,
                    onClick = action.onClick,
                ).semantics { if (action.isToggle) toggleableState = ToggleableState(action.isChecked) },
        contentAlignment = Alignment.Center,
    ) {
        if (action.isLoading) {
            ContainedLoadingIndicator(Modifier.size(28.dp), label = action.contentDescription)
        } else {
            Icon(
                imageVector = action.icon,
                contentDescription = action.contentDescription,
                modifier = Modifier.dimmedUnless(action.enabled).size(if (action.isPrimary) 32.dp else 26.dp),
                tint = tint,
            )
        }
    }
}

/** The quick actions: Mural's round buttons with their words below, Slate's square panels. */
@Composable
internal fun MenuLookTiles(
    look: HomeLook,
    actions: List<PlayerMenuAction>,
    modifier: Modifier,
) {
    val slate = look.slate
    val sheet = remember(look) { look.onSheet() }
    // Intrinsic height keeps every tile as tall as the one whose words wrap.
    Row(
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(if (slate) PieceGap else 0.dp),
    ) {
        actions.forEach { action ->
            val shape = RoundedCornerShape(if (slate) 2.dp else 24.dp)
            val ink = if (slate) sheet.ink else look.ink
            val panel = if (slate) Modifier.homeBPanel(look).heightIn(min = 80.dp) else Modifier
            CompositionLocalProvider(LocalContentColor provides ink) {
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .then(panel)
                            .playerMenuActionClickable(action, shape)
                            .padding(horizontal = 4.dp, vertical = if (slate) 12.dp else 0.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    // Mural's circles stay in line when only some words wrap; Slate's icon and words sit in the panel's middle.
                    verticalArrangement = if (slate) Arrangement.Center else Arrangement.Top,
                ) {
                    if (slate) {
                        PlayerMenuActionIcon(action, Modifier.dimmedUnless(action.enabled).size(24.dp))
                        Spacer(Modifier.height(6.dp))
                    } else {
                        Box(Modifier.size(56.dp).background(look.panel, CircleShape), contentAlignment = Alignment.Center) {
                            PlayerMenuActionIcon(action, Modifier.dimmedUnless(action.enabled).size(24.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        text = action.title,
                        modifier = Modifier.dimmedUnless(action.enabled),
                        style =
                            MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = if (slate) FontWeight.Medium else FontWeight.Bold,
                                letterSpacing = 0.sp,
                                lineHeight = 15.5.sp,
                            ),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Two short actions side by side: Mural's pills, Slate's panels. */
@Composable
internal fun MenuLookPair(
    look: HomeLook,
    actions: List<PlayerMenuAction>,
    labelStyle: TextStyle,
) {
    val slate = look.slate
    val sheet = remember(look) { look.onSheet() }
    val shape = if (slate) RoundedCornerShape(2.dp) else CircleShape
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(PieceGap),
    ) {
        actions.forEach { action ->
            CompositionLocalProvider(LocalContentColor provides if (slate) sheet.ink else look.ink) {
                Row(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 52.dp)
                            .then(if (slate) Modifier.homeBPanel(look) else Modifier.background(look.panel, shape))
                            .playerMenuActionClickable(action, shape)
                            .padding(horizontal = pairSide(look), vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerMenuActionIcon(action, Modifier.dimmedUnless(action.enabled).size(PairIcon))
                    Spacer(Modifier.width(PairIconGap))
                    Text(
                        text = action.title,
                        modifier = Modifier.dimmedUnless(action.enabled),
                        style = labelStyle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** A group's ground: nothing in Mural, one white panel in Slate, with the panel's own colors, switch and slider inside. */
@Composable
private fun MenuLookPanel(
    look: HomeLook,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().then(if (look.slate) Modifier.homeBPanel(look) else Modifier)) {
        val column = this
        SettingsSheetTheme(look) {
            CompositionLocalProvider(
                LocalSettingsLook provides look,
                LocalContentColor provides MaterialTheme.colorScheme.onSurface,
            ) { column.content() }
        }
    }
}

/** One row of a group. [press] is null for a row that only shows something. */
@Composable
private fun MenuLookRow(
    look: HomeLook,
    first: Boolean,
    enabled: Boolean,
    press: (() -> Unit)?,
    icon: (@Composable () -> Unit)?,
    title: @Composable () -> Unit,
    description: (@Composable () -> Unit)?,
    trailing: (@Composable () -> Unit)?,
) {
    val slate = look.slate
    val shape = RoundedCornerShape(if (slate) 2.dp else 32.dp)
    val line = LocalContentColor.current.copy(alpha = LINE_ALPHA)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .animateContentSize()
                .drawBehind { if (slate && !first) drawLine(line, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
                .heightIn(min = RowMinHeight)
                .navigationPopupSource(shape)
                .clip(shape)
                .clickable(enabled = enabled && press != null, role = Role.Button) { press?.invoke() }
                .padding(horizontal = if (slate) 16.dp else MuralInset, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            if (slate) {
                Box(Modifier.dimmedUnless(enabled)) { icon() }
                Spacer(Modifier.width(16.dp))
            } else {
                Box(Modifier.size(44.dp).background(look.panel, CircleShape), contentAlignment = Alignment.Center) {
                    Box(Modifier.dimmedUnless(enabled)) { icon() }
                }
                Spacer(Modifier.width(14.dp))
            }
        }
        Column(Modifier.weight(1f).dimmedUnless(enabled)) {
            ProvideTextStyle(rowTitleStyle(), title)
            description?.let { ProvideTextStyle(rowTextStyle(), it) }
        }
        trailing?.let {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.dimmedUnless(enabled)) { it() }
        }
    }
}

@Composable
internal fun MenuLookActionGroup(
    look: HomeLook,
    actions: List<PlayerMenuAction>,
    modifier: Modifier,
) {
    MenuLookPanel(look, modifier) {
        actions.forEachIndexed { index, action ->
            MenuLookRow(
                look = look,
                first = index == 0,
                enabled = action.enabled,
                press = action.onClick,
                icon = { PlayerMenuActionIcon(action, Modifier.size(menuIconSize(look))) },
                title = { Text(action.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                description =
                    action.description
                        ?.takeIf { it.isNotBlank() }
                        ?.let { { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
                trailing = null,
            )
        }
    }
}

private fun menuIconSize(look: HomeLook): Dp = if (look.slate) 24.dp else 22.dp

/** The same rows for the menus that bring their own content (the lyrics options, with their switches). */
@Composable
internal fun MenuLookItemGroup(
    look: HomeLook,
    items: List<Material3MenuItemData>,
    modifier: Modifier,
) {
    if (items.isEmpty()) return
    val haptics = rememberMetrolistHaptics()
    MenuLookPanel(look, modifier) {
        items.forEachIndexed { index, item ->
            MenuLookRow(
                look = look,
                first = index == 0,
                enabled = true,
                press =
                    item.onClick?.let { onClick ->
                        {
                            haptics.perform(HapticEvent.PRESS)
                            onClick()
                        }
                    },
                icon = item.icon,
                title = item.title,
                description = item.description,
                trailing = item.trailingContent,
            )
        }
    }
}

/** The player menu's volume with the style's own slider. False, drawing nothing, where the menu is Metrolist's. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuLookVolume(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
): Boolean {
    val look = LocalMenuLook.current ?: return false
    MenuLookPanel(look, Modifier) {
        val side = if (look.slate) 16.dp else MuralInset
        Column(Modifier.fillMaxWidth().padding(horizontal = side, vertical = if (look.slate) 12.dp else 8.dp)) {
            Text(stringResource(Res.string.volume), style = rowTitleStyle())
            Row(verticalAlignment = Alignment.CenterVertically) {
                val percentSymbol = stringResource(Res.string.percent_symbol)
                val labelStyle = rowTextStyle().copy(fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                // Always as wide as 100%, so the slider keeps its length while the number changes under the finger.
                val textMeasurer = rememberTextMeasurer()
                val labelWidth =
                    with(LocalDensity.current) {
                        textMeasurer
                            .measure(100.toString() + percentSymbol, labelStyle)
                            .size.width
                            .toDp()
                    }
                val sliderState = rememberSliderState(value = volume)
                sliderState.value = volume
                SettingsSlider(sliderState, onVolumeChange, Modifier.weight(1f))
                Text(
                    text = (volume.coerceIn(0f, 1f) * 100).roundToInt().toString() + percentSymbol,
                    style = labelStyle,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = 12.dp).width(labelWidth),
                )
            }
        }
    }
    return true
}
