/*
 * SPDX-FileCopyrightText: Aura Camera contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package dev.anish.auracamera.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.anish.auracamera.CameraActivity
import dev.anish.auracamera.R

/**
 * Keeps an active video recording alive when CameraActivity is no longer in the
 * foreground.
 *
 * Android only allows background camera and microphone access from a
 * foreground service with the camera and microphone service types. The service
 * also holds a partial wake lock so encoding continues with the screen off.
 */
class VideoRecordingService : Service() {
    companion object {
        private val LOG_TAG = VideoRecordingService::class.simpleName!!

        private const val ACTION_START =
            "dev.anish.auracamera.action.START_VIDEO_RECORDING"
        private const val ACTION_STOP =
            "dev.anish.auracamera.action.STOP_VIDEO_RECORDING"
        private const val EXTRA_MICROPHONE = "microphone"

        private const val CHANNEL_ID = "video_recording"
        private const val NOTIFICATION_ID = 1001

        /**
         * Set by the active recording session. Invoked when the user taps the
         * Stop action on the recording notification.
         */
        var onStopRequested: (() -> Unit)? = null

        fun start(context: Context, useMicrophone: Boolean) {
            val intent = Intent(context, VideoRecordingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MICROPHONE, useMicrophone)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, VideoRecordingService::class.java))
            onStopRequested = null
        }
    }

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            val stop = onStopRequested
            if (stop != null) {
                stop.invoke()
            } else {
                stopSelf()
            }
            return START_NOT_STICKY
        }

        val useMicrophone = intent?.getBooleanExtra(EXTRA_MICROPHONE, false) == true

        try {
            startForegroundCompat(buildNotification(), useMicrophone)
        } catch (exception: RuntimeException) {
            Log.e(LOG_TAG, "Unable to start foreground service", exception)
            stopSelf()
            return START_NOT_STICKY
        }

        acquireWakeLock()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        releaseWakeLock()
        onStopRequested = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat(notification: Notification, useMicrophone: Boolean) {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                if (useMicrophone) {
                    types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                }
                startForeground(NOTIFICATION_ID, notification, types)
            }

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA,
                )
            }

            else -> {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun buildNotification(): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        } ?: Intent(this, CameraActivity::class.java)

        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, VideoRecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_videocam)
            .setColor(ContextCompat.getColor(this, R.color.pixel_accent_light))
            .setContentTitle(getString(R.string.video_recording_notification_title))
            .setContentText(getString(R.string.video_recording_notification_text))
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(true)
            .setWhen(System.currentTimeMillis())
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(
                R.drawable.ic_stop,
                getString(R.string.video_recording_notification_stop),
                stopIntent,
            )
            .build()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.video_recording_notification_channel),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.video_recording_notification_channel_description)
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(channel)
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) {
            return
        }

        val powerManager = getSystemService(PowerManager::class.java)
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "AuraCamera:VideoRecording",
        ).apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
            }
        }
        wakeLock = null
    }
}
