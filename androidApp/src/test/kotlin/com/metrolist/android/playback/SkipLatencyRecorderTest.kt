package com.metrolist.android.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// MetroLoop: T81. The skip-latency recorder: causes, the order of the marks, the line it writes, and what it must not write.
class SkipLatencyRecorderTest {
    private var now = 1_000L
    private val lines = mutableListOf<String>()
    private var network = "cellular"
    private var preload = PreloadState.NONE

    private fun recorder() = SkipLatencyRecorder(clock = { now }, network = { network }, preload = { preload }, sink = { lines += it })

    @Test
    fun aSkipWithNoPreloadRecordsEveryStepAfterTheCommand() {
        val r = recorder()
        r.noteCommand(ItemChangeCause.CAR)
        now += 5
        r.beginItem(7, ItemChangePath.REQUEST, 0L)
        now += 10
        r.mark(7, SkipMark.RESOLVE_START)
        now += 2_000
        r.mark(7, SkipMark.RESOLVE_END)
        r.mark(7, SkipMark.PREPARE_START)
        now += 800
        r.mark(7, SkipMark.PREPARED)
        now += 300
        r.firstAudio(0L)
        assertEquals(
            listOf(
                "item=1 cause=car path=request preloaded=none net=cellular reqPosMs=0 resolveStartMs=15 resolveEndMs=2015 " +
                    "prepareStartMs=2015 preparedMs=2815 firstAudioMs=3115 firstAudioPosMs=0 end=playing",
            ),
            lines,
        )
    }

    @Test
    fun aPromotionHasNoResolveAndNamesThePreloadAsReady() {
        val r = recorder()
        r.noteCommand(ItemChangeCause.UI)
        r.beginItem(3, ItemChangePath.PROMOTE, 0L, PreloadState.READY)
        now += 40
        r.mark(3, SkipMark.PREPARED)
        r.firstAudio(81L)
        assertEquals(
            "item=1 cause=ui path=promote preloaded=ready net=cellular reqPosMs=0 resolveStartMs=- resolveEndMs=- " +
                "prepareStartMs=- preparedMs=40 firstAudioMs=40 firstAudioPosMs=81 end=playing",
            lines.single(),
        )
    }

    @Test
    fun theStartPositionOfAnItemThatBeginsPartwayIsRecorded() {
        val r = recorder()
        r.beginItem(1, ItemChangePath.REQUEST, 23_000L)
        r.mark(1, SkipMark.PREPARE_START)
        r.firstAudio(23_150L)
        assertTrue(lines.single(), "reqPosMs=23000" in lines.single() && "firstAudioPosMs=23150" in lines.single())
    }

    @Test
    fun aChangeWithNoCommandIsOtherAndAStaleCommandIsIgnored() {
        val r = recorder()
        r.beginItem(1, ItemChangePath.PROMOTE, 0L, PreloadState.READY)
        r.noteCommand(ItemChangeCause.UI)
        now += SkipLatencyRecorder.COMMAND_LIFETIME_MS + 1
        r.beginItem(2, ItemChangePath.PROMOTE, 0L, PreloadState.READY)
        r.firstAudio(0L)
        assertTrue(lines.toString(), lines[0].contains("cause=other") && lines[0].endsWith("end=superseded"))
        assertTrue(lines[1], lines[1].contains("cause=other"))
    }

    @Test
    fun aCommandIsUsedOnceAndAnAutomaticCauseNeverHidesASkip() {
        val r = recorder()
        r.noteCommand(ItemChangeCause.NOTIFICATION)
        r.noteCommandIfNone(ItemChangeCause.AUTO_ADVANCE)
        r.beginItem(1, ItemChangePath.PROMOTE, 0L, PreloadState.READY)
        r.beginItem(2, ItemChangePath.PROMOTE, 0L, PreloadState.READY)
        r.stopped()
        assertTrue(lines[0], lines[0].contains("cause=notification"))
        assertTrue(lines[1], lines[1].contains("cause=other"))
        // With nothing waiting, the automatic cause is taken.
        r.noteCommandIfNone(ItemChangeCause.AUTOMIX)
        r.beginItem(3, ItemChangePath.PROMOTE, 0L, PreloadState.READY)
        r.stopped()
        assertTrue(lines[2], lines[2].contains("cause=automix"))
    }

    @Test
    fun aSecondSkipBeforeAudioWritesTheFirstAsSupersededWithWhatItHad() {
        val r = recorder()
        r.noteCommand(ItemChangeCause.UI)
        r.beginItem(1, ItemChangePath.REQUEST, 0L)
        r.mark(1, SkipMark.RESOLVE_START)
        now += 3_000
        r.noteCommand(ItemChangeCause.UI)
        r.beginItem(2, ItemChangePath.REQUEST, 0L)
        assertEquals(1, lines.size)
        val line = lines[0]
        assertTrue(line, line.contains("resolveStartMs=0"))
        assertTrue(line, line.contains("firstAudioMs=-"))
        assertTrue(line, line.endsWith("end=superseded"))
    }

    @Test
    fun anOlderRequestsMarksAreIgnoredAndFirstAudioNeedsThePrepareToHaveBegun() {
        val r = recorder()
        r.beginItem(2, ItemChangePath.REQUEST, 0L)
        r.mark(1, SkipMark.RESOLVE_START) // from the request that was replaced
        r.firstAudio(0L) // the old item's last callback: no prepare yet, so not this item's audio
        assertTrue(lines.isEmpty())
        r.mark(2, SkipMark.PREPARE_START)
        r.firstAudio(10L)
        assertEquals(1, lines.size)
        assertTrue(lines[0], lines[0].contains("resolveStartMs=-") && lines[0].contains("firstAudioPosMs=10"))
    }

    @Test
    fun aRetriedResolveKeepsItsFirstStartAndItsLastEnd() {
        val r = recorder()
        r.beginItem(1, ItemChangePath.REQUEST, 0L)
        r.mark(1, SkipMark.RESOLVE_START)
        now += 100
        r.mark(1, SkipMark.RESOLVE_END)
        now += 100
        r.mark(1, SkipMark.RESOLVE_START)
        now += 100
        r.mark(1, SkipMark.RESOLVE_END)
        r.stopped()
        val line = lines[0]
        assertTrue(line, line.contains("resolveStartMs=0"))
        assertTrue(line, line.contains("resolveEndMs=300"))
        assertTrue(line, line.endsWith("end=ended"))
    }

    @Test
    fun thePreloadStateIsReadAtTheMomentOfTheChange() {
        val r = recorder()
        preload = PreloadState.IN_FLIGHT
        r.beginItem(1, ItemChangePath.REQUEST, 0L)
        r.stopped()
        assertTrue(lines[0], lines[0].contains("preloaded=in-flight"))
    }

    @Test
    fun theNetworkLabelsAreCellularOfflineAndTheRest() {
        assertEquals("cellular", networkLabel(connected = true, cellular = true))
        assertEquals("wifi-or-other", networkLabel(connected = true, cellular = false))
        assertEquals("offline", networkLabel(connected = false, cellular = true))
    }

    @Test
    fun aLineIsOnlyLabelsAndNumbers() {
        val r = recorder()
        r.noteCommand(ItemChangeCause.EXTERNAL)
        r.beginItem(99, ItemChangePath.REQUEST, 1234L, PreloadState.IN_FLIGHT)
        r.mark(99, SkipMark.RESOLVE_START)
        r.mark(99, SkipMark.PREPARE_START)
        r.firstAudio(5L)
        val allowed = Regex("""item=\d+ cause=[a-z-]+ path=[a-z]+ preloaded=[a-z-]+ net=[a-z-]+ (\w+=(-|\w+) ?)+""")
        assertTrue(lines[0], allowed.matches(lines[0]))
        assertFalse(lines[0].contains("99"))
    }
}
