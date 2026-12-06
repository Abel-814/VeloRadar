package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.radarDataStore: DataStore<Preferences> by preferencesDataStore(name = "radar_config")

enum class TargetFilter(val labelEs: String) {
    ALL("Todos"),
    VEHICLES("Vehículos"),
    PEOPLE("Personas")
}

data class RadarConfig(
    val speedLimitKmh: Float = 40f,
    val metersPerPixel: Float = 0.025f,
    val isCalibrated: Boolean = false,
    val calibrationRealMeters: Float = 5.0f,
    val calibrationPixelDist: Float = 200f,
    val calPoint1XNorm: Float = 0.22f,
    val calPoint1YNorm: Float = 0.56f,
    val calPoint2XNorm: Float = 0.78f,
    val calPoint2YNorm: Float = 0.56f,
    val nmsIouThreshold: Float = 0.45f,
    val minConfidence: Float = 0.45f,
    val autoCaptureEnabled: Boolean = true,
    val captureCooldownSec: Int = 4,
    val targetFilter: TargetFilter = TargetFilter.ALL,
    val useFrontCamera: Boolean = false,
    val watermarkEnabled: Boolean = true,
    val plateOcrEnabled: Boolean = true
)

class RadarPreferencesRepository(private val context: Context) {

    private object Keys {
        val SPEED_LIMIT = floatPreferencesKey("speed_limit_kmh")
        val METERS_PER_PIXEL = floatPreferencesKey("meters_per_pixel")
        val IS_CALIBRATED = booleanPreferencesKey("is_calibrated")
        val CAL_REAL_METERS = floatPreferencesKey("cal_real_meters")
        val CAL_PIXEL_DIST = floatPreferencesKey("cal_pixel_dist")
        val CAL_P1_X = floatPreferencesKey("cal_p1_x")
        val CAL_P1_Y = floatPreferencesKey("cal_p1_y")
        val CAL_P2_X = floatPreferencesKey("cal_p2_x")
        val CAL_P2_Y = floatPreferencesKey("cal_p2_y")
        val NMS_IOU = floatPreferencesKey("nms_iou_threshold")
        val MIN_CONFIDENCE = floatPreferencesKey("min_confidence")
        val AUTO_CAPTURE = booleanPreferencesKey("auto_capture_enabled")
        val COOLDOWN_SEC = intPreferencesKey("capture_cooldown_sec")
        val TARGET_FILTER = stringPreferencesKey("target_filter")
        val USE_FRONT_CAM = booleanPreferencesKey("use_front_camera")
        val WATERMARK_ENABLED = booleanPreferencesKey("watermark_enabled")
        val PLATE_OCR_ENABLED = booleanPreferencesKey("plate_ocr_enabled")
    }

    val configFlow: Flow<RadarConfig> = context.radarDataStore.data.map { prefs ->
        val filterName = prefs[Keys.TARGET_FILTER] ?: TargetFilter.ALL.name
        val filter = runCatching { TargetFilter.valueOf(filterName) }.getOrDefault(TargetFilter.ALL)
        RadarConfig(
            speedLimitKmh = prefs[Keys.SPEED_LIMIT] ?: 40f,
            metersPerPixel = prefs[Keys.METERS_PER_PIXEL] ?: 0.025f,
            isCalibrated = prefs[Keys.IS_CALIBRATED] ?: false,
            calibrationRealMeters = prefs[Keys.CAL_REAL_METERS] ?: 5.0f,
            calibrationPixelDist = prefs[Keys.CAL_PIXEL_DIST] ?: 200f,
            calPoint1XNorm = prefs[Keys.CAL_P1_X] ?: 0.22f,
            calPoint1YNorm = prefs[Keys.CAL_P1_Y] ?: 0.56f,
            calPoint2XNorm = prefs[Keys.CAL_P2_X] ?: 0.78f,
            calPoint2YNorm = prefs[Keys.CAL_P2_Y] ?: 0.56f,
            nmsIouThreshold = prefs[Keys.NMS_IOU] ?: 0.45f,
            minConfidence = prefs[Keys.MIN_CONFIDENCE] ?: 0.45f,
            autoCaptureEnabled = prefs[Keys.AUTO_CAPTURE] ?: true,
            captureCooldownSec = prefs[Keys.COOLDOWN_SEC] ?: 4,
            targetFilter = filter,
            useFrontCamera = prefs[Keys.USE_FRONT_CAM] ?: false,
            watermarkEnabled = prefs[Keys.WATERMARK_ENABLED] ?: true,
            plateOcrEnabled = prefs[Keys.PLATE_OCR_ENABLED] ?: true
        )
    }

    suspend fun saveCalibration(
        realMeters: Float,
        pixelDistance: Float,
        p1XNorm: Float,
        p1YNorm: Float,
        p2XNorm: Float,
        p2YNorm: Float
    ) {
        val safePx = pixelDistance.coerceAtLeast(10f)
        val mPerPx = (realMeters / safePx).coerceIn(0.0005f, 1.0f)
        context.radarDataStore.edit { prefs ->
            prefs[Keys.METERS_PER_PIXEL] = mPerPx
            prefs[Keys.IS_CALIBRATED] = true
            prefs[Keys.CAL_REAL_METERS] = realMeters
            prefs[Keys.CAL_PIXEL_DIST] = safePx
            prefs[Keys.CAL_P1_X] = p1XNorm
            prefs[Keys.CAL_P1_Y] = p1YNorm
            prefs[Keys.CAL_P2_X] = p2XNorm
            prefs[Keys.CAL_P2_Y] = p2YNorm
        }
    }

    suspend fun resetCalibration() {
        context.radarDataStore.edit { prefs ->
            prefs[Keys.METERS_PER_PIXEL] = 0.025f
            prefs[Keys.IS_CALIBRATED] = false
            prefs[Keys.CAL_REAL_METERS] = 5.0f
            prefs[Keys.CAL_PIXEL_DIST] = 200f
            prefs[Keys.CAL_P1_X] = 0.22f
            prefs[Keys.CAL_P1_Y] = 0.56f
            prefs[Keys.CAL_P2_X] = 0.78f
            prefs[Keys.CAL_P2_Y] = 0.56f
        }
    }

    suspend fun setSpeedLimit(limitKmh: Float) {
        context.radarDataStore.edit { it[Keys.SPEED_LIMIT] = limitKmh.coerceIn(5f, 200f) }
    }

    suspend fun setNmsIouThreshold(iou: Float) {
        context.radarDataStore.edit { it[Keys.NMS_IOU] = iou.coerceIn(0.20f, 0.85f) }
    }

    suspend fun setMinConfidence(conf: Float) {
        context.radarDataStore.edit { it[Keys.MIN_CONFIDENCE] = conf.coerceIn(0.20f, 0.95f) }
    }

    suspend fun setAutoCapture(enabled: Boolean) {
        context.radarDataStore.edit { it[Keys.AUTO_CAPTURE] = enabled }
    }

    suspend fun setCaptureCooldownSec(seconds: Int) {
        context.radarDataStore.edit { it[Keys.COOLDOWN_SEC] = seconds.coerceIn(1, 30) }
    }

    suspend fun setTargetFilter(filter: TargetFilter) {
        context.radarDataStore.edit { it[Keys.TARGET_FILTER] = filter.name }
    }

    suspend fun toggleCameraLens(useFront: Boolean) {
        context.radarDataStore.edit { it[Keys.USE_FRONT_CAM] = useFront }
    }

    suspend fun setWatermarkEnabled(enabled: Boolean) {
        context.radarDataStore.edit { it[Keys.WATERMARK_ENABLED] = enabled }
    }

    suspend fun setPlateOcrEnabled(enabled: Boolean) {
        context.radarDataStore.edit { it[Keys.PLATE_OCR_ENABLED] = enabled }
    }
}
