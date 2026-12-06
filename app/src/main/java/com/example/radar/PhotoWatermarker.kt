package com.example.radar

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

data class WatermarkMetadata(
    val timestampMs: Long,
    val speedKmh: Float,
    val speedLimitKmh: Float,
    val isViolation: Boolean,
    val objectLabel: String,
    val metersPerPixel: Float,
    val latitude: Double?,
    val longitude: Double?,
    val gpsAccuracyMeters: Float?,
    val applyWatermark: Boolean,
    val runOcr: Boolean
)

data class ProcessedPhotoResult(
    val detectedPlate: String
)

object PhotoWatermarker {

    private val dateFmt = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())

    suspend fun processCapturedPhoto(
        file: File,
        metadata: WatermarkMetadata,
        plateRecognizer: LicensePlateRecognizer
    ): ProcessedPhotoResult = withContext(Dispatchers.Default) {
        if (!file.exists()) return@withContext ProcessedPhotoResult("")

        val rotatedBitmap = decodeAndRotateBitmap(file, maxDimension = 1920)
            ?: return@withContext ProcessedPhotoResult("")

        val detectedPlate = if (metadata.runOcr) {
            runCatching { plateRecognizer.recognizePlate(rotatedBitmap) }.getOrDefault("")
        } else {
            ""
        }

        val finalBitmap = if (metadata.applyWatermark) {
            stampTelemetryBanner(rotatedBitmap, metadata, detectedPlate)
        } else {
            rotatedBitmap
        }

        runCatching {
            FileOutputStream(file).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
        }

        if (finalBitmap !== rotatedBitmap) {
            rotatedBitmap.recycle()
        }
        finalBitmap.recycle()

        ProcessedPhotoResult(detectedPlate = detectedPlate)
    }

    private fun decodeAndRotateBitmap(file: File, maxDimension: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        var inSampleSize = 1
        val longest = max(boundsOpts.outWidth, boundsOpts.outHeight)
        while (longest / inSampleSize > maxDimension) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inMutable = true
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null

        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        if (degrees == 0f) return raw

        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated !== raw) {
            raw.recycle()
        }
        return rotated
    }

    private fun stampTelemetryBanner(
        source: Bitmap,
        metadata: WatermarkMetadata,
        detectedPlate: String
    ): Bitmap {
        val mutable = if (source.isMutable) {
            source
        } else {
            source.copy(Bitmap.Config.ARGB_8888, true)
        }

        val canvas = Canvas(mutable)
        val w = mutable.width.toFloat()
        val h = mutable.height.toFloat()

        val bannerHeight = (h * 0.145f).coerceIn(110f, 260f)
        val bannerTop = h - bannerHeight
        val padH = (w * 0.025f).coerceAtLeast(16f)
        val stripeWidth = (w * 0.008f).coerceAtLeast(6f)

        val bgPaint = Paint().apply {
            color = Color.argb(215, 11, 15, 20)
            style = Paint.Style.FILL
        }
        val accentPaint = Paint().apply {
            color = if (metadata.isViolation) {
                Color.parseColor("#FF3B5C")
            } else {
                Color.parseColor("#00E676")
            }
            style = Paint.Style.FILL
        }

        canvas.drawRect(0f, bannerTop, w, h, bgPaint)
        canvas.drawRect(0f, bannerTop, stripeWidth, h, accentPaint)

        val primaryTextSize = (bannerHeight * 0.24f).coerceIn(18f, 44f)
        val secondaryTextSize = (bannerHeight * 0.19f).coerceIn(14f, 34f)

        val headlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (metadata.isViolation) Color.parseColor("#FF5C77") else Color.parseColor("#00E5FF")
            textSize = primaryTextSize
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F0F4F8")
            textSize = secondaryTextSize
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9FB0C7")
            textSize = secondaryTextSize
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }

        val excess = (metadata.speedKmh - metadata.speedLimitKmh).coerceAtLeast(0f)
        val statusText = if (metadata.isViolation) {
            String.format(Locale.US, "EXCESO +%.1f km/h", excess)
        } else {
            "EN RANGO"
        }
        val line1 = String.format(
            Locale.US,
            "VELORADAR | %.1f km/h (LÍM %.0f) | %s",
            metadata.speedKmh,
            metadata.speedLimitKmh,
            statusText
        )

        val plateStr = if (detectedPlate.isNotBlank()) detectedPlate else "N/D"
        val line2 = "FECHA: ${dateFmt.format(Date(metadata.timestampMs))} | PLACA: $plateStr | ${metadata.objectLabel}"

        val gpsStr = if (metadata.latitude != null && metadata.longitude != null) {
            val acc = metadata.gpsAccuracyMeters?.toInt() ?: 0
            String.format(Locale.US, "GPS: %.6f, %.6f (±%dm)", metadata.latitude, metadata.longitude, acc)
        } else {
            "GPS: Sin señal"
        }
        val line3 = String.format(Locale.US, "%s | ESCALA: %.5f m/px", gpsStr, metadata.metersPerPixel)

        val textX = stripeWidth + padH
        val y1 = bannerTop + bannerHeight * 0.30f
        val y2 = bannerTop + bannerHeight * 0.60f
        val y3 = bannerTop + bannerHeight * 0.87f

        canvas.drawText(line1, textX, y1, headlinePaint)
        canvas.drawText(line2, textX, y2, bodyPaint)
        canvas.drawText(line3, textX, y3, mutedPaint)

        return mutable
    }
}
