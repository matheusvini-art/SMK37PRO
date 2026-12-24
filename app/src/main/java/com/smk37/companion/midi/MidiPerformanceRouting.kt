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

    private val PAD_MIDI_OFFSETS = intArrayOf(
        4, 5, 6, 7, 12, 13, 14, 15,
        0, 1, 2, 3, 8, 9, 10, 11
    )

    /** Maps the SMK-37 Pro's physical 4x4 pad note layout to zero-based pad indices. */
    fun padIndexForNote(
        channel: Int,
        note: Int,
        padChannel: Int = 9,
        baseNote: Int = 36
    ): Int? {
        if (channel != padChannel || note !in 0..127) return null
        val index = PAD_MIDI_OFFSETS.indexOf(note - baseNote)
        return index.takeIf { it >= 0 }
    }
}
