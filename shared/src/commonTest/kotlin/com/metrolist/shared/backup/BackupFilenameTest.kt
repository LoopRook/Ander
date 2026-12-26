package com.metrolist.shared.backup

import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class BackupFilenameTest {
    @Test
    fun timestampPadsEveryFieldAndOmitsFractionalSeconds() {
        assertEquals(
            "ander-backup-20260203-040506",
            defaultBackupFilename("ander-backup", Instant.parse("2026-02-03T04:05:06.789Z"), TimeZone.UTC),
        )
    }

    @Test
    fun timestampUsesLocalDateAcrossTheYearBoundary() {
        assertEquals(
            "ander-backup-20270101-000203",
            defaultBackupFilename("ander-backup", Instant.parse("2026-12-31T23:02:03Z"), TimeZoneContext.System.get("Europe/Warsaw")),
        )
    }

    // T91: new backups are named ander-backup-*; the old prefix still formats for anything that passes it.
    @Test
    fun newAndOldPrefixesBothFormat() {
        val at = Instant.parse("2026-02-03T04:05:06Z")
        assertEquals("ander-backup-20260203-040506", defaultBackupFilename("ander-backup", at, TimeZone.UTC))
        assertEquals("metrolist-backup-20260203-040506", defaultBackupFilename("metrolist-backup", at, TimeZone.UTC))
    }
}
