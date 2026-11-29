package com.diagyar.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.diagyar.app.core.FaultRecord
import com.diagyar.app.core.FaultStatus

/**
 * A vehicle in the user's garage. One profile per vehicle; the same valid
 * VIN never creates a second profile (unique index). Information is only
 * ever what the ECU reported, the user typed, or the selected catalogue
 * profile states — nothing is inferred from the VIN.
 */
@Entity(tableName = "garage_vehicles", indices = [Index(value = ["vin"], unique = true)])
data class GarageVehicleEntity(
    @PrimaryKey val id: String,
    val vin: String?,
    val vinSource: String, // ECU | MANUAL | NONE
    val catalogProfileId: String?,
    val manufacturerFa: String?,
    val modelFa: String?,
    val trimFa: String?,
    val yearText: String?,
    val engineText: String?,
    val transmissionText: String?,
    val nickname: String?,
    val notes: String?,
    val firstSeenAt: Long,
    val lastSeenAt: Long
) {
    val displayName: String
        get() = nickname?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(manufacturerFa, modelFa, trimFa).joinToString(" ").ifBlank { "خودروی بدون نام" }
}

/**
 * One fault OCCURRENCE in a vehicle workbook. Status transitions follow
 * [com.diagyar.app.core.FaultLogic]; records are never deleted, and a
 * returning code creates a new row linked via prevFaultId.
 */
@Entity(tableName = "faults")
data class FaultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: String,
    val code: String,
    val status: String, // FaultStatus name
    val category: String, // STORED | PENDING | PERMANENT at detection
    val firstSeenAt: Long,
    val lastSeenAt: Long,
    val clearedAt: Long? = null,
    val repairAt: Long? = null,
    val repairDesc: String? = null,
    val parts: String? = null,
    val prevFaultId: Long? = null
)

@Entity(tableName = "workbook_notes")
data class WorkbookNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: String,
    val faultId: Long? = null,
    val kind: String, // NOTE | REPAIR
    val text: String,
    val atMs: Long
)

fun FaultEntity.toRecord(): FaultRecord = FaultRecord(
    id = id, vehicleId = vehicleId, code = code,
    status = runCatching { FaultStatus.valueOf(status) }.getOrDefault(FaultStatus.ACTIVE),
    category = category, firstSeenAt = firstSeenAt, lastSeenAt = lastSeenAt,
    clearedAt = clearedAt, repairAt = repairAt, prevFaultId = prevFaultId
)

fun FaultRecord.toEntity(repairDesc: String? = null, parts: String? = null): FaultEntity = FaultEntity(
    id = id, vehicleId = vehicleId, code = code, status = status.name, category = category,
    firstSeenAt = firstSeenAt, lastSeenAt = lastSeenAt,
    clearedAt = clearedAt, repairAt = repairAt,
    repairDesc = repairDesc, parts = parts, prevFaultId = prevFaultId
)
