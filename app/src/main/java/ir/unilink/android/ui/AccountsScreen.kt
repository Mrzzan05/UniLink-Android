package ir.unilink.android.ui

import android.text.format.DateUtils
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.unilink.android.Account
import ir.unilink.android.KeepAliveService
import ir.unilink.android.NetworkGroup
import ir.unilink.android.Phase
import ir.unilink.android.R
import ir.unilink.android.UniLinkApp
import ir.unilink.android.UsageInfo
import ir.unilink.android.formatMb
import ir.unilink.android.isExhaustedNow
import ir.unilink.android.isUsable
import ir.unilink.android.moved

private enum class AccountAction { Edit, Delete, SetDefault, Up, Down, Toggle, ClearBlock }

@Composable
fun AccountsScreen(app: UniLinkApp, goToTab: (Int) -> Unit) {
    val data by app.store.data.collectAsState()
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val group = data.groups.firstOrNull { it.id == selectedId } ?: data.groups.firstOrNull()
    val c = Noir.colors

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp),
        ) {
            if (group == null) {
                ScreenHeader(title = stringResource(R.string.tab_accounts))
                NoirCard(Modifier.padding(top = 12.dp)) {
                    Text(stringResource(R.string.acc_no_groups), style = NoirType.body(14.sp), color = c.text2)
                }
            } else {
                AccountsContent(
                    app = app,
                    groups = data.groups,
                    group = group,
                    switchOnUse = data.settings.switchOnUse,
                    onSelectGroup = { selectedId = it },
                    goToTab = goToTab,
                )
            }
        }
    }
}

@Composable
private fun AccountsContent(
    app: UniLinkApp,
    groups: List<NetworkGroup>,
    group: NetworkGroup,
    switchOnUse: Boolean,
    onSelectGroup: (String) -> Unit,
    goToTab: (Int) -> Unit,
) {
    val status by app.engine.status.collectAsState()
    val busy by app.engine.usageBusy.collectAsState()
    val usageErrors by app.engine.usageErrors.collectAsState()
    val usageCert by app.engine.usageCert.collectAsState()

    var editing by remember { mutableStateOf<Account?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Account?>(null) }

    val now = System.currentTimeMillis()
    val ctx = LocalContext.current
    val c = Noir.colors
    val h = rememberNoirHaptics()

    val totalLeftMb = remember(group.accounts) {
        val known = group.accounts.filter { it.enabled && !it.passwordRejected }.mapNotNull { it.usage?.remainingMb }
        if (known.isNotEmpty()) known.sum() else null
    }

    fun use(acc: Account) {
        h.confirm()
        if (switchOnUse) {
            KeepAliveService.start(ctx)
            app.engine.useAccount(group.id, acc.id)
            if (!wifiRadioOn(ctx)) openWifiPanel(ctx)
            goToTab(0)
        } else {
            val i = group.accounts.indexOfFirst { it.id == acc.id }
            app.store.updateGroup(group.id) { g -> g.copy(accounts = g.accounts.moved(i, 0)) }
            app.engine.kick()
        }
    }

    fun act(acc: Account, action: AccountAction) {
        val i = group.accounts.indexOfFirst { it.id == acc.id }
        when (action) {
            AccountAction.Edit -> editing = acc
            AccountAction.Delete -> deleting = acc
            AccountAction.SetDefault ->
                app.store.updateGroup(group.id) { g -> g.copy(accounts = g.accounts.moved(i, 0)) }
            AccountAction.Up ->
                app.store.updateGroup(group.id) { g -> g.copy(accounts = g.accounts.moved(i, i - 1)) }
            AccountAction.Down ->
                app.store.updateGroup(group.id) { g -> g.copy(accounts = g.accounts.moved(i, i + 1)) }
            AccountAction.Toggle ->
                app.store.updateAccount(group.id, acc.id) { it.copy(enabled = !it.enabled) }
            AccountAction.ClearBlock ->
                app.store.updateAccount(group.id, acc.id) {
                    it.copy(passwordRejected = false, exhaustedMonth = null, exhaustedAt = 0L)
                }
        }
        app.engine.kick()
    }

    ScreenHeader(
        title = stringResource(R.string.tab_accounts),
        eyebrow = totalLeftMb?.let { stringResource(R.string.noir_total_left, formatMb(it)) } ?: group.name,
        trailing = {
            if (group.usageUrl.isNotBlank() && group.accounts.isNotEmpty()) {
                NoirSecondaryButton(
                    text = stringResource(R.string.noir_refresh_all),
                    onClick = { app.engine.refreshUsage(group.id, force = true) },
                    enabled = busy.isEmpty(),
                    icon = Icons.Default.Refresh,
                    height = 38.dp,
                )
            }
            val addSrc = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .size(38.dp)
                    .pressScale(addSrc, 0.92f)
                    .clip(CircleShape)
                    .background(c.chalk)
                    .clickable(interactionSource = addSrc, indication = null, role = Role.Button) {
                        h.tick()
                        adding = true
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.acc_add_cd), tint = c.onChalk, modifier = Modifier.size(20.dp))
            }
        },
    )

    if (groups.size > 1) {
        Row(
            Modifier.padding(top = 8.dp, bottom = 4.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            groups.forEach { g ->
                val sel = g.id == group.id
                Box(
                    Modifier
                        .clip(NoirPillShape)
                        .background(if (sel) c.chalk else c.raised)
                        .border(1.dp, if (sel) c.chalk else c.line2, NoirPillShape)
                        .clickable { h.tick(); onSelectGroup(g.id) }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(g.name, style = NoirType.caption(12.sp, FontWeight.SemiBold), color = if (sel) c.onChalk else c.text2)
                }
            }
        }
    }

    usageCert?.takeIf { it.groupId == group.id }?.let { p ->
        Box(Modifier.padding(top = 8.dp)) {
            CertificateCard(
                p = p,
                titleOverride = stringResource(R.string.noir_usage_cert_title),
                onTrust = { app.engine.approveUsageCertificate(p) },
            )
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = LocalBarPad.current + 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (group.accounts.isEmpty()) {
            item {
                NoirCard(onClick = { adding = true }, borderColor = c.line2) {
                    Text(stringResource(R.string.acc_none, group.name), style = NoirType.body(14.sp), color = c.text2)
                    NoirPrimaryButton(
                        text = stringResource(R.string.acc_dialog_add),
                        onClick = { adding = true },
                        accent = true,
                        icon = Icons.Default.Add,
                        height = 44.dp,
                    )
                }
            }
        }

        items(group.accounts, key = { it.id }) { acc ->
            val index = group.accounts.indexOfFirst { it.id == acc.id }
            val inUse = status.phase == Phase.Connected && status.accountId == acc.id
            val exhausted = acc.isExhaustedNow(group, now)
            val borderColor = when {
                inUse -> c.accent.copy(alpha = 0.50f)
                acc.passwordRejected -> c.bad.copy(alpha = 0.45f)
                else -> c.line
            }

            NoirCard(Modifier.animateItem(), borderColor = borderColor) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(if (inUse) c.accent.copy(alpha = 0.16f) else c.raised2)
                            .border(1.5.dp, if (inUse) c.accent else c.line2, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            acc.name.trim().take(2).uppercase().ifEmpty { "?" },
                            style = NoirType.mono(13.sp, FontWeight.Bold),
                            color = if (inUse) c.accent else c.text,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(acc.name, style = NoirType.section(15.sp), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (index == 0) Tag(stringResource(R.string.tag_default), c.accent)
                        }
                        Text(acc.username, style = NoirType.mono(12.sp), color = c.text2)
                    }
                    AccountRowMenu(
                        index = index,
                        count = group.accounts.size,
                        enabled = acc.enabled,
                        blocked = acc.passwordRejected || exhausted,
                        onAction = { act(acc, it) },
                    )
                }

                if (inUse || !acc.enabled || acc.passwordRejected || exhausted) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (inUse) Tag(stringResource(R.string.tag_in_use), c.good, leadingDot = true)
                        if (!acc.enabled) Tag(stringResource(R.string.tag_disabled), c.idle)
                        if (acc.passwordRejected) Tag(stringResource(R.string.tag_password_rejected), c.bad)
                        if (exhausted) Tag(stringResource(R.string.tag_quota_used), c.warn)
                    }
                }

                if (group.usageUrl.isNotBlank()) {
                    UsageBlock(
                        usage = acc.usage,
                        loading = acc.id in busy,
                        error = usageErrors[acc.id],
                        onRefresh = { app.engine.refreshUsage(group.id, acc.id, force = true) },
                    )
                }

                if (acc.passwordRejected) {
                    NoirSecondaryButton(
                        text = stringResource(R.string.acc_fix_password),
                        onClick = { editing = acc },
                        danger = true,
                        icon = NoirIcons.Key,
                        height = 40.dp,
                    )
                } else if (acc.isUsable(group, now) && !inUse) {
                    NoirSecondaryButton(
                        text = stringResource(R.string.acc_use),
                        onClick = { use(acc) },
                        height = 40.dp,
                    )
                }
            }
        }
    }

    if (adding) {
        AccountEditorSheet(
            initial = null,
            onDismiss = { adding = false },
            onSave = {
                app.store.upsertAccount(group.id, it)
                adding = false
                app.engine.kick()
            },
        )
    }
    editing?.let { acc ->
        AccountEditorSheet(
            initial = acc,
            onDismiss = { editing = null },
            onSave = {
                app.store.upsertAccount(group.id, it)
                editing = null
                app.engine.kick()
            },
        )
    }
    deleting?.let { acc ->
        NoirBottomSheet(onDismiss = { deleting = null }) {
            Text(stringResource(R.string.acc_delete_title), style = NoirType.title(20.sp), color = c.text)
            Text(stringResource(R.string.acc_delete_text, acc.name, group.name), style = NoirType.body(14.sp), color = c.text2)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NoirSecondaryButton(
                    text = stringResource(R.string.common_cancel),
                    onClick = { deleting = null },
                    modifier = Modifier.weight(1f),
                )
                NoirSecondaryButton(
                    text = stringResource(R.string.common_delete),
                    onClick = {
                        app.store.updateGroup(group.id) { g -> g.copy(accounts = g.accounts.filterNot { it.id == acc.id }) }
                        deleting = null
                        app.engine.kick()
                    },
                    danger = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun AccountRowMenu(
    index: Int,
    count: Int,
    enabled: Boolean,
    blocked: Boolean,
    onAction: (AccountAction) -> Unit,
) {
    val c = Noir.colors
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.acc_more_cd), tint = c.text2)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = c.raised2,
        ) {
            @Composable
            fun item(label: String, action: AccountAction, danger: Boolean = false) = DropdownMenuItem(
                text = { Text(label, style = NoirType.body(14.sp), color = if (danger) c.bad else c.text) },
                onClick = { open = false; onAction(action) },
            )
            item(stringResource(R.string.menu_edit), AccountAction.Edit)
            if (index > 0) item(stringResource(R.string.menu_set_default), AccountAction.SetDefault)
            if (index > 0) item(stringResource(R.string.menu_move_up), AccountAction.Up)
            if (index < count - 1) item(stringResource(R.string.menu_move_down), AccountAction.Down)
            item(stringResource(if (enabled) R.string.menu_disable else R.string.menu_enable), AccountAction.Toggle)
            if (blocked) item(stringResource(R.string.menu_clear_block), AccountAction.ClearBlock)
            item(stringResource(R.string.common_delete), AccountAction.Delete, danger = true)
        }
    }
}

@Composable
private fun AccountEditorSheet(initial: Account?, onDismiss: () -> Unit, onSave: (Account) -> Unit) {
    val c = Noir.colors
    var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var user by rememberSaveable(initial?.id) { mutableStateOf(initial?.username ?: "") }
    var pass by rememberSaveable(initial?.id) { mutableStateOf(initial?.password ?: "") }
    var show by rememberSaveable(initial?.id) { mutableStateOf(false) }

    NoirBottomSheet(onDismiss = onDismiss) {
        Text(
            stringResource(if (initial == null) R.string.acc_dialog_add else R.string.acc_dialog_edit),
            style = NoirType.title(20.sp),
            color = c.text,
        )
        NoirTextField(
            value = name,
            onValueChange = { name = it },
            label = stringResource(R.string.acc_field_name),
        )
        NoirTextField(
            value = user,
            onValueChange = { user = it },
            label = stringResource(R.string.acc_field_user),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
        )
        NoirTextField(
            value = pass,
            onValueChange = { pass = it },
            label = stringResource(R.string.acc_field_pass),
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(onClick = { show = !show }) {
                    Icon(
                        if (show) NoirIcons.EyeOff else NoirIcons.Eye,
                        contentDescription = stringResource(if (show) R.string.acc_hide else R.string.acc_show),
                        tint = c.text2,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
        )
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NoirSecondaryButton(
                text = stringResource(R.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            NoirPrimaryButton(
                text = stringResource(R.string.common_save),
                enabled = user.isNotBlank() && pass.isNotEmpty(),
                accent = true,
                modifier = Modifier.weight(1f),
                onClick = {
                    val base = initial ?: Account(name = "", username = "", password = "")
                    val credsChanged = initial != null &&
                        (initial.username != user.trim() || initial.password != pass)
                    onSave(
                        base.copy(
                            name = name.trim().ifEmpty { user.trim() },
                            username = user.trim(),
                            password = pass,
                            passwordRejected = if (credsChanged) false else base.passwordRejected,
                        )
                    )
                },
            )
        }
    }
}

/**
 * Shared remaining-data bar & readout used on both the Connection hero card and Accounts cards.
 * Fixes the previously unused [onRefresh] parameter by rendering a compact per-account refresh button.
 */
@Composable
internal fun UsageBlock(
    usage: UsageInfo?,
    loading: Boolean,
    error: String?,
    onRefresh: (() -> Unit)?,
) {
    val c = Noir.colors
    val h = rememberNoirHaptics()

    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (usage == null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    stringResource(if (loading) R.string.usage_loading else R.string.usage_never),
                    style = NoirType.caption(12.sp),
                    color = c.text2,
                    modifier = Modifier.weight(1f),
                )
                if (onRefresh != null) {
                    IconButton(
                        onClick = { h.tick(); onRefresh() },
                        enabled = !loading,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.usage_refresh_short),
                            tint = if (loading) c.text3 else c.text2,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        } else {
            val leftShare = usage.remainingFraction
            val shown by animateFloatAsState(leftShare ?: 0f, tween(420), label = "noirUsageBar")
            val barColor = when {
                leftShare == null -> c.accent
                leftShare > 0.30f -> c.good
                leftShare > 0.10f -> c.warn
                else -> c.bad
            }
            if (leftShare != null) {
                Box(Modifier.fillMaxWidth().height(7.dp).clip(NoirPillShape).background(c.raised3)) {
                    Box(Modifier.fillMaxWidth(shown).height(7.dp).clip(NoirPillShape).background(barColor))
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                val line = if (usage.allottedMb != null && usage.remainingMb != null) {
                    stringResource(R.string.usage_left, formatMb(usage.remainingMb), formatMb(usage.allottedMb))
                } else {
                    stringResource(R.string.usage_unlimited, formatMb(usage.usedMb))
                }
                Text(line, style = NoirType.label(13.sp, FontWeight.SemiBold), color = c.text, modifier = Modifier.weight(1f))
                if (leftShare != null) {
                    Text(
                        "${(leftShare * 100).toInt()}%",
                        style = NoirType.mono(12.sp, FontWeight.Bold),
                        color = barColor,
                    )
                }
                if (onRefresh != null) {
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = { h.tick(); onRefresh() },
                        enabled = !loading,
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.usage_refresh_short),
                            tint = if (loading) c.text3 else c.text2,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            val age = System.currentTimeMillis() - usage.fetchedAt
            val updated = if (age < 60_000L) stringResource(R.string.usage_just_now)
            else DateUtils.getRelativeTimeSpanString(
                usage.fetchedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS
            ).toString()
            val tail = buildString {
                if (usage.renewal.isNotBlank()) append(stringResource(R.string.usage_renews, usage.renewal)).append(" · ")
                append(stringResource(R.string.usage_updated, updated))
            }
            Text(tail, style = NoirType.caption(11.sp), color = c.text3)
        }
        if (loading && usage != null) {
            Text(stringResource(R.string.usage_loading), style = NoirType.caption(11.sp), color = c.accent)
        }
        if (error != null && !loading) {
            Text(stringResource(R.string.usage_error, error), style = NoirType.caption(11.sp), color = c.warn)
        }
    }
}
