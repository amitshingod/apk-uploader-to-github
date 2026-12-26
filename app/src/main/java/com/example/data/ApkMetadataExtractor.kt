package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ApkFileInfo(
    val uri: Uri,
    val fileName: String,
    val sizeBytes: Long,
    val mimeType: String?,
    val appLabel: String? = null,
    val packageName: String? = null,
    val versionName: String? = null,
    val versionCode: Long? = null,
    val minSdk: Int? = null,
    val appIcon: ImageBitmap? = null,
    val inspectionNote: String? = null,
) {
    val sizeMb: Double
        get() = sizeBytes / (1024.0 * 1024.0)

    val isApkExtension: Boolean
        get() = fileName.lowercase(Locale.ROOT).endsWith(".apk")

    val exceedsGitHubContentsLimit: Boolean
        get() = sizeBytes > GITHUB_CONTENTS_HARD_LIMIT_BYTES

    val isNearGitHubContentsLimit: Boolean
        get() = sizeBytes in GITHUB_CONTENTS_WARNING_BYTES..GITHUB_CONTENTS_HARD_LIMIT_BYTES

    companion object {
        // GitHub REST Contents API rejects blobs larger than 100 MB (100,000,000 bytes).
        const val GITHUB_CONTENTS_HARD_LIMIT_BYTES = 100_000_000L
        const val GITHUB_CONTENTS_WARNING_BYTES = 50_000_000L
        const val MAX_TEMP_INSPECT_BYTES = 150_000_000L
    }
}

object ApkMetadataExtractor {
    suspend fun inspect(context: Context, uri: Uri): ApkFileInfo = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri)
        var displayName = "app.apk"
        var sizeBytes = -1L

        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    displayName = cursor.getString(nameIndex)
                }
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    sizeBytes = cursor.getLong(sizeIndex)
                }
            }
        }

        if (sizeBytes <= 0L) {
            runCatching {
                resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    if (pfd.statSize > 0L) sizeBytes = pfd.statSize
                }
            }
        }

        var appLabel: String? = null
        var packageName: String? = null
        var versionName: String? = null
        var versionCode: Long? = null
        var minSdk: Int? = null
        var appIcon: ImageBitmap? = null
        var inspectionNote: String? = null

        val shouldInspect = sizeBytes in 1..ApkFileInfo.MAX_TEMP_INSPECT_BYTES
        if (sizeBytes > ApkFileInfo.MAX_TEMP_INSPECT_BYTES) {
            inspectionNote = "File exceeds 150 MB; skipped package metadata preview."
        } else if (displayName.lowercase(Locale.ROOT).endsWith(".apk") ||
            mimeType == "application/vnd.android.package-archive" ||
            shouldInspect
        ) {
            val tempFile = File(context.cacheDir, "inspect_${System.nanoTime()}.apk")
            try {
                var copiedBytes = 0L
                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            copiedBytes += read
                            if (copiedBytes > ApkFileInfo.MAX_TEMP_INSPECT_BYTES) {
                                inspectionNote = "File exceeds 150 MB; skipped package metadata preview."
                                return@use
                            }
                        }
                    }
                }
                if (sizeBytes <= 0L && copiedBytes > 0L) {
                    sizeBytes = copiedBytes
                }

                if (inspectionNote == null && tempFile.exists() && tempFile.length() > 0L) {
                    val pm = context.packageManager
                    val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageArchiveInfo(
                            tempFile.absolutePath,
                            PackageManager.PackageInfoFlags.of(0L),
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageArchiveInfo(tempFile.absolutePath, 0)
                    }

                    if (archiveInfo != null) {
                        packageName = archiveInfo.packageName
                        versionName = archiveInfo.versionName
                        versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            archiveInfo.longVersionCode
                        } else {
                            @Suppress("DEPRECATION")
                            archiveInfo.versionCode.toLong()
                        }

                        archiveInfo.applicationInfo?.let { appInfo ->
                            appInfo.sourceDir = tempFile.absolutePath
                            appInfo.publicSourceDir = tempFile.absolutePath
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                                minSdk = appInfo.minSdkVersion
                            }
                            runCatching {
                                appLabel = pm.getApplicationLabel(appInfo).toString()
                            }
                            runCatching {
                                val drawable = pm.getApplicationIcon(appInfo)
                                appIcon = drawableToBitmap(drawable, 128).asImageBitmap()
                            }
                        }
                    } else {
                        inspectionNote = "Package manifest could not be read (unsigned or non-APK archive)."
                    }
                }
            } catch (_: Exception) {
                inspectionNote = "Could not inspect APK metadata; file can still be uploaded."
            } finally {
                if (tempFile.exists()) tempFile.delete()
            }
        }

        ApkFileInfo(
            uri = uri,
            fileName = displayName,
            sizeBytes = sizeBytes.coerceAtLeast(0L),
            mimeType = mimeType,
            appLabel = appLabel,
            packageName = packageName,
            versionName = versionName,
            versionCode = versionCode,
            minSdk = minSdk,
            appIcon = appIcon,
            inspectionNote = inspectionNote,
        )
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = drawable.intrinsicWidth.takeIf { it > 0 } ?: sizePx
        val height = drawable.intrinsicHeight.takeIf { it > 0 } ?: sizePx
        val clampedW = width.coerceAtMost(sizePx)
        val clampedH = height.coerceAtMost(sizePx)
        val bitmap = Bitmap.createBitmap(clampedW, clampedH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "Unknown size"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 0.1) {
            String.format(Locale.US, "%.2f MB", mb)
        } else {
            val kb = bytes / 1024.0
            String.format(Locale.US, "%.1f KB", kb)
        }
    }
}
