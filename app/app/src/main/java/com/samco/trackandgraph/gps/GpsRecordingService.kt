package com.samco.trackandgraph.gps

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.samco.trackandgraph.R
import com.samco.trackandgraph.navigation.PendingIntentProvider
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@AndroidEntryPoint
class GpsRecordingService : Service(), LocationListener {
    @Inject
    lateinit var repository: GpsTraceRepository

    @Inject
    lateinit var pendingIntentProvider: PendingIntentProvider

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var locationManager: LocationManager? = null
    private var listening = false
    private var foregroundStarted = false

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopRecording()
            return START_NOT_STICKY
        }
        if (!hasLocationPermission()) {
            stopRecording()
            return START_NOT_STICKY
        }

        startForegroundWithNotification()
        val explicitStart = intent?.action == ACTION_START
        serviceScope.launch {
            try {
                val current = repository.load()
                if (explicitStart && current?.isRecording != true) {
                    repository.startRecording(System.currentTimeMillis())
                } else if (current?.isRecording != true) {
                    stopService()
                    return@launch
                }
                if (!hasLocationPermission()) {
                    repository.stopRecording()
                    stopService()
                    return@launch
                }
                registerLocationUpdates()
            } catch (t: Throwable) {
                Timber.e(t, "Unable to start GPS recording")
                stopService()
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onLocationChanged(location: Location) {
        val point = GpsPoint(
            latitude = location.latitude,
            longitude = location.longitude,
            timestamp = if (location.time > 0) location.time else System.currentTimeMillis(),
            altitudeMeters = if (location.hasAltitude()) location.altitude else null,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
        )
        serviceScope.launch {
            try {
                repository.addPoint(point)
            } catch (t: Throwable) {
                Timber.e(t, "Unable to save GPS point")
                stopRecording()
            }
        }
    }

    override fun onProviderEnabled(provider: String) = Unit

    override fun onProviderDisabled(provider: String) = Unit

    override fun onDestroy() {
        removeLocationUpdates()
        serviceScope.cancel()
        super.onDestroy()
    }

    @SuppressLint("MissingPermission")
    private fun registerLocationUpdates() {
        if (listening) return
        val manager = locationManager ?: return
        val fineLocationGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val providers = buildList {
            if (fineLocationGranted && manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }
        val provider = providers.firstOrNull()
        if (provider == null) {
            Timber.w("No enabled location provider")
            stopRecording()
            return
        }
        try {
            manager.getLastKnownLocation(provider)?.let(::onLocationChanged)
            manager.requestLocationUpdates(provider, LOCATION_INTERVAL_MS, LOCATION_DISTANCE_METERS, this)
            listening = true
        } catch (e: SecurityException) {
            Timber.e(e, "Location permission was denied")
            stopRecording()
        } catch (e: IllegalArgumentException) {
            Timber.e(e, "Location provider is unavailable")
            stopRecording()
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    private fun removeLocationUpdates() {
        if (listening) {
            locationManager?.removeUpdates(this)
            listening = false
        }
    }

    private fun startForegroundWithNotification() {
        if (foregroundStarted) return
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.timer_notification_icon)
            .setContentTitle(getString(R.string.gps_recording_notification_title))
            .setContentText(getString(R.string.gps_recording_notification_text))
            .setContentIntent(pendingIntentProvider.getMainActivityPendingIntent(false))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        foregroundStarted = true
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.gps_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
            channel.setSound(null, null)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun stopRecording() {
        removeLocationUpdates()
        serviceScope.launch {
            try {
                repository.stopRecording()
            } catch (t: Throwable) {
                Timber.e(t, "Unable to stop GPS recording")
            }
            stopService()
        }
    }

    @Suppress("DEPRECATION")
    private fun stopService() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        foregroundStarted = false
        stopSelf()
    }

    companion object {
        const val ACTION_START = "com.samco.trackandgraph.action.START_GPS_RECORDING"
        const val ACTION_STOP = "com.samco.trackandgraph.action.STOP_GPS_RECORDING"
        private const val CHANNEL_ID = "GPS_RECORDING_CHANNEL"
        private const val NOTIFICATION_ID = 7341
        private const val LOCATION_INTERVAL_MS = 5_000L
        private const val LOCATION_DISTANCE_METERS = 2f
    }
}
