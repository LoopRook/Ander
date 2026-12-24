/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: the December card on Mural and Slate Home, under Your Mix. A tap opens "Your year so far"; a swipe puts the card
 * away for the year.
 */

package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.metrolist.shared.db.HistoryKind
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.historySongStatistics
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.metroloop_recap_hide
import com.metrolist.shared.generated.resources.metroloop_recap_see
import com.metrolist.shared.generated.resources.metroloop_recap_title_two_lines
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.metroloop.home.b.rememberCoverColour
import com.metrolist.shared.ui.metroloop.home.mixSrgb
import com.metrolist.shared.ui.statistics.rememberStatisticsFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** What the card shows. */
data class RecapCardFacts(
    val amount: RecapAmount,
    val covers: List<String>,
)

/** The card's facts and what it does. */
@Stable
class RecapCard(
    val facts: RecapCardFacts,
    val open: () -> Unit,
    /** Swiped away. */
    val hide: () -> Unit,
)

/** Today's date, which moves on at midnight while the app is open, as in Statistics. */
@Composable
fun rememberToday(): LocalDate {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val today by produceState(Clock.System.todayIn(TimeZone.currentSystemDefault()), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                val zone = TimeZone.currentSystemDefault()
                value = Clock.System.todayIn(zone)
                delay(value.plus(1, DateTimeUnit.DAY).atStartOfDayIn(zone) - Clock.System.now())
            }
        }
    }
    return today
}

/** The card's facts are read again after this long; until then every visit to Home shows the ones there are. */
private val FACTS_LAST = 1.hours

/** The card's facts, kept while the app runs so Home shows them at once when it is opened again. */
object RecapCardHolder {
    private var source: MusicDatabase? = null
    private var day: LocalDate? = null
    private var readAt = Instant.DISTANT_PAST

    var facts by mutableStateOf<RecapCardFacts?>(null)
        private set

    /**
     * Reads the year up to [today], at most once in [FACTS_LAST]; the facts stay empty when nothing was played. Only the songs are
     * read, not all of the recap's statistics; podcasts stay out, as in the recap. Last.fm's plays are left out, because Home does
     * not go online for this card.
     */
    suspend fun load(
        database: MusicDatabase,
        today: LocalDate,
        now: Instant = Clock.System.now(),
    ) {
        val known = source === database && day == today
        if (known && now - readAt < FACTS_LAST) return
        if (!known) facts = null
        val (since, until) = recapBounds(today, now)
        val read =
            withContext(Dispatchers.Default) {
                val songs = database.historySongStatistics(since, until, catalogArtistIds = true, kind = HistoryKind.MUSIC)
                if (songs.isEmpty()) {
                    null
                } else {
                    RecapCardFacts(
                        recapAmount(songs.sumOf { it.playTimeMs }, songs.sumOf { it.playCount }),
                        songs
                            .sortedByDescending { it.playTimeMs }
                            .mapNotNull { it.thumbnailUrl }
                            .distinct()
                            .take(2),
                    )
                }
            }
        source = database
        day = today
        readAt = now
        facts = read
    }
}

/**
 * The card to draw now. One whose facts arrive late waits until the page is at its top, so nothing moves under a finger; it
 * comes in there, below what is on screen.
 */
@Composable
internal fun rememberAdmittedRecap(
    card: RecapCard?,
    scroll: ScrollState,
): RecapCard? {
    var admitted by remember { mutableStateOf(card != null) }
    LaunchedEffect(card != null, scroll) {
        if (card != null && !admitted) {
            snapshotFlow { scroll.value }.first { it == 0 }
            admitted = true
        } else if (card == null) {
            admitted = false
        }
    }
    return card.takeIf { admitted }
}

@Composable
private fun SwipeAway(
    card: RecapCard,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val state = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.4f }) }
    val hide = stringResource(Res.string.metroloop_recap_hide)
    SwipeToDismissBox(
        state = state,
        backgroundContent = {},
        onDismiss = { card.hide() },
        modifier =
            modifier.semantics {
                customActions =
                    listOf(
                        CustomAccessibilityAction(hide) {
                            card.hide()
                            true
                        },
                    )
            },
    ) { content() }
}

/** Mural: a deep card in the color of the year's first cover. */
@Composable
internal fun RecapCardMural(
    card: RecapCard,
    sizes: RecapSizes,
    modifier: Modifier = Modifier,
) {
    val formatter = rememberStatisticsFormatter()
    val covers = card.facts.covers
    val fill = recapDeep(rememberCoverColour(covers.firstOrNull(), Color(0xFF2A2B30)))
    val shape = RoundedCornerShape(32.dp)
    SwipeAway(card, modifier.fillMaxWidth().height(sizes.dp(RECAP_CARD_A_HEIGHT))) {
        Box(
            Modifier
                .padding(horizontal = sizes.dp(12f))
                .fillMaxWidth()
                .height(sizes.dp(RECAP_CARD_A_HEIGHT))
                .recapButton(null, true, shape, card.open)
                .background(fill),
        ) {
            Column(Modifier.padding(start = sizes.dp(22f), top = sizes.dp(20f))) {
                FittedText(
                    stringResource(Res.string.metroloop_recap_title_two_lines),
                    sizes,
                    38f,
                    24f,
                    176f,
                    2,
                    Color.White,
                    lineHeight = 0.92f,
                )
                FactText(
                    amountOfMusic(card.facts.amount, formatter),
                    sizes,
                    14.5f,
                    Color.White.copy(alpha = 0.9f),
                    Modifier.padding(top = sizes.dp(9f)).width(sizes.dp(150f)),
                )
            }
            covers.getOrNull(0)?.let {
                RecapCover(
                    it,
                    "",
                    sizes,
                    RoundedCornerShape(20.dp),
                    fill,
                    Color.White,
                    1f,
                    Modifier.align(Alignment.TopEnd).padding(top = sizes.dp(24f), end = sizes.dp(20f)).sized(sizes, 132f),
                    lift = 12.dp,
                )
            }
            covers.getOrNull(1)?.let {
                RecapCover(
                    it,
                    "",
                    sizes,
                    RoundedCornerShape(18.dp),
                    fill,
                    Color.White,
                    1f,
                    Modifier.align(Alignment.TopEnd).padding(top = sizes.dp(104f), end = sizes.dp(104f)).sized(sizes, 78f),
                    lift = 12.dp,
                )
            }
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = sizes.dp(22f), bottom = sizes.dp(20f))
                    .height(sizes.dp(48f))
                    .widthIn(min = sizes.dp(85f))
                    .background(Color.White, RoundedCornerShape(50))
                    .padding(horizontal = sizes.dp(20f)),
                contentAlignment = Alignment.Center,
            ) {
                FactText(stringResource(Res.string.metroloop_recap_see), sizes, 15f, Color(0xFF141416), weight = FontWeight.Bold)
            }
        }
    }
}

/** Slate: a panel with the title and the first cover, and the dark panel with the number over its edge. */
@Composable
internal fun RecapCardSlate(
    card: RecapCard,
    look: HomeLook,
    sizes: RecapSizes,
    modifier: Modifier = Modifier,
) {
    val formatter = rememberStatisticsFormatter()
    val amount = card.facts.amount
    val ink = Color(0xFF141517)
    SwipeAway(card, modifier.fillMaxWidth().height(sizes.dp(RECAP_CARD_B_HEIGHT))) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(sizes.dp(RECAP_CARD_B_HEIGHT))
                .clickable(null, null, role = Role.Button, onClick = card.open),
        ) {
            Box(Modifier.at(sizes, 12f, 0f).sized(sizes, 300f, 206f).homeBPanel(look)) {
                RecapCover(
                    card.facts.covers.firstOrNull(),
                    "",
                    sizes,
                    RoundedCornerShape(2.dp),
                    mixSrgb(ink, look.panel, 0.16f),
                    ink,
                    1f,
                    Modifier.align(Alignment.BottomEnd).sized(sizes, 150f, 104f),
                )
                FittedText(
                    stringResource(Res.string.metroloop_recap_title_two_lines),
                    sizes,
                    38f,
                    24f,
                    220f,
                    2,
                    ink,
                    Modifier.at(sizes, 18f, 18f),
                    FontWeight.Bold,
                    -0.055f,
                    0.95f,
                )
                FactText(
                    stringResource(Res.string.metroloop_recap_see),
                    sizes,
                    15f,
                    ink,
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = sizes.dp(18f), bottom = sizes.dp(16f))
                        .drawBehind { drawLine(ink, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) },
                    FontWeight.Medium,
                )
            }
            Box(Modifier.at(sizes, 262f, 28f).sized(sizes, 118f, 122f).homeBPanel(look, dark = true)) {
                Column(Modifier.padding(start = sizes.dp(14f), top = sizes.dp(12f), end = sizes.dp(8f))) {
                    FittedText(
                        formatter.number(amount.value),
                        sizes,
                        42f,
                        20f,
                        96f,
                        1,
                        Color(0xFFF5F5F3),
                        weight = FontWeight.Bold,
                        spacing = -0.05f,
                        lineHeight = 1.05f,
                    )
                    FactText(amountLabel(amount), sizes, 13f, Color(0xFFC6C7CA), Modifier.padding(top = sizes.dp(4f)), lines = 3)
                }
            }
        }
    }
}
