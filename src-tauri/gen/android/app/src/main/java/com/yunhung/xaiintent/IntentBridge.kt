// @created 2026-12-01
// @description 提供受限的 Android 偏好和目标启动接口给 Tauri。
// @author yunhungo
package com.yunhung.xaiintent

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.view.WindowCompat
import app.tauri.annotation.Command
import app.tauri.annotation.TauriPlugin
import app.tauri.plugin.Invoke
import app.tauri.plugin.Plugin

@TauriPlugin
class IntentBridge(private val host: Activity) : Plugin(host) {
    @Command
    fun state(invoke: Invoke) = onMain(invoke) {
        invoke.resolve(ShortcutNotification.state(host))
    }

    @Command
    fun setNotification(invoke: Invoke) = onMain(invoke) {
        val enabled = invoke.getArgs().get("enabled") as? Boolean
            ?: return@onMain invoke.reject("无效的通知设置。")
        when {
            !enabled || ShortcutNotification.allowed(host) -> {
                ShortcutNotification.setEnabled(host, enabled)
                invoke.resolve(ShortcutNotification.state(host))
            }
            Build.VERSION.SDK_INT >= 33 && !ShortcutNotification.hasAsked(host) && host is MainActivity -> {
                ShortcutNotification.markAsked(host)
                host.requestNotificationPermission { granted ->
                    if (granted && ShortcutNotification.allowed(host)) ShortcutNotification.setEnabled(host, true)
                    invoke.resolve(ShortcutNotification.state(host))
                }
            }
            else -> {
                if (openSettings()) invoke.resolve(ShortcutNotification.state(host))
                else invoke.reject("无法打开系统通知设置。")
            }
        }
    }

    @Command
    fun setShortcut(invoke: Invoke) = onMain(invoke) {
        val args = invoke.getArgs()
        val enabled = args.get("enabled") as? Boolean
            ?: return@onMain invoke.reject("无效的快捷入口设置。")
        val target = ChatTargets.find(args.get("id") as? String)
        when {
            target == null -> invoke.reject("未知的聊天应用。")
            !ShortcutNotification.setSelected(host, target, enabled) -> invoke.reject("通知栏最多显示四个应用。")
            else -> invoke.resolve(ShortcutNotification.state(host))
        }
    }

    @Command
    fun openTarget(invoke: Invoke) = onMain(invoke) {
        val target = ChatTargets.find(invoke.getArgs().get("id") as? String)
        if (target != null && ChatTargets.launch(host, ChatTargets.launcher(host, target))) invoke.resolve()
        else invoke.reject("此设备无法打开聊天应用。")
    }

    @Command
    fun openNotificationSettings(invoke: Invoke) = onMain(invoke) {
        if (openSettings()) invoke.resolve()
        else invoke.reject("无法打开系统通知设置。")
    }

    @Command
    fun openAccessibilitySettings(invoke: Invoke) = onMain(invoke) {
        if (Build.VERSION.SDK_INT >= 30 && ChatTargets.launch(host, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))) {
            invoke.resolve()
        } else {
            invoke.reject("无法打开系统无障碍设置。")
        }
    }

    @Command
    fun setSystemBars(invoke: Invoke) = onMain(invoke) {
        val dark = invoke.getArgs().get("dark") as? Boolean
            ?: return@onMain invoke.reject("无效的外观设置。")
        val insets = WindowCompat.getInsetsController(host.window, host.window.decorView)
        insets.isAppearanceLightStatusBars = !dark
        insets.isAppearanceLightNavigationBars = !dark
        invoke.resolve()
    }

    private fun openSettings() = ChatTargets.launch(host, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, host.packageName))

    private fun onMain(invoke: Invoke, work: () -> Unit) {
        host.runOnUiThread {
            try {
                work()
            } catch (_: Exception) {
                invoke.reject("Android 操作失败，请重试。")
            }
        }
    }
}
