package com.drdisagree.teledrive.core.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferTelemetryTest {

    @Test
    fun `computes part progress and eta for 20 GiB transfer`() {
        val total20GiB = 20L * 1024L * 1024L * 1024L
        val transferred = 13L * 1024L * 1024L * 1024L
        val speed = 10L * 1024L * 1024L // 10 MiB/s

        val snap = TransferTelemetry.snapshot(
            transferredBytes = transferred,
            totalBytes = total20GiB,
            speedBytesPerSecond = speed
        )

        assertTrue(snap.isMultipart)
        assertEquals(40, snap.partCount)
        assertEquals(27, snap.currentPart)
        assertEquals((total20GiB - transferred) / speed, snap.etaSeconds)
        assertEquals(0.65f, snap.progressFraction, 0.001f)
    }

    @Test
    fun `handles single-part transfer without division errors`() {
        val snap = TransferTelemetry.snapshot(
            transferredBytes = 0L,
            totalBytes = 1024L,
            speedBytesPerSecond = 0L
        )
        assertFalse(snap.isMultipart)
        assertEquals(1, snap.partCount)
        assertEquals(1, snap.currentPart)
        assertEquals(null, snap.etaSeconds)
    }
}
