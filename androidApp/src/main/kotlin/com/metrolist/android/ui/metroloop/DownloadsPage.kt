/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T155: the songs on their way to the phone, in Mural and Slate: how many are done, then a row for each with what it is
 * doing. Pause all and Cancel all are at the top.
 */

package com.metrolist.android.ui.metroloop

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.android.playback.DownloadQueueState
import com.metrolist.android.playback.DownloadRequest
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.playback.isRunnable
import com.metrolist.android.ui.screens.downloadStatusText
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.continue_action
import com.metrolist.shared.generated.resources.download_cancel_all
import com.metrolist.shared.generated.resources.download_pause_all
import com.metrolist.shared.generated.resources.download_queue_pending
import com.metrolist.shared.generated.resources.download_resume_all
import com.metrolist.shared.generated.resources.downloads
import com.metrolist.shared.generated.resources.metroloop_downloads_empty
import com.metrolist.shared.generated.resources.metroloop_downloads_empty_line
import com.metrolist.shared.generated.resources.metroloop_page_downloads_done
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.remove
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.metroloop.home.HomeLook
import com.metrolist.shared.ui.metroloop.page.OnSheet
import com.metrolist.shared.ui.metroloop.page.PageBackground
import com.metrolist.shared.ui.metroloop.page.PageFact
import com.metrolist.shared.ui.metroloop.page.PageIconButton
import com.metrolist.shared.ui.metroloop.page.PageKit
import com.metrolist.shared.ui.metroloop.page.PageList
import com.metrolist.shared.ui.metroloop.page.PageMessage
import com.metrolist.shared.ui.metroloop.page.PageProgress
import com.metrolist.shared.ui.metroloop.page.PageRow
import com.metrolist.shared.ui.metroloop.page.PageTitle
import com.metrolist.shared.ui.metroloop.page.PageTopRow
import com.metrolist.shared.ui.metroloop.page.rememberPageKit
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DownloadsPage(
    look: HomeLook,
    waiting: List<DownloadRequest>,
    done: Int,
    manager: SongDownloadManager,
    onBack: () -> Unit,
    onCancelAll: () -> Unit,
) {
    val kit = rememberPageKit(look)
    val bottom = openedPageBottom(searches = false)
    PageBackground(kit) {
        PageList(kit, rememberLazyListState(), bottom) {
            item(key = "top", contentType = "top") {
                PageTopRow(kit, onBack) {
                    if (waiting.any { it.state.isRunnable }) {
                        PageIconButton(kit, MetrolistIcons.Filled.Pause, stringResource(Res.string.download_pause_all), manager::pauseAll)
                    }
                    if (waiting.any { it.state == DownloadQueueState.PAUSED }) {
                        PageIconButton(
                            kit,
                            MetrolistIcons.Filled.PlayArrow,
                            stringResource(Res.string.download_resume_all),
                            manager::resumeAll,
                        )
                    }
                    if (waiting.isNotEmpty()) {
                        PageIconButton(kit, MetrolistIcons.Default.Close, stringResource(Res.string.download_cancel_all), onCancelAll)
                    }
                }
            }
            item(key = "title", contentType = "title") { PageTitle(kit, stringResource(Res.string.downloads)) }
            if (waiting.isEmpty()) {
                item(key = "empty") {
                    PageMessage(
                        kit,
                        title = stringResource(Res.string.metroloop_downloads_empty),
                        line = stringResource(Res.string.metroloop_downloads_empty_line),
                    )
                }
                return@PageList
            }
            item(key = "count", contentType = "fact") {
                val total = done + waiting.size
                PageFact(
                    kit,
                    if (done > 0) {
                        stringResource(Res.string.metroloop_page_downloads_done, done, total)
                    } else {
                        pluralStringResource(Res.plurals.download_queue_pending, total, total)
                    },
                )
            }
            itemsIndexed(waiting, key = { _, it -> it.song.id }, contentType = { _, _ -> OnSheet("queue", "row") }) { index, request ->
                DownloadRow(kit, request, index == 0, manager, Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun DownloadRow(
    kit: PageKit,
    request: DownloadRequest,
    first: Boolean,
    manager: SongDownloadManager,
    modifier: Modifier,
) {
    val id = request.song.id
    val ink = kit.sheet.ink
    val act: () -> Unit =
        when (request.state) {
            DownloadQueueState.RUNNING, DownloadQueueState.QUEUED -> ({ manager.pause(id) })
            DownloadQueueState.PAUSED -> ({ manager.resume(id) })
            else -> ({ manager.retryFailed(id) })
        }
    PageRow(
        kit,
        title = request.song.title,
        line = downloadStatusText(request),
        onClick = act,
        modifier = modifier,
        cover = request.song.thumbnail,
        first = first,
        below =
            request.totalBytes
                ?.takeIf { it > 0 && request.state == DownloadQueueState.RUNNING }
                ?.let { total ->
                    { PageProgress(kit, request.downloadedBytes.toFloat() / total, Modifier.padding(top = 6.dp, end = 8.dp)) }
                },
        trailing = {
            Row {
                when (request.state) {
                    DownloadQueueState.RUNNING, DownloadQueueState.QUEUED -> {
                        PageIconButton(kit, MetrolistIcons.Filled.Pause, stringResource(Res.string.pause), act, tint = ink)
                    }

                    DownloadQueueState.PAUSED -> {
                        PageIconButton(kit, MetrolistIcons.Filled.PlayArrow, stringResource(Res.string.continue_action), act, tint = ink)
                    }

                    else -> {
                        PageIconButton(kit, MetrolistIcons.Filled.Refresh, stringResource(Res.string.retry), act, tint = ink)
                    }
                }
                PageIconButton(
                    kit,
                    MetrolistIcons.Default.Close,
                    stringResource(Res.string.remove),
                    { manager.cancel(request.song) },
                    tint = ink,
                )
            }
        },
    )
}
