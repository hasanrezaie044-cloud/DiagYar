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
    val isDemo: Boolean, val snapshotJson: String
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
}

@Database(entities = [SessionEntity::class, RecordingEntity::class], version = 1, exportSchema = false)
abstract class DiagDatabase : RoomDatabase() {
    abstract fun dao(): DiagDao
    companion object {
        @Volatile private var INSTANCE: DiagDatabase? = null
        fun get(context: Context): DiagDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, DiagDatabase::class.java, "diagyar.db").build().also { INSTANCE = it }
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
    suspend fun setManualVin(v: String?) = context.dataStore.edit { p ->
        if (v.isNullOrBlank()) p.remove(stringPreferencesKey("manual_vin")) else p[stringPreferencesKey("manual_vin")] = v
    }
}
