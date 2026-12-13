package ir.unilink.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.unilink.android.Account
import ir.unilink.android.KeepAliveService
import ir.unilink.android.R
import ir.unilink.android.UniLinkApp
import ir.unilink.android.formatMb

/**
 * Quick account switcher, opened by holding the Accounts tab (like switching accounts in Telegram or Instagram).
 * It grows out of the tab bar; tapping an account signs out of the current one and signs in with it.
 */
@Composable
fun AccountSwitcher(
    app: UniLinkApp,
    visible: Boolean,
    bottomPad: Dp,
    onDismiss: () -> Unit,
    onSwitched: () -> Unit,
    onManage: () -> Unit,
) {
    val data by app.store.data.collectAsState()
    val status by app.engine.status.collectAsState()
    val ctx = LocalContext.current
    val tick = rememberTick()
    BackHandler(enabled = visible) { onDismiss() }

    AnimatedVisibility(visible, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        )
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        val origin = TransformOrigin(0.3f, 1f)
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(140)) +
                scaleIn(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.78f, transformOrigin = origin) +
                slideInVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { it / 6 },
            exit = fadeOut(tween(110)) + scaleOut(tween(140), targetScale = 0.88f, transformOrigin = origin),
        ) {
            GlassSurface(
                Modifier.padding(horizontal = 12.dp).padding(bottom = bottomPad).widthIn(max = 520.dp).fillMaxWidth(),
                strong = true,
                shape = RoundedCornerShape(28.dp),
                liquid = true,
            ) {
                Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.sw_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                    val groups = data.groups.filter { it.accounts.isNotEmpty() }
                    if (groups.isEmpty()) {
                        Text(
                            stringResource(R.string.sw_empty),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                        groups.forEach { g ->
                            if (groups.size > 1) {
                                Text(
                                    g.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                                )
                            }
                            g.accounts.forEach { acc ->
                                val inUse = status.accountId == acc.id
                                val note = unusableNote(acc)
                                SwitchRow(acc, inUse, note) {
                                    tick()
                                    if (!inUse && note == null) {
                                        KeepAliveService.start(ctx)
                                        app.engine.useAccount(g.id, acc.id)
                                        onSwitched()
                                    } else {
                                        onDismiss()
                                    }
                                }
                            }
                        }
                    }
                    TextButton(onClick = onManage, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text(stringResource(R.string.sw_manage))
                    }
                }
            }
        }
    }
}

@Composable
private fun unusableNote(a: Account): String? = when {
    !a.enabled -> stringResource(R.string.sw_disabled)
    a.passwordRejected -> stringResource(R.string.sw_rejected)
    a.usage?.remainingMb?.let { it <= 0.0 } == true -> stringResource(R.string.sw_no_data)
    else -> null
}

@Composable
private fun SwitchRow(acc: Account, inUse: Boolean, note: String?, onClick: () -> Unit) {
    val usage = acc.usage
    val bar = usage?.fraction
    val barColor = when {
        bar == null -> MaterialTheme.colorScheme.primary
        bar < 0.7f -> StatusGreen
        bar < 0.9f -> StatusAmber
        else -> StatusRed
    }
    Row(
        Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .alpha(if (note != null) 0.5f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = if (inUse) 0.35f else 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(acc.name.trim().take(2).uppercase(), fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(acc.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
            val sub = note ?: when {
                usage == null -> stringResource(R.string.sw_no_usage)
                usage.allottedMb != null && usage.remainingMb != null ->
                    stringResource(R.string.usage_left, formatMb(usage.remainingMb), formatMb(usage.allottedMb))
                else -> stringResource(R.string.usage_unlimited, formatMb(usage.usedMb))
            }
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (bar != null) {
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))) {
                    Box(Modifier.fillMaxWidth(bar).height(4.dp).clip(RoundedCornerShape(2.dp)).background(barColor))
                }
            }
        }
        if (inUse) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Default.Check, contentDescription = null, tint = StatusGreen, modifier = Modifier.size(22.dp))
        }
    }
}
