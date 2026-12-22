package com.example.core.network

import com.example.core.security.PasswordCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom

/**
 * Local-network secure pairing transfer between mobile and Android TV.
 * Generates a short-lived 6-digit code and encrypts transferred playlist payloads
 * with PBKDF2 + AES-256-GCM derived from that code — never exposing credentials in URLs or logs.
 */
object DevicePairingManager {
    const val DEFAULT_PORT = 45821
    const val CODE_TTL_MS = 5 * 60 * 1000L

    data class PairingSession(
        val code: String,
        val localIp: String,
        val port: Int = DEFAULT_PORT,
        val expiresAtMs: Long = System.currentTimeMillis() + CODE_TTL_MS,
    )

    fun generateSession(): PairingSession {
        val random = SecureRandom()
        val code = (100000 + random.nextInt(900000)).toString()
        return PairingSession(
            code = code,
            localIp = findLocalIpv4() ?: "0.0.0.0",
            port = DEFAULT_PORT,
        )
    }

    fun findLocalIpv4(): String? {
        return runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
                ?.hostAddress
        }.getOrNull()
    }

    suspend fun sendEncryptedPayload(
        hostIp: String,
        port: Int,
        pairingCode: String,
        jsonPayload: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val encrypted = PasswordCrypto.encryptWithPassword(jsonPayload, pairingCode)
            Socket(hostIp.trim(), port).use { socket ->
                socket.soTimeout = 10_000
                DataOutputStream(socket.getOutputStream()).use { out ->
                    out.writeUTF(encrypted)
                    out.flush()
                }
            }
        }
    }

    suspend fun receiveEncryptedPayload(
        port: Int,
        pairingCode: String,
        expiresAtMs: Long,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            ServerSocket(port).use { server ->
                val remaining = (expiresAtMs - System.currentTimeMillis()).coerceIn(5_000L, CODE_TTL_MS).toInt()
                server.soTimeout = remaining
                server.accept().use { client ->
                    client.soTimeout = 10_000
                    DataInputStream(client.getInputStream()).use { input ->
                        val encrypted = input.readUTF()
                        PasswordCrypto.decryptWithPassword(encrypted, pairingCode)
                    }
                }
            }
        }
    }
}
