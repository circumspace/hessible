package com.circumspace.contactstr.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.circumspace.contactstr.data.DeviceContactImport
import com.circumspace.contactstr.data.DeviceContactImport.AccountKey
import com.circumspace.contactstr.domain.Contact
import com.circumspace.contactstr.sync.DeviceContactsReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One-time copy of contacts other apps keep on this phone. The originals are left untouched;
 * contacts already in Hessible (same name, or already linked by Android) are skipped.
 */
@Composable
internal fun DeviceImportDialog(
    existingNames: Set<String>,
    onImport: suspend (List<Contact>) -> Int,
    onImported: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val reader = remember { DeviceContactsReader(context.applicationContext) }
    val scope = rememberCoroutineScope()

    fun hasPermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    var granted by remember { mutableStateOf(hasPermission()) }
    var reloadKey by remember { mutableIntStateOf(0) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        reloadKey++
    }

    val snapshot by produceState<DeviceContactImport.Snapshot?>(null, granted, reloadKey) {
        value = if (granted) withContext(Dispatchers.IO) { runCatching { reader.read() }.getOrNull() } else null
    }
    val accounts = remember(snapshot) { snapshot?.let(DeviceContactImport::accounts).orEmpty() }
    var deselected by remember { mutableStateOf(emptySet<AccountKey>()) }
    val selected = remember(accounts, deselected) { accounts.map { it.key }.filterNot { it in deselected }.toSet() }

    val candidates by produceState(emptyList<Contact>(), snapshot, selected) {
        val current = snapshot
        value = if (current == null) emptyList()
        else withContext(Dispatchers.Default) { DeviceContactImport.assemble(current, selected) }
    }
    val importable = remember(candidates, existingNames) {
        candidates.filterNot { it.displayName.trim().lowercase() in existingNames }
    }
    val duplicates = candidates.size - importable.size
    var importing by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import from this phone") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    !granted -> Text(
                        "Hessible needs access to your contacts to read the ones other apps keep on this phone.",
                    )
                    snapshot == null -> Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator()
                        Text("Reading contacts…")
                    }
                    accounts.isEmpty() -> Text("No contacts found outside Hessible on this phone.")
                    else -> {
                        Text(
                            "Copies contacts into Hessible, where they’re encrypted and synced to your relays. " +
                                "The originals stay where they are.",
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Column(modifier = Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                            accounts.forEach { account ->
                                val checked = account.key !in deselected
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            deselected = if (checked) deselected + account.key else deselected - account.key
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(checked = checked, onCheckedChange = null)
                                    Text(
                                        "${account.label} (${account.contactCount})",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                        if (duplicates > 0) {
                            Text(
                                "$duplicates already in Hessible — skipped",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!granted) {
                TextButton(onClick = { permissionLauncher.launch(Manifest.permission.READ_CONTACTS) }) {
                    Text("Allow access")
                }
            } else {
                TextButton(
                    onClick = {
                        scope.launch {
                            importing = true
                            val count = onImport(importable)
                            importing = false
                            onImported(count)
                        }
                    },
                    enabled = importable.isNotEmpty() && !importing,
                ) {
                    Text(if (importing) "Importing…" else "Import ${importable.size}")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
