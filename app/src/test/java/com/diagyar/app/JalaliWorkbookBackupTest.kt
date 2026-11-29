package com.diagyar.app

import com.diagyar.app.core.FaultLogic
import com.diagyar.app.core.FaultRecord
import com.diagyar.app.core.FaultStatus
import com.diagyar.app.core.JalaliDate
import com.diagyar.app.data.BackupFile
import com.diagyar.app.data.BackupFault
import com.diagyar.app.data.BackupLogic
import com.diagyar.app.data.BackupNote
import com.diagyar.app.data.BackupSession
import com.diagyar.app.data.BackupVehicle
import com.diagyar.app.core.DtcReference
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.util.TimeZone

class JalaliDateTest {
    private val tehran = TimeZone.getTimeZone("Asia/Tehran")
    private val utc = TimeZone.getTimeZone("UTC")

    private fun epochUtc(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0): Long {
        val c = java.util.Calendar.getInstance(utc)
        c.set(y, m - 1, d, h, min, 0); c.set(java.util.Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    @Test fun knownGregorianToJalaliDates() {
        // Nowruz anchors: 1403/01/01 = 2024-03-20, 1404/01/01 = 2025-03-21 (1403 is leap).
        assertEquals(Triple(1403, 1, 1), JalaliDate.fromGregorian(2024, 3, 20))
        assertEquals(Triple(1404, 1, 1), JalaliDate.fromGregorian(2025, 3, 21))
        // Unix epoch: 1970-01-01 = 1348/10/11.
        assertEquals(Triple(1348, 10, 11), JalaliDate.fromGregorian(1970, 1, 1))
        // The project's reference example: 2026-11-29 = 1405/09/08.
        assertEquals(Triple(1405, 9, 8), JalaliDate.fromGregorian(2026, 11, 29))
        // Leap Esfand: 1403 has 30 days of Esfand; its last day is 2025-03-20.
        assertTrue(JalaliDate.isLeapYear(1403))
        assertFalse(JalaliDate.isLeapYear(1404))
        assertEquals(Triple(1403, 12, 30), JalaliDate.fromGregorian(2025, 3, 20))
    }

    @Test fun formattingUsesPersianDigitsAnd24HourClock() {
        val t = epochUtc(2026, 11, 29, 10, 5) // 13:35 in Tehran (UTC+3:30)
        assertEquals("۱۴۰۵/۰۹/۰۸", JalaliDate.formatDate(t, tehran))
        assertEquals("۱۳:۳۵", JalaliDate.formatTime(t, tehran))
        assertEquals("۱۴۰۵/۰۹/۰۸ - ۱۳:۳۵", JalaliDate.formatDateTime(t, tehran))
        // 24-hour clock: 23:07 stays 23:07, never 11:07 PM.
        val night = epochUtc(2026, 11, 29, 19, 37)
        assertEquals("۲۳:۰۷", JalaliDate.formatTime(night, tehran))
    }

    @Test fun timezoneChangesTheLocalDate() {
        // 2026-11-28 22:00 UTC is already 2026-11-29 01:30 in Tehran.
        val t = epochUtc(2026, 11, 28, 22, 0)
        assertEquals("۱۴۰۵/۰۹/۰۷", JalaliDate.formatDate(t, utc))
        assertEquals("۱۴۰۵/۰۹/۰۸", JalaliDate.formatDate(t, tehran))
    }

    @Test fun chronologicalOrderFollowsEpochNotString() {
        val a = epochUtc(2026, 11, 29, 8, 0)
        val b = epochUtc(2026, 11, 29, 9, 0)
        val sorted = listOf(b, a).sorted()
        assertEquals(listOf(a, b), sorted)
        assertTrue(JalaliDate.formatDateTime(a, tehran) < JalaliDate.formatDateTime(b, tehran))
    }
}

class FaultLogicTest {
    private fun rec(
        id: Long, code: String, status: FaultStatus, seen: Long,
        category: String = "STORED", prev: Long? = null
    ) = FaultRecord(id, "veh-1", code, status, category, seen, seen, prevFaultId = prev)

    @Test fun newFaultIsCreatedActive() {
        val out = FaultLogic.reconcile("veh-1", emptyList(), mapOf("P0104" to "STORED"), 1000) { 0L }
        assertEquals(1, out.size)
        assertEquals(FaultStatus.ACTIVE, out[0].status)
        assertEquals("P0104", out[0].code)
        assertNull(out[0].prevFaultId)
    }

    @Test fun stillPresentFaultOnlyRefreshesLastSeen() {
        val existing = listOf(rec(7, "P0104", FaultStatus.ACTIVE, 500))
        val out = FaultLogic.reconcile("veh-1", existing, mapOf("P0104" to "STORED"), 2000) { 0L }
        assertEquals(1, out.size)
        assertEquals(7L, out[0].id)
        assertEquals(2000L, out[0].lastSeenAt)
        assertEquals(500L, out[0].firstSeenAt) // occurrence identity preserved
    }

    @Test fun disappearingFaultIsNeverAutoRepaired() {
        val existing = listOf(rec(7, "P0104", FaultStatus.ACTIVE, 500))
        val out = FaultLogic.reconcile("veh-1", existing, emptyMap(), 2000) { 0L }
        assertTrue(out.isEmpty()) // no status change at all
    }

    @Test fun reportedRepairIsVerifiedByLaterCleanScan() {
        val existing = listOf(rec(7, "P0104", FaultStatus.REPAIR_REPORTED, 500))
        val out = FaultLogic.reconcile("veh-1", existing, emptyMap(), 2000) { 0L }
        assertEquals(1, out.size)
        assertEquals(FaultStatus.REPAIR_VERIFIED, out[0].status)
    }

    @Test fun reappearingFaultCreatesNewLinkedOccurrence() {
        val existing = listOf(rec(7, "P0104", FaultStatus.CLEARED, 500))
        val out = FaultLogic.reconcile("veh-1", existing, mapOf("P0104" to "STORED"), 2000) { 0L }
        assertEquals(1, out.size)
        assertEquals(FaultStatus.REAPPEARED, out[0].status)
        assertEquals(7L, out[0].prevFaultId)
        assertEquals(2000L, out[0].firstSeenAt) // a NEW occurrence
    }

    @Test fun verifiedRepairThatReturnsAlsoReappears() {
        val existing = listOf(rec(9, "P0420", FaultStatus.REPAIR_VERIFIED, 500))
        val out = FaultLogic.reconcile("veh-1", existing, mapOf("P0420" to "STORED"), 3000) { 0L }
        assertEquals(FaultStatus.REAPPEARED, out.single().status)
        assertEquals(9L, out.single().prevFaultId)
    }

    @Test fun clearMarksStoredAndPendingButNotPermanent() {
        val existing = listOf(
            rec(1, "P0104", FaultStatus.ACTIVE, 500, "STORED"),
            rec(2, "P0171", FaultStatus.PENDING, 500, "PENDING"),
            rec(3, "P0420", FaultStatus.PERMANENT, 500, "PERMANENT")
        )
        val out = FaultLogic.markCleared(existing, 900)
        assertEquals(setOf(1L, 2L), out.map { it.id }.toSet())
        assertTrue(out.all { it.status == FaultStatus.CLEARED && it.clearedAt == 900L })
    }

    @Test fun categoriesMapToStatuses() {
        val out = FaultLogic.reconcile(
            "veh-1", emptyList(),
            mapOf("P0300" to "STORED", "P0171" to "PENDING", "P0420" to "PERMANENT"), 100) { 0L }
        val byCode = out.associateBy { it.code }
        assertEquals(FaultStatus.ACTIVE, byCode["P0300"]!!.status)
        assertEquals(FaultStatus.PENDING, byCode["P0171"]!!.status)
        assertEquals(FaultStatus.PERMANENT, byCode["P0420"]!!.status)
    }
}

class BackupLogicTest {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    private fun sampleBackup() = BackupFile(
        formatVersion = 1, dbSchemaVersion = 2, appVersion = "1.3.0", createdAtMs = 5000,
        vehicles = listOf(
            BackupVehicle("v1", "1D4GP00R55B123456", "ECU", "tara-v1-mt", "ایران‌خودرو", "تارا", "V1", "1402", "TU5P", "دستی", null, null, 1000, 2000),
            BackupVehicle("v2", null, "NONE", null, null, "پارس", null, null, null, null, "پارس بابا", null, 1500, 2500)
        ),
        sessions = listOf(BackupSession(1, "tara-v1-mt", "v1", "تارا", 2000, "ELM327", "CAN", "1D4GP00R55B123456", "P0104", "", "", false, "")),
        faults = listOf(
            BackupFault(1, "v1", "P0104", "CLEARED", "STORED", 2000, 2100, clearedAt = 2100),
            BackupFault(2, "v1", "P0104", "REAPPEARED", "STORED", 3000, 3100, prevFaultId = 1)
        ),
        notes = listOf(BackupNote(1, "v1", 1, "REPAIR", "سوکت تمیز شد", 2200)),
        recordings = emptyList()
    )

    @Test fun jsonRoundTripPreservesEverything() {
        val b = sampleBackup()
        val text = json.encodeToString(b)
        val back = json.decodeFromString<BackupFile>(text)
        assertEquals(b, back)
        assertTrue(BackupLogic.validate(back).isEmpty())
    }

    @Test fun validationRejectsBrokenBackups() {
        val good = sampleBackup()
        assertTrue(BackupLogic.validate(good.copy(formatVersion = 99)).isNotEmpty()) // future format
        assertTrue(BackupLogic.validate(good.copy(vehicles = good.vehicles + good.vehicles[0])).isNotEmpty()) // dup id+VIN
        assertTrue(BackupLogic.validate(good.copy(
            faults = listOf(BackupFault(5, "ghost", "P0104", "ACTIVE", "STORED", 1, 1)))).isNotEmpty()) // broken ref
        assertTrue(BackupLogic.validate(good.copy(
            faults = listOf(BackupFault(5, "v1", "P104", "ACTIVE", "STORED", 1, 1)))).isNotEmpty()) // malformed code
        assertTrue(BackupLogic.validate(good.copy(
            vehicles = listOf(BackupVehicle("vx", "IRKDYG12345678", "ECU", null, null, null, null, null, null, null, null, null, 1, 1)))).isNotEmpty()) // invalid VIN
    }

    @Test fun mergeNeverDuplicatesVehiclesSessionsOrFaults() {
        val existing = sampleBackup()
        val incoming = sampleBackup()
        var n = 0
        val plan = BackupLogic.planMerge(existing, incoming) { "fresh-${n++}" }
        assertTrue(plan.vehicles.isEmpty())          // same VINs/IDs already exist
        assertTrue(plan.sessions.isEmpty())          // natural-key duplicates
        assertTrue(plan.faults.isEmpty())
        assertTrue(plan.notes.isEmpty())
        assertEquals("v1", plan.vehicleIdMap["v1"])  // identity mapping kept
    }

    @Test fun mergeRemapsCollidingVehicleIdsAndChildren() {
        val existing = sampleBackup()
        val incoming = sampleBackup().copy(
            vehicles = listOf(BackupVehicle("v1", "WP0ZZZ99ZS3921245", "ECU", null, null, "دنا", null, null, null, null, null, null, 100, 200)),
            sessions = listOf(BackupSession(9, "x", "v1", "دنا", 5000, "ELM327", "CAN", "WP0ZZZ99ZS3921245", "P0300", "", "", false, "")),
            faults = listOf(BackupFault(1, "v1", "P0300", "ACTIVE", "STORED", 5000, 5000)),
            notes = listOf(BackupNote(1, "v1", 1, "NOTE", "سلام", 5100))
        )
        val plan = BackupLogic.planMerge(existing, incoming) { "fresh-uuid" }
        assertEquals("fresh-uuid", plan.vehicleIdMap["v1"]) // ID collided, VIN differs
        assertEquals(1, plan.vehicles.size)
        assertEquals("fresh-uuid", plan.sessions.single().garageVehicleId)
        assertEquals("fresh-uuid", plan.faults.single().vehicleId)
        // Fault ID 1 collided with an existing fault -> reassigned, notes follow.
        assertNotEquals(1L, plan.faults.single().id)
        assertEquals(plan.faults.single().id, plan.notes.single().faultId)
    }

    @Test fun mergeMatchesVehicleByVinEvenWithDifferentId() {
        val existing = sampleBackup()
        val incomingVehicle = BackupVehicle("other-id", "1D4GP00R55B123456", "ECU", null, null, null, null, null, null, null, null, null, 100, 200)
        val incoming = sampleBackup().copy(
            vehicles = listOf(incomingVehicle),
            sessions = listOf(BackupSession(9, "x", "other-id", "تارا", 9000, "ELM327", "CAN", null, "P0500", "", "", false, "")),
            faults = emptyList(), notes = emptyList()
        )
        val plan = BackupLogic.planMerge(existing, incoming) { "unused" }
        assertTrue(plan.vehicles.isEmpty()) // matched by VIN -> no new vehicle
        assertEquals("v1", plan.sessions.single().garageVehicleId) // child remapped
    }

    @Test fun replacePlanTakesBackupVerbatim() {
        val b = sampleBackup()
        val plan = BackupLogic.planReplace(b)
        assertEquals(b.vehicles, plan.vehicles)
        assertEquals(b.faults, plan.faults)
    }
}

class DtcReferenceTest {
    @Test fun parsesTsvAndNormalizesLookup() {
        DtcReference.install(DtcReference.parse("P0104\tMass or Volume Air Flow Circuit Intermittent\nBADLINE\nU0100\tLost Communication With ECM/PCM\n"))
        assertEquals(2, DtcReference.size)
        assertEquals("Mass or Volume Air Flow Circuit Intermittent", DtcReference.titleFor("P0104"))
        assertEquals("Mass or Volume Air Flow Circuit Intermittent", DtcReference.titleFor("p0104"))
        assertEquals("Lost Communication With ECM/PCM", DtcReference.titleFor("U0100"))
        assertNull(DtcReference.titleFor("P104")) // malformed stays malformed
        assertNull(DtcReference.titleFor("P9999"))
    }
}
