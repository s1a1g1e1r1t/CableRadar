package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.sensor.HeatmapSlice
import com.example.sensor.MagnetometerState
import com.example.sensor.MarkedCablePoint
import com.example.ui.theme.LocalCableRadarColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WallHeatmapPanel(
    state: MagnetometerState,
    markedPoints: List<MarkedCablePoint>,
    onClearTrail: () -> Unit,
    onDeletePoint: (Long) -> Unit,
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
            .testTag("wall_heatmap_panel")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.heatmap_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onClearTrail,
                modifier = Modifier.testTag("clear_trail_button")
            ) {
                Text(text = stringResource(R.string.action_clear_trail))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Thermal Wall Sweep Strip
        HeatmapStripCanvas(
            trail = state.heatmapTrail,
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
        )

        if (state.heatmapTrail.any { it.isFaultTransition }) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.heatmap_fault_badge),
                style = MaterialTheme.typography.labelSmall,
                color = radarColors.signalDanger
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.marked_points_title, markedPoints.size),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (markedPoints.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.marked_points_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(markedPoints, key = { it.id }) { point ->
                    MarkedPointRow(
                        point = point,
                        onDelete = { onDeletePoint(point.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatmapStripCanvas(
    trail: List<HeatmapSlice>,
    modifier: Modifier = Modifier
) {
    val radarColors = LocalCableRadarColors.current
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant

    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(surfaceVariant.copy(alpha = 0.35f))
    ) {
        val totalSlots = 72
        val colWidth = size.width / totalSlots
        val h = size.height

        // Horizontal grid lines
        for (i in 1..3) {
            val y = h * (i / 4f)
            drawLine(
                color = radarColors.gridLine.copy(alpha = 0.45f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        if (trail.isEmpty()) return@Canvas

        val startIndex = totalSlots - trail.size
        val intensityPath = Path()
        val acPath = Path()

        trail.forEachIndexed { idx, slice ->
            val x = (startIndex + idx) * colWidth
            val barColor = heatColor(
                intensity = slice.intensity,
                idle = Color(0xFF0E1B28),
                weak = radarColors.signalWeak,
                medium = radarColors.signalMedium,
                strong = radarColors.signalDanger
            )

            // Draw full-height thermal band modulated by lateral bias vertical spot
            drawRect(
                color = barColor.copy(alpha = 0.18f + slice.intensity * 0.72f),
                topLeft = Offset(x, 0f),
                size = Size(colWidth + 0.8f, h)
            )

            // Draw concentrated hot core at lateral bias offset
            val coreY = h * (0.5f + slice.lateralBias.coerceIn(-0.9f, 0.9f) * 0.36f)
            drawCircle(
                color = barColor.copy(alpha = (slice.intensity * 0.85f).coerceIn(0f, 0.9f)),
                radius = colWidth * (0.8f + slice.intensity * 1.4f),
                center = Offset(x + colWidth / 2f, coreY)
            )

            val curveX = x + colWidth / 2f
            val curveY = h - (slice.intensity * h * 0.88f) - 4.dp.toPx()
            val acY = h - (slice.acComponent * h * 0.78f) - 4.dp.toPx()

            if (idx == 0) {
                intensityPath.moveTo(curveX, curveY)
                acPath.moveTo(curveX, acY)
            } else {
                intensityPath.lineTo(curveX, curveY)
                acPath.lineTo(curveX, acY)
            }
        }

        drawPath(
            path = intensityPath,
            color = Color.White.copy(alpha = 0.85f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = acPath,
            color = radarColors.channelAc,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        )

        // Draw sharp fault drop / transition markers along the sweep strip
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        trail.forEachIndexed { idx, slice ->
            if (slice.isFaultTransition) {
                val mx = (startIndex + idx) * colWidth + colWidth / 2f
                drawLine(
                    color = radarColors.signalDanger,
                    start = Offset(mx, 0f),
                    end = Offset(mx, h),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = dashEffect
                )
                val dSize = 6.dp.toPx()
                val markerPath = Path().apply {
                    moveTo(mx, 4.dp.toPx())
                    lineTo(mx + dSize, 4.dp.toPx() + dSize)
                    lineTo(mx, 4.dp.toPx() + dSize * 2f)
                    lineTo(mx - dSize, 4.dp.toPx() + dSize)
                    close()
                }
                drawPath(path = markerPath, color = radarColors.signalDanger)
            }
        }
    }
}

@Composable
private fun MarkedPointRow(
    point: MarkedCablePoint,
    onDelete: () -> Unit
) {
    val radarColors = LocalCableRadarColors.current
    val timeText = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(point.timestampMs))

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = if (point.isAcLive) radarColors.signalMedium else radarColors.signalWeak,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    val unit = stringResource(R.string.unit_microtesla)
                    val pointName = stringResource(R.string.marked_point_label, point.pointNumber)
                    Text(
                        text = "$pointName • ${String.format(Locale.US, "%.1f", point.deltaMicroTesla)} $unit",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(
                            R.string.marked_point_meta,
                            timeText,
                            point.orientationDeg.toInt(),
                            point.acRippleMicroTesla
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.action_clear_trail),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun heatColor(
    intensity: Float,
    idle: Color,
    weak: Color,
    medium: Color,
    strong: Color
): Color {
    val t = intensity.coerceIn(0f, 1f)
    return when {
        t < 0.35f -> lerp(idle, weak, t / 0.35f)
        t < 0.7f -> lerp(weak, medium, (t - 0.35f) / 0.35f)
        else -> lerp(medium, strong, (t - 0.7f) / 0.3f)
    }
}
