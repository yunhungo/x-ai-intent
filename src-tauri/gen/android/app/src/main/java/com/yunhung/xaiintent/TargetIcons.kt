// @created 2026-12-01
// @description 优先使用系统桌面入口的图标，并为未安装应用提供字标。
// @author yunhungo
package com.yunhung.xaiintent

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.Base64
import android.util.LruCache
import java.io.ByteArrayOutputStream

internal class InstalledTargetIcon(val bitmap: Bitmap) {
    val pngBase64: String? by lazy {
        val bytes = ByteArrayOutputStream()
        if (bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes)) {
            Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
        } else {
            null
        }
    }
}

internal object TargetIcons {
    private const val SIZE = 64
    private data class CacheKey(
        val packageName: String, val launcher: String?, val updatedAt: Long, val density: Int, val uiMode: Int,
    )
    private val cache = LruCache<CacheKey, InstalledTargetIcon>(ChatTargets.all.size)

    @Suppress("DEPRECATION")
    fun installed(context: Context, target: ChatTarget): InstalledTargetIcon? {
        val manager = context.packageManager
        val configuration = context.resources.configuration
        for (packageName in target.packages) {
            val packageInfo = try {
                manager.getPackageInfo(packageName, 0)
            } catch (_: PackageManager.NameNotFoundException) {
                continue
            }
            val appInfo = packageInfo.applicationInfo ?: continue
            val launcher = manager.getLaunchIntentForPackage(packageName)?.component
            val key = CacheKey(
                packageName, launcher?.className, packageInfo.lastUpdateTime, configuration.densityDpi, configuration.uiMode,
            )
            cache.get(key)?.let { return it }
            val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            try {
                val drawable = if (launcher == null) {
                    appInfo.loadIcon(manager)
                } else {
                    try {
                        manager.getActivityIcon(launcher)
                    } catch (_: PackageManager.NameNotFoundException) {
                        appInfo.loadIcon(manager)
                    }
                }
                drawable.setBounds(0, 0, SIZE, SIZE)
                drawable.draw(Canvas(bitmap))
            } catch (_: RuntimeException) {
                bitmap.recycle()
                continue
            }
            return InstalledTargetIcon(bitmap).also { cache.put(key, it) }
        }
        return null
    }

    fun fallback(target: ChatTarget): Bitmap {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = target.color }
        canvas.drawRoundRect(0f, 0f, SIZE.toFloat(), SIZE.toFloat(), 16f, 16f, paint)
        paint.color = Color.WHITE
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = 35f
        paint.textAlign = Paint.Align.CENTER
        val center = SIZE / 2f
        canvas.drawText(target.mark, center, center - (paint.ascent() + paint.descent()) / 2, paint)
        return bitmap
    }
}
