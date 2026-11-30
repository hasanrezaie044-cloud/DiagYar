package com.diagyar.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.diagyar.app.R
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diagyar.app.core.*
import com.diagyar.app.data.*
import com.diagyar.app.elm.ConnectionStage
import com.diagyar.app.report.PdfExporter
import com.diagyar.app.vehicle.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    REPORT("گزارش سلامت"), ENHANCED("عیب‌یابی پیشرفته"), DEBUG("لاگ پیشرفته"), DIAGNOSTICS("گزارش خطا و عیب‌یابی"), HELP("راهنما و آموزش"), ABOUT("درباره دیاگ‌یار"), SETTINGS("تنظیمات"),
    GARAGE("خودروهای من"), BACKUP("پشتیبان‌گیری و بازیابی اطلاعات")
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
    Row(Modifier.padding(top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(19.dp).clip(RoundedCornerShape(2.dp)).background(ElectricBlue))
        Spacer(Modifier.width(9.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Navy)
    }
}

/** Consistent page header used at the top of secondary pages: back affordance + title + subtitle. */
@Composable
fun PageHeader(title: String, subtitle: String? = null) {
    Column(Modifier.padding(top = 14.dp, bottom = 4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Navy)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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

/**
 * Approved floating frosted-glass bottom navigation.
 * Real backdrop blur needs heavy graphics APIs; the lightweight approved fallback
 * is a translucent surface (88% white / dark surface) + thin light border + soft
 * shadow, which reproduces the mockup without per-frame blur cost. Scaffold
 * reserves this bar's height, so content is never hidden behind it.
 */
@Composable
fun GlassBottomNavigation(current: Tab, onSelect: (Tab) -> Unit) {
    val order = listOf(Tab.HOME, Tab.VEHICLE, Tab.SCAN, Tab.LIVE, Tab.MORE)
    val labels = mapOf(Tab.HOME to "خانه", Tab.VEHICLE to "خودرو", Tab.SCAN to "اسکن",
        Tab.LIVE to "داده زنده", Tab.MORE to "بیشتر")
    val glass = if (androidx.compose.foundation.isSystemInDarkTheme()) Color(0xFF1B2739).copy(alpha = 0.92f)
        else Color.White.copy(alpha = 0.88f)
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(
            Modifier.fillMaxWidth()
                .shadow(14.dp, RoundedCornerShape(50), clip = false)
                .clip(RoundedCornerShape(50))
                .background(glass)
                .border(1.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(50))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            order.forEach { t ->
                val selected = current == t
                if (selected) {
                    // Icon-only destinations (approved): labels live in contentDescription for accessibility
                    Box(
                        Modifier.clip(RoundedCornerShape(50)).background(ElectricBlue)
                            .clickable { onSelect(t) }.padding(horizontal = 20.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(t.icon, contentDescription = labels[t], tint = Color.White, modifier = Modifier.size(23.dp))
                    }
                } else {
                    Box(
                        Modifier.clip(RoundedCornerShape(50)).clickable { onSelect(t) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(t.icon, contentDescription = labels[t], tint = Navy.copy(alpha = 0.75f), modifier = Modifier.size(23.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun HomeStatCard(label: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(13.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF3E97FF), ElectricBlue))),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(21.dp)) }
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            Text(value, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge, color = Navy, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
fun StatCard(label: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFFDCEBFF)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = ElectricBlue, modifier = Modifier.size(20.dp))
            }
            Text(value, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = Navy, modifier = Modifier.padding(top = 6.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}


/** Approved Tara illustration (bundled asset) with a lightweight native
    diagnostic-pulse animation travelling across the grille. No video, no
    heavy graphics: a single infinite transition driving one Canvas dot. */
@Composable
// Per-family approved illustration: switching the vehicle changes the artwork
fun familyHeroRes(modelFa: String?): Int = when {
    modelFa?.contains("دنا") == true -> R.drawable.dena_hero
    modelFa?.contains("پارس") == true -> R.drawable.pars_hero
    modelFa?.contains("سورن") == true -> R.drawable.soren_hero
    modelFa?.contains("سمند") == true -> R.drawable.samand_hero
    else -> R.drawable.tara_hero
}

@Composable
fun VehicleHeroImage(profile: VehicleProfile?, modifier: Modifier = Modifier) {
    val heroRes = familyHeroRes(profile?.modelFa)
    val pulse = rememberInfiniteTransition(label = "taraPulse")
    val phase by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "phase")
    val glow by pulse.animateFloat(10f, 18f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "glow")
    Box(modifier.clip(RoundedCornerShape(18.dp))) {
        Image(painterResource(heroRes), contentDescription = "تصویر خودرو", modifier = Modifier.fillMaxWidth())
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
            val gy = size.height * 0.468f
            val pts = listOf(
                Offset(size.width * 0.08f, gy), Offset(size.width * 0.40f, gy),
                Offset(size.width * 0.445f, gy - size.height * 0.05f), Offset(size.width * 0.49f, gy),
                Offset(size.width * 0.92f, gy)
            )
            val path = androidx.compose.ui.graphics.Path()
            path.moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { path.lineTo(it.x, it.y) }
            drawPath(path, ElectricBlue.copy(alpha = 0.55f), style = Stroke(3f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            // travelling node
            val total = pts.zipWithNext { a, b -> (b - a).getDistance() }.sum()
            var acc = 0f; var dot = pts.last(); val target = total * phase
            for (i in 0 until pts.size - 1) {
                val seg = (pts[i + 1] - pts[i]).getDistance()
                if (acc + seg >= target) { val r = if (seg == 0f) 0f else (target - acc) / seg; dot = pts[i] + (pts[i + 1] - pts[i]) * r; break }
                acc += seg
            }
            drawCircle(ElectricBlue.copy(alpha = 0.25f), glow, dot)
            drawCircle(Color.White, 7f, dot)
            drawCircle(ElectricBlue, 5f, dot)
            drawCircle(ElectricBlue, 4.5f, Offset(size.width / 2f, gy))
        }
    }
}

@Composable
fun DyHero(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    // Signature blue-tinted hero surface (layered composition, not a plain white card).
    Card(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
        Box(Modifier.background(Brush.linearGradient(listOf(Color(0xFFDCEBFF), Color(0xFFF4F9FF))))) {
            Column(Modifier.padding(20.dp), content = content)
        }
    }
}

@Composable
fun SpecRow(label: String, value: String, ltrValue: Boolean = false, icon: ImageVector? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFDCEBFF)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = ElectricBlue, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
        }
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        if (ltrValue && value.length > 20) {
            // Long technical strings (e.g. ISO protocol) get their own LTR line
            Column(horizontalAlignment = Alignment.End) { LtrText(value, bold = true) }
        } else if (ltrValue) LtrText(value, bold = true)
        else Text(value, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun HomeScreen(vm: DiagViewModel, go: (Tab) -> Unit, goConnect: () -> Unit, goMore: (MorePage) -> Unit = {}) {
    val stage by vm.stage.collectAsState(); val profile by vm.profile.collectAsState()
    val demo by vm.isDemo.collectAsState(); val sessions by vm.sessions.collectAsState()
    val scanState by vm.scanState.collectAsState(); val pids by vm.selectedPids.collectAsState()
    val busy by vm.busy.collectAsState(); val btError by vm.error.collectAsState()
    val ready = stage == ConnectionStage.SESSION_READY
    val connected = stage != ConnectionStage.BT_DISCONNECTED
    val connecting = busy && stage == ConnectionStage.BT_DISCONNECTED
    var showBtPicker by remember { mutableStateOf(false) }
    var btDevices by remember { mutableStateOf<List<PairedDevice>>(emptyList()) }
    Box(Modifier.fillMaxSize()) {
        // Trendy aurora glow behind the top of Home (light and decorative only).
        Box(
            Modifier.fillMaxWidth().height(360.dp).background(
                Brush.radialGradient(
                    listOf(Color(0xFF8FBEFF).copy(alpha = 0.50f), Color(0xFF8FBEFF).copy(alpha = 0f)),
                    center = androidx.compose.ui.geometry.Offset(60f, 0f), radius = 780f
                )
            )
        )
        Box(
            Modifier.fillMaxWidth().height(360.dp).background(
                Brush.radialGradient(
                    listOf(Color(0xFFC7B8FF).copy(alpha = 0.38f), Color(0xFFC7B8FF).copy(alpha = 0f)),
                    center = androidx.compose.ui.geometry.Offset(1150f, 0f), radius = 820f
                )
            )
        )
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("دیاگ‌یار", style = MaterialTheme.typography.headlineMedium, color = Navy)
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFFDCEBFF)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.DirectionsCar, null, tint = ElectricBlue, modifier = Modifier.size(26.dp))
                    }
                }
                if (demo) AssistChip(onClick = {}, label = { Text("حالت دمو — داده‌ها واقعی نیستند") }, modifier = Modifier.padding(top = 6.dp))
            }
            // Vehicle hero (trendy approved design: centered art, glowing gradient border)
            item {
                DyHero(
                    Modifier.border(
                        1.5.dp,
                        Brush.linearGradient(listOf(Color(0xFF7FB2F7), ElectricBlue.copy(alpha = 0.7f), Color(0xFFB9D6FF))),
                        RoundedCornerShape(24.dp)
                    )
                ) {
                    VehicleHeroImage(profile, Modifier.width(190.dp).align(Alignment.CenterHorizontally))
                    Text(
                        profile?.let { "${it.manufacturerFa} ${it.modelFa}" } ?: "خودرویی انتخاب نشده",
                        style = MaterialTheme.typography.titleLarge, color = Navy, fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)
                    )
                    Text(
                        profile?.let { it.trimFa } ?: "برای شروع یک خودرو انتخاب کنید",
                        color = Navy.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                    FlowRow(
                        Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        profile?.let {
                            AssistChip(onClick = {}, label = { Text("موتور ${it.engineCode}", maxLines = 1) }, modifier = Modifier.padding(horizontal = 3.dp))
                            AssistChip(onClick = {}, label = { Text(it.transmissionFa, maxLines = 1) }, modifier = Modifier.padding(horizontal = 3.dp))
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { go(Tab.VEHICLE) }) { Text("مشخصات") }
                    }
                }
            }
            // Bluetooth connect/disconnect card: the button performs the operation
            // right here on Home (paired-device picker included) — not display-only.
            item {
                DyCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(56.dp).clip(RoundedCornerShape(17.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF3E97FF), Color(0xFF0B5ED7)))),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.Bluetooth, null, tint = Color.White, modifier = Modifier.size(30.dp)) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("آداپتور بلوتوث", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                                StatusDot(active = connected)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    when {
                                        demo && ready -> "حالت دمو فعال است"
                                        ready -> "متصل است — آماده عیب‌یابی"
                                        connecting -> "در حال اتصال…"
                                        connected -> stage.fa
                                        else -> "متصل نیست"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        when {
                            connecting -> Button(onClick = {}, enabled = false, shape = RoundedCornerShape(50)) { Text("در حال اتصال…") }
                            !connected -> Button(
                                onClick = { btDevices = vm.pairedDevices(); showBtPicker = true },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                            ) { Text("اتصال") }
                            else -> OutlinedButton(
                                onClick = { vm.disconnect() }, shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusBad),
                                border = androidx.compose.foundation.BorderStroke(1.dp, StatusBad)
                            ) { Text("قطع اتصال") }
                        }
                    }
                    if (!connected) btError?.let {
                        Text(it, color = StatusBad, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                    }
                    TextButton(onClick = goConnect, modifier = Modifier.padding(top = 2.dp)) { Text("صفحه اتصال بلوتوث و راهنما") }
                }
            }
            // Dominant scan action (gradient CTA, same destination as before)
            item {
                Box(
                    Modifier.fillMaxWidth().height(60.dp)
                        .shadow(14.dp, RoundedCornerShape(22.dp), ambientColor = ElectricBlue.copy(alpha = 0.35f), spotColor = ElectricBlue.copy(alpha = 0.35f))
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF2F8BFF), ElectricBlue)))
                        .clickable { go(Tab.SCAN) },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Search, null, tint = Color.White, modifier = Modifier.size(23.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("اسکن کامل عیب‌یابی خودرو", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                }
            }
            // Real-data summary row (approved order: history | live params | active faults)
            item {
                val completed = scanState as? ScanUiState.Completed
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeStatCard("تاریخچه اسکن", faNum(sessions.size), Icons.Filled.History, Modifier.weight(1f))
                    HomeStatCard("پارامتر زنده", faNum(pids.size), Icons.Filled.Tune, Modifier.weight(1f))
                    HomeStatCard("کد خطای فعال", completed?.let { faNum(it.result.stored.size) } ?: "—", Icons.Filled.Warning, Modifier.weight(1f))
                }
            }
            (scanState as? ScanUiState.Completed)?.let { st ->
                item {
                    SectionTitle("آخرین اسکن")
                    DyCard {
                        val r = st.result
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("ذخیره‌شده: ${faNum(r.stored.size)}", fontWeight = FontWeight.Bold)
                            Text("در انتظار: ${faNum(r.pending.size)}")
                            Text("دائمی: ${faNum(r.permanent.size)}")
                        }
                        r.vin?.let { Row(Modifier.padding(top = 6.dp)) { Text("VIN: "); LtrText(it) } }
                        if (st.failures.isNotEmpty()) Text("بخشی از عملیات ناموفق بود: ${faNum(st.failures.size)} مورد", color = StatusWarn, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item { SectionTitle("فعالیت‌های اخیر") }
            if (sessions.isEmpty()) item {
                DyCard {
                    Text("هنوز فعالیتی ثبت نشده است.", fontWeight = FontWeight.Bold)
                    Text("بعد از اولین اسکن، خلاصه آن اینجا نمایش داده می‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(sessions.take(3)) { s2 ->
                DyCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s2.vehicleLabel, fontWeight = FontWeight.Bold)
                        AssistChip(onClick = {}, label = { Text(if (s2.isDemo) "دمو" else "واقعی") })
                    }
                    DtcCodeLinks("خطاهای ذخیره‌شده", s2.storedDtcs, DtcStatus.HISTORY)
                }
            }
            item { Spacer(Modifier.height(10.dp)) }
        }
    }
    if (showBtPicker) {
        // Paired-device picker on Home: tapping a device connects immediately.
        AlertDialog(
            onDismissRequest = { showBtPicker = false },
            title = { Text("اتصال به آداپتور بلوتوث") },
            text = {
                Column {
                    Text("آداپتور جفت‌شده را انتخاب کنید؛ اتصال همین‌جا برقرار می‌شود.", style = MaterialTheme.typography.bodySmall)
                    if (btDevices.isEmpty()) {
                        Text(
                            "دستگاه جفت‌شده‌ای یافت نشد. آداپتور را روشن کنید و از تنظیمات بلوتوث گوشی جفت (Pair) کنید؛ یا صفحه اتصال بلوتوث و راهنما را باز کنید.",
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp)
                        )
                    } else {
                        LazyColumn(
                            Modifier.heightIn(max = 330.dp).padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(btDevices.sortedByDescending { it.likelyAdapter }) { d ->
                                DeviceRow(d, selected = false, onClick = { showBtPicker = false; vm.connect(d.address, false) })
                            }
                        }
                    }
                    TextButton(
                        onClick = { showBtPicker = false; goConnect() },
                        modifier = Modifier.padding(top = 6.dp)
                    ) { Text("باز کردن صفحه اتصال بلوتوث") }
                }
            },
            confirmButton = {},
            dismissButton = { OutlinedButton(onClick = { showBtPicker = false }) { Text("انصراف") } }
        )
    }
}

@Composable
fun ShortcutTile(title: String, subtitle: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(modifier = modifier.clickable(onClick = onClick), shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.padding(14.dp)) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFFDCEBFF)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = ElectricBlue, modifier = Modifier.size(21.dp))
            }
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/* ---------------- VEHICLE ---------------- */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun VehicleScreen(vm: DiagViewModel, goTab: (Tab) -> Unit = {}, goMore: (MorePage) -> Unit = {}) {
    val selected by vm.profile.collectAsState()
    val stage by vm.stage.collectAsState()
    var family by remember { mutableStateOf<String?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var showVinDialog by remember { mutableStateOf(false) }
    var vinInput by remember { mutableStateOf("") }
    var vinError by remember { mutableStateOf<String?>(null) }
    val p = selected
    BackHandler(enabled = showPicker) { showPicker = false }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // ---------- A. Vehicle identity ----------
        item {
            Spacer(Modifier.height(10.dp))
            DyHero {
                VehicleHeroImage(p, Modifier.width(230.dp).align(Alignment.CenterHorizontally))
                Text(p?.let { "${it.manufacturerFa} ${it.modelFa}" } ?: "خودرویی انتخاب نشده",
                    style = MaterialTheme.typography.headlineSmall, color = Navy, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp))
                Text(p?.trimFa ?: "", color = Navy.copy(alpha = 0.75f), modifier = Modifier.align(Alignment.CenterHorizontally))
                FlowRow(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.Center) {
                    listOfNotNull(
                        p?.let { "موتور ${it.engineCode}" }, p?.fuelFa, p?.transmissionFa,
                        p?.let { "تولید ${faNum(it.yearFrom)} به بعد" }
                    ).forEach { chip -> AssistChip(onClick = {}, label = { Text(chip, maxLines = 1) }, modifier = Modifier.padding(horizontal = 3.dp)) }
                }
                Button(onClick = { if (!showPicker) family = selected?.modelFa; showPicker = !showPicker }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), shape = RoundedCornerShape(14.dp)) {
                    Text(if (showPicker) "بستن فهرست خودروها" else "تغییر خودرو")
                }
                OutlinedButton(onClick = { goMore(MorePage.GARAGE) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(14.dp)) {
                    Text("پرونده خودرو (سوابق عیب‌یابی)")
                }
            }
        }
        if (showPicker) {
            // ---- Step 1: choose the family — a 2-column grid of cards (replaces
            // the old chip rows that overlapped and crushed text vertically) ----
            item {
                SectionTitle("۱ - انتخاب خانواده")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    VehicleDatabase.families().chunked(2).forEach { rowFamilies ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowFamilies.forEach { f ->
                                val famSelected = family == f
                                Card(shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f).clickable { family = f },
                                    colors = CardDefaults.cardColors(containerColor = if (famSelected) Color(0xFFDCEBFF) else MaterialTheme.colorScheme.surface),
                                    border = androidx.compose.foundation.BorderStroke(if (famSelected) 2.dp else 1.dp, if (famSelected) ElectricBlue else MaterialTheme.colorScheme.outlineVariant)) {
                                    Box {
                                        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Image(painterResource(familyHeroRes(f)), contentDescription = f,
                                                modifier = Modifier.fillMaxWidth().height(76.dp),
                                                contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                                            Text(f, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                                        }
                                        if (famSelected) Icon(Icons.Filled.CheckCircle, null, tint = ElectricBlue, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp))
                                    }
                                }
                            }
                            if (rowFamilies.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            // ---- Step 2: only the variants of the chosen family ----
            item { SectionTitle("۲ - انتخاب تیپ") }
            if (family == null) {
                item {
                    Text("ابتدا خانواده خودرو را از بالا انتخاب کنید تا تیپ‌های آن نمایش داده شود.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            }
            items(VehicleDatabase.PROFILES.filter { it.modelFa == family }) { prof ->
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable { vm.selectProfile(prof); showPicker = false },
                    colors = CardDefaults.cardColors(containerColor = if (selected?.id == prof.id) Color(0xFFDCEBFF) else MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Row(Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("${prof.manufacturerFa} ${prof.modelFa} — ${prof.trimFa}", fontWeight = FontWeight.Bold)
                            Text("${prof.engineCode} • ${prof.transmissionFa}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (selected?.id == prof.id) Icon(Icons.Filled.CheckCircle, null, tint = StatusGood)
                    }
                }
            }
        }
        if (p != null) {
            // ---------- B. Technical specifications ----------
            item {
                SectionTitle("مشخصات فنی")
                DyCard {
                    SpecRow("موتور", p.engineCode, ltrValue = true, icon = Icons.Filled.Memory)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SpecRow("حجم موتور", "${faNum(p.displacementCc)} سی‌سی", icon = Icons.Filled.Speed)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SpecRow("سوخت", p.fuelFa, icon = Icons.Filled.LocalGasStation)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SpecRow("گیربکس", p.transmissionFa, icon = Icons.Filled.Settings)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SpecRow("سال تولید", "${faNum(p.yearFrom)} تا ${p.yearTo?.let { faNum(it) } ?: "ادامه دارد"}", icon = Icons.Filled.CalendarMonth)
                }
            }
            // ---------- C. ECU information ----------
            item {
                SectionTitle("اطلاعات ECU")
                DyCard {
                    SpecRow("سازنده ECU", p.ecuManufacturer, ltrValue = true)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SpecRow("خانواده / مدل ECU", p.ecuFamily, ltrValue = true)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SpecRow("پروتکل ارتباطی", p.protocols.joinToString("، "))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SpecRow("سطح اطمینان مستندات", p.confidence.fa)
                    if (p.confidence == Confidence.UNKNOWN || p.confidence == Confidence.REPORTED)
                        Text("هشدار عدم قطعیت: ECU این نسخه به‌طور قطعی مستند نشده است؛ قبل از اتکا، موتور و تیپ خودرو را تأیید کنید. قابلیت اختصاصی برای آن ادعا نمی‌شود.", color = StatusWarn, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                    Text("محدودیت: ${p.limitationsFa}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                    Text("منابع: ${p.sources.joinToString("؛ ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                }
            }
            // ---------- VIN: ECU-read or clearly-labelled manual entry; never fabricated ----------
            item {
                val scanState by vm.scanState.collectAsState()
                val scanCompleted = scanState is ScanUiState.Completed
                val vin = (scanState as? ScanUiState.Completed)?.result?.vin
                val manualVin by vm.manualVin.collectAsState()
                val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                SectionTitle("شناسه خودرو (VIN)")
                DyCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            when {
                                vin != null -> {
                                    LtrText(vin, bold = true)
                                    Text("از ECU خوانده شده (آخرین اسکن موفق)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                manualVin != null -> {
                                    LtrText(manualVin!!, bold = true)
                                    Text("واردشده به‌صورت دستی — از ECU خوانده نشده است", style = MaterialTheme.typography.labelSmall, color = StatusWarn)
                                }
                                scanCompleted -> {
                                    Text((scanState as? ScanUiState.Completed)?.result?.vinStatusFa ?: "VIN هنوز خوانده نشده است", fontWeight = FontWeight.Bold)
                                    Text("در صورت تمایل VIN را دستی وارد کنید؛ نتیجه خواندن VIN از نتیجه عیب‌یابی جداست.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                else -> {
                                    Text("هنوز از ECU خوانده نشده است", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("پس از اولین اسکن موفق اینجا نمایش داده می‌شود", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (vin != null) IconButton(onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(vin)) }) {
                            Icon(Icons.Filled.ContentCopy, "کپی VIN", tint = ElectricBlue)
                        }
                    }
                    if (vin == null) {
                        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { vinInput = manualVin ?: ""; vinError = null; showVinDialog = true }) {
                                Text(if (manualVin != null) "ویرایش VIN دستی" else "وارد کردن دستی VIN")
                            }
                            if (manualVin != null) OutlinedButton(onClick = { vm.setManualVin(null) }) { Text("حذف VIN دستی") }
                        }
                    }
                }
                if (showVinDialog) {
                    AlertDialog(
                        onDismissRequest = { showVinDialog = false },
                        title = { Text("ورود دستی VIN") },
                        text = {
                            Column {
                                Text("شماره VIN روی بدنه یا کارت خودرو درج شده است. این مقدار از ECU خوانده نشده و همیشه با برچسب «دستی» مشخص می‌شود.", style = MaterialTheme.typography.bodySmall)
                                OutlinedTextField(
                                    value = vinInput,
                                    onValueChange = { vinInput = it.uppercase().take(17); vinError = null },
                                    label = { Text("VIN (۱۷ نویسه)") }, singleLine = true, isError = vinError != null,
                                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                                vinError?.let { Text(it, color = StatusBad, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp)) }
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                val v = vinInput.trim().uppercase()
                                if (ElmParser.isValidVin(v)) { vm.setManualVin(v); showVinDialog = false }
                                else vinError = "VIN باید دقیقاً ۱۷ نویسه معتبر باشد؛ حروف I، O و Q در VIN به کار نمی‌روند."
                            }) { Text("ذخیره") }
                        },
                        dismissButton = { OutlinedButton(onClick = { showVinDialog = false }) { Text("انصراف") } }
                    )
                }
            }
            // ---------- D. Connection status ----------
            item {
                SectionTitle("وضعیت اتصال")
                DyCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(active = stage == ConnectionStage.SESSION_READY, good = true)
                        Spacer(Modifier.width(8.dp))
                        Text(stage.fa, fontWeight = FontWeight.Bold, color = stageColor(stage))
                    }
                    Text("اتصال بلوتوث به‌تنهایی به معنی اتصال به ECU نیست؛ هر پنج مرحله باید کامل شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                    OutlinedButton(onClick = { goMore(MorePage.CONNECT) }, modifier = Modifier.padding(top = 8.dp)) { Text("مشاهده جزئیات اتصال") }
                }
            }
            item { Spacer(Modifier.height(4.dp)) }
        }
    }
}

/* ---------------- CONNECT ---------------- */
@Composable
fun ConnectScreen(vm: DiagViewModel, hasPermission: Boolean, requestPermission: () -> Unit) {
    val stage by vm.stage.collectAsState(); val busy by vm.busy.collectAsState()
    val error by vm.error.collectAsState(); val lost by vm.connectionLost.collectAsState()
    val profile by vm.profile.collectAsState()
    var devices by remember { mutableStateOf<List<PairedDevice>>(emptyList()) }
    var chosen by remember { mutableStateOf<String?>(null) }
    var showAll by remember { mutableStateOf(false) }
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(0.85f, 1.12f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "scale")
    LaunchedEffect(Unit) { devices = vm.pairedDevices() }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            PageHeader("اتصال بلوتوث", "آداپتور ELM327 را انتخاب کنید؛ اتصال خودکار به دستگاه ناشناس انجام نمی‌شود.")
            // Approved radar motif: concentric rings + pulsing adapter core
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(188.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(184.dp).clip(CircleShape).border(1.5.dp, ElectricBlue.copy(alpha = 0.14f), CircleShape))
                    Box(Modifier.size(142.dp).clip(CircleShape).border(1.5.dp, ElectricBlue.copy(alpha = 0.22f), CircleShape).background(ElectricBlue.copy(alpha = 0.05f)))
                    Box(Modifier.size(100.dp).clip(CircleShape).border(1.5.dp, ElectricBlue.copy(alpha = 0.32f), CircleShape).background(ElectricBlue.copy(alpha = 0.08f)))
                    Box(Modifier.size((62 * scale).dp).clip(CircleShape).background(Color(0xFFDCEBFF)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Bluetooth, null, tint = ElectricBlue, modifier = Modifier.size(32.dp))
                    }
                }
            }
            Text(if (busy) "در حال جستجو و اتصال…" else stage.fa, fontWeight = FontWeight.Bold, color = stageColor(stage),
                modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            profile?.let { Text("${it.manufacturerFa} ${it.modelFa} • ECU: ${it.ecuFamily}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            if (lost != null) Text("اتصال قطع شد: $lost — می‌توانید اتصال مجدد را امتحان کنید.", color = StatusBad, style = MaterialTheme.typography.bodySmall)
            error?.let { Text(it, color = StatusBad, style = MaterialTheme.typography.bodySmall) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                OutlinedButton(onClick = { vm.reconnect() }, enabled = !busy) { Text("اتصال مجدد") }
                OutlinedButton(onClick = { vm.disconnect() }) { Text("قطع اتصال") }
            }
            if (!hasPermission) Button(onClick = requestPermission, modifier = Modifier.padding(top = 6.dp)) { Text("دادن مجوز بلوتوث") }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("دستگاه‌های در دسترس", fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { devices = vm.pairedDevices() }) { Text("به‌روزرسانی") }
            }
            Text("فقط دستگاه‌های جفت‌شده (Paired) نمایش داده می‌شوند.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val likely = devices.filter { it.likelyAdapter }
        val others = devices.filterNot { it.likelyAdapter }
        items(likely) { d -> DeviceRow(d, chosen == d.address, onClick = { chosen = d.address }, onConnect = { vm.connect(d.address, false) }) }
        if (likely.isEmpty()) item { DyCard { Text("آداپتور محتمل یافت نشد. آداپتور را از تنظیمات بلوتوث گوشی جفت کنید (نام‌هایی مانند OBDII یا ELM327).") } }
        item {
            Text("دستگاه‌های جفت‌شده", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = showAll, onCheckedChange = { showAll = it })
                Text("نمایش همه دستگاه‌های جفت‌شده (انتخاب دستی)")
            }
        }
        if (showAll) items(others) { d -> DeviceRow(d, chosen == d.address, onClick = { chosen = d.address }, onConnect = { vm.connect(d.address, false) }) }
        item {
            OutlinedButton(enabled = !busy, onClick = { vm.connect(null, true) }, modifier = Modifier.fillMaxWidth()) {
                Text("حالت دمو (بدون خودرو — داده ساختگی)")
            }
            SectionTitle("راهنمای اتصال")
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF3FF)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFDCEBFF))) {
                Column(Modifier.padding(16.dp)) {
                    Text("۱) آداپتور OBDII را به سوکت OBD خودرو متصل کنید.", style = MaterialTheme.typography.bodyMedium)
                    Text("۲) بلوتوث گوشی را روشن و سوئیچ را روی ON بگذارید.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                    Text("۳) دستگاه را از فهرست بالا انتخاب و «اتصال» را بزنید.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
@Composable
fun DeviceRow(d: PairedDevice, selected: Boolean, onClick: () -> Unit, onConnect: () -> Unit = onClick) {
    Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, if (selected) ElectricBlue else MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0xFFDCEBFF)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Bluetooth, null, tint = ElectricBlue, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(d.name, fontWeight = FontWeight.Bold)
                LtrText(d.address)
                if (d.likelyAdapter) Text("آداپتور محتمل OBD", style = MaterialTheme.typography.labelSmall, color = StatusGood)
            }
            if (selected) Button(onClick = onConnect, shape = RoundedCornerShape(50)) { Text("اتصال") }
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
    BackHandler(enabled = selectedCode != null) { selectedCode = null }
    selectedCode?.let { (code, status) ->
        DtcDetailScreen(code, status) { selectedCode = null }; return
    }
    val profile by vm.profile.collectAsState()
    var resultTab by remember { mutableStateOf(0) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            // Approved mini vehicle/ECU card
            DyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFFDCEBFF)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.DirectionsCar, null, tint = ElectricBlue, modifier = Modifier.size(27.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(profile?.let { "${it.manufacturerFa} ${it.modelFa}" } ?: "خودرو انتخاب نشده", fontWeight = FontWeight.Bold)
                        Text(profile?.let { "ECU ${it.ecuFamily}" } ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(active = stage == ConnectionStage.SESSION_READY, good = true)
                        Spacer(Modifier.width(5.dp))
                        Text(if (stage == ConnectionStage.SESSION_READY) "متصل" else "قطع", color = stageColor(stage), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            SectionTitle("عیب‌یابی ECU موتور")
            DyCard {
                Text("اسکن کامل: خطاهای ذخیره‌شده، در انتظار و دائمی + VIN و Freeze Frame (در صورت پشتیبانی ECU).", style = MaterialTheme.typography.bodySmall)
                Button(enabled = stage == ConnectionStage.SESSION_READY && state !is ScanUiState.Scanning,
                    onClick = { vm.runScan() }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(56.dp), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Filled.Search, null); Spacer(Modifier.width(8.dp))
                    Text(if (state is ScanUiState.Scanning) "در حال اسکن…" else "شروع اسکن ECU")
                }
                if (stage != ConnectionStage.SESSION_READY) Text("ابتدا اتصال ECU را کامل کنید (مرحله «جلسه آماده»).", color = StatusBad, style = MaterialTheme.typography.bodySmall)
                clearMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                Text("پاک‌کردن خطا علت خرابی را رفع نمی‌کند و Freeze Frame و Readiness را هم پاک می‌کند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        when (val st = state) {
            is ScanUiState.Scanning -> item {
                DyCard {
                    val steps = listOf("خطاهای ذخیره‌شده (Mode 03)", "خطاهای در انتظار (Mode 07)", "خطاهای دائمی (Mode 0A)", "خواندن VIN و Freeze Frame")
                    val idx = when {
                        st.stepFa.contains("Mode 07") -> 1
                        st.stepFa.contains("Mode 0A") -> 2
                        st.stepFa.contains("VIN") || st.stepFa.contains("Freeze") -> 3
                        else -> 0
                    }
                    val pct = (idx + 1) * 100 / steps.size
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(progress = { pct / 100f },
                            modifier = Modifier.size(150.dp), strokeWidth = 11.dp, color = ElectricBlue,
                            trackColor = Color(0xFFDCEBFF))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("٪${faNum(pct)}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = Navy)
                            Text("در حال اسکن ECU موتور…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(st.stepFa, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    steps.forEachIndexed { i, label ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (i < idx) Icons.Filled.CheckCircle else if (i == idx) Icons.Filled.Autorenew else Icons.Filled.RadioButtonUnchecked,
                                null, tint = if (i < idx) StatusGood else if (i == idx) ElectricBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                                color = if (i <= idx) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                if (i < idx) "انجام شد" else if (i == idx) "در حال اسکن…" else "در انتظار",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (i < idx) StatusGood else if (i == idx) ElectricBlue else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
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
                    // Approved success banner + fault-code title
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFDFF5E9)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, StatusGood.copy(alpha = 0.35f))) {
                        Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, null, tint = StatusGood, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(if (st.failures.isEmpty() && st.noDataModes.isEmpty()) "اسکن کامل شد" else "اسکن با نتایج ناقص", fontWeight = FontWeight.Bold, color = if (st.failures.isEmpty() && st.noDataModes.isEmpty()) Color(0xFF0B7A55) else StatusWarn)
                        }
                    }
                    Text("کدهای خطا", style = MaterialTheme.typography.headlineSmall, color = Navy, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
                    val groups = listOf(
                        Triple("فعال", r.stored, DtcStatus.STORED),
                        Triple("در انتظار", r.pending, DtcStatus.PENDING),
                        Triple("دائمی", r.permanent, DtcStatus.PERMANENT)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        groups.forEachIndexed { i, (label, codes, _) ->
                            val sel = resultTab == i
                            Box(Modifier.clip(RoundedCornerShape(50)).background(if (sel) ElectricBlue else Color(0xFFEAF3FF))
                                .clickable { resultTab = i }.padding(horizontal = 16.dp, vertical = 9.dp)) {
                                Text("$label (${faNum(codes.size)})", color = if (sel) Color.White else Navy, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                item {
                    DyCard {
                        Row { Text("VIN: "); if (r.vin != null) LtrText(r.vin) else Text(r.vinStatusFa) }
                        Text("زمان اسکن: ${JalaliDate.formatDateTime(r.atMs)}", style = MaterialTheme.typography.bodySmall)
                        if (r.freezeFrame.isNotEmpty()) {
                            Text("Freeze Frame (لحظه ثبت خطا):", fontWeight = FontWeight.Bold)
                            r.freezeFrame.forEach { (k, v) -> Text("$k: ${faNum(v, 1)}") }
                        }
                        if (st.noDataModes.isNotEmpty()) Text("بدون داده (NO DATA): ${st.noDataModes.joinToString("، ")}", color = StatusWarn, style = MaterialTheme.typography.bodySmall)
                        st.failures.forEach { Text("⚠ $it", color = StatusWarn, style = MaterialTheme.typography.bodySmall) }
                    }
                }
                // Only the selected fault group is listed (approved segmented tabs)
                val (tabCodes, tabStatus) = when (resultTab) {
                    1 -> r.pending to DtcStatus.PENDING
                    2 -> r.permanent to DtcStatus.PERMANENT
                    else -> r.stored to DtcStatus.STORED
                }
                if (tabCodes.isEmpty()) item { DyCard { Text(if (st.failures.isNotEmpty() || st.noDataModes.isNotEmpty()) "در این گروه کدی نمایش داده نشد؛ وضعیت پاسخ ECU را در بالا بررسی کنید." else "در این گروه خطایی یافت نشد.") } }
                items(tabCodes.mapIndexed { idx, c -> c to idx }, key = { (c, idx) -> "$c-$idx-$tabStatus" }) { (code, _) ->
                    val info = DtcDatabase.lookup(code)
                    DtcCard(code, info, tabStatus) { selectedCode = code to tabStatus }
                }
                item {
                    OutlinedButton(enabled = !busy, onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Filled.Warning, null, tint = StatusWarn); Spacer(Modifier.width(8.dp))
                        Text("پاک کردن کدهای خطا")
                    }
                }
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
    // Red is reserved for genuinely critical faults; the mere presence
    // of a code is not an emergency.
    val severityColor = when (info.severity) {
        DtcSeverity.CRITICAL -> StatusBad; DtcSeverity.HIGH -> StatusWarn
        DtcSeverity.MEDIUM -> StatusInfo; DtcSeverity.LOW -> StatusInfo
    }
    Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(5.dp).height(64.dp).clip(RoundedCornerShape(3.dp)).background(severityColor))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                LtrText(code, bold = true, color = Navy)
                Text(info.titleFa, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 2.dp))
                Box(Modifier.padding(top = 8.dp).clip(RoundedCornerShape(50)).background(severityColor.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 5.dp)) {
                    Text(if (DtcDatabase.hasPersian(code)) info.severity.fa else "شدت نامشخص", color = severityColor, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
            Icon(Icons.Filled.ChevronLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable
fun DtcDetailScreen(code: String, status: DtcStatus, onBack: () -> Unit) {
    val info = remember(code) { DtcDatabase.lookup(code) }
    val verified = remember(code) { DtcDatabase.hasPersian(code) }
    val guide = remember(code) { DtcGuidanceDatabase.lookup(code) }
    val refTitle = remember(code) { if (verified) null else DtcReference.titleFor(code) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            OutlinedButton(onClick = onBack) { Text("بازگشت") }
            LtrText(DtcDatabase.normalizeCode(code) ?: code, bold = true, color = MaterialTheme.colorScheme.primary)
            Text(info.titleFa, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("وضعیت: ${status.fa}" + if (verified) " • شدت: ${info.severity.fa}" else " • شدت نامشخص", style = MaterialTheme.typography.bodySmall)
        }
        item { DyCard { Text("معنی کد", fontWeight = FontWeight.Bold); Text(info.descriptionFa) } }
        if (refTitle != null) item { DyCard {
            Text("عنوان مرجع انگلیسی (OBDex؛ فقط مرجع)", fontWeight = FontWeight.Bold)
            LtrText(refTitle)
            Text("این عنوان جایگزین توضیح فارسی معتبر نیست؛ برای کد اختصاصی به اطلاعات سازنده و ECU مراجعه کنید.", style = MaterialTheme.typography.labelSmall)
        } }
        if (!DtcDatabase.isWellFormed(code)) item { DyCard { Text("قالب کد استاندارد نیست؛ کد اصلی را بررسی کنید.", color = StatusWarn) } }
        if (!verified && DtcDatabase.normalizeCode(code)?.getOrNull(1) == '1') item { DyCard { Text("این کد ممکن است اختصاصی سازنده باشد؛ تعریف دقیق را با خودرو و ECU مربوطه بررسی کنید.", style = MaterialTheme.typography.bodySmall) } }
        if (guide != null) {
            item { DyCard { Text("وظیفه قطعه", fontWeight = FontWeight.Bold); Text(guide.function) } }
            item { DyCard { Text("علائم احتمالی", fontWeight = FontWeight.Bold); guide.symptoms.forEach { Text("• $it") } } }
            item { DyCard { Text("علت‌های احتمالی — تشخیص قطعی نیست", fontWeight = FontWeight.Bold); guide.causes.forEach { Text("• $it") } } }
            item { DyCard { Text("روش بررسی", fontWeight = FontWeight.Bold); guide.checks.forEachIndexed { i, step -> Text("${faNum(i + 1)}. $step") } } }
            item { DyCard { Text("راهکار تعمیر پس از تشخیص", fontWeight = FontWeight.Bold); guide.repairs.forEach { Text("• $it") } } }
            item { DyCard { Text("آیا رانندگی مجاز است؟", fontWeight = FontWeight.Bold); Text(guide.driving) } }
            item { DyCard { Text("هشدار تخصصی", fontWeight = FontWeight.Bold); Text(guide.warning); Text("منبع: ${guide.source}", style = MaterialTheme.typography.labelSmall) } }
        } else if (verified) {
            item { DyCard { Text("علت‌های احتمالی — تشخیص قطعی نیست", fontWeight = FontWeight.Bold); info.causesFa.forEach { Text("• $it") } } }
            item { DyCard { Text("بررسی اولیه", fontWeight = FontWeight.Bold); info.stepsFa.forEach { Text("• $it") } } }
            item { DyCard { Text("اطلاعات تکمیلی و شرایط رانندگی برای این کد هنوز بررسی نشده است؛ با متخصص مشورت کنید.", style = MaterialTheme.typography.bodySmall) } }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

/** Individual historical codes remain individually actionable; original records are not rewritten. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun DtcCodeLinks(label: String, csv: String, status: DtcStatus) {
    var selected by remember { mutableStateOf<String?>(null) }
    val codes = remember(csv) { csv.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct() }
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall)
        if (codes.isEmpty()) Text("ندارد", style = MaterialTheme.typography.bodySmall)
        else FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            codes.forEach { code -> TextButton(onClick = { selected = code }) { LtrText(DtcDatabase.normalizeCode(code) ?: code, bold = true, color = ElectricBlue) } }
        }
    }
    selected?.let { code ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { selected = null }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxWidth().fillMaxHeight(.9f).padding(12.dp), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.background) {
                DtcDetailScreen(code, status) { selected = null }
            }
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
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("داده‌های زنده", style = MaterialTheme.typography.headlineSmall, color = Navy, modifier = Modifier.weight(1f))
                if (isLive) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(StatusBad))
                    Spacer(Modifier.width(6.dp))
                    Text("در حال پایش", color = StatusBad, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { editing = !editing }, modifier = Modifier.weight(1f)) { Text("شخصی‌سازی سنسورها", maxLines = 1) }
                    OutlinedButton(enabled = history.isNotEmpty(), onClick = { vm.saveRecording() }, modifier = Modifier.weight(1f)) { Text("ذخیره ضبط", maxLines = 1) }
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
        // Approved layout: one dominant RPM gauge, then live chart, then the grid
        val rpmDef = gaugePids.firstOrNull { it.pid == 0x0C } ?: gaugePids.firstOrNull()
        if (rpmDef != null) item {
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Box(Modifier.padding(14.dp)) {
                    if (chartMode) TrendChart(history[rpmDef.pid] ?: emptyList(), ElectricBlue, Modifier.fillMaxWidth().height(140.dp))
                    else CockpitGauge(rpmDef.nameFa, byPidDef[rpmDef.pid]?.value, rpmDef.unit, rpmDef.min, rpmDef.max, ElectricBlue,
                        redlineFrom = if (rpmDef.pid == 0x0C) 5500.0 else null)
                }
            }
        }
        if (rpmDef != null && !chartMode) item {
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("نمودار زنده", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (isLive) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(StatusBad))
                            Spacer(Modifier.width(6.dp))
                            Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFDFF5E9)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                                Text("زنده", color = Color(0xFF0B7A55), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    TrendChart(history[rpmDef.pid] ?: emptyList(), ElectricBlue, Modifier.fillMaxWidth().height(110.dp).padding(top = 8.dp))
                    if ((history[rpmDef.pid]?.size ?: 0) < 2) Text("در انتظار داده — پس از شروع پایش، موج زنده اینجا رسم می‌شود.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        val secondaryGauges = gaugePids.filterNot { it.pid == rpmDef?.pid }
        if (secondaryGauges.isNotEmpty()) item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                secondaryGauges.take(2).forEach { def ->
                    SensorCard(def, byPidDef[def.pid]?.value, history[def.pid], chartMode, def.pid in unavailable, Modifier.weight(1f))
                }
                if (secondaryGauges.size == 1) Spacer(Modifier.weight(1f))
            }
        }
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
    // Approved paper-sheet framing: visible border + soft shadow on white
    Card(shape = RoundedCornerShape(20.dp), modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(def.nameFa, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                StatusDot(active = value != null, good = !unavailable)
            }
            if (value != null && value.isFinite()) {
                Text("${faNum(value, if (def.unit == "V") 2 else 1)} ${def.unit}",
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Navy)
                LinearProgressIndicator(progress = { ValueSafety.fraction(value, def.min, def.max) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), color = ElectricBlue, trackColor = Color(0xFFDCEBFF))
                if (chartMode) TrendChart(hist ?: emptyList(), ElectricBlue, Modifier.fillMaxWidth().height(54.dp))
            } else {
                Text("—", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (unavailable) "پشتیبانی نمی‌شود" else "در انتظار داده", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Text("PID %02X • ${def.nameEn}".format(def.pid), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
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
    fun fullReport(): String = CrashLogger.buildFullReport("1.4.0 (15)")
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
                Text("نسخه برنامه: ۱٫۴٫۰ (۱۵)", style = MaterialTheme.typography.bodySmall)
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
    BackHandler(enabled = page != MorePage.MENU) { setPage(MorePage.MENU) }
    when (page) {
        MorePage.MENU -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Spacer(Modifier.height(10.dp))
                Text("تنظیمات و بیشتر", style = MaterialTheme.typography.headlineMedium, color = Navy)
                // App identity card (approved)
                Card(shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(54.dp).clip(CircleShape).background(ElectricBlue), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.DirectionsCar, null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("دیاگ‌یار", style = MaterialTheme.typography.titleLarge, color = Navy)
                            Text("نسخه ۱٫۴٫۰", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            val groups = listOf(
                "اتصال" to listOf(
                    Triple("مدیریت اتصال", "جفت‌سازی و انتخاب آداپتور ELM327", MorePage.CONNECT),
                    Triple("تست آداپتور", "سازگاری ELM327 و هشدار کلون", MorePage.TEST)
                ),
                "تشخیص و گزارش" to listOf(
                    Triple("خودروهای من", "پرونده و سوابق عیب‌یابی هر خودرو", MorePage.GARAGE),
                    Triple("پشتیبان‌گیری و بازیابی اطلاعات", "پشتیبان JSON، بازیابی و گزارش PDF", MorePage.BACKUP),
                    Triple("تاریخچه عیب‌یابی", "جلسه‌ها و ضبط‌های قبلی", MorePage.HISTORY),
                    Triple("گزارش‌های PDF", "خلاصه آخرین اسکن و خروجی PDF", MorePage.REPORT),
                    Triple("گزارش خطا و عیب‌یابی", "کرش‌ها و لاگ عملیات", MorePage.DIAGNOSTICS),
                    Triple("عیب‌یابی پیشرفته", "وضعیت ماژول‌های خودرو", MorePage.ENHANCED)
                ),
                "عمومی" to listOf(
                    Triple("تنظیمات", "تم، دمو و فاصله نمونه‌برداری", MorePage.SETTINGS),
                    Triple("راهنما و آموزش‌ها", "اتصال، اسکن و معنی کدها", MorePage.HELP),
                    Triple("درباره دیاگ‌یار", "نسخه و محدودیت‌های فنی", MorePage.ABOUT),
                    Triple("لاگ پیشرفته", "فرمان‌های خام ELM327 (فنی)", MorePage.DEBUG)
                )
            )
            val icons = mapOf(
                MorePage.CONNECT to Icons.Filled.Bluetooth, MorePage.TEST to Icons.Filled.Speed,
                MorePage.HISTORY to Icons.Filled.History, MorePage.REPORT to Icons.Filled.Assessment,
                MorePage.DIAGNOSTICS to Icons.Filled.BugReport, MorePage.ENHANCED to Icons.Filled.Build,
                MorePage.SETTINGS to Icons.Filled.Settings, MorePage.HELP to Icons.Filled.MenuBook,
                MorePage.ABOUT to Icons.Filled.Info, MorePage.DEBUG to Icons.Filled.Terminal,
                MorePage.GARAGE to Icons.Filled.DirectionsCar, MorePage.BACKUP to Icons.Filled.Backup
            )
            groups.forEach { (groupTitle, rows) ->
                item { SectionTitle(groupTitle) }
                item {
                    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column {
                            rows.forEachIndexed { i, (t, sub, target) ->
                                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                                Row(Modifier.fillMaxWidth().clickable { setPage(target) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(ElectricBlue), contentAlignment = Alignment.Center) {
                                        Icon(icons[target] ?: Icons.Filled.ChevronLeft, null, tint = Color.White, modifier = Modifier.size(23.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(t, fontWeight = FontWeight.Bold)
                                        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Icon(Icons.Filled.ChevronLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
        MorePage.CONNECT -> Column(Modifier.fillMaxSize()) { BackBar(MorePage.CONNECT.titleFa) { setPage(MorePage.MENU) }; Box(Modifier.weight(1f)) { ConnectScreen(vm, hasPermission, requestPermission) } }
        MorePage.TEST -> Column(Modifier.fillMaxSize()) { BackBar(MorePage.TEST.titleFa) { setPage(MorePage.MENU) }; Box(Modifier.weight(1f)) { AdapterTestScreen(vm) } }
        MorePage.HISTORY -> Column(Modifier.fillMaxSize()) { BackBar(MorePage.HISTORY.titleFa) { setPage(MorePage.MENU) }; Box(Modifier.weight(1f)) { HistoryScreen(vm) } }
        MorePage.GARAGE -> Column(Modifier.fillMaxSize()) { BackBar(MorePage.GARAGE.titleFa) { setPage(MorePage.MENU) }; Box(Modifier.weight(1f)) { GarageScreen(vm) } }
        MorePage.BACKUP -> Column(Modifier.fillMaxSize()) { BackBar(MorePage.BACKUP.titleFa) { setPage(MorePage.MENU) }; Box(Modifier.weight(1f)) { BackupScreen(vm) } }
        MorePage.REPORT -> Column(Modifier.fillMaxSize()) { BackBar(MorePage.REPORT.titleFa) { setPage(MorePage.MENU) }; Box(Modifier.weight(1f)) { ReportScreen(vm) } }
        MorePage.ENHANCED -> Column(Modifier.fillMaxSize()) { BackBar(MorePage.ENHANCED.titleFa) { setPage(MorePage.MENU) }; Box(Modifier.weight(1f)) { EnhancedScreen(vm) } }
        MorePage.DEBUG -> Column(Modifier.fillMaxSize()) { BackBar(MorePage.DEBUG.titleFa) { setPage(MorePage.MENU) }; Box(Modifier.weight(1f)) { DebugLogScreen(vm) } }
        MorePage.DIAGNOSTICS -> Column(Modifier.fillMaxSize()) { BackBar(MorePage.DIAGNOSTICS.titleFa) { setPage(MorePage.MENU) }; Box(Modifier.weight(1f)) { CrashDiagnosticsScreen() } }
        MorePage.HELP -> Column(Modifier.fillMaxSize()) { BackBar(MorePage.HELP.titleFa) { setPage(MorePage.MENU) }; Box(Modifier.weight(1f)) { HelpScreen() } }
        MorePage.ABOUT -> Column(Modifier.fillMaxSize()) { BackBar(MorePage.ABOUT.titleFa) { setPage(MorePage.MENU) }; Box(Modifier.weight(1f)) { AboutScreen() } }
        MorePage.SETTINGS -> Column(Modifier.fillMaxSize()) { BackBar(MorePage.SETTINGS.titleFa) { setPage(MorePage.MENU) }; Box(Modifier.weight(1f)) { SettingsScreen(vm, dark, setDark) { setPage(MorePage.DIAGNOSTICS) } } }    }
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
                    DtcCodeLinks("ذخیره‌شده", s.storedDtcs, DtcStatus.STORED)
                    DtcCodeLinks("در انتظار", s.pendingDtcs, DtcStatus.PENDING)
                    DtcCodeLinks("دائمی", s.permanentDtcs, DtcStatus.PERMANENT)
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
                Text(JalaliDate.formatDateTime(s.startedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DtcCodeLinks("خطاهای ذخیره‌شده", s.storedDtcs, DtcStatus.HISTORY)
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

/* ---------------- GARAGE & VEHICLE WORKBOOK ---------------- */

private fun faultStatusColor(st: FaultStatus): Color = when (st) {
    FaultStatus.ACTIVE -> StatusBad
    FaultStatus.REAPPEARED -> StatusBad
    FaultStatus.PERMANENT -> StatusWarn
    FaultStatus.REPAIR_REPORTED -> StatusWarn
    FaultStatus.PENDING -> StatusInfo
    FaultStatus.CLEARED -> StatusInfo
    FaultStatus.REPAIR_VERIFIED -> StatusGood
}

private fun vinSourceFa(source: String): String = when (source) {
    "ECU" -> "VIN خوانده‌شده از ECU"
    "MANUAL" -> "VIN واردشده دستی"
    else -> "بدون VIN"
}

private fun workbookPdfLines(
    v: GarageVehicleEntity, sessions: List<SessionEntity>,
    faults: List<FaultEntity>, notes: List<WorkbookNoteEntity>
): List<String> {
    val out = mutableListOf<String>()
    out.add("# ${v.displayName}")
    out.add("VIN: ${v.vin ?: "نامشخص"} (${vinSourceFa(v.vinSource)})")
    listOfNotNull(v.manufacturerFa, v.modelFa, v.trimFa).joinToString(" ").takeIf { it.isNotBlank() }?.let { out.add("مدل: $it") }
    v.engineText?.let { out.add("موتور: $it") }
    v.transmissionText?.let { out.add("گیربکس: $it") }
    out.add("اولین اتصال: ${JalaliDate.formatDateTime(v.firstSeenAt)}")
    out.add("آخرین اتصال: ${JalaliDate.formatDateTime(v.lastSeenAt)}")
    v.notes?.takeIf { it.isNotBlank() }?.let { out.add("یادداشت مالک: $it") }
    out.add("# سوابق خطا")
    if (faults.isEmpty()) out.add("خطایی ثبت نشده است")
    faults.sortedBy { it.firstSeenAt }.forEach { f ->
        val st = runCatching { FaultStatus.valueOf(f.status) }.getOrDefault(FaultStatus.ACTIVE)
        val title = if (DtcDatabase.hasPersian(f.code)) DtcDatabase.lookup(f.code).titleFa else "بدون توضیح تأییدشده"
        out.add("${f.code} — $title")
        out.add("وضعیت: ${st.fa} • اولین مشاهده: ${JalaliDate.formatDateTime(f.firstSeenAt)} • آخرین مشاهده: ${JalaliDate.formatDateTime(f.lastSeenAt)}")
        f.clearedAt?.let { out.add("پاک‌شده از ECU در: ${JalaliDate.formatDateTime(it)} (پاک‌شدن به‌معنی تعمیر نیست)") }
        f.repairAt?.let { out.add("تعمیر اعلام‌شده در: ${JalaliDate.formatDateTime(it)} — ${f.repairDesc ?: ""}") }
        f.parts?.takeIf { it.isNotBlank() }?.let { out.add("قطعات تعویضی: $it") }
    }
    out.add("# جلسه‌های اسکن")
    if (sessions.isEmpty()) out.add("اسکنی ثبت نشده است")
    sessions.sortedBy { it.startedAt }.forEach { s ->
        out.add("${JalaliDate.formatDateTime(s.startedAt)} — ذخیره‌شده: ${s.storedDtcs.ifBlank { "ندارد" }} • در انتظار: ${s.pendingDtcs.ifBlank { "ندارد" }} • دائمی: ${s.permanentDtcs.ifBlank { "ندارد" }}")
    }
    out.add("# یادداشت‌ها و تعمیرها")
    if (notes.isEmpty()) out.add("یادداشتی ثبت نشده است")
    notes.sortedBy { it.atMs }.forEach { n -> out.add("${JalaliDate.formatDateTime(n.atMs)} — ${n.text}") }
    out.add("گزارش ساخته‌شده در: ${JalaliDate.formatDateTime(System.currentTimeMillis())}")
    return out
}

@Composable
fun GarageScreen(vm: DiagViewModel) {
    val vehicles by vm.garageVehicles.collectAsState()
    var openId by remember { mutableStateOf<String?>(null) }
    var showAdd by remember { mutableStateOf(false) }

    if (openId != null) {
        BackHandler { openId = null }
        WorkbookScreen(vm, openId!!) { openId = null }
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(10.dp))
            Text("هر خودرو پرونده جدا و دائمی دارد؛ سوابق خطا هرگز حذف نمی‌شوند و هر خودرو با VIN یکتا شناخته می‌شود.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), shape = RoundedCornerShape(14.dp)) {
                Text("افزودن خودرو")
            }
        }
        if (vehicles.isEmpty()) item { DyCard { Text("هنوز خودرویی ثبت نشده است. پس از اولین اسکن موفق، خودرو به‌صورت خودکار ساخته می‌شود؛ یا همین‌جا دستی اضافه کنید.") } }
        items(vehicles) { v ->
            val faults by vm.vehicleFaults(v.id).collectAsState(initial = emptyList())
            val sessions by vm.vehicleSessions(v.id).collectAsState(initial = emptyList())
            DyCard(Modifier.clickable { openId = v.id }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(familyHeroRes(v.modelFa)), contentDescription = null, modifier = Modifier.width(86.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(v.displayName, fontWeight = FontWeight.Bold)
                        if (v.vin != null) LtrText(v.vin) else Text("VIN نامشخص", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(vinSourceFa(v.vinSource), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("آخرین اتصال: ${JalaliDate.formatDateTime(v.lastSeenAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("اسکن‌ها: ${faNum(sessions.size)} • رویدادهای خطا: ${faNum(faults.size)}", style = MaterialTheme.typography.labelSmall)
                    }
                    Icon(Icons.Filled.ChevronLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
    if (showAdd) {
        var nickname by remember { mutableStateOf("") }
        var vinText by remember { mutableStateOf("") }
        var vinErr by remember { mutableStateOf<String?>(null) }
        var picked by remember { mutableStateOf<VehicleProfile?>(null) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("افزودن خودرو") },
            text = {
                Column {
                    OutlinedTextField(value = nickname, onValueChange = { nickname = it }, label = { Text("نام دلخواه (مثلاً: تارای من)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = vinText, onValueChange = { vinText = it.uppercase().take(17); vinErr = null },
                        label = { Text("VIN (اختیاری، ۱۷ نویسه)") }, singleLine = true, isError = vinErr != null,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                    vinErr?.let { Text(it, color = StatusBad, style = MaterialTheme.typography.labelSmall) }
                    Text("مدل خودرو (اختیاری):", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                    LazyColumn(Modifier.height(170.dp)) {
                        items(VehicleDatabase.PROFILES) { prof ->
                            Row(Modifier.fillMaxWidth().clickable { picked = prof }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = picked?.id == prof.id, onClick = { picked = prof })
                                Text("${prof.manufacturerFa} ${prof.modelFa} — ${prof.trimFa}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Text("اگر VIN وارد شود، منبع آن «ورود دستی» ثبت می‌شود، نه خوانده‌شده از ECU.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val vv = vinText.trim().uppercase()
                    if (vv.isNotEmpty() && !ElmParser.isValidVin(vv)) {
                        vinErr = "VIN باید دقیقاً ۱۷ نویسه معتبر باشد (بدون I، O و Q)"
                    } else {
                        vm.createVehicle(nickname, vv.ifEmpty { null }, picked)
                        showAdd = false
                    }
                }) { Text("افزودن") }
            },
            dismissButton = { OutlinedButton(onClick = { showAdd = false }) { Text("انصراف") } }
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun WorkbookScreen(vm: DiagViewModel, vehicleId: String, onBack: () -> Unit) {
    val vehicles by vm.garageVehicles.collectAsState()
    val v = vehicles.firstOrNull { it.id == vehicleId }
    val faults by vm.vehicleFaults(vehicleId).collectAsState(initial = emptyList())
    val notes by vm.vehicleNotes(vehicleId).collectAsState(initial = emptyList())
    val sessions by vm.vehicleSessions(vehicleId).collectAsState(initial = emptyList())
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(0) }
    var repairFor by remember { mutableStateOf<FaultEntity?>(null) }
    var noteFault by remember { mutableStateOf<FaultEntity?>(null) }
    var showVehicleNote by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }

    if (v == null) {
        LazyColumn(Modifier.fillMaxSize().padding(16.dp)) { item { DyCard { Text("این خودرو یافت نشد.") } } }
        return
    }
    val q = query.trim().uppercase()
    val shownFaults = faults.filter { f ->
        (q.isEmpty() || f.code.contains(q)) && when (filter) {
            1 -> f.toRecord().isOpen
            2 -> f.status == FaultStatus.CLEARED.name
            3 -> f.status == FaultStatus.REPAIR_REPORTED.name || f.status == FaultStatus.REPAIR_VERIFIED.name
            4, 5 -> false
            else -> true
        }
    }
    val shownNotes = notes.filter { n -> (filter == 0 || filter == 4) && (q.isEmpty() || n.text.contains(query.trim())) }
    val shownSessions = sessions.filter { s ->
        (filter == 0 || filter == 5) && (q.isEmpty() ||
            s.storedDtcs.uppercase().contains(q) || s.pendingDtcs.uppercase().contains(q) || s.permanentDtcs.uppercase().contains(q))
    }
    // One chronological timeline across faults, notes and scans (epoch order).
    val timeline = (
        shownFaults.map { Triple(it.firstSeenAt, 0, it as Any) } +
            shownNotes.map { Triple(it.atMs, 1, it as Any) } +
            shownSessions.map { Triple(it.startedAt, 2, it as Any) }
        ).sortedByDescending { it.first }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(10.dp))
            DyCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(familyHeroRes(v.modelFa)), contentDescription = null, modifier = Modifier.width(96.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(v.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        listOfNotNull(v.manufacturerFa, v.modelFa, v.trimFa).joinToString(" ").takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        if (v.vin != null) LtrText(v.vin) else Text("VIN نامشخص", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(vinSourceFa(v.vinSource), style = MaterialTheme.typography.labelSmall, color = StatusInfo)
                    }
                }
                Text("اولین اتصال: ${JalaliDate.formatDateTime(v.firstSeenAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                Text("آخرین اتصال: ${JalaliDate.formatDateTime(v.lastSeenAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                v.notes?.takeIf { it.isNotBlank() }?.let { Text("یادداشت: $it", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showEdit = true }) { Text("ویرایش نام و یادداشت") }
                    OutlinedButton(onClick = { showVehicleNote = true }) { Text("افزودن یادداشت") }
                }
            }
        }
        item {
            val open = faults.count { it.toRecord().isOpen }
            val cleared = faults.count { it.status == FaultStatus.CLEARED.name }
            val verified = faults.count { it.status == FaultStatus.REPAIR_VERIFIED.name }
            DyCard {
                Text("خلاصه پرونده", fontWeight = FontWeight.Bold)
                Text("خطاهای فعال: ${faNum(open)} • پاک‌شده از ECU: ${faNum(cleared)} • تعمیر تأییدشده: ${faNum(verified)} • کل اسکن‌ها: ${faNum(sessions.size)}",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                Text("پاک‌شدن کد از ECU به‌تنهایی به‌معنی تعمیر نیست؛ تعمیر فقط با اعلام شما ثبت و با اسکن بعدیِ بدون آن کد تأیید می‌شود.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }
        item {
            OutlinedTextField(value = query, onValueChange = { query = it },
                label = { Text("جستجو: کد خطا یا متن یادداشت") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("همه", "فعال", "پاک‌شده", "تعمیرها", "یادداشت‌ها", "اسکن‌ها").forEachIndexed { i, label ->
                    FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(label) })
                }
            }
        }
        if (timeline.isEmpty()) item { DyCard { Text("موردی برای نمایش نیست.") } }
        items(timeline) { (_, kind, obj) ->
            when (kind) {
                0 -> {
                    val f = obj as FaultEntity
                    val st = runCatching { FaultStatus.valueOf(f.status) }.getOrDefault(FaultStatus.ACTIVE)
                    val info = DtcDatabase.lookup(f.code)
                    DyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DtcCodeLinks("کد خطا", f.code, when (f.category) { "PENDING" -> DtcStatus.PENDING; "PERMANENT" -> DtcStatus.PERMANENT; else -> DtcStatus.HISTORY })
                            Spacer(Modifier.width(10.dp))
                            Box(Modifier.clip(RoundedCornerShape(50)).background(faultStatusColor(st).copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                                Text(st.fa, color = faultStatusColor(st), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(info.titleFa, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                        Text("اولین مشاهده: ${JalaliDate.formatDateTime(f.firstSeenAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("آخرین مشاهده: ${JalaliDate.formatDateTime(f.lastSeenAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        f.clearedAt?.let { Text("پاک‌شده از ECU: ${JalaliDate.formatDateTime(it)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        f.repairAt?.let { Text("تعمیر اعلام‌شده: ${JalaliDate.formatDateTime(it)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        f.repairDesc?.takeIf { it.isNotBlank() }?.let { Text("شرح تعمیر: $it", style = MaterialTheme.typography.bodySmall) }
                        f.parts?.takeIf { it.isNotBlank() }?.let { Text("قطعات تعویضی: $it", style = MaterialTheme.typography.bodySmall) }
                        if (f.prevFaultId != null) Text("این خطا قبلاً هم رخ داده بود (سابقه مرتبط دارد)", style = MaterialTheme.typography.labelSmall, color = StatusWarn)
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (st != FaultStatus.REPAIR_VERIFIED && st != FaultStatus.REPAIR_REPORTED)
                                OutlinedButton(onClick = { repairFor = f }) { Text("ثبت تعمیر") }
                            OutlinedButton(onClick = { noteFault = f }) { Text("یادداشت") }
                        }
                    }
                }
                1 -> {
                    val n = obj as WorkbookNoteEntity
                    DyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (n.kind == "REPAIR") Icons.Filled.Build else Icons.Filled.StickyNote2, null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (n.kind == "REPAIR") "گزارش تعمیر" else "یادداشت", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(n.text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                        Text(JalaliDate.formatDateTime(n.atMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                else -> {
                    val s = obj as SessionEntity
                    DyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.MedicalServices, null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("اسکن عیب‌یابی", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            if (s.isDemo) Text(" (دمو)", color = StatusBad, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(JalaliDate.formatDateTime(s.startedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        DtcCodeLinks("ذخیره‌شده", s.storedDtcs, DtcStatus.STORED)
                        DtcCodeLinks("در انتظار", s.pendingDtcs, DtcStatus.PENDING)
                        DtcCodeLinks("دائمی", s.permanentDtcs, DtcStatus.PERMANENT)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    repairFor?.let { f ->
        var desc by remember { mutableStateOf("") }
        var parts by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { repairFor = null },
            title = { Text("ثبت تعمیر برای ${f.code}") },
            text = {
                Column {
                    Text("تعمیر فقط با اعلام شما ثبت می‌شود. اگر این کد در اسکن بعدی دیده نشود، وضعیت به «تعمیر تأییدشده» می‌رسد.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("شرح تعمیر") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                    OutlinedTextField(value = parts, onValueChange = { parts = it }, label = { Text("قطعات تعویضی (اختیاری)") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                }
            },
            confirmButton = {
                Button(enabled = desc.isNotBlank(), onClick = { vm.markRepair(f.id, desc, parts); repairFor = null }) { Text("ثبت تعمیر") }
            },
            dismissButton = { OutlinedButton(onClick = { repairFor = null }) { Text("انصراف") } }
        )
    }
    if (noteFault != null || showVehicleNote) {
        var text by remember { mutableStateOf("") }
        val targetFault = noteFault
        AlertDialog(
            onDismissRequest = { noteFault = null; showVehicleNote = false },
            title = { Text(if (targetFault != null) "یادداشت برای ${targetFault.code}" else "یادداشت خودرو") },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("متن یادداشت") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(enabled = text.isNotBlank(), onClick = {
                    vm.addNote(vehicleId, targetFault?.id, text)
                    noteFault = null; showVehicleNote = false
                }) { Text("ذخیره") }
            },
            dismissButton = { OutlinedButton(onClick = { noteFault = null; showVehicleNote = false }) { Text("انصراف") } }
        )
    }
    if (showEdit) {
        var nick by remember { mutableStateOf(v.nickname ?: "") }
        var nts by remember { mutableStateOf(v.notes ?: "") }
        AlertDialog(
            onDismissRequest = { showEdit = false },
            title = { Text("ویرایش اطلاعات خودرو") },
            text = {
                Column {
                    OutlinedTextField(value = nick, onValueChange = { nick = it }, label = { Text("نام دلخواه") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = nts, onValueChange = { nts = it }, label = { Text("یادداشت مالک") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                }
            },
            confirmButton = {
                Button(onClick = { vm.updateVehicleInfo(vehicleId, nick, nts); showEdit = false }) { Text("ذخیره") }
            },
            dismissButton = { OutlinedButton(onClick = { showEdit = false }) { Text("انصراف") } }
        )
    }
}

/* ---------------- BACKUP & RESTORE ---------------- */

@Composable
fun BackupScreen(vm: DiagViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vehicles by vm.garageVehicles.collectAsState()
    val lastBackup by vm.settings.lastBackupAt.collectAsState(initial = null)
    var msg by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<DiagViewModel.BackupPreview?>(null) }
    var confirmReplace by remember { mutableStateOf(false) }
    var pendingPdf by remember { mutableStateOf<Pair<String, List<String>>?>(null) }

    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            msg = try {
                val json = vm.buildBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                        ?: throw IllegalStateException("باز کردن فایل مقصد ممکن نشد")
                }
                vm.markBackupExported()
                "پشتیبان JSON ذخیره شد"
            } catch (e: Exception) { "خطا در ذخیره پشتیبان: ${e.message ?: "نامشخص"}" }
        }
    }
    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            preview = try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.readText()
                } ?: throw IllegalStateException("خواندن فایل ممکن نشد")
                vm.parseBackup(text)
            } catch (e: Exception) {
                DiagViewModel.BackupPreview(null, listOf("خواندن فایل ناموفق بود: ${e.message ?: "نامشخص"}"))
            }
        }
    }
    val exportPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val pending = pendingPdf
        if (uri != null && pending != null) scope.launch {
            msg = try {
                withContext(Dispatchers.IO) {
                    val file = PdfExporter.exportWorkbook(context, pending.first, "گزارش پرونده خودرو — DiagYar", pending.second)
                    context.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                        ?: throw IllegalStateException("باز کردن فایل مقصد ممکن نشد")
                }
                "گزارش PDF ذخیره شد"
            } catch (e: Exception) { "خطا در ساخت PDF: ${e.message ?: "نامشخص"}" }
        }
        pendingPdf = null
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(10.dp))
            DyCard {
                Text("پشتیبان‌گیری JSON", fontWeight = FontWeight.Bold)
                Text("شامل همه خودروها، پرونده‌های خطا، جلسه‌های اسکن، یادداشت‌ها و تنظیمات. کاملاً آفلاین و تنها قالب قابل‌بازیابی.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                Text(
                    if (lastBackup != null) "آخرین پشتیبان: ${JalaliDate.formatDateTime(lastBackup!!)}" else "هنوز پشتیبانی گرفته نشده است",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                Button(onClick = { exportJson.launch("DiagYar-backup.json") }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), shape = RoundedCornerShape(14.dp)) {
                    Text("ذخیره پشتیبان JSON")
                }
            }
        }
        item {
            DyCard {
                Text("بازیابی از فایل", fontWeight = FontWeight.Bold)
                Text("فایل ابتدا بررسی و پیش‌نمایش داده می‌شود؛ بدون تأیید شما هیچ داده‌ای تغییر نمی‌کند و در صورت خطا، بازیابی کامل برگردانده می‌شود.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                OutlinedButton(onClick = { importJson.launch(arrayOf("application/json")) }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), shape = RoundedCornerShape(14.dp)) {
                    Text("انتخاب فایل پشتیبان")
                }
                preview?.let { pv ->
                    Spacer(Modifier.height(10.dp))
                    if (pv.backup != null && pv.errors.isEmpty()) {
                        val b = pv.backup
                        Text("پیش‌نمایش پشتیبان", fontWeight = FontWeight.Bold)
                        Text("تاریخ ساخت: ${JalaliDate.formatDateTime(b.createdAtMs)}", style = MaterialTheme.typography.bodySmall)
                        Text("نسخه برنامه هنگام ساخت: ${b.appVersion}", style = MaterialTheme.typography.bodySmall)
                        Text("خودروها: ${faNum(b.vehicles.size)} • جلسه‌ها: ${faNum(b.sessions.size)} • خطاها: ${faNum(b.faults.size)} • یادداشت‌ها: ${faNum(b.notes.size)}",
                            style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                vm.applyBackup(b, RestoreMode.MERGE) { ok, m -> msg = m; if (ok) preview = null }
                            }) { Text("ادغام با داده فعلی") }
                            OutlinedButton(onClick = { confirmReplace = true }) { Text("جایگزینی کامل") }
                        }
                        Text("ادغام: داده فعلی حفظ و موارد تکراری رد می‌شوند. جایگزینی: همه داده فعلی با پشتیبان عوض می‌شود.",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                    } else {
                        Text("این فایل قابل بازیابی نیست:", fontWeight = FontWeight.Bold, color = StatusBad)
                        pv.errors.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = StatusBad) }
                    }
                }
            }
        }
        item {
            DyCard {
                Text("گزارش PDF پرونده", fontWeight = FontWeight.Bold)
                Text("PDF گزارش خواندنی (تاریخچه، خطاها، وضعیت تعمیر و یادداشت‌ها) است و پشتیبان قابل‌بازیابی محسوب نمی‌شود.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                if (vehicles.isEmpty()) Text("هنوز خودرویی ثبت نشده است.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                vehicles.forEach { v ->
                    OutlinedButton(onClick = {
                        scope.launch {
                            pendingPdf = "DiagYar_workbook_${v.id.take(8)}.pdf" to workbookPdfLines(
                                v, vm.vehicleSessionsOnce(v.id), vm.vehicleFaultsOnce(v.id), vm.vehicleNotesOnce(v.id))
                            exportPdf.launch("DiagYar-${v.displayName}.pdf")
                        }
                    }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(14.dp)) {
                        Text("PDF پرونده ${v.displayName}")
                    }
                }
                if (vehicles.isNotEmpty()) {
                    Button(onClick = {
                        scope.launch {
                            val all = mutableListOf<String>()
                            vehicles.forEach { v ->
                                all += workbookPdfLines(v, vm.vehicleSessionsOnce(v.id), vm.vehicleFaultsOnce(v.id), vm.vehicleNotesOnce(v.id))
                                all += ""
                            }
                            pendingPdf = "DiagYar_all_workbooks.pdf" to all
                            exportPdf.launch("DiagYar-all-vehicles.pdf")
                        }
                    }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), shape = RoundedCornerShape(14.dp)) {
                        Text("PDF همه خودروها")
                    }
                }
            }
        }
        msg?.let { m -> item { DyCard { Text(m, style = MaterialTheme.typography.bodySmall) } } }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (confirmReplace) {
        val b = preview?.backup
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text("جایگزینی کامل داده‌ها؟") },
            text = { Text("همه خودروها، سوابق و تنظیمات فعلی حذف و با محتوای پشتیبان جایگزین می‌شود. این کار قابل برگشت نیست؛ اگر مطمئن نیستید، «ادغام» را انتخاب کنید.") },
            confirmButton = {
                Button(onClick = {
                    confirmReplace = false
                    if (b != null) vm.applyBackup(b, RestoreMode.REPLACE) { ok, m -> msg = m; if (ok) preview = null }
                }) { Text("بله، جایگزین شود") }
            },
            dismissButton = { OutlinedButton(onClick = { confirmReplace = false }) { Text("انصراف") } }
        )
    }
}
