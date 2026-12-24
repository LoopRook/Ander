package com.metrolist.android.ui.menu

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.theme.SystemBarAppearance
import com.metrolist.shared.ui.components.MenuSheetColumn
import com.metrolist.shared.ui.components.ModalSheetState
import com.metrolist.shared.ui.components.rememberModalSheetState
import com.metrolist.shared.ui.menu.LocalContextMenuAnchor
import com.metrolist.shared.ui.menu.MediaContextMenu
import com.metrolist.shared.ui.menu.MediaMenuModel
import com.metrolist.shared.ui.metroloop.home.LocalHomeLook
import com.metrolist.shared.ui.metroloop.menu.LocalMenuLook
import com.metrolist.shared.ui.metroloop.menu.MenuLookBody
import com.metrolist.shared.ui.metroloop.menu.MenuLookHandle
import com.metrolist.shared.ui.metroloop.menu.MenuLookTheme
import com.metrolist.shared.ui.metroloop.menu.menuSheetShape
import com.metrolist.shared.ui.theme.ComponentShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MediaMenuBottomSheet(
    onDismissRequest: () -> Unit,
    expanded: Boolean = true,
    scrollContent: Boolean = true,
    model: MediaMenuModel? = null,
    canDismiss: () -> Boolean = { true },
    sheetState: ModalSheetState =
        rememberModalSheetState(SheetValue.Hidden, confirmValueChange = { it != SheetValue.Hidden || canDismiss() }),
    content: @Composable ColumnScope.() -> Unit,
) {
    val dismiss = { if (canDismiss()) onDismissRequest() }
    val anchor = LocalContextMenuAnchor.current
    if (anchor.isMouseInput && model != null) {
        MediaContextMenu(model = model, expanded = expanded, offset = anchor.offset, onDismiss = dismiss)
        return
    }
    if (!expanded) return

    // MetroLoop: T141 Mural's and Slate's menus; the player has no home look of its own, so it takes the app's
    MenuLookTheme(LocalHomeLook.current ?: SystemBarAppearance.homeLook) {
        AdaptiveModalBottomSheet(
            onDismissRequest = dismiss,
            sheetState = sheetState,
            containerColor = LocalMenuLook.current?.background,
            shape = menuSheetShape(ComponentShapes.BottomSheetShape),
            dragHandle = { MenuLookHandle { BottomSheetDefaults.DragHandle() } },
        ) {
            MenuLookBody {
                if (scrollContent) MenuSheetColumn(content = content) else content()
            }
        }
    }
}
