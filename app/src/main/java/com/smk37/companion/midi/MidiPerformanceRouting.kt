package com.smk37.companion.midi

/**
 * Identifies controller messages that must reach the instrument engine even
 * when they are not assigned to a user-facing knob or fader.
 */
object MidiPerformanceRouting {
    const val SUSTAIN_CC = 64

    fun shouldForwardControlChange(controller: Int): Boolean =
        controller == SUSTAIN_CC

    /** Preserve the complete unsigned 14-bit MIDI pitch-wheel range. */
    fun normalizePitchBend(value: Int): Int =
        value.coerceIn(0, 16_383)
}
