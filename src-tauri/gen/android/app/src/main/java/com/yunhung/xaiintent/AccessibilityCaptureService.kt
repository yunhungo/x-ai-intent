// @created 2026-12-01
// @description 在用户点击通知快捷图标后截取单帧，不监听屏幕内容变化。
// @author yunhungo
package com.yunhung.xaiintent

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import androidx.annotation.RequiresApi
import java.io.File
import kotlin.math.roundToInt

@RequiresApi(30)
class AccessibilityCaptureService : AccessibilityService() {
    companion object {
        internal var connected: AccessibilityCaptureService? = null
            private set

        internal fun status(context: Context): String {
            val manager = context.getSystemService(AccessibilityManager::class.java)
            val enabled = manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { info ->
                    val service = info.resolveInfo.serviceInfo
                    service.packageName == context.packageName && service.name == AccessibilityCaptureService::class.java.name
                }
            return if (enabled) "on" else "off"
        }
    }

    private var capturing = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        if (connected === this) connected = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (connected === this) connected = null
        super.onDestroy()
    }

    internal fun capture(isCurrent: () -> Boolean, onResult: (File?) -> Unit) {
        if (connected !== this || capturing || !isCurrent()) {
            onResult(null)
            return
        }
        capturing = true
        val app = applicationContext
        fun complete(file: File?) {
            capturing = false
            if (connected === this && isCurrent()) {
                onResult(file)
            } else {
                file?.let { Attachments.remove(app, it) }
                onResult(null)
            }
        }
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
                override fun onSuccess(result: ScreenshotResult) {
                    if (connected !== this@AccessibilityCaptureService || !isCurrent()) {
                        result.hardwareBuffer.close()
                        complete(null)
                        return
                    }
                    Thread({
                        val file = runCatching { writeScreenshot(app, result) }.getOrNull()
                        mainExecutor.execute { complete(file) }
                    }, "accessibility-screen-frame").start()
                }

                override fun onFailure(errorCode: Int) = complete(null)
            })
        } catch (_: RuntimeException) {
            complete(null)
        }
    }

    private fun writeScreenshot(context: Context, result: ScreenshotResult): File? = result.hardwareBuffer.use { buffer ->
        val hardware = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace) ?: return null
        var scaled = hardware
        var software: Bitmap? = null
        try {
            val edge = maxOf(hardware.width, hardware.height)
            if (edge > Attachments.MAX_SCREENSHOT_EDGE) {
                val scale = Attachments.MAX_SCREENSHOT_EDGE.toDouble() / edge
                scaled = Bitmap.createScaledBitmap(hardware, (hardware.width * scale).roundToInt().coerceAtLeast(1),
                    (hardware.height * scale).roundToInt().coerceAtLeast(1), true)
            }
            if (scaled.config == Bitmap.Config.HARDWARE) {
                software = scaled.copy(Bitmap.Config.ARGB_8888, false) ?: return null
            }
            Attachments.write(context, software ?: scaled)
        } finally {
            software?.recycle()
            if (scaled !== hardware) scaled.recycle()
            hardware.recycle()
        }
    }
}
