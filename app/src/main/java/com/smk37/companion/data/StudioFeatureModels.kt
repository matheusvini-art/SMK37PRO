package com.smk37.companion.data

import kotlinx.serialization.Serializable
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Serializable
data class StudioPreferences(
    val themeMode: String = "STAGE",
    val interfaceMode: String = "ADVANCED",
    val showModeLocked: Boolean = false,
    val leftHanded: Boolean = false,
    val energySaver: Boolean = false,
    val faderCurves: List<String> = List(4) { "LINEAR" },
    val pedalCcNumber: Int = 64,
    val pedalAction: String = "SUSTAIN",
    val velocitySensitivity: Float = 1f,
    val velocityOffset: Int = 0,
    val tuningReferenceHz: Float = 440f,
    val firmwareProfile: String = "AUTO",
    val preShowChecklist: Set<String> = emptySet()
) {
    fun normalized(): StudioPreferences = copy(
        themeMode = themeMode.takeIf { it in setOf("STAGE", "DARK", "LIGHT") } ?: "STAGE",
        interfaceMode = interfaceMode.takeIf { it in setOf("SIMPLE", "ADVANCED") } ?: "ADVANCED",
        faderCurves = List(4) { index ->
            faderCurves.getOrNull(index)?.takeIf { it in FaderCurve.ids } ?: "LINEAR"
        },
        pedalCcNumber = pedalCcNumber.coerceIn(0, 119),
        pedalAction = pedalAction.takeIf { it in PedalAction.ids } ?: "SUSTAIN",
        velocitySensitivity = velocitySensitivity.takeIf { it.isFinite() }?.coerceIn(0.5f, 2f) ?: 1f,
        velocityOffset = velocityOffset.coerceIn(-24, 24),
        tuningReferenceHz = tuningReferenceHz.takeIf { it.isFinite() }?.coerceIn(420f, 460f) ?: 440f,
        firmwareProfile = firmwareProfile.takeIf { it in setOf("AUTO", "SMK37_V15", "GENERIC_MIDI") } ?: "AUTO"
    )
}

object FaderCurve {
    const val LINEAR = "LINEAR"
    const val LOGARITHMIC = "LOGARITHMIC"
    const val EXPONENTIAL = "EXPONENTIAL"
    const val S_CURVE = "S_CURVE"
    val ids = setOf(LINEAR, LOGARITHMIC, EXPONENTIAL, S_CURVE)

    fun apply(raw: Int, curve: String): Float {
        val x = raw.coerceIn(0, 127) / 127f
        val shaped = when (curve) {
            LOGARITHMIC -> sqrt(x)
            EXPONENTIAL -> x * x
            S_CURVE -> x * x * (3f - 2f * x)
            else -> x
        }
        return shaped.coerceIn(0f, 1f)
    }
}

object PedalAction {
    const val SUSTAIN = "SUSTAIN"
    const val MASTER_VOLUME = "MASTER_VOLUME"
    const val MODULATION = "MODULATION"
    const val AMBIENCE = "AMBIENCE"
    const val LAYER_VOLUME = "LAYER_VOLUME"
    val ids = setOf(SUSTAIN, MASTER_VOLUME, MODULATION, AMBIENCE, LAYER_VOLUME)
}

data class ChordRecognition(val root: String, val quality: String) {
    val label: String get() = root + quality
}

data class RhythmAssessment(val accuracyPercent: Int, val averageErrorMs: Long, val sampleCount: Int)

object StudioFeatureLogic {
    private val noteNames = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val chordPatterns = listOf(
        listOf(0, 4, 7) to "",
        listOf(0, 3, 7) to "m",
        listOf(0, 3, 6) to "dim",
        listOf(0, 4, 8) to "aug",
        listOf(0, 2, 7) to "sus2",
        listOf(0, 5, 7) to "sus4",
        listOf(0, 4, 7, 10) to "7",
        listOf(0, 4, 7, 11) to "maj7",
        listOf(0, 3, 7, 10) to "m7"
    )

    fun transposeMidiNote(note: Int, semitones: Int): Int =
        (note + semitones.coerceIn(-24, 24)).coerceIn(0, 127)

    fun calibrateVelocity(raw: Int, sensitivity: Float, offset: Int = 0): Int {
        val safeSensitivity = sensitivity.takeIf { it.isFinite() }?.coerceIn(0.5f, 2f) ?: 1f
        return (raw.coerceIn(1, 127) * safeSensitivity + offset.coerceIn(-24, 24))
            .roundToInt().coerceIn(1, 127)
    }

    fun recognizeChord(midiNotes: Collection<Int>): ChordRecognition? {
        val pitchClasses = midiNotes.map { it.mod(12) }.toSet()
        if (pitchClasses.size < 3) return null
        for (root in 0..11) {
            val intervals = pitchClasses.map { (it - root).mod(12) }.sorted()
            val quality = chordPatterns.firstOrNull { it.first == intervals }?.second
            if (quality != null) return ChordRecognition(noteNames[root], quality)
        }
        return null
    }

    fun tuningOffsetSemitones(referenceHz: Float): Float {
        val safe = referenceHz.takeIf { it.isFinite() }?.coerceIn(420f, 460f) ?: 440f
        return (12.0 * (ln(safe.toDouble() / 440.0) / ln(2.0))).toFloat()
    }

    fun combinedPitchBend(rawWheel: Int, referenceHz: Float): Int {
        val wheelSemitones = ((rawWheel.coerceIn(0, 16_383) - 8192) / 8192f) * 2f
        val combined = (wheelSemitones + tuningOffsetSemitones(referenceHz)).coerceIn(-2f, 2f)
        return (8192f + (combined / 2f) * 8192f).roundToInt().coerceIn(0, 16_383)
    }

    fun rhythmAssessment(tapsMillis: List<Long>, bpm: Int): RhythmAssessment? {
        if (bpm !in 40..240 || tapsMillis.size < 3) return null
        val ordered = tapsMillis.sorted()
        val beat = 60_000.0 / bpm
        val errors = ordered.zipWithNext { a, b -> kotlin.math.abs((b - a) - beat) }
        if (errors.isEmpty()) return null
        val average = errors.average()
        val accuracy = (100.0 - (average / beat * 100.0)).coerceIn(0.0, 100.0).roundToInt()
        return RhythmAssessment(accuracy, average.roundToInt().toLong(), errors.size)
    }

    fun interpolate(from: Float, to: Float, fraction: Float): Float {
        val t = fraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        val smooth = t * t * (3f - 2f * t)
        return from + (to - from) * smooth
    }

    fun shouldEnableEnergySaving(batteryPercent: Int?, explicitlyEnabled: Boolean): Boolean =
        explicitlyEnabled || (batteryPercent != null && batteryPercent in 0..15)

    fun audioLoadTier(cpuPercent: Int, underrunsInLastMinute: Int): String = when {
        underrunsInLastMinute >= 5 || cpuPercent >= 90 -> "CRITICAL"
        underrunsInLastMinute >= 2 || cpuPercent >= 75 -> "REDUCED"
        else -> "NORMAL"
    }

    fun batteryWarning(batteryPercent: Int?): String? = when {
        batteryPercent == null -> null
        batteryPercent <= 10 -> "Bateria crítica · conecte a alimentação"
        batteryPercent <= 20 -> "Bateria baixa · reduza brilho e animações"
        else -> null
    }
}
