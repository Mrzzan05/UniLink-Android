package ir.unilink.android.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.unilink.android.R
import ir.unilink.android.UniLinkApp

private class SetupStep(
    val title: String,
    val hint: String,
    val done: Boolean,
    val actionLabel: String? = null,
    val action: (() -> Unit)? = null,
)

/**
 * Compact Noir first-run checklist. Disappears automatically once all setup requirements are met.
 * Also fixes Location re-registration and permanently-denied fallback to App Settings.
 */
@Composable
fun SetupChecklist(app: UniLinkApp, goToTab: (Int) -> Unit) {
    val ctx = LocalContext.current
    val c = Noir.colors
    val data by app.store.data.collectAsState()
    val resumeTick = rememberResumeTick()
    var refresh by remember { mutableIntStateOf(0) }

    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            app.engine.onLocationGranted()
        } else if (!locationGranted(ctx)) {
            openAppSettings(ctx)
        }
        refresh++
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted || !notificationsEnabled(ctx)) openNotificationSettings(ctx)
        refresh++
    }

    val tAccount = stringResource(R.string.setup_account_title)
    val hAccount = stringResource(R.string.setup_account_hint)
    val bAccount = stringResource(R.string.setup_open_accounts)
    val tLoc = stringResource(R.string.setup_location_title)
    val hLoc = stringResource(R.string.setup_location_hint)
    val tNotif = stringResource(R.string.setup_notif_title)
    val hNotif = stringResource(R.string.setup_notif_hint)
    val tBatt = stringResource(R.string.setup_battery_title)
    val hBatt = stringResource(R.string.setup_battery_hint)
    val tCert = stringResource(R.string.setup_cert_title)
    val hCert = stringResource(R.string.setup_cert_hint)
    val allow = stringResource(R.string.common_allow)

    val steps = remember(resumeTick, refresh, data) {
        listOf(
            SetupStep(
                tAccount, hAccount,
                data.groups.any { g -> g.accounts.isNotEmpty() },
                bAccount,
            ) { goToTab(1) },
            SetupStep(
                tLoc, hLoc,
                locationGranted(ctx),
                allow,
            ) { locLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
            SetupStep(
                tNotif, hNotif,
                notificationsEnabled(ctx),
                allow,
            ) {
                if (Build.VERSION.SDK_INT >= 33 &&
                    androidx.core.content.ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                else openNotificationSettings(ctx)
            },
            SetupStep(
                tBatt, hBatt,
                batteryUnrestricted(ctx),
                allow,
            ) { requestBatteryUnrestricted(ctx) },
            SetupStep(
                tCert, hCert,
                data.groups.any { it.pins.isNotEmpty() },
            ),
        )
    }

    if (steps.all { it.done }) return
    val doneCount = steps.count { it.done }

    NoirCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.setup_title, doneCount, steps.size), style = NoirType.section(15.sp), color = c.text)
            Text(
                "$doneCount/${steps.size}",
                style = NoirType.mono(12.sp, FontWeight.SemiBold),
                color = c.accent,
            )
        }
        // Thin Noir progress rail
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(NoirPillShape)
                .background(c.raised3),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(doneCount.toFloat() / steps.size.coerceAtLeast(1))
                    .height(4.dp)
                    .clip(NoirPillShape)
                    .background(c.accent),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 4.dp)) {
            steps.forEach { s ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (s.done) c.accent.copy(alpha = 0.18f) else c.raised2)
                            .border(1.dp, if (s.done) c.accent else c.line2, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (s.done) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = c.accent, modifier = Modifier.size(13.dp))
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            s.title,
                            style = NoirType.label(14.sp, if (s.done) FontWeight.Medium else FontWeight.SemiBold),
                            color = if (s.done) c.text2 else c.text,
                        )
                        if (!s.done) {
                            Text(s.hint, style = NoirType.caption(12.sp), color = c.text2)
                        }
                    }
                    if (!s.done && s.action != null && s.actionLabel != null) {
                        NoirSecondaryButton(text = s.actionLabel, onClick = s.action, height = 36.dp)
                    }
                }
            }
        }
    }
}
