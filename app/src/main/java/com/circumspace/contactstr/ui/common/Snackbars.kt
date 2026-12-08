package com.circumspace.contactstr.ui.common

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.launch

/**
 * One snackbar queue for the whole app. Every screen's Scaffold renders it through
 * [AppSnackbarHost], so a message raised just before navigating still shows on the next screen.
 */
val LocalSnackbarHostState = staticCompositionLocalOf<SnackbarHostState> {
    error("LocalSnackbarHostState is not provided")
}

@Composable
fun AppSnackbarHost() {
    SnackbarHost(LocalSnackbarHostState.current)
}

/** Shows a short message, replacing any snackbar still on screen. */
@Composable
fun rememberSnackbarMessenger(): (String) -> Unit {
    val host = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    return remember(host, scope) {
        { message ->
            scope.launch {
                host.currentSnackbarData?.dismiss()
                host.showSnackbar(message)
            }
        }
    }
}
