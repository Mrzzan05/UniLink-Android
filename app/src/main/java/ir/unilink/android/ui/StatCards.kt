package ir.unilink.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

/** "00:12:07" monospace duration format. */
fun formatDuration(totalSec: Long): String {
    val s = totalSec.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
}

/**
 * True live connection uptime anchored to [connectedSince] from [ir.unilink.android.EngineStatus].
 * Survives app closes, rotations, and theme/language changes without ever resetting to 00:00:00.
 */
@Composable
fun rememberConnectedUptime(connected: Boolean, connectedSince: Long): String? {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(connected, connectedSince) {
        if (connected && connectedSince > 0L) {
            while (true) {
                now = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }
    return if (connected && connectedSince > 0L) {
        formatDuration(((now - connectedSince) / 1000L).coerceAtLeast(0L))
    } else null
}

/** Live countdown string like "02:14" until [targetEpochMs], or "—" if unset/past. */
@Composable
fun rememberCountdown(targetEpochMs: Long): String {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(targetEpochMs) {
        if (targetEpochMs > 0L) {
            while (System.currentTimeMillis() < targetEpochMs + 1_000L) {
                now = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }
    if (targetEpochMs <= 0L) return "—"
    val leftSec = ((targetEpochMs - now) / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%02d:%02d", leftSec / 60, leftSec % 60)
}

/** Minimalist Noir cumulative area sparkline along the bottom of a telemetry tile. */
@Composable
fun AreaSpark(history: List<Boolean>, ok: Boolean, color: Color, modifier: Modifier = Modifier) {
    val series = remember(history, ok) {
        var n = 0f
        history.map { if (it == ok) n++; n }
    }
    Canvas(modifier) {
        val h = size.height
        val base = h - 1.dp.toPx()
        val top = 4.dp.toPx()
        val stroke = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round)
        val peak = (series.maxOrNull() ?: 0f).coerceAtLeast(1f)
        val pts = if (series.size < 2) {
            listOf(Offset(0f, base), Offset(size.width, base))
        } else {
            series.mapIndexed { i, v ->
                Offset(size.width * i / (series.size - 1), base - (base - top) * (v / peak))
            }
        }
        val area = Path().apply {
            moveTo(pts.first().x, base)
            pts.forEach { lineTo(it.x, it.y) }
            lineTo(pts.last().x, base)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.26f), Color.Transparent)))
        val line = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            pts.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(line, color, style = stroke)
    }
}

/** Crisp two-column Noir telemetry tiles for keepalive health. */
@Composable
fun StatCards(
    okCount: Int,
    failedCount: Int,
    history: List<Boolean>,
    okLabel: String,
    failedLabel: String,
    modifier: Modifier = Modifier,
) {
    val c = Noir.colors
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        NoirCard(Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) {
            Box(Modifier.fillMaxWidth().height(98.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(NoirType.caps(okLabel), style = NoirType.eyebrow(10.sp), color = c.text3)
                    Text(
                        okCount.toString(),
                        style = NoirType.mono(26.sp, FontWeight.Bold),
                        color = if (okCount > 0) c.good else c.text,
                    )
                }
                AreaSpark(history, true, c.good, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(34.dp))
            }
        }
        NoirCard(Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) {
            Box(Modifier.fillMaxWidth().height(98.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(NoirType.caps(failedLabel), style = NoirType.eyebrow(10.sp), color = c.text3)
                    Text(
                        failedCount.toString(),
                        style = NoirType.mono(26.sp, FontWeight.Bold),
                        color = if (failedCount > 0) c.bad else c.text,
                    )
                }
                AreaSpark(history, false, c.bad, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(34.dp))
            }
        }
    }
}
