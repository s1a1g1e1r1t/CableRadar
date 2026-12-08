package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.sensor.MagneticSample
import com.example.sensor.MagnetometerState
import com.example.ui.theme.LocalCableRadarColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

@Composable
fun OscilloscopePanel(
    state: MagnetometerState,
    thresholdMicroTesla: Float,
    modifier: Modifier = Modifier
) {
    val radarColors = LocalCableRadarColors.current
    val outlineColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(radarColors.radarBackground)
            .border(1.dp, outlineColor.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
            .padding(14.dp)
            .testTag("oscilloscope_panel")
    ) {
        // Channel legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendItem(
                label = "${stringResource(R.string.osc_legend_dx)}: ${formatSigned(state.dx)}",
                color = radarColors.channelX
            )
            LegendItem(
                label = "${stringResource(R.string.osc_legend_dy)}: ${formatSigned(state.dy)}",
                color = radarColors.channelY
            )
            LegendItem(
                label = "${stringResource(R.string.osc_legend_dz)}: ${formatSigned(state.dz)}",
                color = radarColors.channelZ
            )
            LegendItem(
                label = "${stringResource(R.string.osc_legend_ac)}: ${String.format(Locale.US, "%.1f", state.acRipple)}",
                color = radarColors.channelAc
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        OscilloscopeGraphCanvas(
            samples = state.waveformHistory,
            thresholdMicroTesla = thresholdMicroTesla,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Live 3-axis raw & delta summary row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.osc_sample_rate, state.sampleRateHz.toInt()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.osc_total_b, state.rawTotal),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.label_threshold_value, thresholdMicroTesla.toInt()),
                style = MaterialTheme.typography.labelSmall,
                color = radarColors.signalDanger
            )
        }
    }
}

@Composable
private fun LegendItem(
    label: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun OscilloscopeGraphCanvas(
    samples: List<MagneticSample>,
    thresholdMicroTesla: Float,
    modifier: Modifier = Modifier
) {
    val radarColors = LocalCableRadarColors.current
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(surfaceVariant.copy(alpha = 0.28f))
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        // Background oscilloscope grid
        val vLines = 8
        for (i in 1 until vLines) {
            val x = w * (i.toFloat() / vLines)
            drawLine(
                color = radarColors.gridLine.copy(alpha = 0.35f),
                start = Offset(x, 0f),
                end = Offset(x, h),
                strokeWidth = 1.dp.toPx()
            )
        }
        val hLines = 4
        for (i in 1 until hLines) {
            val y = h * (i.toFloat() / hLines)
            drawLine(
                color = radarColors.gridLine.copy(alpha = if (i == 2) 0.7f else 0.35f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Determine dynamic auto-scale based on peak or threshold
        var maxRange = max(thresholdMicroTesla * 1.6f, 25f)
        for (s in samples) {
            maxRange = max(maxRange, abs(s.dx))
            maxRange = max(maxRange, abs(s.dy))
            maxRange = max(maxRange, abs(s.dz))
        }

        // Threshold lines (+ / -)
        val threshOffset = (thresholdMicroTesla / maxRange) * (h * 0.44f)
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        drawLine(
            color = radarColors.signalDanger.copy(alpha = 0.55f),
            start = Offset(0f, midY - threshOffset),
            end = Offset(w, midY - threshOffset),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = dash
        )
        drawLine(
            color = radarColors.signalDanger.copy(alpha = 0.55f),
            start = Offset(0f, midY + threshOffset),
            end = Offset(w, midY + threshOffset),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = dash
        )

        if (samples.size < 2) return@Canvas

        val capacity = 110
        val dxPath = Path()
        val dyPath = Path()
        val dzPath = Path()
        val acPath = Path()
        val startOffset = capacity - samples.size

        samples.forEachIndexed { idx, s ->
            val x = ((startOffset + idx).toFloat() / (capacity - 1)) * w
            val yX = midY - (s.dx / maxRange) * (h * 0.44f)
            val yY = midY - (s.dy / maxRange) * (h * 0.44f)
            val yZ = midY - (s.dz / maxRange) * (h * 0.44f)
            val yAc = h - ((s.acRipple / 5f).coerceIn(0f, 1f) * h * 0.35f) - 4.dp.toPx()

            if (idx == 0) {
                dxPath.moveTo(x, yX)
                dyPath.moveTo(x, yY)
                dzPath.moveTo(x, yZ)
                acPath.moveTo(x, yAc)
            } else {
                dxPath.lineTo(x, yX)
                dyPath.lineTo(x, yY)
                dzPath.lineTo(x, yZ)
                acPath.lineTo(x, yAc)
            }
        }

        drawPath(
            path = acPath,
            color = radarColors.channelAc.copy(alpha = 0.9f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = dxPath,
            color = radarColors.channelX,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = dyPath,
            color = radarColors.channelY,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = dzPath,
            color = radarColors.channelZ,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private fun formatSigned(v: Float): String {
    val sign = if (v >= 0f) "+" else ""
    return "$sign${String.format(Locale.US, "%.1f", v)}"
}
