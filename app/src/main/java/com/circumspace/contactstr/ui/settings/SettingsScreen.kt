package com.circumspace.contactstr.ui.settings

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.circumspace.contactstr.crypto.NostrIdentity
import androidx.compose.foundation.layout.heightIn
import com.circumspace.contactstr.data.Durability
import com.circumspace.contactstr.data.PasteImport
import com.circumspace.contactstr.data.RelayConfig
import com.circumspace.contactstr.data.VCardIo
import com.circumspace.contactstr.data.nostr.SyncState
import com.circumspace.contactstr.domain.Contact
import com.circumspace.contactstr.ui.common.IdentityAvatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.circumspace.contactstr.ui.common.AppSnackbarHost
import com.circumspace.contactstr.ui.common.rememberSnackbarMessenger
import com.circumspace.contactstr.data.persistence.AutoImportStore
import com.circumspace.contactstr.data.DeviceContactImport
import androidx.compose.material3.Surface
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.circumspace.contactstr.ui.common.AvatarShape
import com.circumspace.contactstr.ui.about.rememberAppVersion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.DpOffset
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.filled.Sync

enum class SettingsPage(val route: String, val title: String) {
    HUB("settings", "Settings"),
    CONTACTS("settings/contacts", "Import & export"),
    RELAYS("settings/relays", "Relays & photo servers"),
    APPEARANCE("settings/appearance", "Appearance"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    identity: NostrIdentity?,
    identityPicture: String?,
    syncState: SyncState,
    contacts: List<Contact>,
    relays: List<RelayConfig>,
    blossomServers: List<String>,
    onAddRelay: (String) -> Unit,
    onRemoveRelay: (String) -> Unit,
    onToggleRelay: (String, Boolean) -> Unit,
    onSetDurability: (String, Durability) -> Unit,
    onDetectLocalRelay: () -> Unit,
    onAddBlossomServer: (String) -> Unit,
    onRemoveBlossomServer: (String) -> Unit,
    onImport: suspend (List<Contact>) -> Int,
    autoImport: AutoImportStore.State,
    onSetAutoImport: (Set<DeviceContactImport.AccountKey>?) -> Unit,
    avatarShape: AvatarShape,
    onSetAvatarShape: (AvatarShape) -> Unit,
    themeOverride: Boolean?,
    onSetTheme: (Boolean?) -> Unit,
    page: SettingsPage,
    onOpen: (SettingsPage) -> Unit,
    onOpenAbout: () -> Unit,
    onOpenCredits: () -> Unit,
    onSignOut: () -> Unit,
    onWipeAndSignOut: () -> Unit,
    onBack: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val showMessage = rememberSnackbarMessenger()
    var showWipeConfirm by remember { mutableStateOf(false) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var showDeviceDialog by remember { mutableStateOf(false) }
    var showAutoImportDialog by remember { mutableStateOf(false) }
    var transferInProgress by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val exporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/x-vcard"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                transferInProgress = true
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use {
                            it.write(VCardIo.export(contacts).toByteArray())
                        }
                    }.isSuccess
                }
                transferInProgress = false
                showMessage(if (ok) "Exported ${contacts.size} contacts" else "Export failed")
            }
        }
    }

    val importer = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                transferInProgress = true
                val imported = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { VCardIo.parse(it) }
                    }.getOrNull().orEmpty()
                }
                val count = onImport(imported)
                transferInProgress = false
                showMessage("Imported $count contacts")
            }
        }
    }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { AppSnackbarHost() },
        topBar = {
            TopAppBar(
                title = { Text(page.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            when (page) {
                SettingsPage.HUB -> {
                    AccountHeader(
                        npub = identity?.npub,
                        pictureUrl = identityPicture,
                        onCopy = { identity?.npub?.let { clipboard.setText(AnnotatedString(it)) } },
                    )
                    SettingsGroup("Contacts") {
                        SettingsRow(
                            index = 0, count = 1,
                            icon = Icons.Filled.ImportExport,
                            headline = "Import & export",
                            supporting = "vCard, paste, this phone · Auto-import " + if (autoImport.enabled) "on" else "off",
                            onClick = { onOpen(SettingsPage.CONTACTS) },
                        )
                    }
                    SettingsGroup("Relays") {
                        RelayStatusRow(syncState, index = 0, count = 2, onClick = { onOpen(SettingsPage.RELAYS) })
                        SettingsRow(
                            index = 1, count = 2,
                            icon = Icons.Filled.Lan,
                            headline = "Manage relays",
                            supporting = "${relays.size} relays · ${blossomServers.size} photo servers",
                            onClick = { onOpen(SettingsPage.RELAYS) },
                        )
                    }
                    SettingsGroup("Appearance") {
                        SettingsRow(
                            index = 0, count = 1,
                            icon = Icons.Outlined.Palette,
                            headline = "Theme & photo shape",
                            supporting = "${themeLabel(themeOverride)} · ${avatarShape.label}",
                            onClick = { onOpen(SettingsPage.APPEARANCE) },
                        )
                    }
                    SettingsGroup("About") {
                        SettingsRow(
                            index = 0, count = 2,
                            icon = Icons.Outlined.Info,
                            headline = "About Hessible",
                            supporting = "Version ${rememberAppVersion()} · support the project",
                            onClick = onOpenAbout,
                        )
                        SettingsRow(
                            index = 1, count = 2,
                            icon = Icons.Outlined.FavoriteBorder,
                            headline = "Credits",
                            supporting = "Author and source code",
                            onClick = onOpenCredits,
                        )
                    }
                    SettingsGroup("Account") {
                        SettingsRow(
                            index = 0, count = 2,
                            icon = Icons.AutoMirrored.Filled.Logout,
                            headline = "Sign out",
                            supporting = "Contacts stay on your relays",
                            onClick = onSignOut,
                            opensPage = false,
                        )
                        SettingsRow(
                            index = 1, count = 2,
                            icon = Icons.Filled.DeleteForever,
                            headline = "Sign out & erase local data",
                            supporting = "Removes every contact from this phone",
                            onClick = { showWipeConfirm = true },
                            opensPage = false,
                            danger = true,
                        )
                    }
                }

                SettingsPage.CONTACTS -> PagePadding {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { exporter.launch("contactstr.vcf") },
                            modifier = Modifier.weight(1f),
                            enabled = contacts.isNotEmpty() && !transferInProgress,
                        ) {
                            Icon(Icons.Filled.Upload, contentDescription = null)
                            Text("  Export")
                        }
                        OutlinedButton(
                            onClick = {
                                importer.launch(arrayOf("text/x-vcard", "text/vcard", "text/directory", "text/plain", "*/*"))
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !transferInProgress,
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Text("  Import")
                        }
                    }
                    OutlinedButton(
                        onClick = { showPasteDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !transferInProgress,
                    ) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = null)
                        Text("  Paste contacts")
                    }
                    OutlinedButton(
                        onClick = { showDeviceDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !transferInProgress,
                    ) {
                        Icon(Icons.Filled.PhoneAndroid, contentDescription = null)
                        Text("  Import from this phone")
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = autoImport.enabled,
                                role = Role.Switch,
                                onValueChange = { on -> if (on) showAutoImportDialog = true else onSetAutoImport(null) },
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-import phone contacts", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (autoImport.enabled) {
                                    "From " + autoImport.accounts.joinToString { DeviceContactImport.label(it) }
                                } else {
                                    "Copy contacts that other apps add on this phone"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = autoImport.enabled, onCheckedChange = null)
                    }
                    Text(
                        "Export all contacts to a vCard (.vcf) file, import from one exported by " +
                            "another app, paste plain text (one contact per line: name, phone, " +
                            "email), or copy the contacts other apps keep on this phone (Samsung, SIM, " +
                            "Google). Imported contacts sync to your relays.",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }

                SettingsPage.RELAYS -> {
                    SettingsGroup("Status") {
                        RelayStatusRow(syncState, index = 0, count = 2, onClick = null)
                        InfoRow(
                            index = 1, count = 2,
                            icon = Icons.Filled.Sync,
                            headline = "Published ${syncState.published} · Received ${syncState.received}",
                            supporting = "Contact events sent to and read from relays",
                        )
                    }
                    Footnote(
                        "Contacts are stored as NIP-44-encrypted kind-30078 events, replicated in full " +
                            "to every enabled relay below.",
                    )
                    RelaySection(
                        relays = relays,
                        connected = syncState.relays.filter { it.connected }.map { it.url }.toSet(),
                        onAddRelay = onAddRelay,
                        onRemoveRelay = onRemoveRelay,
                        onToggleRelay = onToggleRelay,
                        onSetDurability = onSetDurability,
                        onDetectLocalRelay = onDetectLocalRelay,
                    )
                    BlossomSection(
                        servers = blossomServers,
                        onAddServer = onAddBlossomServer,
                        onRemoveServer = onRemoveBlossomServer,
                    )
                }

                SettingsPage.APPEARANCE -> PagePadding {
                    Section("Theme") {
                        ThemePicker(themeOverride, onSetTheme)
                    }
                    Section("Contact photo shape") {
                        AvatarShapePicker(selected = avatarShape, onSelect = onSetAvatarShape)
                    }
                }
            }
        }
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null) },
            title = { Text("Erase local data?") },
            text = {
                Text(
                    "This deletes all contacts from this phone and the encrypted local copy, then " +
                        "signs you out. Deletion from relays isn’t guaranteed, but relay copies are " +
                        "NIP-44 encrypted and unreadable without your nsec. This cannot be undone.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showWipeConfirm = false
                    onWipeAndSignOut()
                }) {
                    Text("Erase & sign out", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirm = false }) { Text("Cancel") }
            },
        )
    }

    if (showPasteDialog) {
        PasteImportDialog(
            existingNames = contacts.map { it.displayName.trim().lowercase() }.toSet(),
            onImport = onImport,
            onImported = { count ->
                showMessage("Imported $count contacts")
                showPasteDialog = false
            },
            onDismiss = { showPasteDialog = false },
        )
    }

    if (showAutoImportDialog) {
        AutoImportDialog(
            initiallySelected = autoImport.accounts,
            onEnable = { accounts ->
                onSetAutoImport(accounts)
                showAutoImportDialog = false
            },
            onDismiss = { showAutoImportDialog = false },
        )
    }

    if (showDeviceDialog) {
        DeviceImportDialog(
            existingNames = contacts.map { it.displayName.trim().lowercase() }.toSet(),
            onImport = onImport,
            onImported = { count ->
                showMessage("Imported $count contacts")
                showDeviceDialog = false
            },
            onDismiss = { showDeviceDialog = false },
        )
    }
}

/**
 * Paste-import: free text in, parsed preview out, nothing imported until confirmed. Duplicate
 * names (exact match against existing contacts) and unparseable lines are flagged and skipped.
 */
@Composable
private fun PasteImportDialog(
    existingNames: Set<String>,
    onImport: suspend (List<Contact>) -> Int,
    onImported: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var text by remember { mutableStateOf(clipboard.getText()?.text ?: "") }
    var importing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val parsedResult by produceState("" to emptyList<PasteImport.ParsedLine>(), text) {
        delay(250)
        value = text to withContext(Dispatchers.Default) { PasteImport.parse(text) }
    }
    val parsed = parsedResult.second.takeIf { parsedResult.first == text }.orEmpty()
    val importable = remember(parsed) {
        parsed.mapNotNull { it.contact }
            .filterNot { it.displayName.trim().lowercase() in existingNames }
    }
    val duplicates = parsed.count {
        it.contact != null && it.contact.displayName.trim().lowercase() in existingNames
    }
    val unparseable = parsed.count { it.contact == null }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste contacts") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp, max = 160.dp),
                    placeholder = { Text("Anna Schmidt, +49-30-1234567, anna@example.com") },
                )
                Text(
                    "One contact per line: name, phone, email — in any order.",
                    style = MaterialTheme.typography.labelSmall,
                )
                if (parsed.isNotEmpty()) {
                    Column(
                        modifier = Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        importable.forEach { c ->
                            Text(
                                "✓ ${c.displayName}" +
                                    (c.phone.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "") +
                                    (c.email.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (duplicates > 0) {
                            Text(
                                "$duplicates already exist — skipped",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (unparseable > 0) {
                            Text(
                                "$unparseable line(s) have no name — skipped",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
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
                Text(if (importing) "Importing..." else "Import ${importable.size}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RelaySection(
    relays: List<RelayConfig>,
    connected: Set<String>,
    onAddRelay: (String) -> Unit,
    onRemoveRelay: (String) -> Unit,
    onToggleRelay: (String, Boolean) -> Unit,
    onSetDurability: (String, Durability) -> Unit,
    onDetectLocalRelay: () -> Unit,
) {
    SettingsGroup("Relays") {
        val enabled = relays.filter { it.enabled }
        if (enabled.isNotEmpty() && enabled.all { it.durability == Durability.FREE }) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null)
                    Text(
                        "Your contacts are only on free relays, which may prune old data. Add a paid or " +
                            "self-hosted relay, or run a local relay like Citrine, for durable storage.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        }
        relays.forEachIndexed { i, relay ->
            RelayRow(
                relay = relay,
                connected = relay.url in connected,
                index = i,
                count = relays.size,
                onToggle = { onToggleRelay(relay.url, it) },
                onSetDurability = { onSetDurability(relay.url, it) },
                onRemove = { onRemoveRelay(relay.url) },
            )
        }
        AddUrlField(
            placeholder = "Add relay (wss://…)",
            addLabel = "Add relay",
            onAdd = onAddRelay,
            modifier = Modifier.padding(top = 8.dp),
        )
        FilledTonalButton(
            onClick = onDetectLocalRelay,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        ) {
            Icon(Icons.Filled.Lan, contentDescription = null)
            Text("  Detect local relay (Citrine)")
        }
    }
    Footnote(
        "Tap a relay to mark it paid or self-hosted. These are durability hints that help you keep " +
            "contacts on relays that won’t prune. A detected local relay is an on-device backup.",
    )
}

@Composable
private fun BlossomSection(
    servers: List<String>,
    onAddServer: (String) -> Unit,
    onRemoveServer: (String) -> Unit,
) {
    SettingsGroup("Photo storage (Blossom)") {
        if (servers.isEmpty()) {
            InfoRow(
                index = 0, count = 1,
                icon = Icons.Outlined.CloudOff,
                headline = "No photo servers",
                supporting = "Contact photos can't be uploaded until you add one",
            )
        }
        servers.forEachIndexed { i, server ->
            SegmentedListItem(
                shapes = ListItemDefaults.segmentedShapes(index = i, count = servers.size),
                colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                leadingContent = { Icon(Icons.Outlined.Cloud, contentDescription = null) },
                trailingContent = {
                    IconButton(onClick = { onRemoveServer(server) }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Remove $server")
                    }
                },
                modifier = Modifier.padding(bottom = ListItemDefaults.SegmentedGap),
            ) {
                Text(server.removePrefix("https://"), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        AddUrlField(
            placeholder = "Add server (https://…)",
            addLabel = "Add server",
            onAdd = onAddServer,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    Footnote(
        "Contact photos are downscaled, encrypted on this device, and uploaded to every server " +
            "here (mirrored for redundancy). Only someone with your key can decrypt them, so a " +
            "server only ever holds ciphertext. Some servers accept uploads only from their own users.",
    )
}

@Composable
private fun RelayRow(
    relay: RelayConfig,
    connected: Boolean,
    index: Int,
    count: Int,
    onToggle: (Boolean) -> Unit,
    onSetDurability: (Durability) -> Unit,
    onRemove: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val state = when {
        !relay.enabled -> "Off"
        connected -> "Connected"
        else -> "Not connected"
    }
    Box {
        SegmentedListItem(
            onClick = { menuOpen = true },
            shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
            colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            leadingContent = {
                StatusDot(
                    when {
                        !relay.enabled -> RelayHealth.CONNECTING
                        connected -> RelayHealth.ALL
                        else -> RelayHealth.SOME
                    },
                )
            },
            supportingContent = { Text("${relay.durability.label()} · $state") },
            trailingContent = { Switch(checked = relay.enabled, onCheckedChange = onToggle) },
            modifier = Modifier.padding(bottom = ListItemDefaults.SegmentedGap),
        ) {
            Text(relay.url.removePrefix("wss://"), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            offset = DpOffset(56.dp, 0.dp),
            shape = MaterialTheme.shapes.large,
        ) {
            if (relay.durability == Durability.LOCAL) {
                DropdownMenuItem(text = { Text("Local relay on this phone") }, onClick = {}, enabled = false)
            } else {
                listOf(Durability.FREE, Durability.PAID, Durability.SELF_HOSTED).forEach { d ->
                    DropdownMenuItem(
                        text = { Text(d.label()) },
                        leadingIcon = {
                            if (d == relay.durability) Icon(Icons.Filled.Check, contentDescription = "Current")
                        },
                        onClick = { onSetDurability(d); menuOpen = false },
                    )
                }
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Remove relay", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = { menuOpen = false; onRemove() },
            )
        }
    }
}

@Composable
private fun AddUrlField(
    placeholder: String,
    addLabel: String,
    onAdd: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var url by remember { mutableStateOf("") }
    val submit = {
        if (url.isNotBlank()) {
            onAdd(url.trim())
            url = ""
        }
    }
    OutlinedTextField(
        value = url,
        onValueChange = { url = it },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        shape = CircleShape,
        placeholder = { Text(placeholder) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { submit() }),
        trailingIcon = {
            IconButton(onClick = submit, enabled = url.isNotBlank()) {
                Icon(Icons.Filled.Add, contentDescription = addLabel)
            }
        },
    )
}

@Composable
private fun InfoRow(index: Int, count: Int, icon: ImageVector, headline: String, supporting: String) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        supportingContent = { Text(supporting, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        modifier = Modifier.padding(bottom = ListItemDefaults.SegmentedGap),
    ) {
        Text(headline)
    }
}

@Composable
private fun Footnote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp),
    )
}

private fun Durability.label(): String = when (this) {
    Durability.FREE -> "Free"
    Durability.PAID -> "Paid"
    Durability.SELF_HOSTED -> "Self-hosted"
    Durability.LOCAL -> "Local"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AvatarShapePicker(selected: AvatarShape, onSelect: (AvatarShape) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AvatarShape.entries.forEach { option ->
            val isSelected = option == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(option) })
                    .padding(4.dp),
            ) {
                Surface(
                    shape = option.toShape(),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.size(48.dp),
                ) {
                    if (isSelected) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                        }
                    }
                }
                Text(
                    option.label,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp),
        )
        content()
    }
}

@Composable
private fun PagePadding(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        content()
    }
}

@Composable
private fun AccountHeader(npub: String?, pictureUrl: String?, onCopy: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IdentityAvatar(npub = npub, size = 56, pictureUrl = pictureUrl)
        Column(modifier = Modifier.weight(1f).padding(start = 16.dp)) {
            Text("Your public key", style = MaterialTheme.typography.labelMedium)
            Text(
                npub?.let { it.take(14) + "…" + it.takeLast(8) } ?: "—",
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        IconButton(onClick = onCopy, enabled = npub != null) {
            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy npub")
        }
    }
}

@Composable
private fun SettingsGroup(title: String, rows: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
        )
        rows()
    }
}

@Composable
private fun SettingsRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    headline: String,
    supporting: String,
    onClick: () -> Unit,
    opensPage: Boolean = true,
    danger: Boolean = false,
) {
    val tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        leadingContent = { Icon(icon, contentDescription = null, tint = tint) },
        supportingContent = { Text(supporting, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingContent = if (!opensPage) null else {
            { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) }
        },
        modifier = Modifier.padding(bottom = ListItemDefaults.SegmentedGap),
    ) {
        Text(headline, color = if (danger) MaterialTheme.colorScheme.error else Color.Unspecified)
    }
}

private enum class RelayHealth { CONNECTING, ALL, SOME, NONE }

private fun relayHealth(state: SyncState): RelayHealth {
    val total = state.relays.size
    val connected = state.relays.count { it.connected }
    return when {
        total == 0 -> RelayHealth.CONNECTING
        connected == total -> RelayHealth.ALL
        connected > 0 -> RelayHealth.SOME
        else -> RelayHealth.NONE
    }
}

@Composable
private fun RelayStatusRow(state: SyncState, index: Int, count: Int, onClick: (() -> Unit)?) {
    val health = relayHealth(state)
    val total = state.relays.size
    val connected = state.relays.count { it.connected }
    val lastSync = state.lastSyncAtMs?.let {
        DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), DateUtils.SECOND_IN_MILLIS).toString()
    } ?: "never"
    val shapes = ListItemDefaults.segmentedShapes(index = index, count = count)
    val colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    val leading: @Composable () -> Unit = { StatusDot(health) }
    val supporting: @Composable () -> Unit = {
        Text("Synced $lastSync · ${state.pendingWrites} pending", maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val trailing: (@Composable () -> Unit)? = if (state.syncing) {
        { LoadingIndicator(modifier = Modifier.size(24.dp)) }
    } else {
        null
    }
    val modifier = Modifier.padding(bottom = ListItemDefaults.SegmentedGap)
    val title: @Composable () -> Unit = {
        Text(
            when (health) {
                RelayHealth.CONNECTING -> "Connecting to relays…"
                RelayHealth.NONE -> "No relays connected"
                else -> "$connected of $total relays connected"
            },
        )
    }
    if (onClick != null) {
        SegmentedListItem(
            onClick = onClick, shapes = shapes, colors = colors, modifier = modifier,
            leadingContent = leading, supportingContent = supporting, trailingContent = trailing, content = title,
        )
    } else {
        SegmentedListItem(
            shapes = shapes, colors = colors, modifier = modifier,
            leadingContent = leading, supportingContent = supporting, trailingContent = trailing, content = title,
        )
    }
}

@Composable
private fun StatusDot(health: RelayHealth) {
    val color = when (health) {
        RelayHealth.ALL -> StatusGreen
        RelayHealth.SOME -> StatusAmber
        RelayHealth.NONE -> MaterialTheme.colorScheme.error
        RelayHealth.CONNECTING -> MaterialTheme.colorScheme.outline
    }
    Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.size(12.dp).background(color, CircleShape))
    }
}

private val StatusGreen = Color(0xFF34A853)
private val StatusAmber = Color(0xFFF9AB00)

private fun themeLabel(dark: Boolean?): String = when (dark) {
    null -> "System theme"
    false -> "Light theme"
    true -> "Dark theme"
}

@Composable
private fun ThemePicker(dark: Boolean?, onSelect: (Boolean?) -> Unit) {
    val options = listOf<Pair<Boolean?, String>>(null to "System", false to "Light", true to "Dark")
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, (value, label) ->
            SegmentedButton(
                selected = dark == value,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index = i, count = options.size),
            ) {
                Text(label)
            }
        }
    }
}
