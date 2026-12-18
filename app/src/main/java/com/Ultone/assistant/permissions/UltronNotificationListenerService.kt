
package com.ultone.assistant.permissions

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class UltronNotificationListenerService :
    NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
    }

    override fun onNotificationPosted(
        sbn: StatusBarNotification?
    ) {
        super.onNotificationPosted(sbn)

        if (sbn == null) return

        // Notification handling will be implemented here.
    }

    override fun onNotificationRemoved(
        sbn: StatusBarNotification?
    ) {
        super.onNotificationRemoved(sbn)

        if (sbn == null) return

        // Notification removal handling will be implemented here.
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
    }
}
