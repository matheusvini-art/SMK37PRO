package com.smk37.companion.data

data class LayerToneOption(val program: Int, val label: String)
data class LayerOctaveOption(val shift: Int, val label: String)

object PerformanceLayerCatalog {
    const val LAYER_COUNT = 8
    val defaultPrograms = listOf(-1, 89, 4, 33, 48, 52, 19, 90)
    val defaultOctaves = List(LAYER_COUNT) { 0 }

    val octaveOptions = listOf(
        LayerOctaveOption(-2, "Subgrave · -2 oitavas"),
        LayerOctaveOption(-1, "Grave · -1 oitava"),
        LayerOctaveOption(0, "Médio · padrão"),
        LayerOctaveOption(1, "Agudo · +1 oitava"),
        LayerOctaveOption(2, "Superagudo · +2 oitavas")
    )

    private val acousticPianos = listOf(
        LayerToneOption(-1, "Preset principal do .SF2"),
        LayerToneOption(0, "Acoustic Grand Piano"),
        LayerToneOption(1, "Bright Acoustic Piano"),
        LayerToneOption(2, "Electric Grand Piano"),
        LayerToneOption(3, "Honky-Tonk Piano")
    )

    private val electricPianos = listOf(
        LayerToneOption(4, "Electric Piano 1 · Rhodes"),
        LayerToneOption(5, "Electric Piano 2 · DX"),
        LayerToneOption(6, "Harpsichord"),
        LayerToneOption(7, "Clavinet")
    )

    private val synths = listOf(
        LayerToneOption(80, "Lead Square"),
        LayerToneOption(81, "Lead Sawtooth"),
        LayerToneOption(82, "Lead Calliope"),
        LayerToneOption(83, "Lead Chiff"),
        LayerToneOption(84, "Lead Charang"),
        LayerToneOption(85, "Lead Voice"),
        LayerToneOption(86, "Lead Fifths"),
        LayerToneOption(87, "Lead Bass + Lead"),
        LayerToneOption(88, "Pad New Age"),
        LayerToneOption(89, "Pad Warm"),
        LayerToneOption(90, "Pad Polysynth"),
        LayerToneOption(91, "Pad Choir"),
        LayerToneOption(92, "Pad Bowed"),
        LayerToneOption(93, "Pad Metallic"),
        LayerToneOption(94, "Pad Halo"),
        LayerToneOption(95, "Pad Sweep"),
        LayerToneOption(96, "Synth FX Rain"),
        LayerToneOption(97, "Synth FX Soundtrack"),
        LayerToneOption(98, "Synth FX Crystal"),
        LayerToneOption(99, "Synth FX Atmosphere"),
        LayerToneOption(100, "Synth FX Brightness"),
        LayerToneOption(101, "Synth FX Goblins"),
        LayerToneOption(102, "Synth FX Echoes"),
        LayerToneOption(103, "Synth FX Sci-Fi")
    )

    private val strings = listOf(
        LayerToneOption(48, "String Ensemble 1"),
        LayerToneOption(49, "String Ensemble 2"),
        LayerToneOption(50, "Synth Strings 1"),
        LayerToneOption(51, "Synth Strings 2")
    )
    private val choirs = listOf(
        LayerToneOption(52, "Choir Aahs"),
        LayerToneOption(53, "Voice Oohs"),
        LayerToneOption(54, "Synth Voice"),
        LayerToneOption(55, "Orchestra Hit")
    )
    private val organs = (16..23).mapIndexed { index, program ->
        LayerToneOption(program, listOf("Drawbar Organ", "Percussive Organ", "Rock Organ", "Church Organ", "Reed Organ", "Accordion", "Harmonica", "Bandoneon")[index])
    }
    private val atmospheres = synths.filter { it.program in 88..103 }

    private val basses = listOf(
        LayerToneOption(38, "Subgrave · Synth Bass 1"),
        LayerToneOption(39, "Subgrave · Synth Bass 2"),
        LayerToneOption(32, "Grave · Acoustic Bass"),
        LayerToneOption(33, "Grave · Fingered Electric Bass"),
        LayerToneOption(34, "Médio-grave · Picked Bass"),
        LayerToneOption(35, "Médio · Fretless Bass"),
        LayerToneOption(36, "Médio/agudo · Slap Bass 1"),
        LayerToneOption(37, "Agudo · Slap Bass 2")
    )

    fun tonesFor(layerIndex: Int): List<LayerToneOption> = when (layerIndex) {
        0 -> acousticPianos
        1 -> synths
        2 -> electricPianos + synths
        3 -> basses + synths
        4 -> strings + synths
        5 -> choirs + strings
        6 -> organs + synths
        7 -> atmospheres + synths
        else -> emptyList()
    }

    fun toneLabel(layerIndex: Int, program: Int): String =
        tonesFor(layerIndex).firstOrNull { it.program == program }?.label ?: "GM $program"

    fun octaveLabel(shift: Int): String =
        octaveOptions.firstOrNull { it.shift == shift }?.label ?: "Médio · padrão"
}
