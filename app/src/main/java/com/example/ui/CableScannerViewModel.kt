package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppLanguage
import com.example.data.ScannerSettings
import com.example.data.SettingsRepository
import com.example.feedback.AlertFeedbackManager
import com.example.sensor.MagnetometerDataSource
import com.example.sensor.MagnetometerProcessor
import com.example.sensor.MagnetometerState
import com.example.sensor.MarkedCablePoint
import com.example.sensor.ScannerMode
import com.example.sensor.TraceFaultStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CableScannerUiState(
    val sensorState: MagnetometerState = MagnetometerState(),
    val selectedMode: ScannerMode = ScannerMode.RADAR,
    val markedPoints: List<MarkedCablePoint> = emptyList(),
    val traceFaultModeEnabled: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val showCalibrationSheet: Boolean = false
)

class CableScannerViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val dataSource = MagnetometerDataSource(application)
    private val processor = MagnetometerProcessor()
    private val feedbackManager = AlertFeedbackManager(application)

    val settings: StateFlow<ScannerSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScannerSettings()
    )

    private val _uiState = MutableStateFlow(
        CableScannerUiState(
            sensorState = MagnetometerState(isSensorAvailable = dataSource.isAvailable)
        )
    )
    val uiState: StateFlow<CableScannerUiState> = _uiState.asStateFlow()

    private var sensorCollectionJob: Job? = null
    private var markerCounter = 0
    private var previousTraceFaultStatus = TraceFaultStatus.NONE

    init {
        if (dataSource.isAvailable) {
            startScanning()
        }
    }

    fun startScanning() {
        if (!dataSource.isAvailable) return
        if (sensorCollectionJob?.isActive == true) return

        _uiState.update { it.copy(sensorState = it.sensorState.copy(isScanning = true)) }

        sensorCollectionJob = viewModelScope.launch {
            dataSource.observeReadings().collect { reading ->
                val currentSettings = settings.value
                val traceMode = _uiState.value.traceFaultModeEnabled
                val processed = processor.processReading(
                    bx = reading.x,
                    by = reading.y,
                    bz = reading.z,
                    timestampNs = reading.timestampNs,
                    thresholdMicroTesla = currentSettings.thresholdMicroTesla,
                    sensitivity = currentSettings.sensitivity,
                    targetAcHz = currentSettings.acFrequencyHz,
                    autoBaseline = currentSettings.autoBaseline,
                    accuracy = reading.accuracy,
                    noiseThresholdMicroTesla = currentSettings.noiseThresholdMicroTesla,
                    traceFaultModeEnabled = traceMode
                )
                _uiState.update { it.copy(sensorState = processed) }

                if (processed.traceFaultStatus == TraceFaultStatus.FAULT_DROP_DETECTED &&
                    previousTraceFaultStatus != TraceFaultStatus.FAULT_DROP_DETECTED
                ) {
                    feedbackManager.triggerFaultDropAlert(
                        soundEnabled = currentSettings.soundEnabled,
                        vibrationEnabled = currentSettings.vibrationEnabled
                    )
                } else if (processed.isThresholdExceeded) {
                    val normalized = (processed.effectiveSignal / (currentSettings.thresholdMicroTesla * 2.5f))
                        .coerceIn(0f, 1f)
                    feedbackManager.maybeTriggerFeedback(
                        level = processed.detectionLevel,
                        normalizedIntensity = normalized,
                        soundEnabled = currentSettings.soundEnabled,
                        vibrationEnabled = currentSettings.vibrationEnabled
                    )
                }
                previousTraceFaultStatus = processed.traceFaultStatus
            }
        }
    }

    fun pauseScanning() {
        sensorCollectionJob?.cancel()
        sensorCollectionJob = null
        _uiState.update { it.copy(sensorState = it.sensorState.copy(isScanning = false)) }
    }

    fun toggleScanning() {
        if (_uiState.value.sensorState.isScanning) {
            pauseScanning()
        } else {
            startScanning()
        }
    }

    fun zeroBaseline() {
        val current = _uiState.value.sensorState
        processor.startBaselineCalibration(current.rawX, current.rawY, current.rawZ)
        _uiState.update {
            it.copy(
                sensorState = it.sensorState.copy(
                    baseX = current.rawX,
                    baseY = current.rawY,
                    baseZ = current.rawZ,
                    dx = 0f,
                    dy = 0f,
                    dz = 0f,
                    deltaMagnitude = 0f,
                    effectiveSignal = 0f,
                    peakSignal = 0f,
                    signalConfidence = 0f,
                    isThresholdExceeded = false,
                    detectionLevel = com.example.sensor.DetectionLevel.IDLE,
                    isBaselineSet = true,
                    isCalibratingBaseline = true
                )
            )
        }
    }

    fun resetPeak() {
        processor.resetPeak()
        _uiState.update {
            it.copy(sensorState = it.sensorState.copy(peakSignal = 0f))
        }
    }

    fun clearHeatmapTrail() {
        processor.clearTrail()
        _uiState.update {
            it.copy(sensorState = it.sensorState.copy(heatmapTrail = emptyList()))
        }
    }

    fun markCurrentPoint() {
        val s = _uiState.value.sensorState
        markerCounter++
        val point = MarkedCablePoint(
            id = System.currentTimeMillis() + markerCounter,
            pointNumber = markerCounter,
            label = "#$markerCounter",
            deltaMicroTesla = s.effectiveSignal,
            acRippleMicroTesla = s.acRipple,
            orientationDeg = s.cableAngleDeg,
            isAcLive = s.isAcLive,
            timestampMs = System.currentTimeMillis()
        )
        _uiState.update { state ->
            state.copy(markedPoints = listOf(point) + state.markedPoints)
        }
    }

    fun deleteMarkedPoint(id: Long) {
        _uiState.update { state ->
            state.copy(markedPoints = state.markedPoints.filterNot { it.id == id })
        }
    }

    fun selectMode(mode: ScannerMode) {
        _uiState.update { it.copy(selectedMode = mode) }
    }

    fun toggleTraceFaultMode() {
        val next = !_uiState.value.traceFaultModeEnabled
        processor.resetTraceFault()
        previousTraceFaultStatus = TraceFaultStatus.NONE
        _uiState.update { state ->
            state.copy(
                traceFaultModeEnabled = next,
                sensorState = state.sensorState.copy(
                    traceFaultModeEnabled = next,
                    traceFaultStatus = if (next) TraceFaultStatus.SEEKING_LOCK else TraceFaultStatus.NONE,
                    traceReferenceSignal = 0f,
                    signalDropPercent = 0
                )
            )
        }
    }

    fun resetTraceFault() {
        processor.resetTraceFault()
        previousTraceFaultStatus = TraceFaultStatus.NONE
        _uiState.update { state ->
            state.copy(
                sensorState = state.sensorState.copy(
                    traceFaultStatus = if (state.traceFaultModeEnabled) {
                        TraceFaultStatus.SEEKING_LOCK
                    } else {
                        TraceFaultStatus.NONE
                    },
                    traceReferenceSignal = 0f,
                    signalDropPercent = 0
                )
            )
        }
    }

    fun setShowSettingsSheet(show: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = show) }
    }

    fun setShowCalibrationSheet(show: Boolean) {
        _uiState.update { it.copy(showCalibrationSheet = show) }
    }

    fun updateAcFrequency(hz: Int) {
        viewModelScope.launch { settingsRepository.setAcFrequency(hz) }
    }

    fun updateThreshold(threshold: Float) {
        viewModelScope.launch { settingsRepository.setThreshold(threshold) }
    }

    fun updateNoiseThreshold(noiseThreshold: Float) {
        viewModelScope.launch { settingsRepository.setNoiseThreshold(noiseThreshold) }
    }

    fun updateSensitivity(sensitivity: Float) {
        viewModelScope.launch { settingsRepository.setSensitivity(sensitivity) }
    }

    fun toggleDarkTheme(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDarkTheme(enabled) }
    }

    fun toggleSound(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSoundEnabled(enabled) }
    }

    fun toggleVibration(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setVibrationEnabled(enabled) }
    }

    fun toggleAutoBaseline(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoBaseline(enabled) }
    }

    fun updateAppLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepository.setAppLanguage(language) }
    }
}
