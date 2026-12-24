/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T140: a quiet sign that a page is still being fetched, so a first load is never a blank page. It is Ander's cover
 * loading placeholder in the shape of the style's lead piece: Mural's soft-cornered card, Slate's square panel.
 */

package com.metrolist.shared.ui.metroloop.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.settings.HomeStyle
import com.metrolist.shared.ui.components.images.ImageLoadingPlaceholder
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** A load quicker than this shows nothing, so it does not flash. */
internal const val LOADING_SIGN_DELAY_MS = 300L

private const val MURAL_SIDE = 12f
private const val MURAL_CORNER = 32f
private const val SLATE_SIDE = 20f
private const val SLATE_CORNER = 2f
internal const val LOADING_SIGN_HEIGHT = 300f

/** True once [LOADING_SIGN_DELAY_MS] have passed since this entered the page. */
@Composable
internal fun loadingSignDue(): Boolean {
    var due by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(LOADING_SIGN_DELAY_MS)
        due = true
    }
    return due
}

/**
 * Draws nothing for [LOADING_SIGN_DELAY_MS], then the lead shape. [scale] is the page's design scale. With
 * [animationsOn] false the shape stands still.
 */
@Composable
internal fun HomeLoadingSign(
    look: HomeLook,
    scale: Float,
    animationsOn: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!loadingSignDue()) return
    val slate = look.style == HomeStyle.HOME_B
    val label = stringResource(Res.string.loading)
    val side = (if (slate) SLATE_SIDE else MURAL_SIDE) * scale
    val corner = (if (slate) SLATE_CORNER else MURAL_CORNER) * scale
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = side.dp)
            .height((LOADING_SIGN_HEIGHT * scale).dp)
            .semantics { contentDescription = label },
    ) {
        ImageLoadingPlaceholder(
            modifier = Modifier.fillMaxWidth().height((LOADING_SIGN_HEIGHT * scale).dp).clip(RoundedCornerShape(corner.dp)),
            animated = animationsOn,
        )
    }
}
