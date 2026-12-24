/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T109: what the Search page offers before anything is typed: a few ways in (new releases, charts, mixes made for the
 * listener, playlists from other people) and the moods YouTube Music has playlists for. Which ways exist is decided by pure
 * rules; a way with too little to show is left out, never padded.
 */

package com.metrolist.shared.ui.metroloop.explore

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.model.isPodcastChip
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.metroloop.home.picks.contentLanguage
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.math.abs
import kotlin.time.Clock

/** One way in, in the order the page shows them. PICKED only stands in while one of the others has nothing. */
enum class WayKind { NEW, CHARTS, YOU, PEOPLE, PICKED }

data class Way(
    val kind: WayKind,
    val items: List<YTItem>,
)

data class ExploreState(
    val ways: List<Way> = emptyList(),
    val moods: List<Chip> = emptyList(),
    val loading: Boolean = false,
    /** The last try ended with nothing to show. */
    val failed: Boolean = false,
)

/** The playlists of one mood: not there yet, or the answer, which is empty when YouTube gave none or the request failed. */
class MoodPicks(
    val items: List<PlaylistItem>,
    val failed: Boolean,
    /** When it was read. */
    val at: Long = 0L,
)

/** Where the page reads. A failure is thrown. */
interface ExploreSource {
    suspend fun home(params: String? = null): HomePageData

    /** The sections of the next page of [first]. */
    suspend fun moreHome(
        first: HomePageData,
        token: String,
    ): Pair<List<HomeSection>, String?>

    suspend fun browse(browseId: String): List<HomeSection>

    /** Changes when another account or language must not be shown what was loaded before. */
    fun owner(): String

    fun online(): Boolean
}

/** A way needs a lead and three covers. */
internal const val WAY_MIN_ITEMS = 4
private const val WAYS_SHOWN = 4
private const val HOME_PAGES = 4

/** How many moods lend their playlists when Home has too few of the editors' own. */
private const val PICKED_FROM_MOODS = 3

/** Small, so that a cover read ahead costs next to nothing to decode. */
private const val AHEAD_COVER_PX = 32
private const val FRESH_MS = 30 * 60_000L
internal const val NEW_RELEASES = "FEmusic_new_releases_albums"
internal const val CHARTS = "FEmusic_charts"
private const val HOME = "FEmusic_home"
private const val COMMUNITY = "FEmusic_community"

/** Mixes YouTube makes for one listener, and the playlists its editors put together. */
private const val OWN_MIX_PREFIX = "RDTMAK"
private const val EDITOR_PREFIX = "RDCLAK"

private val PlaylistItem.plainId: String get() = id.removePrefix("VL")

/**
 * The ways in, from what YouTube returned. The charts are its first ranked list of albums, or of songs where the country
 * has no album chart. Nothing stands under two ways.
 */
internal fun exploreWays(
    home: List<HomeSection>,
    newReleases: List<HomeSection>,
    charts: List<HomeSection>,
): List<Way> {
    val seen = mutableSetOf<String>()

    fun way(
        kind: WayKind,
        items: List<YTItem>,
    ): Way? {
        val own = items.distinctBy { it.id }.filterNot { it.id in seen }
        if (own.size < WAY_MIN_ITEMS) return null
        own.mapTo(seen) { it.id }
        return Way(kind, own)
    }
    val playlists = home.flatMap { it.items }.filterIsInstance<PlaylistItem>().filterNot { it.isLocal || it.isEditable }
    val chart =
        charts.firstOrNull { section -> section.items.count { it is AlbumItem } >= WAY_MIN_ITEMS }?.items?.filterIsInstance<AlbumItem>()
            ?: charts
                .firstOrNull { section ->
                    section.items.count { it is SongItem } >= WAY_MIN_ITEMS
                }?.items
                ?.filterIsInstance<SongItem>()
    // The chart comes first: a new album that is also in the chart must keep its rank.
    val chartWay = way(WayKind.CHARTS, chart.orEmpty())
    val newWay = way(WayKind.NEW, newReleases.flatMap { it.items }.filterIsInstance<AlbumItem>())
    val you = way(WayKind.YOU, playlists.filter { it.plainId.startsWith(OWN_MIX_PREFIX) })
    val people =
        way(
            WayKind.PEOPLE,
            home.filter { it.browseId?.startsWith(COMMUNITY) == true }.flatMap { it.items }.filterIsInstance<PlaylistItem>(),
        )
    val ways = listOfNotNull(newWay, chartWay, you, people)
    val picked = if (ways.size < WAYS_SHOWN) way(WayKind.PICKED, playlists.filter { it.plainId.startsWith(EDITOR_PREFIX) }) else null
    return ways + listOfNotNull(picked)
}

/**
 * T113: what may already stand on the empty page while Home's later pages are still being read. Those can bring a way or a
 * mood list further down, so only the ways whose place can no longer change are returned, and the moods under them wait
 * until all four ways are there: nothing on screen ever moves.
 */
internal fun firstWays(
    ways: List<Way>,
    moods: List<Chip>,
): ExploreState {
    val settled = ways.filterNot { it.kind == WayKind.PICKED }.toMutableList()
    // YouTube's own mixes stand above other people's playlists and may come on a later page.
    if (settled.none { it.kind == WayKind.YOU }) settled.removeAll { it.kind == WayKind.PEOPLE }
    return ExploreState(ways = settled, moods = if (settled.size == WAYS_SHOWN) moods else emptyList())
}

/** What may be shown of it: [keep] drops what was blocked or hidden since it was read. A way left with too little goes. */
internal fun ExploreState.allowed(keep: (List<YTItem>) -> List<YTItem>): ExploreState =
    copy(ways = ways.mapNotNull { way -> keep(way.items).takeIf { it.size >= WAY_MIN_ITEMS }?.let { way.copy(items = it) } })

internal fun Map<String, MoodPicks>.allowed(keep: (List<YTItem>) -> List<YTItem>): Map<String, MoodPicks> =
    mapValues { (_, picks) -> MoodPicks(keep(picks.items).filterIsInstance<PlaylistItem>(), picks.failed, picks.at) }.withOwnLeads()

/**
 * T112: YouTube starts several moods with the same playlist. Each mood's card shows its first one that no card before it has,
 * moved to the front; with none of its own left it keeps YouTube's order. The moods stand in the order they were first read,
 * so one that arrives later never changes a card that is already there.
 */
private fun Map<String, MoodPicks>.withOwnLeads(): Map<String, MoodPicks> {
    val shown = mutableSetOf<String>()
    return mapValues { (_, picks) ->
        val own = picks.items.firstOrNull { it.plainId !in shown }
        if (own == null) {
            picks
        } else {
            shown += own.plainId
            MoodPicks(listOf(own) + (picks.items - own), picks.failed, picks.at)
        }
    }
}

/** The same, by the listener's own settings and blocked artists and songs. */
fun ExploreState.allowed(): ExploreState = allowed { BlockedContent.filterItems(it) }

fun Map<String, MoodPicks>.allowed(): Map<String, MoodPicks> = allowed { BlockedContent.filterItems(it) }

/** The moods Home itself can be asked for. Other categories live on pages of their own, and a name may stand only once. */
internal fun homeMoods(chips: List<Chip>): List<Chip> =
    chips
        .filter { it.params != null && !it.isPodcastChip && (it.browseId == null || it.browseId == HOME) }
        .distinctBy { it.title }

/**
 * T118: the editors' playlists when Home brought too few of them: those of the moods already read, except the ones on a
 * mood's own card and any that another way shows.
 */
internal fun pickedFromMoods(
    ways: List<Way>,
    picks: Map<String, MoodPicks>,
): Way? {
    val shown = ways.flatMap { it.items }.mapTo(mutableSetOf()) { it.id.removePrefix("VL") }
    val read = picks.filterValues { !it.failed }.withOwnLeads()
    val leads = read.values.mapNotNullTo(mutableSetOf()) { it.items.firstOrNull()?.plainId }
    val items =
        read.values
            .flatMap { it.items.drop(1) }
            .filter { it.plainId !in shown && it.plainId !in leads }
            .distinctBy { it.plainId }
    return if (items.size >= WAY_MIN_ITEMS) Way(WayKind.PICKED, items) else null
}

/** The mood the wheel stands on: [chosen], or where it was hidden the next one shown after it, else the one before. */
internal fun shownMood(
    all: List<Chip>,
    shown: List<Chip>,
    chosen: String?,
): String? {
    if (chosen == null || shown.any { it.title == chosen }) return chosen
    val at = all.indexOfFirst { it.title == chosen }
    if (at < 0) return chosen
    val titles = shown.mapTo(mutableSetOf()) { it.title }
    return (all.drop(at + 1) + all.take(at).reversed()).firstOrNull { it.title in titles }?.title
}

/** The moods to show: one whose page came back without a single playlist has no card to show and goes. */
internal fun moodsWithPlaylists(
    moods: List<Chip>,
    picks: Map<String, MoodPicks>,
): List<Chip> = moods.filterNot { mood -> picks[mood.title]?.let { !it.failed && it.items.isEmpty() } == true }

/** The three covers shown after [swaps] taps on Three more, going round. The lead is skipped the first time round when it already shows. */
internal fun <T> threeOf(
    items: List<T>,
    swaps: Int,
    skipLead: Boolean,
): List<T> {
    if (items.size <= 3) return items
    val start = swaps * 3 + if (skipLead) 1 else 0
    return List(3) { items[(start + it) % items.size] }
}

/** The page's data, kept for the life of the app and read again after half an hour or under another account. */
class Explore(
    private val source: ExploreSource,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    private val lock = Mutex()
    private val _state = MutableStateFlow(ExploreState())
    val state: StateFlow<ExploreState> = _state.asStateFlow()
    private val _moodPicks = MutableStateFlow<Map<String, MoodPicks>>(emptyMap())

    /** By the mood's own name. */
    val moodPicks: StateFlow<Map<String, MoodPicks>> = _moodPicks.asStateFlow()
    private var loadedAt: Long? = null

    @Volatile
    private var loadedFor: String? = null
    private val moodLock = Mutex()
    private val moodsLoading = mutableSetOf<String>()

    suspend fun refresh(force: Boolean = false) =
        lock.withLock {
            val owner = source.owner()
            if (owner != loadedFor) {
                loadedFor = owner
                loadedAt = null
                _state.value = ExploreState()
                _moodPicks.value = emptyMap()
            }
            val at = loadedAt
            if (!force && at != null && now() - at < FRESH_MS) return@withLock
            _state.update { it.copy(loading = true, failed = false) }
            try {
                load(owner)
            } finally {
                _state.update { it.copy(loading = false) }
            }
        }

    private suspend fun load(owner: String) =
        coroutineScope {
            val newReleases = async { attempt { source.browse(NEW_RELEASES) } }
            val charts = async { attempt { source.browse(CHARTS) } }
            val home = attempt { source.home() }
            // The later pages are asked for at once; showing the first answers early must not hold them up.
            val laterSections = async { home?.let { homeSections(it) } ?: (emptyList<HomeSection>() to false) }
            val before = _state.value
            var early = false
            if (home?.continuation != null && before.ways.isEmpty() && before.moods.isEmpty()) {
                val new = newReleases.await()
                val chart = charts.await()
                // A failed answer may come back on the next try and stand above the others, so the page waits for that one.
                if (new != null && chart != null && source.owner() == owner) {
                    val first = firstWays(exploreWays(home.sections, new, chart), homeMoods(home.chips))
                    if (first.ways.isNotEmpty()) {
                        early = true
                        _state.update { it.copy(ways = first.ways, moods = first.moods) }
                    }
                }
            }
            val (sections, whole) = laterSections.await()
            var ways = exploreWays(sections, newReleases.await().orEmpty(), charts.await().orEmpty())
            // Someone may have signed in or out meanwhile: what was read for the other account is dropped.
            if (source.owner() != owner) {
                if (early) _state.update { it.copy(ways = emptyList(), moods = emptyList()) }
                return@coroutineScope
            }
            val moods = homeMoods(home?.chips.orEmpty())
            if (ways.size < WAYS_SHOWN && ways.none { it.kind == WayKind.PICKED }) {
                // T118: Home without enough of its editors' playlists: the first moods' own are read now, and they fill in.
                for (mood in moods.take(PICKED_FROM_MOODS)) if (!loadMood(mood)) break
                if (source.owner() != owner) {
                    if (early) _state.update { it.copy(ways = emptyList(), moods = emptyList()) }
                    return@coroutineScope
                }
                pickedFromMoods(ways, _moodPicks.value.allowed())?.let { ways = ways + it }
            }
            // A later page of Home that did not come is asked for again the next time the page is opened.
            val complete = home != null && whole && newReleases.await() != null && charts.await() != null
            _state.update { old ->
                // A try that brought nothing keeps what the page already shows, and one that missed a page never replaces it.
                old.copy(
                    ways = if (ways.isEmpty() || (!complete && before.ways.isNotEmpty())) before.ways.ifEmpty { old.ways } else ways,
                    moods = moods.ifEmpty { old.moods },
                    failed = ways.isEmpty() && moods.isEmpty() && old.ways.isEmpty() && old.moods.isEmpty(),
                )
            }
            loadedAt = if (complete) now() else null
        }

    /** Home's sections from its first pages, and whether every page that was asked for came. */
    private suspend fun homeSections(first: HomePageData): Pair<List<HomeSection>, Boolean> {
        val sections = first.sections.toMutableList()
        var token = first.continuation
        var pages = 1
        while (token != null && pages < HOME_PAGES) {
            val (more, next) = attempt { source.moreHome(first, checkNotNull(token)) } ?: return sections to false
            sections += more
            token = next
            pages++
        }
        return sections to true
    }

    /**
     * Reads [mood]'s playlists unless they are there and fresh. A failed one is tried again the next time it is asked for.
     * False only when this call asked and got no answer.
     */
    suspend fun loadMood(mood: Chip): Boolean {
        val owner = source.owner()
        // The page may still show another account's moods for a moment; they are not read for this one.
        if (owner != loadedFor) return true
        _moodPicks.value[mood.title]?.let { if (!it.failed && now() - it.at < FRESH_MS) return true }
        if (!moodLock.withLock { moodsLoading.add(mood.title) }) return true
        try {
            val page = attempt { source.home(mood.params) }
            if (source.owner() != owner || loadedFor != owner) return true
            val items =
                page
                    ?.sections
                    .orEmpty()
                    .flatMap { it.items }
                    .filterIsInstance<PlaylistItem>()
                    .distinctBy { it.id }
            _moodPicks.update { old ->
                // A try that failed keeps the covers that are already there.
                if (page == null && old[mood.title]?.items?.isNotEmpty() == true) {
                    old
                } else {
                    // One that had nothing yet goes last, so it takes no card from a mood read before it (see [withOwnLeads]).
                    val others = if (old[mood.title]?.items.isNullOrEmpty()) old - mood.title else old
                    others + (mood.title to MoodPicks(items, failed = page == null, at = now()))
                }
            }
            return page != null
        } finally {
            withContext(NonCancellable) { moodLock.withLock { moodsLoading.remove(mood.title) } }
        }
    }

    /**
     * Reads every mood ahead, the ones nearest to [chosen] first and one at a time, so a turn of the wheel finds its card
     * ready. Stops at the first that fails; that one is asked for again when it is chosen.
     */
    suspend fun loadMoodsAhead(chosen: String?) {
        val moods = _state.value.moods
        val from = moods.indexOfFirst { it.title == chosen }.coerceAtLeast(0)
        for ((_, mood) in moods.withIndex().sortedBy { abs(it.index - from) }) {
            if (!loadMood(mood)) return
        }
    }

    /** [block]'s answer, or null when it failed. Only this coroutine's own end is passed on: see [YouTubeExploreSource]. */
    private suspend fun <T> attempt(block: suspend () -> T): T? {
        if (!source.online()) return null
        repeat(2) {
            try {
                return block()
            } catch (_: CancellationException) {
                // A new install gets its YouTube visitor while the first page loads, which the reader reports as a
                // cancellation. Only a real one may end this; otherwise it is asked once more.
                currentCoroutineContext().ensureActive()
            } catch (_: Exception) {
                return null
            }
        }
        return null
    }
}

class YouTubeExploreSource : ExploreSource {
    private val youtube get() = GlobalYouTubeRepository.instance

    override suspend fun home(params: String?): HomePageData = youtube.getHomePageData(params)

    override suspend fun moreHome(
        first: HomePageData,
        token: String,
    ): Pair<List<HomeSection>, String?> = youtube.getHomeSectionsContinuation(token, visitorData = first.visitorData)

    override suspend fun browse(browseId: String): List<HomeSection> = youtube.getBrowsePageData(browseId, loadAllPages = false).sections

    /** The settings that change what YouTube is asked for, or what is dropped while reading its answer, count too. */
    override fun owner(): String =
        with(Settings.shared) {
            listOf(AuthManager().dataSyncId, contentLanguage(this), contentCountry, hideExplicit, explicitOnly, hideVideoSongs)
                .joinToString("|")
        }

    override fun online(): Boolean = PlaybackNetworkStateStore.current.connected
}

/** The page's data and where the listener was on it, kept while the app lives, so coming back from an album changes nothing. */
object ExploreHolder {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val explore = Explore(YouTubeExploreSource())

    /** The way that is open in place. */
    var open by mutableStateOf<WayKind?>(null)

    /** How often Three more was tapped, per way. */
    val swaps = mutableStateMapOf<WayKind, Int>()

    /** The chosen mood's name. */
    var mood by mutableStateOf<String?>(null)

    /** The full list on screen, or null for the page itself. */
    var list by mutableStateOf<ExploreList?>(null)
    var scrollValue = 0

    /** T138: the same of the moods' own column on a phone held sideways. */
    var moodsScrollValue = 0
    private var forced: Job? = null
    private var ahead: Job? = null

    /** Covers already asked for ahead of the page. Only [readAhead]'s one running job touches it. */
    private val aheadCovers = mutableSetOf<String>()

    /** Home's More to explore was tapped: Search must show this page, whatever it was left on. */
    var wanted by mutableStateOf(false)

    fun show(next: ExploreList) {
        list = next
    }

    fun closeList() {
        list = null
    }

    fun askFor() {
        list = null
        wanted = true
    }

    fun refresh(force: Boolean = false) {
        // A second tap on Try again waits for the first.
        if (force && forced?.isActive == true) return
        val job = scope.launch { explore.refresh(force) }
        if (force) forced = job
    }

    /**
     * T113: reads the page before it is opened, with the first mood's playlists and the covers that show at once. The covers
     * only go to disk here. Asks nothing while what is there is fresh.
     */
    fun readAhead(context: PlatformContext) {
        if (ahead?.isActive == true) return
        ahead =
            scope.launch {
                explore.refresh()
                val state = explore.state.value.allowed()
                val first = state.moods.firstOrNull { it.title == mood } ?: state.moods.firstOrNull()
                first?.let { explore.loadMood(it) }
                val moodCover =
                    explore.moodPicks.value
                        .allowed()[first?.title]
                        ?.items
                        ?.firstOrNull()
                val covers =
                    state.ways
                        .firstOrNull()
                        ?.items
                        .orEmpty()
                        .take(WAY_MIN_ITEMS) + state.ways.drop(1).map { it.items.first() }
                val urls = (covers + listOfNotNull(moodCover)).mapNotNull { it.displayThumbnailUrl }.distinct()
                val fresh = urls.filter { aheadCovers.add(it) }
                for (url in fresh) {
                    SingletonImageLoader.get(context).enqueue(
                        ImageRequest
                            .Builder(context)
                            .data(url)
                            .size(AHEAD_COVER_PX)
                            .memoryCachePolicy(CachePolicy.DISABLED)
                            .build(),
                    )
                }
            }
    }

    fun loadMood(mood: Chip) {
        scope.launch { explore.loadMood(mood) }
    }

    /** Asks again for the chosen mood if its last try failed. */
    fun retryMood() {
        val failed = explore.moodPicks.value[mood]?.failed == true
        if (failed) {
            explore.state.value.moods
                .firstOrNull { it.title == mood }
                ?.let(::loadMood)
        }
    }
}

/** A full list: one way, or one mood. */
sealed interface ExploreList {
    data class OfWay(
        val kind: WayKind,
    ) : ExploreList

    data class OfMood(
        val mood: String,
    ) : ExploreList
}
