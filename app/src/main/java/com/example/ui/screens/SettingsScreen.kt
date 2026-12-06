package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.preferences.TargetFilter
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
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: RadarViewModel,
    contentPadding: PaddingValues
) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    var showClearConfirm by remember { mutableStateOf(false) }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Ajustes del Radar",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            Text(
                text = "Parámetros de límite, filtro NMS (IoU) y escala óptica",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            // Speed Limit Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = RadarSlate),
                border = BorderStroke(1.dp, RadarOutline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Límite de Velocidad",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${config.speedLimitKmh.toInt()} km/h",
                            style = MaterialTheme.typography.titleLarge,
                            color = TelemetryAmber
                        )
                    }
                    Slider(
                        value = config.speedLimitKmh,
                        onValueChange = { viewModel.setSpeedLimit((it / 5f).roundToInt() * 5f) },
                        valueRange = 10f..140f,
                        modifier = Modifier.testTag("speed_limit_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = TelemetryAmber,
                            activeTrackColor = TelemetryAmber
                        )
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(20f, 30f, 40f, 50f, 60f, 80f, 100f).forEach { preset ->
                            FilterChip(
                                selected = config.speedLimitKmh.toInt() == preset.toInt(),
                                onClick = { viewModel.setSpeedLimit(preset) },
                                label = { Text("${preset.toInt()} km/h") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TelemetryAmber.copy(alpha = 0.22f),
                                    selectedLabelColor = TelemetryAmber,
                                    containerColor = RadarSurfaceHigh,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }
                }
            }

            // Calibration Status Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = RadarSlate),
                border = BorderStroke(1.dp, RadarOutline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Calibración Métrica (m/px)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Image(
                        painter = painterResource(id = R.drawable.img_calibration_guide),
                        contentDescription = "Guía visual de calibración de dos puntos",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (config.isCalibrated) {
                            String.format(
                                Locale.US,
                                "Calibrado: %.5f m/px (%.1f m / %.0f px)",
                                config.metersPerPixel,
                                config.calibrationRealMeters,
                                config.calibrationPixelDist
                            )
                        } else {
                            String.format(
                                Locale.US,
                                "Escala predeterminada: %.5f m/px. Usa el botón 'Calibrar' en la vista Radar para fijar 2 puntos reales.",
                                config.metersPerPixel
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (config.isCalibrated) TelemetryEmerald else TextSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { viewModel.resetCalibration() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("reset_calibration_button")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text("Restablecer Escala Predeterminada")
                    }
                }
            }

            // Detection & NMS Tuning Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = RadarSlate),
                border = BorderStroke(1.dp, RadarOutline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Motor de Detección y Filtro NMS",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Target Filter
                    Text(
                        text = "Clases a rastrear",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TargetFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = config.targetFilter == filter,
                                onClick = { viewModel.setTargetFilter(filter) },
                                label = { Text(filter.labelEs) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TelemetryCyan.copy(alpha = 0.22f),
                                    selectedLabelColor = TelemetryCyan,
                                    containerColor = RadarSurfaceHigh,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // NMS IoU Threshold
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Umbral NMS (IoU máx.)", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text(
                            "${(config.nmsIouThreshold * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = TelemetryCyan
                        )
                    }
                    Slider(
                        value = config.nmsIouThreshold,
                        onValueChange = { viewModel.setNmsIouThreshold(it) },
                        valueRange = 0.25f..0.75f,
                        colors = SliderDefaults.colors(
                            thumbColor = TelemetryCyan,
                            activeTrackColor = TelemetryCyan
                        )
                    )

                    // Confidence Threshold
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Confianza mínima IA", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text(
                            "${(config.minConfidence * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = TelemetryCyan
                        )
                    }
                    Slider(
                        value = config.minConfidence,
                        onValueChange = { viewModel.setMinConfidence(it) },
                        valueRange = 0.25f..0.85f,
                        colors = SliderDefaults.colors(
                            thumbColor = TelemetryCyan,
                            activeTrackColor = TelemetryCyan
                        )
                    )

                    // Auto-capture cooldown
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Enfriamiento Auto-Foto", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text(
                            "${config.captureCooldownSec} seg",
                            style = MaterialTheme.typography.labelMedium,
                            color = TelemetryEmerald
                        )
                    }
                    Slider(
                        value = config.captureCooldownSec.toFloat(),
                        onValueChange = { viewModel.setCaptureCooldownSec(it.roundToInt()) },
                        valueRange = 1f..15f,
                        colors = SliderDefaults.colors(
                            thumbColor = TelemetryEmerald,
                            activeTrackColor = TelemetryEmerald
                        )
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Fotodetección Automática",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                            Text(
                                "Capturar foto al superar el límite",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = config.autoCaptureEnabled,
                            onCheckedChange = { viewModel.setAutoCapture(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = RadarObsidian,
                                checkedTrackColor = TelemetryEmerald
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Marca de Agua en Fotos",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                            Text(
                                "Imprimir velocidad, fecha, GPS y placa",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = config.watermarkEnabled,
                            onCheckedChange = { viewModel.setWatermarkEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = RadarObsidian,
                                checkedTrackColor = TelemetryCyan
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Reconocimiento de Placas (OCR)",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                            Text(
                                "Detectar matrícula automáticamente al capturar",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = config.plateOcrEnabled,
                            onCheckedChange = { viewModel.setPlateOcrEnabled(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = RadarObsidian,
                                checkedTrackColor = TelemetryCyan
                            )
                        )
                    }
                }
            }

            // Clear Evidence History
            OutlinedButton(
                onClick = { showClearConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("clear_all_evidence_button"),
                border = BorderStroke(1.dp, TelemetryCrimson.copy(alpha = 0.6f))
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteForever,
                    contentDescription = null,
                    tint = TelemetryCrimson
                )
                Spacer(modifier = Modifier.padding(4.dp))
                Text("Vaciar Historial Local", color = TelemetryCrimson)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = RadarSlate,
            title = { Text("¿Eliminar todas las evidencias?", color = TextPrimary) },
            text = {
                Text(
                    "Se borrarán todos los registros locales y las fotografías guardadas en el dispositivo.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllEvidence()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TelemetryCrimson)
                ) {
                    Text("Eliminar Todo", color = TextPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }
}
