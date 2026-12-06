package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "evidence_records")
data class EvidenceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val objectLabel: String,
    val trackingId: Int,
    val speedKmh: Float,
    val speedLimitKmh: Float,
    val isViolation: Boolean,
    val isManualCapture: Boolean,
    val confidence: Float,
    val metersPerPixel: Float,
    val photoPath: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val gpsAccuracyMeters: Float? = null,
    val detectedPlate: String = "",
    val notes: String = ""
)
