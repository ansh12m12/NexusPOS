package com.example.core.hardware

/**
 * Pure Kotlin burst detector for USB/Bluetooth HID barcode scanners.
 *
 * HID scanners emit printable characters very rapidly (typically 5–30 ms apart)
 * followed by Enter/Return. Tracking inter-key gaps prevents normal human typing
 * from accidentally triggering a barcode lookup while capturing rapid scans
 * anywhere on the POS billing screen.
 */
class HidBarcodeBuffer(
    private val maxInterKeyGapMs: Long = 80L,
    private val minLength: Int = 4,
    private val maxLength: Int = 128
) {
    private val buffer = StringBuilder()
    private var lastCharTimeMs: Long = -1L

    /**
     * Feeds a printable character into the buffer.
     * If more than [maxInterKeyGapMs] elapsed since the previous character,
     * the previous sequence is discarded and a new candidate burst starts.
     */
    fun onChar(ch: Char, timestampMs: Long) {
        if (ch.code < 0x20 || ch.code == 0x7F) return
        if (lastCharTimeMs >= 0L) {
            val delta = timestampMs - lastCharTimeMs
            if (delta < 0L || delta > maxInterKeyGapMs) {
                buffer.clear()
            }
        }
        if (buffer.length < maxLength) {
            buffer.append(ch)
        }
        lastCharTimeMs = timestampMs
    }

    /**
     * Completes the current candidate burst on Enter/Return.
     * Returns the trimmed barcode string if it looks like a real scanner burst,
     * or null otherwise. Always resets internal state.
     */
    fun onEnter(timestampMs: Long): String? {
        val elapsedSinceLast = if (lastCharTimeMs >= 0L) timestampMs - lastCharTimeMs else Long.MAX_VALUE
        val candidate = buffer.toString().trim()
        clear()
        return if (elapsedSinceLast in 0L..maxInterKeyGapMs && candidate.length >= minLength) {
            candidate
        } else {
            null
        }
    }

    fun clear() {
        buffer.clear()
        lastCharTimeMs = -1L
    }

    fun currentLength(): Int = buffer.length
}
