package com.nabil.nexshart.core.network

import java.net.Inet4Address
import java.net.NetworkInterface

enum class ReceiverCheck { NOT_SELECTED, NO_ADDRESS, CHECKING, REACHABLE, UNREACHABLE }

/** Everything that must be true before a transfer may start. */
data class SendReadiness(
    val networkReady: Boolean = false,
    val filesReady: Boolean = false,
    val receiver: ReceiverCheck = ReceiverCheck.NOT_SELECTED,
    val securityCode: String = "",
    val detail: String = ""
) {
    val canSend: Boolean get() = networkReady && filesReady && receiver == ReceiverCheck.REACHABLE

    val nextStep: String
        get() = when {
            !filesReady -> "Choose files to send"
            !networkReady -> "Turn on Wi-Fi or hotspot"
            receiver == ReceiverCheck.NOT_SELECTED -> "Choose a receiver"
            receiver == ReceiverCheck.NO_ADDRESS -> "Pair with the receiver's QR code"
            receiver == ReceiverCheck.CHECKING -> "Checking receiver…"
            receiver == ReceiverCheck.UNREACHABLE -> "Receiver not reachable"
            else -> "Send securely"
        }

    companion object {
        // Wi-Fi, hotspot, Wi-Fi Direct, Ethernet and USB tethering. Mobile data (rmnet) does not count.
        private val LOCAL_PREFIXES = listOf("wlan", "swlan", "ap", "softap", "p2p", "eth", "rndis")

        fun isLocalInterfaceName(name: String): Boolean =
            LOCAL_PREFIXES.any { name.lowercase().startsWith(it) }

        fun hasLocalNetwork(): Boolean = runCatching {
            NetworkInterface.getNetworkInterfaces().toList().any { nic ->
                nic.isUp && !nic.isLoopback && isLocalInterfaceName(nic.name) &&
                    nic.inetAddresses.toList().any { it is Inet4Address }
            }
        }.getOrDefault(false)
    }
}
