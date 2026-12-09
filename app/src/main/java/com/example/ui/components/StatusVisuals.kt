package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.CheckHistoryEntity
import com.example.data.model.CheckMethod
import com.example.data.model.ServerStatus
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusDownColor
import com.example.ui.theme.StatusOnlineColor
import com.example.ui.theme.StatusPausedColor
import com.example.ui.theme.StatusPendingColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun statusColor(status: ServerStatus): Color = when (status) {
    ServerStatus.ONLINE -> StatusOnlineColor
    ServerStatus.DOWN -> StatusDownColor
    ServerStatus.PENDING -> StatusPendingColor
    ServerStatus.PAUSED -> StatusPausedColor
}

@Composable
fun StatusPulseBeacon(
    status: ServerStatus,
    modifier: Modifier = Modifier,
    dotSize: Dp = 10.dp
) {
    val color = statusColor(status)
    val shouldPulse = status == ServerStatus.ONLINE || status == ServerStatus.DOWN

    val infiniteTransition = rememberInfiniteTransition(label = "status_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 2.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (status == ServerStatus.DOWN) 900 else 1500),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (status == ServerStatus.DOWN) 900 else 1500),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )

    Box(
        modifier = modifier.size(dotSize * 2.2f),
        contentAlignment = Alignment.Center
    ) {
        if (shouldPulse) {
            Box(
                modifier = Modifier
                    .size(dotSize * pulseScale)
                    .alpha(pulseAlpha)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Box(
            modifier = Modifier
                .size(dotSize)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun StatusPillBadge(
    status: ServerStatus,
    modifier: Modifier = Modifier
) {
    val color = statusColor(status)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.38f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = status.label.uppercase(Locale.getDefault()),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
fun ProtocolChip(
    method: CheckMethod,
    port: Int,
    modifier: Modifier = Modifier
) {
    val label = when (method) {
        CheckMethod.TCP_PORT -> "TCP:$port"
        else -> method.shortTag
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun LatencySparkline(
    checks: List<CheckHistoryEntity>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val recent = checks.takeLast(18)
    val latencies = recent.map { it.latencyMs ?: 0L }
    val maxLatency = (latencies.maxOrNull() ?: 100L).coerceAtLeast(20L).toFloat()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        if (recent.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                Text(
                    text = "Belum ada riwayat pengecekan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = recent.size
                val stepX = if (count > 1) size.width / (count - 1).toFloat() else size.width
                val barWidth = (size.width / count.coerceAtLeast(8).toFloat()) * 0.55f

                // Draw subtle uptime/downtime status bars along bottom
                recent.forEachIndexed { index, check ->
                    val x = if (count > 1) index * stepX else size.width / 2f
                    val barColor = if (check.isUp) StatusOnlineColor.copy(alpha = 0.35f) else StatusDownColor.copy(alpha = 0.7f)
                    val ratio = ((check.latencyMs ?: 0L).toFloat() / maxLatency).coerceIn(0.12f, 1f)
                    val barHeight = if (check.isUp) size.height * ratio * 0.65f else size.height * 0.9f
                    drawLine(
                        color = barColor,
                        start = Offset(x, size.height),
                        end = Offset(x, size.height - barHeight),
                        strokeWidth = barWidth.coerceAtMost(8f),
                        cap = StrokeCap.Round
                    )
                }

                // Draw smooth latency polyline for UP checks
                if (count >= 2) {
                    val linePath = Path()
                    recent.forEachIndexed { index, check ->
                        val x = index * stepX
                        val norm = if (check.isUp) {
                            ((check.latencyMs ?: 0L).toFloat() / maxLatency).coerceIn(0.05f, 1f)
                        } else {
                            0f
                        }
                        val y = size.height - (norm * size.height * 0.85f) - 2f
                        if (index == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                    }
                    drawPath(
                        path = linePath,
                        color = accentColor,
                        style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}

@Composable
fun LatencyHistoryChart(
    checks: List<CheckHistoryEntity>,
    modifier: Modifier = Modifier
) {
    val recent = checks.takeLast(30)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    val lineColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        if (recent.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Belum ada data latensi tercatat",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val maxLatency = (recent.mapNotNull { it.latencyMs }.maxOrNull() ?: 100L).coerceAtLeast(25L)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val h = size.height
                val w = size.width

                // Horizontal reference grid lines
                listOf(0.25f, 0.5f, 0.75f).forEach { fraction ->
                    val y = h * fraction
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.5f
                    )
                }

                val count = recent.size
                val stepX = if (count > 1) w / (count - 1).toFloat() else w / 2f

                val path = Path()
                val fillPath = Path()
                recent.forEachIndexed { idx, item ->
                    val x = if (count > 1) idx * stepX else w / 2f
                    val ratio = if (item.isUp) {
                        ((item.latencyMs ?: 0L).toFloat() / maxLatency.toFloat()).coerceIn(0.05f, 1f)
                    } else {
                        0.05f
                    }
                    val y = h - (ratio * (h - 14f)) - 6f
                    if (idx == 0) {
                        path.moveTo(x, y)
                        fillPath.moveTo(x, h)
                        fillPath.lineTo(x, y)
                    } else {
                        path.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                    if (idx == count - 1) {
                        fillPath.lineTo(x, h)
                        fillPath.close()
                    }
                }

                if (count >= 2) {
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
                        )
                    )
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                recent.forEachIndexed { idx, item ->
                    val x = if (count > 1) idx * stepX else w / 2f
                    val ratio = if (item.isUp) {
                        ((item.latencyMs ?: 0L).toFloat() / maxLatency.toFloat()).coerceIn(0.05f, 1f)
                    } else {
                        0.05f
                    }
                    val y = h - (ratio * (h - 14f)) - 6f
                    drawCircle(
                        color = if (item.isUp) StatusOnlineColor else StatusDownColor,
                        radius = 5.5f,
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}

fun formatTimestamp(timestampMs: Long?): String {
    if (timestampMs == null) return "Belum diperiksa"
    val formatter = SimpleDateFormat("dd MMM, HH:mm:ss", Locale("id", "ID"))
    return formatter.format(Date(timestampMs))
}

fun formatRelativeTime(timestampMs: Long?): String {
    if (timestampMs == null) return "Belum dicek"
    val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 5 -> "Baru saja"
        diffSec < 60 -> "${diffSec}d lalu"
        diffSec < 3600 -> "${diffSec / 60}m lalu"
        diffSec < 86400 -> "${diffSec / 3600}j lalu"
        else -> "${diffSec / 86400}h lalu"
    }
}
