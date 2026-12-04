package com.example.pawconnect

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.pawconnect.business.PetProduct.data.BusinessProduct
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.user.order.data.OrderStatus
import com.example.pawconnect.user.order.data.UserOrder

/**
 * Phone notifications for Module 5 (Product Listing), Module 6 (Shopping Order)
 * and Unique Feature 3 (Low-Stock Notification).
 * Same style as PawConnectNotificationHelper (Member 2).
 *
 *  USER     - Order Placed, Order Status Update (shipped / completed)
 *  BUSINESS - New Order Received, Order Cancelled, Low Stock Alert
 *
 * The app remembers what it already announced (per account), so each event is shown only once.
 */
object ShopNotificationHelper {
    private const val CHANNEL_ID = "pawconnect_shop_updates"
    private const val CHANNEL_NAME = "Shop & Order Updates"
    private const val PREFS = "pawconnect_shop_notifications"
    private const val PAW_BLUE = 0xFF3A7CB8.toInt()

    // ---------------- USER ----------------

    /** Right after checkout succeeds. */
    fun showOrderPlaced(context: Context, orderId: String, total: Double) {
        show(
            context,
            notificationId = 7000 + idNumber(orderId),
            title = "Order Placed",
            message = "Your order #$orderId (RM %.2f) has been placed. The shop will prepare it soon.".format(total)
        )
        // remember it, so it is not announced again as a "status update"
        rememberStatus(context, "user", orderId, OrderStatus.PROCESSING)
    }

    /** Called when the customer's orders are loaded: tells them about orders the business shipped / completed. */
    fun checkCustomerOrderUpdates(context: Context, orders: List<UserOrder>) {
        val firstTime = !hasHistory(context, "user")
        orders.forEach { order ->
            val oldStatus = lastStatus(context, "user", order.orderId)
            if (!firstTime && oldStatus != null && oldStatus != order.status.name) {
                // Only changes made by the business (the customer cancels orders themselves, so no alert for that)
                val message = when (order.status) {
                    OrderStatus.SHIPPED -> "Your order #${order.orderId} has been shipped and is on the way."
                    OrderStatus.COMPLETED -> "Your order #${order.orderId} has been completed. Thank you for shopping!"
                    else -> null
                }
                if (message != null) {
                    show(context, 6000 + idNumber(order.orderId), "Order Status Update", message)
                }
            }
            rememberStatus(context, "user", order.orderId, order.status)
        }
        markHistory(context, "user")
    }

    // ---------------- BUSINESS ----------------

    /** Called when the business's orders are loaded: new orders and orders the customer cancelled. */
    fun checkBusinessOrderUpdates(context: Context, orders: List<UserOrder>) {
        val firstTime = !hasHistory(context, "business")
        orders.forEach { order ->
            val oldStatus = lastStatus(context, "business", order.orderId)
            if (!firstTime) {
                if (oldStatus == null && order.status == OrderStatus.PROCESSING) {
                    val items = order.items.joinToString(", ") { "${it.quantity} × ${it.productName}" }
                    show(
                        context,
                        notificationId = 4000 + idNumber(order.orderId),
                        title = "New Order Received",
                        message = "Order #${order.orderId} from ${order.customerName}: $items. Total RM %.2f.".format(order.subtotal)
                    )
                } else if (oldStatus != null && oldStatus != OrderStatus.CANCELLED.name && order.status == OrderStatus.CANCELLED) {
                    show(
                        context,
                        notificationId = 5000 + idNumber(order.orderId),
                        title = "Order Cancelled",
                        message = "Order #${order.orderId} from ${order.customerName} was cancelled by the customer. The stock has been returned."
                    )
                }
            }
            rememberStatus(context, "business", order.orderId, order.status)
        }
        markHistory(context, "business")
    }

    /** Unique Feature 3: a product reached or fell below its minimum stock level. */
    fun notifyLowStock(context: Context, lowStockProducts: List<BusinessProduct>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = "low_stock_${UserSession.accountId}"
        val alreadyAlerted = prefs.getStringSet(key, emptySet()).orEmpty()
        val lowIds = lowStockProducts.map { it.id }.toSet()

        val newAlerts = lowStockProducts.filter { it.id !in alreadyAlerted }
        if (newAlerts.isNotEmpty()) {
            val title = if (newAlerts.size == 1) "Low Stock Alert" else "Low Stock Alert (${newAlerts.size} products)"
            val message = newAlerts.joinToString("\n") { product ->
                if (product.stockQuantity <= 0) "${product.name} is sold out. Restock now."
                else "${product.name} has only ${product.stockQuantity} left (minimum ${product.minStockLevel}). Restock soon."
            }
            show(context, 3001, title, message)
        }
        // products that were restocked can be announced again next time they run low
        prefs.edit().putStringSet(key, lowIds).apply()
    }

    /** Notify business when a new service appointment is booked. */
    fun checkBusinessAppointmentUpdates(context: Context, appointments: List<com.example.pawconnect.user.service.data.UserServiceAppointment>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = "business_appts_${UserSession.accountId}"
        val seenAppts = prefs.getStringSet(key, emptySet()).orEmpty()
        val currentIds = appointments.map { it.appointmentId }.toSet()

        val newAppts = appointments.filter { it.appointmentId !in seenAppts && it.status == com.example.pawconnect.user.service.data.ServiceAppointmentStatus.PENDING }
        if (newAppts.isNotEmpty() && seenAppts.isNotEmpty()) {
            newAppts.forEach { appt ->
                show(
                    context,
                    notificationId = 8000 + idNumber(appt.appointmentId),
                    title = "New Service Booking! #${appt.appointmentId}",
                    message = "${appt.serviceName} booked for ${appt.appointmentDate} at ${appt.startTime}."
                )
            }
        }
        prefs.edit().putStringSet(key, currentIds).apply()
    }

    // ---------------- shared ----------------

    private fun show(context: Context, notificationId: Int, title: String, message: String) {
        createNotificationChannel(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_paw)
            .setColor(PAW_BLUE)
            .setContentTitle(title)
            .setContentText(message.lineSequence().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
    }

    private fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Order updates and low-stock alerts for the pet shop"
                enableVibration(true)
                enableLights(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    // Remembers each order's last status per account, e.g. "O0012" -> "SHIPPED"
    private fun statusKey(role: String, orderId: String) = "status_${role}_${UserSession.accountId}_$orderId"
    private fun historyKey(role: String) = "history_${role}_${UserSession.accountId}"

    private fun lastStatus(context: Context, role: String, orderId: String): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(statusKey(role, orderId), null)

    private fun rememberStatus(context: Context, role: String, orderId: String, status: OrderStatus) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(statusKey(role, orderId), status.name).apply()
    }

    // The first time an account opens its orders, everything is just remembered (no flood of old alerts)
    private fun hasHistory(context: Context, role: String): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(historyKey(role), false)

    private fun markHistory(context: Context, role: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(historyKey(role), true).apply()
    }

    /** "O0012" -> 12, used to give every order its own notification */
    private fun idNumber(orderId: String): Int = orderId.filter { it.isDigit() }.toIntOrNull() ?: orderId.hashCode() and 0xFFF
}
