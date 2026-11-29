package com.diagyar.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diagyar.app.core.*
import com.diagyar.app.elm.ConnectionStage
import com.diagyar.app.report.PdfExporter
import com.diagyar.app.vehicle.*
import kotlinx.coroutines.launch

// Delegates to the crash-proof core formatter (see PersianNumbers for the v1.2.0 root cause).
fun faNum(v: Double, decimals: Int = 0): String = PersianNumbers.format(v, decimals)
fun faNum(v: Int): String = PersianNumbers.format(v.toDouble(), 0)
fun faNum(v: Long): String = PersianNumbers.format(v.toDouble(), 0)

enum class Tab(val titleFa: String, val icon: ImageVector) {
    HOME("خانه", Icons.Filled.Home), SCAN("عیب‌یابی", Icons.Filled.MedicalServices),
    LIVE("داده زنده", Icons.Filled.ShowChart), VEHICLE("خودرو", Icons.Filled.DirectionsCar),
    MORE("بیشتر", Icons.Filled.MoreHoriz)
}
enum class MorePage(val titleFa: String) {
    MENU("بیشتر"), CONNECT("اتصال آداپتور"), TEST("تست آداپتور"), HISTORY("سوابق"),
    REPORT("گزارش سلامت"), ENHANCED("عیب‌یابی پیشرفته"), DEBUG("لاگ پیشرفته"), DIAGNOSTICS("گزارش خطا و عیب‌یابی"), HELP("راهنما و آموزش"), ABOUT("درباره دیاگ‌یار"), SETTINGS("تنظیمات")
}

@Composable
fun DyCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(18.dp), content = content)
    }
}
@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
}
@Composable
fun LtrText(text: String, bold: Boolean = false, color: Color = Color.Unspecified) {
    // Technical identifiers (DTC, PID, ECU, VIN) always render LTR mono.
    Text(text, fontFamily = FontFamily.Monospace, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = color)
}
@Composable
fun StatusDot(active: Boolean, good: Boolean = true) {
    Box(Modifier.size(10.dp).clip(CircleShape)
        .background(if (active) (if (good) StatusGood else StatusBad) else Color.Gray.copy(alpha = 0.4f)))
}
fun stageColor(s: ConnectionStage): Color = when (s) {
    ConnectionStage.BT_DISCONNECTED -> StatusBad
    ConnectionStage.BT_CONNECTED -> StatusWarn
    ConnectionStage.ELM_RESPONDING -> StatusWarn
    ConnectionStage.ECU_DETECTED -> StatusInfo
    ConnectionStage.SESSION_READY -> StatusGood
}

/* ---------------- HOME ---------------- */
@Composable
fun HomeScreen(vm: DiagViewModel, go: (Tab) -> Unit, goConnect: () -> Unit) {
    val stage by vm.stage.collectAsState(); val profile by vm.profile.collectAsState()
    val demo by vm.isDemo.collectAsState(); val sessions by vm.sessions.collectAsState()
    val scanState by vm.scanState.collectAsState()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(DeepIndigo, ElectricBlue))), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.DirectionsCar, null, tint = Color.White)
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("DiagYar", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                    Text("دیاگ‌یار • عیب‌یابی حرفه‌ای خودروهای داخلی", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (demo) AssistChip(onClick = {}, label = { Text("حالت دمو — داده‌ها واقعی نیستند") }, modifier = Modifier.padding(top = 8.dp))
        }
        item {
            DyCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(profile?.let { "${it.manufacturerFa} ${it.modelFa}" } ?: "خودرو انتخاب نشده", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(profile?.let { "${it.trimFa} • موتور ${it.engineCode} • ${it.transmissionFa}" } ?: "")
                        Text(profile?.let { "ECU: ${it.ecuManufacturer} ${it.ecuFamily}" } ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("سطح اطمینان مستندات: ${profile?.confidence?.fa ?: "—"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = { go(Tab.VEHICLE) }) { Text("تغییر") }
                }
            }
        }
        item {
            DyCard {
                Text("وضعیت اتصال", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                val stages = listOf("قطع", "بلوتوث", "پاسخ ELM", "شناسایی ECU", "آماده")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    stages.forEachIndexed { i, label ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            StatusDot(active = stage.ordinal >= i, good = true)
                            Text(label, style = MaterialTheme.typography.labelSmall,
                                color = if (stage.ordinal >= i) stageColor(stage) else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                LinearProgressIndicator(progress = { (stage.ordinal + 1) / 5f }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), color = stageColor(stage))
                Text(stage.fa, color = stageColor(stage), style = MaterialTheme.typography.bodySmall)
                if (stage != ConnectionStage.SESSION_READY)
                    Text("اتصال بلوتوث به‌تنهایی یعنی اتصال به ECU نیست.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = goConnect, modifier = Modifier.padding(top = 10.dp)) { Text(if (stage == ConnectionStage.BT_DISCONNECTED) "اتصال به آداپتور" else "مدیریت اتصال") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { go(Tab.SCAN) }, modifier = Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Filled.Search, null); Spacer(Modifier.width(6.dp)); Text("شروع عیب‌یابی")
                }
                Button(onClick = { go(Tab.LIVE) }, modifier = Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PetrolAccent)) {
                    Icon(Icons.Filled.ShowChart, null); Spacer(Modifier.width(6.dp)); Text("داده زنده")
                }
            }
        }
        (scanState as? ScanUiState.Completed)?.let { st ->
            item {
                SectionTitle("آخرین اسکن")
                DyCard {
                    val r = st.result
                    Text("ذخیره‌شده: ${faNum(r.stored.size)} • در انتظار: ${faNum(r.pending.size)} • دائمی: ${faNum(r.permanent.size)}")
                    r.vin?.let { Row { Text("VIN: "); LtrText(it) } }
                    if (st.failures.isNotEmpty()) Text("بخشی از عملیات ناموفق بود: ${st.failures.size} مورد", color = StatusWarn, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            SectionTitle("سوابق اخیر")
            if (sessions.isEmpty()) DyCard { Text("هنوز اسکنی ثبت نشده است.") }
        }
        items(sessions.take(3)) { s ->
            DyCard(Modifier.clickable { go(Tab.MORE) }) {
                Text(s.vehicleLabel, fontWeight = FontWeight.Bold)
                Text("خطاها: ${s.storedDtcs.ifBlank { "ندارد" }}", style = MaterialTheme.typography.bodySmall)
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

/* ---------------- VEHICLE ---------------- */
@Composable
fun VehicleScreen(vm: DiagViewModel) {
    val selected by vm.profile.collectAsState()
    var family by remember { mutableStateOf<String?>(null) }
    var engine by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            SectionTitle("انتخاب خودرو")
            Text("سازنده ← مدل ← موتور ← نسخه دقیق. دانستن مدل ECU لازم نیست؛ پروفایل مستند هر نسخه نمایش داده می‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SectionTitle("مدل")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VehicleDatabase.families().forEach { f ->
                    FilterChip(selected = family == f, onClick = { family = if (family == f) null else f; engine = null }, label = { Text(f) })
                }
            }
            SectionTitle("موتور")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VehicleDatabase.PROFILES.filter { family == null || it.modelFa == family }.map { it.engineCode }.distinct().forEach { e ->
                    FilterChip(selected = engine == e, onClick = { engine = if (engine == e) null else e }, label = { Text(e) })
                }
            }
            SectionTitle("نسخه دقیق")
        }
        items(VehicleDatabase.PROFILES.filter { (family == null || it.modelFa == family) && (engine == null || it.engineCode == engine) }) { p ->
            val isSel = selected?.id == p.id
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { vm.selectProfile(p) },
                colors = CardDefaults.cardColors(containerColor = if (isSel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface),
                border = if (isSel) CardDefaults.outlinedCardBorder() else null) {
                Column(Modifier.padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${p.manufacturerFa} ${p.modelFa} — ${p.trimFa}", fontWeight = FontWeight.Bold)
                        if (isSel) Icon(Icons.Filled.CheckCircle, null, tint = StatusGood)
                    }
                    Text("موتور ${p.engineCode} (${faNum(p.displacementCc)} cc) • ${p.fuelFa} • ${p.transmissionFa}", style = MaterialTheme.typography.bodySmall)
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("ECU: ", style = MaterialTheme.typography.bodySmall); LtrText("${p.ecuManufacturer} ${p.ecuFamily}") }
                    Text("تولید: ${faNum(p.yearFrom)} تا ${p.yearTo?.let { faNum(it) } ?: "ادامه دارد"} • اطمینان: ${p.confidence.fa}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (p.confidence == Confidence.UNKNOWN || p.confidence == Confidence.REPORTED)
                        Text("⚠ هشدار عدم قطعیت: ECU این نسخه قطعی مستند نشده؛ موتور و تیپ را تأیید کنید. قابلیت اختصاصی برای آن ادعا نمی‌شود.", color = StatusWarn, style = MaterialTheme.typography.bodySmall)
                    Text("محدودیت: ${p.limitationsFa}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

/* ---------------- CONNECT ---------------- */
@Composable
fun ConnectScreen(vm: DiagViewModel, hasPermission: Boolean, requestPermission: () -> Unit) {
    val stage by vm.stage.collectAsState(); val busy by vm.busy.collectAsState()
    val error by vm.error.collectAsState(); val lost by vm.connectionLost.collectAsState()
    var devices by remember { mutableStateOf<List<PairedDevice>>(emptyList()) }
    var chosen by remember { mutableStateOf<String?>(null) }
    var showAll by remember { mutableStateOf(false) }
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(0.85f, 1.15f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "scale")
    LaunchedEffect(Unit) { devices = vm.pairedDevices() }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionTitle("اتصال آداپتور ELM327")
            DyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size((54 * scale).dp).clip(CircleShape)
                        .background(stageColor(stage).copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Bluetooth, null, tint = stageColor(stage), modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(stage.fa, fontWeight = FontWeight.Bold, color = stageColor(stage))
                        Text("پروتکل و کیفیت اتصال پس از شناسایی ECU نمایش داده می‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (lost != null) Text("اتصال قطع شد: $lost — می‌توانید اتصال مجدد را امتحان کنید.", color = StatusBad, style = MaterialTheme.typography.bodySmall)
                error?.let { Text(it, color = StatusBad, style = MaterialTheme.typography.bodySmall) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    OutlinedButton(onClick = { vm.reconnect() }, enabled = !busy) { Text("اتصال مجدد") }
                    OutlinedButton(onClick = { vm.disconnect() }) { Text("قطع اتصال") }
                }
            }
            if (!hasPermission) Button(onClick = requestPermission) { Text("دادن مجوز بلوتوث") }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("آداپتورهای محتمل OBD", fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { devices = vm.pairedDevices() }) { Text("به‌روزرسانی فهرست") }
            }
            Text("فقط دستگاه‌های جفت‌شده (Paired) نمایش داده می‌شوند. دیاگ‌یار هرگز خودکار به دستگاه ناشناس وصل نمی‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val likely = devices.filter { it.likelyAdapter }
        val others = devices.filterNot { it.likelyAdapter }
        items(likely) { d -> DeviceRow(d, chosen == d.address) { chosen = d.address } }
        if (likely.isEmpty()) item { DyCard { Text("آداپتور محتمل یافت نشد. آداپتور را از تنظیمات بلوتوث گوشی جفت کنید (نام‌هایی مانند OBDII یا ELM327).") } }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = showAll, onCheckedChange = { showAll = it })
                Text("نمایش همه دستگاه‌های جفت‌شده (انتخاب دستی)")
            }
        }
        if (showAll) items(others) { d -> DeviceRow(d, chosen == d.address) { chosen = d.address } }
        item {
            Button(enabled = !busy && chosen != null, onClick = { chosen?.let { vm.connect(it, false) } },
                modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
                Text(if (busy) "در حال اتصال و شناسایی ECU…" else "اتصال به آداپتور انتخاب‌شده")
            }
            OutlinedButton(enabled = !busy, onClick = { vm.connect(null, true) }, modifier = Modifier.fillMaxWidth()) {
                Text("حالت دمو (بدون خودرو — داده ساختگی)")
            }
            SectionTitle("راهنمای عیب‌یابی اتصال")
            DyCard {
                Text("۱) آداپتور را به سوکت OBD (معمولاً زیر داشبورد سمت راننده) بزنید.\n۲) سوئیچ را روی ON بگذارید.\n۳) بلوتوث گوشی روشن و آداپتور Pair شده باشد.\n۴) اگر ELM پاسخ داد ولی ECU پاسخ نداد، مشکل از خودرو/سوئیچ است نه بلوتوث.\n۵) کلون‌های V2.1 روی خودروهای قدیمی K-Line ممکن است ناپایدار باشند.", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
@Composable
fun DeviceRow(d: PairedDevice, selected: Boolean, onClick: () -> Unit) {
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(d.name, fontWeight = FontWeight.Bold)
                LtrText(d.address)
                if (d.likelyAdapter) Text("آداپتور محتمل OBD", style = MaterialTheme.typography.labelSmall, color = StatusGood)
            }
            if (selected) Icon(Icons.Filled.CheckCircle, null, tint = StatusGood)
        }
    }
}

/* ---------------- ADAPTER TEST / DEBUG ---------------- */
@Composable
fun AdapterTestScreen(vm: DiagViewModel) {
    val result by vm.adapterTest.collectAsState(); val busy by vm.busy.collectAsState(); val stage by vm.stage.collectAsState()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            SectionTitle("تست سازگاری آداپتور")
            Text("هویت، فرمان‌های پشتیبانی‌شده، زمان پاسخ و پایداری آداپتور را می‌سنجد؛ کلون ناقص را از آداپتور سالم جدا می‌کند.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(enabled = stage.ordinal >= 2 && !busy, onClick = { vm.runAdapterTest() }, modifier = Modifier.padding(vertical = 10.dp)) { Text("شروع تست") }
            if (stage.ordinal < 2) Text("ابتدا از بخش اتصال، به آداپتور وصل شوید.", color = StatusBad)
        }
        result?.let { r ->
            item {
                DyCard {
                    Row { Text("شناسه: "); LtrText(r.identity) }
                    Text("پاسخ‌گویی ELM: ${if (r.responds) "بله" else "خیر"} • ECU در دسترس: ${if (r.ecuAvailable) "بله" else "خیر"}")
                    Text("پروتکل: ${r.protocol}")
                    Text("میانگین پاسخ: ${faNum(r.avgResponseMs)} ms • پایداری: ${faNum(r.stabilityPercent)}٪")
                    r.vin?.let { Row { Text("VIN: "); LtrText(it) } }
                    SectionTitle("فرمان‌های AT")
                    r.initResults.forEach { (cmd, ok) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            LtrText(cmd); Text(if (ok) "پشتیبانی می‌شود" else "بدون پاسخ", color = if (ok) StatusGood else StatusBad)
                        }
                    }
                    if (r.cloneWarning) Text("هشدار کلون: رفتار این آداپتور شبیه کلون‌های ناقص V2.1 است؛ روی خودروهای K-Line قدیمی ممکن است قابل اعتماد نباشد.", color = StatusWarn)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
@Composable
fun DebugLogScreen(vm: DiagViewModel) {
    val log by vm.commLog.collectAsState()
    var crashText by remember { mutableStateOf<String?>(null) }
    var diagText by remember { mutableStateOf("") }
    var refreshKey by remember { mutableStateOf(0) }
    LaunchedEffect(refreshKey) {
        crashText = CrashLogger.lastCrashText()
        diagText = CrashLogger.recentLogText()
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionTitle("گزارش خطا و لاگ پیشرفته")
            Text("اگر برنامه بسته شد، دفعه بعد دقیقاً همین‌جا Stack Trace ثبت‌شده را می‌بینید و می‌توانید ارسال کنید.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { refreshKey++ }) { Text("به‌روزرسانی") }
                OutlinedButton(onClick = { CrashLogger.clear(); refreshKey++ }) { Text("پاک کردن لاگ") }
            }
        }
        crashText?.let { ct ->
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("آخرین کرش ثبت‌شده", fontWeight = FontWeight.Bold, color = StatusBad)
                        LtrText(ct)
                    }
                }
            }
        }
        if (diagText.isNotBlank()) item {
            DyCard { Text("لاگ تشخیصی (DiagLog)", fontWeight = FontWeight.Bold); LtrText(diagText) }
        }
        item { SectionTitle("لاگ ارتباط ELM327") }
        if (log.isEmpty()) item { DyCard { Text("هنوز فرمانی ارسال نشده است.") } }
        items(log.takeLast(80)) { e -> LtrText("${e.direction}: ${e.text}") }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

/* ---------------- SCAN ---------------- */
@Composable
fun ScanScreen(vm: DiagViewModel) {
    val state by vm.scanState.collectAsState(); val busy by vm.busy.collectAsState()
    val stage by vm.stage.collectAsState(); val scope = rememberCoroutineScope()
    var selectedCode by remember { mutableStateOf<Pair<String, DtcStatus>?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var clearMsg by remember { mutableStateOf<String?>(null) }
    selectedCode?.let { (code, status) ->
        DtcDetailScreen(code, status) { selectedCode = null }; return
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionTitle("عیب‌یابی ECU موتور")
            DyCard {
                Text("اسکن کامل: خطاهای ذخیره‌شده، در انتظار و دائمی + VIN و Freeze Frame (در صورت پشتیبانی ECU).", style = MaterialTheme.typography.bodySmall)
                Button(enabled = stage == ConnectionStage.SESSION_READY && state !is ScanUiState.Scanning,
                    onClick = { vm.runScan() }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(56.dp), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Filled.Search, null); Spacer(Modifier.width(8.dp))
                    Text(if (state is ScanUiState.Scanning) "در حال اسکن…" else "شروع اسکن ECU")
                }
                if (stage != ConnectionStage.SESSION_READY) Text("ابتدا اتصال ECU را کامل کنید (مرحله «جلسه آماده»).", color = StatusBad, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(enabled = state is ScanUiState.Completed && !busy, onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("پاک کردن خطاها (Mode 04)")
                }
                clearMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                Text("پاک‌کردن خطا علت خرابی را رفع نمی‌کند و Freeze Frame و Readiness را هم پاک می‌کند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        when (val st = state) {
            is ScanUiState.Scanning -> item {
                DyCard {
                    CircularProgressIndicator(color = Turquoise)
                    Text(st.stepFa, modifier = Modifier.padding(top = 10.dp))
                    Text("در حال ارتباط با ECU… لطفاً صبر کنید.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            is ScanUiState.Failed -> item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("اسکن ناموفق بود", fontWeight = FontWeight.Bold, color = StatusBad)
                        Text(st.reasonFa)
                        Text("این نتیجه به معنی «بدون خطا بودن خودرو» نیست.", fontWeight = FontWeight.Bold)
                    }
                }
            }
            is ScanUiState.Completed -> {
                val r = st.result
                item {
                    DyCard {
                        Row { Text("VIN: "); if (r.vin != null) LtrText(r.vin) else Text("خوانده نشد") }
                        Text("زمان اسکن: ${java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.US).format(java.util.Date(r.atMs))}", style = MaterialTheme.typography.bodySmall)
                        if (r.freezeFrame.isNotEmpty()) {
                            Text("Freeze Frame (لحظه ثبت خطا):", fontWeight = FontWeight.Bold)
                            r.freezeFrame.forEach { (k, v) -> Text("$k: ${faNum(v, 1)}") }
                        }
                        if (st.noDataModes.isNotEmpty()) Text("بدون داده (NO DATA): ${st.noDataModes.joinToString("، ")}", color = StatusWarn, style = MaterialTheme.typography.bodySmall)
                        st.failures.forEach { Text("⚠ $it", color = StatusWarn, style = MaterialTheme.typography.bodySmall) }
                    }
                }
                fun group(title: String, codes: List<String>, status: DtcStatus) {
                    item { SectionTitle("$title (${faNum(codes.size)})") }
                    if (codes.isEmpty()) item { DyCard { Text("خطایی یافت نشد.") } }
                    items(codes.mapIndexed { idx, c -> c to idx }, key = { (c, idx) -> "$c-$idx-$status" }) { (code, _) ->
                        val info = DtcDatabase.lookup(code)
                        DtcCard(code, info, status) { selectedCode = code to status }
                    }
                }
                group("خطاهای ذخیره‌شده — Mode 03", r.stored, DtcStatus.STORED)
                group("در انتظار تأیید — Mode 07", r.pending, DtcStatus.PENDING)
                group("دائمی — Mode 0A", r.permanent, DtcStatus.PERMANENT)
            }
            ScanUiState.Idle -> item { DyCard { Text("هنوز اسکنی انجام نشده است.") } }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
    if (confirmClear) {
        AlertDialog(onDismissRequest = { confirmClear = false },
            title = { Text("پاک کردن کدهای خطا؟") },
            text = { Text("کدهای آلایندگی و Freeze Frame از ECU موتور پاک می‌شوند. فقط پس از تعمیر یا برای تست مجدد این کار را انجام دهید.") },
            confirmButton = { Button(onClick = { confirmClear = false; scope.launch { clearMsg = if (vm.clearDtcs()) "فرمان پاک‌سازی تأیید شد؛ پس از رانندگی دوباره اسکن کنید." else "ECU پاک‌سازی را تأیید نکرد." } }) { Text("بله، پاک شود") } },
            dismissButton = { OutlinedButton(onClick = { confirmClear = false }) { Text("انصراف") } })
    }
}
@Composable
fun DtcCard(code: String, info: DtcInfo, status: DtcStatus, onClick: () -> Unit) {
    val severityColor = when (info.severity) {
        DtcSeverity.CRITICAL -> StatusBad; DtcSeverity.HIGH -> StatusBad
        DtcSeverity.MEDIUM -> StatusWarn; DtcSeverity.LOW -> StatusInfo
    }
    Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(16.dp)) {
            Box(Modifier.width(5.dp).height(56.dp).clip(RoundedCornerShape(3.dp)).background(severityColor))
            Spacer(Modifier.width(12.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LtrText(code, bold = true, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    AssistChip(onClick = {}, label = { Text("شدت: ${info.severity.fa}") })
                }
                Text(info.titleFa, fontWeight = FontWeight.Bold)
                Text("وضعیت: ${status.fa} • ${info.relatedSensor}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("علل احتمالی: ${info.causesFa.firstOrNull() ?: "—"} …", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
@Composable
fun DtcDetailScreen(code: String, status: DtcStatus, onBack: () -> Unit) {
    val info = remember(code) { DtcDatabase.lookup(code) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            OutlinedButton(onClick = onBack) { Text("بازگشت به فهرست") }
            Spacer(Modifier.height(8.dp))
            LtrText(info.code, bold = true, color = MaterialTheme.colorScheme.primary)
            Text(info.titleFa, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        item { DyCard { Text("شرح فنی", fontWeight = FontWeight.Bold); Text(info.descriptionFa) } }
        item {
            DyCard {
                Text("شدت: ${info.severity.fa} • وضعیت: ${status.fa}")
                Text("سنسور/داده مرتبط: ${info.relatedSensor}")
            }
        }
        item {
            SectionTitle("علل احتمالی — تشخیص قطعی نیست")
            DyCard { info.causesFa.forEach { Text("• $it") } }
        }
        item {
            SectionTitle("گام‌های پیشنهادی بازرسی")
            DyCard { info.stepsFa.forEachIndexed { i, s -> Text("${faNum(i + 1)}. $s") } }
        }
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text("توجه: علت قطعی فقط با تست قطعه، مولتی‌متر و نقشه سیم‌کشی همان ECU مشخص می‌شود؛ این فهرست راهنمای بازرسی است، نه تشخیص نهایی.",
                    Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/* ---------------- LIVE ---------------- */
@Composable
fun LiveScreen(vm: DiagViewModel) {
    val live by vm.live.collectAsState(); val history by vm.history.collectAsState()
    val selected by vm.selectedPids.collectAsState(); val isLive by vm.isLive.collectAsState()
    val stage by vm.stage.collectAsState(); val unavailable by vm.unavailablePids.collectAsState()
    val demo by vm.isDemo.collectAsState()
    var chartMode by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    val byPidDef = live.associateBy { it.pid.pid }
    val gaugePids = selected.filter { it.pid in listOf(0x0C, 0x0D, 0x05) }
    val restPids = selected.filterNot { it.pid in listOf(0x0C, 0x0D, 0x05) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionTitle("داشبورد داده زنده")
            if (demo) AssistChip(onClick = {}, label = { Text("حالت دمو — مقادیر واقعی خودرو نیستند") })
            DyCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Button(enabled = stage == ConnectionStage.SESSION_READY, onClick = { vm.toggleLive(!isLive) },
                        colors = ButtonDefaults.buttonColors(containerColor = if (isLive) StatusBad else PetrolAccent)) {
                        Text(if (isLive) "توقف پایش" else "شروع پایش زنده")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("نمودار"); Switch(checked = chartMode, onCheckedChange = { chartMode = it }); Text("گیج")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { editing = !editing }) { Text("شخصی‌سازی سنسورها") }
                    OutlinedButton(enabled = history.isNotEmpty(), onClick = { vm.saveRecording() }) { Text("ذخیره ضبط") }
                }
                if (stage != ConnectionStage.SESSION_READY) Text("برای داده زنده ابتدا اتصال ECU را کامل کنید.", color = StatusBad, style = MaterialTheme.typography.bodySmall)
                Text("نمونه‌برداری ترتیبی و تطبیقی است تا آداپتور ELM327 Mini اشباع نشود.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (editing) item {
            DyCard {
                Text("افزودن/حذف و جابه‌جایی سنسورها", fontWeight = FontWeight.Bold)
                PidDefinitions.ALL.forEach { def ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = selected.contains(def), onCheckedChange = { on ->
                            vm.selectedPids.value = if (on) selected + def else selected - def
                        })
                        Text(def.nameFa, Modifier.weight(1f))
                        if (selected.contains(def)) {
                            IconButton(onClick = {
                                val i = selected.indexOf(def); if (i > 0) vm.selectedPids.value = selected.toMutableList().also { it.removeAt(i); it.add(i - 1, def) }
                            }) { Icon(Icons.Filled.KeyboardArrowUp, "بالا") }
                            IconButton(onClick = {
                                val i = selected.indexOf(def); if (i >= 0 && i < selected.lastIndex) vm.selectedPids.value = selected.toMutableList().also { it.removeAt(i); it.add(i + 1, def) }
                            }) { Icon(Icons.Filled.KeyboardArrowDown, "پایین") }
                        }
                        LtrText("PID %02X".format(def.pid))
                    }
                }
            }
        }
        gridSection(gaugePids, byPidDef, history, chartMode, unavailable)?.let { item { it() } }
        items(restPids.chunked(2)) { rowPids ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowPids.forEach { def ->
                    SensorCard(def, byPidDef[def.pid]?.value, history[def.pid], chartMode,
                        def.pid in unavailable, Modifier.weight(1f))
                }
                if (rowPids.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (selected.isEmpty()) item { DyCard { Text("سنسوری انتخاب نشده است؛ از «شخصی‌سازی سنسورها» اضافه کنید.") } }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
private fun gridSection(
    defs: List<PidDefinition>, values: Map<Int, LivePoint>, history: Map<Int, List<Double>>,
    chartMode: Boolean, unavailable: Set<Int>
): (@Composable () -> Unit)? {
    if (defs.isEmpty()) return null
    return {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            defs.take(2).forEach { def ->
                Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Box(Modifier.padding(10.dp)) {
                        val accent = when (def.pid) { 0x0C -> ElectricBlue; 0x0D -> Turquoise; else -> StatusWarn }
                        if (chartMode) TrendChart(history[def.pid] ?: emptyList(), accent, Modifier.fillMaxWidth().height(90.dp))
                        else CockpitGauge(def.nameFa, values[def.pid]?.value, def.unit, def.min, def.max, accent,
                            redlineFrom = if (def.pid == 0x0C) 5500.0 else null)
                    }
                }
            }
            if (defs.size == 1) Spacer(Modifier.weight(1f))
        }
        defs.drop(2).forEach { def ->
            SensorCard(def, values[def.pid]?.value, history[def.pid], chartMode, def.pid in unavailable, Modifier.fillMaxWidth())
        }
        Unit
    }
}
@Composable
fun SensorCard(def: PidDefinition, value: Double?, hist: List<Double>?, chartMode: Boolean, unavailable: Boolean, modifier: Modifier = Modifier) {
    Card(shape = RoundedCornerShape(20.dp), modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(def.nameFa, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                StatusDot(active = value != null, good = !unavailable)
            }
            if (value != null && value.isFinite()) {
                Text("${faNum(value, if (def.unit == "V") 2 else 1)} ${def.unit}",
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                LinearProgressIndicator(progress = { ValueSafety.fraction(value, def.min, def.max) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
                if (chartMode) TrendChart(hist ?: emptyList(), Turquoise, Modifier.fillMaxWidth().height(54.dp))
            } else {
                Text(if (unavailable) "در دسترس نیست / پشتیبانی نمی‌شود" else "در انتظار داده…", color = StatusBad, style = MaterialTheme.typography.bodySmall)
            }
            Row { LtrText("PID %02X".format(def.pid)); Text(" • ${def.nameEn}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/* ---------------- CRASH DIAGNOSTICS ---------------- */
@Composable
fun CrashDiagnosticsScreen() {
    val context = LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var crashText by remember { mutableStateOf<String?>(null) }
    var logText by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableStateOf(0) }
    LaunchedEffect(refreshKey) {
        crashText = CrashLogger.lastCrashText()
        logText = CrashLogger.recentLogText()
    }
    fun fullReport(): String = CrashLogger.buildFullReport("1.2.2 (5)")
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionTitle("گزارش خطا و عیب‌یابی")
            Text("این گزارش فقط روی گوشی شما ذخیره می‌شود و شامل رمز، PIN بلوتوث یا داده شخصی نیست. آخرین عملیات قبل از هر کرش هم ثبت می‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                Button(onClick = {
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(fullReport()))
                    notice = "گزارش کامل کپی شد؛ می‌توانید آن را هرجا Paste کنید."
                }) { Icon(Icons.Filled.ContentCopy, null); Spacer(Modifier.width(6.dp)); Text("کپی گزارش کامل") }
                OutlinedButton(onClick = {
                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_SUBJECT, "DiagYar Diagnostic Report")
                        putExtra(android.content.Intent.EXTRA_TEXT, fullReport())
                    }
                    runCatching { context.startActivity(android.content.Intent.createChooser(intent, "اشتراک گزارش دیاگ‌یار")) }
                }) { Icon(Icons.Filled.Share, null); Spacer(Modifier.width(6.dp)); Text("اشتراک") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { refreshKey++ }) { Text("به‌روزرسانی") }
                OutlinedButton(onClick = { confirmClear = true }) { Text("پاک کردن گزارش‌ها") }
            }
            notice?.let { Text(it, color = StatusGood, style = MaterialTheme.typography.bodySmall) }
        }
        item { SectionTitle("آخرین خطای ثبت‌شده (Uncaught)") }
        if (crashText == null) item { DyCard { Text("خوشبختانه تاکنون کرش ثبت نشده است. اگر برنامه بسته شود، جزئیات دقیق (نوع خطا، پیام، Stack Trace، زمان، نخ و عملیات جاری) بعد از اجرای دوباره همین‌جا نمایش داده می‌شود.") } }
        crashText?.let { ct ->
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(14.dp)) { LtrText(ct) }
                }
            }
        }
        item { SectionTitle("لاگ عملیات عیب‌یابی") }
        if (logText.isBlank()) item { DyCard { Text("هنوز رویدادی ثبت نشده است. شروع اسکن، ارسال/دریافت Mode 03/07/0A، VIN، Freeze Frame، ذخیره جلسه و خطاها اینجا با زمان ثبت می‌شوند.") } }
        else item { DyCard { LtrText(logText) } }
        item { Spacer(Modifier.height(16.dp)) }
    }
    if (confirmClear) {
        AlertDialog(onDismissRequest = { confirmClear = false },
            title = { Text("پاک کردن گزارش‌ها؟") },
            text = { Text("فقط فایل‌های لاگ و گزارش کرش پاک می‌شوند. جلسه‌های عیب‌یابی، خودروها و پایگاه داده دست نمی‌خورند.") },
            confirmButton = { Button(onClick = { confirmClear = false; CrashLogger.clear(); refreshKey++; notice = "گزارش‌ها پاک شدند." }) { Text("بله، پاک شود") } },
            dismissButton = { OutlinedButton(onClick = { confirmClear = false }) { Text("انصراف") } })
    }
}

@Composable
fun HelpScreen() {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionTitle("راهنمای استفاده")
            DyCard {
                Text("۱) اتصال به دستگاه", fontWeight = FontWeight.Bold)
                Text("آداپتور ELM327 را به سوکت OBD خودرو (معمولاً زیر داشبورد سمت راننده) وصل کنید، سوئیچ را روی ON بگذارید و از بخش «اتصال آداپتور» دستگاه جفت‌شده را انتخاب کنید.")
            }
            DyCard {
                Text("۲) شروع عیب‌یابی", fontWeight = FontWeight.Bold)
                Text("وقتی هر پنج مرحله اتصال کامل شد و وضعیت «جلسه عیب‌یابی آماده است» را دیدید، از زبانه «عیب‌یابی» دکمه «شروع اسکن ECU» را بزنید. اسکن شامل خطاهای ذخیره‌شده (Mode 03)، در انتظار (Mode 07)، دائمی (Mode 0A)، شماره VIN و Freeze Frame است.")
            }
            DyCard {
                Text("۳) معنی کدهای خطا", fontWeight = FontWeight.Bold)
                Text("روی هر کد خطا بزنید تا شرح فارسی، علل احتمالی و گام‌های بازرسی را ببینید. «علل احتمالی» تشخیص قطعی نیست؛ تشخیص نهایی با تست قطعه و نقشه سیم‌کشی انجام می‌شود.")
            }
            DyCard {
                Text("۴) پاک کردن خطا", fontWeight = FontWeight.Bold)
                Text("پاک‌کردن کد (Mode 04) فقط بعد از تعمیر معنا دارد؛ علت خرابی را رفع نمی‌کند و Freeze Frame را هم پاک می‌کند.")
            }
            DyCard {
                Text("۵) نکات مهم", fontWeight = FontWeight.Bold)
                Text("• اتصال بلوتوث به‌تنهایی یعنی اتصال به ECU نیست.\n• ELM327 استاندارد فقط ECU موتور را می‌خواند؛ ABS، ایربگ و گیربکس ابزار اختصاصی می‌خواهند.\n• در خودروهای قدیمی K-Line، کلون‌های ضعیف V2.1 ممکن است پاسخ ندهند.")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun AboutScreen() {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SectionTitle("درباره دیاگ‌یار")
            DyCard {
                Text("DiagYar — دیاگ‌یار", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("سامانه عیب‌یابی خودروهای داخلی ایران (تارا، دنا، سمند، پژو پارس، سورن) با آداپتور Bluetooth ELM327.")
                Text("نسخه برنامه: ۱٫۲٫۲ (۵)", style = MaterialTheme.typography.bodySmall)
                Text("پکیج: com.diagyar.app", style = MaterialTheme.typography.bodySmall)
            }
            DyCard {
                Text("قابلیت‌ها", fontWeight = FontWeight.Bold)
                Text("• OBD-II استاندارد واقعی: خطاها، داده زنده، Freeze Frame و VIN (در صورت پشتیبانی ECU)\n• تست سازگاری آداپتور و هشدار کلون\n• سوابق و گزارش PDF\n• گزارش خطای داخلی برای عیب‌یابی برنامه")
            }
            DyCard {
                Text("محدودیت‌های صادقانه", fontWeight = FontWeight.Bold)
                Text("• ABS، ایربگ (SRS)، BCM و گیربکس با ELM327 استاندارد قابل خواندن نیستند و در برنامه «پیاده‌سازی نشده» اعلام می‌شوند.\n• همه داده‌ها روی گوشی می‌مانند؛ بدون حساب، سرور و تبلیغات.\n• خواندن VIN به پشتیبانی ECU خودرو بستگی دارد.", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/* ---------------- MORE (hub + secondary pages) ---------------- */
@Composable
fun MoreScreen(vm: DiagViewModel, hasPermission: Boolean, requestPermission: () -> Unit, dark: Boolean, setDark: (Boolean) -> Unit, page: MorePage, setPage: (MorePage) -> Unit) {
    when (page) {
        MorePage.MENU -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { SectionTitle("بیشتر") }
            listOf(
                Triple("اتصال آداپتور", "جفت‌سازی، انتخاب و مدیریت اتصال ELM327", MorePage.CONNECT),
                Triple("تست آداپتور", "سازگاری ELM327 و هشدار کلون", MorePage.TEST),
                Triple("گزارش سلامت", "خلاصه آخرین اسکن و خروجی PDF", MorePage.REPORT),
                Triple("عیب‌یابی پیشرفته", "وضعیت ماژول‌های اختصاصی هر خودرو", MorePage.ENHANCED),
                Triple("سوابق", "جلسه‌ها و ضبط‌های قبلی", MorePage.HISTORY),
                Triple("لاگ پیشرفته", "فرمان‌های خام ELM327 (فنی)", MorePage.DEBUG),
                Triple("گزارش خطا و عیب‌یابی", "کرش‌ها، لاگ عملیات، کپی و اشتراک گزارش", MorePage.DIAGNOSTICS),
                Triple("راهنما و آموزش", "اتصال، اسکن، معنی کدها و نکات مهم", MorePage.HELP),
                Triple("درباره دیاگ‌یار", "نسخه، قابلیت‌ها و محدودیت‌های فنی", MorePage.ABOUT),
                Triple("تنظیمات", "تم، دمو و فاصله نمونه‌برداری", MorePage.SETTINGS),
            ).forEach { (t, s, target) ->
                item {
                    DyCard(Modifier.clickable { setPage(target) }) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column { Text(t, fontWeight = FontWeight.Bold); Text(s, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            Icon(Icons.Filled.ChevronLeft, null)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
        MorePage.CONNECT -> { BackBar(MorePage.CONNECT.titleFa) { setPage(MorePage.MENU) }; ConnectScreen(vm, hasPermission, requestPermission) }
        MorePage.TEST -> { BackBar(MorePage.TEST.titleFa) { setPage(MorePage.MENU) }; AdapterTestScreen(vm) }
        MorePage.HISTORY -> { BackBar(MorePage.HISTORY.titleFa) { setPage(MorePage.MENU) }; HistoryScreen(vm) }
        MorePage.REPORT -> { BackBar(MorePage.REPORT.titleFa) { setPage(MorePage.MENU) }; ReportScreen(vm) }
        MorePage.ENHANCED -> { BackBar(MorePage.ENHANCED.titleFa) { setPage(MorePage.MENU) }; EnhancedScreen(vm) }
        MorePage.DEBUG -> { BackBar(MorePage.DEBUG.titleFa) { setPage(MorePage.MENU) }; DebugLogScreen(vm) }
        MorePage.DIAGNOSTICS -> { BackBar(MorePage.DIAGNOSTICS.titleFa) { setPage(MorePage.MENU) }; CrashDiagnosticsScreen() }
        MorePage.HELP -> { BackBar(MorePage.HELP.titleFa) { setPage(MorePage.MENU) }; HelpScreen() }
        MorePage.ABOUT -> { BackBar(MorePage.ABOUT.titleFa) { setPage(MorePage.MENU) }; AboutScreen() }
        MorePage.SETTINGS -> { BackBar(MorePage.SETTINGS.titleFa) { setPage(MorePage.MENU) }; SettingsScreen(vm, dark, setDark) { setPage(MorePage.DIAGNOSTICS) } }
    }
}
@Composable
fun BackBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowForward, "بازگشت") }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun EnhancedScreen(vm: DiagViewModel) {
    val profile by vm.profile.collectAsState()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("فقط قابلیت مستند نمایش داده می‌شود. در این نسخه هیچ فرمان نوشتنی (فعال‌سازی، ریست، کدگذاری، پروگرام) وجود ندارد.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(profile?.modules ?: emptyList()) { m ->
            val isEngine = m.module.contains("موتور")
            DyCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(m.module, fontWeight = FontWeight.Bold)
                    AssistChip(onClick = {}, label = { Text(if (isEngine) "فعال: OBD-II استاندارد" else "پیاده‌سازی نشده") })
                }
                Text("پروتکل: ${m.protocol}", style = MaterialTheme.typography.bodySmall)
                Text("خواندن خطا: ${m.readDtc.fa} • داده اختصاصی: ${m.liveData.fa}", style = MaterialTheme.typography.bodySmall)
                Text(m.noteFa, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!isEngine) Text("دلیل: آدرس و سرویس اختصاصی این ماژول برای ELM327 تأیید نشده است.", color = StatusWarn, style = MaterialTheme.typography.labelSmall)
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun ReportScreen(vm: DiagViewModel) {
    val sessions by vm.sessions.collectAsState(); val context = LocalContext.current
    var msg by remember { mutableStateOf<String?>(null) }
    val latest = sessions.firstOrNull()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("گزارش فقط از داده واقعی اسکن ساخته می‌شود؛ «درصد سلامت» ساختگی تولید نمی‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (latest == null) item { DyCard { Text("هنوز اسکنی ثبت نشده است.") } }
        latest?.let { s ->
            item {
                DyCard {
                    Text(s.vehicleLabel, fontWeight = FontWeight.Bold)
                    Row { Text("VIN: "); if (s.vin != null) LtrText(s.vin) else Text("خوانده نشد") }
                    Text("آداپتور: ${s.adapterName} • پروتکل: ${s.protocol}")
                    Text("ذخیره‌شده: ${s.storedDtcs.ifBlank { "ندارد" }}")
                    Text("در انتظار: ${s.pendingDtcs.ifBlank { "ندارد" }}")
                    Text("دائمی: ${s.permanentDtcs.ifBlank { "ندارد" }}")
                    if (s.isDemo) Text("جلسه دمو (داده ساختگی)", color = StatusBad)
                    Text("بررسی‌نشده با ELM327 استاندارد: ABS، ایربگ، BCM، گیربکس.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = {
                        val f = PdfExporter.export(context, s, listOf("ماژول‌های بررسی‌نشده: ABS/SRS/BCM/TCM"))
                        msg = "PDF ذخیره شد: ${f.absolutePath}"
                    }, modifier = Modifier.padding(top = 8.dp)) { Text("خروجی PDF") }
                    msg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun HistoryScreen(vm: DiagViewModel) {
    val sessions by vm.sessions.collectAsState(); val recordings by vm.recordings.collectAsState()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { SectionTitle("جلسه‌های اسکن") }
        if (sessions.isEmpty()) item { DyCard { Text("سابقه‌ای وجود ندارد.") } }
        items(sessions) { s ->
            DyCard {
                Text(s.vehicleLabel, fontWeight = FontWeight.Bold)
                Text("خطاها: ${s.storedDtcs.ifBlank { "ندارد" }}", style = MaterialTheme.typography.bodySmall)
                Text(if (s.isDemo) "جلسه دمو" else "جلسه واقعی", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { SectionTitle("ضبط‌های داده زنده") }
        if (recordings.isEmpty()) item { DyCard { Text("ضبطی وجود ندارد.") } }
        items(recordings) { r ->
            DyCard { Text("${r.pidName} — ${r.sessionLabel}"); Text("نمونه: ${faNum(r.valuesCsv.split(",").size)}", style = MaterialTheme.typography.bodySmall) }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun SettingsScreen(vm: DiagViewModel, dark: Boolean, setDark: (Boolean) -> Unit, openDiagnostics: () -> Unit = {}) {
    val demoPref by vm.settings.demoMode.collectAsState(initial = false)
    val scope = rememberCoroutineScope()
    var poll by remember { mutableStateOf(250f) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            DyCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("تم تاریک"); Switch(checked = dark, onCheckedChange = setDark)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("حالت دمو (برچسب‌دار)"); Switch(checked = demoPref, onCheckedChange = { v -> scope.launch { runCatching { vm.settings.setDemo(v) } } })
                }
            }
            DyCard {
                Text("فاصله پایه نمونه‌برداری: ${faNum(poll.toDouble())} ms")
                Slider(value = poll, onValueChange = { poll = it; scope.launch { runCatching { vm.settings.setPoll(it.toLong()) } } }, valueRange = 150f..800f)
                Text("فاصله واقعی به‌صورت تطبیقی با تعداد سنسورها تنظیم می‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DyCard(Modifier.clickable { openDiagnostics() }) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("گزارش خطا و عیب‌یابی", fontWeight = FontWeight.Bold)
                        Text("مشاهده کرش‌ها و لاگ اسکن، کپی گزارش کامل برای ارسال", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Filled.ChevronLeft, null)
                }
            }
            SectionTitle("حریم خصوصی")
            DyCard { Text("همه داده‌ها روی گوشی می‌مانند (Room/DataStore). بدون حساب، سرور، Firebase و آنالیتیکس. فقط مجوز بلوتوث درخواست می‌شود.") }
            SectionTitle("درباره")
            DyCard { Text("DiagYar — OBD-II استاندارد واقعی + پایگاه پژوهشی ECU خودروهای داخلی. قابلیت اختصاصی فقط پس از تأیید مستند و تست سخت‌افزاری فعال می‌شود.") }
            Spacer(Modifier.height(16.dp))
        }
    }
}
