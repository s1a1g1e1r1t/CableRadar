package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.sensor.DetectionLevel
import com.example.sensor.MagnetometerState
import com.example.sensor.TraceFaultStatus
import com.example.ui.theme.LocalCableRadarColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun CableRadarCanvas(
    state: MagnetometerState,
    thresholdMicroTesla: Float,
    modifier: Modifier = Modifier
) {
    val radarColors = LocalCableRadarColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline

    val signalColor = when (state.detectionLevel) {
        DetectionLevel.IDLE -> radarColors.signalWeak
        DetectionLevel.WEAK -> radarColors.signalWeak
        DetectionLevel.MEDIUM -> radarColors.signalMedium
        DetectionLevel.STRONG -> radarColors.signalDanger
    }

    val animatedConfidence by animateFloatAsState(
        targetValue = state.signalConfidence,
        animationSpec = spring(stiffness = 300f),
        label = "confidence"
    )
    val animatedLateral by animateFloatAsState(
        targetValue = state.lateralOffsetNormalized,
        animationSpec = spring(stiffness = 280f),
        label = "lateral"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "radar_anim")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )
    val acPulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ac_pulse"
    )

    val normalizedStrength = (state.effectiveSignal / (thresholdMicroTesla * 2.5f)).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(radarColors.radarBackground)
            .border(1.dp, outlineColor.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
            .padding(14.dp)
            .testTag("cable_radar_canvas"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.08f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = min(size.width, size.height) * 0.45f

                // 1. Tactical Polar Grid & Crosshair
                drawRadarGrid(
                    center = center,
                    radius = radius,
                    gridColor = radarColors.gridLine
                )

                // 2. Rotating Radar Sweep (only while actively scanning)
                if (state.isScanning) {
                    val sweepRad = Math.toRadians(sweepAngle.toDouble()).toFloat()
                    val sweepEnd = Offset(
                        center.x + cos(sweepRad) * radius,
                        center.y + sin(sweepRad) * radius
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to Color.Transparent,
                            0.78f to Color.Transparent,
                            0.95f to primaryColor.copy(alpha = 0.14f),
                            1.0f to primaryColor.copy(alpha = 0.34f),
                            center = center
                        ),
                        startAngle = sweepAngle - 70f,
                        sweepAngle = 70f,
                        useCenter = true,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius * 2f, radius * 2f)
                    )
                    drawLine(
                        color = primaryColor.copy(alpha = 0.45f),
                        start = center,
                        end = sweepEnd,
                        strokeWidth = 1.5.dp.toPx()
                    )
                }

                // 3. Magnetic Field Vector Arrow (raw anomaly direction)
                if (animatedConfidence > 0.10f) {
                    val vecLen = radius * (0.28f + 0.55f * normalizedStrength)
                    val vecAngle = atan2Safe(-state.dy, state.dx)
                    val vecEnd = Offset(
                        center.x + cos(vecAngle) * vecLen,
                        center.y + sin(vecAngle) * vecLen
                    )
                    drawLine(
                        color = primaryColor.copy(alpha = 0.55f),
                        start = center,
                        end = vecEnd,
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.7f),
                        radius = 4.dp.toPx(),
                        center = vecEnd
                    )
                }

                // 4. Detected Cable Line & Electromagnetic Flux Aura
                if (animatedConfidence > 0.14f) {
                    clipRect {
                        drawDetectedCable(
                            center = center,
                            radius = radius,
                            cableAngleRad = state.cableScreenAngleRad,
                            lateralOffsetNormalized = animatedLateral,
                            confidence = animatedConfidence,
                            normalizedStrength = normalizedStrength,
                            isAcLive = state.isAcLive,
                            acPulsePhase = acPulsePhase,
                            signalColor = signalColor,
                            amberColor = radarColors.signalMedium
                        )
                    }
                }

                // 5. Center Phone Sensor Reticle
                drawPhoneSensorReticle(
                    center = center,
                    radius = radius,
                    signalColor = if (state.traceFaultStatus == TraceFaultStatus.FAULT_DROP_DETECTED) {
                        radarColors.signalDanger
                    } else {
                        signalColor
                    },
                    isCenteredLock = (abs(animatedLateral) < 0.22f &&
                        state.detectionLevel >= DetectionLevel.MEDIUM) ||
                        state.traceFaultStatus == TraceFaultStatus.FAULT_DROP_DETECTED,
                    pulsePhase = acPulsePhase,
                    outlineColor = onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Lateral Zero-Crossing Alignment Bar
        LateralAlignmentBar(
            lateralOffsetNormalized = animatedLateral,
            confidence = animatedConfidence,
            signalColor = signalColor
        )
    }
}

private fun DrawScope.drawRadarGrid(
    center: Offset,
    radius: Float,
    gridColor: Color
) {
    // Outer ring & inner concentric range rings
    val rings = listOf(0.33f, 0.66f, 1.0f)
    rings.forEachIndexed { idx, factor ->
        drawCircle(
            color = gridColor.copy(alpha = if (idx == 2) 0.85f else 0.5f),
            radius = radius * factor,
            center = center,
            style = Stroke(width = if (idx == 2) 1.5.dp.toPx() else 1.dp.toPx())
        )
    }

    // Dashed axis lines
    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
    drawLine(
        color = gridColor.copy(alpha = 0.65f),
        start = Offset(center.x - radius, center.y),
        end = Offset(center.x + radius, center.y),
        strokeWidth = 1.dp.toPx(),
        pathEffect = dashEffect
    )
    drawLine(
        color = gridColor.copy(alpha = 0.65f),
        start = Offset(center.x, center.y - radius),
        end = Offset(center.x, center.y + radius),
        strokeWidth = 1.dp.toPx(),
        pathEffect = dashEffect
    )

    // Perimeter tick marks every 15 degrees
    for (deg in 0 until 360 step 15) {
        val rad = Math.toRadians(deg.toDouble()).toFloat()
        val isMajor = deg % 45 == 0
        val innerR = radius * (if (isMajor) 0.91f else 0.95f)
        val start = Offset(center.x + cos(rad) * innerR, center.y + sin(rad) * innerR)
        val end = Offset(center.x + cos(rad) * radius, center.y + sin(rad) * radius)
        drawLine(
            color = gridColor.copy(alpha = if (isMajor) 0.9f else 0.45f),
            start = start,
            end = end,
            strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx()
        )
    }
}

private fun DrawScope.drawDetectedCable(
    center: Offset,
    radius: Float,
    cableAngleRad: Float,
    lateralOffsetNormalized: Float,
    confidence: Float,
    normalizedStrength: Float,
    isAcLive: Boolean,
    acPulsePhase: Float,
    signalColor: Color,
    amberColor: Color
) {
    // Unit vector along the cable
    val ux = cos(cableAngleRad)
    val uy = sin(cableAngleRad)
    // Unit normal perpendicular to the cable
    val nx = -uy
    val ny = ux

    val shiftPx = lateralOffsetNormalized.coerceIn(-0.85f, 0.85f) * radius * 0.72f
    val cableCenter = Offset(center.x + nx * shiftPx, center.y + ny * shiftPx)

    val halfLength = radius * 1.15f
    val p1 = Offset(cableCenter.x - ux * halfLength, cableCenter.y - uy * halfLength)
    val p2 = Offset(cableCenter.x + ux * halfLength, cableCenter.y + uy * halfLength)

    val pulseBoost = if (isAcLive) 0.85f + 0.15f * sin(acPulsePhase) else 1f
    val glowRadius = (18.dp.toPx() + 34.dp.toPx() * normalizedStrength) * pulseBoost

    // Wide electromagnetic field aura around cable
    drawLine(
        color = signalColor.copy(alpha = (0.18f * confidence * pulseBoost).coerceIn(0f, 0.45f)),
        start = p1,
        end = p2,
        strokeWidth = glowRadius * 2f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = signalColor.copy(alpha = (0.35f * confidence).coerceIn(0f, 0.65f)),
        start = p1,
        end = p2,
        strokeWidth = glowRadius * 0.85f,
        cap = StrokeCap.Round
    )

    // Animated AC harmonic wave along cable when live AC current detected
    if (isAcLive) {
        val wavePath = Path()
        val steps = 36
        for (i in 0..steps) {
            val t = (i.toFloat() / steps) * 2f - 1f
            val basePtX = cableCenter.x + ux * (halfLength * 0.85f * t)
            val basePtY = cableCenter.y + uy * (halfLength * 0.85f * t)
            val waveAmp = (4.dp.toPx() + 6.dp.toPx() * normalizedStrength) *
                sin(t * 10f + acPulsePhase * 2f)
            val wx = basePtX + nx * waveAmp
            val wy = basePtY + ny * waveAmp
            if (i == 0) wavePath.moveTo(wx, wy) else wavePath.lineTo(wx, wy)
        }
        drawPath(
            path = wavePath,
            color = amberColor.copy(alpha = (0.85f * confidence).coerceIn(0f, 0.95f)),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }

    // Core high-contrast conductor line
    drawLine(
        color = signalColor.copy(alpha = (0.55f + 0.45f * confidence).coerceIn(0f, 1f)),
        start = p1,
        end = p2,
        strokeWidth = 5.dp.toPx() + 3.dp.toPx() * normalizedStrength,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color.White.copy(alpha = (0.55f * confidence).coerceIn(0f, 0.8f)),
        start = p1,
        end = p2,
        strokeWidth = 1.8.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Concentric magnetic flux rings around cable center
    val ringOffset = (acPulsePhase / (2f * PI.toFloat()))
    for (i in 0..1) {
        val phase = (ringOffset + i * 0.5f) % 1f
        val r = 12.dp.toPx() + phase * 42.dp.toPx() * (0.5f + normalizedStrength * 0.6f)
        drawCircle(
            color = signalColor.copy(alpha = ((1f - phase) * 0.45f * confidence).coerceIn(0f, 0.5f)),
            radius = r,
            center = cableCenter,
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}

private fun DrawScope.drawPhoneSensorReticle(
    center: Offset,
    radius: Float,
    signalColor: Color,
    isCenteredLock: Boolean,
    pulsePhase: Float,
    outlineColor: Color
) {
    // Subtle smartphone outline showing sensor position relative to phone body
    val phoneW = radius * 0.34f
    val phoneH = radius * 0.60f
    drawRoundRect(
        color = outlineColor.copy(alpha = 0.30f),
        topLeft = Offset(center.x - phoneW / 2f, center.y - phoneH / 2f),
        size = Size(phoneW, phoneH),
        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
        style = Stroke(width = 1.2.dp.toPx())
    )

    // Target lock ring around center magnetometer point
    if (isCenteredLock) {
        val lockRadius = 15.dp.toPx() + 3.dp.toPx() * sin(pulsePhase)
        drawCircle(
            color = signalColor.copy(alpha = 0.85f),
            radius = lockRadius,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )
    }

    // Center sensor dot
    drawCircle(
        color = if (isCenteredLock) signalColor else outlineColor.copy(alpha = 0.8f),
        radius = 4.dp.toPx(),
        center = center
    )
}

@Composable
private fun LateralAlignmentBar(
    lateralOffsetNormalized: Float,
    confidence: Float,
    signalColor: Color
) {
    val labelStyle = MaterialTheme.typography.labelSmall
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.label_offset_left),
                style = labelStyle,
                color = secondaryText
            )
            Text(
                text = stringResource(R.string.label_offset_center),
                style = labelStyle,
                color = if (confidence > 0.25f && abs(lateralOffsetNormalized) < 0.22f) {
                    signalColor
                } else {
                    secondaryText
                }
            )
            Text(
                text = stringResource(R.string.label_offset_right),
                style = labelStyle,
                color = secondaryText
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
        ) {
            val midY = size.height / 2f
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, midY - 3.dp.toPx()),
                size = Size(size.width, 6.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            // Center notch
            drawLine(
                color = secondaryText.copy(alpha = 0.6f),
                start = Offset(size.width / 2f, 1.dp.toPx()),
                end = Offset(size.width / 2f, size.height - 1.dp.toPx()),
                strokeWidth = 1.5.dp.toPx()
            )
            if (confidence > 0.12f) {
                val pos = ((lateralOffsetNormalized.coerceIn(-1f, 1f) + 1f) / 2f) * size.width
                drawCircle(
                    color = signalColor.copy(alpha = 0.35f),
                    radius = 7.dp.toPx(),
                    center = Offset(pos, midY)
                )
                drawCircle(
                    color = signalColor,
                    radius = 4.5.dp.toPx(),
                    center = Offset(pos, midY)
                )
            }
        }
    }
}

private fun atan2Safe(y: Float, x: Float): Float {
    return kotlin.math.atan2(y.toDouble(), x.toDouble()).toFloat()
}
