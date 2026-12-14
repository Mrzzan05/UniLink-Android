package ir.unilink.android.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.unilink.android.R

private class TourStep(val icon: ImageVector, @StringRes val title: Int, @StringRes val body: Int)

private val tourSteps = listOf(
    TourStep(NoirIcons.Wifi, R.string.tour1_title, R.string.tour1_body),
    TourStep(Icons.Default.Person, R.string.tour2_title, R.string.tour2_body),
    TourStep(Icons.Default.Lock, R.string.tour3_title, R.string.tour3_body),
    TourStep(Icons.Default.Check, R.string.tour4_title, R.string.tour4_body),
    TourStep(Icons.Default.Refresh, R.string.tour5_title, R.string.tour5_body),
    TourStep(Icons.Default.Settings, R.string.tour6_title, R.string.tour6_body),
)

/**
 * First-run Noir onboarding tour overlay (rotation-safe via rememberSaveable).
 */
@Composable
fun TourOverlay(onFinish: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    val last = tourSteps.lastIndex
    val c = Noir.colors
    val h = rememberNoirHaptics()
    BackHandler { onFinish() }

    Box(
        Modifier
            .fillMaxSize()
            .background(c.scrim)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center,
    ) {
        NoirCard(
            Modifier.padding(20.dp).widthIn(max = 440.dp).fillMaxWidth(),
            containerColor = c.sheet,
            borderColor = c.line2,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    stringResource(R.string.tour_progress, step + 1, tourSteps.size),
                    style = NoirType.mono(12.sp, FontWeight.SemiBold),
                    color = c.text3,
                )
                Box(
                    Modifier
                        .clip(NoirPillShape)
                        .clickable { h.tick(); onFinish() }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(stringResource(R.string.tour_skip), style = NoirType.caption(12.sp, FontWeight.SemiBold), color = c.text2)
                }
            }

            AnimatedContent(
                targetState = step,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
                label = "tourStep",
            ) { i ->
                val s = tourSteps[i]
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(c.accent.copy(alpha = 0.16f))
                            .border(1.5.dp, c.accent.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(s.icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(30.dp))
                    }
                    Text(stringResource(s.title), style = NoirType.title(20.sp), color = c.text, textAlign = TextAlign.Center)
                    Text(
                        stringResource(s.body),
                        style = NoirType.body(14.sp),
                        color = c.text2,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Minimal progress pills
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (i in 0..last) {
                    Box(
                        Modifier
                            .size(width = if (i == step) 20.dp else 6.dp, height = 6.dp)
                            .clip(NoirPillShape)
                            .background(if (i == step) c.accent else c.line2),
                    )
                }
            }

            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (step > 0) {
                    NoirSecondaryButton(
                        text = stringResource(R.string.tour_back),
                        onClick = { step-- },
                        modifier = Modifier.weight(1f),
                        height = 46.dp,
                    )
                }
                NoirPrimaryButton(
                    text = stringResource(if (step == last) R.string.tour_done else R.string.tour_next),
                    onClick = { if (step == last) onFinish() else step++ },
                    accent = step == last,
                    modifier = Modifier.weight(1f),
                    height = 46.dp,
                )
            }
        }
    }
}

private class Brand(val key: String, val name: String, @StringRes val steps: Int, val match: List<String>)

private val brands = listOf(
    Brand("samsung", "Samsung", R.string.batt_samsung, listOf("samsung")),
    Brand("xiaomi", "Xiaomi · Redmi · POCO", R.string.batt_xiaomi, listOf("xiaomi", "redmi", "poco")),
    Brand("huawei", "Huawei · Honor", R.string.batt_huawei, listOf("huawei", "honor")),
    Brand("oppo", "Oppo · Realme · OnePlus", R.string.batt_oppo, listOf("oppo", "realme", "oneplus")),
    Brand("vivo", "Vivo · iQOO", R.string.batt_vivo, listOf("vivo", "iqoo")),
    Brand("other", "Pixel · Motorola · others", R.string.batt_other, listOf("google", "motorola", "nokia", "sony", "asus")),
)

/** Per-brand Noir accordion guide for keeping UniLink alive in the background. */
@Composable
fun BatteryGuidePanel() {
    val ctx = LocalContext.current
    val c = Noir.colors
    val h = rememberNoirHaptics()
    val maker = remember { Build.MANUFACTURER.lowercase() }
    val mine = remember { brands.firstOrNull { b -> b.match.any { it in maker } } ?: brands.last() }
    val ordered = remember { listOf(mine) + brands.filter { it !== mine } }
    var open by rememberSaveable { mutableStateOf(mine.key) }

    NoirCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(c.raised2).border(1.dp, c.line2, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(NoirIcons.Battery, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
            }
            Text(stringResource(R.string.batt_guide_title), style = NoirType.section(15.sp), color = c.text)
        }
        Text(stringResource(R.string.batt_guide_intro), style = NoirType.caption(12.sp), color = c.text2)

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ordered.forEach { b ->
                val isOpen = open == b.key
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(NoirSmallShape)
                        .background(if (isOpen) c.raised2 else c.ground.copy(alpha = 0.4f))
                        .border(1.dp, if (isOpen) c.line2 else c.line, NoirSmallShape)
                        .clickable {
                            h.tick()
                            open = if (isOpen) "" else b.key
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (b === mine) b.name + " · " + stringResource(R.string.batt_your_phone) else b.name,
                            style = NoirType.label(13.sp, FontWeight.SemiBold),
                            color = if (b === mine) c.accent else c.text,
                            modifier = Modifier.weight(1f),
                        )
                        Text(if (isOpen) "−" else "+", style = NoirType.mono(15.sp, FontWeight.Bold), color = c.text2)
                    }
                    AnimatedVisibility(visible = isOpen, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                        Text(
                            stringResource(b.steps),
                            style = NoirType.body(13.sp),
                            color = c.text2,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }

        NoirSecondaryButton(
            text = stringResource(R.string.batt_open_settings),
            onClick = { openBatterySettings(ctx) },
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            height = 42.dp,
        )
        Text(stringResource(R.string.batt_guide_note), style = NoirType.caption(11.sp), color = c.text3)
    }
}
