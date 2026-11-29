package com.diagyar.app.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: String, val vehicleLabel: String, val startedAt: Long,
    val adapterName: String, val protocol: String, val vin: String?,
    val storedDtcs: String, val pendingDtcs: String, val permanentDtcs: String,
    val isDemo: Boolean, val snapshotJson: String,
    /** Garage vehicle this session belongs to (schema v2; null for pre-1.3.0 rows). */
    val garageVehicleId: String? = null
)

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionLabel: String, val startedAt: Long, val pidName: String,
    val valuesCsv: String, val isDemo: Boolean
)

@Dao
interface DiagDao {
    @Insert suspend fun insertSession(s: SessionEntity): Long
    @Insert suspend fun insertRecording(r: RecordingEntity): Long
    @Query("SELECT * FROM sessions ORDER BY startedAt DESC") fun sessions(): Flow<List<SessionEntity>>
    @Query("SELECT * FROM recordings ORDER BY startedAt DESC") fun recordings(): Flow<List<RecordingEntity>>
    @Query("DELETE FROM sessions WHERE id = :id") suspend fun deleteSession(id: Long)

    // ---- Garage vehicles / workbook (schema v2) ----
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertVehicle(v: GarageVehicleEntity)
    @Query("SELECT * FROM garage_vehicles ORDER BY lastSeenAt DESC") fun vehicles(): Flow<List<GarageVehicleEntity>>
    @Query("SELECT * FROM garage_vehicles WHERE vin = :vin LIMIT 1") suspend fun vehicleByVin(vin: String): GarageVehicleEntity?
    @Query("SELECT * FROM garage_vehicles WHERE id = :id LIMIT 1") suspend fun vehicleById(id: String): GarageVehicleEntity?
    @Query("SELECT * FROM garage_vehicles WHERE catalogProfileId = :pid AND vin IS NULL LIMIT 1") suspend fun vehicleByCatalogNoVin(pid: String): GarageVehicleEntity?
    @Query("UPDATE garage_vehicles SET lastSeenAt = :ts WHERE id = :id") suspend fun touchVehicle(id: String, ts: Long)

    @Insert suspend fun insertFault(f: FaultEntity): Long
    @Update suspend fun updateFault(f: FaultEntity)
    @Query("SELECT * FROM faults WHERE vehicleId = :vid ORDER BY firstSeenAt DESC") fun faults(vid: String): Flow<List<FaultEntity>>
    @Query("SELECT * FROM faults WHERE vehicleId = :vid") suspend fun faultsOnce(vid: String): List<FaultEntity>
    @Query("SELECT * FROM faults WHERE id = :id LIMIT 1") suspend fun faultById(id: Long): FaultEntity?

    @Insert suspend fun insertNote(n: WorkbookNoteEntity): Long
    @Query("SELECT * FROM workbook_notes WHERE vehicleId = :vid ORDER BY atMs DESC") fun notes(vid: String): Flow<List<WorkbookNoteEntity>>

    // ---- Backup snapshots / restore ----
    @Query("SELECT * FROM garage_vehicles") suspend fun allVehiclesOnce(): List<GarageVehicleEntity>
    @Query("SELECT * FROM sessions") suspend fun allSessionsOnce(): List<SessionEntity>
    @Query("SELECT * FROM faults") suspend fun allFaultsOnce(): List<FaultEntity>
    @Query("SELECT * FROM workbook_notes") suspend fun allNotesOnce(): List<WorkbookNoteEntity>
    @Query("SELECT * FROM recordings") suspend fun allRecordingsOnce(): List<RecordingEntity>
    @Query("DELETE FROM garage_vehicles") suspend fun clearVehicles()
    @Query("DELETE FROM faults") suspend fun clearFaults()
    @Query("DELETE FROM workbook_notes") suspend fun clearNotes()
    @Query("DELETE FROM sessions") suspend fun clearSessions()
    @Query("DELETE FROM recordings") suspend fun clearRecordings()
}

@Database(
    entities = [SessionEntity::class, RecordingEntity::class, GarageVehicleEntity::class, FaultEntity::class, WorkbookNoteEntity::class],
    version = 2, exportSchema = false
)
abstract class DiagDatabase : RoomDatabase() {
    abstract fun dao(): DiagDao
    companion object {
        /** v1 -> v2: garage vehicles, fault workbook, notes, session->vehicle link. Additive only; user data is preserved. */
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN garageVehicleId TEXT")
                db.execSQL("CREATE TABLE IF NOT EXISTS `garage_vehicles` (`id` TEXT NOT NULL, `vin` TEXT, `vinSource` TEXT NOT NULL, `catalogProfileId` TEXT, `manufacturerFa` TEXT, `modelFa` TEXT, `trimFa` TEXT, `yearText` TEXT, `engineText` TEXT, `transmissionText` TEXT, `nickname` TEXT, `notes` TEXT, `firstSeenAt` INTEGER NOT NULL, `lastSeenAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_garage_vehicles_vin` ON `garage_vehicles` (`vin`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `faults` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `vehicleId` TEXT NOT NULL, `code` TEXT NOT NULL, `status` TEXT NOT NULL, `category` TEXT NOT NULL, `firstSeenAt` INTEGER NOT NULL, `lastSeenAt` INTEGER NOT NULL, `clearedAt` INTEGER, `repairAt` INTEGER, `repairDesc` TEXT, `parts` TEXT, `prevFaultId` INTEGER)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `workbook_notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `vehicleId` TEXT NOT NULL, `faultId` INTEGER, `kind` TEXT NOT NULL, `text` TEXT NOT NULL, `atMs` INTEGER NOT NULL)")
            }
        }

        @Volatile private var INSTANCE: DiagDatabase? = null
        fun get(context: Context): DiagDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, DiagDatabase::class.java, "diagyar.db")
                .addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
        }
    }
}

private val Context.dataStore by preferencesDataStore("diagyar_settings")

class SettingsRepository(private val context: Context) {
    val darkTheme: Flow<Boolean> = context.dataStore.data.map { it[booleanPreferencesKey("dark")] ?: false } // light-first design
    val demoMode: Flow<Boolean> = context.dataStore.data.map { it[booleanPreferencesKey("demo")] ?: false }
    val selectedVehicleId: Flow<String?> = context.dataStore.data.map { it[stringPreferencesKey("vehicle")] }
    val pollIntervalMs: Flow<Long> = context.dataStore.data.map { it[longPreferencesKey("poll")] ?: 300L }
    /** Manually entered VIN (user-typed, validated); always labelled manual in the UI, never presented as ECU-read. */
    val manualVin: Flow<String?> = context.dataStore.data.map { it[stringPreferencesKey("manual_vin")] }
    suspend fun setDark(v: Boolean) = context.dataStore.edit { it[booleanPreferencesKey("dark")] = v }
    suspend fun setDemo(v: Boolean) = context.dataStore.edit { it[booleanPreferencesKey("demo")] = v }
    suspend fun setVehicle(id: String) = context.dataStore.edit { it[stringPreferencesKey("vehicle")] = id }
    suspend fun setPoll(v: Long) = context.dataStore.edit { it[longPreferencesKey("poll")] = v }
    val lastBackupAt: Flow<Long?> = context.dataStore.data.map { it[longPreferencesKey("last_backup_at")] }
    suspend fun setLastBackupAt(v: Long) = context.dataStore.edit { it[longPreferencesKey("last_backup_at")] = v }
    suspend fun setManualVin(v: String?) = context.dataStore.edit { p ->
        if (v.isNullOrBlank()) p.remove(stringPreferencesKey("manual_vin")) else p[stringPreferencesKey("manual_vin")] = v
    }
}
