/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T163: About an artist in Mural and Slate: the photo leads with the name and the genres, a swipe shows the next one, and
 * the numbers, the biography and the similar artists follow. The full screen photos stay Metrolist's.
 */

package com.metrolist.shared.ui.metroloop.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.artist_about_title
import com.metrolist.shared.generated.resources.artist_lastfm_listeners
import com.metrolist.shared.generated.resources.artist_lastfm_read_more
import com.metrolist.shared.generated.resources.artist_lastfm_scrobbles
import com.metrolist.shared.generated.resources.artist_monthly_audience
import com.metrolist.shared.generated.resources.artist_similar_artists
import com.metrolist.shared.generated.resources.could_not_load_info
import com.metrolist.shared.generated.resources.lastfm_link_text
import com.metrolist.shared.generated.resources.lastfm_profile_hint
import com.metrolist.shared.generated.resources.metroloop_biography
import com.metrolist.shared.generated.resources.metroloop_genres_and_photo
import com.metrolist.shared.generated.resources.metroloop_photo_count
import com.metrolist.shared.generated.resources.no_bio_hint
import com.metrolist.shared.generated.resources.no_bio_title
import com.metrolist.shared.generated.resources.show_less
import com.metrolist.shared.generated.resources.show_more
import com.metrolist.shared.generated.resources.subscribers
import com.metrolist.shared.generated.resources.total_views
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.home.b.homeBPanel
import com.metrolist.shared.ui.utils.toLinkSegments
import com.metrolist.shared.utils.parseAudienceCount
import com.metrolist.shared.viewmodels.LastFmArtistData
import org.jetbrains.compose.resources.stringResource

private val LeadHeight = 400.dp
private val SlatePicture = 280.dp
private const val COLLAPSED_LINES = 6

/** [photo] draws the photo with this number in the given place; a tap on it opens it full screen. */
@Composable
internal fun AboutArtistPage(
    look: HomeLook,
    name: String,
    info: ArtistItem?,
    data: LastFmArtistData?,
    loading: Boolean,
    failed: Boolean,
    photos: List<String>,
    pager: PagerState,
    bottom: Dp,
    interactive: Boolean,
    onBack: () -> Unit,
    onOpenLastFm: (String) -> Unit,
    photo: @Composable (Int, Modifier) -> Unit,
) {
    val kit = rememberPageKit(look, photos.firstOrNull())
    PageBackground(kit) {
        PageList(kit, rememberLazyListState(), bottom) {
            item(key = "top", contentType = "top") { PageTopRow(kit, onBack) }
            item(key = "lead", contentType = "lead") {
                AboutLead(kit, name, aboutLine(data?.tags.orEmpty(), pager, photos.size)) { place ->
                    HorizontalPager(
                        state = pager,
                        modifier = place,
                        userScrollEnabled = interactive && photos.size > 1,
                        key = { photos.getOrElse(it) { "" } },
                    ) { index -> photo(index, Modifier.fillMaxSize()) }
                }
            }
            if (loading) {
                item(key = "loading", contentType = "loading") { PageLoading() }
            } else {
                aboutDetails(kit, name, info, data, failed, onOpenLastFm)
            }
        }
    }
}

/** The genres as one plain line, then which photo this is. */
@Composable
private fun aboutLine(
    tags: List<String>,
    pager: PagerState,
    count: Int,
): String? {
    val genres = tags.filter(String::isNotBlank).joinToString().replaceFirstChar(Char::uppercaseChar)
    val photo = if (count > 1) stringResource(Res.string.metroloop_photo_count, pager.currentPage.coerceIn(0, count - 1) + 1, count) else ""
    return when {
        genres.isEmpty() -> photo.ifEmpty { null }
        photo.isEmpty() -> genres
        else -> stringResource(Res.string.metroloop_genres_and_photo, genres, photo)
    }
}

@Composable
private fun AboutLead(
    kit: PageKit,
    name: String,
    line: String?,
    picture: @Composable (Modifier) -> Unit,
) {
    val frame = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp).fillMaxWidth().heightIn(min = LeadHeight)
    if (kit.slate) {
        Column(frame.homeBPanel(kit.look), verticalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp)) {
                AboutName(name, kit.title(kit.big(46f), kit.sheet.ink, -0.05f), kit.big(32f), kit.big(20f))
                line?.let { Text(it, style = kit.text(14.5f, kit.sheet.ink), modifier = Modifier.padding(top = 4.dp)) }
            }
            picture(Modifier.align(Alignment.End).size(SlatePicture))
        }
    } else {
        Box(frame.clip(RoundedCornerShape(32.dp)).background(kit.look.panelDark)) {
            picture(Modifier.matchParentSize())
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .aboutFade()
                    .padding(start = 20.dp, end = 20.dp, top = 120.dp, bottom = 20.dp),
            ) {
                AboutName(name, kit.title(kit.big(42f), Color.White, -0.04f), kit.big(34f), kit.big(20f))
                line?.let { Text(it, style = kit.text(14.5f, Color.White), modifier = Modifier.padding(top = 2.dp)) }
            }
        }
    }
}

/** Dark enough behind the words on the palest photo, gone well above them. */
private fun Modifier.aboutFade(): Modifier =
    drawBehind {
        val words = (112.dp.toPx() / size.height).coerceIn(0f, 1f)
        drawRect(Brush.verticalGradient(0f to Color.Transparent, words to Color(0xB3000000), 1f to Color(0xE0000000)))
    }

/** One line at the full size; a longer name takes two lines at [two] and shrinks only when that is not enough. */
@Composable
private fun AboutName(
    name: String,
    one: TextStyle,
    two: TextUnit,
    smallest: TextUnit,
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth().semantics { heading() }) {
        val width = constraints.maxWidth
        val fits = remember(name, one, width) { measurer.measure(name, one, softWrap = false, maxLines = 1).size.width <= width }
        if (fits) Text(name, style = one, maxLines = 1) else FittedText(name, one.copy(fontSize = two), smallest, maxLines = 2)
    }
}

private fun LazyListScope.aboutDetails(
    kit: PageKit,
    name: String,
    info: ArtistItem?,
    data: LastFmArtistData?,
    failed: Boolean,
    onOpenLastFm: (String) -> Unit,
) {
    val audience = parseAudienceCount(info?.monthlyListeners)?.takeIf { it.isCountOnly }?.text
    val subscribers = parseAudienceCount(info?.subscribers)?.takeIf { it.isCountOnly }?.text
    val numbers =
        listOf(
            Res.string.artist_lastfm_listeners to data?.listeners,
            Res.string.artist_lastfm_scrobbles to data?.scrobbles,
            Res.string.artist_monthly_audience to audience,
            Res.string.subscribers to subscribers,
        ).filter { !it.second.isNullOrBlank() }
    if (numbers.isNotEmpty()) {
        item(key = "stats", contentType = "stats") {
            PageSheetBox(kit, Modifier.padding(top = if (kit.slate) 20.dp else 18.dp)) {
                numbers.chunked(2).forEachIndexed { index, pair ->
                    Row(
                        Modifier.fillMaxWidth().padding(top = if (index == 0) 0.dp else 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        pair.forEach { (label, count) -> AboutNumber(kit, count.orEmpty(), stringResource(label), Modifier.weight(1f)) }
                        if (pair.size == 1) Box(Modifier.weight(1f))
                    }
                }
            }
        }
    }
    val summary = data?.summary?.takeIf(String::isNotBlank)
    val description = info?.description?.takeIf(String::isNotBlank)
    if (summary != null) {
        item(key = "bio_heading", contentType = "heading") { PageHeading(kit, stringResource(Res.string.metroloop_biography)) }
        item(key = "bio", contentType = "bio") {
            AboutText(kit, summary) {
                PageTextAction(
                    kit,
                    stringResource(Res.string.artist_lastfm_read_more),
                    MetrolistIcons.AutoMirrored.Filled.OpenInNew,
                    { onOpenLastFm(name) },
                )
            }
        }
    }
    if (description != null) {
        item(key = "description_heading", contentType = "heading") { PageHeading(kit, stringResource(Res.string.artist_about_title)) }
        item(key = "description", contentType = "bio") { AboutText(kit, description) }
    }
    if (summary == null && description == null) {
        item(key = "no_bio", contentType = "message") {
            PageMessage(
                kit = kit,
                title = stringResource(if (failed) Res.string.could_not_load_info else Res.string.no_bio_title),
                line = stringResource(if (failed) Res.string.lastfm_profile_hint else Res.string.no_bio_hint),
                button = stringResource(Res.string.lastfm_link_text),
                top = 28.dp,
                onClick = { onOpenLastFm(name) },
            )
        }
    }
    val similar = data?.similarArtists.orEmpty()
    if (similar.isNotEmpty()) {
        item(key = "similar_heading", contentType = "heading") { PageHeading(kit, stringResource(Res.string.artist_similar_artists)) }
        similar.forEachIndexed { index, artist ->
            item(key = "similar_$index", contentType = OnSheet("similar", "similar")) {
                SimilarArtist(kit, artist, first = index == 0) { onOpenLastFm(artist) }
            }
        }
    }
    info?.viewCount?.takeIf(String::isNotBlank)?.let { views ->
        item(key = "views_heading", contentType = "heading") { PageHeading(kit, stringResource(Res.string.total_views)) }
        item(key = "views", contentType = "fact") { PageFact(kit, views) }
    }
}

@Composable
private fun AboutNumber(
    kit: PageKit,
    count: String,
    label: String,
    modifier: Modifier,
) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        FittedText(
            count,
            kit.title(kit.big(if (kit.slate) 34f else 32f), kit.sheet.ink, -0.04f, line = 1.1f),
            smallest = kit.big(18f),
            maxLines = 1,
        )
        Text(label, style = kit.text(13.5f, kit.listSoft), modifier = Modifier.padding(top = 2.dp))
    }
}

/** Long text that starts with six lines. [more] stands below it. */
@Composable
private fun AboutText(
    kit: PageKit,
    text: String,
    more: @Composable () -> Unit = {},
) {
    var open by rememberSaveable(text) { mutableStateOf(false) }
    var cut by remember(text) { mutableStateOf(false) }
    // Links hidden behind the cut would still take taps, so they work once all of it is shown.
    val words = remember(text, open) { linked(text, links = open) }
    PageSheetBox(kit) {
        Text(
            words,
            style = kit.text(16f, kit.sheet.ink, line = 1.5f),
            maxLines = if (open) Int.MAX_VALUE else COLLAPSED_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!open) cut = it.hasVisualOverflow },
        )
        if (cut || open) {
            PageTextAction(
                kit,
                stringResource(if (open) Res.string.show_less else Res.string.show_more),
                if (open) MetrolistIcons.Outlined.KeyboardArrowUp else MetrolistIcons.Outlined.KeyboardArrowDown,
                { open = !open },
            )
        }
        more()
    }
}

private fun linked(
    text: String,
    links: Boolean,
): AnnotatedString =
    buildAnnotatedString {
        text.toLinkSegments().forEach { part ->
            val url = part.url
            if (url != null && links) {
                val style = TextLinkStyles(SpanStyle(fontWeight = FontWeight.Medium, textDecoration = TextDecoration.Underline))
                withLink(LinkAnnotation.Url(url, style)) { append(part.text) }
            } else {
                append(part.text)
            }
        }
    }

@Composable
private fun SimilarArtist(
    kit: PageKit,
    name: String,
    first: Boolean,
    onClick: () -> Unit,
) {
    val ink = kit.sheet.ink
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = if (kit.slate) 12.dp else 0.dp)
            .drawBehind { if (kit.slate && !first) drawRect(ink.copy(alpha = 0.13f), Offset.Zero, Size(size.width, 1.dp.toPx())) }
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = if (kit.slate) 16.dp else 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(name, style = kit.text(16f, ink, FontWeight.Medium), modifier = Modifier.weight(1f))
        Icon(MetrolistIcons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
    }
}
