package com.hyperos.clash120hz.service

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.hyperos.clash120hz.core.FixManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class ClashDetectionService : AccessibilityService() {

    companion object {
        private const val TAG = "ClashDetectionService"
        const val TARGET_PACKAGE = "com.supercell.clashroyale"

        @Volatile
        var isServiceRunning: Boolean = false
            private set
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onServiceConnected() {
        super.onServiceConnected()
        isServiceRunning = true
        Log.i(TAG, "ClashDetectionService connected and listening")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkgName = event.packageName?.toString() ?: return
            if (pkgName == TARGET_PACKAGE) {
                Log.i(TAG, "Target application $TARGET_PACKAGE appeared in foreground")

                if (FixManager.isAutoFixEnabled.value) {
                    serviceScope.launch {
                        FixManager.triggerFix(force = false, source = "Clash Royale in primo piano")
                    }
                } else {
                    Log.d(TAG, "Auto-fix is disabled in settings. Skipping.")
                }
            }
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "ClashDetectionService interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning = false
        serviceScope.cancel()
        Log.i(TAG, "ClashDetectionService destroyed")
    }
}
