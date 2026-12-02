// @created 2026-12-01
// @description 从通知触发单次截图，向选中的聊天应用交接图片。
// @author yunhungo
package com.yunhung.xaiintent

import android.app.Activity
import android.app.AlertDialog
import android.app.KeyguardManager
import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ResultReceiver
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import java.io.File

class CaptureActivity : ComponentActivity() {
    companion object {
        internal const val TARGET = "chat-target"
    }

    private var target: ChatTarget? = null
    private var capturing = false
    private var pendingFilename: String? = null
    private val handler = Handler(Looper.getMainLooper())
    private var accessibility: AccessibilityCaptureService? = null
    private var accessibilityStarted = false
    private val takeAccessibleFrame = Runnable { captureAccessibleFrame() }
    private val accessibilityTimeout = Runnable { showAndFinish(R.string.capture_failed) }
    private val consent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val authorization = result.data
        if (result.resultCode != Activity.RESULT_OK || authorization == null) {
            showAndFinish(R.string.capture_cancelled)
        } else {
            capture(result.resultCode, authorization)
        }
    }
    private val receiver = object : ResultReceiver(handler) {
        override fun onReceiveResult(resultCode: Int, resultData: Bundle?) {
            if (isFinishing || isDestroyed) return
            capturing = false
            val name = resultData?.getString(ScreenCaptureService.FILENAME)
            if (resultCode != 1 || name == null) {
                showAndFinish(R.string.capture_failed)
                return
            }
            pendingFilename = name
            shareWhenVisible()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        target = ChatTargets.find(intent.getStringExtra(TARGET))
        val app = target
        if (app == null || app.id !in ShortcutNotification.selected(this) || !ShortcutNotification.isEnabled(this)) {
            finishAndRemoveTask()
            return
        }
        if (ChatTargets.imageShare(this, app) == null && ChatTargets.launcher(this, app) == null) {
            showAndFinish(R.string.target_missing, app.name)
            return
        }
        // A recreated capture never reuses an independent service's projection authorization.
        if (savedInstanceState != null) {
            finishAndRemoveTask()
            return
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val service = AccessibilityCaptureService.connected
            if (service != null) {
                accessibility = service
                handler.postDelayed(accessibilityTimeout, 4_000)
                return
            }
        }
        val manager = getSystemService(MediaProjectionManager::class.java)
        val request = if (Build.VERSION.SDK_INT >= 34) {
            manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else {
            manager.createScreenCaptureIntent()
        }
        consent.launch(request)
    }

    @Suppress("DEPRECATION")
    private fun capture(resultCode: Int, authorization: Intent) {
        if (isFinishing || isDestroyed) return
        val bounds = if (Build.VERSION.SDK_INT >= 30) {
            windowManager.maximumWindowMetrics.bounds
        } else {
            val size = android.graphics.Point()
            windowManager.defaultDisplay.getRealSize(size)
            android.graphics.Rect(0, 0, size.x, size.y)
        }
        try {
            capturing = true
            startForegroundService(Intent(this, ScreenCaptureService::class.java)
                .putExtra(ScreenCaptureService.CONSENT, authorization)
                .putExtra(ScreenCaptureService.RESULT_CODE, resultCode)
                .putExtra(ScreenCaptureService.RECEIVER, receiver)
                .putExtra(ScreenCaptureService.WIDTH, bounds.width())
                .putExtra(ScreenCaptureService.HEIGHT, bounds.height()))
        } catch (_: Exception) {
            capturing = false
            showAndFinish(R.string.capture_failed)
        }
    }

    override fun onResume() {
        super.onResume()
        scheduleAccessibleFrame()
        shareWhenVisible()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        scheduleAccessibleFrame()
    }

    private fun scheduleAccessibleFrame() {
        if (accessibility == null || accessibilityStarted) return
        handler.removeCallbacks(takeAccessibleFrame)
        if (canTakeAccessibleFrame()) {
            // Let the notification shade finish closing before capturing the screen beneath it.
            handler.postDelayed(takeAccessibleFrame, 300)
        }
    }

    private fun canTakeAccessibleFrame(): Boolean = !isFinishing && !isDestroyed && hasWindowFocus()
        && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        && !getSystemService(KeyguardManager::class.java).isKeyguardLocked

    private fun captureAccessibleFrame() {
        if (Build.VERSION.SDK_INT < 30 || !canTakeAccessibleFrame()) return
        val service = accessibility ?: return
        accessibilityStarted = true
        service.capture(
            isCurrent = { accessibility === service && canTakeAccessibleFrame() },
        ) { file ->
            if (accessibility !== service || isFinishing || isDestroyed) return@capture
            clearAccessibleFrame()
            if (file == null) showAndFinish(R.string.capture_failed)
            else {
                pendingFilename = file.name
                shareWhenVisible()
            }
        }
    }

    private fun clearAccessibleFrame() {
        accessibility = null
        handler.removeCallbacks(takeAccessibleFrame)
        handler.removeCallbacks(accessibilityTimeout)
    }

    override fun onStop() {
        if (accessibility != null) {
            clearAccessibleFrame()
            finish()
        }
        if (capturing) {
            stopService(Intent(this, ScreenCaptureService::class.java))
            capturing = false
            finishAndRemoveTask()
        }
        super.onStop()
    }

    override fun onDestroy() {
        clearAccessibleFrame()
        super.onDestroy()
    }

    private fun shareWhenVisible() {
        val name = pendingFilename ?: return
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) || isFinishing) return
        pendingFilename = null
        val app = target ?: return
        val file = Attachments.available(this, name)
        if (file == null) {
            showAndFinish(R.string.capture_failed)
            return
        }
        val uri = Attachments.uri(this, file)
        val direct = ChatTargets.imageShare(this, app, uri)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (ChatTargets.launch(this, direct)) {
            // HyperOS can attach its launch confirmation to this task before opening the recipient.
            finish()
        } else {
            showManualShare(app, file, ChatTargets.imageIntent(uri))
        }
    }

    private fun showManualShare(app: ChatTarget, file: File, intent: Intent) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.manual_title, app.name))
            .setMessage(R.string.manual_description)
            .setPositiveButton(R.string.manual_save_open) { _, _ -> saveAndOpen(app, file) }
            .setNeutralButton(R.string.manual_system_share) { _, _ ->
                val chooser = Intent.createChooser(intent, getString(R.string.share_title))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (ChatTargets.launch(this, chooser)) finish()
                else showAndFinish(R.string.capture_failed)
            }
            .setNegativeButton(android.R.string.cancel) { _, _ -> discard(file) }
            .setOnCancelListener { discard(file) }
            .show()
    }

    private fun discard(file: File) {
        Attachments.remove(applicationContext, file)
        finishAndRemoveTask()
    }

    private fun saveAndOpen(app: ChatTarget, file: File) {
        Thread({
            val saved = runCatching { Attachments.saveToPhotos(applicationContext, file) }.isSuccess
            handler.post {
                if (!saved) {
                    showAndFinish(R.string.manual_save_failed)
                    return@post
                }
                val opened = !isFinishing && !isDestroyed
                    && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
                    && ChatTargets.launch(this, ChatTargets.launcher(this, app))
                Attachments.remove(applicationContext, file)
                showAndFinish(if (opened) R.string.manual_saved else R.string.manual_open_failed)
            }
        }, "save-screenshot-to-photos").start()
    }

    private fun showAndFinish(message: Int, vararg args: Any) {
        Toast.makeText(applicationContext, getString(message, *args), Toast.LENGTH_SHORT).show()
        finish()
    }
}
