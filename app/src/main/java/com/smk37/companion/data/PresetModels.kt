package com.smk37.companion.data

import com.smk37.companion.midi.RgbLightingMode
import kotlinx.serialization.Serializable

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
    val normalize: Boolean = false
)

@Serializable
data class PadPackSample(
    val kitId: String,
    val padIndex: Int,
    val label: String,
    val wavUriString: String
)

@Serializable
data class CompanionPreset(
    val id: String,
    val name: String,
    val isFavorite: Boolean = false,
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
    val layerPrograms: List<Int> = listOf(-1, 89, 4, 33),
    val layerOctaves: List<Int> = listOf(0, 0, 0, 0),
    val layerVolumes: List<Float> = listOf(0.85f, 0f, 0f, 0f),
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
