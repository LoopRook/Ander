/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T136: one page of the recap as a picture for a story: 1080 x 1920, in the look that is on, with the page's own content.
 */

package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.logo_mark_monochrome
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.homeBBackground
import com.metrolist.shared.ui.metroloop.home.b.rememberCoverColour
import com.metrolist.shared.ui.metroloop.home.b.rememberHomeBRoom
import com.metrolist.shared.ui.metroloop.home.homeFontFamily
import com.metrolist.shared.ui.metroloop.home.homeTitleFamily
import com.metrolist.shared.ui.statistics.rememberStatisticsFormatter
import com.metrolist.shared.ui.utils.configurePreparedArtwork
import com.metrolist.shared.ui.utils.toImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

internal const val SHARE_WIDTH = 1080
internal const val SHARE_HEIGHT = 1920

/** The picture is this many design units tall: the page without its header, a little air above it, and the foot. */
private const val DESIGN_HEIGHT = 800f
internal const val SHARE_DESIGN_WIDTH = DESIGN_HEIGHT * SHARE_WIDTH / SHARE_HEIGHT

/** The page stands in the middle and this much higher than on the phone, because the header is not in the picture. */
internal const val SHARE_PAGE_LEFT = (SHARE_DESIGN_WIDTH - RECAP_DESIGN_WIDTH) / 2f
private const val PAGE_UP = 58f
private const val PAGE_TALL = 870f
private const val FOOT_TOP = 762f
private const val FOOT_SIDE = SHARE_PAGE_LEFT + 20f

private const val COVER_PX = 900
private const val COVER_WAIT_MS = 8_000L
private const val COLOR_WAIT_MS = 1_000L

/** The covers of a page that is being made into a picture, read beforehand; null on the phone's own pages. */
internal val LocalRecapPictures = staticCompositionLocalOf<Map<String, ImageBitmap>?> { null }

/** Every picture [chapter] shows. */
internal fun RecapStory.pictures(chapter: RecapChapter): List<String> =
    when (chapter) {
        RecapChapter.COVER -> listOf(cover(chapter)) + openingCovers()
        RecapChapter.TRACKS -> songs.take(LIST_ROWS + 1).map { it.thumbnailUrl }
        RecapChapter.MONTHS -> months.map { it.song.thumbnailUrl }
        RecapChapter.FINDS -> finds.take(FIND_ROWS + 1).map { artistCover(it.artist) }
        RecapChapter.PODCASTS -> podcasts?.run { shows.take(SHOW_ROWS + 1).map { it.thumbnailUrl } + episode.thumbnailUrl }.orEmpty()
        RecapChapter.ALBUMS -> albums.take(LIST_ROWS + 1).map { it.thumbnailUrl }
        RecapChapter.ARTISTS -> artists.take(LIST_ROWS + 1).map { artistCover(it) }
        RecapChapter.SUMMARY -> listOf(cover(chapter), songs.firstOrNull()?.thumbnailUrl, albums.firstOrNull()?.thumbnailUrl)
        RecapChapter.MIX -> artists.take(CROWD_AT_MOST).map { artistCover(it) }
        else -> listOf(cover(chapter))
    }.filterNotNull().distinct()

private const val CROWD_AT_MOST = 10

/**
 * The covers whose colors [chapter] is drawn with. Slate takes none. On Mural the background has the color of the page's cover, unless
 * the user chose one, and so have the charts; every row of a list has the color of its own cover.
 */
internal fun RecapStory.tintCovers(
    chapter: RecapChapter,
    look: HomeLook,
): List<String> =
    when {
        look.style == HomeStyle.HOME_B -> emptyList()
        chapter == RecapChapter.COVER || chapter == RecapChapter.MIX -> listOfNotNull(cover(chapter).takeUnless { look.isCustom })
        else -> (listOfNotNull(cover(chapter)) + pictures(chapter)).distinct()
    }

/** A cover that cannot be read is left out: the page then draws what it draws for a song without one. */
private suspend fun loadPictures(
    context: PlatformContext,
    urls: List<String>,
): Map<String, ImageBitmap> =
    coroutineScope {
        urls
            .map { url ->
                async {
                    try {
                        withTimeoutOrNull(COVER_WAIT_MS) {
                            val request =
                                ImageRequest
                                    .Builder(context)
                                    .data(url)
                                    .size(COVER_PX)
                                    .configurePreparedArtwork()
                                    .build()
                            SingletonImageLoader
                                .get(context)
                                .execute(request)
                                .image
                                ?.toImageBitmap()
                        }?.let { url to it }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        null
                    }
                }
            }.awaitAll()
            .filterNotNull()
            .toMap()
    }

/**
 * Makes the picture of [chapter] and hands it to [onImage] once, or null when it could not be drawn. It takes no room and shows
 * nothing; it has to be composed somewhere to be drawn.
 */
@Composable
internal fun RecapShareCapture(
    chapter: RecapChapter,
    story: RecapStory,
    look: HomeLook,
    onImage: suspend (ImageBitmap?) -> Unit,
) {
    val context = LocalPlatformContext.current
    // The story as it was when Share was tapped; it can change while the covers are read.
    val shared = remember(chapter) { story }
    var pictures by remember(chapter) { mutableStateOf<Map<String, ImageBitmap>?>(null) }
    LaunchedEffect(chapter) { pictures = loadPictures(context, shared.pictures(chapter)) }
    val ready = pictures ?: return
    // T148: a page is tinted with its covers' colors, which take a moment to read.
    val tints =
        remember(ready, look) {
            // One that could not be read has no color either.
            val unread = shared.pictures(chapter) - ready.keys
            shared.tintCovers(chapter, look) - unread.toSet()
        }
    val colored = tints.map { url -> key(url) { rememberCoverColour(url, Color.Unspecified) } }.all { it.isSpecified }
    var waited by remember(chapter) { mutableStateOf(false) }
    LaunchedEffect(chapter) {
        delay(COLOR_WAIT_MS)
        waited = true
    }
    if (!colored && !waited) return
    val layer = rememberGraphicsLayer()
    CompositionLocalProvider(
        LocalDensity provides Density(SHARE_WIDTH / SHARE_DESIGN_WIDTH, 1f),
        LocalRecapPictures provides ready,
    ) {
        Box(
            Modifier
                .clearAndSetSemantics {}
                .layout { measurable, _ ->
                    val card = measurable.measure(Constraints.fixed(SHARE_WIDTH, SHARE_HEIGHT))
                    layout(0, 0) { card.place(0, 0) }
                }.drawWithContent { layer.record(size = IntSize(SHARE_WIDTH, SHARE_HEIGHT)) { this@drawWithContent.drawContent() } },
        ) { RecapShareCard(chapter, shared, look) }
    }
    LaunchedEffect(chapter, ready) {
        // Drawn at the end of the first frame; the third one starts after that.
        repeat(3) { withFrameNanos {} }
        val image =
            try {
                layer.toImageBitmap()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
        onImage(image)
    }
}

/** The page on its background, without anything to tap, and the app's name and the year at the foot. */
@Composable
private fun RecapShareCard(
    chapter: RecapChapter,
    story: RecapStory,
    look: HomeLook,
) {
    val slate = look.style == HomeStyle.HOME_B
    val family = homeFontFamily()
    val titleFamily = homeTitleFamily(look.style)
    val density = LocalDensity.current
    val sizes = remember(family, titleFamily, density, look.style) { RecapSizes(1f, density, family, titleFamily, look.style) }
    val page =
        RecapPageContext(
            story = story,
            look = look,
            sizes = sizes,
            formatter = rememberStatisticsFormatter(),
            music = null,
            animationsOn = false,
            entering = { 1f },
            leadPlaying = false,
            playLead = null,
            save = null,
            saveState = RecapSave.READY,
            share = {},
            asPicture = true,
        )
    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(look.background)
            .then(
                if (slate) {
                    Modifier.homeBBackground(rememberHomeBRoom(look, false), density.density)
                } else {
                    Modifier.muralTint(look, listOf(muralTop(story.cover(chapter), look)), { 0f }, density.density)
                },
            ),
    ) {
        Box(
            Modifier
                .offset(SHARE_PAGE_LEFT.dp, (-PAGE_UP).dp)
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .size(RECAP_DESIGN_WIDTH.dp, PAGE_TALL.dp),
        ) {
            if (slate) SlateRecapPage(chapter, page) else MuralRecapPage(chapter, page)
        }
        Row(
            Modifier
                .offset(y = FOOT_TOP.dp)
                .padding(horizontal = FOOT_SIDE.dp)
                .width((SHARE_DESIGN_WIDTH - 2 * FOOT_SIDE).dp)
                .height(24.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(Res.drawable.logo_mark_monochrome), null, Modifier.size(24.dp), tint = look.ink)
            FactText(stringResource(Res.string.app_name), sizes, 16f, look.ink, Modifier.weight(1f), FontWeight.ExtraBold)
            FactText(story.year.toString(), sizes, 16f, look.ink, weight = FontWeight.ExtraBold)
        }
    }
}
