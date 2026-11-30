package com.diagyar.app

import com.diagyar.app.core.*
import org.junit.Assert.*
import org.junit.Test

class ObdCoreTest {
    @Test fun rpmCalculation() {
        val def = PidDefinitions.byPid(0x0C)!!
        // SAE J1979: ((A*256)+B)/4. 0x1AF8 = 6904 -> 1726.0 rpm exactly.
        // NOTE: figures like "3200 rpm for raw 0x1AF8" that appear in some
        // blog posts / briefs are arithmetically wrong for this formula;
        // 3200 rpm corresponds to raw 0x3200, asserted below.
        assertEquals(1726.0, def.formula(listOf(0x1A, 0xF8))!!, 0.001)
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
        assertEquals("1D4GP00R55B123456",
            ElmParser.parseVin("49 02 01 31 44 34 47 50 30 30 52 35 35 42 31 32 33 34 35 36"))
        // The previous fixture decoded to "IRKDYG12345678": 14 chars and
        // containing the forbidden letter I. Accepting it was the bug —
        // a VIN is exactly 17 valid characters or it is not a VIN.
        assertNull(ElmParser.parseVin("49 02 01 49 52 4B 44 59 47 31 32 33 34 35 36 37 38"))
    }
    @Test fun protocolParsing() {
        val p = ElmParser.parseProtocol("6")
        assertEquals("6", p?.first); assertTrue(p!!.second.contains("CAN"))
    }
    @Test fun unknownDtcIsNotInvented() {
        val info = DtcDatabase.lookup("P9999")
        assertEquals("توضیح معتبر این کد در پایگاه اطلاعاتی برنامه موجود نیست.", info.descriptionFa)
        assertEquals(DtcSeverity.CRITICAL, DtcDatabase.lookup("P0335").severity)
    }
}

class ObdSafetyTest {
    @Test fun malformedDtcResponseNeverCrashes() {
        assertEquals(emptyList<String>(), ElmParser.parseDtcs("GARBAGE !!!", 0x03))
        assertEquals(emptyList<String>(), ElmParser.parseDtcs("43", 0x03))
        assertEquals(emptyList<String>(), ElmParser.decodeDtcBytes(listOf(0x03)))
        assertEquals(emptyList<String>(), ElmParser.decodeDtcBytes(emptyList()))
        assertEquals(emptyList<String>(), ElmParser.parseDtcs("NO DATA", 0x07))
    }
    @Test fun invalidNumericValuesRejected() {
        assertFalse(ValueSafety.isValid(Double.NaN))
        assertFalse(ValueSafety.isValid(Double.POSITIVE_INFINITY))
        assertFalse(ValueSafety.isValid(null))
        val rpm = PidDefinitions.byPid(0x0C)!!
        assertNull(ValueSafety.sanitize(Double.NaN, rpm))
        assertNull(ValueSafety.sanitize(Double.POSITIVE_INFINITY, rpm))
        assertNull(ValueSafety.sanitize(999999.0, rpm))
        assertEquals(1500.0, ValueSafety.sanitize(1500.0, rpm)!!, 0.001)
    }
    @Test fun gaugeFractionAlwaysSafeForCompose() {
        assertEquals(0f, ValueSafety.fraction(Double.NaN, 0.0, 100.0), 0.0001f)
        assertEquals(0f, ValueSafety.fraction(Double.POSITIVE_INFINITY, 0.0, 100.0), 0.0001f)
        assertEquals(0f, ValueSafety.fraction(50.0, 100.0, 100.0), 0.0001f) // zero denominator
        assertEquals(1f, ValueSafety.fraction(500.0, 0.0, 100.0), 0.0001f)  // out of range clamped
        assertEquals(0f, ValueSafety.fraction(-5.0, 0.0, 100.0), 0.0001f)
        assertEquals(0.5f, ValueSafety.fraction(50.0, 0.0, 100.0), 0.0001f)
    }
    @Test fun unsupportedPidFormulaOnEmptyDataIsNull() {
        PidDefinitions.ALL.forEach { def -> assertNull(def.formula(emptyList())) }
    }
}
