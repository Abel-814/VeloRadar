package com.example.data.repository

import android.content.Context
import com.example.data.local.EvidenceDao
import com.example.data.local.EvidenceRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class EvidenceRepository(
    private val evidenceDao: EvidenceDao,
    private val appContext: Context
) {
    val allEvidence: Flow<List<EvidenceRecordEntity>> = evidenceDao.getAllEvidence()

    fun getEvidenceById(id: Long): Flow<EvidenceRecordEntity?> = evidenceDao.getEvidenceById(id)

    suspend fun insertRecord(record: EvidenceRecordEntity): Long = evidenceDao.insert(record)

    suspend fun updateNotes(id: Long, notes: String) = evidenceDao.updateNotes(id, notes)

    suspend fun updatePlateAndNotes(id: Long, plate: String, notes: String) =
        evidenceDao.updatePlateAndNotes(id, plate, notes)

    suspend fun deleteRecord(record: EvidenceRecordEntity) {
        evidenceDao.deleteById(record.id)
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(record.photoPath)
                if (file.exists()) file.delete()
            }
        }
    }

    suspend fun clearAll() {
        evidenceDao.deleteAll()
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(appContext.filesDir, "evidence")
                if (dir.exists()) {
                    dir.listFiles()?.forEach { it.delete() }
                }
            }
        }
    }

    fun createPhotoFile(prefix: String = "ev"): File {
        val dir = File(appContext.filesDir, "evidence")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
    }
}
