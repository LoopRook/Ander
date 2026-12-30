/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T47: fetching today's picks, saving them, and bringing a saved day back to life. The rules are in the plain functions
 * of T43 to T46; this file only feeds them, keeps their answers for the day and never writes a name or a song to a log.
 */

package com.metrolist.shared.ui.metroloop.home.picks

import com.metrolist.shared.BuildConfig
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistPageResult
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.heardInShortsItemIds
import com.metrolist.shared.model.isHeardInShortsSection
import com.metrolist.shared.model.isQuickPicksSection
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.metroloop.home.sound.AnderClipLog
import com.metrolist.shared.ui.metroloop.home.sound.clipSecondsOf
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.serializers.LocalDateIso8601Serializer
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** No more than three requests are in the air at once. */
private const val MAX_REQUESTS = 3

/** At most this many prefetch tasks run at once, each in a lane of its own so the day's requests never wait behind them. */
private const val MAX_PREFETCH = 2

/** How many outer artists of the web are prefetched. */
private const val WEB_PREFETCH_LIMIT = 5

/** A failed prefetch waits this long before another prefetch tries the same page or details; a tap never waits. */
private const val PREFETCH_RETRY_MS = 5L * 60_000L

/** The page cache holds at most this many artist pages. */
private const val MAX_PAGE_CACHE = 30

/** The details cache holds at most this many songs. */
private const val MAX_DETAILS_CACHE = 100

/** A kept facts copy for web moves is used only under this age. */
private const val FACTS_MAX_AGE_MS = 10L * 60_000L

/** Debug log tag for one line per web move, with durations only. */
private const val WEB_MOVE_TAG = "MetroLoopWeb"

/** How many of the favourite's neighbours are worth a page of their own. */
private const val STRANGER_PAGES = 5

/** The most artist pages "Somewhere near" reads in one attempt: favourite leaders, their strangers, and one more hop. */
private const val NEAR_PAGE_LIMIT = 12

/** A Today kind that keeps coming back empty is tried this many times a day, then left out. */
private const val MAX_TODAY_TRIES = 3

/** Recaps are fetched once a week. */
private const val RECAP_DAYS = 7

/** A failed request, or an empty radio, is asked again after half an hour, not on every refresh. */
private const val RETRY_MS = 30L * 60_000L

/** A leader's radio is asked for this many times at most; then their history-only mix is settled and shown as it is. */
private const val MAX_MIX_TRIES = 3

/** A page that was shown offline is refreshed once the connection has been back this long without a break. */
private const val RECONNECT_STABLE_MS = 3_000L

/** ...and not sooner than this after a refresh that finished online. */
private const val RECONNECT_COOLDOWN_MS = 30_000L

/** A second tap on the same unfinished leader inside this window does not ask again. */
private const val TAP_FORCE_MS = 60_000L

/** The release store is written every this many artist pages, and at the end. */
private const val STORE_PAGES_PER_WRITE = 5

/** How many songs a section needs before it can stand in for Quick picks. */
private const val SONG_LIST_SIZE = 10

private const val MADE_LEADERS = "leaders"
private const val MADE_USED = "used"
private const val MADE_WEB = "web"
private const val MADE_RELEASES = "releases"

private const val EPOCH_MIX = "mix"
private const val EPOCH_WEB = "web"

internal fun madeKey(kind: PickKind): String = "today:${kind.name}"

private fun epochKey(kind: PickKind): String = "today:${kind.name}"

/** What the test page draws. Nothing here is public to the log. */
data class HomePicksState(
    val day: LocalDate? = null,
    val leaders: List<KnownArtist> = emptyList(),
    val mix: YourMix? = null,
    val today: List<TodayPick> = emptyList(),
    val used: List<SongItem> = emptyList(),
    val releases: List<NewRelease> = emptyList(),
    val web: WebStop? = null,
    /** The artists the owner has moved to in the web today, from the saved picks: style A fades their covers. */
    val visited: List<String> = emptyList(),
    val sample: Sample? = null,
    val loading: Boolean = false,
    /** The shown mix has its radio answer; until it does, the page shows the getting-ready panel and play stays off. */
    val mixSettled: Boolean = false,
    /** T90: the page shows the offline view, so a mix with nothing playable is not a part (see homeAPartHasData). */
    val offline: Boolean = false,
)

/**
 * The saved day. [made] names the parts already answered today, so a refresh never asks again; [mixSettled] names the
 * leaders whose mix has its fresh songs; [recaps] and [hidden] outlive the day.
 */
@Serializable
internal data class SavedPicks(
    val day: LocalDate,
    val account: String,
    val language: String,
    val leaders: List<KnownArtist> = emptyList(),
    val leaderId: String? = null,
    val mixes: Map<String, YourMix> = emptyMap(),
    /** MetroLoop: T164. The song whose cover each leader has on the card, which their mix opens with (see MixCard.kt). */
    val openers: Map<String, String> = emptyMap(),
    val mixSettled: Set<String> = emptySet(),
    /** How many radio answers each leader has had today; kept for the day so a restart cannot ask more than three. */
    val mixTries: Map<String, Int> = emptyMap(),
    /** MetroLoop: T164. How often each leader's radio request failed today. That is no answer, so it is asked again all day. */
    val mixFails: Map<String, Int> = emptyMap(),
    /** How many times each Today kind has run today, so an empty one is retried but not forever. */
    val todayTries: Map<String, Int> = emptyMap(),
    val today: List<TodayPick> = emptyList(),
    val used: List<SongItem> = emptyList(),
    val releases: List<NewRelease> = emptyList(),
    val web: WebStop? = null,
    val sample: Sample? = null,
    val visited: List<String> = emptyList(),
    val hidden: List<NotToday> = emptyList(),
    val made: Set<String> = emptySet(),
    val recaps: Map<Int, List<SongItem>> = emptyMap(),
    @Serializable(with = LocalDateIso8601Serializer::class) val recapsOn: LocalDate? = null,
    /** T137: what the car shows until the new day's own answers are in (see CarPicks.kt). The phone's Home never reads these. */
    val previousMix: YourMix? = null,
    val previousToday: List<TodayPick> = emptyList(),
) {
    fun mixOf(leaderId: String?): YourMix? = leaderId?.let(mixes::get)

    /** MetroLoop: T164. The mix can be played: it is finished, or its radio failed so often that the known songs will do for now. */
    fun mixReady(leaderId: String?): Boolean = leaderId != null && (leaderId in mixSettled || (mixFails[leaderId] ?: 0) >= MAX_MIX_TRIES)
}

private class Parted<T>(
    val value: T,
    val settled: Boolean,
    val similar: Map<String, String> = emptyMap(),
    /** At least one real request was made; only then does an empty answer cost a try. */
    val asked: Boolean = false,
)

private class SampleAnswer(
    val sample: Sample?,
    val settled: Boolean,
)

private data class PrefetchKey(
    val day: LocalDate,
    val centreId: String,
    val aroundIds: List<String>,
)

private class WebPrefetchTask(
    val key: PrefetchKey,
    val web: WebStop,
)

private class KeptFacts(
    val facts: ListeningFacts,
    val account: String,
    val language: String,
    val fetchedAt: Long,
    val blockedVersion: Int,
)

private class FactsForWeb(
    val facts: ListeningFacts,
    val cached: Boolean,
)

/** What an answer was asked for. Nothing is committed when any of these has changed meanwhile. */
private data class Ask(
    val account: String,
    val language: String,
    val day: LocalDate,
)

private data class CacheKey(
    val account: String,
    val language: String,
    val day: LocalDate,
)

private data class ShownCar(
    val account: String,
    val language: String,
    val picks: CarPicks,
)

private class RadioAnswer(
    val songs: List<SongItem>,
    val good: Boolean,
    val tries: Int = 0,
)

/**
 * Fetches the picks of the local day, saves them, and answers the test page. [clock] and [zone] are passed in, so days
 * are the phone's own; [dispatcher] keeps the rules, JSON and database work off the caller's thread.
 */
class HomePicks(
    private val source: HomePicksSource,
    private val clock: Clock,
    private val zone: () -> TimeZone,
    private val scope: CoroutineScope,
    private val settings: Settings = Settings.shared,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val timeSource: TimeSource = TimeSource.Monotonic,
    /** False when the network must not be used for prefetch now (metered data with Data Saver on); supplied by the app. */
    private val prefetchAllowed: () -> Boolean = { true },
) {
    private val _state = MutableStateFlow(HomePicksState())
    val state: StateFlow<HomePicksState> = _state.asStateFlow()

    // T137: what the car shows, set together with [_state], so the saved text is read at most once. Null until it is known.
    private val shownCar = MutableStateFlow<ShownCar?>(null)

    /** T137: the car's picks each time they change, and only then. */
    val carUpdates: Flow<CarPicks> = shownCar.filterNotNull().map { it.picks }.distinctUntilChanged()

    // T90: true from the start of a refresh until all of it has returned, including the quiet work after `loading` ends.
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    // T90: the last refresh could not read the phone's facts, or its home request failed.
    private val _loadFailed = MutableStateFlow(false)
    val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()

    /** Short: read a saved record, change one part, write it and publish. Never held over a request. */
    private val stateLock = Mutex()

    /** One full refresh at a time; taps never wait for it. */
    private val refreshLock = Mutex()

    private val requests = Semaphore(MAX_REQUESTS)

    /** Everything below is in-memory and protected by [memory], never held over a request. */
    private val memory = Any()
    private val pageLocks = HashMap<String, Mutex>()
    private val pageCache = HashMap<String, ArtistPageResult>()
    private val pageOrder = LinkedHashSet<String>()
    private val detailsCache = HashMap<String, SongItem>()
    private val detailsOrder = LinkedHashSet<String>()
    private val prefetchFailedAt = HashMap<String, Long>()
    private var prefetchRetryOnConnect = false
    private var prefetchJob: Job? = null
    private var prefetchTask: WebPrefetchTask? = null
    private var prefetchKey: PrefetchKey? = null
    private var pendingPrefetch: WebPrefetchTask? = null
    private var keptFacts: KeptFacts? = null
    private var factsGeneration = 0L
    private var factsRefreshJob: Job? = null
    private var factsExpiryJob: Job? = null

    /** One radio request at a time per leader: a tap waits for preparation's answer instead of asking again. */
    private val radioCalls = HashMap<String, CompletableDeferred<RadioAnswer>>()

    /** How many radio answers each leader has had today, and the pending retry after a failure. */
    private val mixAttempts = HashMap<String, Int>()
    private val mixRetries = HashMap<String, Job>()
    private var mixTriesKey: CacheKey? = null
    private val lastForcedAt = HashMap<String, Long>()

    /** How many times each Today kind has run today, and its pending retry. */
    private val todayAttempts = HashMap<String, Int>()
    private var todayTriesKey: CacheKey? = null
    private val todayRetries = HashMap<PickKind, Job>()
    private var cacheKey: CacheKey? = null
    private val epochs = HashMap<String, Int>()
    private val failedAt = HashMap<String, Long>()
    private var refreshing = false
    private var quiet = false

    /** T78: true while the page shows the offline view; the connection coming back then asks for one quiet refresh. */
    private var offlineShown = false
    private var lastOnlineDone: TimeMark? = null
    private var reconnectJob: Job? = null
    private var connectionWatcher: Job? = null

    /** How many reconnect refreshes ended in an exception (for tests). */
    internal var reconnectFailures = 0
        private set
    private var reconnectRunning = false
    private var reconnectAgain = false

    init {
        connectionWatcher =
            scope.launch(dispatcher) {
                source.connections.distinctUntilChanged().collect { connected ->
                    if (connected) {
                        reconnectKick()
                        resumePrefetchOnConnect()
                    } else {
                        reconnectCancelWaiting()
                    }
                }
            }
        val blockedVersionAtStart = BlockedContent.version.value
        // A blocked artist must leave the picks at once, also while a refresh is running and the page stays open.
        scope.launch(dispatcher) {
            BlockedContent.version.collect { version ->
                if (version == blockedVersionAtStart || version == 0) return@collect
                invalidateFacts()
                stateLock.withLock {
                    val saved = readSaved() ?: return@withLock
                    val filtered = filterSaved(saved, facts = null)
                    if (filtered != saved) savePublished(filtered)
                }
            }
        }
    }

    /** The connection coming back: one refresh after a steady connection, however often it flaps. */
    private fun reconnectKick() {
        synchronized(memory) {
            if (!offlineShown) return
            if (reconnectJob?.isActive == true && reconnectRunning) {
                reconnectAgain = true
                return
            }
            reconnectJob?.cancel()
            reconnectJob = scope.launch(dispatcher) { reconnectRefresh() }
        }
    }

    /** The connection dropped again: a refresh still waiting for a steady connection gives up; a running one finishes. */
    private fun reconnectCancelWaiting() {
        synchronized(memory) { if (!reconnectRunning) reconnectJob?.cancel() }
    }

    private suspend fun reconnectRefresh() {
        var again = false
        try {
            delay(RECONNECT_STABLE_MS.milliseconds)
            val last = synchronized(memory) { lastOnlineDone }
            val wait = if (last == null) Duration.ZERO else RECONNECT_COOLDOWN_MS.milliseconds - last.elapsedNow()
            if (wait.isPositive()) delay(wait)
            if (!synchronized(memory) { offlineShown } || !source.online()) return
            synchronized(memory) {
                reconnectRunning = true
                reconnectAgain = false
            }
            refresh()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A failed refresh leaves the offline view marked, so the next reconnect tries again.
            synchronized(memory) { reconnectFailures++ }
        } finally {
            val self = currentCoroutineContext()[Job]
            synchronized(memory) {
                again = reconnectRunning && reconnectAgain
                reconnectRunning = false
                if (reconnectJob === self) reconnectJob = null
            }
        }
        if (again) reconnectKick()
    }

    /** Stops watching the connection; used when this service is replaced. */
    fun close() {
        cancelPrefetch()
        invalidateFacts()
        synchronized(memory) {
            connectionWatcher?.cancel()
            reconnectJob?.cancel()
            reconnectJob = null
            reconnectRunning = false
        }
    }

    private fun setOfflineShown(value: Boolean) {
        synchronized(memory) { offlineShown = value }
    }

    /** Saved picks show at once, then are brought up to date. Only one refresh runs at a time. */
    suspend fun refresh() {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) {
            cancelMixRetries()
            cancelTodayRetries()
            cancelPrefetch()
            invalidateFacts()
            _state.value = HomePicksState()
            shownCar.value = null
            return
        }
        withContext(dispatcher) {
            refreshLock.withLock { doRefresh() }
        }
    }

    /**
     * For an app that comes back to the front: when the shown picks are from an earlier day, make today's. Until then
     * they stay fully usable, so an app left open over midnight never has dead taps.
     */
    suspend fun refreshIfNewDay() {
        val shown = _state.value.day ?: return
        if (shown.toEpochDays() < localDay().toEpochDays()) refresh()
    }

    /** The Try again button: the owner asks, so the thirty-minute pause after a failed request does not hold it back. */
    suspend fun tryAgain() {
        synchronized(memory) { failedAt.clear() }
        refresh()
    }

    /** Another leader; that leader's mix stays the same all day, and is asked for again when its radio failed. */
    suspend fun lead(artistId: String) {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return
        withContext(dispatcher) {
            val record = currentRecord() ?: return@withContext
            if (record.leaders.none { it.id == artistId }) return@withContext
            if (record.day.toEpochDays() < localDay().toEpochDays()) {
                // Yesterday's page: show a finished mix and ask for nothing old. Otherwise make today's picks, as nothing
                // would ever finish an old one.
                cancelMixRetries()
                cancelTodayRetries()
                if (artistId in record.mixSettled) {
                    // Not onto a newer record that a refresh saved meanwhile.
                    commit { current -> current.takeIf { it.day == record.day }?.copy(leaderId = artistId) }
                } else {
                    refresh()
                }
                return@withContext
            }
            val ask = askFor(record)
            val epoch = bumpEpoch(EPOCH_MIX)
            val started =
                commit { current ->
                    if (!askMatches(current, ask)) return@commit null
                    if (current.leaders.none { it.id == artistId }) return@commit null
                    current.copy(leaderId = artistId)
                } ?: return@withContext
            if (artistId in started.mixSettled) return@withContext

            val facts = readFreshFacts(ask.account, ask.language, clock.now().toEpochMilliseconds()) ?: return@withContext
            val leader = started.leaders.first { it.id == artistId }
            if (!source.online()) {
                val mix =
                    buildMix(leader, started.leaders, facts, emptyList(), ask.day, offline = true, openerId = started.openers[artistId])
                commitMix(ask, epoch, artistId, mix, settled = false)
                // The saved day stays unfinished for the radio, but offline the downloaded mix is all there is: play it.
                stateLock.withLock {
                    readSaved()?.let {
                        publishOffline(it, facts, ask.day)
                    }
                }
                if (source.online()) reconnectKick()
                return@withContext
            }
            val now = clock.now().toEpochMilliseconds()
            val lastForced = synchronized(memory) { lastForcedAt[artistId] }
            // A tap asks again at once, unless another tap already did so within the last minute.
            val force = !cooling("radio:$artistId", now) || lastForced == null || now - lastForced >= TAP_FORCE_MS
            fetchMix(ask, leader, started.leaders, facts, now, force = force)
        }
    }

    /** Puts today's pick of [kind] away for thirty days and asks for the next one of the same kind at once. */
    suspend fun notToday(kind: PickKind) {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return
        withContext(dispatcher) {
            val epoch = bumpEpoch(epochKey(kind))
            val hidden =
                commit { current ->
                    val pick = current.today.firstOrNull { it.kind == kind } ?: return@commit null
                    current.copy(
                        hidden = (current.hidden + NotToday(pick.item.id, current.day)).prunedOn(current.day),
                        today = current.today.filterNot { it == pick },
                        made = current.made - madeKey(kind),
                        // T137: the day before must not stand in for a pick that was just put away.
                        previousToday = current.previousToday.filterNot { it.kind == kind },
                    )
                } ?: return@withContext
            val ask = askFor(hidden)
            val facts = readFreshFacts(ask.account, ask.language, clock.now().toEpochMilliseconds()) ?: return@withContext
            makeTodayPart(kind, facts, ask, epoch, hidden.hidden, clock.now().toEpochMilliseconds())
        }
    }

    /**
     * Moves the web to [artist]; the artists visited in this session come last. If [artist]'s page has no usable
     * similar artists, the current web is kept and [WebMoveResult.NO_SIMILAR] is returned so the caller can open the
     * artist's page instead.
     */
    suspend fun goTo(artist: ArtistItem): WebMoveResult {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return WebMoveResult.FAILED
        var refreshFactsAsk: Ask? = null
        val outcome =
            withContext(dispatcher) {
                val started = timeSource.markNow()
                var factsTime: Duration? = null
                var factsCached = false
                var pageTime: Duration? = null
                var detailsTime: Duration? = null
                var pageCached = false
                var result = WebMoveResult.FAILED
                try {
                    val record = currentRecord() ?: return@withContext result
                    val ask = askFor(record)
                    ensurePageCache(ask)
                    val epoch = bumpEpoch(EPOCH_WEB)
                    val now = clock.now().toEpochMilliseconds()
                    val factsMark = timeSource.markNow()
                    val factsForMove = factsForWeb(ask, now)
                    factsTime = factsMark.elapsedNow()
                    val facts = factsForMove?.facts ?: return@withContext result
                    factsCached = factsForMove.cached
                    if (factsCached) refreshFactsAsk = ask
                    val pageMark = timeSource.markNow()
                    val page = pageOrNull(artist.id, ask, now, onCache = { pageCached = it })
                    pageTime = pageMark.elapsedNow()
                    if (page == null) return@withContext result
                    val shelf = page.toShelf(artist)
                    val visited = if (record.web?.centre?.id == artist.id) record.visited else record.visited + artist.id
                    val web = webStop(artist, shelf.similar, facts, visited)
                    if (web.around.isEmpty()) {
                        result = WebMoveResult.NO_SIMILAR
                        return@withContext result
                    }
                    val sample =
                        sampleFor(shelf.songs, facts, now, avoidSongIds = setOfNotNull(record.sample?.song?.id)) { detailsTime = it }
                    cancelPrefetch()
                    AnderClipLog.webMove("candidates ready")
                    commitWeb(ask, epoch, web, sample.sample, sample.settled, visited, shelf.similar.associate { it.id to artist.title })
                    result = WebMoveResult.MOVED
                    result
                } finally {
                    logWebMove(result, started.elapsedNow(), factsTime, factsCached, pageTime, detailsTime, pageCached)
                }
            }
        refreshFactsAsk?.let { scheduleFactsRefresh(it.account, it.language) }
        return outcome
    }

    /** One line per web move: milliseconds only, plus whether facts and the page came from memory. No artist or song data. */
    private fun logWebMove(
        result: WebMoveResult,
        total: Duration,
        facts: Duration?,
        factsCached: Boolean,
        page: Duration?,
        details: Duration?,
        pageCached: Boolean,
    ) {
        val outcome =
            when (result) {
                WebMoveResult.MOVED -> "moved"
                WebMoveResult.NO_SIMILAR -> "no_similar"
                WebMoveResult.FAILED -> "failed"
            }
        val line =
            "move result=$outcome totalMs=${total.inWholeMilliseconds.coerceAtLeast(0)} " +
                "factsMs=${facts?.inWholeMilliseconds?.coerceAtLeast(0) ?: "-"} " +
                "factsCached=$factsCached " +
                "pageMs=${page?.inWholeMilliseconds?.coerceAtLeast(0) ?: "-"} " +
                "pageCached=$pageCached " +
                "detailsMs=${details?.inWholeMilliseconds?.coerceAtLeast(0) ?: "-"}"
        if (BuildConfig.DEBUG) YtLogger.d(WEB_MOVE_TAG, line)
    }

    /**
     * Fetches the current web's outer artist pages and their clip song details ahead of time, at most two at a time in
     * their own lane so the day's requests never wait behind them. Does nothing offline, when the app's check blocks
     * prefetch (metered data with Data Saver on), or when already started for this web. Moving on cancels the rest.
     */
    fun prefetchWeb() {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return
        if (!prefetchAllowed()) return
        val state = _state.value
        val day = state.day ?: return
        val web = state.web ?: return
        if (web.around.isEmpty()) return
        if (!source.online()) {
            notePrefetchPaused()
            return
        }
        val task = WebPrefetchTask(prefetchKeyFor(day, web), web)
        synchronized(memory) {
            if (task.key == prefetchKey && pendingPrefetch == null) return
            if (refreshing) {
                pendingPrefetch = task
            } else {
                startPrefetchLocked(task)
            }
        }
    }

    private fun notePrefetchPaused() {
        if (!source.online()) synchronized(memory) { prefetchRetryOnConnect = true }
    }

    private fun resumePrefetchOnConnect() {
        val retry =
            synchronized(memory) {
                val wanted = prefetchRetryOnConnect
                prefetchRetryOnConnect = false
                wanted
            }
        if (retry) prefetchWeb()
    }

    private fun prefetchKeyFor(
        day: LocalDate,
        web: WebStop,
    ): PrefetchKey = PrefetchKey(day, web.centre.id, web.around.map { it.id })

    private fun startPrefetchLocked(task: WebPrefetchTask) {
        prefetchJob?.cancel()
        pendingPrefetch = null
        prefetchRetryOnConnect = false
        prefetchKey = task.key
        prefetchTask = task
        lateinit var job: Job
        job =
            scope.launch(dispatcher, start = CoroutineStart.LAZY) {
                try {
                    runPrefetch(task, job)
                } finally {
                    synchronized(memory) {
                        if (prefetchJob === job) {
                            prefetchJob = null
                            prefetchTask = null
                        }
                    }
                }
            }
        prefetchJob = job
        job.start()
    }

    private fun clearPrefetchKey(
        task: WebPrefetchTask,
        job: Job,
    ) {
        synchronized(memory) {
            if (prefetchKey == task.key && (prefetchJob === job || prefetchJob == null)) {
                prefetchKey = null
                if (prefetchTask === task) prefetchTask = null
            }
        }
    }

    private suspend fun runPrefetch(
        task: WebPrefetchTask,
        job: Job,
    ) {
        if (!canPrefetchNow()) {
            notePrefetchPaused()
            clearPrefetchKey(task, job)
            return
        }
        val record = currentRecord()
        if (record == null) {
            clearPrefetchKey(task, job)
            return
        }
        if (record.day.toEpochDays() < localDay().toEpochDays()) {
            clearPrefetchKey(task, job)
            return
        }
        val liveWeb = record.web
        if (liveWeb == null || prefetchKeyFor(record.day, liveWeb) != task.key) {
            clearPrefetchKey(task, job)
            return
        }
        val ask = askFor(record)
        ensurePageCache(ask)
        val now = clock.now().toEpochMilliseconds()
        val factsForPrefetch = factsForWeb(ask, now)
        if (factsForPrefetch == null) {
            clearPrefetchKey(task, job)
            return
        }
        if (factsForPrefetch.cached) scheduleFactsRefresh(ask.account, ask.language)
        val facts = factsForPrefetch.facts
        val artists =
            task.web.around
                .filter { it.id.isNotBlank() }
                .distinctBy { it.id }
                .take(WEB_PREFETCH_LIMIT)
        val slots = Semaphore(MAX_PREFETCH)
        coroutineScope {
            for (artist in artists) {
                launch {
                    slots.withPermit {
                        if (!canPrefetchNow()) {
                            notePrefetchPaused()
                            return@withPermit
                        }
                        val page = pageOrNull(artist.id, ask, now, prefetch = true) ?: return@withPermit
                        if (!canPrefetchNow()) {
                            notePrefetchPaused()
                            return@withPermit
                        }
                        val shelf = page.toShelf(artist)
                        sampleFor(shelf.songs, facts, now, prefetch = true)
                    }
                }
            }
        }
        if (!canPrefetchNow()) {
            notePrefetchPaused()
            clearPrefetchKey(task, job)
        }
    }

    private fun canPrefetchNow(): Boolean = settings.metroLoopHomeStyle != HomeStyle.METROLIST && prefetchAllowed() && source.online()

    /** Cancels prefetch work and any waiting restart; used when the web moves on or the picks service resets. */
    private fun cancelPrefetch() {
        val job =
            synchronized(memory) {
                val active = prefetchJob
                prefetchJob = null
                prefetchTask = null
                prefetchKey = null
                pendingPrefetch = null
                prefetchRetryOnConnect = false
                active
            }
        job?.cancel()
    }

    /** Stops prefetch requests before the day's own run; an unfinished prefetch waits to start again afterwards. */
    private suspend fun pausePrefetchForRefresh() {
        val active =
            synchronized(memory) {
                val job = prefetchJob
                val task = prefetchTask
                if (job != null && task != null && job.isActive) {
                    pendingPrefetch = WebPrefetchTask(task.key, task.web)
                    prefetchJob = null
                    prefetchTask = null
                    prefetchKey = null
                    job
                } else {
                    null
                }
            }
        active?.cancelAndJoin()
    }

    private fun resumePrefetchAfterRefresh() {
        synchronized(memory) {
            val task = pendingPrefetch ?: return
            pendingPrefetch = null
            if (settings.metroLoopHomeStyle == HomeStyle.METROLIST || !prefetchAllowed() || !source.online()) return
            val state = _state.value
            val day = state.day ?: return
            val web = state.web ?: return
            if (prefetchKeyFor(day, web) != task.key) return
            startPrefetchLocked(task)
        }
    }

    private suspend fun doRefresh() {
        val now = clock.now().toEpochMilliseconds()
        val today = localDay()
        val live = Ask(source.account(), contentLanguage(settings), today)
        ensurePageCache(live)
        setRefreshing(true)
        setQuiet(false)
        _loadFailed.value = false
        try {
            pausePrefetchForRefresh()
            var previous: SavedPicks? = null
            var record: SavedPicks? = null
            stateLock.withLock {
                var saved = readSaved()
                if (saved != null && (saved.account != live.account || saved.language != live.language)) {
                    saved = null
                    clearSavedText()
                    resetMemory()
                }
                if (saved == null || saved.day.toEpochDays() < today.toEpochDays()) {
                    val shown = saved?.let { filterSaved(it, facts = null) }
                    previous = shown
                    if (shown != null) {
                        publish(shown, loading = true)
                    } else {
                        _state.value = HomePicksState(loading = true)
                        shownCar.value = ShownCar(live.account, live.language, CarPicks())
                    }
                    val created =
                        SavedPicks(
                            day = today,
                            account = live.account,
                            language = live.language,
                            hidden = shown?.hidden?.prunedOn(today).orEmpty(),
                            recaps = shown?.recaps.orEmpty(),
                            recapsOn = shown?.recapsOn,
                            previousMix = shown?.carMix(),
                            previousToday = shown?.carToday().orEmpty(),
                        )
                    save(created)
                    record = created
                } else {
                    saved = filterSaved(saved, facts = null)
                    save(saved)
                    publish(saved, loading = true)
                    record = saved
                }
            }
            val start = record ?: return
            // A local day that moved back keeps the saved set; the missing parts are still retried on that day.
            val ask = Ask(start.account, start.language, start.day)

            val facts = readFreshFacts(ask.account, ask.language, now)
            if (facts == null) {
                _loadFailed.value = true
                stateLock.withLock {
                    setOfflineShown(false)
                    publish(previous ?: start, loading = false)
                }
                return
            }
            commitLeaders(facts, ask)
            fillSavedThumbnails(facts, ask)
            setInitialLeader(ask)

            if (!source.online()) {
                stateLock.withLock {
                    val current = readSaved()
                    if (current != null && askRecordMatches(current, ask)) {
                        publishOffline(current, facts, current.day)
                    }
                }
                // The connection may have come back while this refresh ran: ask again once it has held.
                if (source.online()) reconnectKick()
                return
            }

            val needed = stateLock.withLock { readSaved() } ?: return
            val needsComeBack = madeKey(PickKind.COME_BACK) !in needed.made
            val needsUsed = MADE_USED !in needed.made
            val emptyLeaders = needed.leaders.isEmpty()
            val chosen = chosenLeader(needed)
            // Without lead artists the mix is YouTube's own list. A page without one is asked again at the next visit.
            val needsMix =
                if (chosen == null) {
                    needed.mixOf(needed.leaderId)?.songs.isNullOrEmpty()
                } else {
                    chosen.id !in needed.mixSettled
                }
            val needsHome = needsComeBack || needsUsed || (emptyLeaders && needsMix)

            var home: Result<List<HomeSection>> = Result.success(emptyList())
            if (needsHome) home = homeSections(now)
            if (needsHome && home.isFailure) _loadFailed.value = true
            var recaps = needed.recaps.mapValues { (_, songs) -> playable(songs) }
            var recapsFailed = false
            // An empty answer is asked again the next day: an empty week would hide recaps that arrive late.
            val recapsFresh =
                needed.recaps.isNotEmpty() &&
                    needed.recapsOn?.let { today.toEpochDays() - it.toEpochDays() in 0 until RECAP_DAYS } == true
            if ((needsComeBack || needsUsed) && !recapsFresh) {
                val fetched = recaps(now)
                if (fetched.isSuccess) {
                    recaps = fetched.getOrThrow().mapValues { (_, songs) -> playable(songs) }
                    commitRecaps(recaps, ask)
                    recapsFailed = false
                } else {
                    recapsFailed = true
                }
            }

            val mixEpoch = epoch(EPOCH_MIX)
            val webEpoch = epoch(EPOCH_WEB)
            val kindEpochs = PickKind.entries.associateWith { epoch(epochKey(it)) }
            val hidden = needed.hidden
            val visited = needed.visited
            val currentLeaders = needed.leaders
            val mixLeader = chosen
            val comeBackMade = madeKey(PickKind.COME_BACK) in needed.made

            coroutineScope {
                launch {
                    if (needsMix) makeMixPart(facts, ask, mixEpoch, mixLeader, currentLeaders, home, now)
                }
                launch {
                    if (madeKey(PickKind.GO_DEEPER) !in needed.made) {
                        makeTodayPart(PickKind.GO_DEEPER, facts, ask, kindEpochs.getValue(PickKind.GO_DEEPER), hidden, now)
                    }
                }
                launch {
                    if (madeKey(PickKind.SOMEWHERE_NEAR) !in needed.made) {
                        makeTodayPart(PickKind.SOMEWHERE_NEAR, facts, ask, kindEpochs.getValue(PickKind.SOMEWHERE_NEAR), hidden, now)
                    }
                }
                val comebackJob =
                    async {
                        if (!comeBackMade) {
                            makeComeBackPart(facts, home, recaps, recapsFailed, hidden, ask, kindEpochs.getValue(PickKind.COME_BACK), now)
                        }
                    }
                launch {
                    if (MADE_USED !in needed.made) {
                        comebackJob.await()
                        makeUsedPart(facts, home, recaps, recapsFailed, ask, now)
                    }
                }
                launch {
                    if (MADE_WEB !in needed.made) makeWebPart(facts, ask, webEpoch, visited, now)
                }
            }

            publishKnownReleases(facts, ask)
            setQuiet(true)
            stateLock.withLock {
                setOfflineShown(false)
                synchronized(memory) { lastOnlineDone = timeSource.markNow() }
                readSaved()?.let { publish(filterSaved(it, facts = null), loading = false) }
            }

            // The page is complete and no longer loading: preparation and the check go on quietly, together.
            coroutineScope {
                launch { prepareOtherMixes(facts, ask, now) }
                launch { refreshReleases(facts, ask, now) }
            }
            resumeTodayRetries(ask)
        } finally {
            setRefreshing(false)
            setQuiet(false)
            resumePrefetchAfterRefresh()
        }
    }

    /** Sets the leader of the day before its mix is made, so the mix commit recognises the leader it asked for. */
    private suspend fun setInitialLeader(ask: Ask) {
        commit { current ->
            if (!askMatches(current, ask)) return@commit null
            if (current.leaderId != null && current.leaders.any { it.id == current.leaderId }) return@commit null
            val chosen = chosenLeader(current) ?: return@commit null
            current.copy(leaderId = chosen.id)
        }
    }

    private fun chosenLeader(saved: SavedPicks): KnownArtist? =
        saved.leaderId?.let { id -> saved.leaders.firstOrNull { it.id == id } } ?: leaderOfTheDay(saved.leaders, saved.day)

    // ---- The parts. Each one asks outside the lock and commits only its own answer, to the current saved day. ----

    private suspend fun commitLeaders(
        facts: ListeningFacts,
        ask: Ask,
    ) {
        var reopened = emptyList<PickKind>()
        commit { current ->
            if (!askMatches(current, ask)) return@commit null
            if (MADE_LEADERS !in current.made) {
                // MetroLoop: T164 leaders are only made again after a block: the ones still there keep their place.
                val leaders = withNewLeaders(current.leaders, facts)
                return@commit current.copy(leaders = leaders, made = current.made + MADE_LEADERS).withMixCard(facts)
            }
            val grown = grownLeaders(current, facts) ?: return@commit current.withMixCard(facts).takeIf { it != current } // MetroLoop: T164
            reopened = PickKind.entries.filter { kind -> current.today.none { it.kind == kind } }
            val names = reopened.map { it.name }
            var made = current.made - reopened.map(::madeKey).toSet()
            if (current.web == null) made = made - MADE_WEB
            if (current.used.isEmpty()) made = made - MADE_USED
            // Without lead artists the mix was YouTube's own list; the first one who is really played replaces it.
            val fromYouTube = current.leaders.isEmpty()
            current
                .copy(
                    leaders = grown,
                    leaderId = if (fromYouTube) null else current.leaderId,
                    mixes = if (fromYouTube) emptyMap() else current.mixes,
                    mixSettled = if (fromYouTube) emptySet() else current.mixSettled,
                    todayTries = current.todayTries - names.toSet(),
                    made = made,
                ).withMixCard(facts) // MetroLoop: T164
        }
        if (reopened.isNotEmpty()) synchronized(memory) { reopened.forEach { todayAttempts.remove(it.name) } }
    }

    /**
     * The day's lead artists with the ones played since, while there are still only a few: someone new starts the day
     * with none, and Home fills up as they play. Null when the list is long enough or nobody new was played.
     */
    private fun grownLeaders(
        current: SavedPicks,
        facts: ListeningFacts,
    ): List<KnownArtist>? {
        if (current.leaders.size >= ENOUGH_LEADERS) return null
        return withNewLeaders(current.leaders, facts).takeIf { it.size > current.leaders.size }
    }

    /** The saved ones keep their place, so the chosen leader and the order on the page do not jump. */
    private fun withNewLeaders(
        saved: List<KnownArtist>,
        facts: ListeningFacts,
    ): List<KnownArtist> {
        val known = saved.mapTo(HashSet()) { it.id }
        val added = mixLeaders(facts).filter { it.id !in known && !isBlockedArtist(it.name, it.id) }
        return (saved + added).take(LEADER_LIMIT)
    }

    /** Fills missing thumbnails on today's saved leaders and web from [facts] without any network call. */
    private suspend fun fillSavedThumbnails(
        facts: ListeningFacts,
        ask: Ask,
    ) {
        commit { current ->
            if (!askMatches(current, ask)) return@commit null
            val patched = current.withFilledThumbnails(facts)
            if (patched == current) null else patched
        }
    }

    /**
     * Builds every other leader's mix once, one leader at a time, after the rest of the day is done: the chosen leader
     * skips nothing, and a leader whose radio failed stays for [lead] to try again.
     */
    private suspend fun prepareOtherMixes(
        facts: ListeningFacts,
        ask: Ask,
        now: Long,
    ) {
        val tried = HashSet<String>()
        while (true) {
            if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return
            val current = currentRecord() ?: return
            if (!askMatches(current, ask)) return
            val leader =
                current.leaders.firstOrNull {
                    it.id != current.leaderId && it.id !in current.mixSettled && it.id !in tried
                } ?: return
            tried += leader.id
            fetchMix(ask, leader, current.leaders, facts, now, force = false)
        }
    }

    private suspend fun makeMixPart(
        facts: ListeningFacts,
        ask: Ask,
        epoch: Int,
        leader: KnownArtist?,
        leaders: List<KnownArtist>,
        home: Result<List<HomeSection>>,
        now: Long,
    ) {
        if (leader == null) {
            if (home.isFailure) return
            val picks = quickPicks(home.getOrNull().orEmpty())
            val leaderId =
                picks
                    .firstOrNull()
                    ?.artists
                    ?.firstOrNull()
                    ?.id
                    .orEmpty()
            val mix =
                picks.takeIf { it.isNotEmpty() }?.let {
                    YourMix(leaderId, it, it.filter { song -> facts.song(song) == null }.mapTo(LinkedHashSet()) { song -> song.id })
                }
            // A page without songs settles nothing: it must not stop the next answer from filling the mix.
            commitMix(ask, epoch, leaderId, mix, settled = mix != null, requireLeader = false)
            return
        }
        fetchMix(ask, leader, leaders, facts, now, force = false)
    }

    private suspend fun commitMix(
        ask: Ask,
        epoch: Int,
        leaderId: String,
        mix: YourMix?,
        settled: Boolean,
        requireLeader: Boolean = true,
    ) {
        commit { current ->
            if (!askMatches(current, ask) || epoch != epoch(EPOCH_MIX)) return@commit null
            if (requireLeader && current.leaderId != leaderId) return@commit null
            val ownListMissing = !requireLeader && current.mixOf(leaderId)?.songs.isNullOrEmpty()
            if (leaderId in current.mixSettled && !ownListMissing) return@commit null
            val mixes = if (mix == null) current.mixes else current.mixes + (leaderId to mix)
            val mixSettled = if (settled) current.mixSettled + leaderId else current.mixSettled
            current.copy(
                leaderId = if (requireLeader) current.leaderId else leaderId,
                mixes = mixes,
                mixSettled = mixSettled,
            )
        }
    }

    private suspend fun commitPreparedMix(
        ask: Ask,
        leaderId: String,
        mix: YourMix?,
        settled: Boolean,
    ) {
        commit { current ->
            if (!askMatches(current, ask)) return@commit null
            if (current.leaders.none { it.id == leaderId }) return@commit null
            if (leaderId in current.mixSettled) return@commit null
            val mixes = if (mix == null) current.mixes else current.mixes + (leaderId to mix)
            val mixSettled = if (settled) current.mixSettled + leaderId else current.mixSettled
            current.copy(mixes = mixes, mixSettled = mixSettled)
        }
    }

    /**
     * Asks for [leader]'s radio, builds the mix and saves it. Without songs the mix stays unsettled for a retry after the
     * cool-off; after [MAX_MIX_TRIES] empty answers the history-only mix is settled and shown with its real count. A request
     * that failed is no answer: it is tried again all day, and after as many failures the mix can be played meanwhile.
     */
    private suspend fun fetchMix(
        ask: Ask,
        leader: KnownArtist,
        leaders: List<KnownArtist>,
        facts: ListeningFacts,
        now: Long,
        force: Boolean,
    ): Boolean {
        val tried = mixTries(leader.id)
        val radio =
            if (tried >= MAX_MIX_TRIES) {
                RadioAnswer(emptyList(), good = false, tries = tried)
            } else {
                radioFor(ask, leader, facts, now, force)
            }
        val openerId = currentRecord()?.takeIf { it.day == ask.day }?.openers?.get(leader.id) // MetroLoop: T164
        val mix = buildMix(leader, leaders, facts, radio.songs, ask.day, offline = false, openerId = openerId)
        val settled = radio.good || radio.tries >= MAX_MIX_TRIES
        if (currentRecord()?.leaderId == leader.id) {
            commitMix(ask, epoch(EPOCH_MIX), leader.id, mix, settled)
        } else {
            commitPreparedMix(ask, leader.id, mix, settled)
        }
        if (settled) {
            synchronized(memory) { mixRetries.remove(leader.id)?.cancel() }
        } else {
            scheduleMixRetry(ask, leader.id)
        }
        return settled
    }

    private suspend fun makeTodayPart(
        kind: PickKind,
        facts: ListeningFacts,
        ask: Ask,
        epoch: Int,
        hidden: List<NotToday>,
        now: Long,
    ) {
        if (kind == PickKind.COME_BACK) {
            val home = homeSections(now)
            val current = currentRecord() ?: return
            var recaps = current.recaps.mapValues { (_, songs) -> playable(songs) }
            var recapsFailed = false
            val fresh =
                current.recaps.isNotEmpty() &&
                    current.recapsOn?.let { ask.day.toEpochDays() - it.toEpochDays() in 0 until RECAP_DAYS } == true
            if (!fresh) {
                val fetched = recaps(now)
                if (fetched.isSuccess) {
                    recaps = fetched.getOrThrow().mapValues { (_, songs) -> playable(songs) }
                    commitRecaps(recaps, ask)
                } else {
                    recapsFailed = true
                }
            }
            makeComeBackPart(facts, home, recaps, recapsFailed, hidden, ask, epoch, now)
            return
        }
        val similar = LinkedHashMap<String, String>()
        val part =
            when (kind) {
                PickKind.GO_DEEPER -> {
                    goDeeperTask(facts, ask, hidden, ask.day, now, similar)
                }

                PickKind.SOMEWHERE_NEAR -> {
                    val current = currentRecord()
                    somewhereNearTask(
                        facts,
                        rankedLeaders(current?.leaders.orEmpty()),
                        current?.let(::chosenLeader),
                        ask,
                        hidden,
                        ask.day,
                        now,
                        similar,
                    )
                }

                PickKind.COME_BACK -> {
                    return
                }
            }
        rememberSimilar(part.similar)
        if (part.value == null && part.asked) countTodayTry(ask, kind)
        commitToday(kind, ask, epoch, part)
    }

    private suspend fun makeComeBackPart(
        facts: ListeningFacts,
        home: Result<List<HomeSection>>,
        recaps: Map<Int, List<SongItem>>,
        recapsFailed: Boolean,
        hidden: List<NotToday>,
        ask: Ask,
        epoch: Int,
        now: Long,
    ) {
        countTodayTry(ask, PickKind.COME_BACK)
        val forgotten = if (home.isSuccess) forgottenSongs(home.getOrThrow()) else emptyList()
        val pick = comeBack(facts, recaps, forgotten, hidden, now, ask.day)
        val failed = home.isFailure || recapsFailed
        commitToday(PickKind.COME_BACK, ask, epoch, Parted(pick, pick != null || !failed))
    }

    private suspend fun commitToday(
        kind: PickKind,
        ask: Ask,
        epoch: Int,
        part: Parted<TodayPick?>,
    ) {
        val before = currentRecord() ?: return
        if (!askMatches(before, ask)) return
        val saved =
            if (part.settled || part.value != null) {
                commit { current ->
                    if (!askMatches(current, ask) || epoch != epoch(epochKey(kind))) return@commit null
                    if (madeKey(kind) in current.made) return@commit null
                    val pick = part.value
                    if (pick != null && current.hidden.hides(pick.item.id, current.day)) return@commit null
                    val made = if (part.settled || pick != null) current.made + madeKey(kind) else current.made
                    val today = current.today.filterNot { it.kind == kind } + listOfNotNull(pick)
                    current.copy(today = today, made = made)
                }
            } else {
                null
            }
        val latest = saved ?: currentRecord() ?: return
        if (!askMatches(latest, ask)) return
        val hasPick = latest.today.any { it.kind == kind }
        if (hasPick) {
            cancelTodayRetry(kind)
            return
        }
        // Everything was answered from cached pages and no candidate came out: nothing will change until tomorrow.
        if (part.value == null && !part.asked && part.settled) {
            settleTodayEmpty(ask, kind)
            cancelTodayRetry(kind)
            return
        }
        if (todayTries(kind) >= MAX_TODAY_TRIES) {
            settleTodayEmpty(ask, kind)
            cancelTodayRetry(kind)
        } else {
            scheduleTodayRetry(ask, kind)
        }
    }

    private suspend fun makeUsedPart(
        facts: ListeningFacts,
        home: Result<List<HomeSection>>,
        recaps: Map<Int, List<SongItem>>,
        recapsFailed: Boolean,
        ask: Ask,
        now: Long,
    ) {
        val forgotten = if (home.isSuccess) forgottenSongs(home.getOrThrow()) else emptyList()
        val backId =
            currentRecord()
                ?.today
                ?.firstOrNull { it.kind == PickKind.COME_BACK }
                ?.item
                ?.id
        val songs = usedToPlay(facts, recaps, forgotten, now, ask.day, except = backId)
        val failed = home.isFailure || recapsFailed
        val settled = songs.isNotEmpty() || !failed
        if (songs.isEmpty() && !settled) return
        commit { current ->
            if (!askMatches(current, ask) || MADE_USED in current.made) return@commit null
            current.copy(used = songs, made = if (settled) current.made + MADE_USED else current.made)
        }
    }

    private suspend fun makeWebPart(
        facts: ListeningFacts,
        ask: Ask,
        epoch: Int,
        visited: List<String>,
        now: Long,
    ) {
        val candidates = webStartCandidates(facts, ask.day)
        if (candidates.isEmpty()) {
            commitWeb(ask, epoch, null, null, settled = true, visited = visited, similar = emptyMap())
            return
        }
        var anyPageFailed = false
        for (start in candidates) {
            val centre = ArtistItem(start.id, start.name, start.thumbnail)
            val page = pageOrNull(centre.id, ask, now)
            if (page == null) {
                anyPageFailed = true
                continue
            }
            val shelf = page.toShelf(centre)
            val web = webStop(centre, shelf.similar, facts, visited, fallback = start != candidates.first())
            if (web.around.isEmpty()) continue
            val sample = sampleFor(shelf.songs, facts, now)
            commitWeb(ask, epoch, web, sample.sample, sample.settled, visited, shelf.similar.associate { it.id to start.name })
            return
        }
        if (!anyPageFailed) {
            commitWeb(ask, epoch, null, null, settled = true, visited = visited, similar = emptyMap())
        }
    }

    private suspend fun commitWeb(
        ask: Ask,
        epoch: Int,
        web: WebStop?,
        sample: Sample?,
        settled: Boolean,
        visited: List<String>,
        similar: Map<String, String>,
    ) {
        commit { current ->
            if (!askMatches(current, ask) || epoch != epoch(EPOCH_WEB)) return@commit null
            current.copy(
                web = web,
                sample = sample,
                visited = visited,
                made = if (settled) current.made + MADE_WEB else current.made - MADE_WEB,
            )
        }
        // The similar map is only used for this refresh's release reasons.
        rememberSimilar(similar)
    }

    /** Releases the store already knows, so the page can show them without waiting for today's check. */
    private suspend fun publishKnownReleases(
        facts: ListeningFacts,
        ask: Ask,
    ) {
        val releases = knownReleases(releaseStoreFor(ask), facts, ask)
        commit { record ->
            if (!askMatches(record, ask)) return@commit null
            record.copy(releases = releases)
        }
    }

    private suspend fun knownReleases(
        store: ReleaseStore,
        facts: ListeningFacts,
        ask: Ask,
    ): List<NewRelease> {
        val leaders = currentRecord()?.leaders.orEmpty()
        return newThisWeek(store, facts, similarForReleases(), ask.day)
            .filter { albumAllowed(it.album) && releaseReasonAllowed(it, facts, leaders) }
    }

    private suspend fun refreshReleases(
        facts: ListeningFacts,
        ask: Ask,
        now: Long,
    ) {
        var store = releaseStoreFor(ask)
        val current = currentRecord() ?: return
        var settled = MADE_RELEASES in current.made
        if (!settled && !cooling(KEY_RELEASES, now)) {
            val list = answering { source.newReleases() }
            if (list.isSuccess) {
                store = store.withYouTubeList(list.getOrThrow().filter(::albumAllowed), ask.day)
                settled = true
                clearFailure(KEY_RELEASES)
            } else {
                recordFailure(KEY_RELEASES, now)
            }
        }
        var pages = 0
        for (artist in artistsToCheck(facts, store, ask.day)) {
            val page = pageOrNull(artist.id, ask, now) ?: continue
            val shelf = page.toShelf(ArtistItem(artist.id, artist.name, artist.thumbnail))
            store = store.withArtistPage(artist.id, shelf.albums, ask.day)
            pages++
            if (pages % STORE_PAGES_PER_WRITE == 0) saveStoreFor(store, ask)
        }
        saveStoreFor(store, ask)
        val releases = knownReleases(store, facts, ask)
        commit { record ->
            if (!askMatches(record, ask)) return@commit null
            record.copy(
                releases = releases,
                made = if (settled) record.made + MADE_RELEASES else record.made - MADE_RELEASES,
            )
        }
    }

    // ---- Pieces shared by the parts ----

    private suspend fun goDeeperTask(
        facts: ListeningFacts,
        ask: Ask,
        hidden: List<NotToday>,
        today: LocalDate,
        now: Long,
        similar: MutableMap<String, String>,
    ): Parted<TodayPick?> {
        val artists = deeperArtistsToday(facts, today)
        var failed = false
        var requested = 0
        ensurePageCache(ask)
        val shelves =
            artists.mapNotNull { known ->
                val page =
                    pageOrNull(known.id, ask, now) { requested++ } ?: run {
                        failed = true
                        null
                    } ?: return@mapNotNull null
                val shelf = page.toShelf(ArtistItem(known.id, known.name, known.thumbnail))
                shelf.similar.forEach { artist -> similar.putIfAbsent(artist.id, known.name) }
                shelf
            }
        val albums = albumsToFetch(shelves, hidden, today)
        val albumSongs = HashMap<String, List<SongItem>>()
        for (album in albums) {
            if (!cooling("album:${album.id}", now)) requested++
            val songs = albumSongsOrNull(album.id, now)
            if (songs == null) failed = true else albumSongs[album.id] = songs
        }
        val pick = goDeeper(shelves, albumSongs, facts, hidden, today)
        return Parted(pick, pick != null || !failed, similar, asked = requested > 0)
    }

    /**
     * "Somewhere near": the nearest favourite's strangers first, then the other leaders' strangers in order, then one
     * more hop through the strangers' own neighbours. At most [NEAR_PAGE_LIMIT] artist pages are read; a page that fails
     * leaves the part unsettled so the retry can ask again.
     */
    private suspend fun somewhereNearTask(
        facts: ListeningFacts,
        leaders: List<KnownArtist>,
        mixLeader: KnownArtist?,
        ask: Ask,
        hidden: List<NotToday>,
        today: LocalDate,
        now: Long,
        similarOut: MutableMap<String, String>,
    ): Parted<TodayPick?> {
        val first = nearFavourite(leaders, mixLeader, today)
        val favourites = (listOfNotNull(first) + leaders).distinctBy { it.id }
        if (favourites.isEmpty()) return Parted(null, true)

        var pages = 0
        var requested = 0
        var failed = false
        var exhausted = false
        val tried = HashSet<String>()
        val secondHop = ArrayList<Pair<KnownArtist, ArtistItem>>()

        suspend fun fetch(id: String): ArtistPageResult? {
            if (pages >= NEAR_PAGE_LIMIT) {
                exhausted = true
                return null
            }
            pages++
            val page = pageOrNull(id, ask, now) { requested++ }
            if (page == null) failed = true
            return page
        }

        for (favourite in favourites) {
            if (exhausted) break
            if (!tried.add(favourite.id)) continue
            val page = fetch(favourite.id) ?: continue
            val shelf = page.toShelf(ArtistItem(favourite.id, favourite.name, favourite.thumbnail))
            similarOut.putAll(shelf.similar.associate { it.id to favourite.name })
            val strangers = ArrayList<ArtistShelf>()
            for (artist in shelf.similar.take(STRANGER_PAGES)) {
                if (exhausted) break
                if (artist.id.isBlank() || !tried.add(artist.id)) continue
                val strangerPage = fetch(artist.id) ?: continue
                val stranger = strangerPage.toShelf(artist)
                strangers += stranger
                stranger.similar.forEach { next ->
                    if (next.id.isNotBlank() &&
                        next.id !in tried &&
                        !facts.knowsArtist(next.id, next.title)
                    ) {
                        secondHop += favourite to next
                    }
                }
            }
            val pick = somewhereNear(favourite, strangers, facts, hidden, today)
            if (pick != null) return Parted(pick, true, similarOut, asked = requested > 0)
        }

        // One more hop: the neighbours of the strangers, still only people the owner has never played, liked or saved.
        for ((favourite, artist) in secondHop) {
            if (exhausted) break
            if (artist.id.isBlank() || !tried.add(artist.id)) continue
            val page = fetch(artist.id) ?: continue
            val shelf = page.toShelf(artist)
            similarOut.putAll(shelf.similar.associate { it.id to favourite.name })
            val pick = somewhereNear(favourite, listOf(shelf), facts, hidden, today)
            if (pick != null) return Parted(pick, true, similarOut, asked = requested > 0)
        }

        return Parted(null, !failed, similarOut, asked = requested > 0)
    }

    /** The Clip length setting, read each time so a change needs no new request. */
    private fun sampleSeconds(): Int = clipSecondsOf(settings.metroLoopSampleSeconds)

    private suspend fun sampleFor(
        songs: List<SongItem>,
        facts: ListeningFacts,
        now: Long,
        avoidSongIds: Set<String> = emptySet(),
        prefetch: Boolean = false,
        onDetails: ((Duration) -> Unit)? = null,
    ): SampleAnswer {
        val base = sampleOf(songs, facts, sampleSeconds(), avoidSongIds) ?: return SampleAnswer(null, true)
        if (base.song.duration != null) return SampleAnswer(base, true)
        val key = "details:${base.song.id}"
        val cached = synchronized(memory) { cachedDetailsLocked(base.song.id) }
        if (cached != null) {
            if (songAllowed(cached)) {
                if (prefetch) clearPrefetchFailure(key) else clearFailure(key)
                return SampleAnswer(
                    sampleOf(songs.map { if (it.id == cached.id) cached else it }, facts, sampleSeconds(), avoidSongIds),
                    true,
                )
            }
            synchronized(memory) { dropDetailsLocked(cached.id) }
        }
        // Popular lists may carry no length: ask for the chosen song's details first. SongItem.duration is seconds.
        if (prefetch) {
            if (prefetchCooling(key, now)) return SampleAnswer(base, false)
        } else if (cooling(key, now)) {
            return SampleAnswer(base, false)
        }
        val detailsMark = timeSource.markNow()
        try {
            val detailed =
                if (prefetch) {
                    answering { source.songDetails(base.song.id) }.getOrNull()
                } else {
                    answering { request { source.songDetails(base.song.id) } }.getOrNull()
                }
            if (detailed == null || !songAllowed(detailed)) {
                if (prefetch) recordPrefetchFailure(key, now) else recordFailure(key, now)
                return SampleAnswer(base, false)
            }
            synchronized(memory) { storeDetailsLocked(detailed) }
            if (prefetch) clearPrefetchFailure(key) else clearFailure(key)
            return SampleAnswer(
                sampleOf(songs.map { if (it.id == detailed.id) detailed else it }, facts, sampleSeconds(), avoidSongIds),
                true,
            )
        } finally {
            onDetails?.invoke(detailsMark.elapsedNow())
        }
    }

    // ---- Reads and writes. The state lock is short; nothing here waits for a request. ----

    private suspend fun currentRecord(): SavedPicks? = stateLock.withLock { readSaved() }

    private fun askFor(record: SavedPicks): Ask = Ask(source.account(), contentLanguage(settings), record.day)

    private fun currentAsk(): Ask = Ask(source.account(), contentLanguage(settings), localDay())

    private suspend fun commit(block: (SavedPicks) -> SavedPicks?): SavedPicks? =
        stateLock.withLock {
            val current = readSaved() ?: return@withLock null
            val next = block(current) ?: return@withLock null
            savePublished(next)
            next
        }

    private fun askMatches(
        saved: SavedPicks,
        ask: Ask,
    ): Boolean =
        saved.account == ask.account &&
            saved.language == ask.language &&
            saved.day == ask.day &&
            source.account() == ask.account &&
            contentLanguage(settings) == ask.language

    private fun askRecordMatches(
        saved: SavedPicks,
        ask: Ask,
    ): Boolean = saved.account == ask.account && saved.language == ask.language && saved.day == ask.day

    private suspend fun commitRecaps(
        recaps: Map<Int, List<SongItem>>,
        ask: Ask,
    ) {
        commit { current ->
            if (!askMatches(current, ask)) return@commit null
            current.copy(recaps = recaps, recapsOn = ask.day)
        }
    }

    private suspend fun saveStoreFor(
        store: ReleaseStore,
        ask: Ask,
    ) {
        stateLock.withLock {
            val current = readSaved() ?: return@withLock
            if (!askMatches(current, ask)) return@withLock
            saveStore(store.copy(account = ask.account))
        }
    }

    private fun releaseStoreFor(ask: Ask): ReleaseStore {
        val store = readStore()
        return when {
            store.account == null -> store.copy(account = ask.account)
            store.account != ask.account -> ReleaseStore(account = ask.account)
            else -> store
        }
    }

    private fun filterSaved(
        saved: SavedPicks,
        facts: ListeningFacts?,
    ): SavedPicks {
        val leaders = saved.leaders.filterNot { isBlockedArtist(it.name, it.id) }
        val leaderIds = leaders.mapTo(HashSet()) { it.id }
        val quickPickMix = leaders.isEmpty()
        val mixes =
            saved.mixes
                .mapNotNull { (id, mix) ->
                    if (isBlockedArtistId(id) || (!quickPickMix && id !in leaderIds)) {
                        null
                    } else {
                        val songs = playable(mix.songs)
                        if (songs.isEmpty() && id !in saved.mixSettled) null else id to mix.copy(songs = songs)
                    }
                }.toMap()
        val leaderId = saved.leaderId?.takeIf { id -> leaders.any { it.id == id } } ?: mixes.keys.firstOrNull()
        val keepSettled =
            mixes.keys +
                listOfNotNull(leaderId) +
                if (quickPickMix) saved.mixSettled.filter { it.isBlank() } else emptyList()
        val keptToday = saved.today.filter(::pickAllowed).distinctBy { it.kind }
        val droppedKinds = saved.today.filterNot { it in keptToday }.mapTo(HashSet()) { it.kind }
        var made = saved.made
        droppedKinds.forEach { made = made - madeKey(it) }
        if (leaders.size != saved.leaders.size) made = made - MADE_LEADERS
        val web =
            saved.web?.let { stop ->
                if (isBlockedArtist(stop.centre.title, stop.centre.id)) {
                    null
                } else {
                    val around = stop.around.filter { itemAllowed(it) }.filterIsInstance<ArtistItem>()
                    if (around.isEmpty()) null else stop.copy(around = around)
                }
            }
        if (saved.web != null && web == null) made = made - MADE_WEB
        val sample = saved.sample?.takeIf { songAllowed(it.song) }
        val released =
            saved.releases.filter { albumAllowed(it.album) && releaseReasonAllowed(it, facts, saved.leaders) }
        return saved.copy(
            leaders = leaders,
            leaderId = leaderId,
            mixes = mixes,
            openers = saved.openers.filterKeys { it in leaderIds }, // MetroLoop: T164
            mixSettled = saved.mixSettled.intersect(keepSettled),
            today = keptToday,
            used = playable(saved.used),
            releases = released,
            web = web,
            sample = sample,
            made = made,
            previousMix = saved.previousMix?.let { it.copy(songs = playable(it.songs)) },
            previousToday = saved.previousToday.filter(::pickAllowed),
        )
    }

    /**
     * T137: Your Mix and Three for today for the car, read from the same saved day the phone's Home draws. It never asks the
     * network: until [refresh] has the new day's answers, the day before stands in for them. Offline it is what the phone
     * shows and nothing more. The saved text is only read when nothing has been published yet.
     */
    fun carPicks(): CarPicks {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return CarPicks()
        if (shownCar.value == null) {
            val saved = readSaved()?.let { filterSaved(it, facts = null) } ?: return CarPicks()
            // Something published meanwhile is newer than what was just read.
            shownCar.compareAndSet(null, ShownCar(saved.account, saved.language, saved.carPicks()))
        }
        return shownCar.value
            ?.takeIf { it.account == source.account() && it.language == contentLanguage(settings) }
            ?.picks
            ?: CarPicks()
    }

    private suspend fun savePublished(saved: SavedPicks) {
        val shown = filterSaved(saved, facts = null)
        save(shown)
        publish(shown, loading = isRefreshing() && !isQuiet())
    }

    private fun publish(
        saved: SavedPicks,
        loading: Boolean,
    ) {
        _state.value =
            HomePicksState(
                day = saved.day,
                leaders = saved.leaders,
                mix = saved.mixOf(saved.leaderId),
                today = PickKind.entries.mapNotNull { kind -> saved.today.firstOrNull { it.kind == kind } },
                used = saved.used,
                releases = saved.releases,
                web = saved.web,
                visited = saved.visited,
                sample = saved.sample,
                loading = loading,
                mixSettled = saved.mixReady(saved.leaderId), // MetroLoop: T164
            )
        // T137: a change made while offline must not bring in the day before; it may not be playable now.
        val offline = synchronized(memory) { offlineShown && !refreshing }
        shownCar.value = ShownCar(saved.account, saved.language, if (offline) _state.value.carPicks() else saved.carPicks())
    }

    private fun publishOffline(
        saved: SavedPicks,
        facts: ListeningFacts,
        today: LocalDate,
    ) {
        setOfflineShown(true)
        val view = offlineView(saved, facts, today)
        _state.value = view
        shownCar.value = ShownCar(saved.account, saved.language, view.carPicks())
    }

    private fun readSaved(): SavedPicks? =
        settings.metroloopHomePicksJson
            .takeIf { it.isNotBlank() }
            ?.let { runCatching { homePicksJson.decodeFromString<SavedPicks>(it) }.getOrNull() }

    private fun save(saved: SavedPicks) {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return
        settings.metroloopHomePicksJson = homePicksJson.encodeToString(saved)
    }

    private fun readStore(): ReleaseStore =
        settings.metroloopHomeReleasesJson
            .takeIf { it.isNotBlank() }
            ?.let { runCatching { releaseStoreJson.decodeFromString<ReleaseStore>(it) }.getOrNull() }
            ?: ReleaseStore()

    private fun saveStore(store: ReleaseStore) {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return
        settings.metroloopHomeReleasesJson = releaseStoreJson.encodeToString(store)
    }

    private fun clearSavedText() {
        settings.metroloopHomePicksJson = ""
        settings.metroloopHomeReleasesJson = ""
    }

    private fun localDay(): LocalDate = Instant.fromEpochMilliseconds(clock.now().toEpochMilliseconds()).toLocalDateTime(zone()).date

    // ---- Requests, failures and caches. The maps are in memory only. ----

    private fun isRefreshing(): Boolean = synchronized(memory) { refreshing }

    private fun setRefreshing(value: Boolean) {
        synchronized(memory) { refreshing = value }
        _busy.value = value
    }

    /** True once the page has everything visible: later commits publish without turning the page back to loading. */
    private fun isQuiet(): Boolean = synchronized(memory) { quiet }

    private fun setQuiet(value: Boolean) {
        synchronized(memory) { quiet = value }
    }

    private fun epoch(key: String): Int = synchronized(memory) { epochs[key] ?: 0 }

    private fun bumpEpoch(key: String): Int =
        synchronized(memory) {
            val next = (epochs[key] ?: 0) + 1
            epochs[key] = next
            next
        }

    // ---- The two caches. Both are small LRUs; the web on screen is never dropped. ----

    private fun cachedPageLocked(id: String): ArtistPageResult? {
        val page = pageCache[id] ?: return null
        pageOrder.remove(id)
        pageOrder.add(id)
        return page
    }

    private fun storePageLocked(
        id: String,
        page: ArtistPageResult,
    ) {
        pageCache[id] = page
        pageOrder.remove(id)
        pageOrder.add(id)
        if (pageCache.size <= MAX_PAGE_CACHE) return
        val protected = webArtistIdsLocked()
        val order = pageOrder.iterator()
        while (pageCache.size > MAX_PAGE_CACHE && order.hasNext()) {
            val old = order.next()
            if (old in protected) continue
            order.remove()
            pageCache.remove(old)
        }
    }

    private fun cachedDetailsLocked(id: String): SongItem? {
        val song = detailsCache[id] ?: return null
        detailsOrder.remove(id)
        detailsOrder.add(id)
        return song
    }

    private fun storeDetailsLocked(song: SongItem) {
        detailsCache[song.id] = song
        detailsOrder.remove(song.id)
        detailsOrder.add(song.id)
        if (detailsCache.size <= MAX_DETAILS_CACHE) return
        val protected = webArtistIdsLocked()
        val order = detailsOrder.iterator()
        while (detailsCache.size > MAX_DETAILS_CACHE && order.hasNext()) {
            val old = order.next()
            val songOfOld = detailsCache[old]
            if (songOfOld != null && songOfOld.artists.any { it.id != null && it.id in protected }) continue
            order.remove()
            detailsCache.remove(old)
        }
    }

    private fun dropDetailsLocked(id: String) {
        detailsCache.remove(id)
        detailsOrder.remove(id)
    }

    private fun webArtistIdsLocked(): Set<String> =
        _state.value.web
            ?.let { web -> (listOf(web.centre) + web.around).mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet() }
            .orEmpty()

    // ---- Kept facts for web moves. Fresh reads fill it; older reads never overwrite newer ones. ----

    private fun beginFactsRead(): Long = synchronized(memory) { ++factsGeneration }

    private fun storeFactsIfLatest(
        token: Long,
        facts: ListeningFacts,
        account: String,
        language: String,
        at: Long,
        blockedVersion: Int,
    ) {
        synchronized(memory) {
            if (token != factsGeneration) return
            keptFacts = KeptFacts(facts, account, language, at, blockedVersion)
            armFactsExpiryLocked()
        }
    }

    private fun armFactsExpiryLocked() {
        factsExpiryJob?.cancel()
        lateinit var job: Job
        job =
            scope.launch(dispatcher, start = CoroutineStart.LAZY) {
                try {
                    delay(FACTS_MAX_AGE_MS.milliseconds)
                    synchronized(memory) {
                        if (factsExpiryJob === job) {
                            keptFacts = null
                            factsExpiryJob = null
                        }
                    }
                } finally {
                    synchronized(memory) {
                        if (factsExpiryJob === job) factsExpiryJob = null
                    }
                }
            }
        factsExpiryJob = job
        job.start()
    }

    private fun invalidateFactsLocked() {
        ++factsGeneration
        keptFacts = null
        val refresh = factsRefreshJob
        factsRefreshJob = null
        refresh?.cancel()
        val expiry = factsExpiryJob
        factsExpiryJob = null
        expiry?.cancel()
    }

    private fun invalidateFacts() {
        synchronized(memory) { invalidateFactsLocked() }
    }

    private fun keptFactsFor(
        account: String,
        language: String,
        now: Long,
    ): ListeningFacts? =
        synchronized(memory) {
            val kept = keptFacts ?: return@synchronized null
            if (kept.account != account || kept.language != language || kept.blockedVersion != BlockedContent.version.value) {
                invalidateFactsLocked()
                return@synchronized null
            }
            if (now - kept.fetchedAt !in 0 until FACTS_MAX_AGE_MS) return@synchronized null
            kept.facts
        }

    private suspend fun readFreshFacts(
        account: String,
        language: String,
        now: Long,
    ): ListeningFacts? {
        val token = beginFactsRead()
        val blockedVersion = BlockedContent.version.value
        val facts = answering { source.facts(now) }.getOrNull() ?: return null
        storeFactsIfLatest(token, facts, account, language, clock.now().toEpochMilliseconds(), blockedVersion)
        return facts
    }

    private suspend fun factsForWeb(
        ask: Ask,
        now: Long,
    ): FactsForWeb? {
        val kept = keptFactsFor(ask.account, ask.language, now)
        if (kept != null) return FactsForWeb(kept, cached = true)
        val fresh = readFreshFacts(ask.account, ask.language, now) ?: return null
        return FactsForWeb(fresh, cached = false)
    }

    private fun scheduleFactsRefresh(
        account: String,
        language: String,
    ) {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return
        synchronized(memory) {
            if (factsRefreshJob?.isActive == true) return
            lateinit var job: Job
            job =
                scope.launch(dispatcher, start = CoroutineStart.LAZY) {
                    try {
                        yield()
                        refreshFactsInBackground(account, language)
                    } finally {
                        synchronized(memory) {
                            if (factsRefreshJob === job) factsRefreshJob = null
                        }
                    }
                }
            factsRefreshJob = job
            job.start()
        }
    }

    private suspend fun refreshFactsInBackground(
        account: String,
        language: String,
    ) {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return
        if (contentLanguage(settings) != language) return
        val token = beginFactsRead()
        val blockedVersion = BlockedContent.version.value
        val now = clock.now().toEpochMilliseconds()
        val facts = answering { source.facts(now) }.getOrNull() ?: return
        if (contentLanguage(settings) != language) return
        storeFactsIfLatest(token, facts, account, language, clock.now().toEpochMilliseconds(), blockedVersion)
    }

    private fun resetMemory() {
        synchronized(memory) {
            invalidateFactsLocked()
            epochs.clear()
            failedAt.clear()
            pageCache.clear()
            pageOrder.clear()
            pageLocks.clear()
            detailsCache.clear()
            detailsOrder.clear()
            prefetchFailedAt.clear()
            prefetchRetryOnConnect = false
            prefetchJob?.cancel()
            prefetchJob = null
            prefetchTask = null
            prefetchKey = null
            pendingPrefetch = null
            radioCalls.clear()
            mixRetries.values.forEach { it.cancel() }
            mixRetries.clear()
            mixAttempts.clear()
            mixTriesKey = null
            todayRetries.values.forEach { it.cancel() }
            todayRetries.clear()
            todayAttempts.clear()
            todayTriesKey = null
            lastForcedAt.clear()
            cacheKey = null
        }
    }

    private fun cooling(
        key: String,
        now: Long,
    ): Boolean =
        synchronized(memory) {
            val at = failedAt[key] ?: return false
            now - at in 0 until RETRY_MS
        }

    private fun recordFailure(
        key: String,
        now: Long,
    ) {
        synchronized(memory) { failedAt[key] = now }
    }

    private fun clearFailure(key: String) {
        synchronized(memory) { failedAt.remove(key) }
    }

    /** A prefetch failure only holds back the next prefetch; a tap always asks for itself. */
    private fun prefetchCooling(
        key: String,
        now: Long,
    ): Boolean =
        synchronized(memory) {
            val at = prefetchFailedAt[key] ?: return false
            now - at in 0 until PREFETCH_RETRY_MS
        }

    private fun recordPrefetchFailure(
        key: String,
        now: Long,
    ) {
        synchronized(memory) { prefetchFailedAt[key] = now }
    }

    private fun clearPrefetchFailure(key: String) {
        synchronized(memory) { prefetchFailedAt.remove(key) }
    }

    /** The tries saved with the day, cached in memory; a restart reads them back instead of granting three more. */
    private fun mixTries(id: String): Int =
        synchronized(memory) {
            reloadMixTriesLocked()
            mixAttempts[id] ?: 0
        }

    private fun reloadMixTriesLocked() {
        val key = cacheKey ?: CacheKey(source.account(), contentLanguage(settings), localDay())
        if (mixTriesKey == key) return
        mixTriesKey = key
        mixAttempts.clear()
        val saved = readSaved()
        if (saved != null && saved.day == key.day && saved.account == key.account && saved.language == key.language) {
            mixAttempts.putAll(saved.mixTries)
        }
    }

    private suspend fun countMixTry(
        ask: Ask,
        id: String,
    ): Int {
        var tries = mixTries(id) + 1
        commit { current ->
            if (!askMatches(current, ask)) return@commit null
            tries = (current.mixTries[id] ?: 0) + 1
            current.copy(mixTries = current.mixTries + (id to tries))
        }
        synchronized(memory) { mixAttempts[id] = tries }
        return tries
    }

    private suspend fun countMixFail(
        ask: Ask,
        id: String,
    ) {
        commit { current ->
            if (!askMatches(current, ask)) return@commit null
            current.copy(mixFails = current.mixFails + (id to (current.mixFails[id] ?: 0) + 1))
        }
    }

    private fun cancelMixRetries() {
        synchronized(memory) {
            mixRetries.values.forEach { it.cancel() }
            mixRetries.clear()
        }
    }

    /** The tries saved with the day for each Today kind, cached in memory like the mix tries. */
    private fun todayTries(kind: PickKind): Int =
        synchronized(memory) {
            reloadTodayTriesLocked()
            todayAttempts[kind.name] ?: 0
        }

    private fun reloadTodayTriesLocked() {
        val key = cacheKey ?: CacheKey(source.account(), contentLanguage(settings), localDay())
        if (todayTriesKey == key) return
        todayTriesKey = key
        todayAttempts.clear()
        val saved = readSaved()
        if (saved != null && saved.day == key.day && saved.account == key.account && saved.language == key.language) {
            todayAttempts.putAll(saved.todayTries)
        }
    }

    private suspend fun countTodayTry(
        ask: Ask,
        kind: PickKind,
    ): Int {
        val before = currentRecord() ?: return todayTries(kind)
        if (!askMatches(before, ask)) return todayTries(kind)
        var tries = todayTries(kind) + 1
        var counted = false
        commit { current ->
            if (!askMatches(current, ask)) return@commit null
            tries = (current.todayTries[kind.name] ?: 0) + 1
            counted = true
            current.copy(todayTries = current.todayTries + (kind.name to tries))
        }
        if (counted) synchronized(memory) { todayAttempts[kind.name] = tries } else return todayTries(kind)
        return tries
    }

    private fun cancelTodayRetries() {
        synchronized(memory) {
            todayRetries.values.forEach { it.cancel() }
            todayRetries.clear()
        }
    }

    private fun cancelTodayRetry(kind: PickKind) {
        synchronized(memory) { todayRetries.remove(kind)?.cancel() }
    }

    /** Waits out the cool-off, then runs the missing kind again; a kind that keeps coming back empty is left out. */
    private suspend fun scheduleTodayRetry(
        ask: Ask,
        kind: PickKind,
    ) {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return
        val current = currentRecord() ?: return
        if (!askMatches(current, ask)) return
        if (synchronized(memory) { todayRetries[kind]?.isActive == true }) return
        lateinit var job: Job
        job =
            scope.launch(dispatcher, start = CoroutineStart.LAZY) {
                delay(RETRY_MS)
                synchronized(memory) {
                    if (todayRetries[kind] === job) todayRetries.remove(kind)
                }
                retryToday(ask, kind)
            }
        synchronized(memory) {
            todayRetries.put(kind, job)?.cancel()
        }
        job.start()
    }

    private suspend fun retryToday(
        ask: Ask,
        kind: PickKind,
    ) {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return
        // One Today part at a time with a full refresh, so the same kind is not run twice at once.
        refreshLock.withLock { doRetryToday(ask, kind) }
    }

    private suspend fun doRetryToday(
        ask: Ask,
        kind: PickKind,
    ) {
        val current = currentRecord() ?: return
        if (!askMatches(current, ask)) return
        if (current.today.any { it.kind == kind }) return
        if (todayTries(kind) >= MAX_TODAY_TRIES) {
            settleTodayEmpty(ask, kind)
            return
        }
        if (!source.online()) {
            scheduleTodayRetry(ask, kind)
            return
        }
        val now = clock.now().toEpochMilliseconds()
        val facts = readFreshFacts(ask.account, ask.language, now)
        if (facts == null) {
            scheduleTodayRetry(ask, kind)
            return
        }
        val latest = currentRecord() ?: return
        if (!askMatches(latest, ask) || latest.today.any { it.kind == kind }) return
        // A kind that settled empty was marked made; open it so commitToday can answer it again.
        val reopened =
            if (madeKey(kind) in latest.made) {
                commit { record ->
                    if (!askMatches(record, ask)) return@commit null
                    if (madeKey(kind) !in record.made) return@commit null
                    record.copy(made = record.made - madeKey(kind))
                } ?: return
            } else {
                latest
            }
        makeTodayPart(kind, facts, ask, epoch(epochKey(kind)), reopened.hidden, now)
    }

    /** After the last try an empty kind is marked answered, so neither refresh nor a restart asks it again today. */
    private suspend fun settleTodayEmpty(
        ask: Ask,
        kind: PickKind,
    ) {
        commit { record ->
            if (!askMatches(record, ask)) return@commit null
            if (madeKey(kind) in record.made) return@commit null
            record.copy(made = record.made + madeKey(kind))
        }
    }

    /** After a restart, a kind saved as answered-but-empty still gets its waiting retry. */
    private suspend fun resumeTodayRetries(ask: Ask) {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return
        val current = currentRecord() ?: return
        if (!askMatches(current, ask)) return
        for (kind in PickKind.entries) {
            if (current.today.any { it.kind == kind }) continue
            if (madeKey(kind) !in current.made) continue
            if (todayTries(kind) >= MAX_TODAY_TRIES) continue
            scheduleTodayRetry(ask, kind)
        }
    }

    /** Waits out the radio's cool-off, then tries the leader again; an always-failing leader settles on its third try. */
    private fun scheduleMixRetry(
        ask: Ask,
        leaderId: String,
    ) {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return
        // A timer already waiting is not pushed back: it still fires from the first failure.
        if (synchronized(memory) { mixRetries[leaderId]?.isActive == true }) return
        lateinit var job: Job
        job =
            scope.launch(dispatcher, start = CoroutineStart.LAZY) {
                delay(RETRY_MS)
                synchronized(memory) {
                    if (mixRetries[leaderId] === job) mixRetries.remove(leaderId)
                }
                retryMix(ask, leaderId)
            }
        synchronized(memory) {
            mixRetries.put(leaderId, job)?.cancel()
        }
        job.start()
    }

    private suspend fun retryMix(
        ask: Ask,
        leaderId: String,
    ) {
        if (settings.metroLoopHomeStyle == HomeStyle.METROLIST) return
        val current = currentRecord() ?: return
        if (!askMatches(current, ask)) return
        if (leaderId in current.mixSettled) return
        val leader = current.leaders.firstOrNull { it.id == leaderId } ?: return
        if (!source.online()) {
            scheduleMixRetry(ask, leaderId)
            return
        }
        val now = clock.now().toEpochMilliseconds()
        if (mixTries(leaderId) < MAX_MIX_TRIES && cooling("radio:$leaderId", now)) {
            scheduleMixRetry(ask, leaderId)
            return
        }
        val facts = readFreshFacts(ask.account, ask.language, now)
        if (facts == null) {
            scheduleMixRetry(ask, leaderId)
            return
        }
        val latest = currentRecord() ?: return
        if (!askMatches(latest, ask) || leaderId in latest.mixSettled) return
        fetchMix(ask, leader, latest.leaders, facts, now, force = false)
    }

    private fun ensurePageCache(ask: Ask) {
        val key = CacheKey(ask.account, ask.language, ask.day)
        synchronized(memory) {
            if (cacheKey != key) {
                invalidateFactsLocked()
                pageCache.clear()
                pageOrder.clear()
                pageLocks.clear()
                detailsCache.clear()
                detailsOrder.clear()
                prefetchFailedAt.clear()
                prefetchRetryOnConnect = false
                prefetchJob?.cancel()
                prefetchJob = null
                prefetchTask = null
                prefetchKey = null
                pendingPrefetch = null
                radioCalls.clear()
                mixRetries.values.forEach { it.cancel() }
                mixRetries.clear()
                mixAttempts.clear()
                mixTriesKey = null
                todayRetries.values.forEach { it.cancel() }
                todayRetries.clear()
                todayAttempts.clear()
                todayTriesKey = null
                lastForcedAt.clear()
                cacheKey = key
            }
        }
    }

    private suspend fun pageOrNull(
        id: String,
        ask: Ask,
        now: Long,
        onCache: ((Boolean) -> Unit)? = null,
        prefetch: Boolean = false,
        requested: (() -> Unit)? = null,
    ): ArtistPageResult? {
        if (id.isBlank()) return null
        val key = "artist:$id"
        ensurePageCache(ask)
        synchronized(memory) { cachedPageLocked(id) }?.let {
            onCache?.invoke(true)
            if (prefetch) clearPrefetchFailure(key) else clearFailure(key)
            return filterPage(it)
        }
        if (prefetch) {
            if (prefetchCooling(key, now)) return null
            return answering { page(id, ask, requested, onCache, prefetch = true) }
                .onSuccess { clearPrefetchFailure(key) }
                .onFailure { recordPrefetchFailure(key, now) }
                .getOrNull()
        }
        if (cooling(key, now)) return null
        return answering { page(id, ask, requested, onCache) }
            .onSuccess {
                clearFailure(key)
                clearPrefetchFailure(key)
            }.onFailure { recordFailure(key, now) }
            .getOrNull()
    }

    private suspend fun page(
        id: String,
        ask: Ask,
        requested: (() -> Unit)? = null,
        onCache: ((Boolean) -> Unit)? = null,
        prefetch: Boolean = false,
    ): ArtistPageResult {
        ensurePageCache(ask)
        synchronized(memory) { cachedPageLocked(id) }?.let {
            onCache?.invoke(true)
            return filterPage(it)
        }
        val lock = synchronized(memory) { pageLocks.getOrPut(id) { Mutex() } }
        return lock.withLock {
            synchronized(memory) { cachedPageLocked(id) }?.let {
                onCache?.invoke(true)
                return@withLock filterPage(it)
            }
            requested?.invoke()
            onCache?.invoke(false)
            val page =
                if (prefetch) {
                    source.artist(id)
                } else {
                    request { source.artist(id) }
                }
            synchronized(memory) { storePageLocked(id, page) }
            filterPage(page)
        }
    }

    private suspend fun albumSongsOrNull(
        id: String,
        now: Long,
    ): List<SongItem>? {
        val key = "album:$id"
        if (cooling(key, now)) return null
        return answering { request { source.album(id) } }
            .onSuccess { clearFailure(key) }
            .onFailure { recordFailure(key, now) }
            .getOrNull()
            ?.filter(::songAllowed)
    }

    private suspend fun radioFor(
        ask: Ask,
        leader: KnownArtist,
        facts: ListeningFacts,
        now: Long,
        force: Boolean = false,
    ): RadioAnswer {
        val id = leader.id
        val key = "radio:$id"
        if (!force && cooling(key, now)) return RadioAnswer(emptyList(), good = false, tries = mixTries(id))
        val mine = CompletableDeferred<RadioAnswer>()
        val shared =
            synchronized(memory) {
                radioCalls[id] ?: mine.also { radioCalls[id] = it }
            }
        if (shared !== mine) return shared.await()
        try {
            // MetroLoop: T164 an artist without a radio gets the radio of a song of theirs.
            val result =
                answering { request { source.artistRadio(id) } }
                    .map(::playable)
                    .let { own -> if (own.isSuccess && own.getOrThrow().isEmpty()) songRadios(leader, facts, ask.day) else own }
            val tries = if (result.isSuccess) countMixTry(ask, id) else mixTries(id).also { countMixFail(ask, id) }
            if (force) synchronized(memory) { lastForcedAt[id] = now }
            val songs = result.getOrNull().orEmpty()
            val good = songs.isNotEmpty()
            if (good) clearFailure(key) else recordFailure(key, now)
            return RadioAnswer(songs, good, tries).also { mine.complete(it) }
        } catch (e: Throwable) {
            mine.completeExceptionally(e)
            throw e
        } finally {
            synchronized(memory) { if (radioCalls[id] === mine) radioCalls.remove(id) }
        }
    }

    /**
     * MetroLoop: T164. New songs from the radio of one known song by [leader]; a second song is asked only when the first gives
     * too few. A failure only when nothing came and a request failed.
     */
    private suspend fun songRadios(
        leader: KnownArtist,
        facts: ListeningFacts,
        day: LocalDate,
    ): Result<List<SongItem>> {
        val found = LinkedHashMap<String, SongItem>()
        var failure: Throwable? = null
        for (seed in radioSeeds(leader, facts, day)) {
            answering { request { source.songRadio(seed) } }
                .onSuccess { songs -> playable(songs).filterNot(facts::knows).forEach { if (it.id !in found) found[it.id] = it } }
                .onFailure { failure = it }
            if (found.size >= GROUP_SIZE) break
        }
        val failed = failure
        return if (found.isEmpty() && failed != null) Result.failure(failed) else Result.success(found.values.toList())
    }

    private suspend fun homeSections(now: Long): Result<List<HomeSection>> {
        val key = "home"
        if (cooling(key, now)) return Result.failure(IllegalStateException("Cooling"))
        return answering { request { source.homeSections() } }
            .onSuccess { clearFailure(key) }
            .onFailure { recordFailure(key, now) }
    }

    private suspend fun recaps(now: Long): Result<Map<Int, List<SongItem>>> {
        val key = "recaps"
        if (cooling(key, now)) return Result.failure(IllegalStateException("Cooling"))
        return answering { request { source.recaps() } }
            .onSuccess { clearFailure(key) }
            .onFailure { recordFailure(key, now) }
    }

    private suspend fun <T> answering(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    private suspend fun <T> request(block: suspend () -> T): T = requests.withPermit { block() }

    private fun filterPage(page: ArtistPageResult): ArtistPageResult =
        page.copy(
            sections =
                page.sections
                    .mapValues { (title, items) ->
                        if (title == "header") items else items.filter(::itemAllowed)
                    }.filterValues { it.isNotEmpty() },
        )

    private fun playable(songs: List<SongItem>): List<SongItem> =
        BlockedContent.filterPlayableSongs(songs).filterNot { it.isPodcastOrEpisode() }

    private fun songAllowed(song: SongItem): Boolean = !song.isPodcastOrEpisode() && playable(listOf(song)).isNotEmpty()

    private fun albumAllowed(album: AlbumItem): Boolean =
        album.id.isNotBlank() &&
            BlockedContent.filterItems(listOf(album)).isNotEmpty() &&
            album.artists.none { isBlockedArtist(it.name, it.id) }

    private fun itemAllowed(item: YTItem): Boolean =
        when (item) {
            is SongItem -> songAllowed(item)
            is AlbumItem -> albumAllowed(item)
            is ArtistItem -> item.id.isNotBlank() && !isBlockedArtist(item.title, item.id)
            else -> BlockedContent.filterItems(listOf(item)).isNotEmpty()
        }

    private fun isBlockedArtist(
        name: String,
        id: String?,
    ): Boolean {
        val snapshot = BlockedContent.snapshot()
        return snapshot.isArtistBlocked(ArtistTiny(id?.takeIf { it.isNotBlank() }, name)) ||
            snapshot.isArtistBlocked(ArtistTiny(null, name))
    }

    private fun isBlockedArtistId(id: String): Boolean = id.isNotBlank() && BlockedContent.snapshot().isArtistBlocked(ArtistTiny(id, ""))

    private fun releaseReasonAllowed(
        release: NewRelease,
        facts: ListeningFacts?,
        leaders: List<KnownArtist>,
    ): Boolean =
        when (release.reason) {
            ReleaseReason.LIKE_AN_ARTIST_YOU_PLAY -> {
                val id = release.favouriteId ?: favouriteIdOf(release.artist.orEmpty(), facts, leaders)
                !isBlockedArtist(release.artist.orEmpty(), id) && (id == null || !isBlockedArtistId(id))
            }

            ReleaseReason.ON_YOUTUBE_MUSIC -> {
                true
            }

            else -> {
                !isBlockedArtist(release.artist.orEmpty(), release.artistId)
            }
        }

    private fun favouriteIdOf(
        name: String,
        facts: ListeningFacts?,
        leaders: List<KnownArtist>,
    ): String? {
        val cleaned = cleanedArtistName(name).takeIf { it.isNotEmpty() } ?: return null
        leaders.firstOrNull { cleanedArtistName(it.name) == cleaned && it.id.isNotBlank() }?.let { return it.id }
        return facts?.artists?.firstOrNull { cleanedArtistName(it.name) == cleaned && it.id.isNotBlank() }?.id
    }

    private fun pickAllowed(pick: TodayPick): Boolean {
        if (pick.item.id.isBlank() || !itemAllowed(pick.item)) return false
        return when (val reason = pick.reason) {
            is PickReason.FewSongs -> {
                !isBlockedArtist(reason.artist, null)
            }

            is PickReason.FansAlsoLike -> {
                !isBlockedArtist(reason.favourite, reason.favouriteId) && !isBlockedArtist(reason.artist, null)
            }

            else -> {
                true
            }
        }
    }

    // ---- The similar map is only used for this refresh's release reasons. ----

    private val similarNames = LinkedHashMap<String, String>()

    private fun rememberSimilar(values: Map<String, String>) {
        synchronized(memory) { values.forEach { (key, value) -> similarNames.putIfAbsent(key, value) } }
    }

    private fun similarForReleases(): Map<String, String> = synchronized(memory) { LinkedHashMap(similarNames) }

    private fun downloadedPick(
        item: YTItem,
        facts: ListeningFacts,
    ): Boolean =
        when (item) {
            is SongItem -> downloadedSong(item, facts)
            is AlbumItem -> item.isDownloaded
            else -> false
        }

    private fun downloadedSong(
        song: SongItem,
        facts: ListeningFacts,
    ): Boolean = song.downloadedAt != null || facts.song(song)?.downloaded == true

    /** Downloaded songs must stay playable without YouTube; the rest of today waits for the connection. */
    private fun offlineView(
        saved: SavedPicks,
        facts: ListeningFacts,
        today: LocalDate,
    ): HomePicksState {
        val patched = saved.withFilledThumbnails(facts)
        val leaders = patched.leaders
        val leaderId = saved.leaderId?.takeIf { id -> leaders.any { it.id == id } } ?: leaderOfTheDay(leaders, today)?.id
        val leader = leaderId?.let { id -> leaders.firstOrNull { it.id == id } }
        val kept = saved.mixOf(leaderId)?.let { mix -> mix.copy(songs = mix.songs.filter { downloadedSong(it, facts) }) }
        val mix =
            when {
                kept != null && kept.songs.isNotEmpty() -> kept
                leader != null -> buildMix(leader, leaders, facts, emptyList(), today, offline = true, openerId = saved.openers[leader.id])
                else -> kept
            }
        val picks = saved.today.filter { downloadedPick(it.item, facts) }
        val used = saved.used.filter { downloadedSong(it, facts) }
        return HomePicksState(
            day = saved.day,
            leaders = leaders,
            mix = mix,
            today = picks,
            used = used,
            releases = emptyList(),
            web = null,
            visited = saved.visited,
            sample = null,
            loading = false,
            // Offline cannot be waited out: a mix with downloaded songs is playable, whatever the saved day says.
            mixSettled = mix?.songs?.isNotEmpty() == true,
            offline = true,
        )
    }
}

/**
 * Quick picks from YouTube Music's own list, blocked content already gone. Someone signed out gets no Quick picks from
 * YouTube, only a list of popular songs, so the first long list of songs on the page stands in for them.
 */
private fun quickPicks(sections: List<HomeSection>): List<SongItem> {
    val excluded = sections.heardInShortsItemIds()
    val quick =
        sections.filter(HomeSection::isQuickPicksSection).ifEmpty {
            listOfNotNull(
                sections.firstOrNull { section ->
                    !section.isHeardInShortsSection() && section.items.count { it is SongItem } >= SONG_LIST_SIZE
                },
            )
        }
    val songs =
        quick
            .flatMap { section -> section.items.filterIsInstance<SongItem>() }
            .filterNot { it.id in excluded }
    return BlockedContent.filterPlayableSongs(songs).filterNot { it.isPodcastOrEpisode() }
}

/** YouTube Music's "Forgotten favourites" shelf, when the page happens to carry it. */
private fun forgottenSongs(sections: List<HomeSection>): List<SongItem> {
    val songs =
        sections
            .filter { it.browseId?.startsWith("FEmusic_forgotten_favorites") == true }
            .flatMap { section -> section.items.filterIsInstance<SongItem>() }
    return BlockedContent
        .filterPlayableSongs(songs)
        .filterNot { it.isPodcastOrEpisode() }
        .distinctBy { it.id }
}

private const val KEY_RELEASES = "releases"

/** Fills missing thumbnails on saved leaders and web nodes from [facts] without overwriting existing thumbnails. */
internal fun SavedPicks.withFilledThumbnails(facts: ListeningFacts): SavedPicks {
    val lookup = ArtistThumbnailLookup(facts)
    val filledLeaders =
        leaders.map { leader ->
            if (!leader.thumbnail.isNullOrBlank()) {
                leader
            } else {
                val found = lookup.thumbnailFor(leader.id, leader.name)
                if (found != null) leader.copy(thumbnail = found) else leader
            }
        }
    val filledWeb =
        web?.let { stop ->
            val centre = stop.centre.withFilledThumbnail(lookup)
            val around = stop.around.map { it.withFilledThumbnail(lookup) }
            if (centre == stop.centre && around == stop.around) stop else WebStop(centre, around)
        }
    return if (filledLeaders == leaders && filledWeb == web) this else copy(leaders = filledLeaders, web = filledWeb)
}

private fun ArtistItem.withFilledThumbnail(lookup: ArtistThumbnailLookup): ArtistItem {
    if (!thumbnail.isNullOrBlank()) return this
    val found = lookup.thumbnailFor(id, title) ?: return this
    return copy(thumbnail = found)
}
