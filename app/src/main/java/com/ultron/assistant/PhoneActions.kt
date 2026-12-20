package com.ultron.assistant

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings as AndroidSettings

/** Carries out a command and returns the sentence to say. It never claims more than it did. */
fun perform(context: Context, command: Command, fromBackground: Boolean): String {
    if (fromBackground && (command is Command.Play || command is Command.Open) &&
        !AndroidSettings.canDrawOverlays(context)
    ) return "Boss, pehle Settings mein Display over other apps ki permission do."
    return when (command) {
        Command.Lock ->
            if (LockService.lock()) "Phone lock kar raha hoon."
            else "Lock ke liye Settings mein ULTRON Accessibility on karo."
        is Command.Play -> play(context, command.song)
        is Command.Open -> open(context, command.app)
        is Command.Torch -> torch(context, command.on)
        is Command.Volume -> {
            val audio = context.getSystemService(AudioManager::class.java)
            val direction = if (command.up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
            repeat(2) { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI) }
            if (command.up) "Volume badha diya." else "Volume kam kar diya."
        }
    }
}

private fun start(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: ActivityNotFoundException) {
    false
} catch (e: SecurityException) {
    false
}

private fun play(context: Context, song: String): String {
    val music = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
        .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
        .putExtra(SearchManager.QUERY, song)
    if (start(context, music)) return "$song chala raha hoon."
    val web = Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(song))
    return if (start(context, Intent(Intent.ACTION_VIEW, web))) "YouTube pe $song dhoond diya hai."
    else "Gaana chalane wala app nahi mila."
}

private fun open(context: Context, name: String): String {
    val packages = context.packageManager
    val apps = packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
    val wanted = name.replace(" ", "")
    fun label(i: Int) = apps[i].loadLabel(packages).toString().lowercase().replace(" ", "")
    val found = apps.indices.firstOrNull { label(it) == wanted }
        ?: apps.indices.firstOrNull { label(it).contains(wanted) }
        ?: return "$name naam ka app nahi mila."
    val intent = packages.getLaunchIntentForPackage(apps[found].activityInfo.packageName)
    return if (intent != null && start(context, intent)) "$name khol raha hoon." else "$name nahi khul paya."
}

private fun torch(context: Context, on: Boolean): String = runCatching {
    val cameras = context.getSystemService(CameraManager::class.java)
    val id = cameras.cameraIdList.first {
        cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
    }
    cameras.setTorchMode(id, on)
    if (on) "Torch on kar di." else "Torch band kar di."
}.getOrDefault("Torch control nahi ho payi.")
