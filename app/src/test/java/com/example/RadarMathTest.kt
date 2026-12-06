package com.example

import com.example.radar.BoundingBoxF
import com.example.radar.DetectionCategory
import com.example.radar.LicensePlateParser
import com.example.radar.NmsFilter
import com.example.radar.RawDetection
import com.example.radar.SpeedTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarMathTest {

    @Test
    fun nmsSuppressesOverlappingBoxesAbove45PercentIoU() {
        val primary = RawDetection(
            boundingBox = BoundingBoxF(100f, 100f, 200f, 200f),
            trackingId = 1,
            label = "Vehículo",
            category = DetectionCategory.VEHICLE,
            confidence = 0.92f
        )
        val duplicate = RawDetection(
            boundingBox = BoundingBoxF(105f, 105f, 205f, 205f),
            trackingId = 2,
            label = "Vehículo",
            category = DetectionCategory.VEHICLE,
            confidence = 0.78f
        )
        val separate = RawDetection(
            boundingBox = BoundingBoxF(400f, 100f, 500f, 200f),
            trackingId = 3,
            label = "Persona",
            category = DetectionCategory.PERSON,
            confidence = 0.81f
        )

        val result = NmsFilter.apply(
            detections = listOf(primary, duplicate, separate),
            iouThreshold = 0.45f,
            minConfidence = 0.35f
        )

        assertEquals(2, result.kept.size)
        assertEquals(1, result.suppressedCount)
        assertEquals(0.92f, result.kept.first().confidence, 0.001f)
    }

    @Test
    fun speedTrackerComputesVelocityInKmhFromCalibratedMetersPerPixel() {
        val tracker = SpeedTracker()
        val metersPerPixel = 0.05f // 1 px = 0.05 m
        val limitKmh = 40f

        val t0 = 1_000_000_000L
        val t1 = 2_000_000_000L // dt = 1.0 s

        val det0 = RawDetection(
            boundingBox = BoundingBoxF(0f, 0f, 100f, 100f), // center (50, 50)
            trackingId = 7,
            label = "Vehículo",
            category = DetectionCategory.VEHICLE,
            confidence = 0.9f
        )
        val det1 = RawDetection(
            boundingBox = BoundingBoxF(200f, 0f, 300f, 100f), // center (250, 50) -> dx = 200 px = 10 m in 1s = 36 km/h
            trackingId = 7,
            label = "Vehículo",
            category = DetectionCategory.VEHICLE,
            confidence = 0.9f
        )

        val frame0 = tracker.update(listOf(det0), t0, metersPerPixel, limitKmh)
        assertEquals(0f, frame0.first().speedKmh, 0.01f)

        val frame1 = tracker.update(listOf(det1), t1, metersPerPixel, limitKmh)
        // Smoothed speed = 0 * 0.65 + 36.0 * 0.35 = 12.6 km/h on first update
        assertEquals(12.6f, frame1.first().speedKmh, 0.1f)
        assertTrue(!frame1.first().isExceedingLimit)
    }

    @Test
    fun licensePlateParserExtractsDominicanAndStandardPlates() {
        val drPlate = LicensePlateParser.extractBestPlate(
            listOf("REPUBLICA DOMINICANA", "G 482910", "DIGESETT")
        )
        assertEquals("G482910", drPlate)

        val intlPlate = LicensePlateParser.extractBestPlate(
            listOf("TOYOTA", "ABC-1234", "SPEED")
        )
        assertEquals("ABC1234", intlPlate)

        val none = LicensePlateParser.extractBestPlate(listOf("STOP", "RADAR", "KMH"))
        assertEquals("", none)
    }
}
