package it.marescotti.olleemaps

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Listens for Google Maps' ongoing navigation notification and forwards the
 * next manoeuvre to the watch. Android keeps this service alive on its own
 * once notification access is granted.
 */
class NavListener : NotificationListenerService() {

    companion object {
        private const val MAPS = "com.google.android.apps.maps"
        private var lastSent: String = ""
    }

    private var link: WatchLink? = null

    private fun link(): WatchLink {
        val existing = link
        if (existing != null) return existing
        val created = WatchLink(applicationContext)
        link = created
        return created
    }

    override fun onListenerConnected() {
        Diary.add(this, "lettura notifiche attiva")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != MAPS) return

        val extras = sbn.notification.extras ?: return
        fun field(key: String) = extras.getCharSequence(key)?.toString().orEmpty().trim()

        val title = field(Notification.EXTRA_TITLE)
        val text = field(Notification.EXTRA_TEXT)
        val big = field(Notification.EXTRA_BIG_TEXT)
        val sub = field(Notification.EXTRA_SUB_TEXT)
        val info = field(Notification.EXTRA_INFO_TEXT)
        val summary = field(Notification.EXTRA_SUMMARY_TEXT)

        val turnText = listOf(title, text, big).filter { it.isNotEmpty() }.joinToString("  ")
        val etaText = listOf(sub, info, summary).filter { it.isNotEmpty() }.joinToString("  ")
        if (turnText.isEmpty() && etaText.isEmpty()) return

        val nav = NavParser.parse(turnText, etaText)
        if (nav == null) {
            Diary.add(this, "non interpretata | svolta: \"$turnText\" | viaggio: \"$etaText\"")
            return
        }

        val message = NavParser.message(nav)
        if (message == lastSent) return
        lastSent = message

        Diary.add(this, "$message  <- \"$turnText\" | \"$etaText\"")
        link().send(message)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName != MAPS) return
        if (lastSent.isEmpty()) return
        lastSent = ""
        Diary.add(this, "X  (navigazione chiusa)")
        link().send("X")
    }
}
