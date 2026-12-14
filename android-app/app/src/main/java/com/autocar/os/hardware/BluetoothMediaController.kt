package com.autocar.os.hardware

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Controls Bluetooth A2DP playback via MediaSession/AudioManager media key dispatch
 * and launches the head-unit's default hands-free phone dialer.
 */
class BluetoothMediaController(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _trackTitle = MutableStateFlow("Nhạc Bluetooth (A2DP)")
    val trackTitle: StateFlow<String> = _trackTitle.asStateFlow()

    private val _artistName = MutableStateFlow("Chạm Play để phát từ điện thoại")
    val artistName: StateFlow<String> = _artistName.asStateFlow()

    fun togglePlayPause() {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        _isPlaying.value = !_isPlaying.value
    }

    fun nextTrack() {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        _isPlaying.value = true
    }

    fun previousTrack() {
        dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        _isPlaying.value = true
    }

    private fun dispatchMediaKey(keyCode: Int) {
        val down = KeyEvent(KeyEvent.ACTION_DOWN, keyCode)
        val up = KeyEvent(KeyEvent.ACTION_UP, keyCode)
        audioManager.dispatchMediaKeyEvent(down)
        audioManager.dispatchMediaKeyEvent(up)
    }

    fun openHandsFreeDialer() {
        val intent = Intent(Intent.ACTION_DIAL).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }
}
