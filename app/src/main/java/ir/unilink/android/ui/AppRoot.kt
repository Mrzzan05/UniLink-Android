package ir.unilink.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import ir.unilink.android.Phase
import ir.unilink.android.R
import ir.unilink.android.UniLinkApp
import kotlinx.coroutines.launch
import kotlin.math.abs

private val noirTabs = listOf(
    NoirTabItem(R.string.tab_connection, NoirIcons.Wifi),
    NoirTabItem(R.string.tab_accounts, Icons.Default.Person),
    NoirTabItem(R.string.tab_activity, NoirIcons.Terminal),
    NoirTabItem(R.string.tab_settings, Icons.Default.Settings),
)

@Composable
fun AppRoot(app: UniLinkApp, externalTab: Int = -1, externalTabSignal: Int = 0) {
    val pager = rememberPagerState(initialPage = 0, pageCount = { noirTabs.size })
    val scope = rememberCoroutineScope()
    val status by app.engine.status.collectAsState()
    val appData by app.store.data.collectAsState()
    val uptime = rememberConnectedUptime(status.phase == Phase.Connected, status.connectedSince)

    var switcherOpen by rememberSaveable { mutableStateOf(false) }
    var networksOpen by rememberSaveable { mutableStateOf(false) }

    fun goTo(i: Int) {
        val target = i.coerceIn(0, noirTabs.lastIndex)
        scope.launch { pager.animateScrollToPage(target, animationSpec = softSpring()) }
    }

    LaunchedEffect(externalTabSignal) {
        if (externalTab in noirTabs.indices) goTo(externalTab)
    }

    // Back from any secondary tab returns smoothly to Connection before closing.
    BackHandler(enabled = pager.currentPage != 0 && !switcherOpen && !networksOpen) { goTo(0) }

    val c = Noir.colors
    val glowColor = when (status.phase) {
        Phase.Connected -> c.accent
        Phase.Connecting -> c.info
        Phase.WaitingRetry, Phase.NeedCertificate, Phase.AccountNeeded -> c.warn
        else -> c.accent
    }
    val glowStrength = when (status.phase) {
        Phase.Connected -> 1f
        Phase.Connecting -> 0.55f
        Phase.WaitingRetry, Phase.NeedCertificate, Phase.AccountNeeded -> 0.45f
        else -> 0f
    }

    val statusBarPad = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val showMiniPill = Noir.prefs.miniStatusPill && pager.targetPage != 0 &&
        (status.phase == Phase.Connected || status.phase == Phase.Connecting || status.phase == Phase.WaitingRetry)
    val barPad = navInset + NoirDockMetrics.contentReserve(showMiniPill)

    NoirBackdrop(glowColor = glowColor, glowStrength = glowStrength) {
        Box(Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pager,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = statusBarPad),
                beyondViewportPageCount = 1,
                key = { it },
            ) { page ->
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        val off = abs((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                        alpha = 1f - 0.45f * off
                        val sc = 1f - 0.035f * off
                        scaleX = sc
                        scaleY = sc
                    },
                ) {
                    CompositionLocalProvider(LocalBarPad provides barPad) {
                        when (page) {
                            0 -> ConnectionScreen(
                                app = app,
                                uptime = uptime,
                                goToTab = { goTo(it) },
                                onOpenSwitcher = { switcherOpen = true },
                                onOpenNetworks = { networksOpen = true },
                            )
                            1 -> AccountsScreen(app = app, goToTab = { goTo(it) })
                            2 -> ActivityScreen(app = app)
                            else -> SettingsScreen(app = app, onOpenNetworks = { networksOpen = true })
                        }
                    }
                }
            }

            // Soft top status-bar gradient fade
            NoirTopEdgeScrim(Modifier.align(Alignment.TopCenter))

            // Floating Noir Dock + Mini Status Pill
            NoirDockChrome(
                tabs = noirTabs,
                selectedIndex = pager.targetPage,
                status = status,
                uptimeText = uptime,
                onSelect = { goTo(it) },
                onLongPressAccounts = { switcherOpen = true },
                onTapStatusPill = { goTo(0) },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        if (switcherOpen) {
            AccountSwitcherSheet(
                app = app,
                onDismiss = { switcherOpen = false },
                onSwitched = { switcherOpen = false; goTo(0) },
                onManage = { switcherOpen = false; goTo(1) },
            )
        }

        if (networksOpen) {
            NetworksSheet(
                app = app,
                onDismiss = { networksOpen = false },
            )
        }

        if (!appData.settings.tourDone) {
            TourOverlay { app.store.updateSettings { it.copy(tourDone = true) } }
        }
    }
}
