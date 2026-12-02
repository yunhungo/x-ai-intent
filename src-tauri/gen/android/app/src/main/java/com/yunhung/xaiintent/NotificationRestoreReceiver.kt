// @created 2026-12-01
// @description 开机或应用更新后恢复已开启的系统通知。
// @author yunhungo
package com.yunhung.xaiintent

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class NotificationRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            ShortcutNotification.refresh(context)
        }
    }
}
