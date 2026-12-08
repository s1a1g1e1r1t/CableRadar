package com.example

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppLanguage
import com.example.ui.CableScannerScreen
import com.example.ui.CableScannerViewModel
import com.example.ui.theme.CableRadarTheme
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: CableScannerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            val baseContext = LocalContext.current
            val baseConfig = LocalConfiguration.current
            val localizedContext = remember(baseContext, settings.appLanguage) {
                when (settings.appLanguage) {
                    AppLanguage.SYSTEM -> baseContext
                    AppLanguage.UKRAINIAN -> baseContext.withAppLocale(Locale.forLanguageTag("uk"))
                    AppLanguage.ENGLISH -> baseContext.withAppLocale(Locale.ENGLISH)
                }
            }
            val localizedConfig = remember(localizedContext, baseConfig) {
                Configuration(localizedContext.resources.configuration)
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig
            ) {
                CableRadarTheme(darkTheme = settings.darkTheme) {
                    CableScannerScreen(
                        uiState = uiState,
                        settings = settings,
                        onSelectMode = viewModel::selectMode,
                        onZeroBaseline = viewModel::zeroBaseline,
                        onResetPeak = viewModel::resetPeak,
                        onToggleScanning = viewModel::toggleScanning,
                        onMarkPoint = viewModel::markCurrentPoint,
                        onDeletePoint = viewModel::deleteMarkedPoint,
                        onClearTrail = viewModel::clearHeatmapTrail,
                        onToggleSound = viewModel::toggleSound,
                        onToggleVibration = viewModel::toggleVibration,
                        onOpenSettings = { viewModel.setShowSettingsSheet(true) },
                        onDismissSettings = { viewModel.setShowSettingsSheet(false) },
                        onOpenCalibration = { viewModel.setShowCalibrationSheet(true) },
                        onDismissCalibration = { viewModel.setShowCalibrationSheet(false) },
                        onUpdateAppLanguage = viewModel::updateAppLanguage,
                        onUpdateAcFrequency = viewModel::updateAcFrequency,
                        onUpdateThreshold = viewModel::updateThreshold,
                        onUpdateNoiseThreshold = viewModel::updateNoiseThreshold,
                        onUpdateSensitivity = viewModel::updateSensitivity,
                        onToggleDarkTheme = viewModel::toggleDarkTheme,
                        onToggleAutoBaseline = viewModel::toggleAutoBaseline,
                        onToggleTraceFaultMode = viewModel::toggleTraceFaultMode,
                        onResetTraceFault = viewModel::resetTraceFault
                    )
                }
            }
        }
    }
}

private fun Context.withAppLocale(locale: Locale): Context {
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    return createConfigurationContext(config)
}
