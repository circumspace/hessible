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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
    val scope = rememberCoroutineScope()
    val device = rememberDeviceContacts()
    val granted = device.granted
    val snapshot = device.snapshot
    val accounts = device.accounts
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
                    !granted -> PermissionText()
                    snapshot == null -> ReadingContacts()
                    accounts.isEmpty() -> Text("No contacts found outside Hessible on this phone.")
                    else -> {
                        Text(
                            "Copies contacts into Hessible, where they’re encrypted and synced to your relays. " +
                                "The originals stay where they are.",
                            style = MaterialTheme.typography.labelSmall,
                        )
                        AccountChecklist(accounts, deselected) { key ->
                            deselected = if (key in deselected) deselected - key else deselected + key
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
                TextButton(onClick = device.requestPermission) { Text("Allow access") }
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

/**
 * Turns on auto-import for the accounts the user ticks. It copies every contact from those
 * accounts that Hessible doesn't have yet, now and whenever another app adds one.
 */
@Composable
internal fun AutoImportDialog(
    initiallySelected: Set<AccountKey>,
    onEnable: (Set<AccountKey>) -> Unit,
    onDismiss: () -> Unit,
) {
    val device = rememberDeviceContacts()
    val accounts = device.accounts
    var deselected by remember(accounts) {
        mutableStateOf(
            if (initiallySelected.isEmpty()) emptySet()
            else accounts.map { it.key }.filterNot { it in initiallySelected }.toSet(),
        )
    }
    val selected = accounts.map { it.key }.filterNot { it in deselected }.toSet()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Auto-import contacts") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    !device.granted -> PermissionText()
                    device.snapshot == null -> ReadingContacts()
                    accounts.isEmpty() -> Text("No contacts found outside Hessible on this phone.")
                    else -> {
                        Text(
                            "Copies contacts from these accounts into Hessible, now and whenever " +
                                "another app adds one while Hessible is open or next opened.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        AccountChecklist(accounts, deselected) { key ->
                            deselected = if (key in deselected) deselected - key else deselected + key
                        }
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(
                        "Hessible only copies contacts it doesn’t have yet. It doesn’t merge: someone " +
                            "already in Hessible under a different name gets a second entry, and later " +
                            "changes made in the other app aren’t copied over.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        },
        confirmButton = {
            if (!device.granted) {
                TextButton(onClick = device.requestPermission) { Text("Allow access") }
            } else {
                TextButton(onClick = { onEnable(selected) }, enabled = selected.isNotEmpty()) {
                    Text("Turn on")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private class DeviceContactsState(
    val granted: Boolean,
    val snapshot: DeviceContactImport.Snapshot?,
    val accounts: List<DeviceContactImport.DeviceAccount>,
    val requestPermission: () -> Unit,
)

@Composable
private fun rememberDeviceContacts(): DeviceContactsState {
    val context = LocalContext.current
    val reader = remember { DeviceContactsReader(context.applicationContext) }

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
    return DeviceContactsState(granted, snapshot, accounts) {
        permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
    }
}

@Composable
private fun PermissionText() {
    Text("Hessible needs access to your contacts to read the ones other apps keep on this phone.")
}

@Composable
private fun ReadingContacts() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LoadingIndicator()
        Text("Reading contacts…")
    }
}

@Composable
private fun AccountChecklist(
    accounts: List<DeviceContactImport.DeviceAccount>,
    deselected: Set<AccountKey>,
    onToggle: (AccountKey) -> Unit,
) {
    Column(modifier = Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
        accounts.forEach { account ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable { onToggle(account.key) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = account.key !in deselected, onCheckedChange = null)
                Text("${account.label} (${account.contactCount})", modifier = Modifier.weight(1f))
            }
        }
    }
}
