package com.vexora.app.data.print

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.vexora.app.core.model.PaperWidth
import com.vexora.app.core.model.PrinterConnection
import com.vexora.app.core.model.PrinterSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Per-device printer settings, kept in SharedPreferences. */
object PrinterPrefs {
    private const val PREFS = "vexora_printer"

    fun load(context: Context): PrinterSettings {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return PrinterSettings(
            connection = PrinterConnection.entries.firstOrNull {
                it.name == p.getString("connection", null)
            } ?: PrinterConnection.NONE,
            bluetoothAddress = p.getString("bt_address", "") ?: "",
            bluetoothName = p.getString("bt_name", "") ?: "",
            wifiIp = p.getString("wifi_ip", "") ?: "",
            wifiPort = p.getInt("wifi_port", 9100),
            paperWidth = PaperWidth.entries.firstOrNull {
                it.name == p.getString("paper", null)
            } ?: PaperWidth.MM58,
            autoPrint = p.getBoolean("auto_print", false)
        )
    }

    fun save(context: Context, settings: PrinterSettings) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("connection", settings.connection.name)
            .putString("bt_address", settings.bluetoothAddress)
            .putString("bt_name", settings.bluetoothName)
            .putString("wifi_ip", settings.wifiIp)
            .putInt("wifi_port", settings.wifiPort)
            .putString("paper", settings.paperWidth.name)
            .putBoolean("auto_print", settings.autoPrint)
            .apply()
    }
}

data class PairedPrinter(val name: String, val address: String)

/**
 * ESC/POS transport over Bluetooth SPP (RFCOMM) or Wi-Fi/LAN raw socket
 * (port 9100). No discovery: Bluetooth printers must already be paired in
 * Android Bluetooth settings, so no location permission is needed.
 */
object ReceiptPrinter {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private const val CONNECT_TIMEOUT_MS = 8_000L
    private const val WIFI_TIMEOUT_MS = 5_000

    fun hasBluetoothPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED

    private fun adapter(context: Context): BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    fun bluetoothSupported(context: Context): Boolean = adapter(context) != null

    fun bluetoothEnabled(context: Context): Boolean = adapter(context)?.isEnabled == true

    /** Paired devices; empty when unsupported/off/no permission. */
    @SuppressLint("MissingPermission")
    fun pairedDevices(context: Context): List<PairedPrinter> {
        if (!hasBluetoothPermission(context)) return emptyList()
        val adapter = adapter(context) ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()
        return try {
            adapter.bondedDevices.orEmpty()
                .map { PairedPrinter(it.name ?: "Bluetooth printer", it.address) }
                .sortedBy { it.name.lowercase() }
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    /** Prints [bytes]; returns a user-facing error message, or null on success. */
    suspend fun print(
        context: Context, settings: PrinterSettings, bytes: ByteArray
    ): String? = withContext(Dispatchers.IO) {
        when (settings.connection) {
            PrinterConnection.NONE ->
                "No printer set up. Go to Settings > Printer to add one."
            PrinterConnection.BLUETOOTH -> printBluetooth(context, settings, bytes)
            PrinterConnection.WIFI -> printWifi(settings, bytes)
        }
    }

    @SuppressLint("MissingPermission")
    private fun printBluetooth(
        context: Context, settings: PrinterSettings, bytes: ByteArray
    ): String? {
        if (settings.bluetoothAddress.isBlank()) {
            return "No Bluetooth printer selected. Go to Settings > Printer."
        }
        if (!hasBluetoothPermission(context)) {
            return "Bluetooth permission needed. Allow it in Settings > Printer."
        }
        val adapter = adapter(context)
            ?: return "This phone does not support Bluetooth printing."
        if (!adapter.isEnabled) return "Bluetooth is OFF. Turn it on and try again."
        var socket: BluetoothSocket? = null
        return try {
            val device = adapter.getRemoteDevice(settings.bluetoothAddress)
            adapter.cancelDiscovery()
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            connectWithTimeout(socket, CONNECT_TIMEOUT_MS)
            socket.outputStream.write(bytes)
            socket.outputStream.flush()
            Thread.sleep(300) // let the printer drain before closing
            null
        } catch (e: SecurityException) {
            "Bluetooth permission needed. Allow it in Settings > Printer."
        } catch (e: IOException) {
            "Could not reach the Bluetooth printer. Check it is ON, paired " +
                "and in range, then try again."
        } catch (e: Exception) {
            "Printing failed: ${e.message ?: "unknown error"}"
        } finally {
            try { socket?.close() } catch (_: IOException) { }
        }
    }

    /** BluetoothSocket.connect() blocks with no timeout; bound it with a latch. */
    private fun connectWithTimeout(socket: BluetoothSocket, timeoutMs: Long) {
        val latch = CountDownLatch(1)
        var failure: Exception? = null
        val thread = Thread {
            try {
                socket.connect()
            } catch (e: Exception) {
                failure = e
            } finally {
                latch.countDown()
            }
        }.apply { isDaemon = true; start() }
        if (!latch.await(timeoutMs, TimeUnit.MILLISECONDS)) {
            try { socket.close() } catch (_: IOException) { }
            throw IOException("Bluetooth connect timed out")
        }
        failure?.let { throw it }
    }

    private fun printWifi(settings: PrinterSettings, bytes: ByteArray): String? {
        if (!settings.isConfigured) {
            return "Wi-Fi printer IP is not set. Go to Settings > Printer."
        }
        var socket: Socket? = null
        return try {
            socket = Socket()
            socket.connect(
                InetSocketAddress(settings.wifiIp.trim(), settings.wifiPort),
                WIFI_TIMEOUT_MS
            )
            socket.soTimeout = WIFI_TIMEOUT_MS
            socket.getOutputStream().write(bytes)
            socket.getOutputStream().flush()
            Thread.sleep(300)
            null
        } catch (e: IOException) {
            "Could not reach the printer at ${settings.wifiIp}:${settings.wifiPort}. " +
                "Check the printer is ON and on the same Wi-Fi network."
        } catch (e: Exception) {
            "Printing failed: ${e.message ?: "unknown error"}"
        } finally {
            try { socket?.close() } catch (_: IOException) { }
        }
    }
}
