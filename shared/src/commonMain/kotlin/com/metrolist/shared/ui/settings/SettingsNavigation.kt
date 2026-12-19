package com.metrolist.shared.ui.settings

internal fun SettingsUiRegistry.settingsPageStack(pageId: SettingsPageId): List<String> {
    val path = mutableListOf<SettingsPageId>()
    var current: SettingsPageId? = pageId
    while (current != null && current !in path) {
        path += current
        if (rootGroups.any { current in it.pages }) break
        current =
            pages
                .firstOrNull { page ->
                    page.groups.any { group -> group.items.any { it.destination == current } }
                }?.id
    }
    return path.asReversed().map { it.name }
}

internal fun SettingsUiRegistry.settingsPageStackOnNavigate(
    pageStack: List<String>,
    pageId: SettingsPageId,
    parentPageId: SettingsPageId? = null,
    externalPages: Set<SettingsPageId> = emptySet(),
): List<String>? =
    if (pageId in externalPages) {
        null
    } else if (parentPageId == null) {
        settingsPageStack(pageId)
    } else {
        pageStack.ifEmpty { listOf(parentPageId.name) } + pageId.name
    }

/** MetroLoop: T106. Pages that are no longer there leave the stack, so nobody is left on an empty page. */
internal fun SettingsUiRegistry.withoutMissingPages(pageStack: List<String>): List<String> {
    val known = pages.map { it.id.name }.toSet()
    return pageStack.filter { it in known }
}

internal fun canNavigateBackFromSettings(
    pageStack: List<String>,
    expanded: Boolean,
): Boolean = pageStack.size > if (expanded) 1 else 0
