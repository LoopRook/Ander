/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0.
 */

package com.metrolist.shared.ui.metroloop.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.unknown
import com.metrolist.shared.playback.SleepTimerState
import com.metrolist.shared.ui.components.rememberTrackMarquee
import com.metrolist.shared.ui.metroloop.immersive.immersiveCardHidden
import com.metrolist.shared.ui.metroloop.layout.MetroLoopActionRow
import com.metrolist.shared.ui.metroloop.layout.MetroLoopCodecBadge
import com.metrolist.shared.ui.metroloop.layout.MetroLoopPlayerControls
import com.metrolist.shared.ui.metroloop.layout.MetroLoopTitleActions
import com.metrolist.shared.ui.metroloop.layout.SidewaysCodec
import com.metrolist.shared.ui.metroloop.layout.SidewaysCodecSpot
import com.metrolist.shared.ui.metroloop.layout.SidewaysDeckSizes
import com.metrolist.shared.ui.metroloop.layout.metroLoopCodecLabel
import com.metrolist.shared.ui.metroloop.layout.planSidewaysRow
import com.metrolist.shared.ui.metroloop.layout.planSidewaysTitleActions
import com.metrolist.shared.ui.metroloop.layout.sidewaysDeckSizes
import com.metrolist.shared.ui.metroloop.motion.metroLoopBlurIn
import com.metrolist.shared.ui.player.LocalPlayerContentActive
import com.metrolist.shared.ui.player.PlayerArtistLine
import com.metrolist.shared.ui.player.PlayerArtworkCrossfade
import com.metrolist.shared.ui.player.PlayerProgressSlider
import com.metrolist.shared.viewmodels.PlayerViewModel
import com.metrolist.shared.youtube.playback.PlaybackResource
import org.jetbrains.compose.resources.stringResource

/**
 * MetroLoop: T134. The Ander player on a phone held sideways, drawn inside Metrolist's LandscapePlayerContent and, while the
 * queue is open beside the player, its TabletPlayerContent. One value for both, so each needs one parameter; null on tablets, TVs
 * and in one column, where nothing of this applies. The rules are in ui/metroloop/layout/MetroLoopSidewaysPlan.kt.
 */
internal class MetroLoopSideways(
    private val scene: MetroLoopScene,
    private val viewModel: PlayerViewModel,
    private val uiState: PlayerViewModel.PlayerUiState,
    private val crossfade: PlayerArtworkCrossfade,
    private val artworkReady: Boolean,
    private val playbackResource: PlaybackResource?,
    private val isListenTogetherGuest: Boolean,
    private val castAvailable: Boolean,
    private val isCasting: Boolean,
    private val onCastClick: () -> Unit,
    /** The queue panel is open beside the player. */
    private val queueBeside: Boolean,
    private val insets: WindowInsets,
) {
    private val style get() = scene.player.style

    /** The Ander controls and layout are on. With them off a phone still gets its song-change transition on the cover. */
    val deck: Boolean get() = style.phone

    /** Immersive's full-bleed art stands in for the cover card. With the queue open there is no room for it and the card is back. */
    val fullBleed: Boolean get() = style.immersiveCapable && !queueBeside

    /** Same insets as Metrolist's (cutouts and bars on every side), plus the room of the status bar Immersive hides. */
    val insetsModifier: Modifier get() = Modifier.windowInsetsPadding(insets)

    val titleWeight: FontWeight? get() = if (deck) FontWeight.Normal else null

    fun titleBlurIn(songId: String?): Modifier = Modifier.metroLoopBlurIn(key = songId, enabled = deck && style.style.textBlurIn)

    fun coverShape(stock: Shape): Shape = style.artworkShape ?: stock

    /** With [MetroLoopSwipe.slideEnabled] false the swipe only changes the song and the transition plays. */
    fun swipe(
        swipeEnabled: Boolean,
        hasArtwork: Boolean,
        showVideoSurface: Boolean,
        usesFullscreenThumbnail: Boolean,
        usesCanvasThumbnail: Boolean,
    ): MetroLoopSwipe =
        scene.swipe(
            swipeEnabled = swipeEnabled,
            hasArtwork = hasArtwork,
            showVideoSurface = showVideoSurface,
            usesFullscreenThumbnail = usesFullscreenThumbnail,
            usesCanvasThumbnail = usesCanvasThumbnail,
            artworkBesideTitle = false,
            videoCollapsed = false,
            showActiveLyrics = queueBeside,
        )

    /** The cover with its song-change transition, and the animated cover over it. */
    @Composable
    fun Cover(
        artworkUrl: String,
        size: Dp,
        stockShape: Shape,
        artworkOverlay: @Composable (Modifier) -> Unit,
    ) {
        Box(Modifier.requiredSize(size).clip(coverShape(stockShape)).immersiveCardHidden(fullBleed)) {
            scene.artworkCard(
                uiState = uiState,
                artworkUrl = artworkUrl,
                artworkReady = artworkReady,
                crossfade = crossfade,
                positionFlow = viewModel.currentPosition,
                alone = queueBeside,
            )
            // The full-bleed art plays the animated cover; it has one renderer, so never both.
            if (!fullBleed) artworkOverlay(Modifier.fillMaxSize())
        }
    }

    private val row get() = planSidewaysRow(isListenTogetherGuest, castAvailable)

    fun sizes(
        paneWidth: Dp,
        height: Dp,
    ): SidewaysDeckSizes = sidewaysDeckSizes(paneWidth, height, row.size)

    @Composable
    fun TitleActions(
        sizes: SidewaysDeckSizes,
        canExpandLyrics: Boolean,
        isLiked: Boolean,
        onToggleLike: () -> Unit,
        onShowLyricsMenu: () -> Unit,
    ) {
        MetroLoopTitleActions(
            actions = planSidewaysTitleActions(uiState.isLyricsVisible, canExpandLyrics),
            isLyricsExpanded = uiState.isLyricsExpanded,
            onToggleLyricsExpanded = { viewModel.setLyricsExpanded(!uiState.isLyricsExpanded) },
            onShowLyricsMenu = onShowLyricsMenu,
            onShowPlayerMenu = {},
            squish = style.style.pressSquish,
            isLiked = isLiked,
            onToggleLike = onToggleLike,
            buttonSize = sizes.title,
        )
    }

    /** Call it at each [SidewaysCodecSpot]; it draws at the chosen one only. At the seek bar it goes right after the slider. */
    @Composable
    fun Codec(
        at: SidewaysCodecSpot,
        contentColor: Color,
    ) {
        if (!deck || at != SidewaysCodec) return
        MetroLoopCodecBadge(
            label = playbackResource?.let { metroLoopCodecLabel(it.codecs, it.mimeType, it.bitrate) },
            contentColor = contentColor,
            centered = at == SidewaysCodecSpot.SEEK_BAR,
            modifier = if (at == SidewaysCodecSpot.SEEK_BAR) Modifier.betweenTheTimes() else Modifier,
        )
    }

    @Composable
    fun Controls(
        sizes: SidewaysDeckSizes,
        isPlaying: Boolean,
        isLoading: Boolean,
        contentColor: Color,
        playPauseFocusRequester: FocusRequester?,
    ) {
        MetroLoopPlayerControls(
            isPlaying = isPlaying,
            isLoading = isLoading,
            showLoadingIndicator = true,
            onSkipPrevious = viewModel::previous,
            onTogglePlay = viewModel::togglePlayPause,
            onSkipNext = viewModel::next,
            isShuffleOn = uiState.isShuffleOn,
            onToggleShuffle = viewModel::toggleShuffle,
            repeatMode = uiState.repeatMode,
            onToggleRepeat = viewModel::toggleRepeat,
            contentColor = contentColor,
            squish = style.style.pressSquish,
            playButtonSize = sizes.play,
            playPauseFocusRequester = playPauseFocusRequester,
            skipButtonSize = sizes.skip,
            modeButtonSize = sizes.mode,
        )
    }

    /** The deck beside the open queue: a small cover on the title row, so the seek bar and the controls stay in view. */
    @Composable
    fun BesideQueue(
        sizes: SidewaysDeckSizes,
        coverSize: Dp,
        song: PlayerViewModel.SongUiModel?,
        isPlaying: Boolean,
        isLoading: Boolean,
        duration: Long,
        isLiked: Boolean,
        onToggleLike: () -> Unit,
        onNavigateToAlbum: (String) -> Unit,
        onNavigateToArtist: (String) -> Unit,
        contentColor: Color,
        artworkOverlay: @Composable (Modifier) -> Unit,
    ) {
        val active = LocalPlayerContentActive.current
        Column(Modifier.widthIn(max = 360.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                song?.displayThumbnail?.let { url ->
                    Cover(url, coverSize, RoundedCornerShape(16.dp), artworkOverlay)
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f).then(titleBlurIn(song?.id))) {
                    Text(
                        text = song?.title ?: stringResource(Res.string.unknown),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = titleWeight,
                        color = contentColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clipToBounds()
                                .clickable(enabled = song?.albumId != null) { song?.albumId?.let(onNavigateToAlbum) }
                                .then(song?.let { rememberTrackMarquee(it.id, active, 3000L) } ?: Modifier),
                    )
                    PlayerArtistLine(
                        artists = song?.artists,
                        onNavigateToArtist = onNavigateToArtist,
                        iterations = if (active) 1 else 0,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    )
                    Codec(SidewaysCodecSpot.UNDER_ARTIST, contentColor)
                }
                Spacer(Modifier.width(12.dp))
                TitleActions(sizes, canExpandLyrics = false, isLiked, onToggleLike, onShowLyricsMenu = {})
            }
            Spacer(Modifier.height(8.dp))
            PlayerProgressSlider(
                viewModel = viewModel,
                duration = duration,
                isPlaying = isPlaying,
                textBackgroundColor = contentColor,
                canSeek = !isListenTogetherGuest,
                isCasting = isCasting,
                songId = song?.id,
                timerTextStyle = MaterialTheme.typography.labelLarge,
                progressColor = contentColor,
                isLive = uiState.isLive,
            )
            Codec(SidewaysCodecSpot.SEEK_BAR, contentColor)
            if (!isListenTogetherGuest) {
                Spacer(Modifier.height(4.dp))
                Controls(sizes, isPlaying, isLoading, contentColor, playPauseFocusRequester = null)
            }
        }
    }

    @Composable
    fun ActionRow(
        sizes: SidewaysDeckSizes,
        isLiked: Boolean,
        onToggleLike: () -> Unit,
        onLyricsClick: () -> Unit,
        sleepTimerState: SleepTimerState,
        onSleepTimerClick: () -> Unit,
        onQueueClick: () -> Unit,
        onMenuClick: () -> Unit,
    ) {
        MetroLoopActionRow(
            plan = scene.plan.copy(row = row),
            isLyricsVisible = uiState.isLyricsVisible,
            onLyricsClick = onLyricsClick,
            sleepTimerState = sleepTimerState,
            onSleepTimerClick = onSleepTimerClick,
            onQueueClick = onQueueClick,
            isCasting = isCasting,
            onCastClick = onCastClick,
            onMenuClick = onMenuClick,
            squish = style.style.pressSquish,
            isLiked = isLiked,
            onToggleLike = onToggleLike,
            buttonSize = sizes.action,
            gap = sizes.actionGap,
            modifier = Modifier.padding(vertical = 4.dp),
        )
    }
}

/** Sets a line of text into the row of times just above it, and takes no height itself. */
private fun Modifier.betweenTheTimes(): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, 0) { placeable.place(0, -placeable.height - 2.dp.roundToPx()) }
    }
