package com.smk37.companion

import com.smk37.companion.data.CompanionPreset
import com.smk37.companion.data.FaderLayerAssignments
import com.smk37.companion.data.LayerMixerRules
import com.smk37.companion.data.PresetLayerMigration
import com.smk37.companion.performance.PerformanceNoteProcessor
import com.smk37.companion.midi.MidiEventDeduplicator
import com.smk37.companion.midi.MidiPerformanceRouting
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FaderLayerAssignmentsTest {
    @Test
    fun assigningAnOccupiedLayerSwapsWithoutDuplicates() {
        assertEquals(
            listOf(2, 1, 0, 3),
            FaderLayerAssignments.assign(listOf(0, 1, 2, 3), faderIndex = 0, targetLayer = 2)
        )
    }

    @Test
    fun shortSavedAssignmentListIsCompletedWithDefaults() {
        assertEquals(
            listOf(0, 1, 3, 2),
            FaderLayerAssignments.assign(listOf(0, 1), faderIndex = 3, targetLayer = 2)
        )
    }

    @Test
    fun invalidAssignmentDoesNotChangeSavedState() {
        val current = listOf(0, 1, 2, 3)
        assertEquals(current, FaderLayerAssignments.assign(current, faderIndex = 4, targetLayer = 0))
        assertEquals(current, FaderLayerAssignments.assign(current, faderIndex = 0, targetLayer = 8))
    }

    @Test
    fun physicalFaderCanSelectLayerEight() {
        assertEquals(listOf(7, 1, 2, 3), FaderLayerAssignments.assign(listOf(0, 1, 2, 3), 0, 7))
    }
}

class PerformanceNoteProcessorTest {
    @Test
    fun majorChordProducesExpectedIntervals() {
        assertEquals(listOf(60, 64, 67), PerformanceNoteProcessor.chordNotes(60, "MAJOR"))
    }

    @Test
    fun scaleQuantizationMovesNotesToNearestAllowedDegree() {
        assertEquals(60, PerformanceNoteProcessor.quantize(61, enabled = true, root = 0, scale = "MAJOR"))
        assertEquals(61, PerformanceNoteProcessor.quantize(61, enabled = false, root = 0, scale = "MAJOR"))
    }

    @Test
    fun arpeggioUpDownReturnsThroughIntermediateNotes() {
        assertEquals(
            listOf(60, 64, 67, 64),
            PerformanceNoteProcessor.arpeggioSequence(listOf(67, 60, 64), "UP_DOWN", 1)
        )
    }

    @Test
    fun sixteenthNoteDurationTracksTempo() {
        assertEquals(125L, PerformanceNoteProcessor.stepDurationMs(120, "1/16"))
        assertTrue(PerformanceNoteProcessor.stepDurationMs(60, "1/16") > PerformanceNoteProcessor.stepDurationMs(120, "1/16"))
    }
}

class PresetLayerMigrationTest {
    @Test
    fun expandsOldPresetsWithoutChangingExistingLayerSettings() {
        val old = CompanionPreset(
            id = "legacy",
            name = "Legacy",
            layerPrograms = listOf(-1, 89, 4, 33),
            layerOctaves = listOf(0, 1, -1, 0),
            layerVolumes = listOf(0.8f, 0.5f, 0.4f, 0.3f),
            layerPans = listOf(0.5f, 0.2f, 0.8f, 0.5f),
            layerMutes = listOf(false, true, false, false),
            layerSolos = listOf(true, false, false, false)
        )
        val migrated = PresetLayerMigration.normalize(old)
        assertEquals(8, migrated.layerPrograms.size)
        assertEquals(listOf(-1, 89, 4, 33), migrated.layerPrograms.take(4))
        assertEquals(listOf(0.8f, 0.5f, 0.4f, 0.3f), migrated.layerVolumes.take(4))
        assertEquals(listOf(0f, 0f, 0f, 0f), migrated.layerVolumes.drop(4))
    }
}

class PresetSerializationTest {
    @Test
    fun presetRoundTripKeepsShowPerformanceAndSequencerState() {
        val preset = CompanionPreset(
            id = "qa-preset",
            name = "QA",
            setlistName = "Ao vivo",
            arpeggiatorEnabled = true,
            noteRepeatEnabled = true,
            scaleEnabled = true,
            chordType = "MAJ7",
            activeSequencerPattern = 3,
            layerPans = listOf(0.0f, 0.25f, 0.75f, 1.0f),
            layerMutes = listOf(false, true, false, false),
            layerSolos = listOf(false, false, true, false)
        )
        val json = Json { ignoreUnknownKeys = true }
        val encoded = json.encodeToString(preset)
        val restored = json.decodeFromString<CompanionPreset>(encoded)
        assertEquals(preset.id, restored.id)
        assertEquals(preset.setlistName, restored.setlistName)
        assertTrue(restored.arpeggiatorEnabled)
        assertTrue(restored.noteRepeatEnabled)
        assertTrue(restored.scaleEnabled)
        assertEquals("MAJ7", restored.chordType)
        assertEquals(3, restored.activeSequencerPattern)
        assertEquals(listOf(0.0f, 0.25f, 0.75f, 1.0f), restored.layerPans)
        assertEquals(listOf(false, true, false, false), restored.layerMutes)
        assertEquals(listOf(false, false, true, false), restored.layerSolos)
        assertFalse(restored.sequencerPatterns.isEmpty())
    }
}


class MidiEventDeduplicatorTest {
    @Test
    fun mirroredCopyFromSecondPortIsSuppressed() {
        val filter = MidiEventDeduplicator()
        assertTrue(filter.shouldDeliver("ON:0:60:100", 0, 1_000_000L))
        assertFalse(filter.shouldDeliver("ON:0:60:100", 1, 5_000_000L))
    }

    @Test
    fun repeatedGestureFromOriginalPortIsNotSwallowedAfterMirror() {
        val filter = MidiEventDeduplicator()
        assertTrue(filter.shouldDeliver("ON:0:60:100", 0, 1_000_000L))
        assertFalse(filter.shouldDeliver("ON:0:60:100", 1, 3_000_000L))
        assertTrue(filter.shouldDeliver("ON:0:60:100", 0, 6_000_000L))
    }

    @Test
    fun repeatedGesturesOnSamePortAreAlwaysDelivered() {
        val filter = MidiEventDeduplicator()
        assertTrue(filter.shouldDeliver("CC:0:1:64", 0, 1_000_000L))
        assertTrue(filter.shouldDeliver("CC:0:1:64", 0, 2_000_000L))
    }

    @Test
    fun duplicateWindowExpires() {
        val filter = MidiEventDeduplicator()
        assertTrue(filter.shouldDeliver("OFF:0:60", 0, 1_000_000L))
        assertTrue(filter.shouldDeliver("OFF:0:60", 1, 20_000_000L))
    }
}

class LayerMixerRulesTest {
    @Test fun panIsClampedAndNonFiniteValuesReturnToCenter() {
        assertEquals(0f, LayerMixerRules.normalizePan(-0.5f))
        assertEquals(1f, LayerMixerRules.normalizePan(1.5f))
        assertEquals(0.5f, LayerMixerRules.normalizePan(Float.NaN))
    }
    @Test fun muteAndSoloPolicyIsDeterministic() {
        assertEquals(0f, LayerMixerRules.effectiveVolume(0.8f, true, false, false))
        assertEquals(0f, LayerMixerRules.effectiveVolume(0.8f, false, false, true))
        assertEquals(0.8f, LayerMixerRules.effectiveVolume(0.8f, false, true, true))
    }
}


class MidiPerformanceRoutingTest {
    @Test
    fun sustainControllerIsAlwaysRoutedToTheInstrumentEngine() {
        assertTrue(MidiPerformanceRouting.shouldForwardControlChange(64))
    }

    @Test
    fun unrelatedControllersAreNotForcedIntoTheSustainPath() {
        assertFalse(MidiPerformanceRouting.shouldForwardControlChange(1))
        assertFalse(MidiPerformanceRouting.shouldForwardControlChange(7))
        assertFalse(MidiPerformanceRouting.shouldForwardControlChange(123))
    }

    @Test
    fun pitchBendKeepsTheFourteenBitMidiRangeAndCenter() {
        assertEquals(0, MidiPerformanceRouting.normalizePitchBend(-1))
        assertEquals(0, MidiPerformanceRouting.normalizePitchBend(0))
        assertEquals(8192, MidiPerformanceRouting.normalizePitchBend(8192))
        assertEquals(16383, MidiPerformanceRouting.normalizePitchBend(16383))
        assertEquals(16383, MidiPerformanceRouting.normalizePitchBend(16384))
    }

    @Test
    fun smk37PadMidiNotesMapToTheExpectedPhysicalPadIndices() {
        assertEquals(0, MidiPerformanceRouting.padIndexForNote(channel = 9, note = 40))
        assertEquals(1, MidiPerformanceRouting.padIndexForNote(channel = 9, note = 41))
        assertEquals(8, MidiPerformanceRouting.padIndexForNote(channel = 9, note = 36))
        assertEquals(7, MidiPerformanceRouting.padIndexForNote(channel = 9, note = 51))
        assertEquals(15, MidiPerformanceRouting.padIndexForNote(channel = 9, note = 47))
    }

    @Test
    fun polyAftertouchIsIgnoredOutsideTheConfiguredPadChannelAndRange() {
        assertEquals(null, MidiPerformanceRouting.padIndexForNote(channel = 8, note = 40))
        assertEquals(null, MidiPerformanceRouting.padIndexForNote(channel = 9, note = 52))
        assertEquals(null, MidiPerformanceRouting.padIndexForNote(channel = 9, note = -1))
    }
}


class MidiTakeRecorderTest {
    @Test
    fun captureUsesMonotonicRelativeTimestampsAndStops() {
        val recorder = com.smk37.companion.recording.MidiTakeRecorder(maxEvents = 4)
        recorder.start(1_000_000L)
        assertTrue(recorder.record(com.smk37.companion.midi.MidiEvent.NoteOn(0, 60, 100), 1_250_000L))
        recorder.stop()
        assertFalse(recorder.record(com.smk37.companion.midi.MidiEvent.NoteOff(0, 60, 0), 1_500_000L))
        assertEquals(1, recorder.eventCount())
        assertEquals(250L, recorder.snapshot().single().offsetMicros)
    }

    @Test
    fun recorderStopsAtItsMemoryBound() {
        val recorder = com.smk37.companion.recording.MidiTakeRecorder(maxEvents = 1)
        recorder.start(0L)
        assertTrue(recorder.record(com.smk37.companion.midi.MidiEvent.NoteOn(0, 60, 100), 0L))
        assertFalse(recorder.record(com.smk37.companion.midi.MidiEvent.NoteOff(0, 60, 0), 1_000L))
        assertFalse(recorder.isRecording())
        assertEquals(1, recorder.eventCount())
    }

    @Test
    fun standardMidiFileHasCorrectHeaderTrackAndNoteMessages() {
        val events = listOf(
            com.smk37.companion.recording.TimedMidiEvent(0L, com.smk37.companion.midi.MidiEvent.NoteOn(0, 60, 100)),
            com.smk37.companion.recording.TimedMidiEvent(500_000L, com.smk37.companion.midi.MidiEvent.NoteOff(0, 60, 0))
        )
        val bytes = com.smk37.companion.recording.StandardMidiFileEncoder.encode(events, 120)
        val ascii = bytes.toString(Charsets.ISO_8859_1)
        assertTrue(ascii.startsWith("MThd"))
        assertTrue(ascii.contains("MTrk"))
        assertTrue(bytes.any { (it.toInt() and 0xFF) == 0x90 })
        assertTrue(bytes.any { (it.toInt() and 0xFF) == 0x80 })
        assertTrue(ascii.contains("\u00FF\u002F\u0000"))
    }

    @Test
    fun pitchBendExportsBothSevenBitBytes() {
        val bytes = com.smk37.companion.recording.StandardMidiFileEncoder.encode(
            listOf(com.smk37.companion.recording.TimedMidiEvent(0L,
                com.smk37.companion.midi.MidiEvent.PitchBend(2, 16_383))),
            100
        )
        val unsigned = bytes.map { it.toInt() and 0xFF }
        assertTrue(unsigned.windowed(3).any { it == listOf(0xE2, 0x7F, 0x7F) })
    }
}
