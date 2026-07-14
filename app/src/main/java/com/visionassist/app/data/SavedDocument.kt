package com.visionassist.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A saved OCR readout, persisted on "shake to save" per specs/function3.md
 * §3.B ("Post-Read Actions" — Save Document).
 */
@Entity(tableName = "saved_documents")
data class SavedDocument(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val summary: String,
    val rawText: String,
    val savedAtEpochMillis: Long
)
