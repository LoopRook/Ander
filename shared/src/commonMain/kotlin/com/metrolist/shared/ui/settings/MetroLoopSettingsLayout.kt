/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T106: Settings sorted by what you are changing. Metrolist registers its pages as always; this moves the rows afterwards,
 * by their ids. A row Metrolist adds later is never lost: it goes where the other rows of its group go.
 */

package com.metrolist.shared.ui.settings

import androidx.compose.ui.graphics.vector.ImageVector
import com.metrolist.shared.scrobble.ScrobbleProvider

/** A heading with rows. [rows] are the ids in order; [groups] are the Metrolist groups whose other rows land here too. */
internal data class SettingsSection(
    val id: String,
    val title: String,
    val rows: List<String> = emptyList(),
    val groups: Set<String> = emptySet(),
    val links: List<SettingsPageId> = emptyList(),
    val description: String? = null,
)

internal data class SettingsLayoutPage(
    val id: SettingsPageId,
    val title: String,
    val subtitle: String?,
    val icon: ImageVector,
    val tone: SettingsTone,
    val sections: List<SettingsSection>,
    val searchTerms: List<String> = emptyList(),
)

/** New words for a page that stays where it is, and for the row that opens it. */
internal data class SettingsPageWords(
    val title: String,
    val subtitle: String,
)

/** Groups of a page that stays, shown under one heading. */
internal data class SettingsMergedGroups(
    val page: SettingsPageId,
    val groups: List<String>,
    val title: String,
)

internal data class SettingsLayout(
    val pages: List<SettingsLayoutPage>,
    /** The page and section for a row that no section names, by id or by group. */
    val rest: Pair<SettingsPageId, String>,
    /** Rows that join a group on a page that stays: row id to page and group id. */
    val joining: Map<String, Pair<SettingsPageId, String>>,
    val words: Map<SettingsPageId, SettingsPageWords>,
    val front: List<SettingsRootGroupRegistration>,
    val merged: List<SettingsMergedGroups> = emptyList(),
    /** Rows taken from a page that otherwise stays. */
    val pulled: Set<String> = emptySet(),
    /** Whole groups taken the same way. */
    val pulledGroups: Set<String> = emptySet(),
    /** MetroLoop: T123 rows and groups that do nothing on this screen, left out before anything is placed. */
    val hidden: HiddenSettings = HiddenSettings(),
)

/** The pages whose rows are sorted again. Every other page keeps its rows. */
private val sortedPages = setOf(SettingsPageId.APPEARANCE, SettingsPageId.APPEARANCE_NAVIGATION)

private const val HOME_SECTIONS_GROUP = "homeSections"

private fun linkId(page: SettingsPageId) = "subpage:$page"

private data class PooledRow(
    val group: String,
    val item: SettingsItemRegistration,
)

internal fun SettingsUiRegistry.arranged(layout: SettingsLayout): SettingsUiRegistry {
    val pool = mutableListOf<PooledRow>()
    val staying = mutableListOf<SettingsPageRegistration>()
    pages.map { it.without(layout) }.forEach { page ->
        val (taken, kept) = page.groups.partition { page.id in sortedPages || it.id == HOME_SECTIONS_GROUP }
        taken.forEach { group ->
            group.items
                .filterNot { it.id == linkId(SettingsPageId.APPEARANCE_NAVIGATION) }
                .forEach { pool += PooledRow(group.id, it.copy(enabled = it.enabled && group.enabled)) }
        }
        if (page.id !in sortedPages && (page.custom || kept.isNotEmpty())) {
            staying +=
                page.copy(
                    groups =
                        kept.map { group ->
                            val (pulled, left) = group.items.partition { it.id in layout.pulled || group.id in layout.pulledGroups }
                            pulled.forEach { pool += PooledRow(group.id, it.copy(enabled = it.enabled && group.enabled)) }
                            group.copy(items = left)
                        },
                )
        }
    }

    val joined =
        pool.filter { row ->
            val (pageId, groupId) = layout.joining[row.item.id] ?: return@filter false
            staying.any { page -> page.id == pageId && page.groups.any { it.id == groupId } }
        }
    val sections = layout.pages.flatMap { page -> page.sections.map { page.id to it } }
    val placed =
        (pool - joined.toSet()).groupBy { row ->
            val target =
                sections.firstOrNull { (_, section) -> row.item.id in section.rows }
                    ?: sections.firstOrNull { (_, section) -> row.group in section.groups }
            target?.let { (page, section) -> page to section.id } ?: layout.rest
        }

    fun rowsOf(
        page: SettingsLayoutPage,
        section: SettingsSection,
    ): List<SettingsItemRegistration> =
        placed[page.id to section.id]
            .orEmpty()
            .map { it.item }
            .sortedBy { item -> section.rows.indexOf(item.id).takeIf { it >= 0 } ?: Int.MAX_VALUE }

    // A page with a single row is not worth a tap: its row stands where the link would be.
    fun linked(id: SettingsPageId): List<SettingsItemRegistration> {
        val page = layout.pages.first { it.id == id }
        val rows = page.sections.flatMap { rowsOf(page, it) }
        return if (rows.size > 1) listOf(page.link()) else rows
    }

    val linkedPages = layout.pages.flatMap { page -> page.sections.flatMap { it.links } }.toSet()
    val arranged =
        layout.pages.mapNotNull { page ->
            if (page.id in linkedPages && linked(page.id).singleOrNull()?.destination != page.id) return@mapNotNull null
            val groups =
                page.sections.mapNotNull { section ->
                    val rows = rowsOf(page, section) + section.links.flatMap(::linked)
                    if (rows.isEmpty()) {
                        null
                    } else {
                        SettingsGroupRegistration(section.id, section.title, section.description, rows.map { it.worded(layout) })
                    }
                }
            if (groups.isEmpty()) {
                null
            } else {
                SettingsPageRegistration(page.id, page.title, page.subtitle, page.icon, page.tone, groups, searchTerms = page.searchTerms)
            }
        }
    val kept =
        staying.map { page ->
            val words = layout.words[page.id]
            page.copy(
                title = words?.title ?: page.title,
                subtitle = words?.subtitle ?: page.subtitle,
                groups =
                    page.groups
                        .map { group ->
                            val joining = joined.map { it.item }.filter { layout.joining[it.id] == page.id to group.id }
                            group.copy(items = (group.items + joining).map { it.worded(layout) })
                        }.merged(layout.merged.filter { it.page == page.id }),
            )
        }

    val ids = (arranged + kept).map { it.id }.toSet()
    val gone = pages.map { it.id }.toSet() - ids
    val all =
        (arranged + kept).map { page ->
            page.copy(
                groups =
                    page.groups.mapNotNull { group ->
                        val rows = group.items.filterNot { it.destination in gone }
                        group.copy(items = rows).takeIf { rows.isNotEmpty() || group.items.isEmpty() }
                    },
            )
        }
    val named = layout.front.flatMap { it.pages }.toSet()
    // A page Metrolist puts on the front later joins the last group, so it can still be opened.
    val added = rootGroups.flatMap { it.pages }.filter { it !in named && it !in sortedPages }
    // Pages that can only be opened from the front and that this build does not offer there stay off it.
    val offered = rootGroups.flatMap { it.pages }.toSet() + arranged.map { it.id }
    val front =
        layout.front.mapIndexed { index, group ->
            val pages = group.pages + if (index == layout.front.lastIndex) added else emptyList()
            group.copy(pages = pages.filter { it in ids && it in offered })
        }
    val order = front.flatMap { it.pages }
    return SettingsUiRegistry(all.sortedBy { order.indexOf(it.id).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE }, front)
}

/**
 * MetroLoop: T123 a group that loses all its rows here goes too, unless a row joins it later; one that never had rows stays
 * as it was.
 */
private fun SettingsPageRegistration.without(layout: SettingsLayout): SettingsPageRegistration =
    copy(
        groups =
            groups.mapNotNull { group ->
                val rows = group.items.filterNot { it.id in layout.hidden.rows }
                val joined = (id to group.id) in layout.joining.values
                group.copy(items = rows).takeIf {
                    group.id !in layout.hidden.groups && (rows.isNotEmpty() || group.items.isEmpty() || joined)
                }
            },
    )

private fun List<SettingsGroupRegistration>.merged(merges: List<SettingsMergedGroups>): List<SettingsGroupRegistration> =
    merges.fold(this) { groups, merge ->
        val parts = groups.filter { it.id in merge.groups }
        val first = parts.firstOrNull() ?: return@fold groups
        groups.mapNotNull { group ->
            when (group) {
                first -> first.copy(title = merge.title, items = parts.flatMap { it.items })
                in parts -> null
                else -> group
            }
        }
    }

private fun SettingsLayoutPage.link() =
    SettingsItemRegistration(
        id = linkId(id),
        title = title,
        description = subtitle,
        control = SettingsControl.NAVIGATION,
        destination = id,
    )

private fun SettingsItemRegistration.worded(layout: SettingsLayout): SettingsItemRegistration {
    val words = destination?.let(layout.words::get) ?: return this
    return copy(title = words.title, description = words.subtitle)
}

/**
 * T107: without its key nobody can sign in to Last.fm, so a build without one does not offer it. Since T128 the scrobble
 * services share one page (Metrolist's Scrobbling page), so Last.fm is left out of its service choice.
 */
internal fun offeredScrobbleProviders(
    key: String,
    secret: String,
): List<ScrobbleProvider> =
    ScrobbleProvider.entries.filter { it != ScrobbleProvider.LAST_FM || (key.isNotBlank() && secret.isNotBlank()) }
