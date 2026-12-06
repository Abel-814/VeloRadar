package com.example.radar

import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import com.example.data.preferences.RadarConfig
import com.example.data.preferences.TargetFilter
import com.google.mlkit.vision.objects.DetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.ObjectDetector
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import java.util.concurrent.Executor

data class FrameTelemetry(
    val trackedObjects: List<TrackedObject> = emptyList(),
    val fps: Int = 0,
    val rawDetectionCount: Int = 0,
    val suppressedCount: Int = 0,
    val peakSpeedKmh: Float = 0f
)

class RadarDetectionEngine(
    private val speedTracker: SpeedTracker = SpeedTracker()
) {
    private val options = ObjectDetectorOptions.Builder()
        .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
        .enableMultipleObjects()
        .enableClassification()
        .build()

    private var isDetectorCreated = false

    val objectDetector: ObjectDetector by lazy {
        isDetectorCreated = true
        ObjectDetection.getClient(options)
    }

    private var frameCounter = 0
    private var fpsWindowStartNs = System.nanoTime()
    private var currentFps = 0

    fun createAnalyzer(
        callbackExecutor: Executor,
        configProvider: () -> RadarConfig,
        onTelemetry: (FrameTelemetry) -> Unit
    ): MlKitAnalyzer {
        return MlKitAnalyzer(
            listOf(objectDetector),
            ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED,
            callbackExecutor
        ) { result ->
            val nowNs = System.nanoTime()
            frameCounter++
            val elapsedNs = nowNs - fpsWindowStartNs
            if (elapsedNs >= 1_000_000_000L) {
                currentFps = ((frameCounter * 1_000_000_000L) / elapsedNs).toInt().coerceAtLeast(1)
                frameCounter = 0
                fpsWindowStartNs = nowNs
            }

            if (result?.getThrowable(objectDetector) != null) {
                return@MlKitAnalyzer
            }
            val objects = result?.getValue(objectDetector) ?: emptyList()
            val config = configProvider()

            val rawDetections = objects.mapNotNull { detected ->
                mapDetectedObject(detected, config.targetFilter)
            }

            val nmsResult = NmsFilter.apply(
                detections = rawDetections,
                iouThreshold = config.nmsIouThreshold,
                minConfidence = config.minConfidence
            )

            val tracked = speedTracker.update(
                detections = nmsResult.kept,
                timestampNs = nowNs,
                metersPerPixel = config.metersPerPixel,
                speedLimitKmh = config.speedLimitKmh
            )

            onTelemetry(
                FrameTelemetry(
                    trackedObjects = tracked,
                    fps = currentFps,
                    rawDetectionCount = nmsResult.totalBeforeNms,
                    suppressedCount = nmsResult.suppressedCount,
                    peakSpeedKmh = tracked.maxOfOrNull { it.speedKmh } ?: 0f
                )
            )
        }
    }

    private fun mapDetectedObject(
        obj: DetectedObject,
        filter: TargetFilter
    ): RawDetection? {
        val topLabel = obj.labels.maxByOrNull { it.confidence }
        val rawText = topLabel?.text?.lowercase().orEmpty()
        val confidence = topLabel?.confidence ?: 0.72f

        val (category, displayLabel) = when {
            rawText.contains("car") ||
                rawText.contains("vehicle") ||
                rawText.contains("truck") ||
                rawText.contains("bus") ||
                rawText.contains("bicycle") ||
                rawText.contains("motorcycle") -> DetectionCategory.VEHICLE to "Vehículo"

            rawText.contains("person") ||
                rawText.contains("fashion") -> DetectionCategory.PERSON to "Persona"

            rawText.isNotBlank() -> DetectionCategory.OBJECT to translateCategory(topLabel?.text ?: "Objeto")
            else -> DetectionCategory.OBJECT to "Móvil"
        }

        val matchesFilter = when (filter) {
            TargetFilter.ALL -> true
            TargetFilter.VEHICLES -> category == DetectionCategory.VEHICLE || category == DetectionCategory.OBJECT
            TargetFilter.PEOPLE -> category == DetectionCategory.PERSON
        }
        if (!matchesFilter) return null

        val r = obj.boundingBox
        return RawDetection(
            boundingBox = BoundingBoxF(
                left = r.left.toFloat(),
                top = r.top.toFloat(),
                right = r.right.toFloat(),
                bottom = r.bottom.toFloat()
            ),
            trackingId = obj.trackingId,
            label = displayLabel,
            category = category,
            confidence = confidence
        )
    }

    private fun translateCategory(english: String): String {
        return when (english.lowercase()) {
            "home good" -> "Objeto"
            "fashion good" -> "Persona / Prenda"
            "food" -> "Objeto"
            "place" -> "Zona"
            "plant" -> "Entorno"
            else -> english
        }
    }

    fun resetTracker() {
        speedTracker.reset()
    }

    fun close() {
        if (isDetectorCreated) {
            runCatching { objectDetector.close() }
        }
    }
}
