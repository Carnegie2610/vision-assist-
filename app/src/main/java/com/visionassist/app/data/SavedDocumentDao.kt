package com.visionassist.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface SavedDocumentDao {

    @Insert
    suspend fun insert(document: SavedDocument): Long

    @Query("SELECT * FROM saved_documents ORDER BY savedAtEpochMillis DESC")
    suspend fun getAll(): List<SavedDocument>
}
