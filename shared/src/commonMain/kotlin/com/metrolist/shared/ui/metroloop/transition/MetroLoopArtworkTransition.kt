// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.transition

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.zIndex
import com.metrolist.shared.ui.metroloop.SongTransitionKind
import com.metrolist.shared.ui.metroloop.anderfx.AnderFxRunLog
import com.metrolist.shared.ui.metroloop.anderfx.SongChangeEffect
import com.metrolist.shared.ui.metroloop.anderfx.SongChangeFrame
import com.metrolist.shared.ui.metroloop.anderfx.SongChangeShader
import com.metrolist.shared.ui.metroloop.anderfx.rememberSongChangeShader
import com.metrolist.shared.ui.metroloop.rememberResolvedStyle
import com.metrolist.shared.ui.player.PlayerArtworkCrossfade
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.TimeSource

/**
 * Song-change transition for the player artwork.
 *
 * METROLIST and NONE (motion off) render [metrolist] untouched. CLASSIC and the four Ander effects render two
 * artwork panes through [cover] and play on every track change: next, previous, automatic advance and an artwork
 * swipe. The swipe box turns its pane slide off in these modes ([playsOnSwipe]), and a swipe plays the same
 * transition as a button skip. The direction comes from the queue-index delta.
 *
 * @param enabled false while the player content is hidden or lyrics are showing: art changes in place.
 * @param artworkUrl the artwork URL the player shows now.
 * @param artworkReady true once that artwork belongs to the playing track and has loaded.
 * @param cover draws one artwork pane for a URL.
 * @param metrolist Metrolist's own artwork.
 * @param onVisibleArtworkUrl the URL of the pane that is on screen now: it changes when the incoming art is
 * revealed, not when the session starts. The full-bleed layer uses it to keep the title colours on the visible art.
 * @param active false draws [metrolist] whatever the style is (a caller whose artwork is covered by another transition
 * instance, so only one of them runs per change). Switching it recreates the session state, which is empty at rest.
 * @param stage MetroLoop: T129 where this transition announces its changes, so the background changes with it.
 * @param opaquePanes true for a cover that fills its pane with solid colour: the new pane is then drawn right over the old one,
 * which saves the offscreen group that see-through panes are summed in.
 * @param calmTopPx where white text begins on the pane itself, or null when no text sits on it.
 * @param calmHeadPx how far down white icons sit at the top of the pane itself, or null for none.
 */
@Composable
internal fun MetroLoopArtworkTransition(
    stage: SongChangeStage,
    tracker: ArtworkChangeTracker,
    enabled: Boolean,
    uiState: PlayerViewModel.PlayerUiState,
    artworkUrl: String?,
    artworkReady: Boolean,
    crossfade: PlayerArtworkCrossfade,
    positionFlow: StateFlow<Long>,
    cover: @Composable (url: String?, modifier: Modifier) -> Unit,
    metrolist: @Composable () -> Unit,
    modifier: Modifier = Modifier.fillMaxSize(),
    onVisibleArtworkUrl: (String?) -> Unit = {},
    active: Boolean = true,
    opaquePanes: Boolean = false,
    calmTopPx: (() -> Float)? = null,
    calmHeadPx: Float? = null,
) {
    val style = rememberResolvedStyle().transition
    val kind = if (active) style else SongTransitionKind.METROLIST
    when (kind) {
        SongTransitionKind.METROLIST, SongTransitionKind.NONE -> {
            metrolist()
        }

        SongTransitionKind.CLASSIC -> {
            ClassicArtwork(stage, tracker, enabled, uiState, artworkUrl, artworkReady, positionFlow, modifier, cover, onVisibleArtworkUrl)
        }

        SongTransitionKind.WET_INK,
        SongTransitionKind.PRINT_DOTS,
        SongTransitionKind.THICK_GLASS,
        SongTransitionKind.SOFT_COLOURS,
        -> {
            val effect = kind.songChangeEffect() ?: return
            AnderFxArtwork(
                stage = stage,
                tracker = tracker,
                enabled = enabled,
                uiState = uiState,
                artworkUrl = artworkUrl,
                artworkReady = artworkReady,
                crossfade = crossfade,
                positionFlow = positionFlow,
                modifier = modifier,
                cover = cover,
                onVisibleArtworkUrl = onVisibleArtworkUrl,
                opaquePanes = opaquePanes,
                calmTopPx = calmTopPx,
                calmHeadPx = calmHeadPx,
                effect = effect,
            )
        }
    }
}

private class LastTrack(
    var key: String?,
    var index: Int,
)

/** Reports each track change with its direction and cause, and each change of the displayed artwork URL. */
@Composable
private fun ArtworkChangeEffects(
    stage: SongChangeStage,
    tracker: ArtworkChangeTracker,
    enabled: Boolean,
    uiState: PlayerViewModel.PlayerUiState,
    artworkUrl: String?,
    positionFlow: StateFlow<Long>,
    onChange: (direction: Int, source: ArtworkChangeSource) -> Unit,
    onArtworkUrl: (String?) -> Unit,
) {
    val queueIndex = uiState.currentQueueIndex
    // Queue entry identity, as in ArtworkSwipeBox, so duplicate songs still count as a change.
    val queueId = uiState.queueItems.getOrNull(queueIndex)?.id
    val trackKey = queueId?.let { id -> "$id#${uiState.queueEntryKeys.getOrNull(queueIndex)}" }
    val queueSize by rememberUpdatedState(uiState.queueItems.size)
    val durationMs by rememberUpdatedState(uiState.duration)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOnChange by rememberUpdatedState(onChange)
    val currentOnArtworkUrl by rememberUpdatedState(onArtworkUrl)
    val last = remember { LastTrack(trackKey, queueIndex) }

    DisposableEffect(stage, enabled) {
        if (enabled) stage.lead()
        onDispose { if (enabled) stage.unlead() }
    }
    LaunchedEffect(positionFlow, enabled) {
        if (enabled) positionFlow.collect { tracker.onPosition(it, durationMs) }
    }
    // The track change comes first, then the artwork, so a session knows its direction before the art arrives.
    LaunchedEffect(trackKey, queueIndex) {
        val changed = trackKey != last.key
        val indexDirection = artworkChangeDirection(last.index, queueIndex, queueSize)
        last.key = trackKey
        last.index = queueIndex
        if (!changed) return@LaunchedEffect
        val change = tracker.consumeChangeFor(trackKey) // MetroLoop: T14b two instances watch one change
        // A swipe keeps the direction of the gesture: the index delta is wrong in RTL and on a 2-entry wrap.
        val direction = resolveArtworkDirection(change.swipeDirection, indexDirection)
        if (trackKey != null && currentEnabled) currentOnChange(direction, change.source)
    }
    LaunchedEffect(artworkUrl) { currentOnArtworkUrl(artworkUrl) }
}

private suspend fun awaitArtwork(
    ready: () -> Boolean,
    maxMs: Int = SONG_CHANGE_ART_WAIT_MAX_MS,
) {
    withTimeoutOrNull(maxMs.toLong()) { snapshotFlow(ready).first { it } }
}

// region Classic

@Immutable
private data class ClassicFrame(
    val generation: Int,
    val url: String?,
)

private class PendingFlip {
    var job: Job? = null

    /** MetroLoop: T129 what the background follows, from the skip until the new cover has landed. */
    var change: ClassicChange? = null
    var slide: Job? = null
}

/** Classic draws its own panes; this carries the same slide, on the same clock, to the background. */
private class ClassicChange(
    override val direction: Int,
    override val outgoingUrl: String?,
    private val incoming: () -> String?,
) : StagedChange {
    private val progressState = mutableFloatStateOf(0f)
    override val look: SongChangeLook get() = SongChangeLook.Slide
    override val progress: Float get() = progressState.floatValue
    override val incomingUrl: String? get() = incoming()

    suspend fun run() {
        animate(0f, 1f, animationSpec = tween(CLASSIC_SLIDE_MS, easing = FastOutSlowInEasing)) { value, _ ->
            progressState.floatValue = value
        }
    }
}

@Composable
private fun ClassicArtwork(
    stage: SongChangeStage,
    tracker: ArtworkChangeTracker,
    enabled: Boolean,
    uiState: PlayerViewModel.PlayerUiState,
    artworkUrl: String?,
    artworkReady: Boolean,
    positionFlow: StateFlow<Long>,
    modifier: Modifier,
    cover: @Composable (url: String?, modifier: Modifier) -> Unit,
    onVisibleArtworkUrl: (String?) -> Unit,
) {
    var frame by remember { mutableStateOf(ClassicFrame(0, artworkUrl)) }
    var direction by remember { mutableIntStateOf(1) }
    val pending = remember { PendingFlip() }
    val scope = rememberCoroutineScope()
    val currentReady = rememberUpdatedState(artworkReady)
    val currentUrl = rememberUpdatedState(artworkUrl)

    ArtworkChangeEffects(
        stage = stage,
        tracker = tracker,
        enabled = enabled,
        uiState = uiState,
        artworkUrl = artworkUrl,
        positionFlow = positionFlow,
        onChange = { changeDirection, source ->
            pending.job?.cancel()
            pending.job = null
            pending.slide?.cancel()
            pending.slide = null
            if (selectArtworkDriver(source, mixActive = false) == ArtworkDriver.NONE) {
                frame = frame.copy(url = currentUrl.value)
                pending.change?.let(stage::end)
            } else {
                direction = changeDirection
                val running = pending.change?.takeIf { stage.change === it }
                val landed = (running?.progress ?: 0f) >= SONG_CHANGE_VISIBLE_PROGRESS
                // Until the running slide is halfway, the background still shows the song before it.
                val outgoingUrl = if (running == null || landed) frame.url else running.outgoingUrl
                val change = ClassicChange(changeDirection, outgoingUrl) { currentUrl.value }
                stage.begin(change, fromIncoming = landed)
                pending.change = change
                // Rapid skips replace the waiting flip, so only the newest art ever slides in.
                val flip =
                    scope.launch(start = CoroutineStart.LAZY) {
                        awaitArtwork({ currentReady.value && stage.backgroundReady(currentUrl.value, coverComposed = false) })
                        frame = ClassicFrame(frame.generation + 1, currentUrl.value)
                        pending.slide =
                            scope.launch {
                                change.run()
                                stage.end(change)
                            }
                        if (pending.job === coroutineContext[Job]) pending.job = null
                    }
                pending.job = flip
                flip.start()
            }
        },
        onArtworkUrl = { url -> if (pending.job == null) frame = frame.copy(url = url) },
    )
    val currentOnVisible by rememberUpdatedState(onVisibleArtworkUrl)
    LaunchedEffect(frame.url) { currentOnVisible(frame.url) }
    DisposableEffect(stage) { onDispose { pending.change?.let(stage::end) } }
    AnimatedContent(
        targetState = frame,
        modifier = modifier.clipToBounds(),
        contentKey = { it.generation },
        transitionSpec = { classicArtworkTransform(direction) },
        label = "metroLoopClassicArtwork",
    ) { target ->
        cover(target.url, Modifier.fillMaxSize())
    }
}

// endregion

// region Ander effects

@Immutable
private data class SongChangeSession(
    val outSlot: Int,
    val inSlot: Int,
    val direction: Int,
    val driver: ArtworkDriver,
)

/** What the crossfade engine reports at one instant. */
private data class MixSample(
    val progress: Float,
    val currentIsIncoming: Boolean,
    val nextUrl: String?,
    val displayedUrl: String?,
)

/**
 * Two artwork panes ping-pong between outgoing and incoming, so the outgoing pane keeps its composition (no reload
 * flash) and the incoming pane loads while hidden. The old pane stays below the new one; both are drawn during the
 * change and the shader runs once per layer with its own role.
 *
 * One coroutine owns `progress` at a time: [driveJob] for the wall-clock drivers or [mixJob] for a crossfade. Both
 * are always stopped by [finishNow] before a new owner starts, and a session's end is decided in [settle], not by
 * effect ordering.
 */
@Stable
private class SongChangeController(
    private val scope: CoroutineScope,
    initialUrl: String?,
    private val effect: SongChangeEffect,
    private val stage: SongChangeStage,
    override val look: SongChangeLook,
    private val artworkReady: () -> Boolean,
    private val displayedUrl: () -> String?,
    private val crossfade: () -> PlayerArtworkCrossfade,
) : StagedChange {
    val urls = mutableStateListOf(initialUrl, initialUrl)
    var shown by mutableIntStateOf(0)
        private set
    var session by mutableStateOf<SongChangeSession?>(null)
        private set
    private val progressState = mutableFloatStateOf(1f)
    override val progress: Float get() = progressState.floatValue
    override val direction: Int get() = session?.direction ?: 1
    override val outgoingUrl: String? get() = session?.let { urls[it.outSlot] }
    override val incomingUrl: String? get() = session?.let { urls[it.inSlot] }
    private val warmTick = mutableIntStateOf(0)
    val warmVersion: Int get() = warmTick.intValue
    private var driveJob: Job? = null
    private var mixJob: Job? = null
    private var mixProgressLast = 0f
    private var mixCurrentIsIncoming = false
    private val mixGate = MixChangeGate()
    private val clock = TimeSource.Monotonic.markNow()
    private var runLog: AnderFxRunLog? = null

    private val nowMs: Long get() = clock.elapsedNow().inWholeMilliseconds

    private fun setUrl(
        slot: Int,
        url: String?,
    ) {
        if (urls[slot] != url) urls[slot] = url
    }

    private fun startRunLog() {
        runLog?.finish()
        runLog = AnderFxRunLog(effect.debugName).also { it.start() }
    }

    private fun finishRunLog() {
        runLog?.finish()
        runLog = null
    }

    fun recordDrawnFrame() {
        runLog?.recordFrame(moving = progressState.floatValue > 0f)
    }

    fun onArtworkUrl(url: String?) {
        val current = session
        if (current == null) {
            setUrl(shown, url)
        } else if (current.driver != ArtworkDriver.MIX) {
            // During a crossfade the panes follow the engine's own samples instead.
            setUrl(current.inSlot, url)
        }
    }

    fun onChange(
        direction: Int,
        source: ArtworkChangeSource,
        latestUrl: String?,
    ) {
        val mixInProgress = session?.driver == ArtworkDriver.MIX || crossfade().nextArtworkUrl != null
        val mixActive = mixGate.routesToMix(mixInProgress, nowMs)
        when (selectArtworkDriver(source, mixActive)) {
            ArtworkDriver.NONE -> {
                finishNow()
            }

            ArtworkDriver.MIX -> {
                Unit
            }

            ArtworkDriver.MANUAL_SKIP -> {
                beginOrRetarget(direction, ArtworkDriver.MANUAL_SKIP, latestUrl)
            }

            ArtworkDriver.NATURAL -> {
                beginOrRetarget(direction, ArtworkDriver.NATURAL, latestUrl)
            }
        }
    }

    /** The new art is ready and sits in the incoming pane. */
    private fun coverReady(): Boolean {
        val current = session ?: return true
        return artworkReady() && urls[current.inSlot] == displayedUrl()
    }

    /** The new art is ready, and the background has its colours. */
    private fun incomingReady(): Boolean = coverReady() && stage.backgroundReady(incomingUrl)

    private fun beginOrRetarget(
        direction: Int,
        driver: ArtworkDriver,
        latestUrl: String?,
    ) {
        var current = session
        if (current != null && current.driver == ArtworkDriver.MIX) {
            finishNow()
            current = null
        }
        if (current != null) {
            val outSlot =
                skipOutgoingSlot(
                    runningIncoming = current.inSlot,
                    runningOutgoing = current.outSlot,
                    shown = shown,
                    progress = progressState.floatValue,
                    incomingReady = incomingReady(),
                )
            if (outSlot == current.outSlot) {
                // Before halfway, or while the new art is not ready: keep the old cover as the outgoing one and aim at
                // the newest artwork, so a second skip never jumps to the full new cover.
                session = current.copy(direction = direction, driver = driver)
                setUrl(current.inSlot, latestUrl)
                progressState.floatValue = 0f
                startRunLog()
                run(planDriverSteps(driver, effect))
                return
            }
            // Past halfway with the incoming art ready: restart cleanly from that pane as the outgoing cover.
            finishNow(keepSession = true)
            val inSlot = 1 - outSlot
            setUrl(inSlot, latestUrl)
            stage.begin(this, fromIncoming = true)
            session = SongChangeSession(outSlot, inSlot, direction, driver)
            progressState.floatValue = 0f
            startRunLog()
            run(planDriverSteps(driver, effect))
            return
        }
        finishNow(keepSession = true)
        val outSlot = shown
        val inSlot = 1 - outSlot
        setUrl(inSlot, latestUrl)
        session = SongChangeSession(outSlot, inSlot, direction, driver)
        progressState.floatValue = 0f
        stage.begin(this)
        startRunLog()
        run(planDriverSteps(driver, effect))
    }

    private fun run(steps: List<DriverStep>) {
        driveJob?.cancel()
        driveJob =
            scope.launch {
                for (step in steps) {
                    when (step) {
                        is DriverStep.WaitForArt -> {
                            val since = TimeSource.Monotonic.markNow()
                            awaitArtwork(::coverReady, step.maxMs)
                            // MetroLoop: T129 the background gets ready during the warm-up, so it seldom adds to the wait.
                            warmUpFrames()
                            if (!incomingReady()) {
                                awaitArtwork(::incomingReady, step.maxMs - since.elapsedNow().inWholeMilliseconds.toInt())
                                warmUpFrames()
                            }
                        }

                        is DriverStep.Tween -> {
                            animate(
                                initialValue = progressState.floatValue,
                                targetValue = step.toProgress,
                                animationSpec = tween(step.durationMs, easing = LinearEasing),
                            ) { value, _ -> progressState.floatValue = value }
                        }
                    }
                }
                settle()
            }
    }

    /** Draws the panes at progress 0 for a couple of frames so shader compilation and texture upload happen before motion. */
    private suspend fun warmUpFrames() {
        repeat(SONG_CHANGE_WARM_FRAMES) {
            withFrameNanos { }
            warmTick.intValue++
        }
        withFrameNanos { }
    }

    /** Starts a crossfade session. The mix job is the only writer of `progress` until it is stopped. */
    fun startMix() {
        finishNow()
        val outSlot = shown
        session = SongChangeSession(outSlot, 1 - outSlot, direction = 1, driver = ArtworkDriver.MIX)
        progressState.floatValue = 0f
        stage.begin(this)
        mixProgressLast = 0f
        mixCurrentIsIncoming = false
        mixGate.onMixStart()
        startRunLog()
        mixJob =
            scope.launch {
                snapshotFlow {
                    val mix = crossfade()
                    MixSample(mix.mixProgressProvider(), mix.currentIsIncoming(), mix.nextArtworkUrl, displayedUrl())
                }.collect { apply(it) }
            }
    }

    private fun apply(sample: MixSample) {
        val current = session?.takeIf { it.driver == ArtworkDriver.MIX } ?: return
        // After the player flips to the incoming song the outgoing art is the crossfade's "next" URL.
        val outgoingUrl = if (sample.currentIsIncoming) sample.nextUrl else sample.displayedUrl
        val incomingUrl = if (sample.currentIsIncoming) sample.displayedUrl else sample.nextUrl
        if (outgoingUrl != null) setUrl(current.outSlot, outgoingUrl)
        if (incomingUrl != null) setUrl(current.inSlot, incomingUrl)
        val next = nextMixProgress(progressState.floatValue, mixProgressLast, sample.progress)
        mixProgressLast = sample.progress
        mixCurrentIsIncoming = sample.currentIsIncoming
        progressState.floatValue = next
    }

    /** The crossfade finished or was cancelled. */
    fun stopMix() {
        if (session?.driver != ArtworkDriver.MIX) return
        finishNow()
    }

    /** Stops every driver, then ends the session. */
    fun finishNow(keepSession: Boolean = false) {
        driveJob?.cancel()
        driveJob = null
        mixJob?.cancel()
        mixJob = null
        if (keepSession) {
            finishRunLog()
        } else {
            settle()
        }
    }

    /** Which song stays is decided here once, for the cover and the background alike. */
    private fun settle() {
        val current = session
        if (current != null) {
            val mixed = current.driver == ArtworkDriver.MIX
            if (mixed) mixGate.onMixEnd(nowMs)
            val end = songChangeEnd(mixed, progressState.floatValue, mixCurrentIsIncoming, mixProgressLast)
            shown = if (end.coverKeepsIncoming) current.inSlot else current.outSlot
            stage.end(this, keepIncoming = end.backgroundKeepsIncoming)
        }
        session = null
        progressState.floatValue = 1f
        finishRunLog()
    }

    /** The URL of the pane on screen: the incoming one from the reveal midpoint on. */
    fun visibleUrl(): String? {
        val current = session ?: return urls[shown]
        return if (progressState.floatValue >= SONG_CHANGE_VISIBLE_PROGRESS) urls[current.inSlot] else urls[current.outSlot]
    }

    fun slotAlpha(
        slot: Int,
        renderer: SongChangeRenderer,
        summed: Boolean,
    ): Float {
        val current = session ?: return if (slot == shown) 1f else 0f
        val role = if (slot == current.outSlot) SONG_CHANGE_OLD_ROLE else SONG_CHANGE_NEW_ROLE
        return songChangeLayerAlpha(renderer, role, progressState.floatValue, summed)
    }
}

@Composable
private fun AnderFxArtwork(
    stage: SongChangeStage,
    tracker: ArtworkChangeTracker,
    enabled: Boolean,
    uiState: PlayerViewModel.PlayerUiState,
    artworkUrl: String?,
    artworkReady: Boolean,
    crossfade: PlayerArtworkCrossfade,
    positionFlow: StateFlow<Long>,
    modifier: Modifier,
    cover: @Composable (url: String?, modifier: Modifier) -> Unit,
    onVisibleArtworkUrl: (String?) -> Unit,
    opaquePanes: Boolean,
    calmTopPx: (() -> Float)?,
    calmHeadPx: Float?,
    effect: SongChangeEffect,
) {
    val scope = rememberCoroutineScope()
    val currentReady = rememberUpdatedState(artworkReady)
    val currentUrl = rememberUpdatedState(artworkUrl)
    val currentCrossfade = rememberUpdatedState(crossfade)
    val shader = rememberSongChangeShader(effect)
    // Android only returns a shader on API 33+ with a shader that compiled; elsewhere a plain crossfade is used.
    val renderer =
        remember(effect, shader) {
            selectSongChangeRenderer(
                sdkInt = if (shader != null) ANDER_FX_SHADER_MIN_SDK else 0,
                shaderCompiled = shader != null,
            )
        }
    val controller =
        remember(effect, shader, stage) {
            SongChangeController(
                scope = scope,
                initialUrl = artworkUrl,
                effect = effect,
                stage = stage,
                look = if (shader != null) SongChangeLook.Shader(shader) else SongChangeLook.Crossfade,
                artworkReady = { currentReady.value },
                displayedUrl = { currentUrl.value },
                crossfade = { currentCrossfade.value },
            )
        }

    ArtworkChangeEffects(
        stage = stage,
        tracker = tracker,
        enabled = enabled,
        uiState = uiState,
        artworkUrl = artworkUrl,
        positionFlow = positionFlow,
        onChange = { direction, source -> controller.onChange(direction, source, currentUrl.value) },
        onArtworkUrl = controller::onArtworkUrl,
    )
    val currentOnVisible by rememberUpdatedState(onVisibleArtworkUrl)
    LaunchedEffect(controller) {
        snapshotFlow { controller.visibleUrl() }.distinctUntilChanged().collect { currentOnVisible(it) }
    }
    val mixActive = enabled && crossfade.nextArtworkUrl != null
    LaunchedEffect(mixActive) { if (mixActive) controller.startMix() else controller.stopMix() }
    LaunchedEffect(enabled) { if (!enabled) controller.finishNow() }
    DisposableEffect(controller) { onDispose { controller.finishNow() } }

    // The summed offscreen group is for panes that can be see-through; opaque ones are drawn over each other.
    val summedPanes = !opaquePanes
    val sessionRunning = controller.session != null
    val coordinates = remember { PaneCoordinates() }
    Box(
        modifier =
            if (sessionRunning && summedPanes) {
                modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            } else {
                modifier
            }.onPlaced { coordinates.value = it },
    ) {
        for (slot in 0..1) {
            key(slot) {
                val current = controller.session
                if (slot == controller.shown || (current != null && (slot == current.inSlot || slot == current.outSlot))) {
                    val isOutgoing = current?.outSlot == slot
                    val slotModifier =
                        Modifier.fillMaxSize().zIndex(if (isOutgoing) 0f else 1f).graphicsLayer {
                            blendMode = if (current != null && summedPanes) BlendMode.Plus else BlendMode.SrcOver
                            if (controller.warmVersion < 0) return@graphicsLayer
                            if (current != null) {
                                alpha = controller.slotAlpha(slot, renderer, summed = summedPanes)
                                applySongChangeFrame(
                                    controller,
                                    shader,
                                    renderer,
                                    slot,
                                    stage,
                                    coordinates.value,
                                    opaquePanes,
                                    calmTopPx,
                                    calmHeadPx,
                                )
                                if (slot == current.inSlot) controller.recordDrawnFrame()
                            } else {
                                // A finished session leaves the shown pane whole again, even when a mix ended early
                                // with that pane at a partial crossfade weight.
                                alpha = 1f
                                renderEffect = null
                            }
                        }
                    cover(controller.urls[slot], slotModifier)
                }
            }
        }
    }
}

private class PaneCoordinates {
    var value: LayoutCoordinates? = null
}

/** Applies the compiled shader once for this pane layer with its own role (old below, new above), as its part of the field. */
private fun GraphicsLayerScope.applySongChangeFrame(
    controller: SongChangeController,
    shader: SongChangeShader?,
    renderer: SongChangeRenderer,
    slot: Int,
    stage: SongChangeStage,
    coordinates: LayoutCoordinates?,
    opaquePanes: Boolean,
    calmTopPx: (() -> Float)?,
    calmHeadPx: Float?,
) {
    val current = controller.session
    if (renderer != SongChangeRenderer.SHADER || shader == null || current == null) {
        renderEffect = null
        return
    }
    if (controller.warmVersion < 0) return
    val field = stage.field ?: size
    val offset = stage.offsetInField(coordinates)
    renderEffect =
        shader.renderEffect(
            SongChangeFrame(
                progress = controller.progress,
                direction = current.direction,
                role = if (slot == current.outSlot) SONG_CHANGE_OLD_ROLE else SONG_CHANGE_NEW_ROLE,
                widthPx = size.width,
                heightPx = size.height,
                stacked = opaquePanes,
                fieldWidthPx = field.width,
                fieldHeightPx = field.height,
                offsetXPx = offset.x,
                offsetYPx = offset.y,
                calmTopPx = calmTopPx?.invoke() ?: (field.height * 2f),
                calmHeadPx = calmHeadPx ?: -field.height,
            ),
        )
}

// endregion
