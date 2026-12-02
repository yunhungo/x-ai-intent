// @created 2026-12-01
// @description 用短生命周期前台服务获取单帧截图并在后台线程编码。
// @author yunhungo
package com.yunhung.xaiintent

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.ResultReceiver
import androidx.core.content.IntentCompat
import kotlin.math.roundToInt

class ScreenCaptureService : Service() {
    companion object {
        internal const val CONSENT = "consent"
        internal const val RESULT_CODE = "resultCode"
        internal const val RECEIVER = "receiver"
        internal const val FILENAME = "filename"
        internal const val WIDTH = "width"
        internal const val HEIGHT = "height"
        private const val CHANNEL = "capture-in-progress"
        private const val NOTIFICATION_ID = 102
    }

    private val thread = HandlerThread("one-screen-frame")
    private lateinit var worker: Handler
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var receiver: ResultReceiver? = null
    private var completed = false
    private var accepted = false
    @Volatile private var destroyed = false

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            if (projection != null) complete(null)
        }

        override fun onCapturedContentResize(width: Int, height: Int) {
            val now = reader ?: return
            val (newWidth, newHeight) = size(width, height)
            if (now.width == newWidth && now.height == newHeight) return
            try {
                attachReader(newWidth, newHeight)
            } catch (_: Exception) {
                complete(null)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        thread.start()
        worker = Handler(thread.looper)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (accepted) return START_NOT_STICKY
        val authorization = intent?.let { IntentCompat.getParcelableExtra(it, CONSENT, Intent::class.java) }
        val callback = intent?.let { IntentCompat.getParcelableExtra(it, RECEIVER, ResultReceiver::class.java) }
        if (intent == null || authorization == null || callback == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        accepted = true
        try {
            startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            val resultCode = intent.getIntExtra(RESULT_CODE, 0)
            val width = intent.getIntExtra(WIDTH, 0)
            val height = intent.getIntExtra(HEIGHT, 0)
            worker.post {
                receiver = callback
                // Permission and shade transitions must finish before the first captured frame.
                worker.postDelayed({ begin(resultCode, authorization, width, height) }, 475)
                worker.postDelayed({ complete(null) }, 5_000)
            }
        } catch (_: Exception) {
            callback.send(0, null)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.capture_channel),
            NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_capture)
            .setContentTitle(getString(R.string.capture_in_progress))
            .setShowWhen(false)
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_SECRET)
            .build()
    }

    private fun begin(resultCode: Int, authorization: Intent, width: Int, height: Int) {
        if (destroyed || completed) return
        try {
            val session = getSystemService(MediaProjectionManager::class.java)
                .getMediaProjection(resultCode, authorization) ?: error("Capture authorization unavailable")
            projection = session
            session.registerCallback(projectionCallback, worker)
            val (w, h) = size(width, height)
            val surface = attachReader(w, h)
            display = session.createVirtualDisplay(
                "x-ai-intent", w, h, resources.displayMetrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, surface.surface, null, worker,
            )
        } catch (_: Exception) {
            complete(null)
        }
    }

    private fun size(width: Int, height: Int): Pair<Int, Int> {
        require(width > 0 && height > 0)
        val scale = minOf(1.0, Attachments.MAX_SCREENSHOT_EDGE.toDouble() / maxOf(width, height))
        return (width * scale).roundToInt().coerceAtLeast(1) to (height * scale).roundToInt().coerceAtLeast(1)
    }

    private fun attachReader(width: Int, height: Int): ImageReader {
        val next = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        val previous = reader
        reader = next
        try {
            display?.resize(width, height, resources.displayMetrics.densityDpi)
            display?.surface = next.surface
            next.setOnImageAvailableListener(::onFrame, worker)
        } finally {
            previous?.close()
        }
        return next
    }

    private fun onFrame(source: ImageReader) {
        if (source !== reader || completed || destroyed) return
        try {
            val image = source.acquireLatestImage() ?: return
            val bitmap = image.use(::bitmapFrom)
            releaseProjection()
            val filename = try {
                val file = Attachments.write(applicationContext, bitmap)
                if (destroyed) {
                    Attachments.remove(applicationContext, file)
                    null
                } else file.name
            } finally {
                bitmap.recycle()
            }
            complete(filename)
        } catch (_: Exception) {
            complete(null)
        }
    }

    private fun bitmapFrom(image: Image): Bitmap {
        val plane = image.planes[0]
        val rowWidth = plane.rowStride / plane.pixelStride
        val padded = Bitmap.createBitmap(rowWidth, image.height, Bitmap.Config.ARGB_8888)
        try {
            padded.copyPixelsFromBuffer(plane.buffer)
            if (rowWidth == image.width) return padded
            return Bitmap.createBitmap(padded, 0, 0, image.width, image.height).also { padded.recycle() }
        } catch (failure: Exception) {
            padded.recycle()
            throw failure
        }
    }

    private fun releaseProjection() {
        display?.release()
        display = null
        reader?.close()
        reader = null
        val session = projection
        projection = null
        session?.unregisterCallback(projectionCallback)
        session?.stop()
    }

    private fun complete(filename: String?) {
        if (completed) return
        completed = true
        worker.removeCallbacksAndMessages(null)
        releaseProjection()
        receiver?.send(if (filename == null) 0 else 1, filename?.let { Bundle().apply { putString(FILENAME, it) } })
        receiver = null
        stopSelf()
    }

    override fun onDestroy() {
        destroyed = true
        worker.post {
            complete(null)
            thread.quitSafely()
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
