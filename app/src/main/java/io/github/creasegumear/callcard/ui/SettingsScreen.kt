package io.github.creasegumear.callcard.ui

import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import io.github.creasegumear.callcard.model.ContactInfo
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.creasegumear.callcard.data.ContactResolver
import io.github.creasegumear.callcard.data.SettingsRepository
import io.github.creasegumear.callcard.model.CallSource
import io.github.creasegumear.callcard.model.CardPosition
import io.github.creasegumear.callcard.model.CardSettings
import io.github.creasegumear.callcard.model.FieldCatalog
import io.github.creasegumear.callcard.model.FieldConfig
import io.github.creasegumear.callcard.model.HorizontalPosition
import io.github.creasegumear.callcard.model.TextSize
import io.github.creasegumear.callcard.model.ThemeMode
import io.github.creasegumear.callcard.overlay.OverlayController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(tick: Int, onOpenSetup: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by remember { SettingsRepository.flow(ctx) }.collectAsState(initial = null)
    val missing = remember(tick) { PermissionStatus.missingRequired(ctx) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var testAsGv by remember { mutableStateOf(false) }
    var testNumber by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current

    fun update(f: (CardSettings) -> CardSettings) {
        scope.launch { SettingsRepository.update(ctx, f) }
    }

    fun showCard(info: ContactInfo) {
        val s = settings ?: return
        if (!Settings.canDrawOverlays(ctx)) {
            Toast.makeText(ctx, "Grant 'Display over other apps' first", Toast.LENGTH_SHORT).show()
            return
        }
        OverlayController.show(ctx, info, if (testAsGv) CallSource.GOOGLE_VOICE else CallSource.CARRIER, s)
    }

    fun showForNumber() {
        val number = testNumber.trim()
        if (number.isEmpty()) return
        focus.clearFocus()
        scope.launch {
            val info = withContext(Dispatchers.IO) { ContactResolver.lookupNumber(ctx, number) }
            if (info == null) {
                OverlayController.hide(ctx, "test: number not in contacts")
                Toast.makeText(ctx, "Not in your contacts: a real call would show no card", Toast.LENGTH_LONG).show()
            } else {
                showCard(info)
            }
        }
    }

    // Offer app-specific contact fields (WhatsApp, Signal, …) found in the address book.
    LaunchedEffect(tick) {
        val custom = withContext(Dispatchers.IO) { ContactResolver.customFieldIds(ctx) }
        if (custom.isNotEmpty()) SettingsRepository.update(ctx) { it.withCustomFields(custom) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val info = withContext(Dispatchers.IO) { ContactResolver.byContactUri(ctx, uri) }
            if (info == null) Toast.makeText(ctx, "Couldn't read that contact", Toast.LENGTH_SHORT).show()
            else showCard(info)
        }
    }

    val s = settings ?: return

    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item { Text("CallCard", style = MaterialTheme.typography.headlineSmall) }

        item {
            val ok = missing.isEmpty()
            Card(
                colors = if (ok) CardDefaults.cardColors() else CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                ),
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenSetup),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (ok) "✅ All permissions granted"
                        else "❌ Turned off: ${missing.joinToString { it.title }}",
                        modifier = Modifier.weight(1f),
                    )
                    Text("Setup ›", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        item {
            Column {
                Section("Card fields")
                Text(
                    "Tick the fields to show; ▲▼ to change the order. Tap a field's name for label and text size. " +
                        "Empty fields are skipped. Unknown numbers never show a card.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        itemsIndexed(s.fields, key = { _, f -> f.id }) { i, f ->
            FieldRow(
                field = f,
                isFirst = i == 0,
                isLast = i == s.fields.lastIndex,
                expanded = expanded == f.id,
                onToggleExpand = { expanded = if (expanded == f.id) null else f.id },
                onChange = { new -> update { it.updateField(f.id) { new } } },
                onMove = { d -> update { it.moveField(f.id, d) } },
            )
        }

        item { Column {
            Section("Layout")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Maximum lines", Modifier.weight(1f))
                TextButton(onClick = { update { it.copy(maxLines = (it.maxLines - 1).coerceAtLeast(1)) } }) { Text("−") }
                Text("${s.maxLines}")
                TextButton(onClick = {
                    update { it.copy(maxLines = (it.maxLines + 1).coerceAtMost(CardSettings.MAX_LINES_LIMIT)) }
                }) { Text("+") }
            }
            SwitchRow("Show contact photo", s.showPhoto) { v -> update { it.copy(showPhoto = v) } }
            SwitchRow("\"via Google Voice\" badge", s.gvBadge) { v -> update { it.copy(gvBadge = v) } }
            // Picking a preset forgets the dragged-to spot.
            ChipRow("Vertical", CardPosition.entries.toList(), s.position, { it.title }) { v ->
                update { it.copy(position = v, savedOffset = null) }
            }
            ChipRow("Horizontal", HorizontalPosition.entries.toList(), s.hPosition, { it.title }) { v ->
                update { it.copy(hPosition = v, savedOffset = null) }
            }
            if (s.savedOffset != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Using the spot you dragged the card to.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { update { it.copy(savedOffset = null) } }) { Text("Reset") }
                }
            }
            ChipRow("Theme", ThemeMode.entries.toList(), s.theme, { it.title }) { v ->
                update { it.copy(theme = v) }
            }
            Text(
                "On a call: drag the card anywhere (it remembers the spot) · tap to shrink it to a pill · " +
                    "long-press to dismiss. Tip: use Test card below to place it.",
                style = MaterialTheme.typography.bodySmall,
            )
        } }

        item { Column {
            Section("Test card")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = testAsGv, onCheckedChange = { testAsGv = it })
                Text("Show as a Google Voice call")
            }
            // Runs the same number lookup as a real call (including merging contacts that share it).
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = testNumber,
                    onValueChange = { testNumber = it },
                    label = { Text("Phone number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { showForNumber() }),
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { showForNumber() }, enabled = testNumber.isNotBlank()) { Text("Show") }
            }
            Text("Or pick a contact:", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { picker.launch(null) }) { Text("Pick a contact") }
                OutlinedButton(onClick = { OverlayController.hide(ctx, "test closed") }) { Text("Hide card") }
            }
        } }
    }
}

@Composable
private fun Section(title: String) {
    HorizontalDivider(Modifier.padding(top = 12.dp, bottom = 8.dp))
    Text(title, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun FieldRow(
    field: FieldConfig,
    isFirst: Boolean,
    isLast: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onChange: (FieldConfig) -> Unit,
    onMove: (Int) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = field.enabled, onCheckedChange = { onChange(field.copy(enabled = it)) })
            Text(
                FieldCatalog.label(field.id),
                modifier = Modifier.weight(1f).clickable(onClick = onToggleExpand).padding(vertical = 8.dp),
            )
            TextButton(onClick = { onMove(-1) }, enabled = !isFirst) { Text("▲") }
            TextButton(onClick = { onMove(1) }, enabled = !isLast) { Text("▼") }
        }
        if (expanded) {
            Row(
                Modifier.padding(start = 48.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("Label")
                Switch(checked = field.showLabel, onCheckedChange = { onChange(field.copy(showLabel = it)) })
                Text("Size", Modifier.padding(start = 8.dp))
                TextSize.entries.forEach { size ->
                    FilterChip(
                        selected = field.size == size,
                        onClick = { onChange(field.copy(size = size)) },
                        label = { Text(size.short) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun <T> ChipRow(label: String, options: List<T>, selected: T, title: (T) -> String, onSelect: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, Modifier.weight(1f))
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(title(o)) })
        }
    }
}
