package com.ultron.assistant

import android.app.admin.DeviceAdminReceiver

/** Lets ULTRON lock the screen. The only policy requested is force-lock. */
class AdminReceiver : DeviceAdminReceiver()
