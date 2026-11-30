package com.diagyar.app.core

/** Lifecycle of one fault occurrence in a vehicle workbook. */
enum class FaultStatus(val fa: String) {
    ACTIVE("فعال"), PENDING("در انتظار تأیید"), PERMANENT("دائمی"),
    CLEARED("پاک‌شده از ECU"), REPAIR_REPORTED("تعمیر اعلام‌شده توسط کاربر"),
    REPAIR_VERIFIED("تعمیر تأییدشده با اسکن بعدی"), REAPPEARED("دوباره ظاهر شده")
}

/**
 * Pure snapshot of a fault row (mirrors the Room entity, kept Android-free
 * so the workbook rules are unit-testable). A fault is an OCCURRENCE: when
 * a code comes back after being cleared/repaired, a NEW record is created
 * and linked through prevFaultId — history is never rewritten or deleted.
 */
data class FaultRecord(
    val id: Long, val vehicleId: String, val code: String,
    val status: FaultStatus, val category: String, // STORED | PENDING | PERMANENT
    val firstSeenAt: Long, val lastSeenAt: Long,
    val clearedAt: Long? = null, val repairAt: Long? = null, val prevFaultId: Long? = null
) {
    val isOpen: Boolean get() = status in FaultLogic.OPEN_STATUSES
}

object FaultLogic {
    val OPEN_STATUSES = setOf(
        FaultStatus.ACTIVE, FaultStatus.PENDING, FaultStatus.PERMANENT, FaultStatus.REAPPEARED)

    fun statusForCategory(category: String): FaultStatus = when (category) {
        "PENDING" -> FaultStatus.PENDING
        "PERMANENT" -> FaultStatus.PERMANENT
        else -> FaultStatus.ACTIVE
    }

    /**
     * Reconcile a vehicle's faults with one SUCCESSFUL scan.
     * detected: code -> category ("STORED"/"PENDING"/"PERMANENT").
     * Returns only the records that must be inserted or updated.
     *
     * Safety rules encoded here:
     * - A code that vanishes is NEVER marked repaired on its own.
     * - A code absent after a user-reported repair becomes
     *   REPAIR_VERIFIED (verified by this later successful scan).
     * - A code returning after CLEARED/REPAIR_* creates a NEW occurrence
     *   with status REAPPEARED linked to the previous record.
     * - This function is only ever called for successful scans; a failed
     *   scan changes nothing, so it can never look like a clean scan.
     */
    fun reconcile(
        vehicleId: String,
        existing: List<FaultRecord>,
        detected: Map<String, String>,
        nowMs: Long,
        verifyAbsent: Boolean = true,
        nextId: () -> Long
    ): List<FaultRecord> {
        val out = mutableListOf<FaultRecord>()
        fun key(code: String) = DtcDatabase.normalizeCode(code) ?: code
        val normalizedDetected = detected.mapKeys { key(it.key) }
        val openByCode = existing.filter { it.isOpen }.groupBy { key(it.code) }
        val latestClosedByCode = existing.filter { !it.isOpen }
            .groupBy { key(it.code) }
            .mapValues { (_, v) -> v.maxByOrNull { it.lastSeenAt } }

        for ((code, category) in normalizedDetected) {
            val open = openByCode[code]?.maxByOrNull { it.lastSeenAt }
            if (open != null) {
                val newStatus =
                    if (open.status == FaultStatus.REAPPEARED) FaultStatus.REAPPEARED
                    else statusForCategory(category)
                if (newStatus != open.status || open.category != category || open.lastSeenAt != nowMs) {
                    out.add(open.copy(status = newStatus, category = category, lastSeenAt = nowMs))
                }
            } else {
                val prev = latestClosedByCode[code]
                out.add(
                    FaultRecord(
                        id = nextId(),
                        vehicleId = vehicleId,
                        code = code,
                        status = if (prev != null) FaultStatus.REAPPEARED else statusForCategory(category),
                        category = category,
                        firstSeenAt = nowMs, lastSeenAt = nowMs,
                        prevFaultId = prev?.id
                    )
                )
            }
        }
        // Verification pass: reported repairs whose code is now absent.
        for (f in existing) {
            if (verifyAbsent && f.status == FaultStatus.REPAIR_REPORTED && key(f.code) !in normalizedDetected) {
                out.add(f.copy(status = FaultStatus.REPAIR_VERIFIED, lastSeenAt = nowMs))
            }
        }
        return out
    }

    /**
     * After an explicit, user-confirmed Mode 04 clear that the ECU
     * accepted: open STORED/PENDING occurrences become CLEARED.
     * PERMANENT codes are not cleared by Mode 04 and stay untouched.
     * Clearing never implies a repair happened.
     */
    fun markCleared(existing: List<FaultRecord>, nowMs: Long): List<FaultRecord> =
        existing.filter { it.isOpen && it.category != "PERMANENT" }
            .map { it.copy(status = FaultStatus.CLEARED, clearedAt = nowMs, lastSeenAt = nowMs) }

    /** User-declared repair: only ever set from an explicit user action. */
    fun markRepairReported(fault: FaultRecord, nowMs: Long): FaultRecord =
        fault.copy(status = FaultStatus.REPAIR_REPORTED, repairAt = nowMs)
}
