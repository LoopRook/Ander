/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * MetroLoop (Metrolist fork), GPL-3.0. T81: one log line per item change (skip, auto-advance, automix), with what caused it, whether
 * the next item was preloaded and how long each step took, so a slow skip on mobile data can be read afterwards from
 * `files/automix-log/automix.log`. Debug builds only. A line holds no titles, artists or video IDs: items are numbered per process.
 */

package com.metrolist.android.playback

import android.os.SystemClock
import com.metrolist.android.BuildConfig
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import timber.log.Timber
import java.util.EnumMap

/** What started an item change. [label] is what the log line says. */
internal enum class ItemChangeCause(
    val label: String,
) {
    /** The next/previous button in the app. */
    UI("ui"),

    /** A skip sent by Android Auto (or the car's own media UI). */
    CAR("car"),

    /** A skip from the media notification or lock screen. */
    NOTIFICATION("notification"),

    /** A skip from another controller: a Bluetooth button, a watch, another app. */
    EXTERNAL("external"),

    /** A skip that arrived from another device (Listen Together, Device Connect). */
    REMOTE("remote"),

    /** The previous item ended. */
    AUTO_ADVANCE("auto-advance"),

    /** An automix mix finished and swapped the players. */
    AUTOMIX("automix"),

    /** A crossfade finished and swapped the players. */
    CROSSFADE("crossfade"),

    /** Anything else: a queue tap, a restore, a retry. */
    OTHER("other"),
}

/** How the new item was started: by promoting the preloaded player, or by a full request (resolve, prepare, start). */
internal enum class ItemChangePath(
    val label: String,
) {
    PROMOTE("promote"),
    REQUEST("request"),
}

/** The state of the next-track preload at the moment of the change. */
internal enum class PreloadState(
    val label: String,
) {
    /** A prepared player was waiting (or, for the promote path, was used). */
    READY("ready"),

    /** The preload had started but was not ready, so it was dropped. */
    IN_FLIGHT("in-flight"),

    /** Nothing had started. */
    NONE("none"),
}

internal enum class SkipMark {
    RESOLVE_START,
    RESOLVE_END,
    PREPARE_START,
    PREPARED,
    FIRST_AUDIO,
}

/** One item change; [format] gives its log line. Times are milliseconds after [commandAtMs]. */
internal class SkipLatencyTrace(
    val index: Int,
    val requestId: Long,
    val cause: ItemChangeCause,
    val path: ItemChangePath,
    val preload: PreloadState,
    val network: String,
    val requestedPositionMs: Long,
    val commandAtMs: Long,
) {
    private val marks = EnumMap<SkipMark, Long>(SkipMark::class.java)
    var firstAudioPositionMs: Long? = null
        private set

    fun has(mark: SkipMark): Boolean = marks.containsKey(mark)

    /** Starts keep the first time they were reported (a retry does not move them); ends keep the last. */
    fun mark(
        mark: SkipMark,
        nowMs: Long,
    ) {
        when (mark) {
            SkipMark.RESOLVE_START, SkipMark.PREPARE_START, SkipMark.FIRST_AUDIO -> marks.putIfAbsent(mark, nowMs)
            SkipMark.RESOLVE_END, SkipMark.PREPARED -> marks[mark] = nowMs
        }
    }

    fun markFirstAudio(
        nowMs: Long,
        positionMs: Long,
    ) {
        if (has(SkipMark.FIRST_AUDIO)) return
        mark(SkipMark.FIRST_AUDIO, nowMs)
        firstAudioPositionMs = positionMs
    }

    private fun offset(mark: SkipMark): String = marks[mark]?.let { (it - commandAtMs).coerceAtLeast(0L).toString() } ?: "-"

    /** [end] says how the trace ended: `playing`, `superseded` (another change came first) or `ended` (playback stopped). */
    fun format(end: String): String =
        "item=$index cause=${cause.label} path=${path.label} preloaded=${preload.label} net=$network " +
            "reqPosMs=$requestedPositionMs resolveStartMs=${offset(SkipMark.RESOLVE_START)} resolveEndMs=${offset(SkipMark.RESOLVE_END)} " +
            "prepareStartMs=${offset(SkipMark.PREPARE_START)} preparedMs=${offset(SkipMark.PREPARED)} " +
            "firstAudioMs=${offset(SkipMark.FIRST_AUDIO)} firstAudioPosMs=${firstAudioPositionMs ?: "-"} end=$end"
}

/**
 * Collects the marks of the item change in progress and writes one line when it gets its first audio, or when the next change
 * supersedes it. No Android classes: the clock, the network label, the preload probe and the output are passed in.
 */
internal class SkipLatencyRecorder(
    private val clock: () -> Long,
    private val network: () -> String,
    private val preload: () -> PreloadState,
    private val sink: (String) -> Unit,
    private val commandLifetimeMs: Long = COMMAND_LIFETIME_MS,
) {
    private var pendingCause: ItemChangeCause? = null
    private var pendingAtMs = 0L
    private var counter = 0
    private var active: SkipLatencyTrace? = null

    /** The cause of the change that is about to happen. A newer command replaces an older one. */
    @Synchronized
    fun noteCommand(cause: ItemChangeCause) {
        pendingCause = cause
        pendingAtMs = clock()
    }

    /** As [noteCommand], but leaves a command that is already waiting alone (an automatic change must not hide a skip). */
    @Synchronized
    fun noteCommandIfNone(cause: ItemChangeCause) {
        if (livePending() == null) noteCommand(cause)
    }

    private fun livePending(): ItemChangeCause? = pendingCause?.takeIf { clock() - pendingAtMs <= commandLifetimeMs }

    /** A new item starts. Any change still open is written out as superseded. */
    @Synchronized
    fun beginItem(
        requestId: Long,
        path: ItemChangePath,
        requestedPositionMs: Long,
        preloadState: PreloadState = preload(),
    ) {
        finishActive("superseded")
        val now = clock()
        val cause = livePending()
        val commandAt = if (cause != null) pendingAtMs else now
        pendingCause = null
        active =
            SkipLatencyTrace(
                index = ++counter,
                requestId = requestId,
                cause = cause ?: ItemChangeCause.OTHER,
                path = path,
                preload = preloadState,
                network = network(),
                requestedPositionMs = requestedPositionMs,
                commandAtMs = commandAt,
            )
    }

    /** Records [mark] for the change started by [requestId]; a mark from an older request is ignored. */
    @Synchronized
    fun mark(
        requestId: Long,
        mark: SkipMark,
    ) {
        val trace = active?.takeIf { it.requestId == requestId } ?: return
        trace.mark(mark, clock())
    }

    /**
     * The player reports audio playing at [positionMs]. A full request only counts once its prepare has begun, so the old
     * item's last callbacks cannot be taken for the new item's first audio.
     */
    @Synchronized
    fun firstAudio(positionMs: Long) {
        val trace = active ?: return
        if (trace.path == ItemChangePath.REQUEST && !trace.has(SkipMark.PREPARE_START)) return
        trace.markFirstAudio(clock(), positionMs)
        finishActive("playing")
    }

    /** Playback stopped with a change still open. */
    @Synchronized
    fun stopped() = finishActive("ended")

    private fun finishActive(end: String) {
        val trace = active ?: return
        active = null
        sink(trace.format(end))
    }

    companion object {
        /** A command older than this did not cause the change that follows it. */
        const val COMMAND_LIFETIME_MS = 3_000L
    }
}

/** "offline", "cellular" or "wifi-or-other": the app knows cellular or not, not Wi-Fi from Ethernet or a VPN. */
internal fun networkLabel(
    connected: Boolean,
    cellular: Boolean,
): String =
    when {
        !connected -> "offline"
        cellular -> "cellular"
        else -> "wifi-or-other"
    }

/**
 * The app-wide recorder. Does nothing in release builds. The line goes to Timber under [TAG], which the debug file log copies to
 * `files/automix-log/automix.log` (see `AutomixFileLogTree`), so it survives a logcat roll.
 */
internal object SkipLatencyLog {
    const val TAG = "SkipLatency"
    private val enabled = BuildConfig.DEBUG

    @Volatile
    private var preloadProbe: () -> PreloadState = { PreloadState.NONE }

    /**
     * Set by the queue transitions: whether the next track is ready, still loading or not started. Ignored in release builds
     * (the probe holds the service alive), and `null` puts the default back when the service closes.
     */
    fun setPreloadProbe(probe: (() -> PreloadState)?) {
        if (enabled) preloadProbe = probe ?: { PreloadState.NONE }
    }

    /** The state of the next track's preload now; [PreloadState.NONE] when no probe is set. */
    fun probePreload(): PreloadState = preloadProbe()

    private val recorder: SkipLatencyRecorder? =
        if (enabled) {
            SkipLatencyRecorder(
                clock = SystemClock::elapsedRealtime,
                network = { PlaybackNetworkStateStore.current.let { networkLabel(it.connected, it.isCellular) } },
                preload = { preloadProbe() },
                sink = { Timber.tag(TAG).i("%s", it) },
            )
        } else {
            null
        }

    fun noteCommand(cause: ItemChangeCause) {
        recorder?.noteCommand(cause)
    }

    fun noteCommandIfNone(cause: ItemChangeCause) {
        recorder?.noteCommandIfNone(cause)
    }

    fun beginItem(
        requestId: Long,
        path: ItemChangePath,
        requestedPositionMs: Long,
        preloadState: PreloadState? = null,
    ) {
        val r = recorder ?: return
        if (preloadState == null) {
            r.beginItem(requestId, path, requestedPositionMs)
        } else {
            r.beginItem(requestId, path, requestedPositionMs, preloadState)
        }
    }

    fun mark(
        requestId: Long,
        mark: SkipMark,
    ) {
        recorder?.mark(requestId, mark)
    }

    fun firstAudio(positionMs: Long) {
        recorder?.firstAudio(positionMs)
    }

    fun stopped() {
        recorder?.stopped()
    }
}
