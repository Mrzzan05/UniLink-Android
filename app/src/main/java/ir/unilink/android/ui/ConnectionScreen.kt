package ir.unilink.android.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.unilink.android.CertPrompt
import ir.unilink.android.KeepAliveService
import ir.unilink.android.Phase
import ir.unilink.android.R
import ir.unilink.android.UniLinkApp

@Composable
fun ConnectionScreen(app: UniLinkApp, goToTab: (Int) -> Unit) {
    val st by app.engine.status.collectAsState()
    val stats by app.engine.stats.collectAsState()
    val history by app.engine.history.collectAsState()
    val uptime = rememberUptime(st.phase == Phase.Connected)
    val ctx = LocalContext.current
    val appData by app.store.data.collectAsState()
    val usageBusy by app.engine.usageBusy.collectAsState()
    val usageErrors by app.engine.usageErrors.collectAsState()
    val inUse = appData.groups.firstNotNullOfOrNull { g ->
        g.accounts.firstOrNull { it.id == st.accountId }?.let { a -> g to a }
    }
    val color = when (st.phase) {
        Phase.Connected -> StatusGreen
        Phase.WaitingRetry, Phase.NeedCertificate, Phase.AccountNeeded -> StatusAmber
        Phase.Connecting -> AccentBlue
        else -> StatusGrey
    }

    val heroBlock: @Composable (Dp) -> Unit = { orbW ->
        val who = listOfNotNull(st.groupName, st.accountName).joinToString(" · ")
        ConnectHero(
            modifier = Modifier.staggerIn(0),
            orbWidth = orbW,
            phaseKey = st.phase.ordinal,
            color = color,
            lit = st.phase == Phase.Connected,
            wave = st.phase == Phase.Connecting || st.phase == Phase.WaitingRetry,
            title = st.title,
            subtitle = who,
            detail = st.detail,
            uptime = uptime,
            tappable = st.phase != Phase.Connected && st.phase != Phase.Connecting,
            onTap = {
                KeepAliveService.start(ctx)
                app.engine.connectNow()
                if (!wifiRadioOn(ctx)) openWifiPanel(ctx)
            },
        )

        StatCards(
            okCount = stats.ok, failedCount = stats.failed, history = history,
            okLabel = stringResource(R.string.stat_ok), failedLabel = stringResource(R.string.stat_failed),
            modifier = Modifier.staggerIn(1),
        )

    }
    val detailsBlock: @Composable () -> Unit = {
        Panel(Modifier.staggerIn(2)) {
            InfoRow(stringResource(R.string.conn_network), st.groupName ?: "—")
            InfoRow(stringResource(R.string.conn_account), st.accountName ?: "—")
            if (st.phase == Phase.Connecting) {
                SkeletonRow(stringResource(R.string.conn_last_keepalive))
                SkeletonRow(stringResource(R.string.conn_next_check))
            } else {
                InfoRow(stringResource(R.string.conn_last_keepalive), formatTime(st.lastKeepalive))
                InfoRow(stringResource(R.string.conn_next_check), formatTime(st.nextCheck))
            }
            InfoRow(stringResource(R.string.conn_net_events), stats.netEvents.toString())
            if (stats.late > 0) {
                InfoRow(
                    stringResource(R.string.conn_late),
                    stringResource(R.string.conn_late_value, stats.late, stats.maxLateSec),
                )
            }
        }

        val rejected = appData.groups.flatMap { g -> g.accounts.filter { it.enabled && it.passwordRejected } }
        if (rejected.isNotEmpty()) {
            Panel(Modifier.staggerIn(2)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = StatusRed, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.conn_badpw_title), style = MaterialTheme.typography.titleSmall, color = StatusRed)
                }
                Text(
                    stringResource(R.string.conn_badpw_body, rejected.joinToString(", ") { it.name }),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { goToTab(1) }) { Text(stringResource(R.string.conn_badpw_open)) }
            }
        }

        inUse?.let { (g, acc) ->
            if (g.usageUrl.isNotBlank()) {
                // Refresh once when the tab opens with old numbers (only while the app is on screen).
                LaunchedEffect(acc.id) {
                    val age = System.currentTimeMillis() - (acc.usage?.fetchedAt ?: 0L)
                    if (age > 30 * 60_000L) app.engine.refreshUsage(g.id, acc.id)
                }
                Panel(Modifier.staggerIn(2)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.usage_title, acc.name),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { app.engine.refreshUsage(g.id, acc.id) },
                            enabled = acc.id !in usageBusy,
                        ) { Text(stringResource(R.string.usage_refresh_short)) }
                    }
                    UsageBlock(
                        usage = acc.usage,
                        loading = acc.id in usageBusy,
                        error = usageErrors[acc.id],
                        onRefresh = {},
                    )
                }
            }
        }

        st.pendingCert?.let { prompt ->
            CertificateCard(prompt) { app.engine.approveCertificate(prompt) }
        }

        Box(Modifier.staggerIn(3)) { SetupChecklist(app, goToTab) }

        val tick = rememberTick()
        val connectSrc = remember { MutableInteractionSource() }
        val pauseSrc = remember { MutableInteractionSource() }
        Row(Modifier.padding(top = 4.dp).staggerIn(4), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    tick()
                    KeepAliveService.start(ctx)
                    app.engine.connectNow()
                    // Wi-Fi is off: bring up the system switch so one tap is enough to join campus Wi-Fi.
                    if (!wifiRadioOn(ctx)) openWifiPanel(ctx)
                },
                interactionSource = connectSrc,
                modifier = Modifier.weight(1f).height(52.dp).pressScale(connectSrc),
                shape = RoundedCornerShape(26.dp),
            ) { Text(stringResource(R.string.conn_connect)) }
            OutlinedButton(
                onClick = {
                    tick()
                    app.engine.pauseAndSignOut()
                },
                interactionSource = pauseSrc,
                modifier = Modifier.weight(1f).height(52.dp).pressScale(pauseSrc),
                shape = RoundedCornerShape(26.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = if (st.phase == Phase.Connected || st.phase == Phase.Connecting || st.phase == Phase.WaitingRetry) 0.6f else 0.25f)),
            ) { Text(stringResource(R.string.conn_pause), modifier = Modifier.alpha(if (st.phase == Phase.Connected || st.phase == Phase.Connecting || st.phase == Phase.WaitingRetry) 1f else 0.55f)) }
        }
    }

    // One layout per screen shape: phone portrait keeps the emblem fixed with the details scrolling under it;
    // tablets and landscape put the two side by side; very short screens fall back to one scrolling column.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val boxW = this.maxWidth
        val boxH = this.maxHeight
        val wide = boxW >= 600.dp || boxW > boxH * 1.15f
        val short = boxH < 560.dp
        val gap = Arrangement.spacedBy(12.dp)
        when {
            wide -> Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = LocalBarPad.current),
                    verticalArrangement = gap,
                ) { heroBlock(minOf(boxW * 0.36f, boxH * 0.55f * 1.3f).coerceIn(160.dp, 340.dp)) }
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = LocalBarPad.current),
                    verticalArrangement = gap,
                ) { detailsBlock() }
            }
            short -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = LocalBarPad.current),
                verticalArrangement = gap,
            ) {
                heroBlock(200.dp)
                detailsBlock()
            }
            else -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(top = 16.dp), verticalArrangement = gap) {
                heroBlock(minOf(boxW * 0.72f, boxH * 0.30f * 1.3f).coerceIn(160.dp, 300.dp))
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = LocalBarPad.current),
                    verticalArrangement = gap,
                ) { detailsBlock() }
            }
        }
    }
}

@Composable
internal fun CertificateCard(p: CertPrompt, onTrust: () -> Unit) {
    Panel {
        Text(
            stringResource(if (p.changed) R.string.cert_changed_title else R.string.cert_review_title),
            style = MaterialTheme.typography.titleMedium,
            color = StatusAmber,
        )
        Text(
            stringResource(R.string.cert_body),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        InfoRow(stringResource(R.string.cert_network), p.groupName)
        Text(p.url, style = MaterialTheme.typography.bodySmall)
        Text(
            stringResource(R.string.cert_sha256),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(p.fingerprint, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        if (p.subject.isNotBlank()) {
            Text(p.subject, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(onClick = onTrust, modifier = Modifier.padding(top = 6.dp)) {
            Text(stringResource(R.string.cert_trust))
        }
    }
}

/**
 * The Wi-Fi emblem is the connect button. Dim and grey when not connected, a wave of light runs up the arcs while
 * connecting, and it glows and breathes once connected. Nothing is drawn inside a card: it sits straight on the screen.
 */
@Composable
private fun ConnectHero(
    modifier: Modifier,
    orbWidth: Dp,
    phaseKey: Int,
    color: Color,
    lit: Boolean,
    wave: Boolean,
    title: String,
    subtitle: String,
    detail: String,
    uptime: String?,
    tappable: Boolean,
    onTap: () -> Unit,
) {
    val tapSrc = remember { MutableInteractionSource() }
    val c by animateColorAsState(color, tween(450), label = "heroColor")
    val pop = remember { Animatable(1f) }
    LaunchedEffect(phaseKey) {
        pop.snapTo(0.9f)
        pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AnimatedContent(
                targetState = title,
                transitionSpec = {
                    (slideInVertically(tween(260)) { it / 3 } + fadeIn(tween(220, delayMillis = 60))) togetherWith
                        (slideOutVertically(tween(160)) { -it / 3 } + fadeOut(tween(110)))
                },
                label = "heroTitle",
            ) { tx -> Text(tx, style = MaterialTheme.typography.headlineLarge) }
            if (subtitle.isNotEmpty()) {
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(12.dp))
        WifiOrb(
            color = c, lit = lit, wave = wave,
            modifier = Modifier
                .size(width = orbWidth, height = orbWidth * (200f / 260f))
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .pressScale(tapSrc, 0.94f)
                .clickable(interactionSource = tapSrc, indication = null, enabled = tappable, onClick = onTap),
        )
        Spacer(Modifier.height(6.dp))
        if (uptime != null) {
            Text(uptime, style = MaterialTheme.typography.titleLarge, color = c, fontFamily = FontFamily.Monospace)
        } else if (tappable) {
            Text(
                stringResource(R.string.tap_to_connect),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        if (detail.isNotEmpty()) {
            Text(
                detail,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Three arcs and a dot, drawn by hand so the glow, the metallic fade and the running wave are all one shape. */
@Composable
private fun WifiOrb(color: Color, lit: Boolean, wave: Boolean, modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "orb")
    val phase by t.animateFloat(0f, 4f, infiniteRepeatable(tween(1500, easing = androidx.compose.animation.core.LinearEasing)), label = "wave")
    val breath by t.animateFloat(0.55f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "breath")
    val light = androidx.compose.ui.graphics.lerp(color, Color.White, 0.4f)
    Canvas(modifier) {
        val w = size.width
        val cx = w / 2f
        val cy = size.height * 0.80f
        val stroke = w * 0.085f
        val radii = floatArrayOf(w * 0.20f, w * 0.40f, w * 0.60f)
        val arcStyle = { width: Float -> androidx.compose.ui.graphics.drawscope.Stroke(width, cap = androidx.compose.ui.graphics.StrokeCap.Round) }
        if (lit) {
            // Soft halo behind the emblem.
            drawCircle(
                Brush.radialGradient(listOf(color.copy(alpha = 0.30f * breath), Color.Transparent), Offset(cx, cy - radii[1]), w * 0.55f),
                w * 0.55f, Offset(cx, cy - radii[1]),
            )
            for (k in 1..3) for (i in 0..2) {
                drawArc(
                    color.copy(alpha = 0.10f * breath), 225f, 90f, false,
                    Offset(cx - radii[i], cy - radii[i]), androidx.compose.ui.geometry.Size(radii[i] * 2, radii[i] * 2),
                    style = arcStyle(stroke * (1f + 0.55f * k)),
                )
            }
        }
        val brush = Brush.verticalGradient(listOf(light, color), startY = cy - radii[2], endY = cy)
        for (i in 0..2) {
            val a = when {
                wave -> {
                    val d = (phase - i).let { if (it < 0f) it + 4f else it }
                    ((1f - d / 1.5f).coerceIn(0f, 1f) * 0.75f + 0.25f)
                }
                lit -> 1f
                else -> 0.35f
            }
            drawArc(
                brush, 225f, 90f, false, Offset(cx - radii[i], cy - radii[i]),
                androidx.compose.ui.geometry.Size(radii[i] * 2, radii[i] * 2), alpha = a, style = arcStyle(stroke),
            )
        }
        drawCircle(brush, w * 0.07f, Offset(cx, cy), alpha = if (lit || wave) 1f else 0.5f)
    }
}

@Composable
private fun SkeletonRow(label: String) {
    val t = rememberInfiniteTransition(label = "skel")
    val a by t.animateFloat(0.25f, 0.6f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "skelAlpha")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Box(
            Modifier.size(width = 90.dp, height = 12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = a * 0.4f)),
        )
    }
}
