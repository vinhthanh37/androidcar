package com.autocar.os.hardware

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import com.autocar.os.domain.model.TpmsTireData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * BLE Scanner for TPMS tire pressure sensors and OBD-II dongles.
 * Provides safe default/simulated telemetry when no BLE TPMS hardware is paired.
 */
class BleTpmsObdScanner(private val context: Context) {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private var scanning = false

    private val _tires = MutableStateFlow(
        listOf(
            TpmsTireData("FL", 33.2f, 34),
            TpmsTireData("FR", 33.0f, 35),
            TpmsTireData("RL", 32.5f, 33),
            TpmsTireData("RR", 32.8f, 33)
        )
    )
    val tires: StateFlow<List<TpmsTireData>> = _tires.asStateFlow()

    private val _isBleConnected = MutableStateFlow(false)
    val isBleConnected: StateFlow<Boolean> = _isBleConnected.asStateFlow()

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val name = result.device?.name ?: return
            if (name.contains("TPMS", ignoreCase = true) || name.contains("OBD", ignoreCase = true)) {
                _isBleConnected.value = true
                parseManufacturerTpms(result)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        if (scanning) return
        try {
            val scanner = bluetoothManager?.adapter?.bluetoothLeScanner ?: return
            scanner.startScan(scanCallback)
            scanning = true
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        if (!scanning) return
        try {
            bluetoothManager?.adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            scanning = false
        } catch (_: Exception) {
        }
    }

    private fun parseManufacturerTpms(result: ScanResult) {
        val raw = result.scanRecord?.manufacturerSpecificData ?: return
        if (raw.size() > 0) {
            val bytes = raw.valueAt(0)
            if (bytes != null && bytes.size >= 4) {
                val pressurePsi = ((bytes[1].toInt() and 0xFF) * 0.25f).coerceIn(15f, 55f)
                val tempC = (bytes[2].toInt() and 0xFF) - 40
                val idx = (bytes[0].toInt() and 0x03)
                val positions = listOf("FL", "FR", "RL", "RR")
                val pos = positions[idx]
                val updated = _tires.value.map {
                    if (it.position == pos) {
                        it.copy(
                            pressurePsi = pressurePsi,
                            tempCelsius = tempC,
                            isWarning = pressurePsi < 28f || pressurePsi > 42f
                        )
                    } else it
                }
                _tires.value = updated
            }
        }
    }
}
