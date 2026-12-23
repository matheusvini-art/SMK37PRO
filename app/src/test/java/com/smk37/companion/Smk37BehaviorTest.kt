package com.smk37.companion

import com.smk37.companion.data.CompanionPreset
import com.smk37.companion.data.FaderLayerAssignments
import com.smk37.companion.performance.PerformanceNoteProcessor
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
        assertEquals(current, FaderLayerAssignments.assign(current, faderIndex = 0, targetLayer = 4))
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
            activeSequencerPattern = 3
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
        assertFalse(restored.sequencerPatterns.isEmpty())
    }
}
