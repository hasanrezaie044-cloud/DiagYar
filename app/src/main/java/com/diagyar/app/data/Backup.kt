package com.diagyar.app.data

import com.diagyar.app.core.DtcDatabase
import com.diagyar.app.core.ElmParser
import com.diagyar.app.core.FaultStatus
import kotlinx.serialization.Serializable

/**
 * DiagYar backup format v1 — a complete, offline, restorable snapshot of
 * all user-generated data. No secrets, credentials, signing material or
 * Bluetooth state are ever included. Timestamps are UTC epoch millis.
 */
@Serializable
data class BackupVehicle(
    val id: String, val vin: String? = null, val vinSource: String,
    val catalogProfileId: String? = null, val manufacturerFa: String? = null,
    val modelFa: String? = null, val trimFa: String? = null,
    val yearText: String? = null, val engineText: String? = null,
    val transmissionText: String? = null, val nickname: String? = null,
    val notes: String? = null, val firstSeenAt: Long, val lastSeenAt: Long
)

@Serializable
data class BackupSession(
    val id: Long, val vehicleId: String, val garageVehicleId: String? = null,
    val vehicleLabel: String, val startedAt: Long, val adapterName: String,
    val protocol: String, val vin: String? = null, val storedDtcs: String,
    val pendingDtcs: String, val permanentDtcs: String, val isDemo: Boolean,
    val snapshotJson: String
)

@Serializable
data class BackupFault(
    val id: Long, val vehicleId: String, val code: String, val status: String,
    val category: String, val firstSeenAt: Long, val lastSeenAt: Long,
    val clearedAt: Long? = null, val repairAt: Long? = null,
    val repairDesc: String? = null, val parts: String? = null,
    val prevFaultId: Long? = null
)

@Serializable
data class BackupNote(
    val id: Long, val vehicleId: String, val faultId: Long? = null,
    val kind: String, val text: String, val atMs: Long
)

@Serializable
data class BackupRecording(
    val id: Long, val sessionLabel: String, val startedAt: Long,
    val pidName: String, val valuesCsv: String, val isDemo: Boolean
)

@Serializable
data class BackupPreferences(
    val manualVin: String? = null, val selectedVehicleId: String? = null,
    val darkTheme: Boolean = false, val demoMode: Boolean = false,
    val pollIntervalMs: Long = 300L
)

@Serializable
data class BackupFile(
    val formatVersion: Int,
    val dbSchemaVersion: Int,
    val appVersion: String,
    val createdAtMs: Long,
    val vehicles: List<BackupVehicle> = emptyList(),
    val sessions: List<BackupSession> = emptyList(),
    val faults: List<BackupFault> = emptyList(),
    val notes: List<BackupNote> = emptyList(),
    val recordings: List<BackupRecording> = emptyList(),
    val preferences: BackupPreferences = BackupPreferences()
)

enum class RestoreMode { MERGE, REPLACE }

object BackupLogic {
    const val FORMAT_VERSION = 1
    const val DB_SCHEMA_VERSION = 2

    /**
     * Structural validation of a parsed backup. Returns a list of problems
     * (empty = valid). Anything suspicious is rejected wholesale — a
     * restore is never applied partially on top of a broken file.
     */
    fun validate(b: BackupFile): List<String> {
        val errors = mutableListOf<String>()
        if (b.formatVersion > FORMAT_VERSION)
            errors.add("نسخه قالب پشتیبان (${b.formatVersion}) جدیدتر از نسخه پشتیبانی‌شده برنامه است")
        if (b.formatVersion < 1) errors.add("نسخه قالب پشتیبان نامعتبر است")
        if (b.createdAtMs <= 0) errors.add("زمان ساخت پشتیبان نامعتبر است")

        val vehicleIds = b.vehicles.map { it.id }
        if (vehicleIds.size != vehicleIds.distinct().size) errors.add("شناسه تکراری در فهرست خودروها وجود دارد")
        val vins = b.vehicles.mapNotNull { it.vin }
        if (vins.size != vins.distinct().size) errors.add("VIN تکراری در فهرست خودروها وجود دارد")
        for (v in b.vehicles) {
            if (v.id.isBlank()) errors.add("خودرویی بدون شناسه وجود دارد")
            if (v.vinSource !in listOf("ECU", "MANUAL", "NONE")) errors.add("منبع VIN نامعتبر برای خودرو ${v.id}")
            if (v.vin != null && !ElmParser.isValidVin(v.vin)) errors.add("VIN نامعتبر برای خودرو ${v.id}")
            if (v.firstSeenAt <= 0 || v.lastSeenAt < v.firstSeenAt) errors.add("زمان‌بندی نامعتبر برای خودرو ${v.id}")
        }
        val vehicleIdSet = vehicleIds.toSet()
        val faultIds = b.faults.map { it.id }.toSet()
        for (f in b.faults) {
            if (f.vehicleId !in vehicleIdSet) errors.add("خطای ${f.code} به خودروی ناموجود ارجاع می‌دهد")
            if (DtcDatabase.normalizeCode(f.code) == null) errors.add("کد خطای نامعتبر در پشتیبان: ${f.code}")
            if (runCatching { FaultStatus.valueOf(f.status) }.isFailure) errors.add("وضعیت خطای نامعتبر: ${f.status}")
            if (f.prevFaultId != null && f.prevFaultId !in faultIds) errors.add("ارجاع سابقه خطای ${f.code} خراب است")
        }
        for (n in b.notes) {
            if (n.vehicleId !in vehicleIdSet) errors.add("یادداشتی به خودروی ناموجود ارجاع می‌دهد")
            if (n.kind !in listOf("NOTE", "REPAIR")) errors.add("نوع یادداشت نامعتبر: ${n.kind}")
            if (n.faultId != null && n.faultId !in faultIds) errors.add("یادداشت به خطای ناموجود ارجاع می‌دهد")
        }
        for (s in b.sessions) {
            if (s.garageVehicleId != null && s.garageVehicleId !in vehicleIdSet)
                errors.add("جلسه‌ای به خودروی ناموجود ارجاع می‌دهد")
        }
        return errors
    }

    /** Rows to insert for a restore, with all IDs resolved against the target. */
    data class ImportPlan(
        val vehicles: List<BackupVehicle>,
        val sessions: List<BackupSession>,
        val faults: List<BackupFault>,
        val notes: List<BackupNote>,
        val recordings: List<BackupRecording>,
        val vehicleIdMap: Map<String, String>
    )

    /** Replace: take the backup verbatim (caller wipes the target first). */
    fun planReplace(incoming: BackupFile): ImportPlan = ImportPlan(
        incoming.vehicles, incoming.sessions, incoming.faults, incoming.notes,
        incoming.recordings, incoming.vehicles.associate { it.id to it.id }
    )

    /**
     * Merge: never duplicates and never overwrites existing records.
     * - Vehicles match by VIN first; an incoming ID colliding with a
     *   different existing vehicle gets a fresh ID (all children remapped).
     * - Sessions/faults/notes/recordings are deduplicated by natural keys.
     */
    fun planMerge(existing: BackupFile, incoming: BackupFile, newId: () -> String): ImportPlan {
        val vehicleIdMap = mutableMapOf<String, String>()
        val vehiclesToAdd = mutableListOf<BackupVehicle>()
        val existingByVin = existing.vehicles.filter { it.vin != null }.associateBy { it.vin }
        val existingIds = existing.vehicles.map { it.id }.toMutableSet()

        for (v in incoming.vehicles) {
            val vinMatch = v.vin?.let { existingByVin[it] }
            val sameId = existing.vehicles.firstOrNull { it.id == v.id }
            when {
                vinMatch != null -> vehicleIdMap[v.id] = vinMatch.id // same vehicle: keep existing row
                sameId != null && sameId.vin == v.vin -> vehicleIdMap[v.id] = v.id // exact duplicate: skip
                v.id in existingIds -> { // ID collision with a different vehicle
                    val fresh = newId()
                    vehicleIdMap[v.id] = fresh
                    existingIds.add(fresh)
                    vehiclesToAdd.add(v.copy(id = fresh))
                }
                else -> {
                    vehicleIdMap[v.id] = v.id
                    existingIds.add(v.id)
                    vehiclesToAdd.add(v)
                }
            }
        }
        fun mapped(id: String): String = vehicleIdMap[id] ?: id

        val sessionKeys = existing.sessions.map {
            Triple(it.garageVehicleId, it.startedAt, it.storedDtcs + "|" + it.pendingDtcs + "|" + it.permanentDtcs)
        }.toSet()
        val sessionsToAdd = incoming.sessions
            .map { it.copy(garageVehicleId = it.garageVehicleId?.let(::mapped)) }
            .filter { Triple(it.garageVehicleId, it.startedAt, it.storedDtcs + "|" + it.pendingDtcs + "|" + it.permanentDtcs) !in sessionKeys }

        val faultKeys = existing.faults.map { Triple(it.vehicleId, it.code, it.firstSeenAt) }.toSet()
        var nextFaultId = (existing.faults.maxOfOrNull { it.id } ?: 0L) + 1
        val faultIdMap = mutableMapOf<Long, Long>()
        val faultsToAdd = mutableListOf<BackupFault>()
        for (f in incoming.faults.sortedBy { it.firstSeenAt }) {
            val mappedVehicle = mapped(f.vehicleId)
            if (Triple(mappedVehicle, f.code, f.firstSeenAt) in faultKeys) {
                faultIdMap[f.id] = existing.faults.first {
                    it.vehicleId == mappedVehicle && it.code == f.code && it.firstSeenAt == f.firstSeenAt
                }.id
                continue
            }
            val collides = existing.faults.any { it.id == f.id } || faultsToAdd.any { it.id == f.id }
            val newFaultId = if (collides) nextFaultId++ else f.id
            if (newFaultId >= nextFaultId) nextFaultId = newFaultId + 1
            faultIdMap[f.id] = newFaultId
            faultsToAdd.add(f.copy(id = newFaultId, vehicleId = mappedVehicle))
        }
        // Second pass: prevFaultId references can now be remapped.
        val faultsRemapped = faultsToAdd.map { f ->
            if (f.prevFaultId != null) f.copy(prevFaultId = faultIdMap[f.prevFaultId] ?: f.prevFaultId) else f
        }

        val noteKeys = existing.notes.map { Triple(it.vehicleId, it.atMs, it.text) }.toSet()
        var nextNoteId = (existing.notes.maxOfOrNull { it.id } ?: 0L) + 1
        val notesToAdd = incoming.notes
            .map { it.copy(vehicleId = mapped(it.vehicleId), faultId = it.faultId?.let { fid -> faultIdMap[fid] ?: fid }) }
            .filter { Triple(it.vehicleId, it.atMs, it.text) !in noteKeys }
            .map { n -> if (existing.notes.any { it.id == n.id }) n.copy(id = nextNoteId++) else n }

        val recordingKeys = existing.recordings.map { Triple(it.startedAt, it.pidName, it.valuesCsv) }.toSet()
        val recordingsToAdd = incoming.recordings
            .filter { Triple(it.startedAt, it.pidName, it.valuesCsv) !in recordingKeys }

        return ImportPlan(vehiclesToAdd, sessionsToAdd, faultsRemapped, notesToAdd, recordingsToAdd, vehicleIdMap)
    }
}

// ---------- Entity <-> backup-model mappers ----------

fun GarageVehicleEntity.toBackup() = BackupVehicle(
    id, vin, vinSource, catalogProfileId, manufacturerFa, modelFa, trimFa,
    yearText, engineText, transmissionText, nickname, notes, firstSeenAt, lastSeenAt)

fun BackupVehicle.toEntity() = GarageVehicleEntity(
    id, vin, vinSource, catalogProfileId, manufacturerFa, modelFa, trimFa,
    yearText, engineText, transmissionText, nickname, notes, firstSeenAt, lastSeenAt)

fun SessionEntity.toBackup() = BackupSession(
    id, vehicleId, garageVehicleId, vehicleLabel, startedAt, adapterName,
    protocol, vin, storedDtcs, pendingDtcs, permanentDtcs, isDemo, snapshotJson)

fun BackupSession.toEntity() = SessionEntity(
    id, vehicleId, vehicleLabel, startedAt, adapterName, protocol, vin,
    storedDtcs, pendingDtcs, permanentDtcs, isDemo, snapshotJson, garageVehicleId)

fun FaultEntity.toBackup() = BackupFault(
    id, vehicleId, code, status, category, firstSeenAt, lastSeenAt,
    clearedAt, repairAt, repairDesc, parts, prevFaultId)

fun BackupFault.toEntity() = FaultEntity(
    id, vehicleId, code, status, category, firstSeenAt, lastSeenAt,
    clearedAt, repairAt, repairDesc, parts, prevFaultId)

fun WorkbookNoteEntity.toBackup() = BackupNote(id, vehicleId, faultId, kind, text, atMs)

fun BackupNote.toEntity() = WorkbookNoteEntity(id, vehicleId, faultId, kind, text, atMs)

fun RecordingEntity.toBackup() = BackupRecording(id, sessionLabel, startedAt, pidName, valuesCsv, isDemo)

fun BackupRecording.toEntity() = RecordingEntity(id, sessionLabel, startedAt, pidName, valuesCsv, isDemo)
