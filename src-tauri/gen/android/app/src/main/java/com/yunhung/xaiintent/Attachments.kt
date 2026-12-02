// @created 2026-12-01
// @description 管理截图缓存、限时只读 URI 和用户主动保存到相册的操作。
// @author yunhungo
package com.yunhung.xaiintent

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.TimeUnit

internal object Attachments {
    const val MAX_SCREENSHOT_EDGE = 2560
    private val lifetime = TimeUnit.HOURS.toMillis(1)
    private val namePattern = Regex("capture-[0-9]+[.]png")
    private const val cleanupId = 472
    private const val maxFiles = 8

    private fun directory(context: Context) = File(context.cacheDir, "captures")

    fun file(context: Context, name: String?): File? =
        name?.takeIf(namePattern::matches)?.let { File(directory(context), it) }

    fun available(context: Context, name: String?): File? =
        file(context, name)?.takeIf { it.isFile && remaining(it) > 0 }

    private fun remaining(file: File) = file.lastModified() + lifetime - System.currentTimeMillis()

    fun uri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    @Synchronized
    fun write(context: Context, bitmap: Bitmap): File {
        val root = directory(context)
        if (!root.isDirectory && !root.mkdirs()) throw IOException("Cache unavailable")
        val file = File.createTempFile("capture-", ".png", root)
        try {
            file.outputStream().buffered().use {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException("Screenshot encoding failed")
            }
            cleanup(context)
            return file
        } catch (failure: Exception) {
            file.delete()
            throw failure
        }
    }

    @Synchronized
    fun cleanup(context: Context) {
        val keep = directory(context).listFiles().orEmpty().filter { namePattern.matches(it.name) }
            .sortedByDescending(File::lastModified)
            .filterIndexed { index, file ->
                if (index < maxFiles && remaining(file) > 0) true
                else {
                    remove(context, file)
                    false
                }
            }
        val scheduler = context.getSystemService(JobScheduler::class.java)
        if (keep.isEmpty()) {
            scheduler.cancel(cleanupId)
        } else {
            val delay = keep.minOf(::remaining).coerceAtLeast(1_000)
            scheduler.schedule(JobInfo.Builder(cleanupId, ComponentName(context, AttachmentCleanupJob::class.java))
                .setMinimumLatency(delay)
                .setOverrideDeadline(delay + TimeUnit.MINUTES.toMillis(10))
                .setPersisted(true)
                .build())
        }
    }

    fun remove(context: Context, file: File) {
        context.revokeUriPermission(uri(context, file), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        file.delete()
    }

    fun saveToPhotos(context: Context, file: File) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "x-ai-intent-${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, ChatTargets.IMAGE_TYPE)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/x-ai-intent")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val photo = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("MediaStore unavailable")
        try {
            val output = resolver.openOutputStream(photo) ?: throw IOException("Media file unavailable")
            output.use { stream -> file.inputStream().use { it.copyTo(stream) } }
            val count = resolver.update(photo, ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }, null, null)
            if (count != 1) throw IOException("Media file could not be published")
        } catch (failure: Exception) {
            resolver.delete(photo, null, null)
            throw failure
        }
    }
}

class CaptureFileProvider : FileProvider() {
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val app = context ?: throw FileNotFoundException()
        if (mode != "r" || Attachments.available(app, uri.lastPathSegment) == null) throw FileNotFoundException()
        return super.openFile(uri, mode) ?: throw FileNotFoundException()
    }
}

class AttachmentCleanupJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        Thread({
            try {
                Attachments.cleanup(applicationContext)
            } finally {
                jobFinished(params, false)
            }
        }, "attachment-cleanup").start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = false
}
