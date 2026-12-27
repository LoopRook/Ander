/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T108: the top of the Library in Mural and Slate: the title with its buttons, the filters, and a second row with the lists
 * the app keeps by itself (Liked, Downloaded ...) or the chosen filter's own choices. The sort row stands below it.
 */

package com.metrolist.shared.ui.metroloop.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import com.metrolist.shared.constants.AlbumFilter
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.filter_all
import com.metrolist.shared.generated.resources.filter_library
import com.metrolist.shared.generated.resources.liked
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.playlist_direction_ascending
import com.metrolist.shared.generated.resources.playlist_direction_descending
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.LibraryContentSort
import com.metrolist.shared.settings.LibraryFilterType
import com.metrolist.shared.settings.LibrarySorting
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.menuAnchorSemantics
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.ExpressiveSelectionMenu
import com.metrolist.shared.ui.menu.trackPressPosition
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleSpacing
import com.metrolist.shared.ui.metroloop.home.readableInk
import com.metrolist.shared.ui.screens.LibraryAutoPlaylist
import com.metrolist.shared.ui.screens.LibraryContentText
import com.metrolist.shared.ui.screens.LibraryFilter
import com.metrolist.shared.ui.screens.LibrarySortType
import com.metrolist.shared.ui.screens.defaultDirection
import com.metrolist.shared.ui.screens.isAvailableFor
import org.jetbrains.compose.resources.stringResource

private val InkDark = Color(0xFF141416)

/** One button in a row of filters or lists. */
class LibraryChoice(
    val label: String,
    val selected: Boolean = false,
    /** A list to open rather than a filter to choose. */
    val opens: Boolean = false,
    val dot: Color? = null,
    val badge: String? = null,
    val onLongClick: (() -> Unit)? = null,
    val onClick: () -> Unit,
)

/** The dot in front of an automatic list's name in Mural. */
internal fun autoListColor(type: String): Color =
    when (type) {
        "liked" -> Color(0xFFE0245E)
        "downloaded" -> Color(0xFFD9822B)
        "top100" -> Color(0xFF2F9E5B)
        "cached" -> Color(0xFF5867C9)
        "uploaded" -> Color(0xFF2F86D6)
        else -> Color(0xFF7A7D86)
    }

/** The filters in reading order; null is everything. */
internal fun libraryFilters(hidePodcasts: Boolean): List<LibraryFilter?> =
    buildList {
        add(null)
        add(LibraryFilter.PLAYLISTS)
        add(LibraryFilter.ARTISTS)
        add(LibraryFilter.ALBUMS)
        if (!hidePodcasts) add(LibraryFilter.PODCASTS)
        // T128: Metrolist's Downloaded and Liked filters, where its own chip row has them
        add(LibraryFilter.DOWNLOADED)
        add(LibraryFilter.LIKED)
        add(LibraryFilter.TRACKS)
    }

/** The automatic lists as buttons: a tap opens one, a long press its menu. */
internal fun autoListChoices(
    playlists: List<LibraryAutoPlaylist>,
    onOpen: (String) -> Unit,
    onMenu: ((LibraryAutoPlaylist) -> Unit)?,
): List<LibraryChoice> =
    playlists.map { playlist ->
        LibraryChoice(
            label = playlist.title,
            opens = true,
            dot = autoListColor(playlist.type),
            badge = playlist.badge,
            onLongClick = onMenu?.let { menu -> { menu(playlist) } },
            onClick = { onOpen(playlist.type) },
        )
    }

/** The Albums filter's own choice between liked albums and every album in the library. */
@Composable
internal fun albumChoices(): List<LibraryChoice> {
    val liked = stringResource(Res.string.liked)
    val library = stringResource(Res.string.filter_library)
    return AlbumFilter.entries.map { filter ->
        LibraryChoice(
            label = if (filter == AlbumFilter.LIKED) liked else library,
            selected = Settings.shared.albumFilter == filter,
            onClick = { Settings.shared.albumFilter = filter },
        )
    }
}

/**
 * The title, the filters and the [second] row. [bleed] is the side padding of the list this stands in: the rows scroll out
 * past it to the screen's edge. The search is in the bottom bar (T114), or behind a button among the
 * [actions] where that bar is not drawn (T133). On a phone held sideways the title and the filters share one line (T133).
 */
@Composable
fun LibraryTop(
    look: HomeLook,
    text: LibraryContentText,
    selectedFilter: LibraryFilter?,
    onFilterChange: (LibraryFilter?) -> Unit,
    second: List<LibraryChoice>,
    actions: @Composable () -> Unit = {},
    bleed: Dp = 0.dp,
) {
    val all = stringResource(Res.string.filter_all)
    val filters =
        libraryFilters(Settings.shared.hidePodcasts).map { filter ->
            LibraryChoice(
                label = filter?.let { text.filterLabels.getValue(it) } ?: all,
                selected = filter == selectedFilter,
                onClick = { if (filter != selectedFilter) onFilterChange(filter) },
            )
        }
    val slate = look.style == HomeStyle.HOME_B
    val low = isLowSidewaysWindow()
    Column(Modifier.bleed(bleed).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (slate) 14.dp else 10.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(start = LIBRARY_HEADER_SIDE + (if (slate) 8.dp else 0.dp), end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (low) {
                BoxWithConstraints(Modifier.weight(1f)) {
                    val line = maxWidth
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LibraryTitle(look, Modifier.widthIn(max = lowTitleMaxWidth(line)), low = true)
                        Box(Modifier.weight(1f)) { ChoiceRow(look, filters, side = 8.dp) }
                    }
                }
            } else {
                LibraryTitle(look, Modifier.weight(1f))
            }
            actions()
        }
        if (!low) ChoiceRow(look, filters)
        // Its own place per filter: the albums' two choices must not open scrolled to where the lists were.
        if (second.isNotEmpty()) key(selectedFilter) { ChoiceRow(look, second) }
    }
}

/** A plain icon with a 48 dp touch area, as at the top of Slate's Home. */
@Composable
fun LibraryIconButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp),
        colors = IconButtonDefaults.iconButtonColors(contentColor = tint),
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(26.dp))
    }
}

/** The page's name at the style's title size, shrinking only when a long word or large text would not fit. */
@Composable
private fun LibraryTitle(
    look: HomeLook,
    modifier: Modifier,
    low: Boolean = false,
) {
    val slate = look.style == HomeStyle.HOME_B
    val largest =
        when {
            low -> 34.sp
            slate -> 54.sp
            else -> 60.sp
        }
    // The smallest size does not grow with the phone's text size, or a long word would be cut off at large text.
    val smallest = (24f / LocalDensity.current.fontScale.coerceAtLeast(1f)).sp
    Text(
        stringResource(Res.string.filter_library),
        modifier = modifier.semantics { heading() },
        color = if (slate) look.ink else look.accent,
        fontFamily = homeTitleFamily(look.style),
        fontWeight = if (slate) FontWeight.Bold else FontWeight.Black,
        letterSpacing = homeTitleSpacing(look.style, if (slate) -0.05f else -0.06f).em,
        lineHeight = 1.15.em,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = smallest, maxFontSize = largest, stepSize = 1.sp),
    )
}

@Composable
internal fun ChoiceRow(
    look: HomeLook,
    choices: List<LibraryChoice>,
    // In Slate the buttons start on the sheet's edge below them.
    side: Dp = if (look.style == HomeStyle.HOME_B) librarySheetSide() else LIBRARY_HEADER_SIDE,
) {
    val slate = look.style == HomeStyle.HOME_B
    // Opens with the chosen one in view, its neighbour before it still showing.
    val chosen = choices.indexOfFirst { it.selected }
    val state = rememberLazyListState((chosen - 1).coerceAtLeast(0))
    // Back chooses All without a tap on it, so the row follows.
    LaunchedEffect(chosen) {
        val layout = state.layoutInfo
        if (chosen < 0 || layout.visibleItemsInfo.isEmpty()) return@LaunchedEffect
        val item = layout.visibleItemsInfo.firstOrNull { it.index == chosen }
        val inView = item != null && item.offset >= 0 && item.offset + item.size <= layout.viewportEndOffset
        if (!inView) state.animateScrollToItem((chosen - 1).coerceAtLeast(0))
    }
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = side),
        horizontalArrangement = Arrangement.spacedBy(if (slate) 8.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(choices) { ChoiceButton(look, it) }
    }
}

@Composable
private fun ChoiceButton(
    look: HomeLook,
    choice: LibraryChoice,
) {
    val slate = look.style == HomeStyle.HOME_B
    val fill =
        when {
            !choice.selected -> if (slate) look.panel else libraryFill(look)
            slate -> look.panelDark
            else -> look.ink
        }
    val ink = readableInk(fill, InkDark, Color.White)
    val shape = if (slate) RoundedCornerShape(2.dp) else CircleShape
    val longLabel = stringResource(Res.string.more_options).takeIf { choice.onLongClick != null }
    val surface =
        if (slate) {
            // The chosen panel stands a little forward.
            Modifier.offset(y = if (choice.selected) (-3).dp else 0.dp).homeBPanel(look, dark = choice.selected)
        } else {
            Modifier.background(fill, shape)
        }
    Row(
        surface
            .clip(shape)
            .combinedClickable(
                role = if (choice.opens) Role.Button else Role.Tab,
                onLongClickLabel = longLabel,
                onLongClick = choice.onLongClick,
                onClick = choice.onClick,
            ).semantics { if (!choice.opens) selected = choice.selected }
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!slate && choice.dot != null) Box(Modifier.size(10.dp).background(choice.dot, CircleShape))
        Text(
            choice.label,
            modifier = Modifier.widthIn(max = 220.dp),
            color = ink,
            fontSize = 14.5.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        choice.badge?.let { Text(it, color = ink, fontSize = 12.5.sp, lineHeight = 16.sp, maxLines = 1) }
    }
}

/** One quiet line above the covers: what they are sorted by, which way, and covers or rows. */
@Composable
internal fun LibrarySortRow(
    text: LibraryContentText,
    selectedFilter: LibraryFilter?,
    sortType: LibrarySortType,
    isGridView: Boolean,
    onGridViewChange: (Boolean) -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    var expanded by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(IntOffset.Zero) }
    val sortingFilter = selectedFilter?.let { LibraryFilterType.valueOf(it.name) } ?: LibraryFilterType.ALL
    val sorting = Settings.shared.librarySorting(sortingFilter)
    val ascending = sorting.direction == SortDirection.ASCENDING
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f, fill = false).trackPressPosition { menuOffset = it.round() }) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(2.dp))
                        .clickable { expanded = true }
                        .menuAnchorSemantics(expanded)
                        .heightIn(min = 48.dp)
                        .widthIn(min = 48.dp)
                        .padding(end = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text.sortLabels.getValue(sortType),
                        color = ink,
                        fontSize = 14.5.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                ExpressiveSelectionMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    anchorOffset = menuOffset,
                    options = LibrarySortType.entries.filter { it.isAvailableFor(selectedFilter) },
                    selectedOption = sortType,
                    optionLabel = { text.sortLabels.getValue(it) },
                    onOptionSelected = { option ->
                        Settings.shared.setLibrarySorting(
                            sortingFilter,
                            LibrarySorting(LibraryContentSort.valueOf(option.name), option.defaultDirection),
                        )
                    },
                )
            }
            if (sortType != LibrarySortType.MANUAL) {
                LibraryIconButton(
                    icon = if (ascending) MetrolistIcons.Outlined.KeyboardArrowUp else MetrolistIcons.Outlined.KeyboardArrowDown,
                    label =
                        stringResource(
                            if (ascending) Res.string.playlist_direction_ascending else Res.string.playlist_direction_descending,
                        ),
                    tint = ink,
                    onClick = {
                        val flipped = if (ascending) SortDirection.DESCENDING else SortDirection.ASCENDING
                        Settings.shared.setLibrarySorting(sortingFilter, sorting.copy(direction = flipped))
                    },
                )
            }
        }
        // The icon, not its touch area, lines up with the covers' edge.
        LibraryIconButton(
            icon = if (isGridView) MetrolistIcons.AutoMirrored.Outlined.List else MetrolistIcons.Default.GridView,
            label = if (isGridView) text.list else text.grid,
            tint = ink,
            onClick = { onGridViewChange(!isGridView) },
            modifier = Modifier.offset(x = 11.dp),
        )
    }
}

/** Takes [side] more room on both sides than the parent gives, so a row can scroll out to the screen's edge. */
private fun Modifier.bleed(side: Dp): Modifier =
    layout { measurable, constraints ->
        val extra = side.roundToPx()
        val placeable = measurable.measure(constraints.offset(horizontal = extra * 2))
        layout(constraints.constrainWidth(placeable.width - extra * 2), placeable.height) { placeable.place(-extra, 0) }
    }
