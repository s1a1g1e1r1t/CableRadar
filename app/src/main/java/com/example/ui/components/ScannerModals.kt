package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.data.ScannerSettings
import com.example.sensor.MagnetometerState
import com.example.sensor.SensorAccuracyLevel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    settings: ScannerSettings,
    onDismiss: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onAcFrequencyChange: (Int) -> Unit,
    onThresholdChange: (Float) -> Unit,
    onNoiseThresholdChange: (Float) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onVibrationChange: (Boolean) -> Unit,
    onAutoBaselineChange: (Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("settings_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Language selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_language),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = settings.appLanguage == AppLanguage.SYSTEM,
                        onClick = { onLanguageChange(AppLanguage.SYSTEM) },
                        label = { Text(stringResource(R.string.settings_lang_system)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lang_system_chip")
                    )
                    FilterChip(
                        selected = settings.appLanguage == AppLanguage.UKRAINIAN,
                        onClick = { onLanguageChange(AppLanguage.UKRAINIAN) },
                        label = { Text(stringResource(R.string.settings_lang_uk)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lang_uk_chip")
                    )
                    FilterChip(
                        selected = settings.appLanguage == AppLanguage.ENGLISH,
                        onClick = { onLanguageChange(AppLanguage.ENGLISH) },
                        label = { Text(stringResource(R.string.settings_lang_en)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lang_en_chip")
                    )
                }
            }

            // AC Frequency selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_ac_freq),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = settings.acFrequencyHz == 50,
                        onClick = { onAcFrequencyChange(50) },
                        label = { Text(stringResource(R.string.settings_ac_50hz)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("freq_50hz_chip")
                    )
                    FilterChip(
                        selected = settings.acFrequencyHz == 60,
                        onClick = { onAcFrequencyChange(60) },
                        label = { Text(stringResource(R.string.settings_ac_60hz)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("freq_60hz_chip")
                    )
                }
            }

            // Threshold slider
            val unitMicroTesla = stringResource(R.string.unit_microtesla)
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.settings_threshold),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "${settings.thresholdMicroTesla.toInt()} $unitMicroTesla",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.thresholdMicroTesla,
                    onValueChange = onThresholdChange,
                    valueRange = 5f..60f,
                    steps = 10,
                    modifier = Modifier.testTag("threshold_slider")
                )
            }

            // Noise threshold slider (filters adobe wall / mineral background noise)
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.settings_noise_threshold),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "${settings.noiseThresholdMicroTesla.toInt()} $unitMicroTesla",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.noiseThresholdMicroTesla,
                    onValueChange = onNoiseThresholdChange,
                    valueRange = 1f..15f,
                    steps = 13,
                    modifier = Modifier.testTag("noise_threshold_slider")
                )
            }

            // Sensitivity multiplier slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.settings_sensitivity),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", settings.sensitivity)}x",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.sensitivity,
                    onValueChange = onSensitivityChange,
                    valueRange = 0.5f..2.5f,
                    steps = 7,
                    modifier = Modifier.testTag("sensitivity_slider")
                )
            }

            HorizontalDivider()

            SettingsSwitchRow(
                title = stringResource(R.string.settings_sound),
                checked = settings.soundEnabled,
                onCheckedChange = onSoundChange,
                testTag = "switch_sound"
            )
            SettingsSwitchRow(
                title = stringResource(R.string.settings_vibration),
                checked = settings.vibrationEnabled,
                onCheckedChange = onVibrationChange,
                testTag = "switch_vibration"
            )
            SettingsSwitchRow(
                title = stringResource(R.string.settings_auto_baseline),
                checked = settings.autoBaseline,
                onCheckedChange = onAutoBaselineChange,
                testTag = "switch_auto_baseline"
            )
            SettingsSwitchRow(
                title = stringResource(R.string.settings_theme),
                checked = settings.darkTheme,
                onCheckedChange = onDarkThemeChange,
                testTag = "switch_dark_theme"
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationBottomSheet(
    sensorState: MagnetometerState,
    onZeroBaseline: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("calibration_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Explore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.calibration_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            // Live Raw Sensor Diagnostics
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = accuracyText(sensorState.accuracy),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(
                            R.string.diag_smoothed_axes,
                            sensorState.rawX,
                            sensorState.rawY,
                            sensorState.rawZ
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(
                            R.string.diag_baseline_axes,
                            sensorState.baseX,
                            sensorState.baseY,
                            sensorState.baseZ
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(
                            R.string.diag_delta_axes,
                            sensorState.dx,
                            sensorState.dy,
                            sensorState.dz
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = stringResource(R.string.calibration_step_1),
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = stringResource(R.string.calibration_step_2),
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = stringResource(R.string.calibration_step_3),
                style = MaterialTheme.typography.bodyLarge
            )

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = stringResource(R.string.calibration_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        onZeroBaseline()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("modal_zero_baseline_button")
                ) {
                    Text(text = stringResource(R.string.action_zero_baseline))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun accuracyText(level: SensorAccuracyLevel): String {
    return when (level) {
        SensorAccuracyLevel.HIGH -> stringResource(R.string.accuracy_high)
        SensorAccuracyLevel.MEDIUM -> stringResource(R.string.accuracy_medium)
        SensorAccuracyLevel.LOW -> stringResource(R.string.accuracy_low)
        SensorAccuracyLevel.UNRELIABLE -> stringResource(R.string.accuracy_unreliable)
    }
}

private fun formatFloat(v: Float): String = String.format(Locale.US, "%.1f", v)
