package ir.unilink.android

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import ir.unilink.android.ui.AppRoot
import ir.unilink.android.ui.NoirPrefsStore
import ir.unilink.android.ui.UniLinkTheme

class MainActivity : ComponentActivity() {
    private var requestedTab by mutableIntStateOf(-1)
    private var tabSignal by mutableIntStateOf(0)

    /** Apply the language chosen in Settings (and its text direction) to this screen. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Lang.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NoirPrefsStore.load(this)
        handleTabIntent(intent)
        val app = application as UniLinkApp
        if (app.store.data.value.settings.autoSignIn) {
            runCatching { KeepAliveService.start(this) }
        }
        setContent {
            UniLinkTheme {
                AppRoot(app = app, externalTab = requestedTab, externalTabSignal = tabSignal)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleTabIntent(intent)
    }

    private fun handleTabIntent(intent: Intent?) {
        val tab = intent?.getIntExtra(EXTRA_TAB, -1) ?: -1
        if (tab in 0..3) {
            requestedTab = tab
            tabSignal++
        }
    }

    companion object {
        const val EXTRA_TAB = "ir.unilink.android.EXTRA_TAB"
    }
}
