package ir.unilink.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.unilink.android.Account
import ir.unilink.android.KeepAliveService
import ir.unilink.android.NetworkGroup
import ir.unilink.android.Phase
import ir.unilink.android.R
import ir.unilink.android.UniLinkApp
import ir.unilink.android.formatMb
import ir.unilink.android.isExhaustedNow

/**
 * Noir quick account switcher bottom sheet (accessible from the Active Account hero card on
 * Connection AND by holding the Accounts tab in the dock).
 *
 * Fixes:
 * - Uses [ir.unilink.android.UsageInfo.remainingFraction] so the bar correctly shrinks as data is used.
 * - Checks [Account.isExhaustedNow] so quota-blocked accounts are properly dimmed even without a fresh usage check.
 */
@Composable
fun AccountSwitcherSheet(
    app: UniLinkApp,
    onDismiss: () -> Unit,
    onSwitched: () -> Unit,
    onManage: () -> Unit,
) {
    val data by app.store.data.collectAsState()
    val status by app.engine.status.collectAsState()
    val ctx = LocalContext.current
    val h = rememberNoirHaptics()
    val c = Noir.colors
    val now = System.currentTimeMillis()

    NoirBottomSheet(onDismiss = onDismiss) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.sw_title), style = NoirType.title(20.sp), color = c.text)
            NoirSecondaryButton(
                text = stringResource(R.string.sw_manage),
                onClick = onManage,
                height = 36.dp,
            )
        }

        val groups = data.groups.filter { it.accounts.isNotEmpty() }
        if (groups.isEmpty()) {
            Text(
                stringResource(R.string.sw_empty),
                style = NoirType.body(14.sp),
                color = c.text2,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                groups.forEach { g ->
                    if (groups.size > 1) {
                        SectionEyebrow(g.name)
                    }
                    g.accounts.forEach { acc ->
                        val inUse = status.phase == Phase.Connected && status.accountId == acc.id
                        val note = unusableNote(acc, g, now)
                        SwitchAccountRow(
                            acc = acc,
                            inUse = inUse,
                            note = note,
                            onClick = {
                                if (!inUse && note == null) {
                                    h.confirm()
                                    KeepAliveService.start(ctx)
                                    app.engine.useAccount(g.id, acc.id)
                                    if (!wifiRadioOn(ctx)) openWifiPanel(ctx)
                                    onSwitched()
                                } else {
                                    h.tick()
                                    onDismiss()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun unusableNote(a: Account, g: NetworkGroup, now: Long): String? = when {
    !a.enabled -> stringResource(R.string.sw_disabled)
    a.passwordRejected -> stringResource(R.string.sw_rejected)
    a.isExhaustedNow(g, now) -> stringResource(R.string.tag_quota_used)
    a.usage?.remainingMb?.let { it <= 0.0 } == true -> stringResource(R.string.sw_no_data)
    else -> null
}

@Composable
private fun SwitchAccountRow(acc: Account, inUse: Boolean, note: String?, onClick: () -> Unit) {
    val c = Noir.colors
    val usage = acc.usage
    val leftShare = usage?.remainingFraction
    val barColor = when {
        leftShare == null -> c.accent
        leftShare > 0.30f -> c.good
        leftShare > 0.10f -> c.warn
        else -> c.bad
    }
    val src = remember { MutableInteractionSource() }

    Row(
        Modifier
            .fillMaxWidth()
            .pressScale(src, 0.98f)
            .clip(NoirSmallShape)
            .background(if (inUse) c.raised2 else c.raised)
            .border(1.dp, if (inUse) c.accent.copy(alpha = 0.55f) else c.line, NoirSmallShape)
            .clickable(interactionSource = src, indication = null, onClick = onClick)
            .padding(14.dp)
            .alpha(if (note != null) 0.52f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (inUse) c.accent.copy(alpha = 0.18f) else c.raised3)
                .border(1.dp, if (inUse) c.accent else c.line2, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                acc.name.trim().take(2).uppercase().ifEmpty { "?" },
                style = NoirType.mono(13.sp, FontWeight.Bold),
                color = if (inUse) c.accent else c.text,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(acc.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = NoirType.label(14.sp, FontWeight.Bold), color = c.text)
            val sub = note ?: when {
                usage == null -> stringResource(R.string.sw_no_usage)
                usage.allottedMb != null && usage.remainingMb != null ->
                    stringResource(R.string.usage_left, formatMb(usage.remainingMb), formatMb(usage.allottedMb))
                else -> stringResource(R.string.usage_unlimited, formatMb(usage.usedMb))
            }
            Text(sub, style = NoirType.caption(12.sp), color = if (note != null) c.warn else c.text2)
            if (leftShare != null) {
                Box(Modifier.fillMaxWidth().height(5.dp).clip(NoirPillShape).background(c.raised3)) {
                    Box(Modifier.fillMaxWidth(leftShare).height(5.dp).clip(NoirPillShape).background(barColor))
                }
            }
        }
        if (inUse) {
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.size(26.dp).clip(CircleShape).background(c.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(16.dp))
            }
        }
    }
}
