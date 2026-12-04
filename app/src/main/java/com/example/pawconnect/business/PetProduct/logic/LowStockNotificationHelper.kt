package com.example.pawconnect.business.PetProduct.logic

import android.content.Context
import com.example.pawconnect.PawConnectNotificationHelper
import com.example.pawconnect.business.PetProduct.data.BusinessProduct

object LowStockNotificationHelper {
    fun notifyLowStock(context: Context, lowStockProducts: List<BusinessProduct>) {
        if (lowStockProducts.isEmpty()) return
        lowStockProducts.take(3).forEachIndexed { index, product ->
            PawConnectNotificationHelper.showAdoptionStatusNotification(
                context = context,
                notificationId = 2000 + index,
                petName = product.name,
                status = "Low Stock (${product.stockQuantity} remaining)"
            )
        }
    }
}
