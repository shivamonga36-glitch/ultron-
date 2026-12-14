package com.ultron.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** Setup buttons for "Hey ULTRON" and phone control. */
@Composable
fun BackgroundSettings() {
    val context = LocalContext.current
    fun start() = context.startForegroundService(Intent(context, WakeService::class.java))
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted[Manifest.permission.RECORD_AUDIO] == true) start()
        else Toast.makeText(context, "Mic permission ke bina Hey Ultron nahi chalega", Toast.LENGTH_LONG).show()
    }
    val own = Uri.parse("package:${context.packageName}")

    Text("Hey ULTRON (background)", color = Color.White)
    Button(onClick = {
        if (WakeService.running) {
            context.stopService(Intent(context, WakeService::class.java))
        } else {
            val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33) needed.add(Manifest.permission.POST_NOTIFICATIONS)
            if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) start()
            else ask.launch(needed.toTypedArray())
        }
    }) { Text(if (WakeService.running) "Hey Ultron band karo" else "Hey Ultron chalu karo") }
    OutlinedButton(onClick = {
        context.startActivity(Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, own))
    }) { Text("A. Display over other apps (gaana, apps)") }
    OutlinedButton(onClick = {
        context.startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS))
    }) { Text("B. Accessibility on karo (phone lock)") }
    OutlinedButton(onClick = {
        context.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, own))
    }) { Text("C. App info (Autostart, battery, restricted settings)") }
}
