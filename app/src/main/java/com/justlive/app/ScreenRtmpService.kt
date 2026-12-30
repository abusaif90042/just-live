package com.justlive.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.pedro.common.ConnectChecker
import com.pedro.encoder.input.sources.audio.MicrophoneSource
import com.pedro.encoder.input.sources.video.NoVideoSource
import com.pedro.encoder.input.sources.video.ScreenSource
import com.pedro.library.generic.GenericStream

class ScreenRtmpService : Service(), ConnectChecker {
    private var projection: MediaProjection? = null
    private lateinit var stream: GenericStream

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        stream = GenericStream(this, this, NoVideoSource(), MicrophoneSource())
        stream.getGlInterface().setForceRender(true, 15)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Just Live screen sharing")
            .setContentText("Your phone screen is being streamed")
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else startForeground(NOTIFICATION_ID, notification)

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java) else @Suppress("DEPRECATION") intent?.getParcelableExtra(EXTRA_DATA)
        val endpoint = intent?.getStringExtra(EXTRA_ENDPOINT).orEmpty()
        if (resultCode == 0 || data == null || !(endpoint.startsWith("rtmp://") || endpoint.startsWith("rtmps://"))) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data)
            val prepared = stream.prepareVideo(720, 1280, 2_000_000, rotation = 90) &&
                stream.prepareAudio(32000, true, 128000)
            if (!prepared) {
                stopSelf()
                return START_NOT_STICKY
            }
            stream.changeVideoSource(ScreenSource(applicationContext, projection!!))
            stream.startStream(endpoint)
        } catch (_: Exception) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (::stream.isInitialized) {
            if (stream.isStreaming) stream.stopStream()
            stream.release()
        }
        projection?.stop()
        projection = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onConnectionStarted(url: String) {}
    override fun onConnectionSuccess() {}
    override fun onNewBitrate(bitrate: Long) {}
    override fun onConnectionFailed(reason: String) { stopSelf() }
    override fun onDisconnect() { stopSelf() }
    override fun onAuthError() { stopSelf() }
    override fun onAuthSuccess() {}

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Just Live screen stream", NotificationManager.IMPORTANCE_LOW))
        }
    }

    companion object {
        private const val CHANNEL_ID = "just_live_screen_stream"
        private const val NOTIFICATION_ID = 9102
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "projection_data"
        const val EXTRA_ENDPOINT = "rtmp_endpoint"
    }
}