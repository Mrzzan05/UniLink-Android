package ir.unilink.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.unilink.android.AppData
import ir.unilink.android.NetworkGroup
import ir.unilink.android.R
import ir.unilink.android.UniLinkApp
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.time.ZoneId

/**
 * Full Noir Networks manager presented as a rich Modal Bottom Sheet from BOTH the Connection
 * top-bar network chip and the top Settings card. Supports editing [NetworkGroup.usageUrl],
 * viewing usage-portal pin status, and restoring the default Urmia University (UUWN) preset.
 */
@Composable
fun NetworksSheet(app: UniLinkApp, onDismiss: () -> Unit) {
    val data by app.store.data.collectAsState()
    var editing by remember { mutableStateOf<NetworkGroup?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<NetworkGroup?>(null) }
    val c = Noir.colors
    val h = rememberNoirHaptics()

    NoirBottomSheet(onDismiss = onDismiss) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.tab_networks), style = NoirType.title(20.sp), color = c.text)
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(c.chalk)
                    .clickable { h.tick(); adding = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.net_add_cd), tint = c.onChalk, modifier = Modifier.size(19.dp))
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 500.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (data.groups.isEmpty()) {
                NoirCard {
                    Text(stringResource(R.string.acc_no_groups), style = NoirType.body(13.sp), color = c.text2)
                    NoirPrimaryButton(
                        text = stringResource(R.string.noir_net_restore_urmia),
                        onClick = {
                            app.store.upsertGroup(AppData.default().groups.first())
                            app.engine.kick()
                        },
                        accent = true,
                        height = 42.dp,
                    )
                }
            }

            data.groups.forEach { g ->
                NoirCard(containerColor = c.raised2) {
                    Text(g.name, style = NoirType.section(15.sp), color = c.text)
                    InfoRow(stringResource(R.string.net_wifi_names), g.ssids.joinToString().ifEmpty { "—" }, mono = true)
                    InfoRow(stringResource(R.string.net_accounts), g.accounts.size.toString(), mono = true)
                    InfoRow(stringResource(R.string.net_keepalive), stringResource(R.string.net_seconds, g.keepaliveSec), mono = true)
                    InfoRow(stringResource(R.string.net_timezone), g.timeZone, mono = true)

                    g.portalUrls.forEach { url ->
                        Row(
                            Modifier.fillMaxWidth().padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(url, Modifier.weight(1f), style = NoirType.mono(11.sp), color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (g.pins.containsKey(url)) Tag(stringResource(R.string.net_pinned), c.good)
                            else Tag(stringResource(R.string.net_not_pinned), c.warn)
                        }
                    }

                    if (g.usageUrl.isNotBlank()) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(NoirType.caps(stringResource(R.string.noir_net_usage_portal)), style = NoirType.eyebrow(9.sp), color = c.text3)
                                Text(g.usageUrl, style = NoirType.mono(11.sp), color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (g.pins.containsKey(g.usageUrl)) Tag(stringResource(R.string.net_pinned), c.good)
                            else Tag(stringResource(R.string.net_not_pinned), c.warn)
                        }
                    }

                    if (g.portalOnly) {
                        Text(stringResource(R.string.net_portal_only_note), style = NoirType.caption(11.sp), color = c.text3)
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NoirSecondaryButton(
                            text = stringResource(R.string.menu_edit),
                            onClick = { editing = g },
                            height = 36.dp,
                        )
                        if (g.pins.isNotEmpty()) {
                            NoirSecondaryButton(
                                text = stringResource(R.string.net_forget_certs),
                                onClick = {
                                    app.store.updateGroup(g.id) { it.copy(pins = emptyMap()) }
                                    app.engine.log("Pinned certificates cleared for ${g.name}")
                                    app.engine.kick()
                                },
                                height = 36.dp,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        NoirSecondaryButton(
                            text = stringResource(R.string.common_delete),
                            onClick = { deleting = g },
                            danger = true,
                            height = 36.dp,
                        )
                    }
                }
            }
        }
    }

    if (adding) {
        GroupEditorSheet(
            initial = null,
            onDismiss = { adding = false },
            onSave = { app.store.upsertGroup(it); adding = false; app.engine.kick() },
        )
    }
    editing?.let { g ->
        GroupEditorSheet(
            initial = g,
            onDismiss = { editing = null },
            onSave = { app.store.upsertGroup(it); editing = null; app.engine.kick() },
        )
    }
    deleting?.let { g ->
        NoirBottomSheet(onDismiss = { deleting = null }) {
            Text(stringResource(R.string.net_delete_title), style = NoirType.title(20.sp), color = c.text)
            Text(stringResource(R.string.net_delete_text, g.name, g.accounts.size), style = NoirType.body(14.sp), color = c.text2)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NoirSecondaryButton(stringResource(R.string.common_cancel), onClick = { deleting = null }, modifier = Modifier.weight(1f))
                NoirSecondaryButton(
                    text = stringResource(R.string.common_delete),
                    onClick = { app.store.deleteGroup(g.id); deleting = null; app.engine.kick() },
                    danger = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun splitLines(s: String) = s.lines().map { it.trim() }.filter { it.isNotEmpty() }

@Composable
private fun GroupEditorSheet(initial: NetworkGroup?, onDismiss: () -> Unit, onSave: (NetworkGroup) -> Unit) {
    val c = Noir.colors
    var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var ssids by rememberSaveable(initial?.id) { mutableStateOf(initial?.ssids?.joinToString("\n") ?: "") }
    var urls by rememberSaveable(initial?.id) { mutableStateOf(initial?.portalUrls?.joinToString("\n") ?: "https://") }
    var usageUrl by rememberSaveable(initial?.id) { mutableStateOf(initial?.usageUrl ?: "") }
    var portalOnly by rememberSaveable(initial?.id) { mutableStateOf(initial?.portalOnly ?: false) }
    var keep by rememberSaveable(initial?.id) { mutableStateOf((initial?.keepaliveSec ?: 180).toString()) }
    var tz by rememberSaveable(initial?.id) { mutableStateOf(initial?.timeZone ?: NetworkGroup.DEFAULT_TZ) }
    var phrases by rememberSaveable(initial?.id) { mutableStateOf(initial?.quotaPhrases?.joinToString("\n") ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    val errName = stringResource(R.string.err_name)
    val errUrlEmpty = stringResource(R.string.err_url_empty)
    val errUrlHttps = stringResource(R.string.err_url_https)
    val errUsageHttps = stringResource(R.string.noir_err_usage_https)
    val errKeepalive = stringResource(R.string.err_keepalive)
    val errTz = stringResource(R.string.err_tz)
    val errSsid = stringResource(R.string.err_ssid)

    fun trySave() {
        val urlList = splitLines(urls)
        val cleanUsage = usageUrl.trim()
        val keepInt = keep.trim().toIntOrNull()
        error = when {
            name.isBlank() -> errName
            urlList.isEmpty() -> errUrlEmpty
            urlList.any { it.toHttpUrlOrNull()?.isHttps != true } -> errUrlHttps
            cleanUsage.isNotEmpty() && cleanUsage.toHttpUrlOrNull()?.isHttps != true -> errUsageHttps
            keepInt == null || keepInt !in 30..180 -> errKeepalive
            runCatching { ZoneId.of(tz.trim()) }.isFailure -> errTz
            splitLines(ssids).isEmpty() && !portalOnly -> errSsid
            else -> null
        }
        if (error != null) return
        val base = initial ?: NetworkGroup(name = "", ssids = emptyList(), portalUrls = emptyList())
        onSave(
            base.copy(
                name = name.trim(),
                ssids = splitLines(ssids),
                portalUrls = urlList,
                usageUrl = cleanUsage,
                portalOnly = portalOnly,
                keepaliveSec = keepInt ?: 180,
                timeZone = tz.trim(),
                quotaPhrases = splitLines(phrases),
                pins = base.pins.filterKeys { it in urlList || (cleanUsage.isNotEmpty() && it == cleanUsage) },
            )
        )
    }

    NoirBottomSheet(onDismiss = onDismiss) {
        Text(
            stringResource(if (initial == null) R.string.net_dialog_add else R.string.net_dialog_edit),
            style = NoirType.title(20.sp),
            color = c.text,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 440.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NoirTextField(value = name, onValueChange = { name = it }, label = stringResource(R.string.net_field_name))
            NoirTextField(value = ssids, onValueChange = { ssids = it }, label = stringResource(R.string.net_field_ssids), singleLine = false, minLines = 2)
            NoirTextField(value = urls, onValueChange = { urls = it }, label = stringResource(R.string.net_field_urls), singleLine = false, minLines = 2)
            NoirTextField(
                value = usageUrl,
                onValueChange = { usageUrl = it },
                label = stringResource(R.string.noir_net_usage_url),
                supportingText = stringResource(R.string.noir_net_usage_url_hint),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(NoirSmallShape)
                    .background(c.raised2)
                    .border(1.dp, c.line, NoirSmallShape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    stringResource(R.string.net_portal_only_check),
                    style = NoirType.caption(12.sp),
                    color = c.text,
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                )
                NoirSwitch(checked = portalOnly, onCheckedChange = { portalOnly = it })
            }
            NoirTextField(
                value = keep,
                onValueChange = { keep = it },
                label = stringResource(R.string.net_field_keepalive),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            NoirTextField(value = tz, onValueChange = { tz = it }, label = stringResource(R.string.net_field_tz))
            NoirTextField(
                value = phrases,
                onValueChange = { phrases = it },
                label = stringResource(R.string.net_field_phrases),
                singleLine = false,
                minLines = 2,
                supportingText = stringResource(R.string.net_phrases_support),
            )
            error?.let { Text(it, style = NoirType.caption(12.sp, FontWeight.SemiBold), color = c.bad) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NoirSecondaryButton(stringResource(R.string.common_cancel), onClick = onDismiss, modifier = Modifier.weight(1f))
            NoirPrimaryButton(stringResource(R.string.common_save), onClick = { trySave() }, accent = true, modifier = Modifier.weight(1f))
        }
    }
}
