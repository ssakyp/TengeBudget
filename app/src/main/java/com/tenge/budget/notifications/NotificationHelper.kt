package com.tenge.budget.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tenge.budget.MainActivity
import com.tenge.budget.R
import com.tenge.budget.util.formatTenge

/**
 * Manages notification channels, Android 13+ POST_NOTIFICATIONS permission checks,
 * and notifications triggered by real budget/goal events and background cloud sync.
 */
class NotificationHelper(private val context: Context) {

    fun createChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val budgetChannel = NotificationChannel(
            CHANNEL_BUDGET_ALERTS,
            "Budget & Goal Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Alerts when a monthly budget nears or exceeds its limit, or when a savings goal completes."
        }

        val syncChannel = NotificationChannel(
            CHANNEL_CLOUD_SYNC,
            "Cloud Sync & Account Alerts",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Background synchronization results and authentication session notifications."
        }

        manager.createNotificationChannel(budgetChannel)
        manager.createNotificationChannel(syncChannel)
    }

    fun hasPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun notifyBudgetAlert(categoryName: String, spent: Double, limit: Double, exceeded: Boolean) {
        val title = if (exceeded) "Budget exceeded: $categoryName" else "Approaching budget limit: $categoryName"
        val body = if (exceeded) {
            "Spent ${formatTenge(spent)} of ${formatTenge(limit)} (${formatTenge(spent - limit)} over)."
        } else {
            val pct = if (limit > 0.0) ((spent / limit) * 100).toInt() else 0
            "Spent ${formatTenge(spent)} of ${formatTenge(limit)} ($pct%)."
        }
        post(
            id = NOTIFICATION_BUDGET_BASE + categoryName.hashCode(),
            channelId = CHANNEL_BUDGET_ALERTS,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun notifyGoalCompleted(goalName: String, targetAmount: Double) {
        post(
            id = NOTIFICATION_GOAL_BASE + goalName.hashCode(),
            channelId = CHANNEL_BUDGET_ALERTS,
            title = "Savings goal reached: $goalName",
            body = "You reached your ${formatTenge(targetAmount)} target!",
            priority = NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun notifySyncCompleted(accountsCount: Int, transactionsCount: Int) {
        post(
            id = NOTIFICATION_SYNC_STATUS,
            channelId = CHANNEL_CLOUD_SYNC,
            title = "Cloud sync complete",
            body = "Updated $accountsCount accounts and $transactionsCount transactions.",
            priority = NotificationCompat.PRIORITY_LOW
        )
    }

    fun notifySessionExpired() {
        post(
            id = NOTIFICATION_SESSION_EXPIRED,
            channelId = CHANNEL_CLOUD_SYNC,
            title = "Cloud session expired",
            body = "Please sign in again to resume background cloud sync.",
            priority = NotificationCompat.PRIORITY_DEFAULT
        )
    }

    private fun post(
        id: Int,
        channelId: String,
        title: String,
        body: String,
        priority: Int
    ) {
        if (!hasPermission()) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    companion object {
        const val CHANNEL_BUDGET_ALERTS = "budget_alerts"
        const val CHANNEL_CLOUD_SYNC = "cloud_sync"

        private const val NOTIFICATION_BUDGET_BASE = 10_000
        private const val NOTIFICATION_GOAL_BASE = 20_000
        private const val NOTIFICATION_SYNC_STATUS = 30_001
        private const val NOTIFICATION_SESSION_EXPIRED = 30_002
    }
}
