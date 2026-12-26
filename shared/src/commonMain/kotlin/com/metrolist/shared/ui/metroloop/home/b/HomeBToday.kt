/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T51: "Three for today" in style B: heading plus three overlapping depth panels that tilt with page scroll.
 * Taps follow design doc section 3.3 (albums open their album page, songs play, artists open); long press opens the
 * app's bottom sheet menu with "Not today".
 */

package com.metrolist.shared.ui.metroloop.home.b

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_homeb_today_panel_desc
import com.metrolist.shared.generated.resources.metroloop_picks_not_today
import com.metrolist.shared.generated.resources.metroloop_picks_today
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.ModalBottomSheet
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.rememberModalSheetState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.MediaMenuModel
import com.metrolist.shared.ui.menu.MediaMenuSheetContent
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.metroloop.home.picks.HomePicksState
import com.metrolist.shared.ui.metroloop.home.picks.PickKind
import com.metrolist.shared.ui.metroloop.home.picks.TodayPick
import com.metrolist.shared.ui.metroloop.home.picks.describe
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.navigation.Navigator
import com.metrolist.shared.ui.navigation.Screen
import org.jetbrains.compose.resources.stringResource

private const val TODAY_PERSPECTIVE = 900f
private const val ANDROID_CAMERA_UNIT = 72f

// Zero-tilt projection of CSS (left: 4, top: 8, translateZ: -40) with perspective 900 at origin (196, 247.8).
private const val HEADING_X = 12.2f
private const val HEADING_Y = 18.2f
private const val HEADING_SP = 24f
private const val PANEL_PAD_TOP = 15f
private const val PANEL_PAD_X = 16f
private const val PANEL_BACK_LABEL_BOTTOM = 13f
private const val PANEL_BACK_PIC_GAP = 8f
private const val DETAIL_GAP_NEAR = 9f
private const val DETAIL_GAP_DEEPER = 10f
private const val TEXT_PIC_CLEARANCE = 4f
private const val TITLE_STEP_SP = 1f
private const val TITLE_LINE_HEIGHT_FACTOR = 0.92f
private const val DETAIL_MAX_LINES = 3
private const val DETAIL_SP = 11.5f
private const val DETAIL_LINE_HEIGHT_FACTOR = 1.35f

private val PanelClipShape = RoundedCornerShape(2.dp)
private val PanelInk = Color(0xFF141517)
private val PanelInkSoft = Color(0x99141517)
private val DarkPanelInk = Color(0xFFF1F1EF)
private val DarkPanelInkSoft = Color(0x9CF1F1EF)

/** T138: the scene in a sideways page: its [width] in design units. */
class SidewaysToday(
    val width: Float,
)

private const val SIDEWAYS_LEFT = 8f
private const val SIDEWAYS_SCENE_TOP = 46f

/** The part's height in a sideways page: the heading and the scene. */
const val HOME_B_TODAY_SIDEWAYS_HEIGHT = SIDEWAYS_SCENE_TOP + TODAY_SIDEWAYS_HEIGHT

@Composable
fun HomeBToday(
    state: HomePicksState,
    look: HomeLook,
    metrics: HomeBMetrics,
    sceneTop: Float,
    sceneHeight: Float,
    scroll: () -> Float,
    actions: HomeBActions,
    sideways: SidewaysToday? = null, // MetroLoop: T138
) {
    if (state.today.isEmpty()) return
    val spots =
        remember(state.today, sideways?.width) {
            if (sideways != null) todaySidewaysPanels(state.today, sideways.width) else todayPanels(state.today)
        }
    if (spots.isEmpty()) return
    val picksByKind = remember(state.today) { state.today.associateBy { it.kind } }
    val animationsOn = LocalHomeBAnimations.current
    val navigator = LocalNavigator.current
    var menuPick by remember { mutableStateOf<TodayPick?>(null) }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationX = if (sideways != null) 0f else sceneTiltX(sceneTop, sceneHeight, scroll(), animationsOn)
                cameraDistance = (TODAY_PERSPECTIVE / ANDROID_CAMERA_UNIT) * metrics.scale * density
                transformOrigin = TransformOrigin(0.5f, 0.5f)
            },
    ) {
        Text(
            text = stringResource(Res.string.metroloop_picks_today),
            color = look.ink,
            fontFamily = homeTitleFamily(HomeStyle.HOME_B),
            fontWeight = FontWeight.Bold,
            fontSize = (HEADING_SP * metrics.scale).sp,
            letterSpacing = (-0.04).em,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .offset(
                        x = metrics.dp(if (sideways != null) SIDEWAYS_LEFT else HEADING_X),
                        y = metrics.dp(if (sideways != null) 0f else HEADING_Y),
                    ).padding(end = metrics.dp(if (sideways != null) SIDEWAYS_LEFT else PANEL_PAD_X))
                    .semantics { heading() },
        )

        for (place in spots) {
            val spot = if (sideways != null) place.copy(x = place.x + SIDEWAYS_LEFT, y = place.y + SIDEWAYS_SCENE_TOP) else place
            val pick = picksByKind[spot.kind] ?: continue
            TodayPanelCard(
                spot = spot,
                pick = pick,
                look = look,
                metrics = metrics,
                onTap = { handleTodayTap(pick, actions, navigator) },
                onLongPress = { menuPick = pick },
                onNotToday = { actions.notToday(pick.kind) },
                fitDetail = sideways != null,
            )
        }
    }

    menuPick?.let { pick ->
        TodayNotTodaySheet(
            pick = pick,
            onNotToday = {
                menuPick = null
                actions.notToday(pick.kind)
            },
            onDismiss = { menuPick = null },
        )
    }
}

@Composable
private fun TodayPanelCard(
    spot: PanelSpot,
    pick: TodayPick,
    look: HomeLook,
    metrics: HomeBMetrics,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onNotToday: () -> Unit,
    fitDetail: Boolean, // MetroLoop: T138 the lower sideways panels drop lines of the reason before it meets the title
) {
    val reason = pick.reason.describe()
    val notTodayLabel = stringResource(Res.string.metroloop_picks_not_today)
    val panelDesc = stringResource(Res.string.metroloop_homeb_today_panel_desc, pick.item.title, reason)
    val fontFamily = homeFontFamily()
    val titleFamily = homeTitleFamily(HomeStyle.HOME_B)
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    val titleColor = if (spot.dark) DarkPanelInk else PanelInk
    val detailColor = if (spot.dark) DarkPanelInkSoft else PanelInkSoft
    val padStart = spot.padStart
    // The boxes are sized in design units, so their text scales with the width too (and still follows the text-size setting).
    val textScale = metrics.scale
    val detailStyle =
        remember(fontFamily, detailColor, textScale) {
            TextStyle(
                color = detailColor,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (DETAIL_SP * textScale).sp,
                lineHeight = (DETAIL_SP * DETAIL_LINE_HEIGHT_FACTOR * textScale).sp,
            )
        }

    val titleMaxWidthPx = with(density) { metrics.dp(spot.w - padStart - PANEL_PAD_X).roundToPx().coerceAtLeast(1) }
    val detailWidthPx =
        with(density) {
            val widthDesign =
                if (spot.kind == PickKind.COME_BACK) {
                    spot.w - PANEL_PAD_X - spot.pictureWidth - PANEL_BACK_PIC_GAP
                } else {
                    spot.w - padStart - PANEL_PAD_X
                }
            metrics.dp(widthDesign).roundToPx().coerceAtLeast(1)
        }

    val (detailLines, fittedTitle) =
        remember(
            pick.item.title,
            reason,
            spot,
            titleMaxWidthPx,
            detailWidthPx,
            density.density,
            density.fontScale,
            fontFamily,
            titleFamily,
            textScale,
            fitDetail,
        ) {
            fun detailHeightPx(lines: Int) =
                textMeasurer
                    .measure(
                        text = reason,
                        style = detailStyle,
                        maxLines = lines,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = detailWidthPx),
                    ).size.height

            fun availableTitleHeightPx(lines: Int) =
                with(density) {
                    if (spot.kind == PickKind.COME_BACK) {
                        val bottomBandPx =
                            maxOf(
                                metrics.dp(spot.picture).roundToPx(),
                                detailHeightPx(lines) + metrics.dp(PANEL_BACK_LABEL_BOTTOM).roundToPx(),
                            )
                        metrics.dp(spot.h - PANEL_PAD_TOP - TEXT_PIC_CLEARANCE).roundToPx() - bottomBandPx
                    } else {
                        val gap = if (spot.kind == PickKind.SOMEWHERE_NEAR) DETAIL_GAP_NEAR else DETAIL_GAP_DEEPER
                        metrics.dp(spot.h - spot.picture - PANEL_PAD_TOP - gap - TEXT_PIC_CLEARANCE).roundToPx() - detailHeightPx(lines)
                    }
                }.coerceAtLeast(0).toFloat()
            val oneLineFloorPx = with(density) { (PANEL_TITLE_MIN_SP * TITLE_LINE_HEIGHT_FACTOR * textScale).sp.toPx() }
            val lines =
                if (fitDetail) {
                    (DETAIL_MAX_LINES downTo 2).firstOrNull { availableTitleHeightPx(it) >= oneLineFloorPx } ?: 1
                } else {
                    DETAIL_MAX_LINES
                }

            val title =
                fitTitleForBudget(
                    maxSp = spot.titleSp,
                    minSp = PANEL_TITLE_MIN_SP,
                    stepSp = TITLE_STEP_SP,
                    maxLines = PANEL_TITLE_MAX_LINES,
                    availableHeight = availableTitleHeightPx(lines),
                    oneLineFloorHeight = oneLineFloorPx,
                ) { sp, maxLines ->
                    val result =
                        textMeasurer.measure(
                            text = pick.item.title,
                            style =
                                TextStyle(
                                    fontFamily = titleFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (sp * textScale).sp,
                                    letterSpacing = (-0.05).em,
                                    lineHeight = (sp * TITLE_LINE_HEIGHT_FACTOR * textScale).sp,
                                ),
                            maxLines = maxLines,
                            overflow = TextOverflow.Ellipsis,
                            constraints = Constraints(maxWidth = titleMaxWidthPx),
                        )
                    val splits = splitsAWord(pick.item.title, (0 until result.lineCount - 1).map { result.getLineEnd(it) })
                    TitleMeasure(height = result.size.height.toFloat(), overflow = result.hasVisualOverflow || splits)
                }
            lines to title
        }

    val interactionSource = remember { MutableInteractionSource() }
    Box(
        Modifier
            .offset(x = metrics.dp(spot.x), y = metrics.dp(spot.y))
            .size(width = metrics.dp(spot.w), height = metrics.dp(spot.h))
            .homeBPanel(look, dark = spot.dark, highlight = true)
            .semantics(mergeDescendants = true) {
                contentDescription = panelDesc
                role = Role.Button
                customActions =
                    listOf(
                        CustomAccessibilityAction(notTodayLabel) {
                            onNotToday()
                            true
                        },
                    )
            }.combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onTap,
                onLongClick = onLongPress,
                onLongClickLabel = notTodayLabel,
            ),
    ) {
        Box(Modifier.fillMaxSize().clip(PanelClipShape)) {
            AsyncImage(
                url = pick.item.displayThumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.align(Alignment.BottomEnd).size(metrics.dp(spot.pictureWidth), metrics.dp(spot.picture)),
            )

            if (spot.kind == PickKind.COME_BACK) {
                Text(
                    text = pick.item.title,
                    color = titleColor,
                    fontFamily = titleFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (fittedTitle.sp * textScale).sp,
                    letterSpacing = (-0.05).em,
                    lineHeight = (fittedTitle.sp * TITLE_LINE_HEIGHT_FACTOR * textScale).sp,
                    maxLines = fittedTitle.maxLines,
                    overflow = if (fittedTitle.ellipsize) TextOverflow.Ellipsis else TextOverflow.Clip,
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(
                                start = metrics.dp(PANEL_PAD_X),
                                top = metrics.dp(PANEL_PAD_TOP),
                                end = metrics.dp(PANEL_PAD_X),
                            ),
                )
                Text(
                    text = reason,
                    style = detailStyle,
                    maxLines = detailLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(
                                start = metrics.dp(PANEL_PAD_X),
                                bottom = metrics.dp(PANEL_BACK_LABEL_BOTTOM),
                                end = metrics.dp(spot.pictureWidth + PANEL_BACK_PIC_GAP),
                            ),
                )
            } else {
                val gap = if (spot.kind == PickKind.SOMEWHERE_NEAR) DETAIL_GAP_NEAR else DETAIL_GAP_DEEPER
                Column(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(
                            start = metrics.dp(padStart),
                            top = metrics.dp(PANEL_PAD_TOP),
                            end = metrics.dp(PANEL_PAD_X),
                        ),
                ) {
                    Text(
                        text = pick.item.title,
                        color = titleColor,
                        fontFamily = titleFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (fittedTitle.sp * textScale).sp,
                        letterSpacing = (-0.05).em,
                        lineHeight = (fittedTitle.sp * TITLE_LINE_HEIGHT_FACTOR * textScale).sp,
                        maxLines = fittedTitle.maxLines,
                        overflow = if (fittedTitle.ellipsize) TextOverflow.Ellipsis else TextOverflow.Clip,
                    )
                    Spacer(Modifier.height(metrics.dp(gap)))
                    Text(
                        text = reason,
                        style = detailStyle,
                        maxLines = detailLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodayNotTodaySheet(
    pick: TodayPick,
    onNotToday: () -> Unit,
    onDismiss: () -> Unit,
) {
    val reason = pick.reason.describe()
    val notTodayLabel = stringResource(Res.string.metroloop_picks_not_today)
    val model =
        MediaMenuModel(
            title = pick.item.title,
            subtitle = reason,
            thumbnail = pick.item.displayThumbnailUrl,
            artistId = (pick.item as? ArtistItem)?.id,
            actionGroups =
                listOf(
                    listOf(
                        PlayerMenuAction(
                            icon = MetrolistIcons.Filled.VisibilityOff,
                            title = notTodayLabel,
                            onClick = onNotToday,
                        ),
                    ),
                ),
        )
    ModalBottomSheet(
        sheetState = rememberModalSheetState(),
        onDismissRequest = onDismiss,
    ) {
        MediaMenuSheetContent(model)
    }
}

private fun handleTodayTap(
    pick: TodayPick,
    actions: HomeBActions,
    navigator: Navigator,
) {
    when (todayTap(pick)) {
        TodayTap.OPEN_ALBUM -> actions.openAlbum(pick.item.id)
        TodayTap.OPEN_ARTIST -> actions.openArtist(pick.item.id)
        TodayTap.PLAY_SONG -> pick.item.asSongItem()?.let { actions.playSongs(listOf(it), 0) }
        TodayTap.OPEN_PLAYLIST -> openPlaylist(pick.item, navigator)
    }
}

private fun openPlaylist(
    item: YTItem,
    navigator: Navigator,
) {
    if (item is PlaylistItem) {
        navigator.navigate(Screen.Playlist(id = item.id, thumbnailHint = item.thumbnail))
    }
}

private fun YTItem.asSongItem(): SongItem? =
    when (this) {
        is SongItem -> this
        is EpisodeItem -> toSongItem()
        else -> null
    }
