package com.example.sensor

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real-time 3-axis magnetic signal processor for cable localization.
 *
 * Anti-false-positive pipeline:
 * 1. Multi-sample baseline calibration captures (baseX, baseY, baseZ) and subtracts it from
 *    low-pass + moving-average smoothed readings to reject static mineral/adobe wall fields.
 * 2. Noise threshold deadband suppresses micro-jitter below the noise floor.
 * 3. Spectral Goertzel + consistent AC variance isolates true 50/60 Hz AC current from hand bumps.
 * 4. Strict threshold gating with hysteresis prevents alarm/sound/vibration/highlight on noise.
 */
class MagnetometerProcessor {

    private var baseX = 0f
    private var baseY = 0f
    private var baseZ = 0f
    private var baselineInitialized = false
    private var isCalibrating = true
    private var initSampleCount = 0
    private var initSumX = 0f
    private var initSumY = 0f
    private var initSumZ = 0f

    // Two-stage low-pass + moving-average smoothing state for DC/anomaly vector
    private var lpfInitialized = false
    private var emaX = 0f
    private var emaY = 0f
    private var emaZ = 0f
    private val maWindowSize = 5
    private val maX = ArrayDeque<Float>(maWindowSize)
    private val maY = ArrayDeque<Float>(maWindowSize)
    private val maZ = ArrayDeque<Float>(maWindowSize)

    private var smoothedAngleRad = 0f
    private var smoothedLateralOffset = 0f
    private var smoothedConfidence = 0f
    private var smoothedAcRipple = 0f
    private var peakSignal = 0f
    private var thresholdGateActive = false

    private var lastTimestampNs = 0L
    private var estimatedSampleRateHz = 50f

    // Trace fault (break / short-circuit drop) state
    private var traceLockCount = 0
    private var traceRefSignal = 0f
    private var faultAlertRemainingSamples = 0
    private var lastDropPercent = 0
    private var pendingHeatmapFaultMark = false

    private val acWindowSize = 32
    private val historyX = ArrayDeque<Float>(acWindowSize)
    private val historyY = ArrayDeque<Float>(acWindowSize)
    private val historyZ = ArrayDeque<Float>(acWindowSize)
    private val waveformBuffer = ArrayDeque<MagneticSample>(WAVEFORM_CAPACITY)
    private val heatmapBuffer = ArrayDeque<HeatmapSlice>(HEATMAP_CAPACITY)

    private var lastHeatmapPushMs = 0L

    /**
     * Immediately sets the baseline vector from the provided coordinates (or current smoothed vector).
     * Useful for deterministic calibration and unit tests.
     */
    fun zeroBaseline(currentX: Float, currentY: Float, currentZ: Float) {
        baseX = currentX
        baseY = currentY
        baseZ = currentZ
        emaX = currentX
        emaY = currentY
        emaZ = currentZ
        lpfInitialized = true
        maX.clear()
        maY.clear()
        maZ.clear()
        maX.addLast(currentX)
        maY.addLast(currentY)
        maZ.addLast(currentZ)

        baselineInitialized = true
        isCalibrating = false
        initSampleCount = INIT_CALIBRATION_SAMPLES
        peakSignal = 0f
        thresholdGateActive = false
        smoothedConfidence = 0f
    }

    /**
     * Starts an averaged multi-sample baseline calibration over the next [INIT_CALIBRATION_SAMPLES]
     * smoothed readings while immediately resetting the baseline to the latest smoothed reading.
     */
    fun startBaselineCalibration(currentX: Float, currentY: Float, currentZ: Float) {
        baseX = currentX
        baseY = currentY
        baseZ = currentZ
        lpfInitialized = false
        maX.clear()
        maY.clear()
        maZ.clear()
        baselineInitialized = true
        isCalibrating = true
        initSampleCount = 0
        initSumX = 0f
        initSumY = 0f
        initSumZ = 0f
        peakSignal = 0f
        thresholdGateActive = false
        smoothedConfidence = 0f
        resetTraceFault()
    }

    fun resetTraceFault() {
        traceLockCount = 0
        traceRefSignal = 0f
        faultAlertRemainingSamples = 0
        lastDropPercent = 0
        pendingHeatmapFaultMark = false
    }

    fun resetPeak() {
        peakSignal = 0f
    }

    fun clearTrail() {
        heatmapBuffer.clear()
    }

    fun processReading(
        bx: Float,
        by: Float,
        bz: Float,
        timestampNs: Long,
        thresholdMicroTesla: Float,
        sensitivity: Float,
        targetAcHz: Int,
        autoBaseline: Boolean,
        accuracy: SensorAccuracyLevel,
        noiseThresholdMicroTesla: Float = DEFAULT_NOISE_THRESHOLD_UT,
        traceFaultModeEnabled: Boolean = false
    ): MagnetometerState {
        // Estimate live sample rate
        if (lastTimestampNs > 0L && timestampNs > lastTimestampNs) {
            val dtSec = (timestampNs - lastTimestampNs) / 1_000_000_000f
            if (dtSec in 0.002f..0.5f) {
                val instantRate = 1f / dtSec
                estimatedSampleRateHz = estimatedSampleRateHz * 0.9f + instantRate * 0.1f
            }
        }
        lastTimestampNs = timestampNs

        // Stage 1 & 2 smoothing: Exponential Low-Pass Filter + Sliding Moving Average
        // Eliminates hand-tremor spikes and rapid micro-tilt jitter on adobe/clay walls.
        if (!lpfInitialized) {
            emaX = bx
            emaY = by
            emaZ = bz
            lpfInitialized = true
        } else {
            emaX += LPF_ALPHA * (bx - emaX)
            emaY += LPF_ALPHA * (by - emaY)
            emaZ += LPF_ALPHA * (bz - emaZ)
        }

        if (maX.size >= maWindowSize) {
            maX.removeFirst()
            maY.removeFirst()
            maZ.removeFirst()
        }
        maX.addLast(emaX)
        maY.addLast(emaY)
        maZ.addLast(emaZ)

        val smoothX = maX.average().toFloat()
        val smoothY = maY.average().toFloat()
        val smoothZ = maZ.average().toFloat()

        // Multi-sample averaged baseline capture (initial startup or user-triggered tare)
        if (!baselineInitialized || isCalibrating) {
            initSumX += smoothX
            initSumY += smoothY
            initSumZ += smoothZ
            initSampleCount++
            baseX = initSumX / initSampleCount
            baseY = initSumY / initSampleCount
            baseZ = initSumZ / initSampleCount
            if (initSampleCount >= INIT_CALIBRATION_SAMPLES) {
                baselineInitialized = true
                isCalibrating = false
            }
        }

        val dx = smoothX - baseX
        val dy = smoothY - baseY
        val dz = smoothZ - baseZ
        val rawTotal = sqrt(bx * bx + by * by + bz * bz)
        val deltaMagnitude = sqrt(dx * dx + dy * dy + dz * dz)

        // Slow adaptive drift tracking only when enabled and signal is well inside noise zone
        if (baselineInitialized && !isCalibrating && autoBaseline &&
            deltaMagnitude < max(noiseThresholdMicroTesla * 1.2f, thresholdMicroTesla * 0.45f)
        ) {
            val alpha = 0.012f
            baseX += dx * alpha
            baseY += dy * alpha
            baseZ += dz * alpha
        }

        // 3-axis raw history for AC ripple (uses unfiltered bx/by/bz so 50/60 Hz isn't smoothed away)
        if (historyX.size >= acWindowSize) {
            historyX.removeFirst()
            historyY.removeFirst()
            historyZ.removeFirst()
        }
        historyX.addLast(bx)
        historyY.addLast(by)
        historyZ.addLast(bz)

        val instantAcRipple = computeVectorAcRipple(targetAcHz)
        smoothedAcRipple = smoothedAcRipple * 0.72f + instantAcRipple * 0.28f
        val acNoiseFloor = max(1.1f, noiseThresholdMicroTesla * 0.30f)
        val isAcLive = smoothedAcRipple >= acNoiseFloor

        // Noise deadband: suppress sub-noise-floor fluctuations from adobe clay/mineral background
        val denoisedDelta = max(0f, deltaMagnitude - noiseThresholdMicroTesla)
        val acContribution = if (isAcLive) {
            max(0f, smoothedAcRipple - acNoiseFloor * 0.75f) * 4.8f
        } else {
            0f
        }
        val effectiveSignal = max(denoisedDelta, acContribution) * sensitivity

        if (effectiveSignal > peakSignal) {
            peakSignal = effectiveSignal
        }

        // Strict threshold gating with hysteresis (15% release margin prevents edge chattering)
        val triggerLevel = thresholdMicroTesla
        val releaseLevel = thresholdMicroTesla * 0.85f
        thresholdGateActive = if (thresholdGateActive) {
            effectiveSignal >= releaseLevel
        } else {
            effectiveSignal >= triggerLevel
        }

        val detectionLevel = when {
            thresholdGateActive && effectiveSignal >= thresholdMicroTesla * 1.9f -> DetectionLevel.STRONG
            thresholdGateActive -> DetectionLevel.MEDIUM
            denoisedDelta > 0.4f -> DetectionLevel.WEAK
            else -> DetectionLevel.IDLE
        }

        // Biot-Savart cable geometry & visualization confidence:
        // Cable only highlights on radar when signal exceeds threshold (prevents phantom cables).
        val horizMag = sqrt(dx * dx + dy * dy)
        val targetConfidence = if (thresholdGateActive) {
            ((effectiveSignal - thresholdMicroTesla * 0.75f) /
                (thresholdMicroTesla * 1.15f)).coerceIn(0.25f, 1f)
        } else {
            0f
        }
        smoothedConfidence = smoothedConfidence * 0.80f + targetConfidence * 0.20f

        if (horizMag > 1.5f) {
            val fx = dx
            val fy = -dy
            var perpAngle = atan2(fy.toDouble(), fx.toDouble()) + PI / 2.0
            while (perpAngle >= PI / 2.0) perpAngle -= PI
            while (perpAngle < -PI / 2.0) perpAngle += PI

            var diff = perpAngle.toFloat() - smoothedAngleRad
            while (diff > (PI / 2.0).toFloat()) diff -= PI.toFloat()
            while (diff < (-PI / 2.0).toFloat()) diff += PI.toFloat()

            val angleAlpha = (0.06f + 0.18f * smoothedConfidence).coerceIn(0.05f, 0.24f)
            smoothedAngleRad += diff * angleAlpha
            while (smoothedAngleRad >= (PI / 2.0).toFloat()) smoothedAngleRad -= PI.toFloat()
            while (smoothedAngleRad < (-PI / 2.0).toFloat()) smoothedAngleRad += PI.toFloat()
        }

        val zRatio = if (horizMag > 0.8f || abs(dz) > 0.8f) {
            (atan2(dz.toDouble(), max(horizMag, 0.8f).toDouble()) / (PI / 2.0)).toFloat()
                .coerceIn(-1f, 1f)
        } else {
            0f
        }
        smoothedLateralOffset = smoothedLateralOffset * 0.82f + zRatio * 0.18f

        var displayDeg = Math.toDegrees(smoothedAngleRad.toDouble()).toFloat() + 90f
        if (displayDeg < 0f) displayDeg += 180f
        if (displayDeg >= 180f) displayDeg -= 180f

        if (waveformBuffer.size >= WAVEFORM_CAPACITY) {
            waveformBuffer.removeFirst()
        }
        waveformBuffer.addLast(
            MagneticSample(
                dx = dx,
                dy = dy,
                dz = dz,
                deltaMagnitude = deltaMagnitude,
                acRipple = smoothedAcRipple
            )
        )

        val traceFaultStatus = evaluateTraceFaultStatus(
            traceFaultModeEnabled = traceFaultModeEnabled,
            thresholdGateActive = thresholdGateActive,
            effectiveSignal = effectiveSignal,
            thresholdMicroTesla = thresholdMicroTesla
        )

        val nowMs = System.currentTimeMillis()
        if (nowMs - lastHeatmapPushMs >= HEATMAP_INTERVAL_MS || pendingHeatmapFaultMark) {
            lastHeatmapPushMs = nowMs
            val normalizedIntensity = (effectiveSignal / (thresholdMicroTesla * 2.2f)).coerceIn(0f, 1f)
            val normalizedAc = (smoothedAcRipple / 4.5f).coerceIn(0f, 1f)
            if (heatmapBuffer.size >= HEATMAP_CAPACITY) {
                heatmapBuffer.removeFirst()
            }
            heatmapBuffer.addLast(
                HeatmapSlice(
                    intensity = normalizedIntensity,
                    acComponent = normalizedAc,
                    lateralBias = smoothedLateralOffset,
                    timestampMs = nowMs,
                    isFaultTransition = pendingHeatmapFaultMark
                )
            )
            pendingHeatmapFaultMark = false
        }

        return MagnetometerState(
            isSensorAvailable = true,
            isScanning = true,
            accuracy = accuracy,
            rawX = smoothX,
            rawY = smoothY,
            rawZ = smoothZ,
            rawTotal = rawTotal,
            baseX = baseX,
            baseY = baseY,
            baseZ = baseZ,
            dx = dx,
            dy = dy,
            dz = dz,
            deltaMagnitude = deltaMagnitude,
            effectiveSignal = effectiveSignal,
            acRipple = smoothedAcRipple,
            isAcLive = isAcLive,
            isThresholdExceeded = thresholdGateActive,
            cableAngleDeg = displayDeg,
            cableScreenAngleRad = smoothedAngleRad,
            lateralOffsetNormalized = smoothedLateralOffset,
            signalConfidence = smoothedConfidence,
            peakSignal = peakSignal,
            detectionLevel = detectionLevel,
            isBaselineSet = baselineInitialized,
            isCalibratingBaseline = isCalibrating,
            sampleRateHz = estimatedSampleRateHz,
            traceFaultModeEnabled = traceFaultModeEnabled,
            traceFaultStatus = traceFaultStatus,
            traceReferenceSignal = traceRefSignal,
            signalDropPercent = lastDropPercent,
            waveformHistory = waveformBuffer.toList(),
            heatmapTrail = heatmapBuffer.toList()
        )
    }

    private fun evaluateTraceFaultStatus(
        traceFaultModeEnabled: Boolean,
        thresholdGateActive: Boolean,
        effectiveSignal: Float,
        thresholdMicroTesla: Float
    ): TraceFaultStatus {
        if (!traceFaultModeEnabled) {
            resetTraceFault()
            return TraceFaultStatus.NONE
        }

        if (thresholdGateActive) {
            traceLockCount++
            val requiredSamples = if (effectiveSignal >= thresholdMicroTesla * 1.4f) {
                TRACE_FAST_LOCK_SAMPLES
            } else {
                TRACE_LOCK_MIN_SAMPLES
            }
            if (traceLockCount >= requiredSamples) {
                traceRefSignal = if (traceRefSignal <= 0f) {
                    effectiveSignal
                } else {
                    max(traceRefSignal * 0.985f, effectiveSignal)
                }
                faultAlertRemainingSamples = 0
                lastDropPercent = 0
                return TraceFaultStatus.TRACING_CABLE
            }
            return if (faultAlertRemainingSamples > 0) {
                faultAlertRemainingSamples--
                TraceFaultStatus.FAULT_DROP_DETECTED
            } else {
                TraceFaultStatus.SEEKING_LOCK
            }
        }

        // Below threshold: check if we just dropped sharply from a sustained cable trace
        if (traceRefSignal >= thresholdMicroTesla) {
            val dropRatio = ((traceRefSignal - effectiveSignal) / traceRefSignal).coerceIn(0f, 1f)
            if (dropRatio >= FAULT_DROP_RATIO) {
                lastDropPercent = (dropRatio * 100f).toInt().coerceIn(50, 99)
                faultAlertRemainingSamples = FAULT_HOLD_SAMPLES
                pendingHeatmapFaultMark = true
                traceLockCount = 0
                return TraceFaultStatus.FAULT_DROP_DETECTED
            }
        }

        if (faultAlertRemainingSamples > 0) {
            faultAlertRemainingSamples--
            return TraceFaultStatus.FAULT_DROP_DETECTED
        }

        traceLockCount = 0
        traceRefSignal = 0f
        lastDropPercent = 0
        return TraceFaultStatus.SEEKING_LOCK
    }

    private fun computeVectorAcRipple(targetAcHz: Int): Float {
        val ax = computeAxisAcRipple(historyX, targetAcHz)
        val ay = computeAxisAcRipple(historyY, targetAcHz)
        val az = computeAxisAcRipple(historyZ, targetAcHz)
        return sqrt(ax * ax + ay * ay + az * az)
    }

    private fun computeAxisAcRipple(axisHistory: ArrayDeque<Float>, targetAcHz: Int): Float {
        val n = axisHistory.size
        if (n < 12) return 0f

        var sum = 0f
        for (v in axisHistory) sum += v
        val mean = sum / n

        // Goertzel spectral tone at aliased target AC frequency (rejects single movement jerks)
        val fs = estimatedSampleRateHz.coerceIn(20f, 200f)
        val aliasedFreq = computeAliasedFrequency(targetAcHz.toFloat(), fs)
        val goertzelAmp = if (aliasedFreq > 2f) {
            goertzelAmplitude(axisHistory, mean, aliasedFreq, fs)
        } else {
            0f
        }

        // Verify consistent high-frequency zero-crossings across the window (hand motion drifts monotonically)
        var signChanges = 0
        var prevCentered = axisHistory.first() - mean
        for (v in axisHistory) {
            val centered = v - mean
            if ((centered > 0f && prevCentered < 0f) || (centered < 0f && prevCentered > 0f)) {
                signChanges++
            }
            if (abs(centered) > 0.05f) {
                prevCentered = centered
            }
        }

        // Require genuine periodic oscillation (at least 4 polarity reversals in the window)
        return if (signChanges >= 4) goertzelAmp else goertzelAmp * 0.25f
    }

    private fun computeAliasedFrequency(signalHz: Float, sampleRateHz: Float): Float {
        if (sampleRateHz <= 0f) return 0f
        val ratio = signalHz / sampleRateHz
        val nearestInt = kotlin.math.round(ratio)
        return abs(signalHz - nearestInt * sampleRateHz)
    }

    private fun goertzelAmplitude(
        samples: ArrayDeque<Float>,
        mean: Float,
        targetFreq: Float,
        sampleRate: Float
    ): Float {
        val n = samples.size
        val omega = (2.0 * PI * targetFreq / sampleRate)
        val coeff = 2.0 * cos(omega)
        var q0 = 0.0
        var q1 = 0.0
        var q2 = 0.0
        for (v in samples) {
            q0 = coeff * q1 - q2 + (v - mean)
            q2 = q1
            q1 = q0
        }
        val real = q1 - q2 * cos(omega)
        val imag = q2 * sin(omega)
        val magnitude = sqrt(real * real + imag * imag)
        return ((2.0 * magnitude) / n).toFloat()
    }

    companion object {
        private const val INIT_CALIBRATION_SAMPLES = 12
        private const val TRACE_LOCK_MIN_SAMPLES = 6
        private const val TRACE_FAST_LOCK_SAMPLES = 4
        private const val FAULT_DROP_RATIO = 0.50f
        private const val FAULT_HOLD_SAMPLES = 75
        private const val LPF_ALPHA = 0.22f
        private const val DEFAULT_NOISE_THRESHOLD_UT = 3.5f
        private const val WAVEFORM_CAPACITY = 110
        private const val HEATMAP_CAPACITY = 72
        private const val HEATMAP_INTERVAL_MS = 75L
    }
}
