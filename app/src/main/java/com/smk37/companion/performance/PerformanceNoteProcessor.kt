package com.smk37.companion.performance

import kotlin.math.abs

/**
 * Pure note transformations for app-only performance features.
 * These do not send SysEx or assume undocumented SMK-37 button messages.
 */
object PerformanceNoteProcessor {
    private val scaleDegrees = mapOf(
        "MAJOR" to listOf(0, 2, 4, 5, 7, 9, 11),
        "MINOR" to listOf(0, 2, 3, 5, 7, 8, 10),
        "PENTATONIC" to listOf(0, 2, 4, 7, 9),
        "BLUES" to listOf(0, 3, 5, 6, 7, 10),
        "DORIAN" to listOf(0, 2, 3, 5, 7, 9, 10),
        "MIXOLYDIAN" to listOf(0, 2, 4, 5, 7, 9, 10)
    )

    private val chordIntervals = mapOf(
        "OFF" to listOf(0),
        "MAJOR" to listOf(0, 4, 7),
        "MINOR" to listOf(0, 3, 7),
        "DIMINISHED" to listOf(0, 3, 6),
        "AUGMENTED" to listOf(0, 4, 8),
        "SUS2" to listOf(0, 2, 7),
        "SUS4" to listOf(0, 5, 7),
        "DOM7" to listOf(0, 4, 7, 10),
        "MAJ7" to listOf(0, 4, 7, 11),
        "MIN7" to listOf(0, 3, 7, 10)
    )

    fun quantize(note: Int, enabled: Boolean, root: Int, scale: String): Int {
        val safeNote = note.coerceIn(0, 127)
        if (!enabled) return safeNote
        val degrees = scaleDegrees[scale.uppercase()] ?: scaleDegrees.getValue("MAJOR")
        val rootClass = root.mod(12)
        return (safeNote - 6..safeNote + 6)
            .filter { it in 0..127 && (it - rootClass).mod(12) in degrees }
            .minWithOrNull(compareBy<Int> { abs(it - safeNote) }.thenBy { it })
            ?: safeNote
    }

    fun chordNotes(rootNote: Int, chord: String): List<Int> {
        val intervals = chordIntervals[chord.uppercase()] ?: chordIntervals.getValue("OFF")
        return intervals.map { (rootNote + it).coerceIn(0, 127) }.distinct()
    }

    fun arpeggioSequence(notes: List<Int>, mode: String, octaves: Int): List<Int> {
        val safeOctaves = octaves.coerceIn(1, 4)
        val expanded = (0 until safeOctaves).flatMap { octave ->
            notes.map { (it + octave * 12).coerceIn(0, 127) }
        }.distinct().sorted()
        if (expanded.size <= 1) return expanded
        return when (mode.uppercase()) {
            "DOWN" -> expanded.asReversed()
            "UP_DOWN" -> expanded + expanded.dropLast(1).drop(1).asReversed()
            else -> expanded
        }
    }

    fun stepDurationMs(bpm: Int, division: String): Long {
        val quarter = 60_000.0 / bpm.coerceIn(40, 240)
        val factor = when (division.uppercase()) {
            "1/4" -> 1.0
            "1/8" -> 0.5
            "1/8T" -> 1.0 / 3.0
            "1/16" -> 0.25
            "1/16T" -> 1.0 / 6.0
            "1/32" -> 0.125
            else -> 0.5
        }
        return (quarter * factor).toLong().coerceAtLeast(20L)
    }
}
