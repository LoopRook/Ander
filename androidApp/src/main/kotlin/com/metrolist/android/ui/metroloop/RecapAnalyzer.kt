/*
 * MetroLoop (Metrolist fork), GPL-3.0.
 * T139: the recap's music finds its beats with Automix's analysis, from the files it plays. It works whether Automix is on or
 * off, never goes online, and shares the analyses kept on the phone.
 */

package com.metrolist.android.ui.metroloop

import com.metrolist.android.playback.automix.AnalysisOutcome
import com.metrolist.android.playback.automix.AutomixAnalysisScheduler
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.automix.TrackAnalysis
import com.metrolist.shared.ui.metroloop.recap.RecapSongAnalyzer
import com.metrolist.shared.youtube.playback.PlaybackResource
import java.io.File

internal class RecapAnalyzer(
    scheduler: Lazy<AutomixAnalysisScheduler>,
) : RecapSongAnalyzer {
    private val scheduler by scheduler

    override suspend fun stored(song: SongItem): TrackAnalysis? = scheduler.store.get(song.id, song.lengthMs())

    override suspend fun analyze(
        song: SongItem,
        path: String,
    ): TrackAnalysis? {
        val file =
            PlaybackResource(
                videoId = song.id,
                url = File(path).toURI().toString(),
                headers = emptyMap(),
                loudnessDb = null,
                expiresAt = null,
            )
        val outcome = scheduler.analyzeResource(song.id, file, song.lengthMs(), "RECAP", respectSetting = false)
        return (outcome as? AnalysisOutcome.Done)?.report?.analysis
    }

    private fun SongItem.lengthMs(): Long = (duration ?: 0L).coerceAtLeast(0L) * 1000L
}
