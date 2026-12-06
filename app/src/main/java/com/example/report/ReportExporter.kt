package com.example.report

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.local.EvidenceRecordEntity
import com.example.data.preferences.RadarConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {

    private val fileDateFmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
    private val displayDateFmt = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())

    suspend fun exportCsv(
        context: Context,
        records: List<EvidenceRecordEntity>
    ): File = withContext(Dispatchers.IO) {
        val reportDir = File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }
        val file = File(reportDir, "veloradar_evidencia_${fileDateFmt.format(Date())}.csv")

        file.bufferedWriter(Charsets.UTF_8).use { writer ->
            // UTF-8 BOM for clean Excel opening on Windows/Android
            writer.write("\uFEFF")
            writer.appendLine("ID,Fecha_Hora,Placa_OCR,Tipo_Objeto,ID_Rastreo,Velocidad_kmh,Limite_kmh,Exceso_kmh,Infraccion,Modo_Captura,Confianza_pct,Calibracion_m_px,Latitud,Longitud,Precision_GPS_m,Notas,Ruta_Foto")
            for (item in records) {
                val excess = (item.speedKmh - item.speedLimitKmh).coerceAtLeast(0f)
                val dateStr = displayDateFmt.format(Date(item.timestampMs))
                val mode = if (item.isManualCapture) "Manual" else "Auto-Radar"
                val status = if (item.isViolation) "SI" else "NO"
                val latStr = item.latitude?.let { String.format(Locale.US, "%.6f", it) } ?: ""
                val lonStr = item.longitude?.let { String.format(Locale.US, "%.6f", it) } ?: ""
                val accStr = item.gpsAccuracyMeters?.let { String.format(Locale.US, "%.1f", it) } ?: ""
                val row = listOf(
                    item.id.toString(),
                    escapeCsv(dateStr),
                    escapeCsv(item.detectedPlate),
                    escapeCsv(item.objectLabel),
                    item.trackingId.toString(),
                    String.format(Locale.US, "%.1f", item.speedKmh),
                    String.format(Locale.US, "%.1f", item.speedLimitKmh),
                    String.format(Locale.US, "%.1f", excess),
                    status,
                    mode,
                    String.format(Locale.US, "%.0f", item.confidence * 100f),
                    String.format(Locale.US, "%.5f", item.metersPerPixel),
                    latStr,
                    lonStr,
                    accStr,
                    escapeCsv(item.notes),
                    escapeCsv(item.photoPath)
                ).joinToString(",")
                writer.appendLine(row)
            }
        }
        file
    }

    suspend fun exportPdf(
        context: Context,
        records: List<EvidenceRecordEntity>,
        config: RadarConfig
    ): File = withContext(Dispatchers.IO) {
        val reportDir = File(context.cacheDir, "reports").apply { if (!exists()) mkdirs() }
        val file = File(reportDir, "veloradar_reporte_${fileDateFmt.format(Date())}.pdf")

        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f

        val bgPaint = Paint().apply { color = Color.parseColor("#0B0F14") }
        val cardPaint = Paint().apply {
            color = Color.parseColor("#131A24")
            isAntiAlias = true
        }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#2E3D52")
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
            isAntiAlias = true
        }
        val headerPaint = Paint().apply {
            color = Color.parseColor("#00E5FF")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val titlePaint = Paint().apply {
            color = Color.parseColor("#F0F4F8")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#9FB0C7")
            textSize = 10f
            isAntiAlias = true
        }
        val alertPaint = Paint().apply {
            color = Color.parseColor("#FF3B5C")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val okPaint = Paint().apply {
            color = Color.parseColor("#00E676")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)

        var y = drawHeader(canvas, pageWidth, margin, headerPaint, titlePaint, bodyPaint, records, config)

        val cardHeight = 162f
        val gap = 14f

        if (records.isEmpty()) {
            canvas.drawText("No hay registros de evidencia disponibles.", margin, y + 24f, bodyPaint)
        } else {
            for (record in records) {
                if (y + cardHeight > pageHeight - margin) {
                    pdf.finishPage(page)
                    pageNumber++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)
                    canvas.drawText("VeloRadar — Continuación (Pág. $pageNumber)", margin, margin + 12f, headerPaint)
                    y = margin + 32f
                }

                val cardRect = RectF(margin, y, pageWidth - margin, y + cardHeight)
                canvas.drawRoundRect(cardRect, 12f, 12f, cardPaint)
                canvas.drawRoundRect(cardRect, 12f, 12f, borderPaint)

                // Draw embedded photo thumbnail
                val photoBox = RectF(margin + 10f, y + 10f, margin + 146f, y + cardHeight - 10f)
                val bmp = decodeSampledBitmap(record.photoPath, 260, 260)
                if (bmp != null) {
                    val srcRect = Rect(0, 0, bmp.width, bmp.height)
                    canvas.drawBitmap(bmp, srcRect, photoBox, null)
                    bmp.recycle()
                } else {
                    canvas.drawRect(photoBox, borderPaint)
                    canvas.drawText("Sin foto", photoBox.left + 32f, photoBox.centerY(), bodyPaint)
                }

                // Draw telemetry details
                val textX = margin + 162f
                var textY = y + 24f
                val speedText = String.format(Locale.US, "%.1f km/h", record.speedKmh)
                val limitText = String.format(Locale.US, "Límite: %.0f km/h", record.speedLimitKmh)
                val statusLabel = if (record.isViolation) "EXCESO DE VELOCIDAD" else "CAPTURA EN RANGO"

                val plateLabel = if (record.detectedPlate.isNotBlank()) record.detectedPlate else "N/D"
                canvas.drawText(
                    "#${record.id} • ${record.objectLabel} • Placa: $plateLabel",
                    textX,
                    textY,
                    titlePaint
                )
                textY += 18f
                canvas.drawText(
                    "$speedText  |  $statusLabel",
                    textX,
                    textY,
                    if (record.isViolation) alertPaint else okPaint
                )
                textY += 18f
                canvas.drawText(
                    "Fecha: ${displayDateFmt.format(Date(record.timestampMs))}",
                    textX,
                    textY,
                    bodyPaint
                )
                textY += 16f
                val excess = (record.speedKmh - record.speedLimitKmh).coerceAtLeast(0f)
                canvas.drawText(
                    "$limitText  |  Exceso: +${String.format(Locale.US, "%.1f", excess)} km/h",
                    textX,
                    textY,
                    bodyPaint
                )
                textY += 16f
                val gpsLine = if (record.latitude != null && record.longitude != null) {
                    String.format(
                        Locale.US,
                        "GPS: %.6f, %.6f (±%.0fm)",
                        record.latitude,
                        record.longitude,
                        record.gpsAccuracyMeters ?: 0f
                    )
                } else {
                    "GPS: No disponible"
                }
                canvas.drawText(gpsLine, textX, textY, bodyPaint)
                textY += 16f
                val modeStr = if (record.isManualCapture) "Manual" else "Auto-Radar"
                canvas.drawText(
                    "$modeStr  |  Escala: ${String.format(Locale.US, "%.5f", record.metersPerPixel)} m/px",
                    textX,
                    textY,
                    bodyPaint
                )
                if (record.notes.isNotBlank()) {
                    textY += 16f
                    val trimmed = if (record.notes.length > 52) record.notes.take(52) + "..." else record.notes
                    canvas.drawText("Notas: $trimmed", textX, textY, bodyPaint)
                }

                y += cardHeight + gap
            }
        }

        pdf.finishPage(page)
        FileOutputStream(file).use { out ->
            pdf.writeTo(out)
        }
        pdf.close()
        file
    }

    private fun drawHeader(
        canvas: Canvas,
        pageWidth: Int,
        margin: Float,
        headerPaint: Paint,
        titlePaint: Paint,
        bodyPaint: Paint,
        records: List<EvidenceRecordEntity>,
        config: RadarConfig
    ): Float {
        var y = margin + 14f
        canvas.drawText("VELORADAR — REPORTE DE FOTODETECCIÓN", margin, y, headerPaint)
        y += 20f
        canvas.drawText(
            "Generado: ${displayDateFmt.format(Date())}   |   Registros: ${records.size}",
            margin,
            y,
            bodyPaint
        )
        y += 16f
        val violations = records.count { it.isViolation }
        val maxSpeed = records.maxOfOrNull { it.speedKmh } ?: 0f
        canvas.drawText(
            "Infracciones: $violations   |   Velocidad máx: ${String.format(Locale.US, "%.1f", maxSpeed)} km/h   |   Límite actual: ${config.speedLimitKmh.toInt()} km/h",
            margin,
            y,
            titlePaint
        )
        y += 16f
        canvas.drawText(
            "Escala calibrada: ${String.format(Locale.US, "%.5f", config.metersPerPixel)} m/px   |   Filtro NMS IoU: ${(config.nmsIouThreshold * 100).toInt()}%",
            margin,
            y,
            bodyPaint
        )
        y += 20f
        val divider = Paint().apply {
            color = Color.parseColor("#00E5FF")
            strokeWidth = 1.5f
        }
        canvas.drawLine(margin, y, pageWidth - margin, y, divider)
        return y + 16f
    }

    private fun decodeSampledBitmap(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            var inSampleSize = 1
            if (opts.outHeight > reqHeight || opts.outWidth > reqWidth) {
                val halfH = opts.outHeight / 2
                val halfW = opts.outWidth / 2
                while (halfH / inSampleSize >= reqHeight && halfW / inSampleSize >= reqWidth) {
                    inSampleSize *= 2
                }
            }
            BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }.let {
                BitmapFactory.decodeFile(path, it)
            }
        }.getOrNull()
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\n", " ").replace("\r", " ")
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    fun shareReportFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Reporte VeloRadar - ${file.name}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
