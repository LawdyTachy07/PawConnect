package com.example.pawconnect.business.listings.data

/**
 * Helper object to encode and decode custom designated pickup addresses and metadata embedded in pet description strings.
 * Delimiters: "\n[PICKUP_ADDRESS]: ", "[PICKUP_ADDRESS]: ", "\n[META]: ", "[META]: "
 */
object PickupAddressHelper {
    private const val DELIMITER = "\n[PICKUP_ADDRESS]: "
    private const val ALT_DELIMITER = "[PICKUP_ADDRESS]: "

    /**
     * Extracts clean description bio without any [META] or [PICKUP_ADDRESS] tags.
     */
    fun extractCleanDescription(rawDescription: String?): String {
        if (rawDescription.isNullOrBlank()) return ""
        val text = rawDescription.trim()
        val tags = listOf("\n[META]:", "[META]:", "\n[PICKUP_ADDRESS]:", "[PICKUP_ADDRESS]:")
        var cutIndex = -1
        for (tag in tags) {
            val idx = text.indexOf(tag)
            if (idx != -1 && (cutIndex == -1 || idx < cutIndex)) {
                cutIndex = idx
            }
        }
        return if (cutIndex != -1) text.substring(0, cutIndex).trim() else text
    }

    /**
     * Extracts activity level from [META]: activity=...|health=... tag in raw description.
     */
    fun extractActivityLevel(rawDescription: String?): String? {
        if (rawDescription.isNullOrBlank()) return null
        val metaTag = "[META]:"
        val idx = rawDescription.indexOf(metaTag)
        if (idx == -1) return null
        val metaSection = rawDescription.substring(idx + metaTag.length).trim()
        val endOfMeta = metaSection.indexOf("\n")
        val line = if (endOfMeta != -1) metaSection.substring(0, endOfMeta) else metaSection
        val parts = line.split("|")
        for (part in parts) {
            val kv = part.split("=")
            if (kv.size == 2 && kv[0].trim().equals("activity", ignoreCase = true)) {
                val act = kv[1].trim()
                if (act.isNotBlank()) return act
            }
        }
        return null
    }

    /**
     * Extracts health tags from [META]: activity=...|health=... tag in raw description.
     */
    fun extractHealthTags(rawDescription: String?): String? {
        if (rawDescription.isNullOrBlank()) return null
        val metaTag = "[META]:"
        val idx = rawDescription.indexOf(metaTag)
        if (idx == -1) return null
        val metaSection = rawDescription.substring(idx + metaTag.length).trim()
        val endOfMeta = metaSection.indexOf("\n")
        val line = if (endOfMeta != -1) metaSection.substring(0, endOfMeta) else metaSection
        val parts = line.split("|")
        for (part in parts) {
            val kv = part.split("=")
            if (kv.size == 2 && kv[0].trim().equals("health", ignoreCase = true)) {
                val health = kv[1].trim()
                if (health.isNotBlank()) return health
            }
        }
        return null
    }

    /**
     * Extracts the custom pickup address from description if tagged, or returns null.
     */
    fun extractCustomPickupAddress(rawDescription: String?): String? {
        if (rawDescription.isNullOrBlank()) return null
        val index1 = rawDescription.indexOf(DELIMITER)
        if (index1 != -1) {
            val addr = rawDescription.substring(index1 + DELIMITER.length).trim()
            return addr.ifBlank { null }
        }
        val index2 = rawDescription.indexOf(ALT_DELIMITER)
        if (index2 != -1) {
            val addr = rawDescription.substring(index2 + ALT_DELIMITER.length).trim()
            return addr.ifBlank { null }
        }
        return null
    }

    /**
     * Encodes clean description and optional custom pickup address into description string for cloud database.
     */
    fun encodeDescription(cleanDescription: String, customPickupAddress: String?): String {
        val cleanBio = cleanDescription.trim()
        val cleanAddr = customPickupAddress?.trim()
        return if (!cleanAddr.isNullOrBlank()) {
            if (cleanBio.isNotBlank()) {
                "$cleanBio$DELIMITER$cleanAddr"
            } else {
                "$ALT_DELIMITER$cleanAddr"
            }
        } else {
            cleanBio
        }
    }
}
