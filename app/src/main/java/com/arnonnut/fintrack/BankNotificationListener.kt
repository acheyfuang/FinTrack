package com.arnonnut.fintrack

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

class BankNotificationListener : NotificationListenerService() {
    private val rules by lazy { Rules(this) }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        // our own notification is the 1 baht test
        val app = if (sbn.packageName == packageName) "K PLUS" else rules.apps[sbn.packageName]
        if (app == null) return

        val notification = sbn.notification
        // group summaries repeat what's already in the group
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = notification.extras
        // the script splits the message by line
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            .replace('\n', ' ')
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()

        val blocked = isBlocked("$title\n$text", rules.blockedWords)
        // package name only, never the message
        Log.i("FinTrack", "${sbn.packageName}: ${if (blocked) "blocked" else "accepted"}")
        if (blocked) return

        SendWorker.enqueue(this, Inbox.get(this).add(app, title, text))
    }
}
