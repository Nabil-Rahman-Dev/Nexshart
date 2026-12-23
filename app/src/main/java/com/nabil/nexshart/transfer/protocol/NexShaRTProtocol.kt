package com.nabil.nexshart.transfer.protocol

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.util.zip.CRC32

/**
 * NexShaRT Binary Wire Protocol (NXRT v1)
 *
 * Frame layout:
 *  - Magic: 4 bytes ("NXRT")
 *  - Version: 1 byte (0x01)
 *  - Type: 1 byte (FrameType.code)
 *  - PayloadLength: 4 bytes (big-endian int)
 *  - CRC32: 4 bytes (checksum over payload bytes)
 *  - Payload: [PayloadLength] bytes
 */
object NexShaRTProtocol {
    const val MAGIC: Int = 0x4E585254 // "NXRT"
    const val VERSION: Byte = 0x01
    const val DEFAULT_PORT: Int = 45889
    const val MAX_FRAME_BYTES: Int = 16 * 1024 * 1024 // 16 MB hard cap

    enum class FrameType(val code: Byte) {
        HELLO(1),
        AUTH_RESPONSE(2),
        FILE_OFFER(10),
        FILE_ACCEPT(11),
        FILE_REJECT(12),
        RESUME_BITMAP(13),
        CHUNK_DATA(20),
        CHUNK_ACK(21),
        FILE_COMPLETE(30),
        HASH_RESULT(31),
        TRANSFER_CANCEL(40),
        CLIPBOARD_TEXT(50),
        PEER_MESSAGE(51),
        BENCHMARK_PING(60),
        BENCHMARK_PONG(61),
        ERROR(99);

        companion object {
            fun fromCode(code: Byte): FrameType? = entries.firstOrNull { it.code == code }
        }
    }

    data class Frame(
        val type: FrameType,
        val payload: ByteArray
    )

    fun writeFrame(out: DataOutputStream, type: FrameType, payload: ByteArray = ByteArray(0)) {
        if (payload.size > MAX_FRAME_BYTES) {
            throw IOException("Frame exceeds max allowed size: ${payload.size}")
        }
        val crc = CRC32().apply { update(payload) }.value.toInt()
        out.writeInt(MAGIC)
        out.writeByte(VERSION.toInt())
        out.writeByte(type.code.toInt())
        out.writeInt(payload.size)
        out.writeInt(crc)
        if (payload.isNotEmpty()) {
            out.write(payload)
        }
        out.flush()
    }

    fun readFrame(input: DataInputStream): Frame {
        val magic = input.readInt()
        if (magic != MAGIC) {
            throw IOException("Invalid NexShaRT frame magic header")
        }
        val version = input.readByte()
        if (version != VERSION) {
            throw IOException("Unsupported protocol version: $version")
        }
        val typeByte = input.readByte()
        val type = FrameType.fromCode(typeByte)
            ?: throw IOException("Unknown frame type: $typeByte")
        val length = input.readInt()
        if (length < 0 || length > MAX_FRAME_BYTES) {
            throw IOException("Invalid frame payload length: $length")
        }
        val expectedCrc = input.readInt()
        val payload = ByteArray(length)
        if (length > 0) {
            input.readFully(payload)
        }
        val actualCrc = CRC32().apply { update(payload) }.value.toInt()
        if (actualCrc != expectedCrc) {
            throw IOException("Corrupted frame checksum detected")
        }
        return Frame(type, payload)
    }

    fun writeTextFrame(out: DataOutputStream, type: FrameType, text: String) {
        writeFrame(out, type, text.toByteArray(Charsets.UTF_8))
    }

    fun readText(frame: Frame): String = String(frame.payload, Charsets.UTF_8)

    fun readFrameOrNull(input: DataInputStream): Frame? {
        return try {
            readFrame(input)
        } catch (_: EOFException) {
            null
        }
    }
}
