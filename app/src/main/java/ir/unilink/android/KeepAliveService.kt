package ir.unilink.android

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Foreground service that hosts the [Engine] so sign-in and keepalive survive screen-off and VPNs. */
class KeepAliveService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var alarmPending: PendingIntent? = null

    private val app get() = application as UniLinkApp

    private val alarmReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_ALARM_WAKE) {
                // Brief 5s wake pulse so the engine coroutine runs its keepalive cleanly during Doze.
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                val pulse = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "UniLink:pulse")
                runCatching { pulse.acquire(5_000L) }
                app.engine.wakeFromAlarm()
            }
        }
    }

    private data class ServiceSnapshot(
        val status: EngineStatus,
        val holdCpu: Boolean,
        val holdWifi: Boolean,
        val remainingMb: Double?,
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        val filter = IntentFilter(ACTION_ALARM_WAKE)
        ContextCompat.registerReceiver(this, alarmReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        ServiceCompat.startForeground(
            this, NOTIF_ID, buildNotification(app.engine.status.value, null),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
        )
        app.engine.start()

        scope.launch { updateWatcher() }

        scope.launch {
            app.engine.status
                .combine(app.store.data) { st, d ->
                    val left = if (st.accountId != null) {
                        d.groups.firstNotNullOfOrNull { g ->
                            g.accounts.firstOrNull { it.id == st.accountId }?.usage?.remainingMb
                        }
                    } else null
                    ServiceSnapshot(st, d.settings.holdWakeLock, d.settings.holdWifiLock, left)
                }
                .distinctUntilChanged()
                .collect { snap ->
                    val st = snap.status
                    // Hold the locks only while there is campus Wi-Fi work to do.
                    val working = st.phase == Phase.Connecting || st.phase == Phase.Connected ||
                        st.phase == Phase.WaitingRetry
                    applyLocks(snap.holdCpu && working, snap.holdWifi && working)
                    // When CPU wake lock is off, schedule an AlarmManager Doze wakeup for the next check.
                    if (working && !snap.holdCpu && st.nextCheck > System.currentTimeMillis()) {
                        scheduleWakeAlarm(st.nextCheck - System.currentTimeMillis())
                    } else {
                        cancelWakeAlarm()
                    }
                    runCatching {
                        getSystemService(NotificationManager::class.java)
                            .notify(NOTIF_ID, buildNotification(st, snap.remainingMb))
                    }
                    UniLinkWidget.refresh(this@KeepAliveService)
                }
        }
    }

    private fun scheduleWakeAlarm(delayMs: Long) {
        val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = alarmPending ?: PendingIntent.getBroadcast(
            this, 40, Intent(ACTION_ALARM_WAKE).setPackage(packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        ).also { alarmPending = it }
        val triggerAt = SystemClock.elapsedRealtime() + delayMs.coerceIn(5_000L, 600_000L)
        runCatching { am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi) }
    }

    private fun cancelWakeAlarm() {
        val pi = alarmPending ?: return
        val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        runCatching { am.cancel(pi) }
    }

    /**
     * Quiet update notice: at most one GitHub request per day, and a notification only when a version
     * newer than the installed one exists and has not been announced yet.
     */
    private suspend fun updateWatcher() {
        delay(90_000)
        while (true) {
            val s = app.store.data.value.settings
            val now = System.currentTimeMillis()
            var wait = 6 * 3_600_000L
            if (s.updateNotify && now - s.lastUpdateCheck >= 24 * 3_600_000L) {
                when (val r = UpdateCheck.check(BuildConfig.VERSION_NAME)) {
                    is UpdateCheck.Result.Failed -> wait = 30 * 60_000L
                    is UpdateCheck.Result.UpToDate ->
                        app.store.updateSettings(userInitiated = false) { it.copy(lastUpdateCheck = System.currentTimeMillis()) }
                    is UpdateCheck.Result.Available -> {
                        app.store.updateSettings(userInitiated = false) { it.copy(lastUpdateCheck = System.currentTimeMillis()) }
                        if (r.latest != s.notifiedVersion) {
                            notifyUpdate(r.latest, r.url)
                            app.store.updateSettings(userInitiated = false) { it.copy(notifiedVersion = r.latest) }
                        }
                    }
                }
            }
            delay(wait)
        }
    }

    private fun notifyUpdate(version: String, url: String) {
        val ui = Lang.wrap(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(UPDATE_CHANNEL, ui.getString(R.string.notif_update_channel), NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 2, Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(this, UPDATE_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(ui.getString(R.string.notif_update_title, version))
            .setContentText(ui.getString(R.string.notif_update_text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setSilent(true)
            .build()
        runCatching { nm.notify(UPDATE_NOTIF_ID, n) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_EXIT -> {
                app.engine.stop()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> app.engine.pauseAndSignOut()
            ACTION_CONNECT -> app.engine.connectNow()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(alarmReceiver) }
        cancelWakeAlarm()
        scope.cancel()
        releaseLocks()
        app.engine.stop()
        UniLinkWidget.refresh(this)
        super.onDestroy()
    }

    /** [cpu] keeps timers firing with the screen off; [wifi] keeps the Wi-Fi radio responsive. */
    private fun applyLocks(cpu: Boolean, wifi: Boolean) {
        if (!cpu) {
            runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
            wakeLock = null
        } else if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "UniLink:keepalive").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
        if (!wifi) {
            runCatching { wifiLock?.takeIf { it.isHeld }?.release() }
            wifiLock = null
        } else if (wifiLock == null) {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val mode = if (Build.VERSION.SDK_INT >= 29) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm.createWifiLock(mode, "UniLink:wifi").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseLocks() {
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        runCatching { wifiLock?.takeIf { it.isHeld }?.release() }
        wakeLock = null
        wifiLock = null
    }

    private fun createChannel() {
        val ui = Lang.wrap(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, ui.getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_LOW).apply {
                description = ui.getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
        )
    }

    private fun buildNotification(st: EngineStatus, remainingMb: Double?): Notification {
        val ui = Lang.wrap(this)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val active = st.phase == Phase.Connected || st.phase == Phase.Connecting || st.phase == Phase.WaitingRetry
        val toggleAction = if (active) ACTION_PAUSE else ACTION_CONNECT
        val toggleLabel = ui.getString(if (active) R.string.widget_pause else R.string.widget_connect)
        val toggleIntent = PendingIntent.getService(
            this, 4, Intent(this, KeepAliveService::class.java).setAction(toggleAction),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val exit = PendingIntent.getService(
            this, 1, Intent(this, KeepAliveService::class.java).setAction(ACTION_EXIT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val text = when {
            st.phase == Phase.Connected && st.accountName != null -> {
                if (remainingMb != null) {
                    "${st.title} · ${st.accountName} · ${ui.getString(R.string.widget_left, formatMb(remainingMb))}"
                } else {
                    "${st.title} · ${st.accountName}"
                }
            }
            else -> st.title
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("UniLink")
            .setContentText(text)
            .setContentIntent(open)
            .addAction(0, toggleLabel, toggleIntent)
            .addAction(0, ui.getString(R.string.notif_exit), exit)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "unilink_status"
        private const val NOTIF_ID = 1
        private const val UPDATE_CHANNEL = "unilink_update"
        private const val UPDATE_NOTIF_ID = 2
        private const val ACTION_EXIT = "ir.unilink.android.EXIT"
        private const val ACTION_PAUSE = "ir.unilink.android.PAUSE"
        private const val ACTION_CONNECT = "ir.unilink.android.CONNECT"
        private const val ACTION_ALARM_WAKE = "ir.unilink.android.ALARM_WAKE"

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, KeepAliveService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, KeepAliveService::class.java))
        }
    }
}
