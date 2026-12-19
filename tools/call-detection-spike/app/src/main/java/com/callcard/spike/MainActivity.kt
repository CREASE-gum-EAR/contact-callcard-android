package com.callcard.spike

import android.Manifest
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat

class MainActivity : ComponentActivity() {

    private var resumeTick by mutableIntStateOf(0)

    private val runtimePermissions = arrayOf(
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.READ_CONTACTS,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { Screen() }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++ // re-check statuses after returning from a settings screen
    }

    @Composable
    private fun Screen() {
        @Suppress("UNUSED_VARIABLE") val tick = resumeTick // recompose on resume

        val permLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions(),
        ) { resumeTick++ }
        val roleLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { resumeTick++ }

        val logVersion by SpikeLog.version.collectAsState()
        val lines = remember(logVersion) { SpikeLog.read(this) }
        val listState = rememberLazyListState()
        LaunchedEffect(lines.size) {
            if (lines.isNotEmpty()) listState.scrollToItem(lines.size - 1)
        }

        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text("CallCard Spike", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))

            StatusRow("Phone, call log, contacts", runtimeGranted()) {
                permLauncher.launch(runtimePermissions)
            }
            StatusRow("Display over other apps", Settings.canDrawOverlays(this@MainActivity)) {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
                )
            }
            StatusRow("Notification access", notificationAccessGranted()) {
                openNotificationAccess()
            }
            StatusRow("Battery: unrestricted", ignoringBatteryOptimizations()) {
                @Suppress("BatteryLife")
                startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")),
                )
            }
            StatusRow("Call-screening role (optional, 1b)", screeningRoleHeld()) {
                val rm = getSystemService(RoleManager::class.java)
                roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
            }

            val lockMode = OverlayProbe.mode(this@MainActivity)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Lock-screen method: ${if (lockMode == OverlayProbe.MODE_FLAG) "A (overlay)" else "B (activity)"}",
                    Modifier.weight(1f))
                Button(onClick = {
                    OverlayProbe.setMode(
                        this@MainActivity,
                        if (lockMode == OverlayProbe.MODE_FLAG) OverlayProbe.MODE_ACTIVITY else OverlayProbe.MODE_FLAG,
                    )
                    resumeTick++
                }) { Text("Switch") }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { shareLog() }) { Text("Share log") }
                OutlinedButton(onClick = {
                    SpikeLog.log(this@MainActivity, "ui", "marker: ${CallStateProbe.snapshot(this@MainActivity)}")
                }) { Text("Add marker") }
                OutlinedButton(onClick = { SpikeLog.clear(this@MainActivity) }) { Text("Clear") }
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp))

            LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(lines) { line ->
                    Text(line, fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 12.sp)
                }
            }
        }
    }

    @Composable
    private fun StatusRow(label: String, ok: Boolean, onFix: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (ok) "✅" else "❌")
            Text(label, Modifier.weight(1f).padding(start = 8.dp))
            if (!ok) Button(onClick = onFix) { Text("Fix") }
        }
    }

    private fun runtimeGranted() = runtimePermissions.all {
        checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
    }

    private fun notificationAccessGranted() =
        NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)

    private fun ignoringBatteryOptimizations() =
        getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

    private fun screeningRoleHeld() =
        getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_CALL_SCREENING)

    private fun openNotificationAccess() {
        val component = ComponentName(this, NotifListener::class.java).flattenToString()
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component)
        try {
            startActivity(detail)
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }

    private fun shareLog() {
        val text = SpikeLog.readText(this).takeLast(200_000) // stay under the Binder size limit
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "CallCard spike log")
            .putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, "Share spike log"))
    }
}
