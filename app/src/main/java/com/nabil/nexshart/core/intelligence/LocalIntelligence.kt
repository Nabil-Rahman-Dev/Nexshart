package com.nabil.nexshart.core.intelligence

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.nabil.nexshart.core.security.HashVerifier
import com.nabil.nexshart.core.security.PathValidator
import com.nabil.nexshart.domain.model.ApkMetadataInfo
import com.nabil.nexshart.domain.model.DuplicateGroup
import com.nabil.nexshart.domain.model.FileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Deterministic, 100% offline local file intelligence engine:
 * categorization, duplicate detection, APK metadata inspection, and safe ZIP archive tools.
 */
object LocalIntelligence {

    fun categorize(fileName: String, mimeType: String = ""): FileCategory {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val mime = mimeType.lowercase()

        return when {
            mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "raw", "dng", "svg") ->
                FileCategory.IMAGES
            mime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "flv", "wmv", "m4v") ->
                FileCategory.VIDEOS
            mime.startsWith("audio/") || ext in setOf("mp3", "wav", "flac", "aac", "ogg", "m4a", "opus", "wma") ->
                FileCategory.AUDIO
            ext == "apk" || ext == "apks" || ext == "xapk" || mime == "application/vnd.android.package-archive" ->
                FileCategory.APKS
            ext in setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "zst") || mime.contains("zip") || mime.contains("compressed") ->
                FileCategory.ARCHIVES
            ext in setOf("kt", "java", "py", "js", "ts", "tsx", "jsx", "c", "cpp", "h", "hpp", "rs", "go", "swift", "json", "xml", "yaml", "yml", "toml", "gradle", "kts", "html", "css", "sql", "sh") ->
                FileCategory.CODE
            mime.startsWith("text/") || mime == "application/pdf" || ext in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "rtf", "odt", "epub") ->
                FileCategory.DOCUMENTS
            else -> FileCategory.OTHER
        }
    }

    suspend fun findDuplicates(files: List<File>): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val candidatesBySize = files
            .filter { it.isFile && it.length() > 0L }
            .groupBy { it.length() }
            .filterValues { it.size > 1 }

        val groups = mutableListOf<DuplicateGroup>()
        for ((size, sameSizeFiles) in candidatesBySize) {
            val byHash = sameSizeFiles.groupBy { file ->
                runCatching { HashVerifier.sha256File(file) }.getOrDefault("")
            }.filterKeys { it.isNotBlank() }

            for ((hash, matched) in byHash) {
                if (matched.size > 1) {
                    groups.add(DuplicateGroup(hash, size, matched))
                }
            }
        }
        groups.sortedByDescending { it.fileSizeBytes * (it.files.size - 1) }
    }

    fun inspectApk(context: Context, apkFile: File): ApkMetadataInfo? {
        if (!apkFile.exists() || !apkFile.isFile) return null
        return runCatching {
            val pm = context.packageManager
            val flags = PackageManager.GET_PERMISSIONS
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            } ?: return null

            val appInfo = pkgInfo.applicationInfo
            val appName = if (appInfo != null) {
                appInfo.sourceDir = apkFile.absolutePath
                appInfo.publicSourceDir = apkFile.absolutePath
                pm.getApplicationLabel(appInfo).toString()
            } else {
                apkFile.nameWithoutExtension
            }
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }
            ApkMetadataInfo(
                appName = appName,
                packageName = pkgInfo.packageName,
                versionName = pkgInfo.versionName ?: "Unknown",
                versionCode = versionCode,
                minSdk = appInfo?.minSdkVersion ?: 0,
                targetSdk = appInfo?.targetSdkVersion ?: 0,
                permissionsCount = pkgInfo.requestedPermissions?.size ?: 0,
                sizeBytes = apkFile.length()
            )
        }.getOrNull()
    }

    suspend fun compressToZip(sources: List<File>, destZip: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val buffer = ByteArray(32 * 1024)
            ZipOutputStream(BufferedOutputStream(FileOutputStream(destZip))).use { zos ->
                val usedNames = mutableSetOf<String>()
                sources.filter { it.exists() }.forEach { src ->
                    if (src.isFile) {
                        val safeName = PathValidator.sanitizeFileName(src.name)
                        var entryName = safeName
                        var copy = 1
                        while (!usedNames.add(entryName)) entryName = "${copy++}_$safeName"
                        zos.putNextEntry(ZipEntry(entryName))
                        BufferedInputStream(FileInputStream(src)).use { bis ->
                            while (true) {
                                val read = bis.read(buffer)
                                if (read <= 0) break
                                zos.write(buffer, 0, read)
                            }
                        }
                        zos.closeEntry()
                    }
                }
            }
            destZip
        }
    }

    /**
     * Safely extracts a ZIP archive enforcing strict Zip Slip path validation.
     */
    suspend fun extractZipSafely(zipFile: File, targetDir: File): Result<List<File>> = withContext(Dispatchers.IO) {
        runCatching {
            if (!targetDir.exists()) targetDir.mkdirs()
            val extracted = mutableListOf<File>()
            val buffer = ByteArray(32 * 1024)
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val safeFile = PathValidator.resolveSafeChild(targetDir, entry.name)
                        ?: throw SecurityException("Blocked unsafe archive entry: ${entry.name}")
                    if (entry.isDirectory) {
                        safeFile.mkdirs()
                    } else {
                        safeFile.parentFile?.mkdirs()
                        BufferedOutputStream(FileOutputStream(safeFile)).use { bos ->
                            while (true) {
                                val read = zis.read(buffer)
                                if (read <= 0) break
                                bos.write(buffer, 0, read)
                            }
                        }
                        extracted.add(safeFile)
                    }
                    zis.closeEntry()
                }
            }
            extracted
        }
    }
}
