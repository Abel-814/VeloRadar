package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.EvidenceRecordEntity
import com.example.ui.RadarViewModel
import com.example.ui.theme.RadarObsidian
import com.example.ui.theme.RadarOutline
import com.example.ui.theme.RadarSlate
import com.example.ui.theme.RadarSurfaceHigh
import com.example.ui.theme.TelemetryAmber
import com.example.ui.theme.TelemetryCrimson
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TelemetryEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class EvidenceFilter(val label: String) {
    ALL("Todas"),
    VIOLATIONS("Excesos"),
    MANUAL("Manuales")
}

@Composable
fun EvidenceScreen(
    viewModel: RadarViewModel,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val allEvidence by viewModel.evidenceList.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()

    var selectedFilter by remember { mutableStateOf(EvidenceFilter.ALL) }
    var selectedRecord by remember { mutableStateOf<EvidenceRecordEntity?>(null) }

    val filteredRecords = remember(allEvidence, selectedFilter) {
        when (selectedFilter) {
            EvidenceFilter.ALL -> allEvidence
            EvidenceFilter.VIOLATIONS -> allEvidence.filter { it.isViolation }
            EvidenceFilter.MANUAL -> allEvidence.filter { it.isManualCapture }
        }
    }

    val violationsCount = remember(allEvidence) { allEvidence.count { it.isViolation } }
    val maxSpeed = remember(allEvidence) { allEvidence.maxOfOrNull { it.speedKmh } ?: 0f }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RadarObsidian)
            .padding(bottom = contentPadding.calculateBottomPadding()),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Historial de Evidencias",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Text(
                text = "Almacenamiento local y reportes compartibles",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))

            // KPI Summary Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = RadarSlate),
                border = BorderStroke(1.dp, RadarOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    KpiStat("Capturas", "${allEvidence.size}", TelemetryCyan)
                    KpiStat("Infracciones", "$violationsCount", TelemetryCrimson)
                    KpiStat(
                        "Vel. Máx",
                        String.format(Locale.US, "%.1f km/h", maxSpeed),
                        TelemetryAmber
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Export CSV & PDF Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.exportCsvAndShare(context, filteredRecords) },
                    enabled = !isExporting && filteredRecords.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_csv_button"),
                    border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.TableChart,
                        contentDescription = null,
                        tint = TelemetryCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.export_csv), color = TextPrimary)
                }

                Button(
                    onClick = { viewModel.exportPdfAndShare(context, filteredRecords) },
                    enabled = !isExporting && filteredRecords.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_pdf_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = TelemetryCyan)
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = RadarObsidian
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = null,
                            tint = RadarObsidian,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.export_pdf), color = RadarObsidian)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filter Chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EvidenceFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TelemetryCyan.copy(alpha = 0.2f),
                            selectedLabelColor = TelemetryCyan,
                            containerColor = RadarSurfaceHigh,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filteredRecords.isEmpty()) {
                EmptyEvidenceState(modifier = Modifier.weight(1f))
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(filteredRecords, key = { it.id }) { record ->
                        EvidenceRecordCard(
                            record = record,
                            onClick = { selectedRecord = record },
                            onDelete = { viewModel.deleteEvidence(record) }
                        )
                    }
                }
            }
        }
    }

    selectedRecord?.let { record ->
        EvidenceDetailDialog(
            record = record,
            onDismiss = { selectedRecord = null },
            onSavePlateAndNotes = { newPlate, newNotes ->
                viewModel.updateEvidencePlateAndNotes(record.id, newPlate, newNotes)
                selectedRecord = record.copy(
                    detectedPlate = newPlate.uppercase().trim(),
                    notes = newNotes
                )
            },
            onSharePdf = {
                viewModel.exportPdfAndShare(context, listOf(record))
            }
        )
    }
}

@Composable
private fun KpiStat(label: String, value: String, accent: androidx.compose.ui.graphics.Color) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = accent
        )
    }
}

@Composable
private fun EvidenceRecordCard(
    record: EvidenceRecordEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val dateStr = remember(record.timestampMs) {
        SimpleDateFormat("dd MMM HH:mm:ss", Locale.getDefault()).format(Date(record.timestampMs))
    }
    val statusColor = if (record.isViolation) TelemetryCrimson else TelemetryEmerald
    val excess = (record.speedKmh - record.speedLimitKmh).coerceAtLeast(0f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("evidence_card_${record.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = RadarSlate),
        border = BorderStroke(
            1.dp,
            if (record.isViolation) TelemetryCrimson.copy(alpha = 0.45f) else RadarOutline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = File(record.photoPath),
                contentDescription = "Fotografía de evidencia",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(78.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(RadarSurfaceHigh)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = String.format(Locale.US, "%.1f km/h", record.speedKmh),
                        style = MaterialTheme.typography.titleMedium,
                        color = statusColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = statusColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (record.isViolation) {
                                "+${String.format(Locale.US, "%.1f", excess)} km/h"
                            } else {
                                "EN RANGO"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${record.objectLabel} • Límite ${record.speedLimitKmh.toInt()} km/h",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (record.detectedPlate.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = TelemetryCyan.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = record.detectedPlate,
                                style = MaterialTheme.typography.labelSmall,
                                color = TelemetryCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                val gpsShort = if (record.latitude != null && record.longitude != null) {
                    String.format(Locale.US, " • %.4f, %.4f", record.latitude, record.longitude)
                } else {
                    ""
                }
                Text(
                    text = "$dateStr • ${if (record.isManualCapture) "Manual" else "Auto-Radar"}$gpsShort",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("delete_evidence_${record.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Eliminar evidencia",
                    tint = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun EmptyEvidenceState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_evidence),
            contentDescription = "Sin evidencias capturadas",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 300.dp)
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(18.dp))
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.empty_evidence_title),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.empty_evidence_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun EvidenceDetailDialog(
    record: EvidenceRecordEntity,
    onDismiss: () -> Unit,
    onSavePlateAndNotes: (String, String) -> Unit,
    onSharePdf: () -> Unit
) {
    val context = LocalContext.current
    var plateText by remember(record.id) { mutableStateOf(record.detectedPlate) }
    var notesText by remember(record.id) { mutableStateOf(record.notes) }
    val dateFormatted = remember(record.timestampMs) {
        SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()).format(Date(record.timestampMs))
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = RadarSlate),
            border = BorderStroke(1.dp, RadarOutline),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                AsyncImage(
                    model = File(record.photoPath),
                    contentDescription = "Evidencia ampliada",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(RadarObsidian)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = null,
                            tint = if (record.isViolation) TelemetryCrimson else TelemetryCyan
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = String.format(Locale.US, "%.1f km/h", record.speedKmh),
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (record.isViolation) TelemetryCrimson else TelemetryCyan
                        )
                    }
                    Text(
                        text = "#${record.id}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                val gpsLine = if (record.latitude != null && record.longitude != null) {
                    String.format(
                        Locale.US,
                        "GPS: %.6f, %.6f (±%.0fm)",
                        record.latitude,
                        record.longitude,
                        record.gpsAccuracyMeters ?: 0f
                    )
                } else {
                    "GPS: Sin coordenadas"
                }
                Text(
                    text = "Fecha: $dateFormatted\nObjeto: ${record.objectLabel} (Track #${record.trackingId})\nLímite configurado: ${record.speedLimitKmh.toInt()} km/h\nEscala calibrada: ${String.format(Locale.US, "%.5f", record.metersPerPixel)} m/px\n$gpsLine",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                if (record.latitude != null && record.longitude != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            val uri = Uri.parse(
                                String.format(
                                    Locale.US,
                                    "geo:%f,%f?q=%f,%f(VeloRadar)",
                                    record.latitude,
                                    record.longitude,
                                    record.latitude,
                                    record.longitude
                                )
                            )
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            }
                        },
                        modifier = Modifier.height(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = TelemetryEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Abrir ubicación en mapa", style = MaterialTheme.typography.labelLarge)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = plateText,
                    onValueChange = { plateText = it.uppercase() },
                    label = { Text("Matrícula / Placa (OCR)") },
                    leadingIcon = { Icon(Icons.Filled.ConfirmationNumber, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Notas / Observaciones") },
                    leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSharePdf,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF")
                    }
                    Button(
                        onClick = { onSavePlateAndNotes(plateText, notesText) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TelemetryCyan)
                    ) {
                        Text("Guardar", color = RadarObsidian)
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Cerrar", color = TextSecondary)
                }
            }
        }
    }
}
