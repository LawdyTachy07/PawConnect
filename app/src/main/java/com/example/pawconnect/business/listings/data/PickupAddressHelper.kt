package com.example.pawconnect.business.listings.data

/**
 * Helper object to encode and decode custom designated pickup addresses embedded in pet description strings.
 * Delimiter: "\n[PICKUP_ADDRESS]: " or "[PICKUP_ADDRESS]: "
 */
object PickupAddressHelper {
    private const val DELIMITER = "\n[PICKUP_ADDRESS]: "
    private const val ALT_DELIMITER = "[PICKUP_ADDRESS]: "

    /**
     * Extracts clean description bio without the [PICKUP_ADDRESS] tag.
     */
    fun extractCleanDescription(rawDescription: String?): String {
        if (rawDescription.isNullOrBlank()) return ""
        val index1 = rawDescription.indexOf(DELIMITER)
        if (index1 != -1) return rawDescription.substring(0, index1).trim()
        val index2 = rawDescription.indexOf(ALT_DELIMITER)
        if (index2 != -1) return rawDescription.substring(0, index2).trim()
        return rawDescription.trim()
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
