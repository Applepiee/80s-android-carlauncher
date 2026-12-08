package com.retro.vfdlauncher.debug

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Process
import android.service.notification.StatusBarNotification
import com.retro.vfdlauncher.data.phone.PhoneCalls

/**
 * Debug builds only. Posts a call-style notification so the call bar can be tested without a
 * real call:
 * see [FakeCallActivity] for the adb command. The ANSWER / DECLINE / HANG UP buttons come back
 * here and move the fake call along.
 */
class FakeCallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val nm = context.getSystemService(NotificationManager::class.java)
        runCatching { nm.createNotificationChannel(NotificationChannel(CHANNEL, "Fake call (debug)", NotificationManager.IMPORTANCE_LOW)) }
        val stage = intent.getStringExtra("stage") ?: "ringing"
        if (stage == "end") {
            nm.cancel(ID)
            PhoneCalls.clear()
            return
        }
        fun action(title: String, next: String) = Notification.Action.Builder(
            null, title,
            PendingIntent.getBroadcast(
                context.applicationContext, next.hashCode(),
                Intent(context.applicationContext, FakeCallReceiver::class.java).putExtra("stage", next),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        ).build()
        val b = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setCategory(Notification.CATEGORY_CALL)
            .setOngoing(true)
            .setContentTitle("SARAH")
        // Same wording as WhatsApp's call notifications.
        when (stage) {
            "ringing" -> b.setContentText("Incoming voice call").addAction(action("Decline", "end")).addAction(action("Answer", "active"))
            "nobuttons" -> b.setContentText("Incoming voice call")
            "calling" -> b.setContentText("Ringing…").addAction(action("Hang up", "end"))
            else -> b.setContentText("Ongoing voice call").addAction(action("Hang up", "end"))
        }
        // No content intent: OPEN WHATSAPP then falls back to WhatsApp (or the PHONE key's app).
        val n = b.build()
        // Post it for real, and also hand it straight to PhoneCalls: some phones block this app's
        // notifications, and the listener path itself is covered by CallParserTest.
        runCatching { nm.notify(ID, n) }
        @Suppress("DEPRECATION")
        PhoneCalls.onPosted(
            StatusBarNotification(
                context.packageName, context.packageName, ID, null, Process.myUid(), Process.myPid(), 0,
                n, Process.myUserHandle(), System.currentTimeMillis(),
            ),
        )
    }

    private companion object {
        const val CHANNEL = "fakecall"
        const val ID = 4242
    }
}
