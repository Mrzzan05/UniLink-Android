package ir.unilink.android.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.unilink.android.EngineStatus
import ir.unilink.android.Phase
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

data class NoirTabItem(@StringRes val label: Int, val icon: ImageVector)

object NoirDockMetrics {
    val height: Dp = 64.dp
    val bottomMargin: Dp = 14.dp
    val miniPillHeight: Dp = 46.dp
    val miniPillGap: Dp = 10.dp

    fun contentReserve(showMiniPill: Boolean): Dp =
        height + bottomMargin + 16.dp + if (showMiniPill) miniPillHeight + miniPillGap else 0.dp
}

/** Soft top gradient fade so scrolled content vanishes smoothly beneath the status bar. */
@Composable
fun NoirTopEdgeScrim(modifier: Modifier = Modifier) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    if (top <= 0.dp) return
    val g = Noir.colors.ground
    Box(
        modifier
            .fillMaxWidth()
            .height(top + 14.dp)
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        0f to g.copy(alpha = 0.96f),
                        0.6f to g.copy(alpha = 0.78f),
                        1f to Color.Transparent,
                    ),
                )
            },
    )
}

/** Bottom gradient scrim + optional Mini Status Pill + 4-tab Elastic Floating Noir Dock. */
@Composable
fun NoirDockChrome(
    tabs: List<NoirTabItem>,
    selectedIndex: Int,
    status: EngineStatus,
    uptimeText: String?,
    onSelect: (Int) -> Unit,
    onLongPressAccounts: () -> Unit,
    onTapStatusPill: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Noir.colors
    val prefs = Noir.prefs
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val showMiniPill = prefs.miniStatusPill && selectedIndex != 0 &&
        (status.phase == Phase.Connected || status.phase == Phase.Connecting || status.phase == Phase.WaitingRetry)

    Box(modifier.fillMaxWidth()) {
        // Soft bottom fade scrim so scrolled text never clashes behind the dock.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(navInset + NoirDockMetrics.height + NoirDockMetrics.bottomMargin + if (showMiniPill) 78.dp else 30.dp)
                .drawBehind {
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to c.ground.copy(alpha = 0.72f),
                            1f to c.ground.copy(alpha = 0.96f),
                        ),
                    )
                },
        )

        // Floating Mini Status Pill when browsing Accounts / Activity / Settings.
        NoirMiniStatusPill(
            visible = showMiniPill,
            status = status,
            uptimeText = uptimeText,
            onClick = onTapStatusPill,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = NoirDockMetrics.bottomMargin + NoirDockMetrics.height + NoirDockMetrics.miniPillGap),
        )

        // Floating 4-tab Elastic Noir Dock.
        NoirFloatingDock(
            tabs = tabs,
            selectedIndex = selectedIndex,
            showLabels = prefs.dockLabels,
            onSelect = onSelect,
            onLongPressAccounts = onLongPressAccounts,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = NoirDockMetrics.bottomMargin),
        )
    }
}

@Composable
private fun NoirMiniStatusPill(
    visible: Boolean,
    status: EngineStatus,
    uptimeText: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Noir.colors
    val h = rememberNoirHaptics()
    val src = remember { MutableInteractionSource() }
    val live = status.phase == Phase.Connected
    val busy = status.phase == Phase.Connecting || status.phase == Phase.WaitingRetry
    val dotColor = when (status.phase) {
        Phase.Connected -> c.accent
        Phase.Connecting -> c.info
        Phase.WaitingRetry -> c.warn
        else -> c.idle
    }
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(spring(dampingRatio = 0.7f, stiffness = 340f)) { it / 2 } +
            scaleIn(spring(dampingRatio = 0.7f, stiffness = 340f), initialScale = 0.9f) +
            fadeIn(tween(180)),
        exit = slideOutVertically(tween(220, easing = NoirExitEase)) { it / 2 } +
            scaleOut(tween(220), targetScale = 0.92f) +
            fadeOut(tween(160)),
        modifier = modifier,
    ) {
        Row(
            Modifier
                .padding(horizontal = 44.dp)
                .widthIn(max = 310.dp)
                .height(NoirDockMetrics.miniPillHeight)
                .pressScale(src, 0.97f)
                .shadow(14.dp, NoirPillShape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
                .clip(NoirPillShape)
                .background(c.raised.copy(alpha = 0.98f))
                .border(1.dp, c.line2, NoirPillShape)
                .clickable(interactionSource = src, indication = null, role = Role.Button) {
                    h.tick()
                    onClick()
                }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NoirLiveDot(color = dotColor, pulsing = busy || live, size = 7.dp)
            Text(
                text = status.accountName ?: status.title,
                style = NoirType.label(13.sp, FontWeight.Bold),
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (live && uptimeText != null) {
                NoirOdometer(
                    text = uptimeText,
                    style = NoirType.mono(12.sp, FontWeight.SemiBold),
                    color = c.accent,
                )
            } else {
                Text(
                    text = status.title,
                    style = NoirType.caption(11.sp),
                    color = c.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoirFloatingDock(
    tabs: List<NoirTabItem>,
    selectedIndex: Int,
    showLabels: Boolean,
    onSelect: (Int) -> Unit,
    onLongPressAccounts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Noir.colors
    val h = rememberNoirHaptics()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shade = Color.Black.copy(alpha = if (c.dark) 0.62f else 0.16f)

    Box(
        modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .height(NoirDockMetrics.height)
            .shadow(18.dp, NoirPillShape, ambientColor = shade, spotColor = shade)
            .clip(NoirPillShape)
            .background(c.raised.copy(alpha = 0.98f))
            .border(1.dp, c.line2, NoirPillShape)
            .padding(6.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val count = max(tabs.size, 1)
            val slotPx = constraints.maxWidth.toFloat() / count
            val idx = selectedIndex.coerceIn(0, count - 1)

            val startEdge = remember { Animatable(idx * slotPx) }
            val endEdge = remember { Animatable((idx + 1) * slotPx) }

            // Elastic liquid indicator: leading edge springs fast, trailing edge follows 65ms behind.
            LaunchedEffect(idx, slotPx) {
                val targetStart = idx * slotPx
                val targetEnd = targetStart + slotPx
                if (endEdge.value == 0f) {
                    startEdge.snapTo(targetStart)
                    endEdge.snapTo(targetEnd)
                    return@LaunchedEffect
                }
                val forward = targetEnd > endEdge.value
                val lead = if (forward) endEdge else startEdge
                val trail = if (forward) startEdge else endEdge
                val leadTarget = if (forward) targetEnd else targetStart
                val trailTarget = if (forward) targetStart else targetEnd
                coroutineScope {
                    launch { lead.animateTo(leadTarget, spring(dampingRatio = 0.64f, stiffness = 540f)) }
                    launch {
                        delay(65L)
                        trail.animateTo(trailTarget, spring(dampingRatio = 0.72f, stiffness = 280f))
                    }
                }
            }

            // Sliding Chalk capsule
            val chalk = c.chalk
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        val s = startEdge.value
                        val e = endEdge.value
                        val w = max(e - s, size.height)
                        val left = if (rtl) size.width - s - w else s
                        drawRoundRect(
                            color = chalk,
                            topLeft = Offset(left, 0f),
                            size = Size(w, size.height),
                            cornerRadius = CornerRadius(size.height / 2f),
                        )
                    },
            )

            Row(Modifier.fillMaxSize()) {
                tabs.forEachIndexed { i, item ->
                    val isSel = i == idx
                    val label = stringResource(item.label)
                    val tint by animateColorAsState(
                        if (isSel) c.onChalk else c.text2,
                        tween(240),
                        label = "dockTint_$i",
                    )
                    val src = remember { MutableInteractionSource() }
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pressScale(src, 0.90f)
                            .clip(NoirPillShape)
                            .then(
                                if (i == 1) {
                                    Modifier.combinedClickable(
                                        interactionSource = src,
                                        indication = null,
                                        role = Role.Tab,
                                        onClick = {
                                            if (!isSel) {
                                                h.tick()
                                                onSelect(i)
                                            }
                                        },
                                        onLongClick = {
                                            h.heavy()
                                            onLongPressAccounts()
                                        },
                                    )
                                } else {
                                    Modifier.clickable(
                                        interactionSource = src,
                                        indication = null,
                                        role = Role.Tab,
                                    ) {
                                        if (!isSel) {
                                            h.tick()
                                            onSelect(i)
                                        }
                                    }
                                },
                            )
                            .semantics {
                                contentDescription = label
                                selected = isSel
                            },
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(if (showLabels) 20.dp else 22.dp),
                        )
                        if (showLabels) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = label,
                                style = NoirType.caption(10.sp, FontWeight.SemiBold),
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
