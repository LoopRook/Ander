/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T114: the search row at the top of the bottom bar's panel, above the mini player and near the thumb, and the field that
 * takes its place above the keyboard. The page says what the row shows; the bar only draws it.
 */

package com.metrolist.shared.ui.metroloop.home.bar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.clear_search
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.voice_search
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.TEXT_CONTRAST
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.mixSrgb
import com.metrolist.shared.ui.metroloop.home.readableInk
import com.metrolist.shared.ui.metroloop.home.walkTowards
import com.metrolist.shared.ui.metroloop.library.libraryFill
import com.metrolist.shared.ui.theme.contrastRatio
import org.jetbrains.compose.resources.stringResource

/** The two pages whose search sits in the bar. */
enum class HomeBarSearchPlace { SEARCH, LIBRARY }

/** What the row shows. [text] is what was searched for, empty for the [hint]; a null action hides its button. */
class HomeBarSearch(
    val hint: String,
    val text: String,
    val onOpen: () -> Unit,
    val onBack: (() -> Unit)? = null,
    val onClear: (() -> Unit)? = null,
    val onMicrophone: (() -> Unit)? = null,
)

/** The rows the pages ask for. The bar draws the one of the page on screen. */
object HomeBarSearchHolder {
    private val rows = mutableStateMapOf<HomeBarSearchPlace, HomeBarSearch>()

    operator fun get(place: HomeBarSearchPlace?): HomeBarSearch? = place?.let { rows[it] }

    operator fun set(
        place: HomeBarSearchPlace,
        row: HomeBarSearch?,
    ) {
        if (row == null) rows.remove(place) else rows[place] = row
    }
}

/** How far the player is through its song, handed from the mini player to the bar, which draws it along its edge. */
class HomeBarProgress {
    /** Null while no mini player is drawn. */
    var read: (() -> Float)? by mutableStateOf(null)
}

/** Puts this page's search in the bar while it is composed and [shown]. */
@Composable
fun SearchInHomeBar(
    place: HomeBarSearchPlace,
    shown: Boolean,
    hint: String,
    text: String,
    onOpen: () -> Unit,
    onBack: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    onMicrophone: (() -> Unit)? = null,
) {
    val open by rememberUpdatedState(onOpen)
    val back by rememberUpdatedState(onBack)
    val clear by rememberUpdatedState(onClear)
    val microphone by rememberUpdatedState(onMicrophone)
    val hasBack = onBack != null
    val hasClear = onClear != null
    val hasMicrophone = onMicrophone != null
    val row =
        remember(shown, hint, text, hasBack, hasClear, hasMicrophone) {
            if (shown) {
                HomeBarSearch(
                    hint = hint,
                    text = text,
                    onOpen = { open() },
                    onBack = if (hasBack) ({ back?.invoke() }) else null,
                    onClear = if (hasClear) ({ clear?.invoke() }) else null,
                    onMicrophone = if (hasMicrophone) ({ microphone?.invoke() }) else null,
                )
            } else {
                null
            }
        }
    SideEffect { if (HomeBarSearchHolder[place] !== row) HomeBarSearchHolder[place] = row }
    val latestRow by rememberUpdatedState(row)
    // A page that leaves while its next one is already there must not take that one's row away.
    DisposableEffect(place) { onDispose { if (HomeBarSearchHolder[place] === latestRow) HomeBarSearchHolder[place] = null } }
}

private val ROW_TOP = 10.dp
private val ROW_HEIGHT = 52.dp

/** How far the row stands from the panel's sides: as far as from its top, a little more in Slate. */
private fun rowSide(look: HomeLook): Dp = if (look.style == HomeStyle.HOME_B) 12.dp else 10.dp

/** The height the row adds to the panel. Grows only when large text needs it. */
fun homeBarSearchRoom(density: Density): Dp = with(density) { ROW_TOP + maxOf(ROW_HEIGHT, 22.sp.toDp() + 24.dp) }

/** The row's colours on the bar. */
internal data class HomeBarSearchPaint(
    val fill: Color,
    val ink: Color,
    val inkSoft: Color,
)

/**
 * The look's own panel where it stands out from the bar, as white paper on dark paper does; otherwise a light wash of
 * the bar's ink. Both are opaque, so nothing behind the bar decides whether the text reads.
 */
internal fun homeBarSearchPaint(
    look: HomeLook,
    bar: HomeBarPaint,
): HomeBarSearchPaint {
    val surface = bar.base.compositeOver(look.background)
    val wash = bar.ink.copy(alpha = WASH_ALPHA).compositeOver(surface)
    return searchInks(if (contrastRatio(look.panel, surface) >= PANEL_CONTRAST) look.panel else wash)
}

/** The colours of the field above the keyboard, which stands on the page. */
internal fun homeSearchFieldPaint(look: HomeLook): HomeBarSearchPaint =
    searchInks(if (look.style == HomeStyle.HOME_B) look.panel else libraryFill(look).compositeOver(look.background))

/** T138: the field on a sideways page, in the bottom row and above the keyboard. Slate's is its dark panel, like the player beside it. */
internal fun sidewaysSearchPaint(look: HomeLook): HomeBarSearchPaint =
    if (look.style == HomeStyle.HOME_B) searchInks(look.panelDark) else homeSearchFieldPaint(look)

private fun searchInks(fill: Color): HomeBarSearchPaint {
    val ink = readableInk(fill, InkDark, InkLight)
    val soft = walkTowards(mixSrgb(ink, fill, SOFT_SHARE), ink) { contrastRatio(it, fill) >= TEXT_CONTRAST }
    return HomeBarSearchPaint(fill, ink, soft)
}

private fun searchShape(look: HomeLook): Shape =
    if (look.style == HomeStyle.HOME_B) RoundedCornerShape(HomeBarSlateCornerRadius) else CircleShape

/** Looks like a field; a tap opens the real one, above the keyboard. */
@Composable
internal fun HomeBarSearchRow(
    row: HomeBarSearch,
    look: HomeLook,
    bar: HomeBarPaint,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val paint = remember(look, bar) { homeBarSearchPaint(look, bar) }
    SearchRowBody(
        row,
        paint,
        enabled,
        modifier
            .padding(start = rowSide(look), top = ROW_TOP, end = rowSide(look))
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .clip(searchShape(look))
            .background(paint.fill),
    )
}

/** T138: the same row standing on a sideways page, left of the mini player. Without [microphone] a narrow one keeps its words. */
@Composable
internal fun SidewaysSearchRow(
    row: HomeBarSearch,
    look: HomeLook,
    enabled: Boolean,
    microphone: Boolean,
    modifier: Modifier = Modifier,
) {
    val paint = remember(look) { sidewaysSearchPaint(look) }
    SearchRowBody(
        row,
        paint,
        enabled,
        modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .fieldSurface(look, paint, dark = true)
            .clip(searchShape(look)),
        microphone,
    )
}

@Composable
private fun SearchRowBody(
    row: HomeBarSearch,
    paint: HomeBarSearchPaint,
    enabled: Boolean,
    modifier: Modifier,
    microphone: Boolean = true,
) {
    val said = row.text.ifEmpty { row.hint }
    val label = stringResource(Res.string.search) + ", " + said
    Row(
        modifier
            .then(if (enabled) Modifier else Modifier.clearAndSetSemantics {})
            .clickable(enabled = enabled, role = Role.Button, onClick = row.onOpen)
            .semantics { contentDescription = label }
            .padding(end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchStart(row.onBack, paint, enabled)
        Text(
            said,
            Modifier.weight(1f).clearAndSetSemantics {},
            color = if (row.text.isEmpty()) paint.inkSoft else paint.ink,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontFamily = homeFontFamily(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        SearchEnd(row.onClear, row.onMicrophone.takeIf { microphone }, paint, enabled)
    }
}

@Composable
private fun SearchStart(
    onBack: (() -> Unit)?,
    paint: HomeBarSearchPaint,
    enabled: Boolean = true,
) {
    if (onBack == null) {
        Spacer(Modifier.width(18.dp))
        Icon(MetrolistIcons.Filled.Search, contentDescription = null, tint = paint.inkSoft, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
    } else {
        SearchButton(
            MetrolistIcons.AutoMirrored.Filled.ArrowBack,
            stringResource(Res.string.back),
            paint,
            enabled,
            onBack,
            Modifier.padding(start = 4.dp).size(48.dp),
        )
        Spacer(Modifier.width(2.dp))
    }
}

/** Clear where there is something to clear, otherwise the microphone where the page has one. */
@Composable
private fun SearchEnd(
    onClear: (() -> Unit)?,
    onMicrophone: (() -> Unit)?,
    paint: HomeBarSearchPaint,
    enabled: Boolean = true,
) {
    if (onClear != null) {
        SearchButton(MetrolistIcons.Default.Clear, stringResource(Res.string.clear_search), paint, enabled, onClear)
    } else if (onMicrophone != null) {
        SearchButton(MetrolistIcons.Rounded.Mic, stringResource(Res.string.voice_search), paint, enabled, onMicrophone)
    } else {
        Spacer(Modifier.width(14.dp))
    }
}

@Composable
private fun SearchButton(
    icon: ImageVector,
    label: String,
    paint: HomeBarSearchPaint,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.size(48.dp),
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Icon(icon, contentDescription = label, tint = paint.ink, modifier = Modifier.size(24.dp))
    }
}

/**
 * What the field has told its page and not heard back yet. The answer runs a little behind someone who types, so it can be an
 * older word of their own: only words the field never sent come from outside (a recent search, a cleared box) and are put in.
 */
internal class SentWords {
    private val words = ArrayDeque<String>()

    val waiting: Boolean get() = words.isNotEmpty()

    fun add(next: String) = words.addLast(next)

    /** The page now shows [query]: false where that is the field's own answer, whatever was sent before it is then done with. */
    fun isFromOutside(query: String): Boolean {
        val at = words.indexOf(query)
        if (at < 0) {
            words.clear()
            return true
        }
        repeat(at + 1) { words.removeFirst() }
        return false
    }
}

/** What a field standing on the page is drawn on. */
private fun Modifier.fieldSurface(
    look: HomeLook,
    paint: HomeBarSearchPaint,
    dark: Boolean,
): Modifier =
    if (look.style == HomeStyle.HOME_B) {
        homeBPanel(look, dark = dark)
    } else {
        shadow(FIELD_SHADOW, searchShape(look), ambientColor = FieldShadowColor, spotColor = FieldShadowColor)
            .background(paint.fill, searchShape(look))
    }

/** The real field. It floats over the page, right above the keyboard, and looks like the row it came from. */
@Composable
fun HomeSearchField(
    look: HomeLook,
    query: String,
    hint: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onBack: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    onMicrophone: (() -> Unit)? = null,
    sideways: Boolean = false, // MetroLoop: T138
) {
    val paint = remember(look, sideways) { if (sideways) sidewaysSearchPaint(look) else homeSearchFieldPaint(look) }
    val state = rememberTextFieldState(initialText = query)
    val latestQuery by rememberUpdatedState(query)
    val latestChange by rememberUpdatedState(onQueryChange)
    val sent = remember(state) { SentWords() }
    LaunchedEffect(query) {
        if (sent.isFromOutside(query) && state.text.toString() != query) state.setTextAndPlaceCursorAtEnd(query)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { words ->
            if (words != latestQuery || sent.waiting) {
                sent.add(words)
                latestChange(words)
            }
        }
    }
    val text = TextStyle(color = paint.ink, fontSize = 16.sp, lineHeight = 22.sp, fontFamily = homeFontFamily())
    val shape = searchShape(look)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .fieldSurface(look, paint, dark = sideways)
            .clip(shape)
            .padding(end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchStart(onBack, paint)
        BasicTextField(
            state = state,
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = ROW_HEIGHT)
                    .focusRequester(focusRequester)
                    .semantics { contentDescription = hint },
            textStyle = text,
            cursorBrush = SolidColor(paint.ink),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = { onSearch(state.text.toString()) },
            decorator = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (state.text.isEmpty()) {
                        Text(
                            hint,
                            Modifier.clearAndSetSemantics {},
                            style = text.copy(color = paint.inkSoft),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    field()
                }
            },
        )
        SearchEnd(if (state.text.isEmpty()) null else ({ state.clearText() }), onMicrophone, paint)
    }
}

private val InkDark = Color(0xFF141416)
private val InkLight = Color(0xFFF3F3F1)
private val FIELD_SHADOW = 8.dp
private val FieldShadowColor = Color(0x55000000)
private const val WASH_ALPHA = 0.08f
private const val PANEL_CONTRAST = 1.04
private const val SOFT_SHARE = 0.72f
