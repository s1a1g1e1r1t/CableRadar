package com.example

import com.example.sensor.DetectionLevel
import com.example.sensor.MagnetometerProcessor
import com.example.sensor.SensorAccuracyLevel
import com.example.sensor.TraceFaultStatus
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MagnetometerProcessorTest {

    @Test
    fun `processor detects cable and stays centered when dz is zero`() {
        val processor = MagnetometerProcessor()
        processor.zeroBaseline(20f, -15f, -35f)

        var state = processor.processReading(
            bx = 20f,
            by = -15f,
            bz = -35f,
            timestampNs = 1_000_000_000L,
            thresholdMicroTesla = 15f,
            sensitivity = 1f,
            targetAcHz = 50,
            autoBaseline = false,
            accuracy = SensorAccuracyLevel.HIGH
        )
        assertEquals(DetectionLevel.IDLE, state.detectionLevel)
        assertFalse(state.isThresholdExceeded)

        repeat(20) { i ->
            state = processor.processReading(
                bx = 60f,
                by = -15f,
                bz = -35f,
                timestampNs = 1_000_000_000L + (i + 1) * 20_000_000L,
                thresholdMicroTesla = 15f,
                sensitivity = 1f,
                targetAcHz = 50,
                autoBaseline = false,
                accuracy = SensorAccuracyLevel.HIGH
            )
        }

        assertEquals(DetectionLevel.STRONG, state.detectionLevel)
        assertTrue(state.isThresholdExceeded)
        assertTrue(state.deltaMagnitude >= 39f)
        assertTrue(abs(state.lateralOffsetNormalized) < 0.1f)
    }

    @Test
    fun `processor detects AC ripple on 50Hz oscillating signal`() {
        val processor = MagnetometerProcessor()
        processor.zeroBaseline(0f, 0f, 40f)

        var state = processor.processReading(
            bx = 0f,
            by = 0f,
            bz = 40f,
            timestampNs = 1_000_000_000L,
            thresholdMicroTesla = 15f,
            sensitivity = 1f,
            targetAcHz = 50,
            autoBaseline = false,
            accuracy = SensorAccuracyLevel.HIGH
        )

        val dtNs = 12_500_000L // 80 Hz
        for (i in 1..40) {
            val tSec = i / 80.0
            val ac = (3.5 * sin(2.0 * PI * 50.0 * tSec)).toFloat()
            state = processor.processReading(
                bx = ac,
                by = 0f,
                bz = 40f,
                timestampNs = 1_000_000_000L + i * dtNs,
                thresholdMicroTesla = 15f,
                sensitivity = 1f,
                targetAcHz = 50,
                autoBaseline = false,
                accuracy = SensorAccuracyLevel.HIGH
            )
        }

        assertTrue("Expected AC ripple > 1.1 uT, was ${state.acRipple}", state.isAcLive)
    }

    @Test
    fun `noise floor suppresses minor adobe wall fluctuations below threshold`() {
        val processor = MagnetometerProcessor()
        // Static mineral background on adobe wall
        processor.zeroBaseline(32f, -18f, 44f)

        var state = processor.processReading(
            bx = 32f,
            by = -18f,
            bz = 44f,
            timestampNs = 1_000_000_000L,
            thresholdMicroTesla = 18f,
            sensitivity = 1f,
            targetAcHz = 50,
            autoBaseline = false,
            accuracy = SensorAccuracyLevel.HIGH,
            noiseThresholdMicroTesla = 4f
        )

        // Small +-2.5 uT mineral fluctuations
        for (i in 1..20) {
            val jitter = if (i % 2 == 0) 2.2f else -2.0f
            state = processor.processReading(
                bx = 32f + jitter,
                by = -18f - jitter * 0.5f,
                bz = 44f + jitter * 0.4f,
                timestampNs = 1_000_000_000L + i * 20_000_000L,
                thresholdMicroTesla = 18f,
                sensitivity = 1f,
                targetAcHz = 50,
                autoBaseline = false,
                accuracy = SensorAccuracyLevel.HIGH,
                noiseThresholdMicroTesla = 4f
            )
        }

        assertFalse("Small wall noise should not trigger threshold", state.isThresholdExceeded)
        assertEquals(0f, state.signalConfidence, 0.01f)
        assertTrue(state.effectiveSignal < 1f)
    }

    @Test
    fun `low-pass filter dampens single hand-shake spike and baseline tare zeros anomaly`() {
        val processor = MagnetometerProcessor()
        processor.zeroBaseline(10f, 10f, 40f)

        // One sudden 25 uT spike (hand bump) then back to baseline
        val spikeState = processor.processReading(
            bx = 35f,
            by = 10f,
            bz = 40f,
            timestampNs = 1_000_000_000L,
            thresholdMicroTesla = 18f,
            sensitivity = 1f,
            targetAcHz = 50,
            autoBaseline = false,
            accuracy = SensorAccuracyLevel.MEDIUM,
            noiseThresholdMicroTesla = 4f
        )

        assertFalse("Single transient bump must be dampened by LPF+MA", spikeState.isThresholdExceeded)
        assertTrue("Expected dampened delta < 8 uT, got ${spikeState.deltaMagnitude}", spikeState.deltaMagnitude < 8f)

        // Multi-sample baseline calibration settles cleanly to new wall background
        processor.startBaselineCalibration(50f, -20f, 35f)
        var calState = spikeState
        for (i in 1..15) {
            calState = processor.processReading(
                bx = 50f,
                by = -20f,
                bz = 35f,
                timestampNs = 2_000_000_000L + i * 20_000_000L,
                thresholdMicroTesla = 18f,
                sensitivity = 1f,
                targetAcHz = 50,
                autoBaseline = false,
                accuracy = SensorAccuracyLevel.HIGH,
                noiseThresholdMicroTesla = 4f
            )
        }

        assertTrue(calState.isBaselineSet)
        assertFalse(calState.isCalibratingBaseline)
        assertTrue("Delta after baseline calibration should be near 0, got ${calState.deltaMagnitude}", calState.deltaMagnitude < 1f)
    }

    @Test
    fun `trace fault mode detects sharp signal drop after sustained cable lock`() {
        val processor = MagnetometerProcessor()
        processor.zeroBaseline(0f, 0f, 40f)

        var state = processor.processReading(
            bx = 0f,
            by = 0f,
            bz = 40f,
            timestampNs = 1_000_000_000L,
            thresholdMicroTesla = 15f,
            sensitivity = 1f,
            targetAcHz = 50,
            autoBaseline = false,
            accuracy = SensorAccuracyLevel.HIGH,
            noiseThresholdMicroTesla = 3.5f,
            traceFaultModeEnabled = true
        )
        assertEquals(TraceFaultStatus.SEEKING_LOCK, state.traceFaultStatus)

        // Slide along live cable (+40 uT anomaly) -> locks onto trace
        for (i in 1..20) {
            state = processor.processReading(
                bx = 40f,
                by = 0f,
                bz = 40f,
                timestampNs = 1_000_000_000L + i * 20_000_000L,
                thresholdMicroTesla = 15f,
                sensitivity = 1f,
                targetAcHz = 50,
                autoBaseline = false,
                accuracy = SensorAccuracyLevel.HIGH,
                noiseThresholdMicroTesla = 3.5f,
                traceFaultModeEnabled = true
            )
        }
        assertEquals(TraceFaultStatus.TRACING_CABLE, state.traceFaultStatus)

        // Pass the break / short-circuit point -> signal drops back to baseline (0 anomaly)
        for (i in 21..45) {
            state = processor.processReading(
                bx = 0f,
                by = 0f,
                bz = 40f,
                timestampNs = 1_000_000_000L + i * 20_000_000L,
                thresholdMicroTesla = 15f,
                sensitivity = 1f,
                targetAcHz = 50,
                autoBaseline = false,
                accuracy = SensorAccuracyLevel.HIGH,
                noiseThresholdMicroTesla = 3.5f,
                traceFaultModeEnabled = true
            )
        }
        assertEquals(TraceFaultStatus.FAULT_DROP_DETECTED, state.traceFaultStatus)
        assertTrue(state.signalDropPercent >= 50)
        assertTrue(state.heatmapTrail.any { it.isFaultTransition })
    }
}
