package ir.unilink.android.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.unilink.android.BuildConfig
import ir.unilink.android.R
import ir.unilink.android.UpdateCheck
import kotlinx.coroutines.launch

private fun openUrl(ctx: Context, url: String) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private sealed interface UpdateUi {
    data object Idle : UpdateUi
    data object Checking : UpdateUi
    data class Done(val result: UpdateCheck.Result) : UpdateUi
}

/** Noir About card: version, author, GitHub link, and manual GitHub update checker. */
@Composable
fun AboutPanel() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = Noir.colors
    var ui by remember { mutableStateOf<UpdateUi>(UpdateUi.Idle) }

    NoirCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.set_about_title), style = NoirType.section(15.sp), color = c.text)
            Tag("v${BuildConfig.VERSION_NAME}", c.accent)
        }
        Text(
            stringResource(R.string.set_about_text, BuildConfig.VERSION_NAME),
            style = NoirType.body(13.sp),
            color = c.text2,
        )
        InfoRow(stringResource(R.string.about_author), UpdateCheck.OWNER, mono = true)

        AnimatedContent(
            targetState = ui,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "updateStatus",
        ) { state ->
            val (text, color) = when (state) {
                UpdateUi.Idle -> "" to c.text2
                UpdateUi.Checking -> stringResource(R.string.upd_checking) to c.text2
                is UpdateUi.Done -> when (val r = state.result) {
                    is UpdateCheck.Result.UpToDate -> stringResource(R.string.upd_up_to_date, r.current) to c.good
                    is UpdateCheck.Result.Available -> stringResource(R.string.upd_available, r.latest) to c.accent
                    is UpdateCheck.Result.Failed -> stringResource(R.string.upd_failed, r.reason) to c.warn
                }
            }
            if (text.isNotEmpty()) Text(text, color = color, style = NoirType.label(13.sp))
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val available = (ui as? UpdateUi.Done)?.result as? UpdateCheck.Result.Available
            if (available != null) {
                NoirPrimaryButton(
                    text = stringResource(R.string.upd_download),
                    onClick = { openUrl(ctx, available.url) },
                    accent = true,
                    modifier = Modifier.weight(1f),
                    height = 42.dp,
                )
            } else {
                NoirPrimaryButton(
                    text = stringResource(R.string.upd_check),
                    enabled = ui != UpdateUi.Checking,
                    modifier = Modifier.weight(1f),
                    height = 42.dp,
                    onClick = {
                        if (ui != UpdateUi.Checking) {
                            ui = UpdateUi.Checking
                            scope.launch { ui = UpdateUi.Done(UpdateCheck.check(BuildConfig.VERSION_NAME)) }
                        }
                    },
                )
            }
            NoirSecondaryButton(
                text = stringResource(R.string.about_github),
                onClick = { openUrl(ctx, UpdateCheck.REPO_URL) },
                modifier = Modifier.weight(1f),
                height = 42.dp,
            )
        }
        Text(stringResource(R.string.upd_privacy), style = NoirType.caption(11.sp), color = c.text3)
    }
}
