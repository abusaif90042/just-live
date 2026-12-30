package com.justlive.app

import android.content.Context
import android.view.SurfaceHolder
import com.pedro.common.ConnectChecker
import com.pedro.library.rtmp.RtmpCamera2
import com.pedro.library.view.OpenGlView

class CameraRtmpEngine(
    context: Context,
    private val onStatus: (String) -> Unit
) : ConnectChecker, SurfaceHolder.Callback {

    private var camera: RtmpCamera2? = null
    private var previewStarted = false

    fun attach(view: OpenGlView) {
        if (camera != null) return
        view.holder.addCallback(this)
        camera = RtmpCamera2(view, this).apply {
            getStreamClient().setReTries(5)
        }
    }

    fun start(rtmpUrl: String, landscape: Boolean, quality: String): Boolean {
        val current = camera ?: run {
            onStatus("Camera preview ready hone ka intezar karein.")
            return false
        }
        if (current.isStreaming) return true
        val base = when (quality) {
            "480p" -> Triple(854, 480, 1_200_000)
            "1080p" -> Triple(1920, 1080, 4_500_000)
            else -> Triple(1280, 720, 2_500_000)
        }
        val width = if (landscape) base.first else base.second
        val height = if (landscape) base.second else base.first
        if (!current.prepareAudio() || !current.prepareVideo(width, height, base.third)) {
            onStatus("Is phone par audio/video encoder prepare nahi hua.")
            return false
        }
        current.startStream(rtmpUrl)
        onStatus("YouTube RTMP connection ho raha hai…")
        return true
    }

    fun stop() {
        camera?.let {
            if (it.isStreaming) it.stopStream()
            if (previewStarted) it.stopPreview()
        }
        previewStarted = false
    }

    fun switchCamera() {
        camera?.switchCamera()
    }

    fun release() {
        stop()
        camera = null
    }

    override fun surfaceCreated(holder: SurfaceHolder) {}

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        if (!previewStarted) {
            camera?.startPreview()
            previewStarted = true
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        stop()
    }

    override fun onConnectionStarted(url: String) { onStatus("YouTube se connection shuru…") }
    override fun onConnectionSuccess() { onStatus("RTMP connected. YouTube stream receive kar raha hai.") }
    override fun onConnectionFailed(reason: String) { onStatus("Streaming connection failed: $reason") }
    override fun onNewBitrate(bitrate: Long) { onStatus("Live upload: ${bitrate / 1000} kbps") }
    override fun onDisconnect() { onStatus("Streaming disconnect ho gayi.") }
    override fun onAuthError() { onStatus("RTMP authentication error.") }
    override fun onAuthSuccess() { onStatus("RTMP authentication successful.") }
}
