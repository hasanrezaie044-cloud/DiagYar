package com.diagyar.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diagyar.app.ui.*
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var permissionState: MutableState<Boolean>? = null
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result -> permissionState?.value = result.values.all { it } }

    private fun neededPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val hasPermState = remember {
                mutableStateOf(neededPermissions().all {
                    ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
                })
            }
            permissionState = hasPermState
            val vm: DiagViewModel = viewModel()
            val dark by vm.settings.darkTheme.collectAsState(initial = true)
            DiagYarTheme(dark = dark) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    var screen by remember { mutableStateOf(Screen.HOME) }
                    Scaffold(
                        bottomBar = {
                            NavigationBar {
                                listOf(Screen.HOME, Screen.VEHICLE, Screen.CONNECT, Screen.SCAN, Screen.LIVE).forEach { s ->
                                    NavigationBarItem(selected = screen == s, onClick = { screen = s },
                                        icon = { Icon(s.icon, contentDescription = s.titleFa) }, label = { Text(s.titleFa) })
                                }
                            }
                        },
                        topBar = {
                            TopAppBar(title = { Text("DiagYar | دیاگ‌یار") }, actions = {
                                IconButton(onClick = { screen = Screen.TEST }) { Icon(Screen.TEST.icon, "تست آداپتور") }
                                IconButton(onClick = { screen = Screen.REPORT }) { Icon(Screen.REPORT.icon, "گزارش") }
                                IconButton(onClick = { screen = Screen.ENHANCED }) { Icon(Screen.ENHANCED.icon, "پیشرفته") }
                                IconButton(onClick = { screen = Screen.HISTORY }) { Icon(Screen.HISTORY.icon, "سوابق") }
                                IconButton(onClick = { screen = Screen.SETTINGS }) { Icon(Screen.SETTINGS.icon, "تنظیمات") }
                            })
                        }
                    ) { padding ->
                        Surface(Modifier.padding(padding)) {
                            when (screen) {
                                Screen.HOME -> HomeScreen(vm) { screen = it }
                                Screen.VEHICLE -> VehicleScreen(vm)
                                Screen.CONNECT -> ConnectScreen(vm, hasPermState.value) {
                                    permissionLauncher.launch(neededPermissions())
                                }
                                Screen.TEST -> AdapterTestScreen(vm)
                                Screen.SCAN -> ScanScreen(vm)
                                Screen.LIVE -> LiveScreen(vm)
                                Screen.ENHANCED -> EnhancedScreen(vm)
                                Screen.REPORT -> ReportScreen(vm)
                                Screen.HISTORY -> HistoryScreen(vm)
                                Screen.SETTINGS -> SettingsScreen(vm, dark) { v ->
                                    MainScope().launch { vm.settings.setDark(v) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
