package com.smk37.companion

import com.smk37.companion.data.FaderCurve
import com.smk37.companion.data.LayerFxPreset
import com.smk37.companion.data.PadConfig
import com.smk37.companion.data.PedalAction
import com.smk37.companion.data.StudioFeatureLogic
import com.smk37.companion.data.StudioPreferences
import com.smk37.companion.midi.MidiControlBinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioFeatureLogicTest {
    @Test
    fun assignableMidiBindingsIncludeSourcePortChannelAndPolyNote() {
        assertTrue(
            MidiControlBinding.channelAftertouch(0, 0) !=
                MidiControlBinding.channelAftertouch(1, 0)
        )
        assertTrue(
            MidiControlBinding.pitchBend(0, 2) !=
                MidiControlBinding.pitchBend(0, 3)
        )
        assertTrue(
            MidiControlBinding.polyAftertouch(0, 1, 60) !=
                MidiControlBinding.polyAftertouch(0, 1, 61)
        )
        assertEquals("NOTE:2:3:64", MidiControlBinding.note(2, 3, 64))
        assertEquals("AT:1:4", MidiControlBinding.channelAftertouch(1, 4))
        assertEquals("PAT:1:4:67", MidiControlBinding.polyAftertouch(1, 4, 67))
        assertEquals("PB:1:4", MidiControlBinding.pitchBend(1, 4))
    }

    @Test
    fun padFxPresetClampsEveryProcessorAndKeepsLegacyPresetDefaults() {
        val fx = LayerFxPreset(
            delayMix = 2f,
            delayFeedback = -1f,
            delayTimeMs = 10,
            reverbMix = Float.NaN,
            reverbSize = 3f,
            reverbDamping = -2f,
            chorusMix = 2f,
            chorusRate = Float.POSITIVE_INFINITY,
            drive = -4f,
            stereoWidth = 4f,
            eqLowDb = -99f,
            eqMidDb = Float.NaN,
            eqHighDb = 99f
        ).normalized()
        assertEquals(0.75f, fx.delayMix)
        assertEquals(0f, fx.delayFeedback)
        assertEquals(80, fx.delayTimeMs)
        assertEquals(0f, fx.reverbMix)
        assertEquals(1f, fx.reverbSize)
        assertEquals(0f, fx.reverbDamping)
        assertEquals(0.5f, fx.chorusMix)
        assertEquals(0.65f, fx.chorusRate)
        assertEquals(0f, fx.drive)
        assertEquals(1.35f, fx.stereoWidth)
        assertEquals(-9f, fx.eqLowDb)
        assertEquals(0f, fx.eqMidDb)
        assertEquals(9f, fx.eqHighDb)
        assertEquals(LayerFxPreset(), PadConfig(0, "PAD 1").effects)
    }

    @Test
    fun preferencesNormalizeUnsafeOrUnknownValues() {
        val normalized = StudioPreferences(themeMode = "UNKNOWN", interfaceMode = "UNKNOWN", pedalCcNumber = 127, pedalAction = "UNKNOWN", velocitySensitivity = Float.NaN, velocityOffset = 99, tuningReferenceHz = Float.POSITIVE_INFINITY, faderCurves = listOf("UNKNOWN")).normalized()
        assertEquals("STAGE", normalized.themeMode)
        assertEquals("ADVANCED", normalized.interfaceMode)
        assertEquals(119, normalized.pedalCcNumber)
        assertEquals(PedalAction.SUSTAIN, normalized.pedalAction)
        assertEquals(1f, normalized.velocitySensitivity)
        assertEquals(24, normalized.velocityOffset)
        assertEquals(440f, normalized.tuningReferenceHz)
        assertEquals(List(4) { FaderCurve.LINEAR }, normalized.faderCurves)
    }

    @Test
    fun faderCurvesAreBoundedAndMonotonic() {
        FaderCurve.ids.forEach { curve ->
            val values = (0..127).map { FaderCurve.apply(it, curve) }
            assertEquals(0f, values.first())
            assertEquals(1f, values.last())
            assertTrue(values.all { it in 0f..1f })
            assertTrue(values.zipWithNext().all { (a, b) -> b >= a })
        }
    }

    @Test
    fun velocityCalibrationClampsInputAndOutput() {
        assertEquals(1, StudioFeatureLogic.calibrateVelocity(0, 1f, 0))
        assertEquals(127, StudioFeatureLogic.calibrateVelocity(127, 2f, 24))
        assertEquals(50, StudioFeatureLogic.calibrateVelocity(100, 0.5f, 0))
    }

    @Test
    fun chordRecognitionIdentifiesMajorAndMinorTriads() {
        assertEquals("C", StudioFeatureLogic.recognizeChord(listOf(60, 64, 67))?.label)
        assertEquals("Am", StudioFeatureLogic.recognizeChord(listOf(57, 60, 64))?.label)
        assertNull(StudioFeatureLogic.recognizeChord(listOf(60, 64)))
    }

    @Test
    fun pitchReferenceIsNeutralAt440AndShiftsAt432() {
        assertEquals(0f, StudioFeatureLogic.tuningOffsetSemitones(440f), 0.0001f)
        assertTrue(StudioFeatureLogic.tuningOffsetSemitones(432f) < 0f)
        assertEquals(8192, StudioFeatureLogic.combinedPitchBend(8192, 440f))
    }

    @Test
    fun rhythmAssessmentRequiresEnoughTapsAndScoresRegularTiming() {
        assertNull(StudioFeatureLogic.rhythmAssessment(listOf(0L, 500L), 120))
        val result = StudioFeatureLogic.rhythmAssessment(listOf(0L, 500L, 1000L, 1500L), 120)!!
        assertEquals(100, result.accuracyPercent)
        assertEquals(3, result.sampleCount)
    }
}
