package com.ultron.assistant

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as SystemSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

private fun Context.has(permission: String) =
    checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

@Composable
fun VoiceScreen(done: () -> Unit) {
    val context = LocalContext.current
    // Bumped on return from system screens so the permission state is read again.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh++ }

    val admin = ComponentName(context, AdminReceiver::class.java)
    val (mic, overlay, lock) = remember(refresh) {
        Triple(
            context.has(Manifest.permission.RECORD_AUDIO),
            SystemSettings.canDrawOverlays(context),
            context.getSystemService(DevicePolicyManager::class.java).isAdminActive(admin),
        )
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Hey Ultron (beta)", color = Color.White, fontSize = 22.sp)
        OutlinedButton(enabled = !mic, onClick = {
            val wanted = mutableListOf(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33) wanted += Manifest.permission.POST_NOTIFICATIONS
            ask.launch(wanted.toTypedArray())
        }) { Text(if (mic) "1. Microphone: allowed" else "1. Allow microphone") }
        OutlinedButton(enabled = !overlay, onClick = {
            context.startActivity(
                Intent(SystemSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
            )
        }) { Text(if (overlay) "2. Play songs: allowed" else "2. Allow display over other apps (for songs)") }
        OutlinedButton(enabled = !lock, onClick = {
            context.startActivity(
                Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Used only to lock the screen."),
            )
        }) { Text(if (lock) "3. Phone lock: allowed" else "3. Allow phone lock") }
        if (lock) {
            TextButton(onClick = {
                context.getSystemService(DevicePolicyManager::class.java).removeActiveAdmin(admin)
                refresh++
            }) { Text("Remove lock permission (needed before uninstall)", color = Red) }
        }
        Button(enabled = mic, onClick = {
            val service = Intent(context, VoiceService::class.java)
            if (VoiceService.running) context.stopService(service) else context.startForegroundService(service)
        }) { Text(if (VoiceService.running) "Stop listening" else "Start listening") }
        if (VoiceService.status.isNotEmpty()) Text(VoiceService.status, color = Color.Gray)
        Text(
            "Try: \"Hey Ultron, play Kesariya\" or \"Hey Ultron, lock the phone\".\n" +
                "Listening uses Android's speech service, so it may beep, use battery and data, " +
                "and can be stopped by the phone's battery saver.",
            color = Color.Gray, fontSize = 13.sp,
        )
        TextButton(onClick = done) { Text("Back", color = Red) }
    }
}
