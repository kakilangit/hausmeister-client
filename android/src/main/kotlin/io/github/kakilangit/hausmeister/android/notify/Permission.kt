package io.github.kakilangit.hausmeister.android.notify

import android.Manifest
import android.app.NotificationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Asks to post notifications when it first appears, and says whether none would be shown. */
@Composable
internal fun askToNotify(): Boolean {
    val context = LocalContext.current
    val manager = context.getSystemService(NotificationManager::class.java)
    var silent by remember { mutableStateOf(false) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            silent = !shows(manager)
        }
    LaunchedEffect(Unit) {
        if (!asked) {
            asked = true
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    // Again on each return: the owner may have changed it in the settings.
    LifecycleResumeEffect(manager) {
        silent = !shows(manager)
        onPauseOrDispose {}
    }
    return silent
}
