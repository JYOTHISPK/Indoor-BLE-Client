package com.poc.bleudp

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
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
    private lateinit var startBtn: Button
    private lateinit var stopBtn: Button

    private var isScanning: Boolean = false
    private var scanner: BluetoothLeScanner? = null
    private val activeBeacons = mutableMapOf<Int, Int>() // minor -> rssi
    private var rawCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val ipInput = EditText(this).apply {
            hint = "Laptop IPv4 (e.g. 192.168.1.10)"
            setText(targetIp)
        }
        startBtn = Button(this).apply { text = "Start BLE -> UDP :8080" }
        stopBtn = Button(this).apply {
            text = "Stop"
            isEnabled = false
        }
        logView = TextView(this).apply { text = "Idle...\n" }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 80, 40, 40)
            addView(ipInput)
            addView(startBtn)
            addView(stopBtn)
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

        stopBtn.setOnClickListener {
            stopScan()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startScan() {
        if (isScanning) {
            logView.text = "Already scanning. Stop first if you want to restart.\n\n${formatActiveBeacons()}"
            return
        }

        val btManager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        val bleScanner = btManager.adapter?.bluetoothLeScanner
        if (bleScanner == null) {
            logView.text = "Bluetooth is OFF or unavailable.\n"
            return
        }

        try {
            if (socket == null || socket?.isClosed == true) {
                socket = DatagramSocket()
            }
        } catch (e: Exception) {
            logView.text = "Failed to open UDP socket: ${e.message}\n"
            return
        }

        scanner = bleScanner
        activeBeacons.clear()
        rawCount = 0

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        try {
            bleScanner.startScan(null, settings, scanCallback)
            isScanning = true
            startBtn.isEnabled = false
            stopBtn.isEnabled = true
            logView.text = "Scanning & streaming to $targetIp:$targetPort...\n\nNo beacons detected yet."
        } catch (e: Exception) {
            isScanning = false
            startBtn.isEnabled = true
            stopBtn.isEnabled = false
            logView.text = "Failed to start scan: ${e.message}\n"
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopScan() {
        if (!isScanning) {
            logView.text = "Not scanning.\n\n${formatActiveBeacons()}"
            return
        }

        try {
            scanner?.stopScan(scanCallback)
        } catch (_: Exception) {
            // Ignore stop errors; we still reset local state.
        }

        isScanning = false
        startBtn.isEnabled = true
        stopBtn.isEnabled = false
        logView.text = "Stopped scanning.\n\n${formatActiveBeacons()}"
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanFailed(errorCode: Int) {
            runOnUiThread {
                isScanning = false
                startBtn.isEnabled = true
                stopBtn.isEnabled = false
                logView.text = "SCAN FAILED! Error code: $errorCode\n\n${formatActiveBeacons()}"
            }
        }

        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val reading = IBeaconParser.parse(
                manufacturerData = result.scanRecord?.getManufacturerSpecificData(0x004C),
                rssi = result.rssi
            )

            if (reading != null) {
                // Send UDP in background (format unchanged).
                val json = IBeaconParser.toJson(reading)
                executor.execute {
                    try {
                        val bytes = json.toByteArray()
                        val packet = DatagramPacket(bytes, bytes.size, InetAddress.getByName(targetIp), targetPort)
                        socket?.send(packet)
                    } catch (_: Exception) {
                    }
                }
            }

            runOnUiThread {
                rawCount++
                if (reading != null) {
                    activeBeacons[reading.minor] = reading.rssi
                }

                val header = if (reading != null) {
                    "IBEACON FOUND!\nLast: Minor ${reading.minor} | RSSI ${reading.rssi} dBm"
                } else {
                    "Raw BLE seen: $rawCount (No iBeacon yet)\nLast: ${result.device.address} | ${result.rssi} dBm"
                }

                logView.text = buildString {
                    append(header)
                    append("\nRaw BLE seen: ")
                    append(rawCount)
                    append("\n\nActive beacons:\n")
                    append(formatActiveBeacons())
                }
            }
        }
    }

    private fun formatActiveBeacons(): String {
        if (activeBeacons.isEmpty()) return "(none)"
        return activeBeacons.entries
            .sortedBy { it.key }
            .joinToString(separator = "\n") { (minor, rssi) ->
                "Minor $minor: $rssi dBm"
            }
    }

    @SuppressLint("MissingPermission")
    override fun onDestroy() {
        if (isScanning) {
            try {
                scanner?.stopScan(scanCallback)
            } catch (_: Exception) {
            }
            isScanning = false
        }
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        socket = null
        super.onDestroy()
    }
}
