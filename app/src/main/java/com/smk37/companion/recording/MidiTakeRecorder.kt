package com.smk37.companion.recording

import com.smk37.companion.midi.MidiEvent
import java.io.ByteArrayOutputStream

data class TimedMidiEvent(val offsetMicros: Long, val event: MidiEvent)

/** Bounded capture using monotonic timestamps relative to the record command. */
class MidiTakeRecorder(private val maxEvents: Int = 100_000) {
    private val events = ArrayList<TimedMidiEvent>()
    private var startedAtNanos: Long? = null
    private var recording = false

    init { require(maxEvents in 1..1_000_000) }

    @Synchronized
    fun start(nowNanos: Long) {
        events.clear()
        startedAtNanos = nowNanos
        recording = true
    }

    @Synchronized
    fun record(event: MidiEvent, nowNanos: Long): Boolean {
        if (!recording) return false
        if (events.size >= maxEvents) {
            recording = false
            return false
        }
        val start = startedAtNanos ?: return false
        val offsetMicros = ((nowNanos - start).coerceAtLeast(0L)) / 1_000L
        events += TimedMidiEvent(offsetMicros, event)
        return true
    }

    @Synchronized fun stop() { recording = false }
    @Synchronized fun isRecording(): Boolean = recording
    @Synchronized fun eventCount(): Int = events.size
    @Synchronized fun snapshot(): List<TimedMidiEvent> = events.toList()
}

/** Standard MIDI File format 0, one track, 480 ticks per quarter note. */
object StandardMidiFileEncoder {
    const val TICKS_PER_QUARTER = 480

    fun encode(events: List<TimedMidiEvent>, bpm: Int): ByteArray {
        require(bpm in 20..300) { "BPM fora do intervalo suportado" }
        require(events.isNotEmpty()) { "A captura MIDI está vazia" }
        require(events.size <= 100_000) { "A captura excede o limite de exportação" }

        val microsPerQuarter = 60_000_000L / bpm
        val scheduled = events.mapIndexed { index, timed ->
            val micros = timed.offsetMicros.coerceAtLeast(0L)
            val wholeBeats = micros / microsPerQuarter
            val remainder = micros % microsPerQuarter
            val ticks = wholeBeats * TICKS_PER_QUARTER +
                (remainder * TICKS_PER_QUARTER) / microsPerQuarter
            Triple(ticks.coerceAtMost(0x0FFFFFFFL).toInt(), index, midiBytes(timed.event))
        }.sortedWith(compareBy<Triple<Int, Int, ByteArray>> { it.first }.thenBy { it.second })

        val track = ByteArrayOutputStream()
        track.write(0x00)
        track.write(0xFF)
        track.write(0x51)
        track.write(0x03)
        track.write((microsPerQuarter shr 16).toInt() and 0xFF)
        track.write((microsPerQuarter shr 8).toInt() and 0xFF)
        track.write(microsPerQuarter.toInt() and 0xFF)

        var previousTick = 0
        for ((tick, _, message) in scheduled) {
            writeVariableLength(track, (tick - previousTick).coerceAtLeast(0))
            track.write(message)
            previousTick = tick
        }
        track.write(0x00)
        track.write(0xFF)
        track.write(0x2F)
        track.write(0x00)

        val trackBytes = track.toByteArray()
        val file = ByteArrayOutputStream()
        file.write(byteArrayOf(0x4D, 0x54, 0x68, 0x64))
        writeInt32(file, 6)
        writeInt16(file, 0)
        writeInt16(file, 1)
        writeInt16(file, TICKS_PER_QUARTER)
        file.write(byteArrayOf(0x4D, 0x54, 0x72, 0x6B))
        writeInt32(file, trackBytes.size)
        file.write(trackBytes)
        return file.toByteArray()
    }

    private fun midiBytes(event: MidiEvent): ByteArray {
        val channel = when (event) {
            is MidiEvent.NoteOn -> event.channel
            is MidiEvent.NoteOff -> event.channel
            is MidiEvent.ControlChange -> event.channel
            is MidiEvent.ProgramChange -> event.channel
            is MidiEvent.ChannelAftertouch -> event.channel
            is MidiEvent.PolyAftertouch -> event.channel
            is MidiEvent.PitchBend -> event.channel
        }.coerceIn(0, 15)
        fun data(value: Int) = value.coerceIn(0, 127)
        return when (event) {
            is MidiEvent.NoteOn -> byteArrayOf((0x90 or channel).toByte(), data(event.note).toByte(), data(event.velocity).toByte())
            is MidiEvent.NoteOff -> byteArrayOf((0x80 or channel).toByte(), data(event.note).toByte(), data(event.velocity).toByte())
            is MidiEvent.ControlChange -> byteArrayOf((0xB0 or channel).toByte(), data(event.controller).toByte(), data(event.value).toByte())
            is MidiEvent.ProgramChange -> byteArrayOf((0xC0 or channel).toByte(), data(event.program).toByte())
            is MidiEvent.ChannelAftertouch -> byteArrayOf((0xD0 or channel).toByte(), data(event.pressure).toByte())
            is MidiEvent.PolyAftertouch -> byteArrayOf((0xA0 or channel).toByte(), data(event.note).toByte(), data(event.pressure).toByte())
            is MidiEvent.PitchBend -> {
                val value = event.value.coerceIn(0, 16_383)
                byteArrayOf((0xE0 or channel).toByte(), (value and 0x7F).toByte(), ((value shr 7) and 0x7F).toByte())
            }
        }
    }

    private fun writeVariableLength(output: ByteArrayOutputStream, input: Int) {
        var value = input.coerceIn(0, 0x0FFFFFFF)
        var buffer = value and 0x7F
        while (true) {
            value = value ushr 7
            if (value == 0) break
            buffer = (buffer shl 8) or ((value and 0x7F) or 0x80)
        }
        while (true) {
            output.write(buffer and 0xFF)
            if ((buffer and 0x80) != 0) buffer = buffer ushr 8 else break
        }
    }

    private fun writeInt16(output: ByteArrayOutputStream, value: Int) {
        output.write((value ushr 8) and 0xFF)
        output.write(value and 0xFF)
    }

    private fun writeInt32(output: ByteArrayOutputStream, value: Int) {
        output.write((value ushr 24) and 0xFF)
        output.write((value ushr 16) and 0xFF)
        output.write((value ushr 8) and 0xFF)
        output.write(value and 0xFF)
    }
}
