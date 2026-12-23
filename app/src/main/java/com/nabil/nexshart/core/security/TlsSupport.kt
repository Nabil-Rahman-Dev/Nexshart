package com.nabil.nexshart.core.security

import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.KeyManager
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509TrustManager

/**
 * TLS for peer-to-peer sockets. There is no public CA on a local link, so a peer is identified
 * by the SHA-256 of its self-signed certificate (pinned from the QR code or a trusted device).
 */
object TlsSupport {
    private const val MIN_PIN_LENGTH = 16

    fun fingerprintOf(cert: X509Certificate): String =
        MessageDigest.getInstance("SHA-256").digest(cert.encoded)
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    // Any client certificate is accepted here; its fingerprint identifies the sender afterwards.
    fun serverContext(keyManagers: Array<KeyManager>): SSLContext {
        val acceptAndIdentify = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                if (chain.isNullOrEmpty()) throw CertificateException("Peer sent no certificate")
            }

            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) =
                throw CertificateException("Not a client")

            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        return SSLContext.getInstance("TLS").apply { init(keyManagers, arrayOf(acceptAndIdentify), null) }
    }

    /** Certificate fingerprint of a connected client; fails if it did not present one. */
    fun clientFingerprint(socket: SSLSocket): String =
        fingerprintOf(socket.session.peerCertificates.first() as X509Certificate)

    /** Performs the server side of the handshake on an accepted socket. */
    fun wrapServer(context: SSLContext, plain: Socket): SSLSocket {
        val socket = context.socketFactory.createSocket(
            plain, plain.inetAddress.hostAddress, plain.port, true
        ) as SSLSocket
        socket.useClientMode = false
        socket.needClientAuth = true
        socket.startHandshake()
        return socket
    }

    /**
     * Connects and handshakes. A non-blank [expectedFingerprint] (full or at least 16 characters)
     * must match the peer certificate. Returns the socket and the fingerprint actually seen.
     */
    fun connect(
        host: String,
        port: Int,
        expectedFingerprint: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int = 15_000,
        keyManagers: Array<KeyManager>? = null
    ): Pair<SSLSocket, String> {
        val expected = expectedFingerprint.trim().lowercase().takeIf { it.length >= MIN_PIN_LENGTH }
        var seen = ""
        val trust = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) =
                throw CertificateException("Client certificates are not used")

            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                val leaf = chain?.firstOrNull() ?: throw CertificateException("Peer sent no certificate")
                seen = fingerprintOf(leaf)
                if (expected != null && !seen.startsWith(expected)) {
                    throw CertificateException("Security code mismatch: this is not the paired device")
                }
            }

            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val context = SSLContext.getInstance("TLS").apply { init(keyManagers, arrayOf(trust), null) }
        val plain = Socket()
        try {
            plain.tcpNoDelay = true
            plain.connect(InetSocketAddress(host, port), connectTimeoutMs)
            plain.soTimeout = readTimeoutMs
            val socket = context.socketFactory.createSocket(plain, host, port, true) as SSLSocket
            socket.useClientMode = true
            socket.startHandshake()
            return socket to seen
        } catch (e: Exception) {
            runCatching { plain.close() }
            throw e
        }
    }
}
