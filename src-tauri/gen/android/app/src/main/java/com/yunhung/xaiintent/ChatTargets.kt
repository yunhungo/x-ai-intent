// @created 2026-12-01
// @description 维护聊天目标白名单，解析系统图片入口和启动入口。
// @author yunhungo
package com.yunhung.xaiintent

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

internal data class ChatTarget(
    val id: String,
    val name: String,
    val packages: List<String>,
    val mark: String,
    val color: Int,
    val preferredImageActivity: String? = null,
)

internal object ChatTargets {
    const val MAX_SHORTCUTS = 4
    const val IMAGE_TYPE = "image/png"
    val defaultIds = setOf("deepseek", "chatgpt", "gemini", "doubao")
    private val imageActions = listOf(Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE)

    val all = listOf(
        ChatTarget("deepseek", "DeepSeek", listOf("com.deepseek.chat", "com.deepseek.chat.nov"), "D", 0xFF3356C6.toInt()),
        ChatTarget("chatgpt", "ChatGPT", listOf("com.openai.chatgpt"), "C", 0xFF18785D.toInt()),
        ChatTarget("gemini", "Gemini", listOf("com.google.android.apps.bard"), "G", 0xFF7046BE.toInt()),
        ChatTarget("doubao", "豆包", listOf("com.larus.nova"), "豆", 0xFFA05128.toInt()),
        ChatTarget("qianwen", "千问", listOf("com.aliyun.tongyi", "com.aliyun.tongyi.gp", "com.tongyi.intl", "ai.qwenlm.chat.android"),
            "千", 0xFF524BB9.toInt()),
        ChatTarget("kimi", "Kimi", listOf("com.moonshot.kimichat"), "K", 0xFF263C75.toInt(), "com.moonshot.kimichat.share.image"),
        ChatTarget("qingyan", "智谱清言", listOf("com.zhipuai.qingyan"), "智", 0xFF27647E.toInt()),
        ChatTarget("yuanbao", "腾讯元宝", listOf("com.tencent.hunyuan.app.chat"), "元", 0xFF26735B.toInt()),
        ChatTarget("wenxin", "文心", listOf("com.baidu.newapp"), "文", 0xFF3549A1.toInt()),
        ChatTarget("claude", "Claude", listOf("com.anthropic.claude"), "C", 0xFF9A4F36.toInt()),
        ChatTarget("grok", "Grok", listOf("ai.x.grok"), "X", 0xFF363940.toInt(), "ai.x.grok.main.GrokBotShareActivity"),
        ChatTarget("perplexity", "Perplexity", listOf("ai.perplexity.app.android"), "P", 0xFF236F73.toInt()),
    )

    fun find(id: String?) = all.find { it.id == id }

    @Suppress("DEPRECATION")
    fun imageShare(context: Context, target: ChatTarget, uri: Uri? = null): Intent? {
        for (packageName in target.packages) {
            for (action in imageActions) {
                val send = imageIntent(uri, action).setPackage(packageName)
                val receivers = context.packageManager.queryIntentActivities(send, PackageManager.MATCH_DEFAULT_ONLY)
                    .map { it.activityInfo }
                    .filter { it.exported && it.permission.isNullOrEmpty() }
                val receiver = receivers.firstOrNull { it.name == target.preferredImageActivity }
                    ?: receivers.firstOrNull() ?: continue
                return send.setComponent(ComponentName(receiver.packageName, receiver.name))
            }
        }
        return null
    }

    fun launcher(context: Context, target: ChatTarget): Intent? =
        target.packages.firstNotNullOfOrNull(context.packageManager::getLaunchIntentForPackage)

    fun imageIntent(uri: Uri? = null, action: String = Intent.ACTION_SEND): Intent = Intent(action).apply {
        type = IMAGE_TYPE
        if (uri != null) {
            if (action == Intent.ACTION_SEND_MULTIPLE) {
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(uri))
            } else {
                putExtra(Intent.EXTRA_STREAM, uri)
            }
            clipData = ClipData("Screenshot", arrayOf(IMAGE_TYPE), ClipData.Item(uri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun launch(activity: Activity, intent: Intent?): Boolean {
        if (intent == null) return false
        return try {
            activity.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun status(context: Context, enabled: Set<String>): JSONArray = JSONArray().apply {
        all.forEach { target ->
            val mode = when {
                imageShare(context, target) != null -> "direct"
                launcher(context, target) != null -> "manual"
                else -> "missing"
            }
            put(JSONObject().apply {
                put("id", target.id)
                put("name", target.name)
                put("mark", target.mark)
                put("iconPng", TargetIcons.installed(context, target)?.pngBase64)
                put("enabled", target.id in enabled)
                put("mode", mode)
            })
        }
    }
}
