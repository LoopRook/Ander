/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T99: what the player sheet does when the song changes. Pure.
 */

package com.metrolist.android.ui.metroloop

import com.metrolist.shared.ui.components.DISMISSED_ANCHOR
import com.metrolist.shared.ui.components.EXPANDED_ANCHOR

internal enum class SheetMove { DISMISS, COLLAPSE, EXPAND, STAY }

/**
 * With no song the sheet goes away; with one it shows at least the mini player. A song that comes back before a closing sheet
 * has moved ([isExpanded] still true, already heading to dismissed) opens it again: otherwise it would finish closing and the
 * music would play with no player on screen.
 */
internal fun sheetMoveForSong(
    hasSong: Boolean,
    isExpanded: Boolean,
    targetAnchor: Int,
): SheetMove =
    when {
        !hasSong -> SheetMove.DISMISS
        isExpanded && targetAnchor == DISMISSED_ANCHOR -> SheetMove.EXPAND
        !isExpanded && targetAnchor != EXPANDED_ANCHOR -> SheetMove.COLLAPSE
        else -> SheetMove.STAY
    }
