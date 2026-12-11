package com.example.data.system

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec

data class AdbConnectionResult(
    val connected: Boolean,
    val banner: String = "",
    val messageVi: String
)

/**
 * Pure-Kotlin ADB over TCP / Wireless Debugging wire protocol client.
 * Implements CNXN, RSA AUTH (SHA1withRSA + ADB RSAPublicKey struct), and OPEN shell streams.
 */
class AdbTcpClient(private val context: Context) {

    private companion object {
        const val A_CNXN = 0x4e584e43
        const val A_AUTH = 0x48545541
        const val A_OPEN = 0x4e45504f
        const val A_OKAY = 0x59414b4f
        const val A_CLSE = 0x45534c43
        const val A_WRTE = 0x45545257

        const val AUTH_TYPE_TOKEN = 1
        const val AUTH_TYPE_SIGNATURE = 2
        const val AUTH_TYPE_RSAPUBLICKEY = 3

        const val ADB_VERSION = 0x01000000
        const val MAX_PAYLOAD = 256 * 1024
        const val KEY_SIZE_WORDS = 64 // 2048 bits / 32 bits
    }

    private data class AdbMessage(
        val command: Int,
        val arg0: Int,
        val arg1: Int,
        val payload: ByteArray
    )

    private val mutex = Mutex()
    private var socket: Socket? = null
    private var input: BufferedInputStream? = null
    private var output: BufferedOutputStream? = null
    private var nextLocalId = 10

    @Volatile
    var connectedHost: String? = null
        private set

    @Volatile
    var connectedPort: Int? = null
        private set

    @Volatile
    var deviceBanner: String = ""
        private set

    val isConnected: Boolean
        get() = socket?.let { it.isConnected && !it.isClosed } == true

    suspend fun connect(host: String, port: Int, timeoutMs: Int = 8000): AdbConnectionResult =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                disconnectLocked()
                try {
                    val cleanHost = host.trim().ifBlank { "127.0.0.1" }
                    val sock = Socket()
                    sock.connect(InetSocketAddress(cleanHost, port), timeoutMs)
                    sock.soTimeout = timeoutMs
                    val inStream = BufferedInputStream(sock.getInputStream())
                    val outStream = BufferedOutputStream(sock.getOutputStream())

                    socket = sock
                    input = inStream
                    output = outStream

                    val keyPair = loadOrCreateKeyPair()
                    val identity = "host::features=shell_v2,cmd\u0000".toByteArray(Charsets.UTF_8)
                    writeMessage(outStream, A_CNXN, ADB_VERSION, MAX_PAYLOAD, identity)

                    var sentPublicKey = false
                    var attempts = 0
                    while (attempts < 6) {
                        attempts++
                        val msg = readMessage(inStream)
                        when (msg.command) {
                            A_CNXN -> {
                                connectedHost = cleanHost
                                connectedPort = port
                                deviceBanner = msg.payload.toString(Charsets.UTF_8).trimEnd('\u0000')
                                return@withLock AdbConnectionResult(
                                    connected = true,
                                    banner = deviceBanner,
                                    messageVi = "Kết nối ADB Shell thành công tới $cleanHost:$port!"
                                )
                            }

                            A_AUTH -> {
                                if (msg.arg0 == AUTH_TYPE_TOKEN) {
                                    if (!sentPublicKey) {
                                        val sig = signToken(keyPair.private, msg.payload)
                                        writeMessage(outStream, A_AUTH, AUTH_TYPE_SIGNATURE, 0, sig)
                                        sentPublicKey = true
                                    } else {
                                        // Allow extra time for user to tap "Allow" on Android prompt
                                        sock.soTimeout = 25000
                                        val adbPub = encodeAdbPublicKey(keyPair.public as RSAPublicKey)
                                        writeMessage(outStream, A_AUTH, AUTH_TYPE_RSAPUBLICKEY, 0, adbPub)
                                    }
                                }
                            }

                            else -> {
                                disconnectLocked()
                                return@withLock AdbConnectionResult(
                                    connected = false,
                                    messageVi = "Phản hồi giao thức ADB không hợp lệ (mã 0x${msg.command.toString(16)})."
                                )
                            }
                        }
                    }

                    disconnectLocked()
                    AdbConnectionResult(
                        connected = false,
                        messageVi = "Xác thực ADB thất bại. Hãy kiểm tra thông báo \"Cho phép gỡ lỗi\" trên màn hình và thử kết nối lại."
                    )
                } catch (e: Exception) {
                    disconnectLocked()
                    val reason = when {
                        e.message?.contains("ECONNREFUSED", ignoreCase = true) == true ||
                            e.message?.contains("refused", ignoreCase = true) == true ->
                            "Cổng $port đang đóng. Hãy bật Gỡ lỗi không dây (Wireless Debugging) và nhập đúng số Cổng hiển thị trong Cài đặt, hoặc chạy \"adb tcpip 5555\"."
                        e.message?.contains("timed out", ignoreCase = true) == true ->
                            "Hết thời gian chờ kết nối/xác nhận trên $host:$port. Hãy đảm bảo đã bấm \"Cho phép\" gỡ lỗi trên điện thoại."
                        else ->
                            "Không thể kết nối ADB tới $host:$port (${e.message ?: "lỗi mạng cục bộ"})."
                    }
                    AdbConnectionResult(connected = false, messageVi = reason)
                }
            }
        }

    suspend fun runShellCommand(command: String, timeoutMs: Int = 10000): ShellResult =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val sock = socket
                val inStream = input
                val outStream = output
                if (sock == null || !sock.isConnected || sock.isClosed || inStream == null || outStream == null) {
                    return@withLock ShellResult(
                        success = false,
                        stdout = "",
                        stderr = "Chưa kết nối ADB Wi-Fi / TCP",
                        exitCode = -1
                    )
                }

                try {
                    sock.soTimeout = timeoutMs
                    val localId = nextLocalId++
                    val dest = "shell:$command\u0000".toByteArray(Charsets.UTF_8)
                    writeMessage(outStream, A_OPEN, localId, 0, dest)

                    val outputBuilder = StringBuilder()
                    var remoteId = 0

                    while (true) {
                        val msg = readMessage(inStream)
                        when (msg.command) {
                            A_OKAY -> {
                                if (msg.arg1 == localId) {
                                    remoteId = msg.arg0
                                }
                            }

                            A_WRTE -> {
                                if (msg.arg1 == localId) {
                                    remoteId = msg.arg0
                                    outputBuilder.append(msg.payload.toString(Charsets.UTF_8))
                                    writeMessage(outStream, A_OKAY, localId, remoteId, ByteArray(0))
                                }
                            }

                            A_CLSE -> {
                                if (msg.arg1 == localId || msg.arg0 == remoteId) {
                                    writeMessage(outStream, A_CLSE, localId, msg.arg0, ByteArray(0))
                                    break
                                }
                            }
                        }
                    }

                    val text = outputBuilder.toString().trim()
                    val failed = text.contains("Failure [", ignoreCase = true) ||
                        text.contains("Exception occurred", ignoreCase = true) ||
                        text.contains("SecurityException", ignoreCase = true)

                    ShellResult(
                        success = !failed,
                        stdout = text,
                        stderr = if (failed) text else "",
                        exitCode = if (failed) 1 else 0
                    )
                } catch (e: Exception) {
                    disconnectLocked()
                    ShellResult(
                        success = false,
                        stdout = "",
                        stderr = "Mất kết nối ADB Shell: ${e.message ?: "Socket closed"}",
                        exitCode = -1
                    )
                }
            }
        }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        mutex.withLock {
            disconnectLocked()
        }
    }

    private fun disconnectLocked() {
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        input = null
        output = null
        socket = null
        connectedHost = null
        connectedPort = null
        deviceBanner = ""
    }

    private fun writeMessage(
        out: BufferedOutputStream,
        command: Int,
        arg0: Int,
        arg1: Int,
        payload: ByteArray
    ) {
        val checksum = payload.fold(0) { acc, b -> acc + (b.toInt() and 0xFF) }
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(command)
            putInt(arg0)
            putInt(arg1)
            putInt(payload.size)
            putInt(checksum)
            putInt(command xor -1)
        }.array()
        out.write(header)
        if (payload.isNotEmpty()) {
            out.write(payload)
        }
        out.flush()
    }

    private fun readMessage(input: BufferedInputStream): AdbMessage {
        val headerBytes = readFully(input, 24)
        val buf = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN)
        val cmd = buf.int
        val arg0 = buf.int
        val arg1 = buf.int
        val dataLen = buf.int
        buf.int // checksum
        buf.int // magic

        val payload = if (dataLen > 0) readFully(input, dataLen) else ByteArray(0)
        return AdbMessage(cmd, arg0, arg1, payload)
    }

    private fun readFully(input: BufferedInputStream, length: Int): ByteArray {
        val result = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = input.read(result, offset, length - offset)
            if (read == -1) {
                throw IllegalStateException("EOF while reading ADB stream")
            }
            offset += read
        }
        return result
    }

    private fun loadOrCreateKeyPair(): KeyPair {
        val privFile = File(context.filesDir, "vp_adb_key.priv")
        val pubFile = File(context.filesDir, "vp_adb_key.pub")

        if (privFile.exists() && pubFile.exists()) {
            val restored = runCatching {
                val kf = KeyFactory.getInstance("RSA")
                val priv = kf.generatePrivate(PKCS8EncodedKeySpec(privFile.readBytes()))
                val pub = kf.generatePublic(X509EncodedKeySpec(pubFile.readBytes()))
                KeyPair(pub, priv)
            }.getOrNull()
            if (restored != null) return restored
        }

        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(2048)
        val pair = generator.generateKeyPair()
        runCatching {
            privFile.writeBytes(pair.private.encoded)
            pubFile.writeBytes(pair.public.encoded)
        }
        return pair
    }

    private fun signToken(privateKey: PrivateKey, token: ByteArray): ByteArray {
        // Standard ADB RSA signature uses SHA1 DigestInfo + PKCS#1 v1.5 padding over the 20-byte token
        val digestInfoPrefix = byteArrayOf(
            0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e,
            0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14
        )
        val sig = Signature.getInstance("NONEwithRSA")
        sig.initSign(privateKey)
        sig.update(digestInfoPrefix)
        sig.update(token)
        return sig.sign()
    }

    private fun encodeAdbPublicKey(publicKey: RSAPublicKey): ByteArray {
        val r32 = BigInteger.ZERO.setBit(32)
        val n = publicKey.modulus
        val r = BigInteger.ZERO.setBit(KEY_SIZE_WORDS * 32)
        val rr = r.modPow(BigInteger.valueOf(2), n)
        val rem = n.remainder(r32)
        val n0inv = rem.modInverse(r32).negate().and(r32.subtract(BigInteger.ONE)).toInt()

        val nWords = IntArray(KEY_SIZE_WORDS)
        val rrWords = IntArray(KEY_SIZE_WORDS)
        var tmpN = n
        var tmpRR = rr
        for (i in 0 until KEY_SIZE_WORDS) {
            nWords[i] = tmpN.remainder(r32).toInt()
            tmpN = tmpN.divide(r32)
            rrWords[i] = tmpRR.remainder(r32).toInt()
            tmpRR = tmpRR.divide(r32)
        }

        val struct = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(KEY_SIZE_WORDS)
            putInt(n0inv)
            nWords.forEach { putInt(it) }
            rrWords.forEach { putInt(it) }
            putInt(publicKey.publicExponent.toInt())
        }.array()

        val encoded = Base64.encodeToString(struct, Base64.NO_WRAP)
        return "$encoded vp-android-optimizer@android\u0000".toByteArray(Charsets.UTF_8)
    }
}
