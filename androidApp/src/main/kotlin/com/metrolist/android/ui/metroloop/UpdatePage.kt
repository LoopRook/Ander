/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T163: an app update in Mural and Slate: the version, one line about it, the button right below, then what is new. The
 * line counts up while it downloads, and says what went wrong when it fails.
 */

package com.metrolist.android.ui.metroloop

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.update.AppUpdateManager
import com.metrolist.android.update.AppUpdateState
import com.metrolist.android.update.GitHubRelease
import com.metrolist.android.update.UpdateFailure
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_download
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.metroloop_check_connection
import com.metrolist.shared.generated.resources.metroloop_update_facts
import com.metrolist.shared.generated.resources.metroloop_update_name
import com.metrolist.shared.generated.resources.metroloop_update_so_far
import com.metrolist.shared.generated.resources.metroloop_update_you_have
import com.metrolist.shared.generated.resources.updates_changelog_preview
import com.metrolist.shared.generated.resources.updates_check
import com.metrolist.shared.generated.resources.updates_checking
import com.metrolist.shared.generated.resources.updates_digest_failed
import com.metrolist.shared.generated.resources.updates_download_failed
import com.metrolist.shared.generated.resources.updates_error
import com.metrolist.shared.generated.resources.updates_force_install
import com.metrolist.shared.generated.resources.updates_install
import com.metrolist.shared.generated.resources.updates_install_failed_title
import com.metrolist.shared.generated.resources.updates_installer_failed
import com.metrolist.shared.generated.resources.updates_installing_prompt_description
import com.metrolist.shared.generated.resources.updates_no_updates
import com.metrolist.shared.generated.resources.updates_release_unavailable
import com.metrolist.shared.generated.resources.updates_retry
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.page.PageBackground
import com.metrolist.shared.ui.metroloop.page.PageButton
import com.metrolist.shared.ui.metroloop.page.PageColors
import com.metrolist.shared.ui.metroloop.page.PageFact
import com.metrolist.shared.ui.metroloop.page.PageHeading
import com.metrolist.shared.ui.metroloop.page.PageKit
import com.metrolist.shared.ui.metroloop.page.PageLink
import com.metrolist.shared.ui.metroloop.page.PageList
import com.metrolist.shared.ui.metroloop.page.PageProgress
import com.metrolist.shared.ui.metroloop.page.PageSheetBox
import com.metrolist.shared.ui.metroloop.page.PageTitle
import com.metrolist.shared.ui.metroloop.page.PageTopRow
import com.metrolist.shared.ui.metroloop.page.headSide
import com.metrolist.shared.ui.metroloop.page.rememberPageKit
import com.metrolist.shared.ui.update.GitHubMarkdown
import com.metrolist.shared.ui.utils.rememberFileSizeFormatter
import org.jetbrains.compose.resources.stringResource
import java.time.Instant
import java.time.format.DateTimeParseException

/** What the page can ask for; the screen keeps the permission and installer steps. */
internal class UpdatePageActions(
    val check: () -> Unit,
    val download: (GitHubRelease) -> Unit,
    val downloadUnchecked: (GitHubRelease) -> Unit,
    val cancel: () -> Unit,
    val install: (AppUpdateState.Downloaded) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UpdatePage(
    look: HomeLook,
    state: AppUpdateState,
    release: GitHubRelease?,
    installerError: Boolean,
    actions: UpdatePageActions,
    onBack: () -> Unit,
) {
    val kit = rememberPageKit(look)
    val bottom = openedPageBottom(searches = false)
    val list = rememberLazyListState()
    PageBackground(kit) {
        PullToRefreshBox(
            isRefreshing = state is AppUpdateState.Checking,
            onRefresh = actions.check,
            modifier = Modifier.fillMaxSize(),
            // The title says that it is checking.
            indicator = {},
        ) {
            PageList(kit, list, bottom) {
                item(key = "back") { PageTopRow(kit, onBack) }
                item(key = "title") { PageTitle(kit, updateTitle(state, release)) }
                item(key = "line") {
                    PageFact(
                        kit,
                        updateLine(state, release, installerError),
                        Modifier.semantics { if (state !is AppUpdateState.Downloading) liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (state is AppUpdateState.Downloading) {
                    item(key = "progress") {
                        val done = state.progress / 100f
                        PageProgress(
                            kit,
                            done,
                            Modifier
                                .padding(start = kit.headSide, end = kit.headSide, bottom = 18.dp)
                                .semantics { progressBarRangeInfo = ProgressBarRangeInfo(done, 0f..1f) },
                            ink = kit.look.ink,
                        )
                    }
                }
                item(key = "button") { Column { UpdateButton(kit, state, release, actions) } }
                val notes = release?.body.orEmpty()
                if (notes.isNotBlank()) {
                    item(key = "new") { PageHeading(kit, stringResource(Res.string.updates_changelog_preview)) }
                    item(key = "notes") { PageSheetBox(kit) { ReleaseNotes(kit, notes) } }
                }
            }
        }
    }
}

@Composable
private fun updateTitle(
    state: AppUpdateState,
    release: GitHubRelease?,
): String =
    when {
        release != null -> stringResource(Res.string.metroloop_update_name, release.version)
        state is AppUpdateState.Checking -> stringResource(Res.string.updates_checking)
        state is AppUpdateState.Error -> stringResource(Res.string.updates_error)
        else -> stringResource(Res.string.updates_no_updates)
    }

@Composable
private fun updateLine(
    state: AppUpdateState,
    release: GitHubRelease?,
    installerError: Boolean,
): String {
    val size = release?.apk?.size?.takeIf { it > 0 }
    val fileSize = rememberFileSizeFormatter()
    val youHave = stringResource(Res.string.metroloop_update_you_have, AppUpdateManager.currentVersion)
    return when {
        state is AppUpdateState.Error -> {
            failureLine(state)
        }

        installerError -> {
            stringResource(Res.string.updates_installer_failed)
        }

        state is AppUpdateState.Downloaded && state.installing -> {
            stringResource(Res.string.updates_installing_prompt_description)
        }

        state is AppUpdateState.Downloading && size != null -> {
            val whole = fileSize(size)
            stringResource(Res.string.metroloop_update_so_far, withoutSameUnit(fileSize(size * state.progress / 100), whole), whole)
        }

        state is AppUpdateState.Downloading -> {
            "${state.progress}%"
        }

        release == null -> {
            youHave
        }

        else -> {
            val facts = listOfNotNull(size?.let(fileSize), releaseDay(release.publishedAt)).joinToString(", ")
            if (facts.isEmpty()) youHave else stringResource(Res.string.metroloop_update_facts, facts, youHave)
        }
    }
}

@Composable
private fun failureLine(state: AppUpdateState.Error): String =
    when (state.failure) {
        UpdateFailure.CHECK -> {
            stringResource(Res.string.metroloop_check_connection)
        }

        UpdateFailure.NO_APK -> {
            stringResource(Res.string.updates_release_unavailable)
        }

        UpdateFailure.DOWNLOAD -> {
            stringResource(Res.string.updates_download_failed)
        }

        UpdateFailure.DIGEST -> {
            stringResource(Res.string.updates_digest_failed)
        }

        UpdateFailure.INSTALL -> {
            stringResource(Res.string.updates_install_failed_title) + ". " +
                (state.errorMessage?.takeIf(String::isNotBlank) ?: stringResource(Res.string.updates_installer_failed))
        }
    }

/** "18" of "41 MB": the unit is said once when both have the same. */
internal fun withoutSameUnit(
    part: String,
    whole: String,
): String {
    val unit = whole.dropWhile { !it.isWhitespace() }
    return if (unit.isNotBlank() && part.endsWith(unit)) part.removeSuffix(unit) else part
}

@Composable
private fun releaseDay(publishedAt: String?): String? {
    val context = LocalContext.current
    val published =
        try {
            Instant.parse(publishedAt ?: return null)
        } catch (_: DateTimeParseException) {
            return null
        }
    // The year is there only when it is not this one.
    return DateUtils.formatDateTime(context, published.toEpochMilli(), DateUtils.FORMAT_SHOW_DATE)
}

@Composable
private fun UpdateButton(
    kit: PageKit,
    state: AppUpdateState,
    release: GitHubRelease?,
    actions: UpdatePageActions,
) {
    val place = Modifier.padding(start = kit.headSide, end = kit.headSide, top = 2.dp, bottom = 4.dp)
    when (state) {
        is AppUpdateState.Downloading -> {
            PageButton(kit, stringResource(Res.string.cancel), actions.cancel, place)
        }

        is AppUpdateState.Downloaded -> {
            PageButton(kit, stringResource(Res.string.updates_install), { actions.install(state) }, place, enabled = !state.installing)
        }

        is AppUpdateState.Available -> {
            PageButton(kit, stringResource(Res.string.action_download), { actions.download(state.release) }, place)
        }

        is AppUpdateState.Error -> {
            PageButton(
                kit,
                stringResource(Res.string.updates_retry),
                { if (release == null || state.failure != UpdateFailure.DOWNLOAD) actions.check() else actions.download(release) },
                place,
            )
        }

        else -> {
            PageButton(kit, stringResource(Res.string.updates_check), actions.check, place, enabled = state !is AppUpdateState.Checking)
        }
    }
    if (release != null && state is AppUpdateState.Error && state.failure == UpdateFailure.DIGEST) {
        PageLink(
            kit,
            stringResource(Res.string.updates_force_install),
            onClick = { actions.downloadUnchecked(release) },
            icon = null,
            ink = kit.look.ink,
        )
    }
}

@Composable
private fun ReleaseNotes(
    kit: PageKit,
    notes: String,
) {
    PageColors(kit, sheet = true) {
        val body = kit.text(16f, kit.sheet.ink, line = 1.45f)
        val heading = kit.title(20.sp, kit.sheet.ink, -0.02f, line = 1.3f)
        MaterialTheme(
            typography =
                MaterialTheme.typography.copy(
                    bodyLarge = body,
                    bodyMedium = body,
                    headlineMedium = heading,
                    headlineSmall = heading,
                    titleLarge = heading.copy(fontSize = 18.sp),
                    titleMedium = heading.copy(fontSize = 17.sp),
                ),
        ) { GitHubMarkdown(notes) }
    }
}
