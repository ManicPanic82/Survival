package com.manicpanic.survival.data.navigation

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.manicpanic.survival.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Owns route sampling independently of the map screen lifecycle.
 *
 * The user must start tracking while the activity is visible. A location
 * foreground service then keeps receiving updates while the screen is off.
 * We deliberately do not request ACCESS_BACKGROUND_LOCATION.
 */
class NavigationTrackingService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var trackStore: NavigationTrackStore
    private lateinit var locationProvider: GpsLocationProvider
    private var trackingJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        trackStore = NavigationTrackStore(applicationContext)
        locationProvider = GpsLocationProvider(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return when (intent?.action) {
            ACTION_STOP -> {
                stopTracking()
                START_NOT_STICKY
            }
            else -> {
                startTracking()
                START_STICKY
            }
        }
    }

    private fun startTracking() {
        if (trackingJob?.isActive == true) return
        if (!locationProvider.hasPermission()) {
            stopSelf()
            return
        }

        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } catch (_: SecurityException) {
            stopSelf()
            return
        } catch (_: IllegalStateException) {
            stopSelf()
            return
        }

        isTracking = true
        if (trackStore.activeTrack() == null) trackStore.start()

        trackingJob = serviceScope.launch {
            locationProvider.observeLocation().collect { fix ->
                withContext(Dispatchers.IO) {
                    trackStore.append(fix)
                }
            }
        }
    }

    private fun stopTracking() {
        trackingJob?.cancel()
        trackingJob = null
        serviceScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (::trackStore.isInitialized) trackStore.finish()
                }
            } finally {
                isTracking = false
                ServiceCompat.stopForeground(this@NavigationTrackingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    override fun onDestroy() {
        trackingJob?.cancel()
        trackingJob = null
        isTracking = false
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            REQUEST_OPEN_APP,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            REQUEST_STOP,
            Intent(this, NavigationTrackingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("Survival route recording")
            .setContentText("GPS breadcrumb recording is active on this device")
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(android.R.drawable.ic_media_pause, "Stop recording", stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Route recording",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when Survival is recording a GPS route"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val ACTION_START = "com.manicpanic.survival.action.START_TRACKING"
        const val ACTION_STOP = "com.manicpanic.survival.action.STOP_TRACKING"

        private const val CHANNEL_ID = "navigation_route_recording"
        private const val NOTIFICATION_ID = 8201
        private const val REQUEST_OPEN_APP = 8202
        private const val REQUEST_STOP = 8203

        @Volatile
        private var isTracking: Boolean = false

        fun isRunning(): Boolean = isTracking
    }
}
