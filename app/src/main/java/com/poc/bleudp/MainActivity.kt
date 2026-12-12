package com.poc.bleudp

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private var socket: DatagramSocket? = null
    private var targetIp = "192.168.1.100"
    private val targetPort = 8080
    private lateinit var logView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val ipInput = EditText(this).apply {
            hint = "Laptop IPv4 (e.g. 192.168.1.10)"
            setText(targetIp)
        }
        val startBtn = Button(this).apply { text = "Start BLE -> UDP :8080" }
        logView = TextView(this).apply { text = "Idle...\n" }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 80, 40, 40)
            addView(ipInput)
            addView(startBtn)
            addView(logView)
        }
        setContentView(layout)

        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        requestPermissions(perms, 1)

        startBtn.setOnClickListener {
            targetIp = ipInput.text.toString().trim()
            startScan()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startScan() {
        val btManager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        val scanner = btManager.adapter?.bluetoothLeScanner
        if (scanner == null) {
            logView.text = "Bluetooth is OFF.\n"
            return
        }
        socket = DatagramSocket()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        scanner.startScan(null, settings, scanCallback)
        logView.text = "Scanning & streaming to $targetIp:$targetPort...\n"
    }

    private var rawCount = 0

    private val scanCallback = object : ScanCallback() {
        override fun onScanFailed(errorCode: Int) {
            runOnUiThread { logView.text = "SCAN FAILED! Error code: $errorCode\n" }
        }

        override fun onScanResult(callbackType: Int, result: ScanResult) {
            rawCount++
            val data = result.scanRecord?.getManufacturerSpecificData(0x004C)
            if (data == null || data.size < 23 || data[0].toInt() != 0x02 || data[1].toInt() != 0x15) {
                runOnUiThread {
                    logView.text = "Raw BLE seen: $rawCount (No iBeacon yet)\nLast: ${result.device.address} | ${result.rssi} dBm"
                }
                return
            }

            val minor = ((data[20].toInt() and 0xFF) shl 8) or (data[21].toInt() and 0xFF)
            val rssi = result.rssi
            val json = """{"type":"ble","minor":$minor,"rssi":$rssi}"""

            runOnUiThread { logView.text = "IBEACON FOUND!\nMinor: $minor | RSSI: $rssi dBm\nRaw seen: $rawCount" }

            executor.execute {
                try {
                    val bytes = json.toByteArray()
                    val packet = DatagramPacket(bytes, bytes.size, InetAddress.getByName(targetIp), targetPort)
                    socket?.send(packet)
                } catch (_: Exception) {}
            }
        }
    }
}
