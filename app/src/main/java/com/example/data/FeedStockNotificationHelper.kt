package com.example.data

import android.Manifest
import android.annotation.SuppressLint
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
import com.example.MainActivity
import com.example.R
import com.example.model.FeedItem
import kotlin.math.abs

object FeedStockNotificationHelper {
    const val CHANNEL_LOW_STOCK = "equigestao_low_stock_alerts"
    private const val PREFS_NAME = "equigestao_stock_alerts"
    private const val PREF_PREFIX = "notified_sig_"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_LOW_STOCK)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_LOW_STOCK,
                    "Alertas de Estoque de Ração",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifica quando a quantidade de uma marca de ração ou insumo cai abaixo do limite definido."
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun findLowStockFeedItems(items: List<FeedItem>): List<FeedItem> =
        items.filter { it.minStockQty > 0.0 && it.stockQty < it.minStockQty }
            .sortedBy { if (it.minStockQty > 0.0) it.stockQty / it.minStockQty else 0.0 }

    /**
     * Sends Android push notifications for feed brands whose stock fell below the user-defined threshold.
     * Tracks signatures per item so notifications trigger when an item newly drops below threshold,
     * drops lower, or its threshold is raised above current stock, without spamming on recomposition.
     */
    fun notifyNewlyLowStockItems(
        context: Context,
        allFeedItems: List<FeedItem>,
        forceNotifyItemIds: Set<String> = emptySet()
    ): List<FeedItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lowItems = findLowStockFeedItems(allFeedItems)
        val lowIds = lowItems.map { it.id }.toSet()

        // Clear stored alert state for items that were replenished above threshold
        allFeedItems.filter { it.id !in lowIds && it.id.isNotBlank() }.forEach { replenished ->
            if (prefs.contains("$PREF_PREFIX${replenished.id}")) {
                prefs.edit().remove("$PREF_PREFIX${replenished.id}").apply()
            }
        }

        if (lowItems.isEmpty() || !hasNotificationPermission(context)) {
            return emptyList()
        }

        ensureChannel(context)
        val notifiedNow = mutableListOf<FeedItem>()
        lowItems.forEach { item ->
            val signature = "${"%.2f".format(item.stockQty)}|${"%.2f".format(item.minStockQty)}"
            val prevSignature = prefs.getString("$PREF_PREFIX${item.id}", null)
            val shouldSend = item.id in forceNotifyItemIds || prevSignature != signature
            if (shouldSend) {
                postLowStockNotification(context, item)
                prefs.edit().putString("$PREF_PREFIX${item.id}", signature).apply()
                notifiedNow += item
            }
        }
        return notifiedNow
    }

    @SuppressLint("MissingPermission")
    fun postLowStockNotification(context: Context, item: FeedItem) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            abs(item.id.hashCode()),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val brandLabel = buildString {
            append(item.name)
            if (item.subType.isNotBlank()) append(" (${item.subType})")
        }
        val bodyText = "Saldo atual: ${"%.1f".format(item.stockQty)} ${item.unit} — abaixo do limite mínimo de ${"%.1f".format(item.minStockQty)} ${item.unit}."

        val notification = NotificationCompat.Builder(context, CHANNEL_LOW_STOCK)
            .setSmallIcon(R.drawable.ic_stat_feed_alert)
            .setContentTitle("Estoque Baixo: $brandLabel")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(
                10_000 + (abs(item.id.hashCode()) % 50_000),
                notification
            )
        }
    }
}
