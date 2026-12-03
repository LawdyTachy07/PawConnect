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
}
