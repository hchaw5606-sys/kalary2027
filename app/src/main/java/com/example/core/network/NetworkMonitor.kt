package com.example.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale

enum class NetworkTransport {
    WIFI,
    ETHERNET,
    CELLULAR,
    VPN,
    OTHER,
    NONE,
}

/**
 * Snapshot of REAL device network conditions.
 * Null fields mean the OS or hardware did not expose that value — never fabricated.
 */
data class NetworkSnapshot(
    val isConnected: Boolean = false,
    val isValidated: Boolean = false,
    val transport: NetworkTransport = NetworkTransport.NONE,
    val wifiRssiDbm: Int? = null,
    val linkDownstreamKbps: Int? = null,
    val downloadKBytePerSec: Float = 0f,
    val uploadKBytePerSec: Float = 0f,
    val trafficStatsSupported: Boolean = true,
    val historyDownKBytePerSec: List<Float> = emptyList(),
    val sampleTimestampMs: Long = 0L,
)

object NetworkMonitor {
    private const val MAX_HISTORY_SAMPLES = 20

    fun formatBytesRate(kBytePerSec: Float): String {
        if (kBytePerSec <= 0f) return "0 KB/s"
        return if (kBytePerSec >= 1024f) {
            String.format(Locale.US, "%.1f MB/s", kBytePerSec / 1024f)
        } else {
            String.format(Locale.US, "%.0f KB/s", kBytePerSec)
        }
    }

    fun formatBitrateKbps(kbps: Int): String {
        if (kbps <= 0) return "-"
        return if (kbps >= 1000) {
            String.format(Locale.US, "%.2f Mbps", kbps / 1000f)
        } else {
            "$kbps kbps"
        }
    }

    /**
     * Returns a verified resolution badge STRICTLY from real video dimensions.
     * Never guesses from channel name or playlist title.
     */
    fun verifiedQualityBadge(height: Int): String = when {
        height >= 2000 -> "4K"
        height >= 1000 -> "FHD"
        height >= 700 -> "HD"
        height > 0 -> "SD"
        else -> ""
    }

    /**
     * Samples real ConnectivityManager, NetworkCapabilities, optional Wi-Fi RSSI,
     * and TrafficStats deltas on an interval. Automatically stops when collector cancels
     * (e.g., app backgrounded with WhileSubscribed).
     */
    fun observeNetwork(context: Context, intervalMs: Long = 1500L): Flow<NetworkSnapshot> = flow {
        val appContext = context.applicationContext
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

        var prevRx = TrafficStats.getTotalRxBytes()
        var prevTx = TrafficStats.getTotalTxBytes()
        var prevElapsed = SystemClock.elapsedRealtime()
        val trafficSupported = prevRx != TrafficStats.UNSUPPORTED.toLong() && prevTx != TrafficStats.UNSUPPORTED.toLong()
        val history = ArrayDeque<Float>(MAX_HISTORY_SAMPLES)

        while (currentCoroutineContext().isActive) {
            val nowElapsed = SystemClock.elapsedRealtime()
            val curRx = TrafficStats.getTotalRxBytes()
            val curTx = TrafficStats.getTotalTxBytes()
            val dtSec = ((nowElapsed - prevElapsed).coerceAtLeast(250L)) / 1000f

            val dlKBs = if (trafficSupported && curRx >= prevRx && prevRx >= 0L) {
                ((curRx - prevRx) / 1024f) / dtSec
            } else {
                0f
            }
            val ulKBs = if (trafficSupported && curTx >= prevTx && prevTx >= 0L) {
                ((curTx - prevTx) / 1024f) / dtSec
            } else {
                0f
            }

            if (prevElapsed != nowElapsed && trafficSupported) {
                if (history.size >= MAX_HISTORY_SAMPLES) history.removeFirst()
                history.addLast(dlKBs.coerceAtLeast(0f))
            }

            prevRx = curRx
            prevTx = curTx
            prevElapsed = nowElapsed

            val snapshot = readConnectivity(cm, wifiManager, dlKBs, ulKBs, trafficSupported, history.toList())
            emit(snapshot)
            delay(intervalMs)
        }
    }.flowOn(Dispatchers.Default)

    @Suppress("DEPRECATION")
    private fun readConnectivity(
        cm: ConnectivityManager?,
        wifiManager: WifiManager?,
        dlKBs: Float,
        ulKBs: Float,
        trafficSupported: Boolean,
        history: List<Float>,
    ): NetworkSnapshot {
        val activeNetwork = runCatching { cm?.activeNetwork }.getOrNull()
        val caps = runCatching { activeNetwork?.let { cm?.getNetworkCapabilities(it) } }.getOrNull()
        if (caps == null) {
            return NetworkSnapshot(
                isConnected = false,
                isValidated = false,
                transport = NetworkTransport.NONE,
                downloadKBytePerSec = 0f,
                uploadKBytePerSec = 0f,
                trafficStatsSupported = trafficSupported,
                historyDownKBytePerSec = history,
                sampleTimestampMs = System.currentTimeMillis(),
            )
        }

        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val transport = when {
            caps.hasTransport(NetworkTransport.VPN.toAndroidConst()) -> NetworkTransport.VPN
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkTransport.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransport.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransport.CELLULAR
            hasInternet -> NetworkTransport.OTHER
            else -> NetworkTransport.NONE
        }

        val linkDown = caps.linkDownstreamBandwidthKbps.takeIf { it > 0 }
        val rssi: Int? = if (transport == NetworkTransport.WIFI) {
            val fromCaps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                caps.signalStrength.takeIf { it in -126..0 }
            } else {
                null
            }
            fromCaps ?: runCatching {
                wifiManager?.connectionInfo?.rssi?.takeIf { it in -126..-1 }
            }.getOrNull()
        } else {
            null
        }

        return NetworkSnapshot(
            isConnected = hasInternet,
            isValidated = isValidated,
            transport = transport,
            wifiRssiDbm = rssi,
            linkDownstreamKbps = linkDown,
            downloadKBytePerSec = if (hasInternet) dlKBs else 0f,
            uploadKBytePerSec = if (hasInternet) ulKBs else 0f,
            trafficStatsSupported = trafficSupported,
            historyDownKBytePerSec = history,
            sampleTimestampMs = System.currentTimeMillis(),
        )
    }

    private fun NetworkTransport.toAndroidConst(): Int = NetworkCapabilities.TRANSPORT_VPN

    /**
     * Performs a lightweight TCP connect timing probe ONLY when explicitly triggered by the user.
     * Never called automatically in the background.
     */
    suspend fun measureLatencyMs(
        host: String = "1.1.1.1",
        port: Int = 443,
        timeoutMs: Int = 2500,
    ): Int? = withContext(Dispatchers.IO) {
        runCatching {
            val socket = Socket()
            val startNs = System.nanoTime()
            socket.use {
                it.connect(InetSocketAddress(host, port), timeoutMs)
            }
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            elapsedMs.toInt().coerceAtLeast(1)
        }.getOrNull()
    }
}
