// @created 2026-12-01
// @description 承载 Tauri WebView 并管理通知权限回调。
// @author yunhungo
package com.yunhung.xaiintent

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts

class MainActivity : TauriActivity() {
    private var notificationResult: ((Boolean) -> Unit)? = null
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val callback = notificationResult
        notificationResult = null
        callback?.invoke(granted)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
    }

    internal fun requestNotificationPermission(callback: (Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT < 33 || notificationResult != null) {
            callback(false)
            return
        }
        notificationResult = callback
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
