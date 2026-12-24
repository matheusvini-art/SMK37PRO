package com.smk37.companion.midi

/**
 * Stable, source-aware identifiers for assignable MIDI controls.
 *
 * The source port is part of the identity because Android MIDI can expose the
 * same controller through mirrored ports. Poly pressure also includes its note
 * so one key cannot accidentally drive a mapping learned from another key.
 */
object MidiControlBinding {
    fun note(sourcePortIndex: Int, channel: Int, note: Int): String =
        "NOTE:${sourcePortIndex.coerceAtLeast(0)}:${channel.coerceIn(0, 15)}:${note.coerceIn(0, 127)}"

    fun channelAftertouch(sourcePortIndex: Int, channel: Int): String =
        "AT:${sourcePortIndex.coerceAtLeast(0)}:${channel.coerceIn(0, 15)}"

    fun polyAftertouch(sourcePortIndex: Int, channel: Int, note: Int): String =
        "PAT:${sourcePortIndex.coerceAtLeast(0)}:${channel.coerceIn(0, 15)}:${note.coerceIn(0, 127)}"

    fun pitchBend(sourcePortIndex: Int, channel: Int): String =
        "PB:${sourcePortIndex.coerceAtLeast(0)}:${channel.coerceIn(0, 15)}"
}
