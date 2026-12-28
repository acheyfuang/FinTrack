package com.arnonnut.fintrack

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import java.time.LocalDateTime
import java.time.chrono.ThaiBuddhistChronology
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A fake K PLUS "money in" notification for 1.00 baht. */
fun postTestNotification(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    if (!manager.areNotificationsEnabled()) {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        )
        return
    }

    manager.createNotificationChannel(
        NotificationChannel("test", "Test", NotificationManager.IMPORTANCE_DEFAULT)
    )
    val now = DateTimeFormatter.ofPattern("d MMM yy HH:mm", Locale.forLanguageTag("th"))
        .withChronology(ThaiBuddhistChronology.INSTANCE)
        .format(LocalDateTime.now())
    manager.notify(
        1,
        Notification.Builder(context, "test")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("รายการเงินเข้า")
            .setContentText("บัญชี xxx-x-x0000-x จำนวนเงิน 1.00 บาท วันที่ $now น.")
            .build()
    )
}
