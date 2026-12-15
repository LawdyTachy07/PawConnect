package com.example.pawconnect.user.adopt.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AdoptionNoteHelper {
    private const val TAG_SHELTER_NOTE = "\n[SHELTER_NOTE]: "
    private const val TAG_DEADLINE_1 = "\n[PICKUP_DEADLINE]: "
    private const val TAG_DEADLINE_2 = "\n[PICKUP_ADDRESS_DEADLINE]: "
    private const val TAG_HANDOVER = "\n[HANDOVER_COMPLETED]"

    fun extractApplicantMessage(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var result = raw
        val tagIndex = result.indexOf("\n[")
        if (tagIndex != -1) {
            result = result.substring(0, tagIndex)
        }
        return result.trim()
    }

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

    fun extractIsHandoverCompleted(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        return raw.contains(TAG_HANDOVER)
    }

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

    fun formatDeadline(deadlineMillis: Long?): String? {
        if (deadlineMillis == null) return null
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
        return sdf.format(Date(deadlineMillis))
    }
}
