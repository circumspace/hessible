package com.circumspace.contactstr.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import com.circumspace.contactstr.data.VCardIo
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.filled.Verified
import coil3.compose.AsyncImage
import com.circumspace.contactstr.data.BirthdayDate
import com.circumspace.contactstr.data.ContactsViewModel
import com.circumspace.contactstr.data.FavoriteOutcome
import com.circumspace.contactstr.data.nostr.ProfileViewModel
import com.circumspace.contactstr.domain.Contact
import com.circumspace.contactstr.ui.common.LetterAvatar
import com.circumspace.contactstr.sync.ContactsContractHelper
import com.circumspace.contactstr.util.dialNumber
import com.circumspace.contactstr.util.openMap
import com.circumspace.contactstr.util.openMessengerData
import com.circumspace.contactstr.util.openNostr
import com.circumspace.contactstr.util.openWebsite
import com.circumspace.contactstr.util.sendEmail
import com.circumspace.contactstr.util.sendSms
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.circumspace.contactstr.ui.common.AppSnackbarHost
import com.circumspace.contactstr.ui.common.rememberSnackbarMessenger
import com.circumspace.contactstr.ui.common.LocalAvatarShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactDetailScreen(
    contacts: ContactsViewModel,
    profiles: ProfileViewModel,
    contactId: String,
    onEdit: () -> Unit,
    onBack: () -> Unit,
) {
    val list by contacts.contacts.collectAsStateWithLifecycle()
    val contact = list.firstOrNull { it.id == contactId }

    // Contact was deleted (e.g. from the edit screen) — leave this view.
    if (contact == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val context = LocalContext.current
    val showMessage = rememberSnackbarMessenger()
    var showQr by remember { mutableStateOf(false) }
    var qr by remember(contact) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var qrLoading by remember(contact) { mutableStateOf(false) }

    // Enrich from the linked Nostr profile (non-destructive: fills gaps like the avatar).
    LaunchedEffect(contact.nostr) {
        if (contact.nostr.isNotBlank()) profiles.ensureProfile(contact.nostr)
    }
    val profileCache by profiles.cache.collectAsStateWithLifecycle()
    val profile = if (contact.nostr.isNotBlank()) profiles.lookup(profileCache, contact.nostr) else null

    LaunchedEffect(showQr, contact) {
        if (showQr && qr == null) {
            qrLoading = true
            qr = withContext(Dispatchers.Default) {
                runCatching {
                    BarcodeEncoder().encodeBitmap(
                        VCardIo.export(listOf(contact)),
                        BarcodeFormat.QR_CODE,
                        720,
                        720,
                    )
                }.getOrNull()
            }
            qrLoading = false
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { AppSnackbarHost() },
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showQr = true }) {
                        Icon(Icons.Filled.QrCode2, contentDescription = "Share as QR code")
                    }
                    IconButton(onClick = {
                        if (contacts.toggleFavorite(setOf(contact.id)) == FavoriteOutcome.EXCEEDS_LIMIT) {
                            showMessage("You can pin up to ${ContactsViewModel.MAX_FAVORITES} favorites")
                        }
                    }) {
                        if (contact.favorite) {
                            Icon(Icons.Filled.Star, contentDescription = "Unpin from favorites", tint = MaterialTheme.colorScheme.tertiary)
                        } else {
                            Icon(Icons.Filled.StarBorder, contentDescription = "Pin to favorites")
                        }
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .fillMaxSize(),
        ) {
            // Photo header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ContactPhoto(
                    contact = contact,
                    profilePicture = profile?.picture?.takeIf { it.isNotBlank() },
                    size = 132,
                )
                Text(
                    contact.displayName,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                if (contact.categories.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        contact.categories.forEach { cat ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    cat.replaceFirstChar { it.uppercase() },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                }
                // Resolve reachable messengers off the main thread (a ContactsContract query),
                // so opening a contact never blocks the UI. Re-runs per contact.
                val messengerLinks by produceState(
                    initialValue = emptyList<ContactsContractHelper.MessengerLink>(),
                    contact.id,
                    contact.phone,
                ) {
                    value = if (contact.phone.isNotBlank()) contacts.messengerLinks(contact.id) else emptyList()
                }
                ContactActions(contact = contact, messengerLinks = messengerLinks)
            }

            DetailRows(
                rows = buildList {
                    if (contact.phone.isNotBlank()) {
                        add(DetailRow(Icons.Filled.Phone, "Phone", contact.phone))
                    }
                    if (contact.email.isNotBlank()) {
                        add(DetailRow(Icons.Filled.Email, "Email", contact.email))
                    }
                    if (contact.address.isNotBlank()) {
                        add(DetailRow(Icons.Filled.Place, "Address · tap to open maps", contact.address) {
                            context.openMap(contact.address)
                        })
                    }
                    if (contact.website.isNotBlank()) {
                        add(DetailRow(Icons.Filled.Language, "Website", contact.website) {
                            context.openWebsite(contact.website)
                        })
                    }
                    if (contact.nostr.isNotBlank()) {
                        val value = profile?.name?.takeIf { it.isNotBlank() }
                            ?.let { "$it · ${contact.nostr.take(16)}…" }
                            ?: contact.nostr
                        add(DetailRow(Icons.Filled.AlternateEmail, "Nostr · tap to open profile", value) {
                            context.openNostr(contact.nostr)
                        })
                    }
                    profile?.nip05?.takeIf { it.isNotBlank() }?.let { nip05 ->
                        add(DetailRow(Icons.Filled.Verified, "Verified (NIP-05)", nip05, highlightIcon = true))
                    }
                    if (contact.note.isNotBlank()) {
                        add(DetailRow(Icons.AutoMirrored.Filled.Notes, "Note", contact.note))
                    }
                    contact.birthday?.takeIf { it.isNotBlank() }?.let { birthday ->
                        add(DetailRow(Icons.Filled.Cake, "Birthday", BirthdayDate.display(birthday)))
                    }
                },
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showQr) {
        // Standard vCard payload, so any contacts app (not just Hessible) can scan it.
        AlertDialog(
            onDismissRequest = { showQr = false },
            title = { Text(contact.displayName) },
            text = {
                val qrBitmap = qr
                if (qrLoading) {
                    androidx.compose.material3.LoadingIndicator()
                } else if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Contact QR code",
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text("Could not generate QR code for this contact.")
                }
            },
            confirmButton = {
                TextButton(onClick = { showQr = false }) { Text("Done") }
            },
        )
    }
}

@Composable
private fun ContactPhoto(contact: Contact, profilePicture: String?, size: Int) {
    // Encrypted Blossom photo wins, then a local preview URI, then the linked Nostr profile's avatar.
    val model: Any? = contact.photo ?: contact.photoUri ?: profilePicture
    if (model != null) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size.dp).clip(LocalAvatarShape.current),
        )
    } else {
        LetterAvatar(seed = contact.displayName, label = contact.initials, size = size)
    }
}

/** One field on the detail screen; [onClick] makes the whole row open an external app. */
private data class DetailRow(
    val icon: ImageVector,
    val label: String,
    val value: String,
    val highlightIcon: Boolean = false,
    val onClick: (() -> Unit)? = null,
)

@Composable
private fun DetailRows(rows: List<DetailRow>) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        rows.forEachIndexed { index, row ->
            val shapes = ListItemDefaults.segmentedShapes(index = index, count = rows.size)
            val modifier = Modifier.padding(bottom = ListItemDefaults.SegmentedGap)
            val colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            val leading: @Composable () -> Unit = {
                Icon(
                    row.icon,
                    contentDescription = null,
                    tint = if (row.highlightIcon) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                )
            }
            val overline: @Composable () -> Unit = { Text(row.label) }
            val onClick = row.onClick
            if (onClick != null) {
                SegmentedListItem(
                    onClick = onClick,
                    shapes = shapes,
                    modifier = modifier,
                    colors = colors,
                    leadingContent = leading,
                    overlineContent = overline,
                    trailingContent = {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                ) { Text(row.value) }
            } else {
                SegmentedListItem(
                    shapes = shapes,
                    modifier = modifier,
                    colors = colors,
                    leadingContent = leading,
                    overlineContent = overline,
                ) { Text(row.value) }
            }
        }
    }
}

/**
 * Call, Message and Email as one button group, then a chip per messenger the contact is
 * *actually reachable on* — detected from the data rows WhatsApp / Telegram / Signal write onto
 * the aggregated system contact (only present for registered numbers).
 */
@Composable
private fun ContactActions(
    contact: Contact,
    messengerLinks: List<ContactsContractHelper.MessengerLink>,
) {
    val context = LocalContext.current
    val hasPhone = contact.phone.isNotBlank()
    val hasEmail = contact.email.isNotBlank()
    if (!hasPhone && !hasEmail) return
    ButtonGroup(
        overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        if (hasPhone) {
            clickableItem(
                onClick = { context.dialNumber(contact.phone) },
                label = "Call",
                icon = { Icon(Icons.Filled.Call, contentDescription = null) },
                weight = 1f,
            )
            clickableItem(
                onClick = { context.sendSms(contact.phone) },
                label = "Message",
                icon = { Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null) },
                weight = 1f,
            )
        }
        if (hasEmail) {
            clickableItem(
                onClick = { context.sendEmail(contact.email) },
                label = "Email",
                icon = { Icon(Icons.Filled.Email, contentDescription = null) },
                weight = 1f,
            )
        }
    }
    if (messengerLinks.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            messengerLinks.forEach { link ->
                AssistChip(
                    onClick = { context.openMessengerData(link.dataId, link.mimeType) },
                    leadingIcon = {
                        Icon(
                            Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            modifier = Modifier.size(AssistChipDefaults.IconSize),
                        )
                    },
                    label = { Text(link.messenger.label) },
                )
            }
        }
    }
}
