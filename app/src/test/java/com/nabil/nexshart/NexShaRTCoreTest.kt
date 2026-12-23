package com.nabil.nexshart

import com.nabil.nexshart.core.intelligence.LocalIntelligence
import com.nabil.nexshart.core.security.HashVerifier
import com.nabil.nexshart.core.security.PathValidator
import com.nabil.nexshart.domain.model.FileCategory
import com.nabil.nexshart.transfer.benchmark.SmartEtaEngine
import com.nabil.nexshart.transfer.protocol.NexShaRTProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.file.Files

class NexShaRTCoreTest {

    @Test
    fun `path validator blocks traversal and reserved filenames`() {
        assertFalse(PathValidator.isSafeFileName("../secret.txt"))
        assertFalse(PathValidator.isSafeFileName("sub/file.apk"))
        assertFalse(PathValidator.isSafeFileName("CON.txt"))
        assertFalse(PathValidator.isSafeFileName("bad\u0000name.jpg"))
        assertTrue(PathValidator.isSafeFileName("holiday_photo_2026.jpg"))

        val base = Files.createTempDirectory("nxrt_base").toFile()
        try {
            assertNull(PathValidator.resolveSafeChild(base, "../../etc/passwd"))
            val safe = PathValidator.resolveSafeChild(base, "docs/report.pdf")
            assertNotNull(safe)
            assertTrue(safe!!.canonicalPath.startsWith(base.canonicalPath + File.separator))
        } finally {
            base.deleteRecursively()
        }
    }

    @Test
    fun `hash verifier computes deterministic sha256 and constant time comparison`() {
        val sample = "NexShaRT-Ultra-Fast-Offline".toByteArray(Charsets.UTF_8)
        val expected = HashVerifier.sha256Hex(sample)
        assertEquals(64, expected.length)
        assertTrue(HashVerifier.constantTimeEquals(expected, expected.uppercase()))
        assertFalse(HashVerifier.constantTimeEquals(expected, "0".repeat(64)))
    }

    @Test
    fun `binary wire protocol roundtrips frames with crc32 integrity`() {
        val payload = "NXRT-Test-Payload-12345".toByteArray(Charsets.UTF_8)
        val outBytes = ByteArrayOutputStream()
        NexShaRTProtocol.writeFrame(DataOutputStream(outBytes), NexShaRTProtocol.FrameType.FILE_OFFER, payload)

        val frame = NexShaRTProtocol.readFrame(DataInputStream(ByteArrayInputStream(outBytes.toByteArray())))
        assertEquals(NexShaRTProtocol.FrameType.FILE_OFFER, frame.type)
        assertArrayEquals(payload, frame.payload)

        // Flip one byte in payload to verify CRC32 corruption detection
        val corrupted = outBytes.toByteArray()
        corrupted[corrupted.lastIndex] = (corrupted.last().toInt() xor 0xFF).toByte()
        var threw = false
        try {
            NexShaRTProtocol.readFrame(DataInputStream(ByteArrayInputStream(corrupted)))
        } catch (_: Exception) {
            threw = true
        }
        assertTrue("Expected CRC32 mismatch error", threw)
    }

    @Test
    fun `smart eta respects storage bottleneck and marks unmeasured honestly`() {
        val unmeasured = SmartEtaEngine.estimate(
            totalBytes = 1024L * 1024 * 1024,
            measuredNetworkBytesPerSec = 0.0,
            historicalAvgBytesPerSec = 0.0,
            storageWriteBytesPerSec = 0.0,
            capabilities = null,
            tlsEnabled = true
        )
        assertFalse(unmeasured.isMeasured)
        assertTrue(unmeasured.estimatedSecondsHigh > unmeasured.estimatedSecondsLow)

        val storageLimited = SmartEtaEngine.estimate(
            totalBytes = 500L * 1024 * 1024,
            measuredNetworkBytesPerSec = 200.0 * 1024 * 1024,
            historicalAvgBytesPerSec = 0.0,
            storageWriteBytesPerSec = 50.0 * 1024 * 1024,
            capabilities = null,
            tlsEnabled = true
        )
        assertTrue(storageLimited.isMeasured)
        assertTrue(storageLimited.effectiveBytesPerSec < 50.0 * 1024 * 1024)
    }

    @Test
    fun `local intelligence categorizes files deterministically`() {
        assertEquals(FileCategory.IMAGES, LocalIntelligence.categorize("photo.heic"))
        assertEquals(FileCategory.VIDEOS, LocalIntelligence.categorize("movie.mkv"))
        assertEquals(FileCategory.APKS, LocalIntelligence.categorize("app-release.apk"))
        assertEquals(FileCategory.ARCHIVES, LocalIntelligence.categorize("backup.zip"))
        assertEquals(FileCategory.CODE, LocalIntelligence.categorize("MainActivity.kt"))
        assertEquals(FileCategory.DOCUMENTS, LocalIntelligence.categorize("spec.pdf"))
    }
}
