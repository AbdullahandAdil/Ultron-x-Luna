
package com.ultone.assistant.permissions

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

class UltronNotificationListenerService :
    NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d("UltronNotification", "Notification Listener Connected")
    }

    override fun onNotificationPosted(
        sbn: StatusBarNotification?
    ) {
        super.onNotificationPosted(sbn)

        if (sbn == null) return

        Log.d(
            "UltronNotification",
            "New notification received from: ${sbn.packageName}"
        )
    }

    override fun onNotificationRemoved(
        sbn: StatusBarNotification?
    ) {
        super.onNotificationRemoved(sbn)

        if (sbn == null) return

        Log.d(
            "UltronNotification",
            "Notification removed from: ${sbn.packageName}"
        )
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.d("UltronNotification", "Notification Listener Disconnected")
    }
}
