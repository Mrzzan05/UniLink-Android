package ir.unilink.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.unilink.android.Account
import ir.unilink.android.CertPrompt
import ir.unilink.android.EngineStatus
import ir.unilink.android.KeepAliveService
import ir.unilink.android.NetworkGroup
import ir.unilink.android.Phase
import ir.unilink.android.R
import ir.unilink.android.UniLinkApp
import ir.unilink.android.formatMb
import ir.unilink.android.isUsable

@Composable
fun ConnectionScreen(
    app: UniLinkApp,
    uptime: String?,
    goToTab: (Int) -> Unit,
    onOpenSwitcher: () -> Unit,
    onOpenNetworks: () -> Unit,
) {
    val st by app.engine.status.collectAsState()
    val stats by app.engine.stats.collectAsState()
    val history by app.engine.history.collectAsState()
    val appData by app.store.data.collectAsState()
    val usageBusy by app.engine.usageBusy.collectAsState()
    val usageErrors by app.engine.usageErrors.collectAsState()
    val usageCert by app.engine.usageCert.collectAsState()

    val ctx = LocalContext.current
    val resumeTick = rememberResumeTick()
    val wifiOn = remember(resumeTick, st.phase, st.currentSsid) { wifiRadioOn(ctx) }
    val c = Noir.colors
    val prefs = Noir.prefs
    val h = rememberNoirHaptics()

    // Trigger subtle confirm / reject haptics on live state transitions.
    var prevPhase by remember { mutableStateOf(st.phase) }
    LaunchedEffect(st.phase) {
        if (st.phase == Phase.Connected && prevPhase == Phase.Connecting) {
            h.confirm()
        } else if ((st.phase == Phase.AccountNeeded || st.phase == Phase.NeedCertificate) && prevPhase == Phase.Connecting) {
            h.reject()
        }
        prevPhase = st.phase
    }

    // Resolve the active account, or fall back to the default usable account so the student can
    // inspect data remaining and switch accounts even before connecting.
    val activePair: Pair<NetworkGroup, Account>? = remember(appData, st.accountId, st.groupId) {
        appData.groups.firstNotNullOfOrNull { g ->
            g.accounts.firstOrNull { it.id == st.accountId }?.let { g to it }
        } ?: run {
            val g = appData.groups.firstOrNull { it.id == st.groupId } ?: appData.groups.firstOrNull()
            val acc = g?.accounts?.firstOrNull { it.isUsable(g, System.currentTimeMillis()) }
                ?: g?.accounts?.firstOrNull()
            if (g != null && acc != null) g to acc else null
        }
    }

    // Auto-refresh usage once per 30 minutes when viewing the active account.
    LaunchedEffect(activePair?.second?.id) {
        val pair = activePair ?: return@LaunchedEffect
        if (pair.first.usageUrl.isNotBlank()) {
            val age = System.currentTimeMillis() - (pair.second.usage?.fetchedAt ?: 0L)
            if (age > 30 * 60_000L) app.engine.refreshUsage(pair.first.id, pair.second.id, force = false)
        }
    }

    val statusColor by animateColorAsState(
        when (st.phase) {
            Phase.Connected -> c.accent
            Phase.Connecting -> c.info
            Phase.WaitingRetry, Phase.NeedCertificate, Phase.AccountNeeded -> c.warn
            else -> c.idle
        },
        tween(380),
        label = "deckColor",
    )

    val onConnect: () -> Unit = {
        KeepAliveService.start(ctx)
        app.engine.connectNow()
        if (!wifiRadioOn(ctx)) openWifiPanel(ctx)
    }
    val onPause: () -> Unit = {
        app.engine.pauseAndSignOut()
    }

    val heroSection: @Composable () -> Unit = {
        DeckTopBar(
            status = st,
            defaultNetwork = appData.groups.firstOrNull()?.ssids?.firstOrNull() ?: appData.groups.firstOrNull()?.name,
            onOpenNetworks = onOpenNetworks,
        )

        Spacer(Modifier.height(4.dp))

        // Editorial Noir status stage: Split-Flap (English) / Kinetic Headline (Persian) + real Odometer
        StatusStage(
            status = st,
            statusColor = statusColor,
            uptime = uptime,
            modifier = Modifier.staggerIn(0),
        )

        // Primary Noir Connect Control (Morphing Pill / Orbital Ring / Slide)
        NoirConnectControl(
            phase = st.phase,
            style = prefs.connectStyle,
            onConnect = onConnect,
            onPause = onPause,
            modifier = Modifier.padding(top = 6.dp).staggerIn(1),
        )
    }

    val cardsSection: @Composable () -> Unit = {
        // 1) Wi-Fi Off alert (restored!)
        if (!wifiOn && st.phase != Phase.Connected) {
            AlertBannerCard(
                title = stringResource(R.string.conn_wifi_off_title),
                body = stringResource(R.string.conn_wifi_off_body),
                tone = c.warn,
                icon = NoirIcons.WifiOff,
                actionText = stringResource(R.string.conn_wifi_on),
                onAction = { openWifiPanel(ctx) },
            )
        }

        // 2) VPN Blocking alert with expandable Split-Tunneling steps
        if (st.vpnBlocked) {
            VpnBlockedCard()
        }

        // 3) Portal Certificate Review Card
        st.pendingCert?.let { prompt ->
            CertificateCard(
                p = prompt,
                titleOverride = null,
                onTrust = { app.engine.approveCertificate(prompt) },
            )
        }

        // 4) Usage Portal Certificate Review Card (fixes missing cert approval on Connection tab!)
        usageCert?.let { prompt ->
            CertificateCard(
                p = prompt,
                titleOverride = stringResource(R.string.noir_usage_cert_title),
                onTrust = { app.engine.approveUsageCertificate(prompt) },
            )
        }

        // 5) Rejected passwords warning card
        val rejected = appData.groups.flatMap { g -> g.accounts.filter { it.enabled && it.passwordRejected } }
        if (rejected.isNotEmpty()) {
            AlertBannerCard(
                title = stringResource(R.string.conn_badpw_title),
                body = stringResource(R.string.conn_badpw_body, rejected.joinToString(", ") { it.name }),
                tone = c.bad,
                icon = Icons.Default.Warning,
                actionText = stringResource(R.string.conn_badpw_open),
                onAction = { goToTab(1) },
            )
        }

        // 6) Active Account + Remaining Data Hero Card (with 1-tap Switcher & Refresh!)
        if (activePair != null) {
            val (group, acc) = activePair
            val isLive = st.phase == Phase.Connected && st.accountId == acc.id
            ActiveAccountHeroCard(
                group = group,
                account = acc,
                isLive = isLive,
                loading = acc.id in usageBusy,
                error = usageErrors[acc.id],
                hasMultiple = appData.groups.sumOf { it.accounts.size } > 1,
                onSwitch = onOpenSwitcher,
                onRefresh = { app.engine.refreshUsage(group.id, acc.id, force = true) },
                modifier = Modifier.staggerIn(2),
            )
        } else {
            // Friendly empty-state CTA when no account is added yet
            NoirCard(onClick = { goToTab(1) }, borderColor = c.line2, modifier = Modifier.staggerIn(2)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).background(c.accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.noir_add_account_cta), style = NoirType.section(15.sp), color = c.text)
                        Text(stringResource(R.string.noir_add_account_sub), style = NoirType.caption(12.sp), color = c.text2)
                    }
                }
            }
        }

        // 7) First-run Setup Checklist (hides itself once ready)
        Box(Modifier.staggerIn(3)) { SetupChecklist(app, goToTab) }

        // 8) Compact Telemetry + Expandable Technical Details
        TelemetrySection(
            status = st,
            okCount = stats.ok,
            failedCount = stats.failed,
            lateCount = stats.late,
            maxLateSec = stats.maxLateSec,
            netEvents = stats.netEvents,
            history = history,
            modifier = Modifier.staggerIn(4),
        )
    }

    // Responsive layout: single scroll deck on phones, balanced two-column command deck on tablets/landscape.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 620.dp || maxWidth > maxHeight * 1.15f
        val barPad = LocalBarPad.current
        if (wide) {
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = barPad),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) { heroSection() }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = barPad),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) { cardsSection() }
            }
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(top = 12.dp, bottom = barPad),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    heroSection()
                    cardsSection()
                }
            }
        }
    }
}

@Composable
private fun DeckTopBar(
    status: EngineStatus,
    defaultNetwork: String?,
    onOpenNetworks: () -> Unit,
) {
    val c = Noir.colors
    val h = rememberNoirHaptics()
    val src = remember { MutableInteractionSource() }
    val chipText = status.currentSsid ?: status.groupName ?: defaultNetwork ?: "UniLink"
    val live = status.phase == Phase.Connected
    val dotColor = when (status.phase) {
        Phase.Connected -> c.accent
        Phase.Connecting -> c.info
        Phase.WaitingRetry, Phase.NeedCertificate, Phase.AccountNeeded -> c.warn
        else -> c.idle
    }

    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(c.raised2)
                    .border(1.dp, c.line2, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(NoirIcons.Wifi, contentDescription = null, tint = if (live) c.accent else c.text, modifier = Modifier.size(16.dp))
            }
            Text("UniLink", style = NoirType.section(17.sp), color = c.text)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (status.vpnUp) {
                Tag(
                    text = stringResource(R.string.noir_vpn_active),
                    color = if (status.vpnBlocked) c.bad else c.info,
                    leadingDot = true,
                )
            }
            Row(
                Modifier
                    .pressScale(src, 0.95f)
                    .clip(NoirPillShape)
                    .background(c.raised)
                    .border(1.dp, c.line2, NoirPillShape)
                    .clickable(interactionSource = src, indication = null, role = Role.Button) {
                        h.tick()
                        onOpenNetworks()
                    }
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NoirLiveDot(color = dotColor, pulsing = status.phase == Phase.Connecting, size = 6.dp)
                Text(chipText, style = NoirType.mono(11.sp, FontWeight.SemiBold), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(NoirIcons.Router, contentDescription = null, tint = c.text2, modifier = Modifier.size(13.dp))
            }
        }
    }
}

@Composable
private fun StatusStage(
    status: EngineStatus,
    statusColor: Color,
    uptime: String?,
    modifier: Modifier = Modifier,
) {
    val c = Noir.colors
    val isRtl = Noir.isRtl

    val boardCode = remember(status.phase, status.currentSsid) {
        val net = status.currentSsid?.uppercase()?.take(4) ?: "CAMP"
        when (status.phase) {
            Phase.Connected -> "$net ONLINE"
            Phase.Connecting -> "CONNECTING"
            Phase.WaitingRetry -> "RETRYING"
            Phase.NeedCertificate -> "CERT CHECK"
            Phase.AccountNeeded -> "NO ACCOUNT"
            Phase.Paused -> "PAUSED"
            Phase.WaitingWifi -> "NO WIFI"
            Phase.Stopped -> "OFFLINE"
        }
    }

    Column(
        modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Mechanical Split-Flap board (always crisp LTR ASCII status readout, signature Noir centerpiece!)
        NoirSplitFlap(
            code = boardCode,
            tone = if (status.phase == Phase.Connected) c.accent else c.text,
            modifier = Modifier.padding(horizontal = 2.dp),
        )

        // Native language kinetic title (gives Persian first-class Vazirmatn editorial presence)
        if (isRtl) {
            AnimatedContent(
                targetState = status.title,
                transitionSpec = {
                    (slideInVertically(tween(240)) { it / 3 } + fadeIn(tween(200))) togetherWith
                        (slideOutVertically(tween(150)) { -it / 3 } + fadeOut(tween(110)))
                },
                label = "faStatusTitle",
            ) { tx ->
                Text(tx, style = NoirType.hero(26.sp), color = c.text, textAlign = TextAlign.Center)
            }
        }

        // Live rolling uptime odometer when connected, or calm state detail when disconnected
        if (uptime != null) {
            Row(
                Modifier
                    .clip(NoirPillShape)
                    .background(c.raised)
                    .border(1.dp, statusColor.copy(alpha = 0.35f), NoirPillShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NoirLiveDot(color = statusColor, pulsing = true, size = 6.dp)
                NoirOdometer(
                    text = uptime,
                    style = NoirType.mono(16.sp, FontWeight.SemiBold),
                    color = statusColor,
                )
            }
        } else if (status.detail.isNotBlank()) {
            Text(
                text = status.detail,
                style = NoirType.body(13.sp),
                color = c.text2,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

@Composable
private fun ActiveAccountHeroCard(
    group: NetworkGroup,
    account: Account,
    isLive: Boolean,
    loading: Boolean,
    error: String?,
    hasMultiple: Boolean,
    onSwitch: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Noir.colors
    val h = rememberNoirHaptics()
    val borderColor = if (isLive) c.accent.copy(alpha = 0.42f) else c.line

    NoirCard(
        modifier = modifier,
        borderColor = borderColor,
        onClick = {
            h.tick()
            onSwitch()
        },
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Monogram avatar with active accent ring
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (isLive) c.accent.copy(alpha = 0.16f) else c.raised2)
                    .border(1.5.dp, if (isLive) c.accent else c.line2, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    account.name.trim().take(2).uppercase().ifEmpty { "?" },
                    style = NoirType.mono(14.sp, FontWeight.Bold),
                    color = if (isLive) c.accent else c.text,
                )
            }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        NoirType.caps(stringResource(R.string.noir_active_account)),
                        style = NoirType.eyebrow(10.sp),
                        color = if (isLive) c.accent else c.text3,
                    )
                    if (hasMultiple) {
                        Text("· ${stringResource(R.string.noir_switch_hint)}", style = NoirType.caption(10.sp), color = c.text3)
                    }
                }
                Text(
                    account.name,
                    style = NoirType.section(16.sp),
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (group.usageUrl.isNotBlank()) {
                IconButton(
                    onClick = {
                        h.tick()
                        onRefresh()
                    },
                    enabled = !loading,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(c.raised2)
                        .border(1.dp, c.line, CircleShape),
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.usage_refresh_short),
                        tint = if (loading) c.text3 else c.text,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(c.raised2)
                    .border(1.dp, c.line, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(NoirIcons.Swap, contentDescription = stringResource(R.string.sw_title), tint = c.text2, modifier = Modifier.size(18.dp))
            }
        }

        if (group.usageUrl.isNotBlank()) {
            UsageBlock(
                usage = account.usage,
                loading = loading,
                error = error,
                onRefresh = null, // handled by the top icon button cleanly
            )
        }
    }
}

@Composable
private fun AlertBannerCard(
    title: String,
    body: String,
    tone: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    actionText: String,
    onAction: () -> Unit,
) {
    val c = Noir.colors
    NoirCard(
        containerColor = lerp(c.raised, tone, if (c.dark) 0.10f else 0.07f),
        borderColor = tone.copy(alpha = 0.42f),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(20.dp))
            Text(title, style = NoirType.section(15.sp), color = tone)
        }
        Text(body, style = NoirType.body(13.sp), color = c.text2)
        NoirSecondaryButton(text = actionText, onClick = onAction, height = 40.dp)
    }
}

@Composable
private fun VpnBlockedCard() {
    val c = Noir.colors
    var expanded by rememberSaveable { mutableStateOf(false) }
    NoirCard(
        containerColor = lerp(c.raised, c.warn, if (c.dark) 0.09f else 0.06f),
        borderColor = c.warn.copy(alpha = 0.42f),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(NoirIcons.Shield, contentDescription = null, tint = c.warn, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.noir_vpn_blocked_title), style = NoirType.section(15.sp), color = c.warn)
        }
        Text(stringResource(R.string.noir_vpn_blocked_body), style = NoirType.body(13.sp), color = c.text2)
        AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(NoirSmallShape)
                    .background(c.raised2)
                    .border(1.dp, c.line, NoirSmallShape)
                    .padding(12.dp),
            ) {
                Text(stringResource(R.string.noir_vpn_steps), style = NoirType.caption(12.sp), color = c.text)
            }
        }
        NoirSecondaryButton(
            text = stringResource(if (expanded) R.string.noir_details_hide else R.string.noir_details_show),
            onClick = { expanded = !expanded },
            height = 38.dp,
        )
    }
}

@Composable
private fun TelemetrySection(
    status: EngineStatus,
    okCount: Int,
    failedCount: Int,
    lateCount: Int,
    maxLateSec: Long,
    netEvents: Int,
    history: List<Boolean>,
    modifier: Modifier = Modifier,
) {
    val c = Noir.colors
    var expanded by rememberSaveable { mutableStateOf(false) }
    val countdown = rememberCountdown(status.nextCheck)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(NoirType.caps(stringResource(R.string.noir_telemetry)), style = NoirType.eyebrow(), color = c.text3)
            Row(
                Modifier
                    .clip(NoirPillShape)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(if (expanded) R.string.noir_details_hide else R.string.noir_details_show),
                    style = NoirType.caption(11.sp, FontWeight.SemiBold),
                    color = c.text2,
                )
                Icon(NoirIcons.ChevronDown, contentDescription = null, tint = c.text2, modifier = Modifier.size(16.dp))
            }
        }

        StatCards(
            okCount = okCount,
            failedCount = failedCount,
            history = history,
            okLabel = stringResource(R.string.stat_ok),
            failedLabel = stringResource(R.string.stat_failed),
        )

        AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            NoirCard {
                InfoRow(stringResource(R.string.conn_network), status.groupName ?: "—")
                InfoRow(stringResource(R.string.conn_account), status.accountName ?: "—")
                InfoRow(stringResource(R.string.conn_last_keepalive), formatTime(status.lastKeepalive), mono = true)
                InfoRow(
                    stringResource(R.string.conn_next_check),
                    if (status.nextCheck > 0L) "${formatTime(status.nextCheck)} ($countdown)" else "—",
                    mono = true,
                )
                InfoRow(stringResource(R.string.conn_net_events), netEvents.toString(), mono = true)
                if (lateCount > 0) {
                    InfoRow(
                        stringResource(R.string.conn_late),
                        stringResource(R.string.conn_late_value, lateCount, maxLateSec),
                        valueColor = c.warn,
                    )
                }
            }
        }
    }
}

@Composable
internal fun CertificateCard(
    p: CertPrompt,
    titleOverride: String? = null,
    onTrust: () -> Unit,
) {
    val c = Noir.colors
    val ctx = LocalContext.current
    val copiedMsg = stringResource(R.string.noir_cert_copied)

    NoirCard(
        containerColor = lerp(c.raised, c.warn, if (c.dark) 0.08f else 0.05f),
        borderColor = c.warn.copy(alpha = 0.50f),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(NoirIcons.Shield, contentDescription = null, tint = c.warn, modifier = Modifier.size(22.dp))
            Text(
                titleOverride ?: stringResource(if (p.changed) R.string.cert_changed_title else R.string.cert_review_title),
                style = NoirType.section(16.sp),
                color = c.warn,
            )
        }
        Text(stringResource(R.string.cert_body), style = NoirType.body(13.sp), color = c.text2)
        InfoRow(stringResource(R.string.cert_network), p.groupName)
        Text(p.url, style = NoirType.mono(12.sp), color = c.text2)

        Box(
            Modifier
                .fillMaxWidth()
                .clip(NoirSmallShape)
                .background(c.raised2)
                .border(1.dp, c.line2, NoirSmallShape)
                .padding(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(NoirType.caps(stringResource(R.string.cert_sha256)), style = NoirType.eyebrow(10.sp), color = c.text3)
                Text(p.fingerprint, style = NoirType.mono(11.5.sp, FontWeight.SemiBold), color = c.text)
            }
        }
        if (p.subject.isNotBlank()) {
            Text(p.subject, style = NoirType.caption(11.sp), color = c.text3)
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NoirPrimaryButton(
                text = stringResource(R.string.cert_trust),
                onClick = onTrust,
                accent = true,
                modifier = Modifier.weight(1f),
                height = 44.dp,
            )
            NoirSecondaryButton(
                text = stringResource(R.string.noir_cert_copy),
                onClick = {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("SHA-256", p.fingerprint))
                    Toast.makeText(ctx, copiedMsg, Toast.LENGTH_SHORT).show()
                },
                icon = NoirIcons.Copy,
                height = 44.dp,
            )
        }
    }
}
