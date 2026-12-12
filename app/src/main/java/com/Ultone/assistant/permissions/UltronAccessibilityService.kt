
package com.ultone.assistant.permissions

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class UltronAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Accessibility events will be handled here later.
    }

    override fun onInterrupt() {
        // Nothing to interrupt yet.
    }
}
