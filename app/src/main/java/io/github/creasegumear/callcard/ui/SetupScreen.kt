package io.github.creasegumear.callcard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** First-run walkthrough and the permission checklist (reopened from Settings). */
@Composable
fun SetupScreen(
    tick: Int,
    onFix: (Perm) -> Unit,
    onAppInfo: () -> Unit,
    onDone: () -> Unit,
) {
    val ctx = LocalContext.current
    val granted = remember(tick) { Perm.entries.associateWith { PermissionStatus.isGranted(ctx, it) } }
    val allRequired = Perm.entries.filter { it.required }.all { granted[it] == true }

    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Set up CallCard", style = MaterialTheme.typography.headlineSmall)
            Text(
                "CallCard shows details from your address book when a saved contact calls. " +
                    "Grant each item below. Come back here any time from Settings to check nothing was turned off.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        items(Perm.entries.toList()) { p ->
            val ok = granted[p] == true
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (ok) "✅" else if (p.required) "❌" else "⚠️")
                        Text(
                            p.title,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f).padding(start = 8.dp),
                        )
                        Text(
                            if (p.required) "Required" else "Recommended",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    Text(p.why, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    if (!ok) {
                        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onFix(p) }) { Text("Grant") }
                            if (p == Perm.NOTIFICATION_ACCESS) {
                                TextButton(onClick = onAppInfo) { Text("App info") }
                            }
                        }
                        if (p == Perm.NOTIFICATION_ACCESS) {
                            Text(
                                "If the switch is grayed out: tap App info → ⋮ (top right) → " +
                                    "Allow restricted settings, then tap Grant again.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
        }
        item {
            if (allRequired) {
                Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done") }
            } else {
                OutlinedButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                    Text("Continue anyway (cards may not appear)")
                }
            }
        }
    }
}
