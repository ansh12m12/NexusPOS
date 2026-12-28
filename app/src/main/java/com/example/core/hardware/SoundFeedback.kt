package com.example.core.hardware

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * Zero-permission audio feedback helper for barcode/QR scanning.
 * Toggleable via UserPrefs.scanBeepEnabled and synced from MainActivity.
 */
object SoundFeedback {
    @Volatile
    var scanBeepEnabled: Boolean = true

    /**
     * Plays a crisp short confirmation beep when a barcode or QR code is scanned.
     * Safely no-ops if disabled or if the device audio service is unavailable (e.g., unit tests).
     */
    fun playScanBeep(enabled: Boolean = scanBeepEnabled) {
        if (!enabled) return
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
            try {
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, 90)
            } finally {
                // Allow brief tone playback before releasing native handle.
                try {
                    Thread.sleep(110L)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
                tone.release()
            }
        }
    }
}
