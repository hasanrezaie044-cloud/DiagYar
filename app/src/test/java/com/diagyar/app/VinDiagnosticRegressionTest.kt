package com.diagyar.app

import com.diagyar.app.core.*
import com.diagyar.app.elm.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.Locale

class VinDiagnosticRegressionTest {
    private val vin = "1D4GP00R55B123456"
    private fun frames(id: String) = "$id 10 14 49 02 01 31 44 34\r$id 21 47 50 30 30 52 35\r$id 22 35 42 31 32 33 34\r$id 23 35 36 00 00 00 00 00\r>"
    @Test fun isoTp11And29Bit() {
        assertEquals(vin, ElmParser.parseVin(frames("7E8")))
        assertEquals(vin, ElmParser.parseVin(frames("18DAF110")))
        assertEquals(vin, ElmParser.parseVin(frames("7E8").replace("7E8 ", "7E8 8 ")))
    }
    @Test fun missingOrDuplicatedCanSequenceRejected() {
        assertNull(ElmParser.parseVin(frames("7E8").replace("7E8 22", "7E8 23")))
        assertNull(ElmParser.parseVin(frames("7E8").replace("7E8 21", "7E8 22")))
    }
    @Test fun legacySequenceGapRejected() {
        assertNull(ElmParser.parseVin("49 02 01 31 44 34 47 50\r49 02 03 30 30 52 35 35\r49 02 04 42 31 32 33 34\r49 02 05 35 36\r>"))
    }
    @Test fun localeDoesNotCorruptCodesAndOldRecordsStillResolve() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale("fa", "IR"))
            assertEquals(listOf("P0203", "P0303"), ElmParser.decodeDtcBytes(listOf(2,3,3,3)))
            assertEquals("P0203", DtcDatabase.normalizeCode("P۰203"))
            assertTrue(DtcDatabase.hasPersian("P۰203"))
            assertNotNull(DtcGuidanceDatabase.lookup("P۰203"))
            assertNotNull(DtcGuidanceDatabase.lookup("P0303"))
            assertNull(DtcGuidanceDatabase.lookup("P1999"))
        } finally { Locale.setDefault(previous) }
    }
    @Test fun repairNotVerifiedByPartialScanAndOldDigitsMatch() {
        val existing = FaultRecord(1,"v","P۰203",FaultStatus.REPAIR_REPORTED,"STORED",1,2,repairAt=2)
        assertTrue(FaultLogic.reconcile("v", listOf(existing), emptyMap(), 3, false) { 0 }.isEmpty())
        assertTrue(FaultLogic.reconcile("v", listOf(existing), mapOf("P0203" to "STORED"), 3) { 0 }.none { it.status == FaultStatus.REPAIR_VERIFIED })
    }
    private class Fake(val response: (String) -> String) : ElmTransport {
        var cmd = ""; val sent = mutableListOf<String>()
        override val displayName = "simulated"
        override suspend fun connect() = true
        override suspend fun write(cmd: String) { this.cmd = cmd; sent.add(cmd) }
        override suspend fun readUntilPrompt(timeoutMs: Long) = response(cmd)
        override fun close() {}
    }
    @Test fun retriesOnlyIncompleteAndCachesSuccessForConnection() = runBlocking {
        var n = 0
        val t = Fake { if (++n == 1) "49020131\r>" else frames("7E8") }
        val engine = Elm327Engine(t)
        assertEquals(vin, engine.readVin())
        assertEquals(vin, engine.readVin())
        assertEquals(listOf("0902", "0902"), t.sent)
        engine.disconnect()
    }
    @Test fun distinguishesNoDataUnsupportedTimeoutAndAdapterFailure() = runBlocking {
        val u = Elm327Engine(Fake { if (it == "0900") "49 00 80 00 00 00>" else "NO DATA>" })
        assertTrue(u.readVinResult() is Elm327Engine.VinResult.Unsupported)
        val no = Elm327Engine(Fake { "NO DATA>" })
        assertTrue(no.readVinResult() is Elm327Engine.VinResult.NoResponse)
        val timeout = Elm327Engine(Fake { throw IOException("No ELM prompt (timeout)") })
        assertTrue(timeout.readVinResult() is Elm327Engine.VinResult.Timeout)
        val error = Elm327Engine(Fake { throw IOException("Socket disconnected") })
        assertTrue(error.readVinResult() is Elm327Engine.VinResult.AdapterFailure)
        val incomplete = Elm327Engine(Fake { "49020131>" })
        assertTrue(incomplete.readVinResult() is Elm327Engine.VinResult.Incomplete)
        val invalid = Elm327Engine(Fake { "4902014944344750303052353542313233343536>" })
        assertTrue(invalid.readVinResult() is Elm327Engine.VinResult.Invalid)
    }
}
