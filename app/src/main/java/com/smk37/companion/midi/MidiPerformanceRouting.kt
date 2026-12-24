package com.smk37.companion.midi

/**
 * Identifies controller messages that must reach the instrument engine even
 * when they are not assigned to a user-facing knob or fader.
 */
object MidiPerformanceRouting {
    const val SUSTAIN_CC = 64

    fun shouldForwardControlChange(controller: Int): Boolean =
        controller == SUSTAIN_CC
}
