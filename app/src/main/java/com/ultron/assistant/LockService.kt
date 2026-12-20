package com.ultron.assistant

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityEvent

/** Used only to lock the screen. It asks for no window content and ignores every event. */
class LockService : AccessibilityService() {
    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    companion object {
        private var instance: LockService? = null
        fun lock(): Boolean = Build.VERSION.SDK_INT >= 28 &&
            instance?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true
    }
}
