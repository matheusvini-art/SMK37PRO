package com.smk37.companion.data

import com.smk37.companion.midi.RgbLightingMode
import kotlinx.serialization.Serializable

@Serializable
data class PadFxPreset(
    val delayMix: Float = 0.0f,
    val delayFeedback: Float = 0.28f,
    val delayTimeMs: Int = 360,
    val reverbMix: Float = 0.0f,
    val reverbSize: Float = 0.55f,
    val reverbDamping: Float = 0.45f,
    val chorusMix: Float = 0.0f,
    val chorusRate: Float = 0.65f,
    val drive: Float = 0.0f,
    val stereoWidth: Float = 1.0f
)

@Serializable
data class PadConfig(
    val padIndex: Int,
    val label: String,
    val wavUriString: String? = null,
    val volume: Float = 0.85f,
    val colorHex: Long = 0xFFF2B968,
    /** ONE_SHOT, HOLD or LOOP. Defaults preserve existing pad behavior. */
    val playbackMode: String = "ONE_SHOT",
    val trimStart: Float = 0f,
    val trimEnd: Float = 1f,
    val normalize: Boolean = false,
    /** Per-pad insert settings; older presets are restored with clean defaults. */
    val effects: PadFxPreset = PadFxPreset()
)

@Serializable
data class PadPackSample(
    val kitId: String,
    val padIndex: Int,
    val label: String,
    val wavUriString: String
)

@Serializable
data class SequencerPattern(
    val name: String,
    /** 64 steps × 16 pad velocities. Zero means silent; 1..127 is MIDI velocity. */
    val steps: List<List<Int>> = emptyStepMatrix()
) {
    companion object {
        fun emptyStepMatrix(): List<List<Int>> = List(64) { List(16) { 0 } }

        fun defaultEight(): List<SequencerPattern> =
            List(8) { index -> SequencerPattern(name = "Padrão ${index + 1}") }
    }
}

@Serializable
data class LayerFxPreset(
    val delayMix: Float = 0.0f,
    val delayFeedback: Float = 0.28f,
    val delayTimeMs: Int = 360,
    val reverbMix: Float = 0.0f,
    val reverbSize: Float = 0.55f,
    val reverbDamping: Float = 0.45f,
    val chorusMix: Float = 0.0f,
    val chorusRate: Float = 0.65f,
    val drive: Float = 0.0f,
    val stereoWidth: Float = 1.0f,
    val eqLowDb: Float = 0.0f,
    val eqMidDb: Float = 0.0f,
    val eqHighDb: Float = 0.0f
)

@Serializable
data class CompanionPreset(
    val id: String,
    val name: String,
    /** Versioned JSON preset schema; missing fields migrate through defaults. */
    val presetSchemaVersion: Int = 2,
    val isFavorite: Boolean = false,
    val showOrder: Int = 0,
    // App-only performance functions. These do not claim to control undocumented SMK buttons.
    val arpeggiatorEnabled: Boolean = false,
    val arpeggiatorMode: String = "UP",
    val arpeggiatorDivision: String = "1/8",
    val arpeggiatorOctaves: Int = 1,
    val arpeggiatorSwing: Int = 0,
    val arpeggiatorHold: Boolean = false,
    val noteRepeatEnabled: Boolean = false,
    val noteRepeatDivision: String = "1/16",
    val scaleEnabled: Boolean = false,
    val scaleRoot: Int = 0,
    val scaleType: String = "MAJOR",
    val chordType: String = "OFF",
    val sequencerPatterns: List<SequencerPattern> = SequencerPattern.defaultEight(),
    val activeSequencerPattern: Int = 0,
    val setlistName: String = "Geral",
    val soundFontUriString: String? = null,
    val soundFontLabel: String = "Nenhum SoundFont (.sf2)",
    val soundFontPresetIndex: Int = 0,
    val masterVolume: Float = 0.8f,
    val octaveShift: Int = 0,
    val rgbMode: RgbLightingMode = RgbLightingMode.STATIC,
    val bpm: Int = 120,
    val pads: List<PadConfig> = defaultPads(),
    /** WAVs imported as a named kit stay isolated to that kit and do not leak into other styles. */
    val padPackSamples: List<PadPackSample> = emptyList(),
    val padKitId: String = "gm",
    val rhythmPackId: String = "custom",
    val layerPrograms: List<Int> = listOf(-1, 89, 4, 33, 48, 52, 19, 90),
    val layerOctaves: List<Int> = List(8) { 0 },
    val layerVolumes: List<Float> = listOf(0.85f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
    /** 0.0 = left, 0.5 = centre, 1.0 = right. */
    val layerPans: List<Float> = List(8) { 0.5f },
    val layerMutes: List<Boolean> = List(8) { false },
    val layerSolos: List<Boolean> = List(8) { false },
    /** Independent insert effects, stored separately for each melodic instrument. */
    val layerEffects: List<LayerFxPreset> = List(8) { LayerFxPreset() },
    val delaySyncEnabled: Boolean = false,
    val delayDivision: String = "1/4",
    val eqLowDb: Float = 0f,
    val eqMidDb: Float = 0f,
    val eqHighDb: Float = 0f,
    val delayMix: Float = 0.0f,
    val delayFeedback: Float = 0.28f,
    val delayTimeMs: Int = 360,
    val reverbMix: Float = 0.0f,
    val reverbSize: Float = 0.55f,
    val reverbDamping: Float = 0.45f,
    val chorusMix: Float = 0.0f,
    val chorusRate: Float = 0.65f,
    val drive: Float = 0.0f,
    val stereoWidth: Float = 1.0f,
    val effectSceneId: String = "clean",
    val favoriteSoundFontPrograms: List<Int> = emptyList()
) {
    companion object {
        fun defaultPads(): List<PadConfig> {
            val palette = listOf(
                0xFFF2B968, 0xFF00E5FF, 0xFFFF3D71, 0xFFFFB800,
                0xFF9D4EDD, 0xFF00F59B, 0xFFFF6B35, 0xFF4CC9F0
            )
            return List(16) { index ->
                PadConfig(
                    padIndex = index,
                    label = "PAD ${index + 1}",
                    wavUriString = null,
                    volume = 0.85f,
                    colorHex = palette[index % palette.size]
                )
            }
        }
    }
}
