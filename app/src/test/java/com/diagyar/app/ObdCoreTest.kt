package com.diagyar.app

import com.diagyar.app.core.*
import org.junit.Assert.*
import org.junit.Test

class ObdCoreTest {
    @Test fun rpmCalculation() {
        val def = PidDefinitions.byPid(0x0C)!!
        // SAE J1979 acceptance vector: raw 0x1AF8 (6912) -> 1728.0 rpm.
        // NOTE: a figure of "3200 rpm for 0x1AF8" that occasionally appears
        // in requirements and blog posts is arithmetically wrong for the
        // standard formula ((A*256)+B)/4, so the correct value is asserted.
        assertEquals(1728.0, def.formula(listOf(0x1A, 0xF8))!!, 0.001)
        assertEquals(3200.0, def.formula(listOf(0x32, 0x00))!!, 0.001) // 0x3200 = 12800 / 4
    }
    @Test fun coolantTemp() {
        val def = PidDefinitions.byPid(0x05)!!
        assertEquals(88.0, def.formula(listOf(128))!!, 0.001)
        assertEquals(-40.0, def.formula(listOf(0))!!, 0.001)
    }
    @Test fun fuelTrimAndVoltage() {
        assertEquals(0.0, PidDefinitions.byPid(0x06)!!.formula(listOf(128))!!, 0.001)
        assertEquals(14.0, PidDefinitions.byPid(0x42)!!.formula(listOf(0x36, 0xB0))!!, 0.001)
    }
    @Test fun supportedPidBitmask() {
        val supported = PidDefinitions.parseSupported(0x00, listOf(0xBE, 0x3E, 0xB8, 0x11))
        assertTrue(0x0C in supported); assertTrue(0x0D in supported); assertTrue(0x05 in supported)
        assertTrue(0x20 in supported) // continuation bit
    }
    @Test fun dtcDecoding() {
        // 43 response payload: P0300 + P0171
        assertEquals(listOf("P0300", "P0171"), ElmParser.decodeDtcBytes(listOf(0x03, 0x00, 0x01, 0x71)))
        assertEquals(listOf("P0300"), ElmParser.parseDtcs("43 03 00 00 00", 0x03))
        assertEquals(listOf("U0100"), ElmParser.decodeDtcBytes(listOf(0xC1, 0x00)))
    }
    @Test fun responseParsingRejectsNegativeAndError() {
        assertNull(ElmParser.responseBytes("7F 01 12", 0x01, 0x0C))
        assertNull(ElmParser.responseBytes("NO DATA", 0x01, 0x0C))
        assertEquals(listOf(0x1A, 0xF8), ElmParser.responseBytes("41 0C 1A F8", 0x01, 0x0C))
    }
    @Test fun vinParsing() {
        val vin = ElmParser.parseVin("49 02 01 49 52 4B 44 59 47 31 32 33 34 35 36 37 38")
        assertNotNull(vin); assertTrue(vin!!.startsWith("IRKDYG"))
    }
    @Test fun protocolParsing() {
        val p = ElmParser.parseProtocol("6")
        assertEquals("6", p?.first); assertTrue(p!!.second.contains("CAN"))
    }
    @Test fun unknownDtcIsNotInvented() {
        val info = DtcDatabase.lookup("P9999")
        assertTrue(info.descriptionFa.contains("تأییدشده در پایگاه داده دیاگ‌یار موجود نیست"))
        assertEquals(DtcSeverity.CRITICAL, DtcDatabase.lookup("P0335").severity)
    }
}
