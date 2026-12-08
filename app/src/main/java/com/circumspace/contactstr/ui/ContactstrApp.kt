package com.circumspace.contactstr.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LoadingIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.vitorpamplona.quartz.nip55AndroidSigner.api.CommandType
import com.vitorpamplona.quartz.nip55AndroidSigner.api.permission.Permission
import com.vitorpamplona.quartz.nip55AndroidSigner.client.ExternalSignerLogin
import com.vitorpamplona.quartz.nip55AndroidSigner.client.NostrSignerExternal
import com.vitorpamplona.quartz.nip55AndroidSigner.client.isExternalSignerInstalled
import com.circumspace.contactstr.data.ContactsViewModel
import com.circumspace.contactstr.data.PasteImport
import com.circumspace.contactstr.data.VCardIo
import com.circumspace.contactstr.data.nostr.ProfileViewModel
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.circumspace.contactstr.session.SessionViewModel
import com.circumspace.contactstr.ui.about.AboutScreen
import com.circumspace.contactstr.ui.about.CreditsScreen
import com.circumspace.contactstr.ui.settings.SettingsPage
import com.circumspace.contactstr.ui.detail.AddEditContactScreen
import com.circumspace.contactstr.ui.detail.ContactDetailScreen
import com.circumspace.contactstr.ui.list.ContactListScreen
import com.circumspace.contactstr.ui.settings.SettingsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.circumspace.contactstr.ui.signin.SignInScreen
import com.circumspace.contactstr.ui.common.rememberSnackbarMessenger
import com.circumspace.contactstr.ui.common.AvatarShape
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavBackStackEntry
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.AnimatedContentScope

private object Routes {
    const val SIGN_IN = "signin"
    const val LIST = "list"
    const val ADD = "add"
    const val DETAIL = "detail/{contactId}"
    const val EDIT = "edit/{contactId}"
    const val ABOUT = "about"
    const val CREDITS = "credits"

    fun detail(contactId: String) = "detail/$contactId"
    fun edit(contactId: String) = "edit/$contactId"
}

@Composable
fun ContactstrApp(
    session: SessionViewModel,
    contacts: ContactsViewModel,
    profiles: ProfileViewModel,
    isDark: Boolean,
    themeOverride: Boolean?,
    onSetTheme: (Boolean?) -> Unit,
    avatarShape: AvatarShape,
    onSetAvatarShape: (AvatarShape) -> Unit,
) {
    val navController = rememberNavController()
    val identity by session.identity.collectAsStateWithLifecycle()
    val restored by session.restored.collectAsStateWithLifecycle()

    if (!restored) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LoadingIndicator()
        }
        return
    }

    // When the app returns to the foreground, nudge the sync outbox — an external signer (Amber)
    // can only service a signing request while we're foregrounded, so this is where a publish that
    // couldn't sign in the background finally goes through.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                contacts.retrySync()
                contacts.runAutoImport()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Load (or clear) the persisted contacts for the active identity and start/stop relay sync.
    LaunchedEffect(identity) {
        val current = identity
        if (current != null) {
            contacts.openFor(current)
            // Prime the Web-of-Trust set (the signed-in user's follows) for search ranking.
            profiles.setOwner(current.pubKeyHex)
        } else {
            contacts.closeSession()
            profiles.setOwner(null)
        }
    }
    val syncState by contacts.syncState.collectAsStateWithLifecycle()
    val contactList by contacts.contacts.collectAsStateWithLifecycle()
    val ownerProfile by profiles.ownerProfile.collectAsStateWithLifecycle()
    val identityPicture = ownerProfile?.picture?.takeIf { it.isNotBlank() }
    val relays by contacts.relays.collectAsStateWithLifecycle()
    val blossomServers by contacts.blossomServers.collectAsStateWithLifecycle()
    val autoImport by contacts.autoImport.collectAsStateWithLifecycle()
    // Stored (non-derived) categories across all contacts — suggestions in the category editor.
    val suggestedCategories = remember(contactList) {
        contactList.flatMap { it.categories }
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    // --- Amber / NIP-55 external signer wiring ---
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val showMessage = rememberSnackbarMessenger()
    val amberAvailable = remember { isExternalSignerInstalled(context) }

    // Delivers foreground signer-prompt results back to the active external signer.
    val foregroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        (session.identity.value?.signer as? NostrSignerExternal)?.newResponse(result.data ?: Intent())
    }
    LaunchedEffect(identity) {
        (identity?.signer as? NostrSignerExternal)?.registerForegroundLauncher { intent ->
            foregroundLauncher.launch(intent)
        }
    }

    val amberLoginLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK &&
            result.data != null &&
            session.completeAmberLogin(result.data!!)
        ) {
            navController.navigate(Routes.LIST) { popUpTo(Routes.SIGN_IN) { inclusive = true } }
        }
    }
    val onAmberSignIn: () -> Unit = {
        // Pre-grant the permissions sync needs, so background signing/encryption doesn't prompt per contact.
        val permissions = listOf(
            Permission(CommandType.SIGN_EVENT, 30078),
            Permission(CommandType.SIGN_EVENT, 5),
            // Blossom photo-upload authorization events (BUD-01), so uploads don't prompt per photo.
            Permission(CommandType.SIGN_EVENT, 24242),
            Permission(CommandType.NIP44_ENCRYPT),
            Permission(CommandType.NIP44_DECRYPT),
        )
        amberLoginLauncher.launch(ExternalSignerLogin.createIntent(permissions))
    }

    // QR contact import: scan → parse as vCard (falls back to the paste grammar) → upsert.
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val content = result.contents ?: return@rememberLauncherForActivityResult
        scope.launch {
            val imported = withContext(Dispatchers.Default) {
                runCatching { VCardIo.parse(content.byteInputStream()) }
                    .getOrDefault(emptyList())
                    .ifEmpty { PasteImport.parse(content).mapNotNull { it.contact } }
            }
            val count = contacts.upsertAll(imported)
            showMessage(if (count == 0) "No contact found in QR code" else "Imported $count contact(s)")
        }
    }
    LaunchedEffect(contacts) {
        contacts.autoImported.collect { count ->
            showMessage(if (count == 1) "Imported 1 new contact from this phone" else "Imported $count new contacts from this phone")
        }
    }
    val onScanQr = {
        scanLauncher.launch(
            ScanOptions()
                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                .setBeepEnabled(false)
                .setOrientationLocked(false)
                .setPrompt("Scan a contact QR code"),
        )
    }

    // Computed ONCE: if it were reactive to `identity`, creating a key would rebuild the nav
    // graph and reset to LIST, skipping the sign-in screen's backup-key dialog. Screen-to-screen
    // movement is driven by explicit navigation (onSignedIn / onSignOut) instead.
    val start = remember { if (session.identity.value == null) Routes.SIGN_IN else Routes.LIST }

    NavHost(
        navController = navController,
        startDestination = start,
        // Layered "push": forward nav slides the new screen in from the right while the previous
        // one parallax-recedes left; back reverses it.
        enterTransition = { navPushEnter() },
        exitTransition = { navPushExit() },
        popEnterTransition = { navPopEnter() },
        popExitTransition = { navPopExit() },
        predictivePopEnterTransition = { navPopEnter() },
        predictivePopExitTransition = { navPopExit() },
    ) {
        screen(Routes.SIGN_IN) {
            SignInScreen(
                session = session,
                amberAvailable = amberAvailable,
                onAmberSignIn = onAmberSignIn,
                onSignedIn = {
                    navController.navigate(Routes.LIST) {
                        popUpTo(Routes.SIGN_IN) { inclusive = true }
                    }
                },
            )
        }

        screen(Routes.LIST) {
            ContactListScreen(
                contacts = contacts,
                profiles = profiles,
                identity = identity,
                identityPicture = identityPicture,
                onScanQr = onScanQr,
                onAdd = { navController.navigate(Routes.ADD) },
                onOpen = { id -> navController.navigate(Routes.detail(id)) },
                onSettings = { navController.navigate(SettingsPage.HUB.route) },
            )
        }

        screen(Routes.ADD) {
            AddEditContactScreen(
                existing = null,
                profiles = profiles,
                suggestedCategories = suggestedCategories,
                onUploadPhoto = { uri -> contacts.uploadPhoto(uri) },
                onSave = { contacts.upsert(it); navController.popBackStack() },
                onBack = { navController.popBackStack() },
            )
        }

        screen(Routes.DETAIL) { entry ->
            val id = entry.arguments?.getString("contactId").orEmpty()
            ContactDetailScreen(
                contacts = contacts,
                profiles = profiles,
                contactId = id,
                onEdit = { navController.navigate(Routes.edit(id)) },
                onBack = { navController.popBackStack() },
            )
        }

        screen(Routes.EDIT) { entry ->
            val id = entry.arguments?.getString("contactId")
            val existing = id?.let { contacts.get(it) }
            AddEditContactScreen(
                existing = existing,
                profiles = profiles,
                suggestedCategories = suggestedCategories,
                onUploadPhoto = { uri -> contacts.uploadPhoto(uri) },
                onSave = { contacts.upsert(it); navController.popBackStack() },
                // Delete returns all the way to the list (skips the now-stale detail view).
                onDelete = existing?.let { c ->
                    { contacts.delete(c.id); navController.popBackStack(Routes.LIST, inclusive = false) }
                },
                onBack = { navController.popBackStack() },
            )
        }

        SettingsPage.entries.forEach { page ->
            screen(page.route) {
                SettingsScreen(
                    identity = identity,
                    identityPicture = identityPicture,
                    syncState = syncState,
                    contacts = contactList,
                    relays = relays,
                    blossomServers = blossomServers,
                    onAddRelay = { contacts.addRelay(it) },
                    onRemoveRelay = { contacts.removeRelay(it) },
                    onToggleRelay = { url, enabled -> contacts.setRelayEnabled(url, enabled) },
                    onSetDurability = { url, d -> contacts.setRelayDurability(url, d) },
                    onDetectLocalRelay = { contacts.detectLocalRelay() },
                    onAddBlossomServer = { contacts.addBlossomServer(it) },
                    onRemoveBlossomServer = { contacts.removeBlossomServer(it) },
                    onImport = { imported -> contacts.upsertAll(imported) },
                    autoImport = autoImport,
                    onSetAutoImport = { contacts.setAutoImport(it) },
                    avatarShape = avatarShape,
                    onSetAvatarShape = onSetAvatarShape,
                    themeOverride = themeOverride,
                    onSetTheme = onSetTheme,
                    page = page,
                    onOpen = { navController.navigate(it.route) },
                    onOpenAbout = { navController.navigate(Routes.ABOUT) },
                    onOpenCredits = { navController.navigate(Routes.CREDITS) },
                    onSignOut = {
                        scope.launch {
                            contacts.closeSession()
                            session.signOut()
                            navController.navigate(Routes.SIGN_IN) { popUpTo(0) }
                        }
                    },
                    onWipeAndSignOut = {
                        // Erase the device-local footprint first (needs the active owner still set),
                        // then sign out (clears the key and removes the Android account).
                        scope.launch {
                            contacts.wipeLocalData()
                            session.signOut()
                            navController.navigate(Routes.SIGN_IN) { popUpTo(0) }
                        }
                    },
                    onBack = { navController.popBackStack() },
                )
            }
        }

        screen(Routes.ABOUT) {
            AboutScreen(onBack = { navController.popBackStack() })
        }

        screen(Routes.CREDITS) {
            CreditsScreen(onBack = { navController.popBackStack() })
        }
    }
}

// --- Navigation transitions: a layered horizontal "push" with parallax ---
private const val NAV_ANIM_MS = 300

private fun navPushEnter() =
    slideInHorizontally(tween(NAV_ANIM_MS, easing = FastOutSlowInEasing)) { fullWidth -> fullWidth } +
        fadeIn(tween(NAV_ANIM_MS))

private fun navPushExit() =
    slideOutHorizontally(tween(NAV_ANIM_MS, easing = FastOutSlowInEasing)) { fullWidth -> -fullWidth / 4 } +
        fadeOut(tween(NAV_ANIM_MS))

// Back is seekable: the system back gesture scrubs these specs by swipe progress, and a released
// swipe plays the rest. The first half shrinks the page under the finger; the second half slides
// it off the screen. NavHost uses the predictive variants for the gesture and the plain ones for
// the back button, so both get the same motion.
private const val NAV_POP_MS = 400
private const val NAV_POP_SCALE = 0.9f
private val NAV_POP_CORNER = 28.dp
private val NAV_POP_SHADOW = 12.dp

private val FirstHalf = Easing { t -> (t * 2f).coerceAtMost(1f) }
private val SecondHalfAccelerating = Easing { t ->
    val u = ((t - 0.5f) * 2f).coerceAtLeast(0f)
    u * u
}

private fun navPopEnter() =
    slideInHorizontally(tween(NAV_POP_MS, easing = LinearEasing)) { fullWidth -> -fullWidth / 10 }

private fun navPopExit() =
    scaleOut(tween(NAV_POP_MS, easing = FirstHalf), targetScale = NAV_POP_SCALE) +
        slideOutHorizontally(tween(NAV_POP_MS, easing = SecondHalfAccelerating)) { fullWidth -> fullWidth }

/** A destination whose page gets rounded corners while it leaves, matching the shrinking back preview. */
private fun NavGraphBuilder.screen(
    route: String,
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) = composable(route) { entry ->
    val corner by transition.animateDp(
        transitionSpec = { tween(NAV_POP_MS, easing = FirstHalf) },
        label = "pageCorner",
    ) { state -> if (state == EnterExitState.PostExit) NAV_POP_CORNER else 0.dp }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                shape = RoundedCornerShape(corner)
                clip = corner > 0.dp
                shadowElevation = (corner / NAV_POP_CORNER) * NAV_POP_SHADOW.toPx()
            },
    ) {
        content(entry)
    }
}
