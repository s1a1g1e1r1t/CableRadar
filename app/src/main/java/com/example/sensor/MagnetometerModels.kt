package com.example.sensor

enum class DetectionLevel {
    IDLE,
    WEAK,
    MEDIUM,
    STRONG
}

enum class SensorAccuracyLevel {
    HIGH,
    MEDIUM,
    LOW,
    UNRELIABLE
}

enum class ScannerMode {
    RADAR,
    HEATMAP,
    OSCILLOSCOPE
}

enum class TraceFaultStatus {
    NONE,
    SEEKING_LOCK,
    TRACING_CABLE,
    FAULT_DROP_DETECTED
}

data class MagneticSample(
    val dx: Float,
    val dy: Float,
    val dz: Float,
    val deltaMagnitude: Float,
    val acRipple: Float
)

data class HeatmapSlice(
    val intensity: Float,
    val acComponent: Float,
    val lateralBias: Float,
    val timestampMs: Long,
    val isFaultTransition: Boolean = false
)

data class MarkedCablePoint(
    val id: Long,
    val pointNumber: Int,
    val label: String,
    val deltaMicroTesla: Float,
    val acRippleMicroTesla: Float,
    val orientationDeg: Float,
    val isAcLive: Boolean,
    val timestampMs: Long
)

data class MagnetometerState(
    val isSensorAvailable: Boolean = true,
    val isScanning: Boolean = true,
    val accuracy: SensorAccuracyLevel = SensorAccuracyLevel.MEDIUM,
    val rawX: Float = 0f,
    val rawY: Float = 0f,
    val rawZ: Float = 0f,
    val rawTotal: Float = 0f,
    val baseX: Float = 0f,
    val baseY: Float = 0f,
    val baseZ: Float = 0f,
    val dx: Float = 0f,
    val dy: Float = 0f,
    val dz: Float = 0f,
    val deltaMagnitude: Float = 0f,
    val effectiveSignal: Float = 0f,
    val acRipple: Float = 0f,
    val isAcLive: Boolean = false,
    val isThresholdExceeded: Boolean = false,
    val cableAngleDeg: Float = 0f,
    val cableScreenAngleRad: Float = 0f,
    val lateralOffsetNormalized: Float = 0f,
    val signalConfidence: Float = 0f,
    val peakSignal: Float = 0f,
    val detectionLevel: DetectionLevel = DetectionLevel.IDLE,
    val isBaselineSet: Boolean = false,
    val isCalibratingBaseline: Boolean = false,
    val sampleRateHz: Float = 0f,
    val traceFaultModeEnabled: Boolean = false,
    val traceFaultStatus: TraceFaultStatus = TraceFaultStatus.NONE,
    val traceReferenceSignal: Float = 0f,
    val signalDropPercent: Int = 0,
    val waveformHistory: List<MagneticSample> = emptyList(),
    val heatmapTrail: List<HeatmapSlice> = emptyList()
)
