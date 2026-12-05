package com.example.pawconnect.user.adopt.data

/**
 * Helper object to encode and decode adoption reason strings formatted with structured shelter decision notes.
 * Delimiter: "\n[SHELTER_NOTE]: "
 */
object AdoptionNoteHelper {
    private const val DELIMITER = "\n[SHELTER_NOTE]: "

    /**
     * Extracts the user's original applicant message prior to any shelter decision note.
     */
    fun extractApplicantMessage(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val index = raw.indexOf(DELIMITER)
        return if (index != -1) {
            raw.substring(0, index).trim()
        } else {
            raw.trim()
        }
    }

    /**
     * Extracts the shelter decision reason following the delimiter, or returns null if not present.
     */
    fun extractShelterNote(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val index = raw.indexOf(DELIMITER)
        return if (index != -1) {
            val note = raw.substring(index + DELIMITER.length).trim()
            note.ifBlank { null }
        } else {
            null
        }
    }

    /**
     * Encodes applicant message and shelter decision note into a single structured string.
     */
    fun encode(applicantMessage: String, shelterNote: String?): String {
        val cleanMsg = applicantMessage.trim()
        val cleanNote = shelterNote?.trim()
        return if (!cleanNote.isNullOrBlank()) {
            "$cleanMsg$DELIMITER$cleanNote"
        } else {
            cleanMsg
        }
    }
}
