package com.example.pawconnect.user.product.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Keeps each customer's cart on the phone (Module 6),
 * so it is still there after logging out or closing the app.
 * Saved as "PR0001:2,PR0003:1" under the key cart_<userId>.
 */
object CartPrefs {
    private const val PREF_NAME = "pawconnect_cart_prefs"
    private const val KEY_PREFIX = "cart_"

    private var prefs: SharedPreferences? = null

    val isReady: Boolean
        get() = prefs != null

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        }
    }

    fun load(userId: String?): Map<String, Int> {
        if (userId == null) return emptyMap()
        val saved = prefs?.getString(KEY_PREFIX + userId, null) ?: return emptyMap()
        return saved.split(",").mapNotNull { entry ->
            val parts = entry.split(":")
            val quantity = parts.getOrNull(1)?.toIntOrNull()
            if (parts.size == 2 && parts[0].isNotBlank() && quantity != null && quantity > 0) {
                parts[0] to quantity
            } else null
        }.toMap()
    }

    fun save(userId: String?, cart: Map<String, Int>) {
        val p = prefs ?: return
        if (userId == null) return
        val key = KEY_PREFIX + userId
        if (cart.isEmpty()) {
            p.edit().remove(key).apply()
        } else {
            p.edit().putString(key, cart.entries.joinToString(",") { "${it.key}:${it.value}" }).apply()
        }
    }
}
