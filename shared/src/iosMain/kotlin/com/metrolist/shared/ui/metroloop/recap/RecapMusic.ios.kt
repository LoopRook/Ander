// MetroLoop (Metrolist fork), GPL-3.0.
package com.metrolist.shared.ui.metroloop.recap

import androidx.compose.runtime.Composable
import com.metrolist.shared.ui.mobile.rememberVoiceOverEnabled

internal actual fun isPhoneBusy(): Boolean = false

@Composable
internal actual fun isScreenReaderOn(): Boolean = rememberVoiceOverEnabled()
