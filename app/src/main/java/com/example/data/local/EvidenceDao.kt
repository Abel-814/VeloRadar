package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface EvidenceDao {
    @Query("SELECT * FROM evidence_records ORDER BY timestampMs DESC")
    fun getAllEvidence(): Flow<List<EvidenceRecordEntity>>

    @Query("SELECT * FROM evidence_records WHERE id = :id")
    fun getEvidenceById(id: Long): Flow<EvidenceRecordEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: EvidenceRecordEntity): Long

    @Query("UPDATE evidence_records SET notes = :notes WHERE id = :id")
    suspend fun updateNotes(id: Long, notes: String)

    @Query("UPDATE evidence_records SET detectedPlate = :plate, notes = :notes WHERE id = :id")
    suspend fun updatePlateAndNotes(id: Long, plate: String, notes: String)

    @Query("DELETE FROM evidence_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM evidence_records")
    suspend fun deleteAll()
}
