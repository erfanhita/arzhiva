package com.drdisagree.teledrive.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinuxHiDpiTest {

    @Test
    fun `parses Xft dpi from xrdb output into display scale`() {
        assertEquals(2.0, LinuxHiDpi.parseXrdbScale("Xft.antialias:\t1\nXft.dpi:\t192\n")!!, 0.001)
        assertEquals(1.5, LinuxHiDpi.parseXrdbScale("Xft.dpi: 144")!!, 0.001)
        assertEquals(1.0, LinuxHiDpi.parseXrdbScale("Xft.dpi: 96")!!, 0.001)
        assertNull(LinuxHiDpi.parseXrdbScale("Xcursor.size: 48"))
    }

    @Test
    fun `formats integer and fractional scales cleanly`() {
        assertEquals("2", LinuxHiDpi.formatScaleProperty(2.0))
        assertEquals("1.50", LinuxHiDpi.formatScaleProperty(1.5))
    }
}
