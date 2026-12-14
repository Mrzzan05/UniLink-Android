package ir.unilink.android.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import ir.unilink.android.KeepAliveService
import ir.unilink.android.Lang
import ir.unilink.android.R
import ir.unilink.android.UniLinkApp

// ---------- Activity Console Screen ----------

private enum class LogFilter { All, Issues, Usage }

@Composable
fun ActivityScreen(app: UniLinkApp) {
    val log by app.engine.logLines.collectAsState()
    val ctx = LocalContext.current
    val c = Noir.colors
    val h = rememberNoirHaptics()

    var filter by rememberSaveable { mutableStateOf(LogFilter.All) }

    val subject = stringResource(R.string.act_share_subject)
    val chooser = stringResource(R.string.act_share_chooser)
    val copiedMsg = stringResource(R.string.noir_act_copied)

    val filtered = remember(log, filter) {
        val rev = log.asReversed()
        when (filter) {
            LogFilter.All -> rev
            LogFilter.Issues -> rev.filter { line ->
                val l = line.lowercase()
                "fail" in l || "error" in l || "drop" in l || "reject" in l || "block" in l || "retry" in l || "late" in l || "cert" in l
            }
            LogFilter.Usage -> rev.filter { "usage" in it.lowercase() }
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = LocalBarPad.current),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ScreenHeader(
                title = stringResource(R.string.tab_activity),
                eyebrow = "${filtered.size} / ${log.size}",
                trailing = {
                    NoirSecondaryButton(
                        text = stringResource(R.string.noir_act_copy),
                        icon = NoirIcons.Copy,
                        enabled = log.isNotEmpty(),
                        height = 36.dp,
                        onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText(subject, log.joinToString("\n")))
                            Toast.makeText(ctx, copiedMsg, Toast.LENGTH_SHORT).show()
                        },
                    )
                    NoirSecondaryButton(
                        text = stringResource(R.string.act_share_log),
                        icon = NoirIcons.Share,
                        enabled = log.isNotEmpty(),
                        height = 36.dp,
                        onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, subject)
                                putExtra(Intent.EXTRA_TEXT, log.joinToString("\n"))
                            }
                            ctx.startActivity(Intent.createChooser(send, chooser))
                        },
                    )
                },
            )

            // Filter bar + Clear action
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    LogFilter.All to R.string.noir_act_filter_all,
                    LogFilter.Issues to R.string.noir_act_filter_err,
                    LogFilter.Usage to R.string.noir_act_filter_usage,
                ).forEach { (f, res) ->
                    val on = filter == f
                    Box(
                        Modifier
                            .clip(NoirPillShape)
                            .background(if (on) c.chalk else c.raised)
                            .border(1.dp, if (on) c.chalk else c.line2, NoirPillShape)
                            .clickable { h.tick(); filter = f }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            stringResource(res),
                            style = NoirType.caption(12.sp, if (on) FontWeight.Bold else FontWeight.Medium),
                            color = if (on) c.onChalk else c.text2,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (log.isNotEmpty()) {
                    Box(
                        Modifier
                            .clip(NoirPillShape)
                            .clickable { h.tick(); app.engine.clearLog() }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text(stringResource(R.string.act_clear), style = NoirType.caption(12.sp, FontWeight.SemiBold), color = c.text3)
                    }
                }
            }

            Text(stringResource(R.string.act_note), style = NoirType.caption(11.sp), color = c.text3)

            // Terminal Console surface
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(NoirCardShape)
                    .background(c.raised)
                    .border(1.dp, c.line, NoirCardShape),
            ) {
                if (filtered.isEmpty()) {
                    Text(
                        stringResource(R.string.act_empty),
                        style = NoirType.mono(13.sp),
                        color = c.text3,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    // Log lines are English: always render LTR inside console
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            itemsIndexed(filtered, key = { idx, line -> "${idx}_${line.hashCode()}" }) { idx, line ->
                                ConsoleLogLine(line = line, showDivider = idx < filtered.lastIndex)
                            }
                        }
                    }
                }
            }
        }
    }
}

private val timePrefix = Regex("^(\\d\\d:\\d\\d:\\d\\d)\\s+(.*)$", RegexOption.DOT_MATCHES_ALL)

@Composable
private fun ConsoleLogLine(line: String, showDivider: Boolean) {
    val c = Noir.colors
    val m = timePrefix.matchEntire(line)
    val time = m?.groupValues?.get(1)
    val msg = m?.groupValues?.get(2) ?: line
    val low = msg.lowercase()

    val (badge, tone) = when {
        low.startsWith("signed in") || "live session" in low -> "OK" to c.good
        "rejected" in low || "error" in low || "blocked" in low -> "ERR" to c.bad
        "failed" in low || "dropped" in low || "retry" in low || "late" in low || "cert" in low -> "WARN" to c.warn
        low.startsWith("usage") -> "USE" to c.info
        else -> "SYS" to c.text3
    }

    Column {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (time != null) {
                Text(time, style = NoirType.mono(11.sp), color = c.text3, modifier = Modifier.padding(top = 2.dp))
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(tone.copy(alpha = 0.14f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(badge, style = NoirType.mono(9.5.sp, FontWeight.Bold), color = tone)
            }
            Text(
                msg,
                style = NoirType.mono(12.sp, FontWeight.Normal),
                color = if (tone == c.text3) c.text else tone,
                modifier = Modifier.weight(1f),
            )
        }
        if (showDivider) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
        }
    }
}

// ---------- Settings Screen + Noir Studio ----------

@Composable
fun SettingsScreen(app: UniLinkApp, onOpenNetworks: () -> Unit) {
    val data by app.store.data.collectAsState()
    val s = data.settings
    val ctx = LocalContext.current
    val c = Noir.colors
    val prefs = Noir.prefs
    val h = rememberNoirHaptics()

    val resumeTick = rememberResumeTick()
    var permRefresh by remember { mutableIntStateOf(0) }
    var lang by remember { mutableStateOf(Lang.get(ctx)) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted || !notificationsEnabled(ctx)) openNotificationSettings(ctx)
        permRefresh++
    }
    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            app.engine.onLocationGranted()
        } else if (!locationGranted(ctx)) {
            openAppSettings(ctx)
        }
        permRefresh++
    }

    val notifGranted = remember(resumeTick, permRefresh) { notificationsEnabled(ctx) }
    val locGranted = remember(resumeTick, permRefresh) { locationGranted(ctx) }
    val batteryOk = remember(resumeTick, permRefresh) { batteryUnrestricted(ctx) }

    val totalAccounts = remember(data.groups) { data.groups.sumOf { it.accounts.size } }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = LocalBarPad.current + 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ScreenHeader(title = stringResource(R.string.tab_settings))

            // 1) Prominent Campus Networks Hero Row
            NoirCard(onClick = { h.tick(); onOpenNetworks() }, borderColor = c.line2) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsIconBadge(icon = NoirIcons.Router, tint = c.accent)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.tab_networks), style = NoirType.section(15.sp), color = c.text)
                        Text(
                            stringResource(R.string.noir_networks_card_sub, data.groups.size, totalAccounts),
                            style = NoirType.caption(12.sp),
                            color = c.text2,
                        )
                    }
                    Tag(stringResource(R.string.noir_networks_manage), c.accent)
                }
            }

            // 2) Noir Appearance Studio
            SectionEyebrow(stringResource(R.string.noir_studio_title))
            NoirCard {
                // Ground selector
                Text(stringResource(R.string.noir_ground_title), style = NoirType.label(13.sp), color = c.text2)
                ChoiceRow(
                    options = listOf(
                        NoirGround.System.key to stringResource(R.string.noir_ground_system),
                        NoirGround.Black.key to stringResource(R.string.noir_ground_black),
                        NoirGround.Carbon.key to stringResource(R.string.noir_ground_carbon),
                        NoirGround.Ink.key to stringResource(R.string.noir_ground_ink),
                        NoirGround.Light.key to stringResource(R.string.noir_ground_light),
                    ),
                    selected = prefs.ground.key,
                ) { code ->
                    NoirPrefsStore.update(ctx) { it.copy(ground = NoirGround.fromKey(code)) }
                }

                Spacer(Modifier.height(4.dp))

                // 8 circular Noir Accent Color Swatches
                Text(stringResource(R.string.noir_accent_title), style = NoirType.label(13.sp), color = c.text2)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NoirAccent.entries.forEach { acc ->
                        val selected = prefs.accent == acc
                        val swatchColor = if (c.dark) acc.darkColor else acc.lightColor
                        val src = remember { MutableInteractionSource() }
                        Box(
                            Modifier
                                .size(36.dp)
                                .pressScale(src, 0.88f)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) c.text else c.line2,
                                    shape = CircleShape,
                                )
                                .clickable(interactionSource = src, indication = null, role = Role.RadioButton) {
                                    h.tick()
                                    NoirPrefsStore.update(ctx) { it.copy(accent = acc) }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = acc.key,
                                    tint = if (c.dark) c.onAccent else Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Primary Connect Control Style
                Text(stringResource(R.string.noir_connect_style), style = NoirType.label(13.sp), color = c.text2)
                ChoiceRow(
                    options = listOf(
                        ConnectStyle.Pill.key to stringResource(R.string.noir_style_pill),
                        ConnectStyle.Ring.key to stringResource(R.string.noir_style_ring),
                        ConnectStyle.Slide.key to stringResource(R.string.noir_style_slide),
                    ),
                    selected = prefs.connectStyle.key,
                ) { code ->
                    NoirPrefsStore.update(ctx) { it.copy(connectStyle = ConnectStyle.fromKey(code)) }
                }

                NoirDivider(insetStart = 0.dp)

                SettingsSwitchInline(
                    title = stringResource(R.string.noir_dock_labels_title),
                    subtitle = stringResource(R.string.noir_dock_labels_sub),
                    checked = prefs.dockLabels,
                ) { v -> NoirPrefsStore.update(ctx) { it.copy(dockLabels = v) } }

                SettingsSwitchInline(
                    title = stringResource(R.string.noir_mini_pill_title),
                    subtitle = stringResource(R.string.noir_mini_pill_sub),
                    checked = prefs.miniStatusPill,
                ) { v -> NoirPrefsStore.update(ctx) { it.copy(miniStatusPill = v) } }

                SettingsSwitchInline(
                    title = stringResource(R.string.noir_glow_title),
                    subtitle = stringResource(R.string.noir_glow_sub),
                    checked = prefs.ambientGlow,
                ) { v -> NoirPrefsStore.update(ctx) { it.copy(ambientGlow = v) } }
            }

            // 3) Language
            SectionEyebrow(stringResource(R.string.noir_set_section_general))
            NoirCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsIconBadge(icon = NoirIcons.Globe, tint = c.text)
                    Text(stringResource(R.string.set_lang_title), style = NoirType.section(15.sp), color = c.text)
                }
                ChoiceRow(
                    listOf(
                        Lang.SYSTEM to stringResource(R.string.set_lang_system),
                        Lang.EN to stringResource(R.string.set_lang_en),
                        Lang.FA to stringResource(R.string.set_lang_fa),
                    ),
                    lang,
                ) { code ->
                    lang = code
                    Lang.set(ctx, code)
                    // Update live Engine status & notification immediately in the newly chosen language!
                    app.engine.refreshLocalization()
                    (ctx as? Activity)?.recreate()
                }
            }

            // 4) Connection & Battery Stack
            SectionEyebrow(stringResource(R.string.noir_set_section_behavior))
            NoirStack {
                StackSwitchRow(
                    stringResource(R.string.set_auto_title),
                    stringResource(R.string.set_auto_sub),
                    s.autoSignIn,
                ) { v -> app.store.updateSettings { it.copy(autoSignIn = v) }; app.engine.kick() }
                NoirDivider()
                StackSwitchRow(
                    stringResource(R.string.set_boot_title),
                    stringResource(R.string.set_boot_sub),
                    s.startOnBoot,
                ) { v -> app.store.updateSettings { it.copy(startOnBoot = v) } }
                NoirDivider()
                StackSwitchRow(
                    stringResource(R.string.set_wake_title),
                    stringResource(R.string.set_wake_sub) + " " + stringResource(R.string.noir_wake_alarm_note),
                    s.holdWakeLock,
                ) { v -> app.store.updateSettings { it.copy(holdWakeLock = v) } }
                NoirDivider()
                StackSwitchRow(
                    stringResource(R.string.set_wifi_title),
                    stringResource(R.string.set_wifi_sub),
                    s.holdWifiLock,
                ) { v -> app.store.updateSettings { it.copy(holdWifiLock = v) } }
                NoirDivider()
                StackSwitchRow(
                    stringResource(R.string.set_prefer_title),
                    stringResource(R.string.set_prefer_sub),
                    s.preferMostData,
                ) { v -> app.store.updateSettings { it.copy(preferMostData = v) } }
                NoirDivider()
                StackSwitchRow(
                    stringResource(R.string.set_switch_title),
                    stringResource(R.string.set_switch_sub),
                    s.switchOnUse,
                ) { v -> app.store.updateSettings { it.copy(switchOnUse = v) } }
                NoirDivider()
                StackSwitchRow(
                    stringResource(R.string.set_problems_title),
                    stringResource(R.string.set_problems_sub),
                    s.notifyProblems,
                ) { v -> app.store.updateSettings { it.copy(notifyProblems = v) } }
                NoirDivider()
                StackSwitchRow(
                    stringResource(R.string.set_update_title),
                    stringResource(R.string.set_update_sub),
                    s.updateNotify,
                ) { v -> app.store.updateSettings { it.copy(updateNotify = v) } }
            }

            // 5) Permissions Stack
            SectionEyebrow(stringResource(R.string.set_perm_title))
            NoirStack {
                StackPermissionRow(
                    stringResource(R.string.set_loc_title),
                    stringResource(R.string.set_loc_sub),
                    locGranted,
                ) { locLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
                NoirDivider()
                StackPermissionRow(
                    stringResource(R.string.set_notif_title),
                    stringResource(R.string.set_notif_sub),
                    notifGranted,
                ) {
                    if (Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED
                    ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else openNotificationSettings(ctx)
                }
                NoirDivider()
                StackPermissionRow(
                    stringResource(R.string.set_batt_title),
                    stringResource(R.string.set_batt_sub),
                    batteryOk,
                ) { requestBatteryUnrestricted(ctx) }
            }

            // 6) Battery Guide, Tour, About, Exit
            SectionEyebrow(stringResource(R.string.noir_set_section_system))
            BatteryGuidePanel()

            NoirSecondaryButton(
                text = stringResource(R.string.set_tour_again),
                onClick = { app.store.updateSettings { it.copy(tourDone = false) } },
                modifier = Modifier.fillMaxWidth(),
            )

            AboutPanel()

            NoirSecondaryButton(
                text = stringResource(R.string.set_exit),
                icon = NoirIcons.Power,
                danger = true,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                onClick = {
                    KeepAliveService.stop(ctx)
                    (ctx as? Activity)?.finishAffinity()
                },
            )
        }
    }
}

@Composable
private fun SettingsIconBadge(icon: ImageVector, tint: Color) {
    val c = Noir.colors
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(c.raised2)
            .border(1.dp, c.line2, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SettingsSwitchInline(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Noir.colors
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = NoirType.label(14.sp, FontWeight.SemiBold), color = c.text)
            Text(subtitle, style = NoirType.caption(12.sp), color = c.text2)
        }
        NoirSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun StackSwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Noir.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = NoirType.label(14.sp, FontWeight.SemiBold), color = c.text)
            Text(subtitle, style = NoirType.caption(12.sp), color = c.text2)
        }
        NoirSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun StackPermissionRow(title: String, subtitle: String, granted: Boolean, onFix: () -> Unit) {
    val c = Noir.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = NoirType.label(14.sp, FontWeight.SemiBold), color = c.text)
            Text(subtitle, style = NoirType.caption(12.sp), color = c.text2)
        }
        if (granted) Tag(stringResource(R.string.set_ok), c.good, leadingDot = true)
        else NoirSecondaryButton(text = stringResource(R.string.common_allow), onClick = onFix, height = 36.dp)
    }
}
