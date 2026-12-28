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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_next_song
import com.metrolist.shared.generated.resources.metroloop_next_up
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.unknown
import com.metrolist.shared.playback.LocalPlayerSession
import com.metrolist.shared.playback.SleepTimerState
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.nextQueueIndex
import com.metrolist.shared.ui.components.rememberTrackMarquee
import com.metrolist.shared.ui.components.sliders.collectPlaybackDisplayState
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.metroloop.home.rememberHomeLook
import com.metrolist.shared.ui.metroloop.immersive.immersiveCardHidden
import com.metrolist.shared.ui.metroloop.layout.MetroLoopActionRow
import com.metrolist.shared.ui.metroloop.layout.MetroLoopCodecBadge
import com.metrolist.shared.ui.metroloop.layout.MetroLoopPlayerControls
import com.metrolist.shared.ui.metroloop.layout.MetroLoopTitleActions
import com.metrolist.shared.ui.metroloop.layout.SidewaysCodec
import com.metrolist.shared.ui.metroloop.layout.SidewaysCodecSpot
import com.metrolist.shared.ui.metroloop.layout.SidewaysDeckSizes
import com.metrolist.shared.ui.metroloop.layout.SidewaysNextText
import com.metrolist.shared.ui.metroloop.layout.inStyleTitleFont
import com.metrolist.shared.ui.metroloop.layout.metroLoopCodecLabel
import com.metrolist.shared.ui.metroloop.layout.planSidewaysRow
import com.metrolist.shared.ui.metroloop.layout.planSidewaysTitleActions
import com.metrolist.shared.ui.metroloop.layout.sidewaysDeckSizes
import com.metrolist.shared.ui.metroloop.layout.sidewaysFullDeckSizes
import com.metrolist.shared.ui.metroloop.motion.metroLoopBlurIn
import com.metrolist.shared.ui.player.LocalPlayerContentActive
import com.metrolist.shared.ui.player.LocalPlayerPositionActive
import com.metrolist.shared.ui.player.PlayerArtistLine
import com.metrolist.shared.ui.player.PlayerArtworkCrossfade
import com.metrolist.shared.ui.player.PlayerProgressSlider
import com.metrolist.shared.ui.player.collectWhilePlayerActive
import com.metrolist.shared.viewmodels.PlayerViewModel
import com.metrolist.shared.youtube.playback.PlaybackResource
import org.jetbrains.compose.resources.stringResource
import com.metrolist.shared.ui.metroloop.layout.SidewaysNextLine as NextLineHeight

/**
 * MetroLoop: T134. The Ander player on a phone held sideways, drawn inside Metrolist's LandscapePlayerContent and, while the
 * queue is open beside the player, its TabletPlayerContent. One value for both, so each needs one parameter; null on tablets, TVs
 * and in one column, where nothing of this applies. The rules are in ui/metroloop/layout/MetroLoopSidewaysPlan.kt.
 * Stable: every property is a value or a stable holder, and the instance is remembered by its inputs, like [MetroLoopScene].
 */
@Stable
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
    val queueBeside: Boolean,
    private val insets: WindowInsets,
) {
    private val style get() = scene.player.style

    /** The Ander controls and layout are on. With them off a phone still gets its song-change transition on the cover. */
    val deck: Boolean get() = style.phone

    /** Immersive's full-bleed art stands in for the cover card. With the queue open there is no room for it and the card is back. */
    val fullBleed: Boolean get() = style.immersiveCapable && !queueBeside

    /** Same insets as Metrolist's (cutouts and the bars that show, on every side). */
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

    /** MetroLoop: T147 beside the queue the deck keeps its hand sizes and has no Next line: the queue says what is next. */
    @Composable
    fun sizes(
        paneWidth: Dp,
        height: Dp,
    ): SidewaysDeckSizes =
        if (queueBeside) {
            sidewaysDeckSizes(paneWidth, height, row.size)
        } else {
            sidewaysFullDeckSizes(paneWidth, height, row.size, LocalDensity.current, showsNext = !isListenTogetherGuest)
        }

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

    /** Call it at each [SidewaysCodecSpot]; it draws at the chosen one only. At the seek bar it is the slider's `betweenTimes`. */
    @Composable
    fun Codec(
        at: SidewaysCodecSpot,
        contentColor: Color,
        centered: Boolean = at == SidewaysCodecSpot.SEEK_BAR,
        sizes: SidewaysDeckSizes? = null,
    ) {
        if (!deck || at != SidewaysCodec) return
        MetroLoopCodecBadge(
            label = playbackResource?.let { metroLoopCodecLabel(it.codecs, it.mimeType, it.bitrate) },
            contentColor = contentColor,
            centered = centered,
            fontSize = sizes?.text?.codec ?: TextUnit.Unspecified,
        )
    }

    /** What the seek bar puts between its times. */
    @Composable
    fun betweenTimes(
        contentColor: Color,
        sizes: SidewaysDeckSizes? = null,
    ): @Composable () -> Unit = { Codec(SidewaysCodecSpot.SEEK_BAR, contentColor, sizes = sizes) }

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
                        style = MaterialTheme.typography.titleLarge.inStyleTitleFont(),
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
                        isExplicit = song?.isExplicit == true,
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
                betweenTimes = betweenTimes(contentColor),
                isLive = uiState.isLive,
            )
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
        contentColor: Color,
    ) {
        Column {
            ActionButtons(
                sizes = sizes,
                isLiked = isLiked,
                onToggleLike = onToggleLike,
                onLyricsClick = onLyricsClick,
                sleepTimerState = sleepTimerState,
                onSleepTimerClick = onSleepTimerClick,
                onQueueClick = onQueueClick,
                onMenuClick = onMenuClick,
            )
            // The room stays while there is no next song, so the buttons above never move.
            if (sizes.next > 0.dp) {
                Box(Modifier.fillMaxWidth().height(sizes.next)) {
                    val queue = rememberNextLineQueue(uiState)
                    nextUp(queue, queue.nextQueueIndex(), isListenTogetherGuest)?.let { song ->
                        SidewaysNextLine(song.title, song.artists, contentColor, onQueueClick, Modifier.fillMaxSize())
                    }
                }
            }
        }
    }

    /** MetroLoop: T147 the resting poster, over the whole player. */
    @Composable
    fun RestingPoster(
        song: PlayerViewModel.SongUiModel?,
        duration: Long,
        contentColor: Color,
    ) {
        // Nothing below, the clock of the time left included, runs until the poster comes.
        if (!deck || song == null || !scene.resting.onScreen) return
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val (left, right) = with(density) { insets.getLeft(this, direction).toDp() to insets.getRight(this, direction).toDp() }
        val coverOnTheLeft = direction == LayoutDirection.Ltr
        // The same resolved look Home wears. The classic Home has none and gets Mural's poster, the player's own picture.
        val home = rememberHomeLook(lookShown = true, cover = null)
        val slateAccent = home?.takeIf { it.style == HomeStyle.HOME_B }?.accent
        val look =
            remember(slateAccent, fullBleed, style, home?.style) {
                slateAccent?.let(::slateResting)
                    ?: muralResting(
                        coverShape(RoundedCornerShape(16.dp)).takeUnless { fullBleed },
                        home?.style ?: HomeStyle.METROLIST,
                    )
            }
        val second by viewModel.currentPosition.collectPlaybackDisplayState(LocalPlayerPositionActive.current, WholeSeconds)
        RestingPoster(
            state = scene.resting,
            look = look,
            words =
                RestingWords(
                    key = song.id,
                    title = song.title,
                    artist = song.artists.joinToString(", ") { it.name },
                    coverUrl = song.displayThumbnail,
                    timed = !uiState.isLive && duration > 0L,
                ),
            contentColor = contentColor,
            coverInset = if (coverOnTheLeft) left else right,
            deckInset = if (coverOnTheLeft) right else left,
            songProgress = { if (duration > 0L) second * 1000f / duration else 0f },
            secondsLeft = { restingSecondsLeft(duration, second * 1000L) },
        )
    }

    @Composable
    private fun ActionButtons(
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

/** One instance: a new one would restart the collection. */
private val WholeSeconds: (Long) -> Long = { it / 1000L }

/** MetroLoop: T147 the bigger words of the sideways deck, or null for Metrolist's own. */
@Composable
internal fun SidewaysDeckSizes.titleStyle(): TextStyle? =
    if (!large) {
        null
    } else {
        MaterialTheme.typography.titleLarge
            .copy(fontSize = text.title, lineHeight = text.titleLine)
            .inStyleTitleFont()
    }

@Composable
internal fun SidewaysDeckSizes.artistStyle(): TextStyle? =
    if (!large) null else MaterialTheme.typography.bodyMedium.copy(fontSize = text.artist, lineHeight = text.artistLine)

@Composable
internal fun SidewaysDeckSizes.timeStyle(): TextStyle? =
    if (!large) null else MaterialTheme.typography.labelLarge.copy(fontSize = text.time, lineHeight = text.timeLine)

/**
 * MetroLoop: T147 what plays next, under the action row. A tap opens the queue. Compose lets a finger miss a small target by up to half
 * of what it lacks to 48 dp, unless it hits another button, so this line answers to 48 dp while it looks smaller.
 */
@Composable
internal fun SidewaysNextLine(
    title: String,
    artists: String,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberMetrolistHaptics()
    val label = stringResource(Res.string.metroloop_next_up)
    val song = if (artists.isBlank()) title else stringResource(Res.string.metroloop_next_song, title, artists)
    val text =
        remember(label, song, contentColor) {
            buildAnnotatedString {
                withStyle(SpanStyle(color = contentColor, fontWeight = FontWeight.SemiBold)) { append(label) }
                append(' ')
                append(song)
            }
        }
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClickLabel = stringResource(Res.string.queue), role = Role.Button) {
                haptics.perform(HapticEvent.PRESS)
                onClick()
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = SidewaysNextText, lineHeight = NextLineHeight),
            color = contentColor.copy(alpha = 0.82f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The queue the Next line reads: the player's own, or the saved one until that has loaded ([withSavedQueue]). */
@Composable
private fun rememberNextLineQueue(uiState: PlayerViewModel.PlayerUiState): PlayerViewModel.PlayerUiState {
    val session = LocalPlayerSession.current
    if (uiState.queueItems.isNotEmpty() || session == null) return uiState
    val songs by session.queueSongs.collectWhilePlayerActive()
    val index by session.currentMediaItemIndex.collectWhilePlayerActive()
    return remember(uiState, songs, index) { uiState.withSavedQueue(songs, index) }
}
