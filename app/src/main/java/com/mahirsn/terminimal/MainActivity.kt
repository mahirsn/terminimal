package com.mahirsn.terminimal

import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.view.WindowCompat
import android.os.Bundle
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    private var shell by mutableStateOf<ShellService?>(null)
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            shell = (binder as ShellService.LocalBinder).service.also { it.refreshStorage() }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            shell = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val transparent = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = transparent, navigationBarStyle = transparent)
        window.isNavigationBarContrastEnforced = false
        val intent = Intent(this, ShellService::class.java)
        startService(intent)
        bindService(intent, connection, BIND_AUTO_CREATE)
        val updater = Updater(applicationContext)
        setContent {
            val scope = rememberCoroutineScope()
            LaunchedEffect(Unit) { updater.check() }
            val service = shell ?: return@setContent
            val tab = service.active
            val notify = service.defaults.notify
            LaunchedEffect(tab != null, notify) {
                if (tab != null && notify && Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
            val asked = service.storageAsked
            LaunchedEffect(asked) {
                if (asked) {
                    service.storageAsked = false
                    Storage.request(this@MainActivity)
                }
            }
            var terminal by rememberSaveable { mutableStateOf(false) }
            val appearance = service.defaults.appearance
            val colors = controlColors(appearance.tone)
            val chrome = remember(appearance.tone) { chromeFor(appearance.tone) }
            val session = tab?.takeIf { terminal }?.let { it.appearance ?: appearance }
            SystemBars(session?.let { sessionChrome(it.tone).light } ?: chrome.light)
            CompositionLocalProvider(LocalColors provides colors, LocalChrome provides chrome, LocalUpdater provides updater) {
                Crossfade(terminal && tab != null, label = "Destination", animationSpec = tween(Metrics.transitionMs)) { inTerminal ->
                    if (inTerminal && tab != null) {
                        BackHandler { terminal = false }
                        TerminalScreen(service, tab, onBack = { terminal = false })
                    } else {
                        BackHandler { moveTaskToBack(true) }
                        CompositionLocalProvider(LocalColors provides chrome.controls) {
                            HomeScreen(service) { terminal = true }
                        }
                    }
                }
                CompositionLocalProvider(LocalColors provides chrome.controls) {
                    UpdateDialog(updater) { scope.launch { updater.start() } }
                    SetupDialog(service)
                }
            }
        }
    }

    @Composable
    private fun SystemBars(light: Boolean) {
        LaunchedEffect(light) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = light
            controller.isAppearanceLightNavigationBars = light
        }
    }

    override fun onResume() {
        super.onResume()
        shell?.refreshStorage()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == Storage.REQUEST) shell?.refreshStorage()
    }

    override fun onDestroy() {
        unbindService(connection)
        super.onDestroy()
    }
}
