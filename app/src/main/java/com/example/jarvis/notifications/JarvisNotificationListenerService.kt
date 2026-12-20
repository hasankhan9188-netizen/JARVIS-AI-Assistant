package com.example.jarvis.notifications

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CapturedNotification(
    val packageName: String,
    val title: String,
    val text: String,
    val postedAtMs: Long
)

/**
 * Keeps recent notifications strictly in volatile memory for user-triggered reading only.
 * Never uploaded to any server or written to disk.
 */
object NotificationInbox {
    private const val MAX_ITEMS = 12
    private val _recent = MutableStateFlow<List<CapturedNotification>>(emptyList())
    val recent: StateFlow<List<CapturedNotification>> = _recent.asStateFlow()

    internal fun push(item: CapturedNotification) {
        val current = _recent.value.toMutableList()
        current.add(0, item)
        _recent.value = current.take(MAX_ITEMS)
    }

    fun clear() {
        _recent.value = emptyList()
    }

    fun isNotificationAccessEnabled(context: Context): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val target = ComponentName(context, JarvisNotificationListenerService::class.java)
            .flattenToString()
        return enabledListeners.split(":").any { it.equals(target, ignoreCase = true) }
    }
}

class JarvisNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        NotificationInbox.push(
            CapturedNotification(
                packageName = sbn.packageName,
                title = title.ifBlank { sbn.packageName.substringAfterLast(".") },
                text = text.take(240),
                postedAtMs = sbn.postTime
            )
        )
    }
}
