package io.github.creasegumear.callcard.ui

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

enum class Perm(
    val title: String,
    val why: String,
    val required: Boolean,
    val runtimePermission: String? = null,
) {
    CONTACTS(
        "Contacts",
        "Look up who is calling in your address book. Nothing leaves the phone.",
        true, Manifest.permission.READ_CONTACTS,
    ),
    PHONE(
        "Phone",
        "Know when the phone starts ringing, is answered, or hangs up.",
        true, Manifest.permission.READ_PHONE_STATE,
    ),
    CALL_LOG(
        "Call logs",
        "Android only tells apps the caller's number if they have this permission. CallCard never reads your call history.",
        true, Manifest.permission.READ_CALL_LOG,
    ),
    OVERLAY(
        "Display over other apps",
        "Draw the caller card on top of the incoming-call screen, including when the phone is locked.",
        true,
    ),
    NOTIFICATION_ACCESS(
        "Notification access",
        "Detect calls that ring through the Google Voice app over Wi-Fi or data. CallCard only looks at Google Voice's call notifications.",
        true,
    ),
    BATTERY(
        "Unrestricted battery",
        "Stops Android from delaying CallCard when the app hasn't been opened for days.",
        false,
    ),
    NOTIFICATIONS(
        "Notifications",
        "Lets CallCard warn you if one of the permissions above gets turned off.",
        false, Manifest.permission.POST_NOTIFICATIONS,
    ),
}

object PermissionStatus {
    fun isGranted(ctx: Context, p: Perm): Boolean = when (p) {
        Perm.OVERLAY -> Settings.canDrawOverlays(ctx)
        Perm.NOTIFICATION_ACCESS ->
            NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        Perm.BATTERY ->
            ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)
        else -> ctx.checkSelfPermission(p.runtimePermission!!) == PackageManager.PERMISSION_GRANTED
    }

    fun missingRequired(ctx: Context): List<Perm> = Perm.entries.filter { it.required && !isGranted(ctx, it) }
}

/** Posts (or clears) a "CallCard needs attention" notification when a required permission is off. */
object AttentionNotifier {
    private const val CHANNEL = "attention"
    private const val ID = 1

    fun check(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val missing = PermissionStatus.missingRequired(ctx)
        if (missing.isEmpty()) {
            nm.cancel(ID)
            return
        }
        if (!PermissionStatus.isGranted(ctx, Perm.NOTIFICATIONS)) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Setup problems", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        nm.notify(
            ID,
            android.app.Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle("CallCard can't show caller cards")
                .setContentText("Turned off: " + missing.joinToString { it.title })
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }
}
