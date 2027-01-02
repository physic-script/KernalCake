
package com.kernelcake.root

import android.content.Context
import android.os.Build
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.android.AdbMdns
import io.github.muntashirakon.adb.AdbStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.security.PrivateKey
import java.security.cert.Certificate
import java.util.concurrent.TimeUnit

/** Minimal same-headset Wireless ADB client. The exploit is invoked only inside an ADB shell session. */
class AdbBridge(private val context: Context) {
    companion object {
        const val TARGET_BUILD = "52433670036000520"
        const val TARGET_KERNEL = "5.10.246-gd7102a837402"
        private const val LOOPBACK = "127.0.0.1"
        private const val REMOTE = "/data/local/tmp/kernelcake"
        private const val TARGET_NAME = "q3_52433670036000520"
    }

    private val keys = QuestAdbKeyStore(File(context.filesDir, "adb-identity"))
    @Volatile private var manager: QuestAdbManager? = null
    val isConnected: Boolean get() = manager?.isConnected == true

    suspend fun pair(code: String): String = withContext(Dispatchers.IO) {
        require(code.trim().length == 6) { "Enter the six-digit code shown by Wireless debugging." }
        val identity = keys.loadOrCreate()
        val ports = discover(AdbMdns.SERVICE_TYPE_TLS_PAIRING, 12_000)
        if (ports.isEmpty()) error("No pairing service found. Keep the headset pairing dialog open and enable Wireless debugging.")
        var last: Exception? = null
        for (port in ports) {
            val m = newManager(identity)
            try {
                m.pair(LOOPBACK, port, code.trim())
                m.disconnect()
                return@withContext connectInternal()
            } catch (e: Exception) {
                last = e
                runCatching { m.disconnect() }
            }
        }
        error("ADB pairing failed: ${last?.message ?: "no pairing service responded"}")
    }

    suspend fun connect(): String = withContext(Dispatchers.IO) { connectInternal() }

    private suspend fun connectInternal(): String {
        manager?.let { if (it.isConnected) return "Wireless ADB connected to 127.0.0.1" }
        val ports = discover(AdbMdns.SERVICE_TYPE_TLS_CONNECT, 8_000)
        if (ports.isEmpty()) error("No ADB connect port found. Enable Wireless debugging, pair, then retry.")
        var last: Exception? = null
        for (port in ports) {
            val m = newManager(keys.loadOrCreate())
            try {
                if (m.connect(LOOPBACK, port) && m.isConnected) {
                    manager?.let { runCatching { it.disconnect() } }
                    manager = m
                    val id = shell("id")
                    return "Connected on loopback:$port\n$id"
                }
            } catch (e: Exception) {
                last = e
                runCatching { m.disconnect() }
            }
        }
        error("ADB connection failed: ${last?.message ?: "no service accepted the connection"}")
    }

    private suspend fun discover(type: String, timeoutMs: Long): List<Int> =
        withTimeoutOrNull(timeoutMs) {
            val found = java.util.concurrent.CopyOnWriteArraySet<Int>()
            val first = CompletableDeferred<Unit>()
            val mdns = AdbMdns(context, type) { _, port ->
                if (port in 1..65535) {
                    found.add(port)
                    if (!first.isCompleted) first.complete(Unit)
                }
            }
            try {
                mdns.start()
                first.await()
                delay(250)
                found.toList()
            } finally {
                runCatching { mdns.stop() }
            }
        } ?: emptyList()

    suspend fun shell(command: String): String = withContext(Dispatchers.IO) {
        val m = manager?.takeIf { it.isConnected } ?: error("Wireless ADB is disconnected.")
        val marker = "__KC_DONE__"
        val stream = m.openStream("shell:$command; echo $marker:\$?")
        val text = try {
            readUntil(stream, marker, 60_000)
        } finally {
            runCatching { stream.close() }
        }
        val idx = text.indexOf(marker)
        if (idx < 0) text else text.substring(0, idx).trimEnd()
    }

    suspend fun runRootEngine(): String = withContext(Dispatchers.IO) {
        val actualBuild = shell("getprop ro.build.version.incremental").trim()
        val actualKernel = shell("uname -r").trim()
        if (actualBuild != TARGET_BUILD || actualKernel != TARGET_KERNEL) {
            error("HARD STOP: target mismatch. Found $actualBuild / $actualKernel. No exploit files were run.")
        }

        shell("mkdir -p $REMOTE/targets/$TARGET_NAME")
        pushAsset("fuguquest", "$REMOTE/fuguquest")
        pushAsset("target.json", "$REMOTE/targets/$TARGET_NAME.json")
        pushAsset("llcc_perfmon.ko", "$REMOTE/targets/$TARGET_NAME/llcc_perfmon.ko")
        pushAsset("usbip-vudc.ko", "$REMOTE/targets/$TARGET_NAME/usbip-vudc.ko")
        pushAsset("init.insmod.cfg", "$REMOTE/targets/$TARGET_NAME/init.insmod.cfg")
        shell("chmod 700 $REMOTE/fuguquest")

        val log = shell("cd $REMOTE && ./fuguquest --local -t targets/$TARGET_NAME.json --adb-root")
        val verify = shell("id")

        if (Regex("uid=0(?:\\D|$)").containsMatchIn(verify)) {
            "ROOT VERIFIED in ADB shell\n$verify\n\nEngine output:\n$log\n\nThis is temporary RAM-only root. Reboot to restore the normal kernel state."
        } else {
            "ROOT NOT VERIFIED\nVerification: $verify\n\nEngine output:\n$log"
        }
    }

    private suspend fun pushAsset(assetName: String, remotePath: String) {
        val local = File(context.cacheDir, assetName)
        context.assets.open(assetName).use { input ->
            local.outputStream().use { output -> input.copyTo(output) }
        }
        val m = manager?.takeIf { it.isConnected } ?: error("Wireless ADB disconnected")
        val marker = "__KC_PUSH_DONE__"
        val stream = m.openStream("shell:head -c ${local.length()} > '$remotePath'; echo $marker=\$?")
        try {
            val out = stream.openOutputStream()
            local.inputStream().use {
                it.copyTo(out)
                out.flush()
            }
            val response = readUntil(stream, marker, 120_000)
            if (!response.contains("$marker=0")) error("Failed to transfer $assetName: $response")
        } finally {
            runCatching { stream.close() }
        }
    }

    private fun readUntil(stream: AdbStream, marker: String, timeoutMs: Long): String {
        val input = stream.openInputStream()
        val out = StringBuilder()
        val buffer = ByteArray(4096)
        val end = android.os.SystemClock.elapsedRealtime() + timeoutMs

        while (android.os.SystemClock.elapsedRealtime() < end) {
            val available = runCatching { input.available() }.getOrElse { -1 }
            if (available < 0) break

            if (available > 0) {
                val n = input.read(buffer, 0, minOf(available, buffer.size))
                if (n < 0) break
                out.append(String(buffer, 0, n))

                if (out.contains(marker) &&
                    out.toString().substringAfter(marker).contains('\n')
                ) break
            } else {
                if (stream.isClosed) break
                Thread.sleep(10)
            }
        }
        return out.toString()
    }

    private fun newManager(identity: QuestAdbIdentity) =
        QuestAdbManager(identity).apply {
            setApi(Build.VERSION.SDK_INT)
            setTimeout(30, TimeUnit.SECONDS)
            setThrowOnUnauthorised(true)
        }

    private class QuestAdbManager(private val identity: QuestAdbIdentity) :
        AbsAdbConnectionManager() {
        override fun getPrivateKey(): PrivateKey = identity.privateKey
        override fun getCertificate(): Certificate = identity.certificate
        override fun getDeviceName(): String = "KernelCake@quest"
    }
}
