package ir.unilink.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** "00:12:07" style duration. */
fun formatDuration(totalSec: Long): String {
    val s = totalSec.coerceAtLeast(0)
    return "%02d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60)
}

/**
 * How long the connection has been up while this screen has been watching. Resets when the connection drops.
 * Returns null while not connected.
 */
@Composable
fun rememberUptime(connected: Boolean): String? {
    var since by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(connected) {
        if (connected) {
            if (since == 0L) since = System.currentTimeMillis()
            while (true) { now = System.currentTimeMillis(); delay(1000) }
        } else {
            since = 0L
        }
    }
    return if (connected && since != 0L) formatDuration((now - since) / 1000) else null
}

/** Dots joined by a line: green when the keepalive worked, red when it failed. Newest on the right. */
@Composable
fun KeepaliveChart(history: List<Boolean>, modifier: Modifier = Modifier) {
    val ok = StatusGreen
    val bad = StatusRed
    val line = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    Canvas(modifier.fillMaxWidth().height(36.dp)) {
        if (history.isEmpty()) {
            drawLine(line, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx(), StrokeCap.Round)
            return@Canvas
        }
        val n = history.size
        val step = if (n > 1) size.width / (n - 1) else 0f
        fun y(v: Boolean) = if (v) size.height * 0.25f else size.height * 0.8f
        for (i in 1 until n) {
            drawLine(line, Offset((i - 1) * step, y(history[i - 1])), Offset(i * step, y(history[i])), 2.dp.toPx(), StrokeCap.Round)
        }
        history.forEachIndexed { i, v ->
            drawCircle(if (v) ok else bad, 3.dp.toPx(), Offset(if (n > 1) i * step else size.width / 2, y(v)))
        }
    }
}

/** Running totals of OK or failed results, drawn as a filled line along the bottom of a tile. */
@Composable
fun AreaSpark(history: List<Boolean>, ok: Boolean, color: Color, modifier: Modifier = Modifier) {
    val series = remember(history, ok) {
        var n = 0f
        history.map { if (it == ok) n++; n }
    }
    Canvas(modifier) {
        val h = size.height
        val base = h - 2.dp.toPx()
        val top = 4.dp.toPx()
        val line = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), cap = StrokeCap.Round)
        val peak = (series.maxOrNull() ?: 0f).coerceAtLeast(1f)
        val pts = if (series.size < 2) listOf(Offset(0f, base), Offset(size.width, base)) else series.mapIndexed { i, v ->
            Offset(size.width * i / (series.size - 1), base - (base - top) * (v / peak))
        }
        val area = androidx.compose.ui.graphics.Path().apply {
            moveTo(pts.first().x, base)
            pts.forEach { lineTo(it.x, it.y) }
            lineTo(pts.last().x, base)
            close()
        }
        drawPath(area, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent)))
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(pts.first().x, pts.first().y)
            pts.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(path, color, style = line)
    }
}

/** Two tiles in the style of a speedometer: label, big number, and a growing line underneath. */
@Composable
fun StatCards(okCount: Int, failedCount: Int, history: List<Boolean>, okLabel: String, failedLabel: String, modifier: Modifier = Modifier) {
    val green = StatusGreen
    val red = StatusRed
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassSurface(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth().height(116.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(okLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Text(okCount.toString(), color = green, fontSize = 30.sp)
                }
                AreaSpark(history, true, green, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(42.dp))
            }
        }
        GlassSurface(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth().height(116.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(failedLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Text(failedCount.toString(), color = if (failedCount > 0) red else MaterialTheme.colorScheme.onSurface, fontSize = 30.sp)
                }
                AreaSpark(history, false, red, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(42.dp))
            }
        }
    }
}
