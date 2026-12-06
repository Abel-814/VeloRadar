package com.example.ui

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.EvidenceRecordEntity
import com.example.data.preferences.RadarConfig
import com.example.data.preferences.RadarPreferencesRepository
import com.example.data.preferences.TargetFilter
import com.example.data.repository.EvidenceRepository
import com.example.location.GpsFix
import com.example.location.LocationTracker
import com.example.radar.FrameTelemetry
import com.example.radar.LicensePlateRecognizer
import com.example.radar.PhotoWatermarker
import com.example.radar.RadarDetectionEngine
import com.example.radar.TrackedObject
import com.example.radar.WatermarkMetadata
import com.example.report.ReportExporter
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.hypot

data class CalibrationUiState(
    val isCalibrating: Boolean = false,
    val point1Px: Offset? = null,
    val point2Px: Offset? = null,
    val viewportWidth: Float = 1f,
    val viewportHeight: Float = 1f,
    val showDistanceDialog: Boolean = false
) {
    val pixelDistance: Float
        get() {
            val p1 = point1Px ?: return 0f
            val p2 = point2Px ?: return 0f
            return hypot(p2.x - p1.x, p2.y - p1.y)
        }
}

data class CaptureFeedback(
    val speedKmh: Float,
    val label: String,
    val isViolation: Boolean,
    val isManual: Boolean,
    val detectedPlate: String = ""
)

data class PendingCaptureRequest(
    val file: File,
    val timestampMs: Long,
    val label: String,
    val trackingId: Int,
    val speedKmh: Float,
    val speedLimitKmh: Float,
    val isViolation: Boolean,
    val isManual: Boolean,
    val confidence: Float,
    val metersPerPixel: Float,
    val latitude: Double?,
    val longitude: Double?,
    val gpsAccuracyMeters: Float?,
    val applyWatermark: Boolean,
    val runOcr: Boolean
)

class RadarViewModel(
    private val preferencesRepository: RadarPreferencesRepository,
    private val evidenceRepository: EvidenceRepository,
    private val locationTracker: LocationTracker,
    val detectionEngine: RadarDetectionEngine,
    private val plateRecognizer: LicensePlateRecognizer = LicensePlateRecognizer()
) : ViewModel() {

    val gpsFix: StateFlow<GpsFix?> = locationTracker.currentFix

    val config: StateFlow<RadarConfig> = preferencesRepository.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = RadarConfig()
    )

    val evidenceList: StateFlow<List<EvidenceRecordEntity>> = evidenceRepository.allEvidence.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _telemetry = MutableStateFlow(FrameTelemetry())
    val telemetry: StateFlow<FrameTelemetry> = _telemetry.asStateFlow()

    private val _calibrationState = MutableStateFlow(CalibrationUiState())
    val calibrationState: StateFlow<CalibrationUiState> = _calibrationState.asStateFlow()

    private val _captureFeedback = MutableSharedFlow<CaptureFeedback>(extraBufferCapacity = 4)
    val captureFeedback: SharedFlow<CaptureFeedback> = _captureFeedback.asSharedFlow()

    private val _captureRequests = MutableSharedFlow<PendingCaptureRequest>(extraBufferCapacity = 4)
    val captureRequests: SharedFlow<PendingCaptureRequest> = _captureRequests.asSharedFlow()

    private val _statusMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val statusMessage: SharedFlow<String> = _statusMessage.asSharedFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val lastCaptureByTrackId = ConcurrentHashMap<Int, Long>()
    @Volatile
    private var lastGlobalAutoCaptureMs = 0L

    fun onTelemetryUpdated(newTelemetry: FrameTelemetry) {
        _telemetry.value = newTelemetry
        val cfg = config.value
        if (!cfg.autoCaptureEnabled || _calibrationState.value.isCalibrating) return

        val offender = newTelemetry.trackedObjects
            .firstOrNull { it.isExceedingLimit } ?: return

        val now = System.currentTimeMillis()
        val cooldownMs = cfg.captureCooldownSec * 1000L
        val lastForTrack = lastCaptureByTrackId[offender.trackingId] ?: 0L

        if (now - lastGlobalAutoCaptureMs >= 1600L && now - lastForTrack >= cooldownMs) {
            lastGlobalAutoCaptureMs = now
            lastCaptureByTrackId[offender.trackingId] = now
            enqueuePhotoCapture(
                tracked = offender,
                isManual = false,
                cfg = cfg
            )
        }
    }

    fun triggerManualCapture() {
        val cfg = config.value
        val fastest = _telemetry.value.trackedObjects.firstOrNull()
        enqueuePhotoCapture(
            tracked = fastest,
            isManual = true,
            cfg = cfg
        )
    }

    private fun enqueuePhotoCapture(
        tracked: TrackedObject?,
        isManual: Boolean,
        cfg: RadarConfig
    ) {
        val prefix = if (isManual) "manual" else "radar"
        val file = evidenceRepository.createPhotoFile(prefix)
        val speed = tracked?.speedKmh ?: 0f
        val fix = gpsFix.value
        val request = PendingCaptureRequest(
            file = file,
            timestampMs = System.currentTimeMillis(),
            label = tracked?.label ?: if (isManual) "Captura Manual" else "Móvil",
            trackingId = tracked?.trackingId ?: 0,
            speedKmh = speed,
            speedLimitKmh = cfg.speedLimitKmh,
            isViolation = speed > cfg.speedLimitKmh,
            isManual = isManual,
            confidence = tracked?.confidence ?: 1.0f,
            metersPerPixel = cfg.metersPerPixel,
            latitude = fix?.latitude,
            longitude = fix?.longitude,
            gpsAccuracyMeters = fix?.accuracyMeters,
            applyWatermark = cfg.watermarkEnabled,
            runOcr = cfg.plateOcrEnabled
        )
        _captureRequests.tryEmit(request)
    }

    fun onPhotoSaved(request: PendingCaptureRequest) {
        viewModelScope.launch {
            val processed = PhotoWatermarker.processCapturedPhoto(
                file = request.file,
                metadata = WatermarkMetadata(
                    timestampMs = request.timestampMs,
                    speedKmh = request.speedKmh,
                    speedLimitKmh = request.speedLimitKmh,
                    isViolation = request.isViolation,
                    objectLabel = request.label,
                    metersPerPixel = request.metersPerPixel,
                    latitude = request.latitude,
                    longitude = request.longitude,
                    gpsAccuracyMeters = request.gpsAccuracyMeters,
                    applyWatermark = request.applyWatermark,
                    runOcr = request.runOcr
                ),
                plateRecognizer = plateRecognizer
            )

            evidenceRepository.insertRecord(
                EvidenceRecordEntity(
                    timestampMs = request.timestampMs,
                    objectLabel = request.label,
                    trackingId = request.trackingId,
                    speedKmh = request.speedKmh,
                    speedLimitKmh = request.speedLimitKmh,
                    isViolation = request.isViolation,
                    isManualCapture = request.isManual,
                    confidence = request.confidence,
                    metersPerPixel = request.metersPerPixel,
                    photoPath = request.file.absolutePath,
                    latitude = request.latitude,
                    longitude = request.longitude,
                    gpsAccuracyMeters = request.gpsAccuracyMeters,
                    detectedPlate = processed.detectedPlate
                )
            )
            _captureFeedback.tryEmit(
                CaptureFeedback(
                    speedKmh = request.speedKmh,
                    label = request.label,
                    isViolation = request.isViolation,
                    isManual = request.isManual,
                    detectedPlate = processed.detectedPlate
                )
            )
        }
    }

    fun hasLocationPermission(): Boolean = locationTracker.hasLocationPermission()

    fun startLocationUpdates() = locationTracker.startUpdates()

    fun stopLocationUpdates() = locationTracker.stopUpdates()

    fun onPhotoCaptureError(message: String) {
        _statusMessage.tryEmit("Error al guardar fotografía: $message")
    }

    fun toggleCalibrationMode() {
        val current = _calibrationState.value
        _calibrationState.value = if (current.isCalibrating) {
            CalibrationUiState(isCalibrating = false)
        } else {
            CalibrationUiState(
                isCalibrating = true,
                point1Px = null,
                point2Px = null,
                viewportWidth = current.viewportWidth,
                viewportHeight = current.viewportHeight
            )
        }
    }

    fun updateViewportSize(width: Float, height: Float) {
        if (width > 1f && height > 1f) {
            _calibrationState.value = _calibrationState.value.copy(
                viewportWidth = width,
                viewportHeight = height
            )
        }
    }

    fun onCalibrationTap(tapOffset: Offset) {
        val current = _calibrationState.value
        if (!current.isCalibrating) return
        when {
            current.point1Px == null -> {
                _calibrationState.value = current.copy(point1Px = tapOffset)
            }
            current.point2Px == null -> {
                val dist = hypot(
                    tapOffset.x - current.point1Px.x,
                    tapOffset.y - current.point1Px.y
                )
                if (dist >= 24f) {
                    _calibrationState.value = current.copy(
                        point2Px = tapOffset,
                        showDistanceDialog = true
                    )
                } else {
                    _statusMessage.tryEmit("Separa un poco más el segundo punto de calibración")
                }
            }
            else -> {
                // Restart selection with first point at new tap
                _calibrationState.value = current.copy(
                    point1Px = tapOffset,
                    point2Px = null,
                    showDistanceDialog = false
                )
            }
        }
    }

    fun dismissCalibrationDialog() {
        _calibrationState.value = _calibrationState.value.copy(showDistanceDialog = false)
    }

    fun reopenCalibrationDistanceDialog() {
        val current = _calibrationState.value
        if (current.point1Px != null && current.point2Px != null) {
            _calibrationState.value = current.copy(showDistanceDialog = true)
        }
    }

    fun confirmCalibration(realMeters: Float) {
        val state = _calibrationState.value
        val p1 = state.point1Px ?: return
        val p2 = state.point2Px ?: return
        val pxDist = state.pixelDistance
        if (pxDist < 10f || realMeters <= 0f) return

        val w = state.viewportWidth.coerceAtLeast(1f)
        val h = state.viewportHeight.coerceAtLeast(1f)

        viewModelScope.launch {
            preferencesRepository.saveCalibration(
                realMeters = realMeters,
                pixelDistance = pxDist,
                p1XNorm = (p1.x / w).coerceIn(0f, 1f),
                p1YNorm = (p1.y / h).coerceIn(0f, 1f),
                p2XNorm = (p2.x / w).coerceIn(0f, 1f),
                p2YNorm = (p2.y / h).coerceIn(0f, 1f)
            )
            detectionEngine.resetTracker()
            _calibrationState.value = CalibrationUiState(
                isCalibrating = false,
                viewportWidth = w,
                viewportHeight = h
            )
            _statusMessage.tryEmit(
                String.format("Calibración guardada: %.4f m/px", realMeters / pxDist)
            )
        }
    }

    fun resetCalibration() {
        viewModelScope.launch {
            preferencesRepository.resetCalibration()
            detectionEngine.resetTracker()
            _statusMessage.tryEmit("Calibración restablecida a valores predeterminados")
        }
    }

    fun setSpeedLimit(limitKmh: Float) {
        viewModelScope.launch { preferencesRepository.setSpeedLimit(limitKmh) }
    }

    fun setNmsIouThreshold(iou: Float) {
        viewModelScope.launch { preferencesRepository.setNmsIouThreshold(iou) }
    }

    fun setMinConfidence(conf: Float) {
        viewModelScope.launch { preferencesRepository.setMinConfidence(conf) }
    }

    fun setAutoCapture(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoCapture(enabled) }
    }

    fun setCaptureCooldownSec(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setCaptureCooldownSec(seconds) }
    }

    fun setTargetFilter(filter: TargetFilter) {
        viewModelScope.launch {
            preferencesRepository.setTargetFilter(filter)
            detectionEngine.resetTracker()
        }
    }

    fun toggleCameraLens() {
        viewModelScope.launch {
            preferencesRepository.toggleCameraLens(!config.value.useFrontCamera)
            detectionEngine.resetTracker()
        }
    }

    fun setWatermarkEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setWatermarkEnabled(enabled) }
    }

    fun setPlateOcrEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setPlateOcrEnabled(enabled) }
    }

    fun updateEvidencePlateAndNotes(id: Long, plate: String, notes: String) {
        viewModelScope.launch {
            evidenceRepository.updatePlateAndNotes(id, plate.uppercase().trim(), notes)
            _statusMessage.tryEmit("Placa y notas actualizadas")
        }
    }

    fun deleteEvidence(record: EvidenceRecordEntity) {
        viewModelScope.launch {
            evidenceRepository.deleteRecord(record)
            _statusMessage.tryEmit("Registro eliminado")
        }
    }

    fun clearAllEvidence() {
        viewModelScope.launch {
            evidenceRepository.clearAll()
            _statusMessage.tryEmit("Historial de evidencias vaciado")
        }
    }

    fun exportCsvAndShare(context: Context, records: List<EvidenceRecordEntity>) {
        if (records.isEmpty()) {
            _statusMessage.tryEmit("No hay registros para exportar")
            return
        }
        viewModelScope.launch {
            _isExporting.value = true
            runCatching {
                val file = ReportExporter.exportCsv(context, records)
                ReportExporter.shareReportFile(
                    context = context,
                    file = file,
                    mimeType = "text/csv",
                    chooserTitle = "Compartir reporte CSV"
                )
            }.onFailure { err ->
                _statusMessage.tryEmit("Error exportando CSV: ${err.localizedMessage}")
            }
            _isExporting.value = false
        }
    }

    fun exportPdfAndShare(context: Context, records: List<EvidenceRecordEntity>) {
        if (records.isEmpty()) {
            _statusMessage.tryEmit("No hay registros para exportar")
            return
        }
        viewModelScope.launch {
            _isExporting.value = true
            runCatching {
                val file = ReportExporter.exportPdf(context, records, config.value)
                ReportExporter.shareReportFile(
                    context = context,
                    file = file,
                    mimeType = "application/pdf",
                    chooserTitle = "Compartir reporte PDF"
                )
            }.onFailure { err ->
                _statusMessage.tryEmit("Error exportando PDF: ${err.localizedMessage}")
            }
            _isExporting.value = false
        }
    }

    override fun onCleared() {
        super.onCleared()
        locationTracker.stopUpdates()
        detectionEngine.close()
        plateRecognizer.close()
    }
}

class RadarViewModelFactory(
    private val preferencesRepository: RadarPreferencesRepository,
    private val evidenceRepository: EvidenceRepository,
    private val locationTracker: LocationTracker
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return RadarViewModel(
            preferencesRepository = preferencesRepository,
            evidenceRepository = evidenceRepository,
            locationTracker = locationTracker,
            detectionEngine = RadarDetectionEngine()
        ) as T
    }
}
