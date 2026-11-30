package com.diagyar.app

import com.diagyar.app.core.DtcDatabase
import com.diagyar.app.core.DtcSeverity
import com.diagyar.app.core.ElmParser
import org.junit.Assert.*
import org.junit.Test

/**
 * VIN (Mode 09 PID 02) reconstruction + DTC database behaviour.
 * Every response below mirrors a format real ELM327 adapters produce.
 * Reference VIN "1D4GP00R55B123456" is the example used in ELM327
 * documentation; it is exactly 17 chars with no I/O/Q.
 */
class VinParserTest {
    private val vin = "1D4GP00R55B123456"

    @Test fun canMultiFrameNumberedWithSpacesAndLengthLine() {
        val raw = "014\r" +
            "0: 49 02 01 31 44 34\r" +
            "1: 47 50 30 30 52 35\r" +
            "2: 35 42 31 32 33 34\r" +
            "3: 35 36\r>"
        assertEquals(vin, ElmParser.parseVin(raw))
    }

    @Test fun canMultiFrameNumberedWithoutSpaces() {
        val raw = "0:490201314434\r1:475030305235\r2:354231323334\r3:3536\r>"
        assertEquals(vin, ElmParser.parseVin(raw))
    }

    @Test fun singleLineWithAndWithoutSpaces() {
        assertEquals(vin, ElmParser.parseVin(
            "49 02 01 31 44 34 47 50 30 30 52 35 35 42 31 32 33 34 35 36\r>"))
        assertEquals(vin, ElmParser.parseVin(
            "4902013144344750303052353542313233343536\r>"))
    }

    @Test fun legacyRepeated4902SequenceMessages() {
        val raw = "49 02 01 31 44 34 47 50\r" +
            "49 02 02 30 30 52 35 35\r" +
            "49 02 03 42 31 32 33 34\r" +
            "49 02 04 35 36\r>"
        assertEquals(vin, ElmParser.parseVin(raw))
    }

    @Test fun canHeadersAndIsoTpPciBytesAreStripped() {
        val raw = "7E8 10 14 49 02 01 31 44 34\r" +
            "7E8 21 47 50 30 30 52 35\r" +
            "7E8 22 35 42 31 32 33 34\r" +
            "7E8 23 35 36\r>"
        assertEquals(vin, ElmParser.parseVin(raw))
    }

    @Test fun echoAndSearchingNoiseAreIgnored() {
        val raw = "0902\rSEARCHING...\r014\r" +
            "0: 49 02 01 31 44 34\r1: 47 50 30 30 52 35\r" +
            "2: 35 42 31 32 33 34\r3: 35 36\r>"
        assertEquals(vin, ElmParser.parseVin(raw))
    }

    @Test fun missingFrameIsRejected() {
        val raw = "014\r0: 49 02 01 31 44 34\r1: 47 50 30 30 52 35\r3: 35 36\r>"
        assertNull(ElmParser.parseVin(raw))
    }

    @Test fun duplicatedFrameIsRejected() {
        val raw = "0:490201314434\r1:475030305235\r1:475030305235\r2:354231323334\r3:3536\r>"
        assertNull(ElmParser.parseVin(raw))
    }

    @Test fun framesNotStartingAtZeroAreRejected() {
        val raw = "1:475030305235\r2:354231323334\r3:3536\r>"
        assertNull(ElmParser.parseVin(raw))
    }

    @Test fun shortVinIsRejected() {
        // Only 16 VIN characters follow the header.
        assertNull(ElmParser.parseVin(
            "49 02 01 31 44 34 47 50 30 30 52 35 35 42 31 32 33 34 35\r>"))
    }

    @Test fun forbiddenVinCharactersAreRejected() {
        // 'I' (0x49) and 'Q' (0x51) can never appear in a real VIN.
        assertNull(ElmParser.parseVin(
            "49 02 01 49 44 34 47 50 30 30 52 35 35 42 31 32 33 34 35 36\r>"))
        assertNull(ElmParser.parseVin(
            "49 02 01 51 44 34 47 50 30 30 52 35 35 42 31 32 33 34 35 36\r>"))
    }

    @Test fun unsupportedAndMalformedResponsesAreRejected() {
        assertNull(ElmParser.parseVin("NO DATA\r>"))
        assertNull(ElmParser.parseVin(""))
        assertNull(ElmParser.parseVin("HELLO WORLD\r>"))
        assertNull(ElmParser.parseVin("49 02\r>"))
        assertNull(ElmParser.parseVin("CAN ERROR\r>"))
    }

    @Test fun twoEcusAgreeingOnOneVinIsAccepted() {
        val line = "49 02 01 31 44 34 47 50 30 30 52 35 35 42 31 32 33 34 35 36"
        assertEquals(vin, ElmParser.parseVin("$line\r$line\r>"))
    }

    @Test fun conflictingEcuAnswersAreRejected() {
        val a = "49 02 01 31 44 34 47 50 30 30 52 35 35 42 31 32 33 34 35 36"
        val b = "49 02 01 57 50 30 5A 5A 5A 39 39 5A 53 33 39 32 31 32 34 35" // WP0ZZZ99ZS3921245
        assertNull(ElmParser.parseVin("$a\r$b\r>"))
    }

    @Test fun vinValidationRules() {
        assertTrue(ElmParser.isValidVin(vin))
        assertFalse(ElmParser.isValidVin("1D4GP00R55B12345"))   // 16 chars
        assertFalse(ElmParser.isValidVin("1D4GP00R55B1234567")) // 18 chars
        assertFalse(ElmParser.isValidVin("ID4GP00R55B123456"))  // I
        assertFalse(ElmParser.isValidVin("OD4GP00R55B123456"))  // O
        assertFalse(ElmParser.isValidVin("QD4GP00R55B123456"))  // Q
        assertFalse(ElmParser.isValidVin("1d4gp00r55b123456"))  // lowercase
        assertFalse(ElmParser.isValidVin(null))
        assertFalse(ElmParser.isValidVin(""))
    }

    @Test fun mode09SupportCheck() {
        // 0xFE = 1111 1110: PID 02 bit (0x40) set. (0xBE would NOT have it.)
        assertEquals(true, ElmParser.mode09PidSupported("49 00 FE 3E B8 11\r>", 0x02))
        // 0x80: only PID 01 supported.
        assertEquals(false, ElmParser.mode09PidSupported("49 00 80 00 00 00\r>", 0x02))
        // Inconclusive answers must read as "unknown", never as "unsupported".
        assertNull(ElmParser.mode09PidSupported("NO DATA\r>", 0x02))
        assertNull(ElmParser.mode09PidSupported("", 0x02))
        assertNull(ElmParser.mode09PidSupported("GARBAGE\r>", 0x02))
    }
}

class DtcDecodingTest {
    @Test fun allFamiliesDecode() {
        assertEquals(listOf("P0104"), ElmParser.decodeDtcBytes(listOf(0x01, 0x04)))
        assertEquals(listOf("C0305"), ElmParser.decodeDtcBytes(listOf(0x43, 0x05)))
        assertEquals(listOf("B0100"), ElmParser.decodeDtcBytes(listOf(0x81, 0x00)))
        assertEquals(listOf("U0100"), ElmParser.decodeDtcBytes(listOf(0xC1, 0x00)))
    }

    @Test fun duplicatesAndPaddingAreCollapsed() {
        assertEquals(listOf("P0104"), ElmParser.decodeDtcBytes(listOf(0x01, 0x04, 0x01, 0x04)))
        assertEquals(emptyList<String>(), ElmParser.decodeDtcBytes(listOf(0x00, 0x00)))
    }

    @Test fun storedPendingPermanentCategoriesParse() {
        assertEquals(listOf("P0104"), ElmParser.parseDtcs("43 01 04", 0x03)) // stored
        assertEquals(listOf("P0104"), ElmParser.parseDtcs("47 01 04", 0x07)) // pending
        assertEquals(listOf("P0104"), ElmParser.parseDtcs("4A 01 04", 0x0A)) // permanent
        assertEquals(emptyList<String>(), ElmParser.parseDtcs("43 00 00", 0x03))
    }
}

class DtcDatabaseTest {
    @Test fun normalizationAcceptsHarmlessFormatting() {
        assertEquals("P0104", DtcDatabase.normalizeCode("P0104"))
        assertEquals("P0104", DtcDatabase.normalizeCode("p0104"))
        assertEquals("P0104", DtcDatabase.normalizeCode("P0 104"))
        assertEquals("P0104", DtcDatabase.normalizeCode("P0.104"))
        assertEquals("P0104", DtcDatabase.normalizeCode("  P0104  "))
    }

    @Test fun normalizationNeverInventsDigits() {
        // "P104" is incomplete/ambiguous; it must NOT become "P0104".
        assertNull(DtcDatabase.normalizeCode("P104"))
        assertNull(DtcDatabase.normalizeCode("P.104"))
        assertNull(DtcDatabase.normalizeCode("P010"))
        assertNull(DtcDatabase.normalizeCode("P01045"))
        assertNull(DtcDatabase.normalizeCode("X0104"))
        assertNull(DtcDatabase.normalizeCode(null))
        assertNull(DtcDatabase.normalizeCode(""))
    }

    @Test fun p0104HasExactShortPersianExplanation() {
        val info = DtcDatabase.lookup("P0104")
        assertEquals("P0104", info.code)
        assertEquals("اختلال متناوب در مدار سنسور جریان هوای ورودی (MAF)", info.titleFa)
        assertEquals("سیگنال سنسور MAF گاهی قطع یا ناپایدار می‌شود.", info.descriptionFa)
        assertEquals(listOf("سوکت یا سیم‌کشی MAF", "آلودگی یا خرابی سنسور"), info.causesFa)
        assertEquals(listOf("سوکت و سیم‌های MAF را بررسی کنید"), info.stepsFa)
        // The same entry is reached through harmless formatting differences.
        assertEquals("P0104", DtcDatabase.lookup("p0104").code)
        assertEquals("P0104", DtcDatabase.lookup("P0.104").code)
        assertEquals("P0104", DtcDatabase.lookup("P0 104").code)
    }

    @Test fun unknownCodeGetsHonestFallbackAndKeepsOriginal() {
        val info = DtcDatabase.lookup("P0999") // well-formed but not in DB
        assertEquals("توضیح معتبر این کد در پایگاه اطلاعاتی برنامه موجود نیست.", info.descriptionFa)
        assertEquals("P0999", info.code)
        assertEquals(DtcSeverity.LOW, info.severity) // presence alone is not an emergency
    }

    @Test fun malformedCodeIsNotSilentlyRepaired() {
        val info = DtcDatabase.lookup("P104")
        assertEquals("P104", info.code) // original preserved verbatim
        assertEquals("توضیح معتبر این کد در پایگاه اطلاعاتی برنامه موجود نیست.", info.descriptionFa)
        assertFalse(DtcDatabase.isWellFormed("P104"))
        assertTrue(DtcDatabase.isWellFormed("P0104"))
    }

    @Test fun verifiedPriorityCodesArePresent() {
        val expected = listOf(
            "P0101", "P0102", "P0103", "P0104", "P0105", "P0106", "P0107", "P0108", "P0109",
            "P0110", "P0111", "P0112", "P0113", "P0114", "P0115", "P0116", "P0117", "P0118", "P0119",
            "P0120", "P0121", "P0122", "P0123", "P0124",
            "P0130", "P0131", "P0132", "P0133", "P0134", "P0135", "P0136", "P0137", "P0138",
            "P0139", "P0140", "P0141",
            "P0170", "P0171", "P0172", "P0173", "P0174", "P0175",
            "P0200", "P0201", "P0202", "P0203", "P0204",
            "P0300", "P0301", "P0302", "P0303", "P0304",
            "P0325", "P0335", "P0340", "P0400", "P0401", "P0402", "P0420", "P0430",
            "P0440", "P0442", "P0443", "P0455", "P0500", "P0505",
            "P0560", "P0562", "P0600", "P0606", "P0700"
        )
        val known = DtcDatabase.knownCodes()
        expected.forEach { assertTrue("missing verified definition: $it", it in known) }
        assertEquals(74, known.size) // 23 curated + 51 verified generic additions
        // Every registered key is itself a well-formed canonical code.
        known.forEach { assertEquals(it, DtcDatabase.normalizeCode(it)) }
    }
}
