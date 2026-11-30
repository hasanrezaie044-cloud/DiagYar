package com.diagyar.app

import com.diagyar.app.core.PidDefinitions
import com.diagyar.app.elm.Elm327Engine
import com.diagyar.app.elm.ElmTransport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

/** Scripted fake transport: exercises the real engine against simulated ECU behaviour (NOT hardware). */
private class FakeTransport(
    private val handler: (String) -> String,
    private val failOnCommandPrefix: String? = null
) : ElmTransport {
    private var lastCmd = ""
    override val displayName = "Fake"
    override suspend fun connect() = true
    override fun close() {}
    override suspend fun write(cmd: String) {
        lastCmd = cmd.uppercase()
        if (failOnCommandPrefix != null && lastCmd.startsWith(failOnCommandPrefix)) {
            throw IOException("Bluetooth socket disconnected (simulated)")
        }
    }
    override suspend fun readUntilPrompt(timeoutMs: Long): String = handler(lastCmd)
}

private fun healthyEcu(cmd: String): String = when {
    cmd == "ATZ" || cmd == "ATI" -> "ELM327 v1.5 SIM\r>"
    cmd.startsWith("AT") -> "OK\r>"
    cmd == "0100" -> "41 00 BE 3E B8 11\r>"
    cmd == "0120" -> "41 20 80 00 00 01\r>"
    cmd == "0140" -> "41 40 44 00 00 00\r>"
    cmd == "010C" -> "41 0C 1A F8\r>"
    cmd == "0105" -> "41 05 80\r>"
    cmd == "03" -> "43 03 00 01 71 00 00\r>"
    cmd == "07" -> "NO DATA\r>"
    cmd == "0A" -> "4A 00 00\r>"
    cmd.startsWith("02") -> "NO DATA\r>"
    cmd == "0900" -> "49 00 FE 3E B8 11\r>"
    cmd == "0902" -> "014\r0: 49 02 01 31 44 34\r1: 47 50 30 30 52 35\r2: 35 42 31 32 33 34\r3: 35 36\r>"
    else -> "NO DATA\r>"
}

class ElmEngineSimulationTest {
    @Test fun fullScanFlowAgainstSimulatedEcu() = runBlocking {
        val engine = Elm327Engine(FakeTransport(::healthyEcu))
        assertTrue(engine.connectAndInit())
        assertEquals(1726.0, engine.readPid(PidDefinitions.byPid(0x0C)!!)!!, 0.001)
        assertEquals(88.0, engine.readPid(PidDefinitions.byPid(0x05)!!)!!, 0.001)
        val stored = engine.readDtcs(0x03)
        assertTrue(stored is Elm327Engine.DtcReadResult.Codes)
        assertEquals(listOf("P0300", "P0171"), (stored as Elm327Engine.DtcReadResult.Codes).codes)
        assertEquals(Elm327Engine.DtcReadResult.NoData, engine.readDtcs(0x07))
        assertEquals(Elm327Engine.DtcReadResult.NoFaults, engine.readDtcs(0x0A))
        assertEquals("1D4GP00R55B123456", engine.readVin())
        engine.disconnect()
    }

    @Test fun vinUnsupportedByEcuDoesNotBreakScan() = runBlocking {
        val sent = mutableListOf<String>()
        val engine = Elm327Engine(FakeTransport({ cmd ->
            sent += cmd
            when {
                cmd == "0900" -> "49 00 80 00 00 00\r>" // bitmask: PID 02 NOT supported
                cmd == "0902" -> "NO DATA\r>"
                else -> healthyEcu(cmd)
            }
        }))
        assertNull(engine.readVin())
        assertTrue("VIN request is attempted even when capability reporting is unreliable", sent.contains("0902"))
        assertTrue(engine.readVinResult() is Elm327Engine.VinResult.Unsupported)
        // A missing VIN never invalidates the diagnostic scan itself.
        assertTrue(engine.readDtcs(0x03) is Elm327Engine.DtcReadResult.Codes)
        engine.disconnect()
    }

    @Test fun vinNoDataDoesNotBreakScan() = runBlocking {
        val engine = Elm327Engine(FakeTransport({ cmd ->
            if (cmd == "0900" || cmd == "0902") "NO DATA\r>" else healthyEcu(cmd)
        }))
        assertNull(engine.readVin())
        assertTrue(engine.readDtcs(0x03) is Elm327Engine.DtcReadResult.Codes)
        engine.disconnect()
    }

    @Test fun malformedEcuResponsesNeverThrow() = runBlocking {
        val engine = Elm327Engine(FakeTransport({ "GARBAGE ### \r\r>" }))
        val r = engine.readDtcs(0x03)
        assertTrue(r is Elm327Engine.DtcReadResult.Unsupported || r is Elm327Engine.DtcReadResult.Error)
        assertNull(engine.readPid(PidDefinitions.byPid(0x0C)!!))
        assertTrue(engine.readFreezeFrame().isEmpty())
        assertNull(engine.readVin())
    }

    @Test fun disconnectDuringScanReturnsErrorNotCrash() = runBlocking {
        val engine = Elm327Engine(FakeTransport(::healthyEcu, failOnCommandPrefix = "03"))
        val r = engine.readDtcs(0x03)
        assertTrue(r is Elm327Engine.DtcReadResult.Error)
        // Other operations still safely return null/empty instead of throwing.
        assertNull(engine.readPid(PidDefinitions.byPid(0x0D)!!))
    }

    @Test fun unsupportedPidReturnsNullWhileOthersWork() = runBlocking {
        val engine = Elm327Engine(FakeTransport({ cmd ->
            if (cmd == "015C") "NO DATA\r>" else healthyEcu(cmd)
        }))
        assertNull(engine.readPid(PidDefinitions.byPid(0x5C)!!))
        assertEquals(1726.0, engine.readPid(PidDefinitions.byPid(0x0C)!!)!!, 0.001)
    }
}

class CancellationPropagationTest {
    @Test fun readDtcsPropagatesCancellationInsteadOfSwallowing() {
        val hanging = object : ElmTransport {
            override val displayName = "Hang"
            override suspend fun connect() = true
            override fun close() {}
            override suspend fun write(cmd: String) {}
            override suspend fun readUntilPrompt(timeoutMs: Long): String {
                throw kotlinx.coroutines.CancellationException("simulated scope cancellation")
            }
        }
        val engine = Elm327Engine(hanging)
        var propagated = false
        try {
            runBlocking { engine.readDtcs(0x03) }
        } catch (e: kotlinx.coroutines.CancellationException) { propagated = true }
        assertTrue("CancellationException must propagate, not be converted to an error result", propagated)
    }
}
