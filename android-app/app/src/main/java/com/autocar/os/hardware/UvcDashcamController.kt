package com.autocar.os.hardware

import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages USB UVC Dashcam (480p/720p) via Android USB Host.
 * Strictly isolated from the vehicle's OEM 360-degree camera system.
 */
class UvcDashcamController(private val context: Context) {

    enum class Resolution(val width: Int, val height: Int, val label: String) {
        SD_480P(640, 480, "480p"),
        HD_720P(1280, 720, "720p")
    }

    private val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager

    private val _connectedCameraName = MutableStateFlow<String?>(null)
    val connectedCameraName: StateFlow<String?> = _connectedCameraName.asStateFlow()

    private val _resolution = MutableStateFlow(Resolution.HD_720P)
    val resolution: StateFlow<Resolution> = _resolution.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    fun scanUsbDashcams(): UsbDevice? {
        val deviceList = usbManager.deviceList.values
        // UVC Video Class = 14 (0x0E) or Misc Class = 239 (0xEF) with Video Interface
        val cam = deviceList.firstOrNull { device ->
            device.deviceClass == 14 || device.deviceClass == 239 ||
                (0 until device.interfaceCount).any { idx ->
                    device.getInterface(idx).interfaceClass == 14
                }
        }
        _connectedCameraName.value = cam?.productName ?: cam?.deviceName
        _isRecording.value = cam != null
        return cam
    }

    fun toggleResolution() {
        _resolution.value = if (_resolution.value == Resolution.HD_720P) {
            Resolution.SD_480P
        } else {
            Resolution.HD_720P
        }
    }
}
