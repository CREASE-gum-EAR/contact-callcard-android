package io.github.creasegumear.callcard.ui

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.creasegumear.callcard.detect.GvNotificationListener

class MainActivity : ComponentActivity() {

    /** Bumped on resume and after permission results so status checks re-run. */
    private var tick by mutableIntStateOf(0)
    private var lastRequested: String? = null

    private val permLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        tick++
        val perm = lastRequested
        // Second denial = "don't ask again": the only way left is the app's settings page.
        if (!granted && perm != null && !shouldShowRequestPermissionRationale(perm)) openAppInfo()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val scheme = if (isSystemInDarkTheme()) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this)
            MaterialTheme(colorScheme = scheme) {
                Surface(Modifier.fillMaxSize()) { App() }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        tick++
        AttentionNotifier.check(this)
    }

    @Composable
    private fun App() {
        val prefs = remember { getSharedPreferences("ui", MODE_PRIVATE) }
        var showSetup by remember { mutableStateOf(!prefs.getBoolean("setupDone", false)) }
        if (showSetup) {
            SetupScreen(
                tick = tick,
                onFix = ::fix,
                onAppInfo = ::openAppInfo,
                onDone = {
                    prefs.edit().putBoolean("setupDone", true).apply()
                    showSetup = false
                },
            )
        } else {
            SettingsScreen(tick = tick, onOpenSetup = { showSetup = true })
        }
    }

    private fun fix(p: Perm) {
        when (p) {
            Perm.OVERLAY -> startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
            )
            Perm.NOTIFICATION_ACCESS -> {
                val component = ComponentName(this, GvNotificationListener::class.java).flattenToString()
                try {
                    startActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component),
                    )
                } catch (e: Exception) {
                    startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                }
            }
            Perm.BATTERY -> {
                @Suppress("BatteryLife") // sideloaded personal app; this is the point of the setting
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
                startActivity(intent)
            }
            else -> {
                val perm = p.runtimePermission ?: return
                lastRequested = perm
                permLauncher.launch(perm)
            }
        }
    }

    private fun openAppInfo() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }
}
