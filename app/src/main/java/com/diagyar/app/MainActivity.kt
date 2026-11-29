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
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.diagyar.app.core.CrashLogger
import com.diagyar.app.ui.*
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var permissionState: MutableState<Boolean>? = null
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result -> permissionState?.value = result.values.all { it } }

    private fun neededPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        CrashLogger.init(applicationContext)
        setContent {
            val hasPermState = remember {
                mutableStateOf(neededPermissions().all {
                    ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
                })
            }
            permissionState = hasPermState
            val vm: DiagViewModel = viewModel()
            val dark by vm.settings.darkTheme.collectAsState(initial = false)
            DiagYarTheme(dark = dark) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    var currentTab by remember { mutableStateOf(Tab.HOME) }
                    var morePage by remember { mutableStateOf(MorePage.MENU) }
                    Scaffold(
                        bottomBar = {
                            NavigationBar {
                                Tab.values().forEach { t ->
                                    NavigationBarItem(
                                        selected = currentTab == t,
                                        onClick = { currentTab = t; if (t == Tab.MORE) morePage = MorePage.MENU },
                                        icon = { Icon(t.icon, contentDescription = t.titleFa) },
                                        label = { Text(t.titleFa) }
                                    )
                                }
                            }
                        }
                    ) { padding ->
                        Surface(Modifier.padding(padding)) {
                            // Navigation never tears down the ViewModel/engine:
                            // switching tabs cannot disconnect the ECU or spawn polling loops.
                            when (currentTab) {
                                Tab.HOME -> HomeScreen(vm, go = { currentTab = it }, goConnect = { morePage = MorePage.CONNECT; currentTab = Tab.MORE }, goMore = { morePage = it; currentTab = Tab.MORE })
                                Tab.SCAN -> ScanScreen(vm)
                                Tab.LIVE -> LiveScreen(vm)
                                Tab.VEHICLE -> VehicleScreen(vm, goTab = { currentTab = it }, goMore = { morePage = it; currentTab = Tab.MORE })
                                Tab.MORE -> MoreScreen(vm, hasPermState.value,
                                    { permissionLauncher.launch(neededPermissions()) }, dark,
                                    { v -> lifecycleScope.launch { runCatching { vm.settings.setDark(v) } } },
                                    morePage, { morePage = it })
                            }
                        }
                    }
                }
            }
        }
    }
}
