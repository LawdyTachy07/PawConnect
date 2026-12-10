package com.example.pawconnect.user.adopt.data

import android.content.Context
import android.content.SharedPreferences

/**
 * SharedPreferences helper to persist seen decision banners and cleared notification IDs.
 */
object NotificationPrefs {
    private const val PREF_NAME = "pawconnect_notification_prefs"
    private const val KEY_SEEN_BANNERS = "seen_banner_keys"
    private const val KEY_CLEARED_IDS = "cleared_notification_ids"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun getSeenBannerKeys(context: Context): Set<String> {
        return getPrefs(context).getStringSet(KEY_SEEN_BANNERS, emptySet()) ?: emptySet()
    }

    fun markBannerSeen(context: Context, bannerKey: String) {
        val current = getSeenBannerKeys(context).toMutableSet()
        current.add(bannerKey)
        getPrefs(context).edit().putStringSet(KEY_SEEN_BANNERS, current).apply()
    }

    fun getClearedNotificationIds(context: Context): Set<String> {
        return getPrefs(context).getStringSet(KEY_CLEARED_IDS, emptySet()) ?: emptySet()
    }

    fun markNotificationCleared(context: Context, notificationId: String) {
        val current = getClearedNotificationIds(context).toMutableSet()
        current.add(notificationId)
        getPrefs(context).edit().putStringSet(KEY_CLEARED_IDS, current).apply()
    }

    fun clearAllNotifications(context: Context, notificationIds: Collection<String>) {
        val current = getClearedNotificationIds(context).toMutableSet()
        current.addAll(notificationIds)
        getPrefs(context).edit().putStringSet(KEY_CLEARED_IDS, current).apply()
    }

    private const val KEY_FAVORITE_PETS_PREFIX = "favorite_pet_ids_"
    private const val KEY_READ_NOTIFS_PREFIX = "read_notification_ids_"

    fun getFavoritePetIds(context: Context, userId: String): Set<String> {
        val key = KEY_FAVORITE_PETS_PREFIX + userId.ifBlank { "default" }
        return getPrefs(context).getStringSet(key, emptySet()) ?: emptySet()
    }

    fun saveFavoritePetIds(context: Context, userId: String, ids: Set<String>) {
        val key = KEY_FAVORITE_PETS_PREFIX + userId.ifBlank { "default" }
        getPrefs(context).edit().putStringSet(key, ids).apply()
    }

    fun getReadNotificationIds(context: Context, userId: String): Set<String> {
        val key = KEY_READ_NOTIFS_PREFIX + userId.ifBlank { "default" }
        return getPrefs(context).getStringSet(key, emptySet()) ?: emptySet()
    }

    fun saveReadNotificationIds(context: Context, userId: String, ids: Set<String>) {
        val key = KEY_READ_NOTIFS_PREFIX + userId.ifBlank { "default" }
        getPrefs(context).edit().putStringSet(key, ids).apply()
    }

    private const val KEY_HIDDEN_HISTORY_PREFIX = "hidden_history_app_ids_"

    fun getHiddenHistoryAppIds(context: Context, userId: String): Set<String> {
        val key = KEY_HIDDEN_HISTORY_PREFIX + userId.ifBlank { "default" }
        return getPrefs(context).getStringSet(key, emptySet()) ?: emptySet()
    }

    fun hideHistoryAppId(context: Context, userId: String, appId: String) {
        val key = KEY_HIDDEN_HISTORY_PREFIX + userId.ifBlank { "default" }
        val current = getHiddenHistoryAppIds(context, userId).toMutableSet()
        current.add(appId)
        getPrefs(context).edit().putStringSet(key, current).apply()
    }

    private const val KEY_HIDDEN_BUSINESS_PREFIX = "hidden_business_app_ids_"

    fun getHiddenBusinessAppIds(context: Context, businessId: String): Set<String> {
        val key = KEY_HIDDEN_BUSINESS_PREFIX + businessId.ifBlank { "default_business" }
        return getPrefs(context).getStringSet(key, emptySet()) ?: emptySet()
    }

    fun hideBusinessAppId(context: Context, businessId: String, appId: String) {
        val key = KEY_HIDDEN_BUSINESS_PREFIX + businessId.ifBlank { "default_business" }
        val current = getHiddenBusinessAppIds(context, businessId).toMutableSet()
        current.add(appId)
        getPrefs(context).edit().putStringSet(key, current).apply()
    }
}
