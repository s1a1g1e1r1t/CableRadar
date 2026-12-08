package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.SensorsOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.data.ScannerSettings
import com.example.sensor.DetectionLevel
import com.example.sensor.MagnetometerState
import com.example.sensor.ScannerMode
import com.example.sensor.SensorAccuracyLevel
import com.example.sensor.TraceFaultStatus
import com.example.ui.components.CableRadarCanvas
import com.example.ui.components.CalibrationBottomSheet
import com.example.ui.components.OscilloscopePanel
import com.example.ui.components.SettingsBottomSheet
import com.example.ui.components.WallHeatmapPanel
import com.example.ui.components.accuracyText
import com.example.ui.theme.LocalCableRadarColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CableScannerScreen(
    uiState: CableScannerUiState,
    settings: ScannerSettings,
    onSelectMode: (ScannerMode) -> Unit,
    onZeroBaseline: () -> Unit,
    onResetPeak: () -> Unit,
    onToggleScanning: () -> Unit,
    onMarkPoint: () -> Unit,
    onDeletePoint: (Long) -> Unit,
    onClearTrail: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissSettings: () -> Unit,
    onOpenCalibration: () -> Unit,
    onDismissCalibration: () -> Unit,
    onUpdateAppLanguage: (AppLanguage) -> Unit,
    onUpdateAcFrequency: (Int) -> Unit,
    onUpdateThreshold: (Float) -> Unit,
    onUpdateNoiseThreshold: (Float) -> Unit,
    onUpdateSensitivity: (Float) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleAutoBaseline: (Boolean) -> Unit,
    onToggleTraceFaultMode: () -> Unit,
    onResetTraceFault: () -> Unit
) {
    val sensorState = uiState.sensorState

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Radar,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = accuracyText(sensorState.accuracy),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sensorState.accuracy == SensorAccuracyLevel.LOW ||
                                    sensorState.accuracy == SensorAccuracyLevel.UNRELIABLE
                                ) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onToggleSound(!settings.soundEnabled) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("top_sound_button")
                    ) {
                        Icon(
                            imageVector = if (settings.soundEnabled) {
                                Icons.AutoMirrored.Outlined.VolumeUp
                            } else {
                                Icons.AutoMirrored.Outlined.VolumeOff
                            },
                            contentDescription = stringResource(R.string.action_sound_toggle),
                            tint = if (settings.soundEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(
                        onClick = { onToggleVibration(!settings.vibrationEnabled) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("top_vibration_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Vibration,
                            contentDescription = stringResource(R.string.action_vibration_toggle),
                            tint = if (settings.vibrationEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(
                        onClick = onOpenCalibration,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("top_calibration_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Explore,
                            contentDescription = stringResource(R.string.action_calibrate)
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("top_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.action_settings)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!sensorState.isSensorAvailable) {
            SensorMissingState(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp)
            )
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val isWide = maxWidth >= 700.dp
                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1.15f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ModeSelectorBar(
                                selectedMode = uiState.selectedMode,
                                onSelectMode = onSelectMode
                            )
                            TraceFaultBar(
                                state = sensorState,
                                enabled = uiState.traceFaultModeEnabled,
                                onToggle = onToggleTraceFaultMode,
                                onReset = onResetTraceFault
                            )
                            VisualizerStage(
                                uiState = uiState,
                                settings = settings,
                                onClearTrail = onClearTrail,
                                onDeletePoint = onDeletePoint
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(0.85f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TelemetryHeaderCard(
                                state = sensorState,
                                settings = settings,
                                onResetPeak = onResetPeak
                            )
                            BottomActionDock(
                                isScanning = sensorState.isScanning,
                                onZeroBaseline = onZeroBaseline,
                                onMarkPoint = onMarkPoint,
                                onToggleScanning = onToggleScanning
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .widthIn(max = 600.dp)
                            .align(Alignment.TopCenter),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TelemetryHeaderCard(
                            state = sensorState,
                            settings = settings,
                            onResetPeak = onResetPeak
                        )

                        ModeSelectorBar(
                            selectedMode = uiState.selectedMode,
                            onSelectMode = onSelectMode
                        )

                        TraceFaultBar(
                            state = sensorState,
                            enabled = uiState.traceFaultModeEnabled,
                            onToggle = onToggleTraceFaultMode,
                            onReset = onResetTraceFault
                        )

                        VisualizerStage(
                            uiState = uiState,
                            settings = settings,
                            onClearTrail = onClearTrail,
                            onDeletePoint = onDeletePoint
                        )

                        BottomActionDock(
                            isScanning = sensorState.isScanning,
                            onZeroBaseline = onZeroBaseline,
                            onMarkPoint = onMarkPoint,
                            onToggleScanning = onToggleScanning
                        )
                    }
                }
            }
        }
    }

    if (uiState.showSettingsSheet) {
        SettingsBottomSheet(
            settings = settings,
            onDismiss = onDismissSettings,
            onLanguageChange = onUpdateAppLanguage,
            onAcFrequencyChange = onUpdateAcFrequency,
            onThresholdChange = onUpdateThreshold,
            onNoiseThresholdChange = onUpdateNoiseThreshold,
            onSensitivityChange = onUpdateSensitivity,
            onDarkThemeChange = onToggleDarkTheme,
            onSoundChange = onToggleSound,
            onVibrationChange = onToggleVibration,
            onAutoBaselineChange = onToggleAutoBaseline
        )
    }

    if (uiState.showCalibrationSheet) {
        CalibrationBottomSheet(
            sensorState = sensorState,
            onZeroBaseline = onZeroBaseline,
            onDismiss = onDismissCalibration
        )
    }
}

@Composable
private fun TelemetryHeaderCard(
    state: MagnetometerState,
    settings: ScannerSettings,
    onResetPeak: () -> Unit
) {
    val radarColors = LocalCableRadarColors.current
    val levelColor by animateColorAsState(
        targetValue = when (state.detectionLevel) {
            DetectionLevel.IDLE -> radarColors.signalSafe
            DetectionLevel.WEAK -> radarColors.signalWeak
            DetectionLevel.MEDIUM -> radarColors.signalMedium
            DetectionLevel.STRONG -> radarColors.signalDanger
        },
        animationSpec = tween(220),
        label = "level_color"
    )

    val statusText = when (state.detectionLevel) {
        DetectionLevel.IDLE -> stringResource(R.string.status_idle)
        DetectionLevel.WEAK -> stringResource(R.string.status_weak)
        DetectionLevel.MEDIUM -> stringResource(R.string.status_medium)
        DetectionLevel.STRONG -> stringResource(R.string.status_strong)
    }

    val progress = (state.effectiveSignal / (settings.thresholdMicroTesla * 2.5f)).coerceIn(0f, 1f)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("telemetry_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(levelColor)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = levelColor
                    )
                }

                // Live AC vs Static badge
                Surface(
                    color = if (state.isAcLive) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (state.isAcLive) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = if (state.isAcLive) {
                                "${stringResource(R.string.status_ac_detected)} ${settings.acFrequencyHz} ${stringResource(R.string.unit_hertz)}"
                            } else {
                                stringResource(R.string.status_static_field)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.isAcLive) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            // Baseline calibration & threshold indicator row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (state.isBaselineSet && !state.isCalibratingBaseline) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier.testTag("baseline_status_chip")
                ) {
                    Text(
                        text = when {
                            state.isCalibratingBaseline -> stringResource(R.string.label_baseline_calibrating)
                            state.isBaselineSet -> stringResource(R.string.label_baseline_ready)
                            else -> stringResource(R.string.label_baseline_pending)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isBaselineSet && !state.isCalibratingBaseline) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.label_threshold_value, settings.thresholdMicroTesla.toInt()),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.isThresholdExceeded) {
                        levelColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            // Big digital readout (delta from baseline) + peak hold
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f", state.deltaMagnitude),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("delta_readout_text")
                    )
                    Column(modifier = Modifier.padding(bottom = 4.dp)) {
                        Text(
                            text = stringResource(R.string.unit_microtesla),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.label_delta_b),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onResetPeak)
                        .testTag("peak_reset_chip")
                ) {
                    Text(
                        text = stringResource(R.string.label_peak_hold, state.peakSignal),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = levelColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )

            // 3 compact telemetry metrics
            val unitMicroTesla = stringResource(R.string.unit_microtesla)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricMiniPill(
                    label = stringResource(R.string.label_signal),
                    value = "${String.format(Locale.US, "%.1f", state.effectiveSignal)} $unitMicroTesla",
                    accentColor = if (state.isThresholdExceeded) levelColor else null,
                    modifier = Modifier.weight(1f)
                )
                MetricMiniPill(
                    label = stringResource(R.string.label_ac_ripple),
                    value = "${String.format(Locale.US, "%.2f", state.acRipple)} $unitMicroTesla",
                    accentColor = if (state.isAcLive) radarColors.signalMedium else null,
                    modifier = Modifier.weight(1f)
                )
                MetricMiniPill(
                    label = stringResource(R.string.label_angle),
                    value = if (state.signalConfidence > 0.15f) "${state.cableAngleDeg.toInt()}°" else "—",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MetricMiniPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accentColor: Color? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accentColor ?: MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeSelectorBar(
    selectedMode: ScannerMode,
    onSelectMode: (ScannerMode) -> Unit
) {
    val options = listOf(
        ScannerMode.RADAR to stringResource(R.string.mode_radar),
        ScannerMode.HEATMAP to stringResource(R.string.mode_heatmap),
        ScannerMode.OSCILLOSCOPE to stringResource(R.string.mode_oscilloscope)
    )

    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mode_selector")
    ) {
        options.forEachIndexed { index, (mode, title) ->
            SegmentedButton(
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                onClick = { onSelectMode(mode) },
                selected = selectedMode == mode,
                modifier = Modifier.testTag("mode_tab_${mode.name.lowercase()}")
            ) {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TraceFaultBar(
    state: MagnetometerState,
    enabled: Boolean,
    onToggle: () -> Unit,
    onReset: () -> Unit
) {
    val radarColors = LocalCableRadarColors.current
    val isFault = enabled && state.traceFaultStatus == TraceFaultStatus.FAULT_DROP_DETECTED
    val isLocked = enabled && state.traceFaultStatus == TraceFaultStatus.TRACING_CABLE

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = enabled,
                onClick = onToggle,
                leadingIcon = {
                    Icon(
                        imageVector = if (isFault) Icons.Filled.WarningAmber else Icons.Outlined.Timeline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                label = { Text(text = stringResource(R.string.trace_mode_toggle)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = if (isFault) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    selectedLabelColor = if (isFault) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                ),
                modifier = Modifier.testTag("trace_fault_toggle_chip")
            )

            if (isFault) {
                TextButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("trace_fault_reset_button")
                ) {
                    Text(text = stringResource(R.string.trace_fault_reset))
                }
            }
        }

        if (enabled) {
            val containerColor = when (state.traceFaultStatus) {
                TraceFaultStatus.FAULT_DROP_DETECTED -> MaterialTheme.colorScheme.errorContainer
                TraceFaultStatus.TRACING_CABLE -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            }
            val contentColor = when (state.traceFaultStatus) {
                TraceFaultStatus.FAULT_DROP_DETECTED -> MaterialTheme.colorScheme.onErrorContainer
                TraceFaultStatus.TRACING_CABLE -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val statusMessage = when (state.traceFaultStatus) {
                TraceFaultStatus.FAULT_DROP_DETECTED ->
                    stringResource(R.string.trace_status_fault_drop, state.signalDropPercent)
                TraceFaultStatus.TRACING_CABLE ->
                    stringResource(R.string.trace_status_locked, state.traceReferenceSignal)
                else -> stringResource(R.string.trace_status_seeking)
            }

            Surface(
                color = containerColor,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trace_fault_status_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isFault -> Icons.Filled.WarningAmber
                            isLocked -> Icons.Filled.Bolt
                            else -> Icons.Outlined.Timeline
                        },
                        contentDescription = null,
                        tint = if (isFault) radarColors.signalDanger else contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isFault || isLocked) FontWeight.SemiBold else FontWeight.Normal,
                        color = contentColor
                    )
                }
            }
        }
    }
}

@Composable
private fun VisualizerStage(
    uiState: CableScannerUiState,
    settings: ScannerSettings,
    onClearTrail: () -> Unit,
    onDeletePoint: (Long) -> Unit
) {
    when (uiState.selectedMode) {
        ScannerMode.RADAR -> CableRadarCanvas(
            state = uiState.sensorState,
            thresholdMicroTesla = settings.thresholdMicroTesla
        )

        ScannerMode.HEATMAP -> WallHeatmapPanel(
            state = uiState.sensorState,
            markedPoints = uiState.markedPoints,
            onClearTrail = onClearTrail,
            onDeletePoint = onDeletePoint
        )

        ScannerMode.OSCILLOSCOPE -> OscilloscopePanel(
            state = uiState.sensorState,
            thresholdMicroTesla = settings.thresholdMicroTesla
        )
    }
}

@Composable
private fun BottomActionDock(
    isScanning: Boolean,
    onZeroBaseline: () -> Unit,
    onMarkPoint: () -> Unit,
    onToggleScanning: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onZeroBaseline,
            modifier = Modifier
                .weight(1.3f)
                .height(52.dp)
                .testTag("zero_baseline_button"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Icon(
                imageVector = Icons.Outlined.CenterFocusStrong,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.action_zero_baseline),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        FilledTonalButton(
            onClick = onMarkPoint,
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .testTag("mark_point_button"),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.PushPin,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = stringResource(R.string.action_mark_point),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        FilledTonalIconButton(
            onClick = onToggleScanning,
            modifier = Modifier
                .size(52.dp)
                .testTag("toggle_scan_button")
        ) {
            Icon(
                imageVector = if (isScanning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isScanning) {
                    stringResource(R.string.action_pause)
                } else {
                    stringResource(R.string.action_resume)
                }
            )
        }
    }
}

@Composable
private fun SensorMissingState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.testTag("sensor_missing_state"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = CircleShape,
            modifier = Modifier.size(80.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.SensorsOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.status_sensor_missing),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.status_sensor_missing_desc),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
