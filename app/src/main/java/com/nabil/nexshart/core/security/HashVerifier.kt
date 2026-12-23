package com.nabil.nexshart.core.security

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest

/**
 * Streaming SHA-256 integrity verifier using fixed 64 KB buffers so
 * multi-gigabyte files never get loaded into memory.
 */
object HashVerifier {
    private const val STREAM_BUFFER_SIZE = 64 * 1024

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.toHexStringCompat()
    }

    suspend fun sha256File(file: File, onProgress: ((Long) -> Unit)? = null): String =
        withContext(Dispatchers.IO) {
            FileInputStream(file).use { input ->
                sha256Stream(input, onProgress)
            }
        }

    suspend fun sha256Uri(
        resolver: ContentResolver,
        uri: Uri,
        onProgress: ((Long) -> Unit)? = null
    ): String = withContext(Dispatchers.IO) {
        val stream = resolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to open stream for integrity check")
        stream.use { input ->
            sha256Stream(input, onProgress)
        }
    }

    fun sha256Stream(input: InputStream, onProgress: ((Long) -> Unit)? = null): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
            total += read
            onProgress?.invoke(total)
        }
        return digest.digest().toHexStringCompat()
    }

    fun constantTimeEquals(expectedHex: String, actualHex: String): Boolean {
        val a = expectedHex.lowercase().toByteArray(Charsets.UTF_8)
        val b = actualHex.lowercase().toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(a, b)
    }

    private fun ByteArray.toHexStringCompat(): String {
        val chars = CharArray(size * 2)
        val hex = "0123456789abcdef"
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            chars[i * 2] = hex[v ushr 4]
            chars[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(chars)
    }
}
