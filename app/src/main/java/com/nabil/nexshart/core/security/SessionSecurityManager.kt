package com.nabil.nexshart.core.security

import android.content.Context
import android.net.Uri
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.net.ssl.KeyManager
import javax.net.ssl.KeyManagerFactory
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Base64
import java.util.Collections
import java.util.LinkedHashSet
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.SSLContext

data class PairingPayload(
    val version: Int = 1,
    val deviceId: String,
    val deviceName: String,
    val hostIp: String,
    val port: Int,
    val sessionToken: String,
    val fingerprint: String,
    val expiresAtMs: Long,
    val tlsEnabled: Boolean
) {
    val isExpired: Boolean get() = System.currentTimeMillis() > expiresAtMs

    fun toUriString(): String {
        return Uri.Builder()
            .scheme("nexshart")
            .authority("pair")
            .appendQueryParameter("v", version.toString())
            .appendQueryParameter("id", deviceId)
            .appendQueryParameter("name", deviceName)
            .appendQueryParameter("ip", hostIp)
            .appendQueryParameter("port", port.toString())
            .appendQueryParameter("tok", sessionToken)
            .appendQueryParameter("fp", fingerprint)
            .appendQueryParameter("exp", expiresAtMs.toString())
            .appendQueryParameter("tls", if (tlsEnabled) "1" else "0")
            .build()
            .toString()
    }

    companion object {
        fun parse(raw: String): PairingPayload? = runCatching {
            val uri = Uri.parse(raw.trim())
            if (uri.scheme != "nexshart" || uri.host != "pair") return null
            val port = uri.getQueryParameter("port")?.toIntOrNull() ?: return null
            if (port !in 1..65535) return null
            val ip = uri.getQueryParameter("ip")?.takeIf { it.isNotBlank() } ?: return null
            val id = uri.getQueryParameter("id")?.takeIf { it.isNotBlank() } ?: return null
            val token = uri.getQueryParameter("tok")?.takeIf { it.length >= 16 } ?: return null
            val fp = uri.getQueryParameter("fp")?.takeIf { it.length >= 16 } ?: return null
            val exp = uri.getQueryParameter("exp")?.toLongOrNull() ?: return null
            PairingPayload(
                version = uri.getQueryParameter("v")?.toIntOrNull() ?: 1,
                deviceId = id,
                deviceName = uri.getQueryParameter("name")?.takeIf { it.isNotBlank() } ?: "NexShaRT Peer",
                hostIp = ip,
                port = port,
                sessionToken = token,
                fingerprint = fp,
                expiresAtMs = exp,
                tlsEnabled = uri.getQueryParameter("tls") != "0"
            )
        }.getOrNull()
    }
}

/**
 * Manages cryptographically secure device identity, session tokens,
 * HMAC-SHA256 peer authentication, replay-protection nonces, and TLS 1.3 context creation.
 */
class SessionSecurityManager(private val context: Context) {
    private val secureRandom = SecureRandom()
    private val prefs = context.getSharedPreferences("nexshart_identity", Context.MODE_PRIVATE)
    private val seenNonces: MutableSet<String> = Collections.synchronizedSet(object : LinkedHashSet<String>() {
        override fun add(element: String): Boolean {
            if (size >= MAX_NONCE_CACHE) {
                val it = iterator()
                if (it.hasNext()) {
                    it.next()
                    it.remove()
                }
            }
            return super.add(element)
        }
    })

    val deviceId: String by lazy {
        prefs.getString(KEY_DEVICE_ID, null) ?: generateRandomHex(8).also {
            prefs.edit().putString(KEY_DEVICE_ID, it).apply()
        }
    }

    // The TLS key lives in the Android Keystore; the fingerprint is that of its certificate.
    private val keyStore: KeyStore by lazy {
        KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
            if (!containsAlias(TLS_KEY_ALIAS)) {
                val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore")
                generator.initialize(
                    KeyGenParameterSpec.Builder(TLS_KEY_ALIAS, KeyProperties.PURPOSE_SIGN)
                        .setDigests(
                            KeyProperties.DIGEST_NONE,
                            KeyProperties.DIGEST_SHA256,
                            KeyProperties.DIGEST_SHA384,
                            KeyProperties.DIGEST_SHA512
                        )
                        .build()
                )
                generator.generateKeyPair()
            }
        }
    }

    val deviceFingerprint: String by lazy {
        TlsSupport.fingerprintOf(keyStore.getCertificate(TLS_KEY_ALIAS) as X509Certificate)
    }

    val keyManagers: Array<KeyManager> by lazy {
        val factory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        factory.init(keyStore, null)
        factory.keyManagers
    }

    val serverSslContext: SSLContext by lazy { TlsSupport.serverContext(keyManagers) }

    fun generateRandomHex(byteLength: Int): String {
        val bytes = ByteArray(byteLength)
        secureRandom.nextBytes(bytes)
        val hex = "0123456789abcdef"
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = hex[v ushr 4]
            out[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(out)
    }

    fun generateNonce(): String = generateRandomHex(16)

    fun generateSessionToken(): String {
        val raw = ByteArray(24)
        secureRandom.nextBytes(raw)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Base64.getUrlEncoder().withoutPadding().encodeToString(raw)
        } else {
            android.util.Base64.encodeToString(raw, android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP)
        }
    }

    fun computeAuthProof(sessionToken: String, nonce: String, deviceFingerprint: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(sessionToken.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val data = "$nonce|$deviceFingerprint".toByteArray(Charsets.UTF_8)
        return HashVerifier.sha256Hex(mac.doFinal(data))
    }

    fun verifyAndConsumeNonce(nonce: String): Boolean {
        if (nonce.length < 16) return false
        return seenNonces.add(nonce)
    }

    fun createPairingPayload(
        deviceName: String,
        hostIp: String,
        port: Int,
        ttlMinutes: Int = 10,
        tlsEnabled: Boolean = true
    ): PairingPayload {
        return PairingPayload(
            deviceId = deviceId,
            deviceName = deviceName,
            hostIp = hostIp,
            port = port,
            sessionToken = generateSessionToken(),
            fingerprint = deviceFingerprint,
            expiresAtMs = System.currentTimeMillis() + ttlMinutes * 60_000L,
            tlsEnabled = tlsEnabled
        )
    }

    /**
     * Checks the best TLS protocol supported by the Android security provider.
     * Returns "TLSv1.3" on modern Android providers, or "TLSv1.2" fallback.
     */
    fun supportedTlsProtocol(): String {
        return try {
            val ctx = SSLContext.getInstance("TLSv1.3")
            ctx.init(null, null, secureRandom)
            "TLSv1.3"
        } catch (_: Exception) {
            "TLSv1.2"
        }
    }

    fun formatFingerprintGrouped(fp: String = deviceFingerprint): String {
        return fp.uppercase().take(24).chunked(4).joinToString(" • ")
    }

    companion object {
        private const val KEY_DEVICE_ID = "device_id"
        private const val TLS_KEY_ALIAS = "nexshart_tls_identity"
        private const val MAX_NONCE_CACHE = 512
    }
}
