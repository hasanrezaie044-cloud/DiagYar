package com.diagyar.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diagyar.app.core.*
import com.diagyar.app.elm.ConnectionStage
import com.diagyar.app.report.PdfExporter
import com.diagyar.app.vehicle.*
import kotlinx.coroutines.launch

fun faNum(v: Double, decimals: Int = 0): String {
    val s = "%.${decimals}f".format(v)
    val digits = charArrayOf('۰','۱','۲','۳','۴','۵','۶','۷','۸','۹')
    return s.map { c -> if (c.isDigit()) digits[c - '0'] else if (c == '.') '٫' else c }.joinToString("")
}
fun faNum(v: Int): String = faNum(v.toDouble(), 0)
fun faNum(v: Long): String = faNum(v.toDouble(), 0)

enum class Screen(val titleFa: String, val icon: ImageVector) {
    HOME("خانه", Icons.Filled.Home), VEHICLE("خودرو", Icons.Filled.DirectionsCar),
    CONNECT("اتصال", Icons.Filled.Bluetooth), TEST("تست آداپتور", Icons.Filled.Speed),
    SCAN("خطاها", Icons.Filled.Warning), LIVE("داده زنده", Icons.Filled.ShowChart),
    ENHANCED("عیب‌یابی پیشرفته", Icons.Filled.Build), REPORT("گزارش سلامت", Icons.Filled.Assessment),
    HISTORY("سوابق", Icons.Filled.History), SETTINGS("تنظیمات", Icons.Filled.Settings)
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
}
@Composable
fun InfoCard(content: @Composable ColumnScope.() -> Unit) {
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), content = { Column(Modifier.padding(16.dp), content = content) })
}

@Composable
fun HomeScreen(vm: DiagViewModel, go: (Screen) -> Unit) {
    val stage by vm.stage.collectAsState(); val profile by vm.profile.collectAsState()
    val demo by vm.isDemo.collectAsState(); val scan by vm.scan.collectAsState()
    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("DiagYar — دیاگ‌یار", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("سامانه حرفه‌ای عیب‌یابی خودروهای داخلی ایران", style = MaterialTheme.typography.bodyMedium)
            if (demo) AssistChip(onClick = {}, label = { Text("حالت دمو فعال است — داده‌ها واقعی نیستند") })
            Spacer(Modifier.height(12.dp))
            InfoCard {
                Text("وضعیت اتصال", fontWeight = FontWeight.Bold)
                Text(stage.fa)
                LinearProgressIndicator(
                    progress = { (stage.ordinal + 1) / 5f },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                Text("بلوتوث متصل‌شدن به‌تنهایی به معنی اتصال به ECU نیست؛ هر ۵ مرحله باید کامل شود.", style = MaterialTheme.typography.bodySmall)
            }
            InfoCard {
                Text("خودروی انتخاب‌شده", fontWeight = FontWeight.Bold)
                Text(profile?.let { "${it.manufacturerFa} ${it.modelFa} — ${it.trimFa}" } ?: "انتخاب نشده")
                Text(profile?.let { "موتور ${it.engineCode} • ECU: ${it.ecuManufacturer} ${it.ecuFamily}" } ?: "")
                Text("سطح اطمینان داده: ${profile?.confidence?.fa ?: "—"}", style = MaterialTheme.typography.bodySmall)
                Button(onClick = { go(Screen.VEHICLE) }, modifier = Modifier.padding(top = 8.dp)) { Text("تغییر خودرو") }
            }
            SectionTitle("دسترسی سریع")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { go(Screen.CONNECT) }, modifier = Modifier.weight(1f)) { Text("اتصال آداپتور") }
                Button(onClick = { go(Screen.SCAN) }, modifier = Modifier.weight(1f)) { Text("خواندن خطا") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { go(Screen.LIVE) }, modifier = Modifier.weight(1f)) { Text("داده زنده") }
                Button(onClick = { go(Screen.REPORT) }, modifier = Modifier.weight(1f)) { Text("گزارش سلامت") }
            }
            scan?.let { s ->
                SectionTitle("آخرین اسکن")
                InfoCard {
                    Text("خطاهای ذخیره‌شده: ${faNum(s.stored.size)} • در انتظار: ${faNum(s.pending.size)} • دائمی: ${faNum(s.permanent.size)}")
                    Text("VIN: ${s.vin ?: "خوانده نشد"}")
                }
            }
            SectionTitle("صداقت فنی دیاگ‌یار")
            InfoCard {
                Text("• ELM327 استاندارد فقط به ECU موتور از مسیر OBD-II دسترسی دارد.\n• ABS، ایربگ، BCM و گیربکس معمولاً پروتکل اختصاصی می‌خواهند و تا وقتی تأیید نشده‌اند «پیاده‌سازی نشده» نمایش داده می‌شوند.\n• هر پروفایل خودرو سطح اطمینان (تأییدشده/مستند/گزارش‌شده/نامشخص) دارد.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun VehicleScreen(vm: DiagViewModel) {
    val selected by vm.profile.collectAsState()
    var family by remember { mutableStateOf<String?>(null) }
    var engine by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("انتخاب خودرو", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("سازنده ← مدل ← نسخه ← موتور ← گیربکس ← ECU (اختیاری). لازم نیست مدل ECU را بدانید؛ از روی نسخه خودرو پیشنهاد داده می‌شود و خودرو هنگام اتصال تلاش می‌کند ECU را خودکار شناسایی کند.", style = MaterialTheme.typography.bodySmall)
            SectionTitle("۱) مدل خودرو")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VehicleDatabase.families().forEach { f ->
                    FilterChip(selected = family == f, onClick = { family = if (family == f) null else f; engine = null }, label = { Text(f) })
                }
            }
        }
        val filtered = VehicleDatabase.PROFILES.filter { (family == null || it.modelFa == family) && (engine == null || it.engineCode == engine) }
        item {
            SectionTitle("۲) موتور")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                VehicleDatabase.PROFILES.filter { family == null || it.modelFa == family }.map { it.engineCode }.distinct().forEach { e ->
                    FilterChip(selected = engine == e, onClick = { engine = if (engine == e) null else e }, label = { Text(e) })
                }
            }
            SectionTitle("۳) نسخه دقیق")
        }
        items(filtered) { p ->
            Card(shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { vm.selectProfile(p) },
                colors = CardDefaults.cardColors(containerColor = if (selected?.id == p.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp)) {
                    Text("${p.manufacturerFa} ${p.modelFa} — ${p.trimFa}", fontWeight = FontWeight.Bold)
                    Text("موتور: ${p.engineCode} (${faNum(p.displacementCc)} سی‌سی) • ${p.fuelFa} • ${p.transmissionFa}")
                    Text("سال تولید: ${faNum(p.yearFrom)} تا ${p.yearTo?.let { faNum(it) } ?: "ادامه دارد"}")
                    Text("ECU: ${p.ecuManufacturer} — ${p.ecuFamily}")
                    Text("پروتکل: ${p.protocols.joinToString("، ")}")
                    AssistChip(onClick = {}, label = { Text("اطمینان: ${p.confidence.fa}") })
                    if (p.confidence == Confidence.UNKNOWN || p.confidence == Confidence.REPORTED)
                        Text("هشدار عدم قطعیت: ECU این نسخه به‌طور قطعی شناسایی نشده است. قبل از هر اقدامی، موتور و تیپ خودرو را تأیید کنید.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Text("محدودیت: ${p.limitationsFa}", style = MaterialTheme.typography.bodySmall)
                    Text("منابع: ${p.sources.joinToString("؛ ")}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun ConnectScreen(vm: DiagViewModel, hasPermission: Boolean, requestPermission: () -> Unit) {
    val stage by vm.stage.collectAsState(); val busy by vm.busy.collectAsState()
    val error by vm.error.collectAsState(); val log by vm.commLog.collectAsState()
    var devices by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var chosen by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("اتصال به آداپتور ELM327", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("مراحل: ۱) قطع ۲) بلوتوث متصل ۳) ELM پاسخ‌گو ۴) ECU شناسایی‌شده ۵) آماده عیب‌یابی")
            InfoCard { Text("وضعیت فعلی: ${stage.fa}", fontWeight = FontWeight.Bold) }
            if (!hasPermission) {
                Button(onClick = requestPermission) { Text("دادن مجوز بلوتوث (اندروید ۱۲+)") }
            }
            Button(onClick = { devices = vm.pairedDevices() }) { Text("نمایش آداپتورهای جفت‌شده") }
            Text("ابتدا آداپتور را از تنظیمات بلوتوث گوشی جفت (Pair) کنید؛ معمولاً با نام OBDII یا ELM327 دیده می‌شود.", style = MaterialTheme.typography.bodySmall)
        }
        items(devices) { (name, addr) ->
            Card(Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable { chosen = addr },
                colors = CardDefaults.cardColors(containerColor = if (chosen == addr) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp)) { Text(name, fontWeight = FontWeight.Bold); Text(addr) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy && (chosen != null), onClick = { chosen?.let { vm.connect(it, false) } }) { Text(if (busy) "در حال اتصال…" else "اتصال واقعی") }
                OutlinedButton(enabled = !busy, onClick = { vm.connect(null, true) }) { Text("حالت دمو (بدون خودرو)") }
                OutlinedButton(onClick = { vm.disconnect() }) { Text("قطع اتصال") }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
            SectionTitle("لاگ ارتباط (ELM327)")
            InfoCard {
                if (log.isEmpty()) Text("هنوز فرمانی ارسال نشده است.")
                log.takeLast(40).forEach { Text("${it.direction}: ${it.text}", style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

@Composable
fun AdapterTestScreen(vm: DiagViewModel) {
    val result by vm.adapterTest.collectAsState(); val busy by vm.busy.collectAsState()
    val stage by vm.stage.collectAsState()
    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("تست سازگاری آداپتور ELM327", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("مشخص می‌کند آداپتور واقعی پاسخ می‌دهد یا کلون ناقص است، کدام فرمان‌های AT پشتیبانی می‌شوند و ECU واقعاً در دسترس هست یا نه.")
            Button(enabled = stage.ordinal >= 2 && !busy, onClick = { vm.runAdapterTest() }) { Text("شروع تست آداپتور") }
            if (stage.ordinal < 2) Text("ابتدا از صفحه «اتصال» به آداپتور وصل شوید.", color = MaterialTheme.colorScheme.error)
        }
        result?.let { r ->
            item {
                InfoCard {
                    Text("شناسه آداپتور: ${r.identity}"); Text("پاسخ‌گویی: ${if (r.responds) "بله" else "خیر"}")
                    Text("ECU در دسترس: ${if (r.ecuAvailable) "بله" else "خیر"}"); Text("پروتکل: ${r.protocol}")
                    Text("میانگین زمان پاسخ: ${faNum(r.avgResponseMs)} میلی‌ثانیه"); Text("پایداری ارتباط: ${faNum(r.stabilityPercent)}٪")
                    Text("VIN: ${r.vin ?: "خوانده نشد"}")
                    SectionTitle("فرمان‌های AT")
                    r.initResults.forEach { (cmd, ok) -> Text("$cmd : ${if (ok) "پشتیبانی می‌شود" else "پشتیبانی نمی‌شود"}") }
                    if (r.unsupported.isNotEmpty()) Text("فرمان‌های بدون پشتیبانی: ${r.unsupported.joinToString(", ")}")
                    if (r.cloneWarning) Text("هشدار: رفتار این آداپتور شبیه کلون‌های ناقص V2.1 است (برخی فرمان‌ها پاسخ نمی‌دهند یا پاسخ ناپایدار است). برای خودروهای K-Line قدیمی ممکن است قابل اعتماد نباشد.", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun ScanScreen(vm: DiagViewModel) {
    val scan by vm.scan.collectAsState(); val busy by vm.busy.collectAsState()
    val stage by vm.stage.collectAsState(); val scope = rememberCoroutineScope()
    var selectedCode by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var clearedMsg by remember { mutableStateOf<String?>(null) }
    if (selectedCode != null) {
        DtcDetailScreen(code = selectedCode!!, onBack = { selectedCode = null }); return
    }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("کدهای خطا (DTC)", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = stage == ConnectionStage.SESSION_READY && !busy, onClick = { vm.runScan() }) { Text("اسکن ECU موتور") }
                OutlinedButton(enabled = scan != null && !busy, onClick = { confirmClear = true }) { Text("پاک کردن خطاها (Mode 04)") }
            }
            if (stage != ConnectionStage.SESSION_READY) Text("برای اسکن، ابتدا اتصال را تا مرحله «جلسه عیب‌یابی آماده است» کامل کنید.", color = MaterialTheme.colorScheme.error)
            clearedMsg?.let { Text(it) }
            Text("پاک‌کردن خطا، علت خرابی را رفع نمی‌کند و داده‌های Freeze Frame و آمادگی (Readiness) را هم پاک می‌کند.", style = MaterialTheme.typography.bodySmall)
        }
        scan?.let { s ->
            item {
                SectionTitle("اطلاعات خودرو"); InfoCard {
                    Text("VIN: ${s.vin ?: "از این ECU خوانده نشد"}")
                    if (s.freezeFrame.isNotEmpty()) { Text("داده Freeze Frame (لحظه ثبت خطا):", fontWeight = FontWeight.Bold); s.freezeFrame.forEach { (k, v) -> Text("$k : ${faNum(v, 1)}") } }
                    else Text("Freeze Frame در دسترس نبود.")
                }
            }
            fun group(title: String, codes: List<String>, status: DtcStatus) {
                item { SectionTitle("$title (${faNum(codes.size)})") }
                if (codes.isEmpty()) item { Text("موردی یافت نشد.") }
                items(codes) { code ->
                    val info = DtcDatabase.lookup(code)
                    Card(Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable { selectedCode = code },
                        shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(code, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(info.titleFa); Text("وضعیت: ${status.fa} • شدت: ${info.severity.fa}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            group("خطاهای ذخیره‌شده (Mode 03)", s.stored, DtcStatus.STORED)
            group("خطاهای در انتظار تأیید (Mode 07)", s.pending, DtcStatus.PENDING)
            group("خطاهای دائمی (Mode 0A)", s.permanent, DtcStatus.PERMANENT)
        }
    }
    if (confirmClear) {
        AlertDialog(onDismissRequest = { confirmClear = false },
            title = { Text("پاک کردن کدهای خطا؟") },
            text = { Text("این کار کدهای آلایندگی و Freeze Frame را از ECU موتور پاک می‌کند. فقط وقتی انجام دهید که تعمیر انجام شده یا قبل از تست مجدد رانندگی می‌خواهید پاک کنید.") },
            confirmButton = { Button(onClick = { confirmClear = false; scope.launch { clearedMsg = if (vm.clearDtcs()) "فرمان پاک‌سازی ارسال شد. پس از رانندگی دوباره اسکن کنید." else "ECU پاک‌سازی را تأیید نکرد." } }) { Text("بله، پاک شود") } },
            dismissButton = { OutlinedButton(onClick = { confirmClear = false }) { Text("انصراف") } })
    }
}

@Composable
fun DtcDetailScreen(code: String, onBack: () -> Unit) {
    val info = remember(code) { DtcDatabase.lookup(code) }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item {
            OutlinedButton(onClick = onBack) { Text("بازگشت") }
            Text(info.code, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(info.titleFa, style = MaterialTheme.typography.titleMedium)
            InfoCard { Text("شرح فنی", fontWeight = FontWeight.Bold); Text(info.descriptionFa) }
            InfoCard { Text("شدت: ${info.severity.fa} • سنسور/داده مرتبط: ${info.relatedSensor}") }
            SectionTitle("علل احتمالی (تشخیص قطعی نیست)")
            info.causesFa.forEach { Text("• $it") }
            SectionTitle("گام‌های پیشنهادی بازرسی")
            info.stepsFa.forEachIndexed { i, s -> Text("${faNum(i + 1)}. $s") }
            Text("توجه: «علل احتمالی» حدس مهندسی بر پایه الگوی خطاست، نه تشخیص قطعی. تشخیص نهایی با تست قطعه و نقشه سیم‌کشی همان خودرو انجام می‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
fun MiniChart(values: List<Double>, color: Color) {
    Canvas(Modifier.fillMaxWidth().height(90.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp)).padding(4.dp)) {
        if (values.size < 2) return@Canvas
        val min = values.min(); val max = values.max(); val range = (max - min).coerceAtLeast(0.001)
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = size.width * i / (values.size - 1)
            val y = size.height - ((v - min) / range).toFloat() * size.height
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 3f))
        drawCircle(color, radius = 4f, center = Offset(size.width, size.height - ((values.last() - min) / range).toFloat() * size.height))
    }
}

@Composable
fun LiveScreen(vm: DiagViewModel) {
    val live by vm.live.collectAsState(); val history by vm.history.collectAsState()
    val selected by vm.selectedPids.collectAsState(); val isLive by vm.isLive.collectAsState()
    val stage by vm.stage.collectAsState()
    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("داشبورد داده زنده", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("فقط PIDهایی نمایش داده می‌شوند که ECU خودرو واقعاً پشتیبانی می‌کند (PID 00/20/40). مقدار ساخته نمی‌شود.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = stage == ConnectionStage.SESSION_READY, onClick = { vm.toggleLive(!isLive) }) { Text(if (isLive) "توقف" else "شروع پایش زنده") }
                OutlinedButton(enabled = history.isNotEmpty(), onClick = { vm.saveRecording() }) { Text("ذخیره ضبط") }
            }
            SectionTitle("انتخاب سنسورها")
            PidDefinitions.ALL.forEach { def ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = selected.contains(def), onCheckedChange = { on ->
                        vm.selectedPids.value = if (on) selected + def else selected - def
                    })
                    Text("${def.nameFa} (${def.nameEn}) — PID %02X".format(def.pid))
                }
            }
            SectionTitle("مقادیر فعلی")
        }
        if (live.isEmpty()) item { Text("داده‌ای دریافت نشده است. پایش را شروع کنید.") }
        items(live) { point ->
            val frac = ((point.value - point.pid.min) / (point.pid.max - point.pid.min)).toFloat().coerceIn(0f, 1f)
            InfoCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(point.pid.nameFa, fontWeight = FontWeight.Bold)
                    Text("${faNum(point.value, if (point.pid.unit == "V") 2 else 1)} ${point.pid.unit}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
                history[point.pid.pid]?.let { MiniChart(it, MaterialTheme.colorScheme.primary) }
            }
        }
    }
}

@Composable
fun EnhancedScreen(vm: DiagViewModel) {
    val profile by vm.profile.collectAsState()
    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("عیب‌یابی پیشرفته (اختصاصی خودرو)", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("فقط قابلیت‌هایی نمایش داده می‌شوند که برای ECU این خودرو مستند شده‌اند. قابلیت تأییدنشده یعنی «پیاده‌سازی نشده»، نه «پشتیبانی می‌شود». در این نسخه هیچ فرمان نوشتنی (فعال‌سازی عملگر، ریست تطبیقی، کدگذاری، پروگرام) وجود ندارد — فقط خواندن.", style = MaterialTheme.typography.bodySmall)
        }
        items(profile?.modules ?: emptyList()) { m ->
            InfoCard {
                Text(m.module, fontWeight = FontWeight.Bold)
                Text("پروتکل موردنیاز: ${m.protocol}")
                Text("خواندن خطا: ${m.readDtc.fa}")
                Text("داده زنده اختصاصی: ${m.liveData.fa}")
                Text(m.noteFa, style = MaterialTheme.typography.bodySmall)
                if (m.module.contains("موتور")) Text("مسیر فعال در این نسخه: OBD-II استاندارد از صفحه «خطاها» و «داده زنده».", color = MaterialTheme.colorScheme.primary)
                else Text("وضعیت: پیاده‌سازی نشده (نیازمند پروتکل/آدرس تأییدشده و تست سخت‌افزاری).", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun ReportScreen(vm: DiagViewModel) {
    val sessions by vm.sessions.collectAsState(); val context = LocalContext.current
    var msg by remember { mutableStateOf<String?>(null) }
    val latest = sessions.firstOrNull()
    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("گزارش سلامت خودرو", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("گزارش فقط از داده واقعی جمع‌آوری‌شده ساخته می‌شود. دیاگ‌یار «درصد سلامت» ساختگی تولید نمی‌کند؛ چون روش امتیازدهی اعتبارسنجی‌شده‌ای برای خودروهای داخلی منتشر نشده است.", style = MaterialTheme.typography.bodySmall)
        }
        if (latest == null) item { Text("هنوز اسکنی ثبت نشده است. ابتدا خودرو را اسکن کنید.") }
        latest?.let { s ->
            item {
                InfoCard {
                    Text(s.vehicleLabel, fontWeight = FontWeight.Bold)
                    Text("VIN: ${s.vin ?: "خوانده نشد"}"); Text("آداپتور: ${s.adapterName}"); Text("پروتکل: ${s.protocol}")
                    Text("خطاهای ذخیره‌شده: ${s.storedDtcs.ifBlank { "ندارد" }}")
                    Text("خطاهای در انتظار: ${s.pendingDtcs.ifBlank { "ندارد" }}")
                    Text("خطاهای دائمی: ${s.permanentDtcs.ifBlank { "ندارد" }}")
                    if (s.isDemo) Text("این جلسه با داده دمو (ساختگی) ثبت شده است.", color = MaterialTheme.colorScheme.error)
                    Text("ماژول‌های بررسی‌نشده: ABS، ایربگ، BCM، گیربکس — با ELM327 استاندارد قابل بررسی نیستند.", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = {
                        val f = PdfExporter.export(context, s, listOf("وضعیت آمادگی (Readiness): از داده ذخیره‌شده این جلسه قابل استخراج نیست — اسکن تازه بگیرید."))
                        msg = "PDF ذخیره شد: ${f.absolutePath}"
                    }) { Text("خروجی PDF گزارش") }
                    msg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(vm: DiagViewModel) {
    val sessions by vm.sessions.collectAsState(); val recordings by vm.recordings.collectAsState()
    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item { Text("سوابق عیب‌یابی", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); SectionTitle("جلسه‌های اسکن") }
        if (sessions.isEmpty()) item { Text("سابقه‌ای وجود ندارد.") }
        items(sessions) { s ->
            InfoCard {
                Text(s.vehicleLabel, fontWeight = FontWeight.Bold)
                Text("خطاها: ${s.storedDtcs.ifBlank { "ندارد" }}")
                Text(if (s.isDemo) "جلسه دمو (داده ساختگی)" else "جلسه واقعی", style = MaterialTheme.typography.bodySmall)
            }
        }
        item { SectionTitle("ضبط‌های داده زنده") }
        items(recordings) { r ->
            InfoCard { Text("${r.pidName} — ${r.sessionLabel}"); Text("تعداد نمونه: ${faNum(r.valuesCsv.split(",").size)}") }
        }
    }
}

@Composable
fun SettingsScreen(vm: DiagViewModel, dark: Boolean, setDark: (Boolean) -> Unit) {
    val demoPref by vm.settings.demoMode.collectAsState(initial = false)
    val scope = rememberCoroutineScope()
    var poll by remember { mutableStateOf(300f) }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text("تنظیمات", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("تم تاریک"); Switch(checked = dark, onCheckedChange = setDark)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("حالت دمو (داده ساختگی برچسب‌دار)"); Switch(checked = demoPref, onCheckedChange = { scope.launch { vm.settings.setDemo(it) } })
            }
            Text("فاصله نمونه‌برداری داده زنده: ${faNum(poll.toDouble())} میلی‌ثانیه (برای ELM327های ارزان کمتر از ۲۰۰ میلی‌ثانیه توصیه نمی‌شود)")
            Slider(value = poll, onValueChange = { poll = it; scope.launch { vm.settings.setPoll(it.toLong()) } }, valueRange = 150f..1000f)
            SectionTitle("حریم خصوصی")
            InfoCard { Text("• همه داده‌ها فقط روی گوشی ذخیره می‌شوند (Room/DataStore).\n• هیچ حساب کاربری، سرور، Firebase یا آنالیتیکسی وجود ندارد.\n• فقط مجوز بلوتوث درخواست می‌شود.\n• گزارش PDF در حافظه داخلی برنامه ذخیره می‌شود.") }
            SectionTitle("درباره")
            InfoCard { Text("DiagYar نسخه 1.0.0 — تمرکز: OBD-II استاندارد واقعی + پایگاه داده پژوهشی ECU خودروهای داخلی. قابلیت اختصاصی هر ماژول فقط پس از تأیید مستند و تست سخت‌افزاری فعال می‌شود.") }
        }
    }
}
