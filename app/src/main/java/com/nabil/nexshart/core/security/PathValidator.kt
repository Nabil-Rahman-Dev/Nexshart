package com.nabil.nexshart.core.security

import java.io.File

/**
 * Validates incoming filenames, relative paths, and archive entry paths
 * to prevent path traversal (../), null-byte injection, and Zip Slip attacks.
 */
object PathValidator {
    private val ILLEGAL_CHARS = Regex("[\\u0000-\\u001F<>:\"|?*\\\\]")
    private val RESERVED_NAMES = setOf(
        "CON", "PRN", "AUX", "NUL",
        "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
        "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"
    )
    private const val MAX_NAME_LENGTH = 200

    fun isSafeFileName(rawName: String): Boolean {
        if (rawName.isBlank()) return false
        if (rawName.contains('\u0000')) return false
        if (rawName.contains('/') || rawName.contains('\\')) return false
        if (rawName == "." || rawName == "..") return false
        if (rawName.contains("..")) return false
        val base = rawName.substringBefore('.').uppercase()
        if (base in RESERVED_NAMES) return false
        return rawName.length <= MAX_NAME_LENGTH
    }

    fun sanitizeFileName(rawName: String, fallback: String = "nexshart_file"): String {
        if (rawName.isBlank()) return fallback
        val stripped = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace("\u0000", "")
            .replace(ILLEGAL_CHARS, "_")
            .replace("..", "_")
            .trim()
            .trimStart('.')
            .take(MAX_NAME_LENGTH)

        if (stripped.isBlank() || stripped == "." || stripped == "..") return fallback
        val base = stripped.substringBefore('.').uppercase()
        return if (base in RESERVED_NAMES) "_$stripped" else stripped
    }

    fun resolveSafeChild(baseDir: File, untrustedRelativePath: String): File? {
        if (untrustedRelativePath.isBlank() || untrustedRelativePath.contains('\u0000')) return null
        if (untrustedRelativePath.startsWith("/") || untrustedRelativePath.startsWith("\\")) return null
        val normalizedParts = untrustedRelativePath.replace('\\', '/').split('/')
        if (normalizedParts.any { it == ".." || it == "." || it.isEmpty() }) return null

        val cleanParts = normalizedParts.map { sanitizeFileName(it) }
        val candidate = cleanParts.fold(baseDir) { acc, part -> File(acc, part) }
        val baseCanonical = baseDir.canonicalFile
        val targetCanonical = candidate.canonicalFile

        val basePath = baseCanonical.path
        val targetPath = targetCanonical.path
        return if (targetPath == basePath || targetPath.startsWith(basePath + File.separator)) {
            targetCanonical
        } else {
            null
        }
    }

    fun uniqueDestinationFile(baseDir: File, safeName: String): File {
        val candidate = File(baseDir, safeName)
        if (!candidate.exists()) return candidate
        val dotIndex = safeName.lastIndexOf('.')
        val stem = if (dotIndex > 0) safeName.substring(0, dotIndex) else safeName
        val ext = if (dotIndex > 0) safeName.substring(dotIndex) else ""
        var counter = 1
        while (counter < 10_000) {
            val next = File(baseDir, "$stem ($counter)$ext")
            if (!next.exists()) return next
            counter++
        }
        return File(baseDir, "${stem}_${System.currentTimeMillis()}$ext")
    }
}
