// @created 2026-12-01
// @description 保存快捷入口偏好并构造通知栏里的横排应用按钮。
// @author yunhungo
package com.yunhung.xaiintent

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import app.tauri.plugin.JSObject

internal object ShortcutNotification {
    private const val CHANNEL = "capture-shortcuts"
    private const val ID = 101
    private const val PREFS = "shortcuts"
    private const val ENABLED = "enabled"
    private const val TARGETS = "targets"
    private const val ASKED = "permission-asked"
    @Volatile private var systemRequiresExpansion: Boolean? = null

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context) = prefs(context).getBoolean(ENABLED, false)

    fun selected(context: Context): Set<String> {
        val saved = prefs(context).getStringSet(TARGETS, null)
        return ChatTargets.all.filter { it.id in (saved ?: ChatTargets.defaultIds) }.map { it.id }.toSet()
    }

    fun hasAsked(context: Context) = prefs(context).getBoolean(ASKED, false)

    fun markAsked(context: Context) {
        prefs(context).edit().putBoolean(ASKED, true).apply()
    }

    fun allowed(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        return manager.areNotificationsEnabled()
            && manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(ENABLED, enabled).apply()
        refresh(context)
    }

    fun setSelected(context: Context, target: ChatTarget, enabled: Boolean): Boolean {
        val current = selected(context)
        val next = if (enabled) current + target.id else current - target.id
        if (next.size > ChatTargets.MAX_SHORTCUTS) return false
        val wasPosted = posted(context)
        prefs(context).edit().putStringSet(TARGETS, next).apply()
        if (wasPosted || (current.isEmpty() && next.isNotEmpty())) refresh(context)
        return true
    }

    private fun posted(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java).activeNotifications.any { it.id == ID }

    fun state(context: Context): JSObject = JSObject().apply {
        val enabled = selected(context)
        put("enabled", isEnabled(context))
        put("allowed", allowed(context))
        put("posted", posted(context))
        put("accessibilityCapture", if (Build.VERSION.SDK_INT >= 30) AccessibilityCaptureService.status(context) else "unsupported")
        put("targets", ChatTargets.status(context, enabled))
    }

    fun refresh(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val enabled = selected(context)
        if (!isEnabled(context) || enabled.isEmpty() || !allowed(context)) {
            manager.cancel(ID)
            return
        }
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL, context.getString(R.string.shortcut_channel), NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.shortcut_description)
            setShowBadge(false)
        })
        val views = RemoteViews(context.packageName, R.layout.notification_shortcuts)
        // System UI can reapply these actions to an existing row.
        views.removeAllViews(R.id.shortcut_row)
        ChatTargets.all.forEachIndexed { index, target ->
            if (target.id in enabled) views.addView(R.id.shortcut_row, renderTarget(context, target, index))
        }
        val settings = PendingIntent.getActivity(context, ID,
            Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_pigeon)
            .setContentIntent(settings)
            .setCustomContentView(views)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .apply {
                if (requiresExpandedView(context)) setCustomBigContentView(views)
            }
            .build()
        manager.notify(ID, notification)
    }

    @Suppress("DEPRECATION")
    private fun requiresExpandedView(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        systemRequiresExpansion?.let { return it }
        // If the system creates an expanded state anyway, keep the shortcut row usable there.
        val required = Notification.Builder(context, CHANNEL)
            .setCustomContentView(RemoteViews(context.packageName, R.layout.notification_shortcuts))
            .createBigContentView() != null
        systemRequiresExpansion = required
        return required
    }

    private fun renderTarget(context: Context, target: ChatTarget, index: Int): RemoteViews {
        val capture = Intent(context, CaptureActivity::class.java).putExtra(CaptureActivity.TARGET, target.id)
        val pending = PendingIntent.getActivity(context, 200 + index, capture, PendingIntent.FLAG_IMMUTABLE)
        val icon = TargetIcons.installed(context, target)?.bitmap ?: TargetIcons.fallback(target)
        return RemoteViews(context.packageName, R.layout.notification_shortcut).apply {
            setImageViewBitmap(R.id.shortcut_icon, icon)
            setContentDescription(R.id.shortcut_button, "截图并打开 ${target.name}")
            setOnClickPendingIntent(R.id.shortcut_button, pending)
        }
    }
}
