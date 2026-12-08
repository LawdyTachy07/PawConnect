package com.example.pawconnect.user.adopt.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Helper object to encode and decode adoption reason strings formatted with structured shelter decision notes,
 * pickup deadlines, and physical handover status markers.
 * Delimiters:
 * - "\n[SHELTER_NOTE]: "
 * - "\n[PICKUP_DEADLINE]: " or "\n[PICKUP_ADDRESS_DEADLINE]: "
 * - "\n[HANDOVER_COMPLETED]"
 */
object AdoptionNoteHelper {
    private const val TAG_SHELTER_NOTE = "\n[SHELTER_NOTE]: "
    private const val TAG_DEADLINE_1 = "\n[PICKUP_DEADLINE]: "
    private const val TAG_DEADLINE_2 = "\n[PICKUP_ADDRESS_DEADLINE]: "
    private const val TAG_HANDOVER = "\n[HANDOVER_COMPLETED]"

    /**
     * Extracts the user's original applicant message prior to any structured metadata tags.
     */
    fun extractApplicantMessage(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var result = raw
        val tagIndex = result.indexOf("\n[")
        if (tagIndex != -1) {
            result = result.substring(0, tagIndex)
        }
        return result.trim()
    }

    /**
     * Extracts the shelter decision reason following the [SHELTER_NOTE] tag, or returns null if not present.
     */
    fun extractShelterNote(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val index = raw.indexOf(TAG_SHELTER_NOTE)
        if (index != -1) {
            val substring = raw.substring(index + TAG_SHELTER_NOTE.length)
            val nextTagIndex = substring.indexOf("\n[")
            val note = if (nextTagIndex != -1) substring.substring(0, nextTagIndex) else substring
            return note.trim().ifBlank { null }
        }
        return null
    }

    /**
     * Extracts the pickup deadline timestamp in milliseconds if present, or returns null.
     */
    fun extractPickupDeadlineMillis(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        var index = raw.indexOf(TAG_DEADLINE_1)
        var tagLen = TAG_DEADLINE_1.length
        if (index == -1) {
            index = raw.indexOf(TAG_DEADLINE_2)
            tagLen = TAG_DEADLINE_2.length
        }
        if (index != -1) {
            val substring = raw.substring(index + tagLen)
            val nextTagIndex = substring.indexOf("\n[")
            val numStr = if (nextTagIndex != -1) substring.substring(0, nextTagIndex) else substring
            return numStr.trim().toLongOrNull()
        }
        return null
    }

    /**
     * Returns true if the physical handover has been confirmed and tagged with [HANDOVER_COMPLETED].
     */
    fun extractIsHandoverCompleted(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        return raw.contains(TAG_HANDOVER)
    }

    /**
     * Encodes applicant message and structured metadata into a single string for cloud persistence.
     */
    fun encode(
        applicantMessage: String,
        shelterNote: String? = null,
        pickupDeadlineMillis: Long? = null,
        isHandoverCompleted: Boolean = false
    ): String {
        val sb = StringBuilder(applicantMessage.trim())
        if (!shelterNote.isNullOrBlank()) {
            sb.append(TAG_SHELTER_NOTE).append(shelterNote.trim())
        }
        if (pickupDeadlineMillis != null) {
            sb.append(TAG_DEADLINE_1).append(pickupDeadlineMillis)
        }
        if (isHandoverCompleted) {
            sb.append(TAG_HANDOVER)
        }
        return sb.toString()
    }

    /**
     * Formats a deadline timestamp into "dd MMM yyyy, hh:mm a" string (e.g., "10 Dec 2026, 05:50 PM").
     */
    fun formatDeadline(deadlineMillis: Long?): String? {
        if (deadlineMillis == null) return null
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
        return sdf.format(Date(deadlineMillis))
    }
}
