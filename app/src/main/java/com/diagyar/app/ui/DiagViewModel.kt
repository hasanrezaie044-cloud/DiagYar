package com.diagyar.app.ui

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.diagyar.app.core.*
import com.diagyar.app.data.*
import com.diagyar.app.elm.*
import com.diagyar.app.vehicle.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class LivePoint(val pid: PidDefinition, val value: Double)
data class ScanResult(
    val stored: List<String>, val pending: List<String>, val permanent: List<String>,
    val vin: String?, val freezeFrame: Map<String, Double>, val atMs: Long
)

class DiagViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = DiagDatabase.get(app).dao()
    val settings = SettingsRepository(app)
    val sessions: StateFlow<List<SessionEntity>> = dao.sessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recordings: StateFlow<List<RecordingEntity>> = dao.recordings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _profile = MutableStateFlow<VehicleProfile?>(VehicleDatabase.PROFILES.first())
    val profile: StateFlow<VehicleProfile?> = _profile
    fun selectProfile(p: VehicleProfile) { _profile.value = p; viewModelScope.launch { settings.setVehicle(p.id) } }

    private var engine: Elm327Engine? = null
    private val _stage = MutableStateFlow(ConnectionStage.BT_DISCONNECTED)
    val stage: StateFlow<ConnectionStage> = _stage
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error
    private val _isDemo = MutableStateFlow(false)
    val isDemo: StateFlow<Boolean> = _isDemo
    val commLog = MutableStateFlow<List<CommLogEntry>>(emptyList())

    private val _live = MutableStateFlow<List<LivePoint>>(emptyList())
    val live: StateFlow<List<LivePoint>> = _live
    private val _history = MutableStateFlow<Map<Int, List<Double>>>(emptyMap())
    val history: StateFlow<Map<Int, List<Double>>> = _history
    val selectedPids = MutableStateFlow<List<PidDefinition>>(PidDefinitions.ALL.filter { it.pid in listOf(0x0C, 0x0D, 0x05, 0x04, 0x42, 0x06, 0x07) })
    private var liveJob: Job? = null
    private val _isLive = MutableStateFlow(false)
    val isLive: StateFlow<Boolean> = _isLive

    private val _scan = MutableStateFlow<ScanResult?>(null)
    val scan: StateFlow<ScanResult?> = _scan
    private val _adapterTest = MutableStateFlow<AdapterTestResult?>(null)
    val adapterTest: StateFlow<AdapterTestResult?> = _adapterTest

    init {
        viewModelScope.launch {
            settings.selectedVehicleId.collect { id ->
                VehicleDatabase.PROFILES.firstOrNull { it.id == id }?.let { _profile.value = it }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun pairedDevices(): List<Pair<String, String>> {
        val bm = getApplication<Application>().getSystemService(BluetoothManager::class.java) ?: return emptyList()
        return try {
            bm.adapter?.bondedDevices?.map { (it.name ?: "دستگاه ناشناس") to it.address } ?: emptyList()
        } catch (e: SecurityException) { emptyList() }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String?, demo: Boolean) {
        viewModelScope.launch {
            _busy.value = true; _error.value = null; _isDemo.value = demo
            try {
                val transport: ElmTransport = if (demo) DemoElmTransport() else {
                    val bm = getApplication<Application>().getSystemService(BluetoothManager::class.java)
                    val device = bm?.adapter?.getRemoteDevice(address)
                        ?: throw IllegalStateException("آداپتور انتخاب نشده است")
                    BluetoothElmTransport(device)
                }
                engine?.disconnect()
                val eng = Elm327Engine(transport); engine = eng
                launch { eng.stage.collect { _stage.value = it } }
                launch { eng.log.collect { commLog.value = it } }
            } catch (e: Exception) { _error.value = e.message }
            try {
                val ok = engine!!.connectAndInit()
                if (!ok) _error.value = when (_stage.value) {
                    ConnectionStage.BT_CONNECTED -> "بلوتوث متصل شد اما ELM327 پاسخ نداد. آداپتور را بررسی کنید."
                    ConnectionStage.ELM_RESPONDING -> "ELM327 پاسخ می‌دهد اما ECU خودرو پاسخ نداد. سوئیچ را باز کنید (موتور روشن یا ON)."
                    else -> "اتصال برقرار نشد."
                }
            } catch (e: Exception) { _error.value = "خطای اتصال: ${e.message}" }
            _busy.value = false
        }
    }

    fun disconnect() { liveJob?.cancel(); engine?.disconnect(); _stage.value = ConnectionStage.BT_DISCONNECTED }

    fun runAdapterTest() {
        val eng = engine ?: return
        viewModelScope.launch { _busy.value = true; _adapterTest.value = runCatching { eng.runAdapterTest() }.getOrNull(); _busy.value = false }
    }

    fun runScan() {
        val eng = engine ?: return
        viewModelScope.launch {
            _busy.value = true
            val stored = eng.readDtcs(0x03); val pending = eng.readDtcs(0x07); val permanent = eng.readDtcs(0x0A)
            val vin = eng.readVin(); val ff = eng.readFreezeFrame()
            val result = ScanResult(stored, pending, permanent, vin, ff, System.currentTimeMillis())
            _scan.value = result
            val p = _profile.value
            dao.insertSession(SessionEntity(
                vehicleId = p?.id ?: "unknown",
                vehicleLabel = p?.let { "${it.manufacturerFa} ${it.modelFa} ${it.trimFa}" } ?: "خودروی انتخاب‌نشده",
                startedAt = result.atMs, adapterName = if (_isDemo.value) "حالت دمو" else "ELM327 Bluetooth",
                protocol = eng.detectedProtocol, vin = vin,
                storedDtcs = stored.joinToString(","), pendingDtcs = pending.joinToString(","),
                permanentDtcs = permanent.joinToString(","), isDemo = _isDemo.value,
                snapshotJson = ff.entries.joinToString(";") { "${it.key}=${it.value}" }
            ))
            _busy.value = false
        }
    }

    suspend fun clearDtcs(): Boolean = engine?.clearDtcs() ?: false

    fun toggleLive(start: Boolean, pollMs: Long = 300L) {
        if (!start) { liveJob?.cancel(); _isLive.value = false; return }
        val eng = engine ?: return
        liveJob?.cancel(); _isLive.value = true
        liveJob = viewModelScope.launch {
            while (isActive) {
                val points = mutableListOf<LivePoint>()
                for (def in selectedPids.value) {
                    eng.readPid(def)?.let { v ->
                        points.add(LivePoint(def, v))
                        _history.value = _history.value.toMutableMap().also { m ->
                            m[def.pid] = ((m[def.pid] ?: emptyList()) + v).takeLast(60)
                        }
                    }
                }
                _live.value = points
                delay(pollMs)
            }
        }
    }

    fun saveRecording() {
        val h = _history.value; if (h.isEmpty()) return
        viewModelScope.launch {
            for ((pid, values) in h) {
                val def = PidDefinitions.byPid(pid) ?: continue
                dao.insertRecording(RecordingEntity(
                    sessionLabel = _profile.value?.let { "${it.modelFa} ${it.trimFa}" } ?: "—",
                    startedAt = System.currentTimeMillis(), pidName = def.nameFa,
                    valuesCsv = values.joinToString(","), isDemo = _isDemo.value
                ))
            }
        }
    }
}
