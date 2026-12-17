package com.smk37.companion.data

/** SoundFont and sample-based drum kits available in SMK37 Companion. */
data class DrumKitDefinition(
    val id: String,
    val name: String,
    val description: String,
    val nativeKitId: Int,
    val padLabels: List<String>,
    val assetDirectory: String? = null,
    val sampleFiles: List<String> = emptyList()
)

private val urban808Samples = listOf(
    "pad01.wav", "pad02.wav", "pad03.wav", "pad04.wav",
    "pad05.wav", "pad06.wav", "pad07.wav", "pad08.wav",
    "pad09.wav", "pad10.wav", "pad11.wav", "pad12.wav",
    "pad13.wav", "pad14.wav", "pad15.wav", "pad16.wav"
)

private val houseCoreSamples = listOf(
    "pad01.wav", "pad02.wav", "pad03.wav", "pad04.wav",
    "pad05.wav", "pad06.wav", "pad07.wav", "pad08.wav",
    "pad09.wav", "pad10.wav", "pad11.wav", "pad12.wav",
    "pad13.wav", "pad14.wav", "pad15.wav", "pad16.wav"
)

private val jazzLiveSamples = listOf(
    "pad01.wav", "pad02.wav", "pad03.wav", "pad04.wav",
    "pad05.wav", "pad06.wav", "pad07.wav", "pad08.wav",
    "pad09.wav", "pad10.wav", "pad11.wav", "pad12.wav",
    "pad13.wav", "pad14.wav", "pad15.wav", "pad16.wav"
)

object DrumKitCatalog {
    val kits = listOf(
        DrumKitDefinition(
            id = "gm", name = "SoundFont GM", description = "Kit de bateria padrão do SoundFont",
            nativeKitId = 0, padLabels = List(16) { "PAD ${it + 1}" }
        ),
        DrumKitDefinition(
            id = "worship", name = "Worship FX",
            description = "Bumbos quentes, caixas abertas, tons e ambiências",
            nativeKitId = 1,
            padLabels = listOf("KICK WARM", "KICK DEEP", "SNARE WIDE", "CLAP ARENA", "FLOOR TOM", "HIGH TOM", "RIM CLICK", "CRASH WASH", "OPEN HAT", "SHAKER", "TAMBORIM", "CHIME", "IMPACT", "REVERSE", "WHOOSH", "SNARE ROLL")
        ),
        DrumKitDefinition(
            id = "trap", name = "Trap 808", description = "808 grave, kick punch, snare, clap e hats",
            nativeKitId = 2,
            padLabels = listOf("808 SHORT", "808 LONG", "KICK PUNCH", "SNARE TRAP", "CLAP", "RIMSHOT", "CLOSED HAT", "OPEN HAT", "PERC CLICK", "COWBELL", "SHAKER", "HAT ROLL", "SUB DROP", "CRASH", "LASER FX", "PERC FILL")
        ),
        DrumKitDefinition(
            id = "stage_drums", name = "Stage Drums Pro",
            description = "Kicks, caixas, clap, sub, tons, pratos e fills para tocar ao vivo",
            nativeKitId = 4,
            padLabels = listOf("KICK 1", "KICK DEEP", "SNARE DRY", "SNARE ROOM", "CLAP", "RIMSHOT", "CLOSED HAT", "OPEN HAT", "LOW TOM", "HIGH TOM", "CRASH", "RIDE", "SUB HIT", "TOM FILL", "REV CRASH", "SNARE ROLL")
        ),
        DrumKitDefinition(
            id = "chromatic_pad", name = "Chromatic Pads",
            description = "Pad harmônico contínuo: 12 semitons cromáticos e extensão de oitava, com release suave",
            nativeKitId = 5,
            padLabels = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B", "C+", "C#+", "D+", "D#+")
        ),
        DrumKitDefinition(
            id = "booms_transitions", name = "Booms & Transitions Pro",
            description = "Booms graves, impactos, risers, reverses, swells e viradas de palco",
            nativeKitId = 6,
            padLabels = listOf("CINEMA BOOM", "SUB BOOM", "ARENA HIT", "CLAP HALL", "THUNDER", "RISER", "REVERSE", "AIR SWELL", "TAIKO", "SHIMMER", "EAGLE FX", "WIDE CRASH", "DEEP IMPACT", "BUILD ROLL", "WHOOSH", "SNARE FILL")
        ),
        DrumKitDefinition(
            id = "worship_atmos", name = "Worship Atmos",
            description = "Booms longos, caixas com reverb, swells e efeitos de ambiência",
            nativeKitId = 3,
            padLabels = listOf("CINEMA BOOM", "DEEP BOOM", "ARENA HIT", "SNARE HALL", "CLAP HALL", "THUNDER", "RISER UP", "REVERSE HIT", "AIR SWELL", "SHIMMER", "EAGLE CALL", "EAGLE ECHO", "TAIKO HIT", "SUB IMPACT", "WIDE CRASH", "BUILD ROLL")
        ),

        // GM percussion bank (bank 128): actual named kits inside the bundled SoundFont.
        DrumKitDefinition("gm_jazz", "Jazz Session", "Bateria jazz do banco de percussão GM", 7, listOf("KICK", "RIM", "SNARE", "CLAP", "SNARE ALT", "LOW TOM", "CLOSED HAT", "FLOOR TOM", "PEDAL HAT", "LOW TOM 2", "OPEN HAT", "MID TOM", "MID TOM 2", "CRASH", "HIGH TOM", "RIDE")),
        DrumKitDefinition("gm_brush", "Brush Kit", "Kit de escovas para jazz suave e baladas", 8, listOf("KICK", "RIM", "SNARE BRUSH", "CLAP", "SNARE ALT", "LOW TOM", "CLOSED HAT", "FLOOR TOM", "PEDAL HAT", "LOW TOM 2", "OPEN HAT", "MID TOM", "MID TOM 2", "CRASH", "HIGH TOM", "RIDE")),
        DrumKitDefinition("gm_room", "Room Studio", "Bateria com ambiência de sala para pop e worship", 9, listOf("KICK", "RIM", "SNARE", "CLAP", "SNARE ALT", "LOW TOM", "CLOSED HAT", "FLOOR TOM", "PEDAL HAT", "LOW TOM 2", "OPEN HAT", "MID TOM", "MID TOM 2", "CRASH", "HIGH TOM", "RIDE")),
        DrumKitDefinition("gm_power", "Power Rock", "Kit de bateria encorpado para rock e pop-rock", 10, listOf("KICK POWER", "RIM", "SNARE POWER", "CLAP", "SNARE ALT", "LOW TOM", "CLOSED HAT", "FLOOR TOM", "PEDAL HAT", "LOW TOM 2", "OPEN HAT", "MID TOM", "MID TOM 2", "CRASH", "HIGH TOM", "RIDE")),
        DrumKitDefinition("gm_electronic", "Electronic Kit", "Bateria eletrônica para techno e dance", 11, listOf("KICK ELEC", "RIM", "SNARE ELEC", "CLAP", "SNARE ALT", "LOW TOM", "CLOSED HAT", "FLOOR TOM", "PEDAL HAT", "LOW TOM 2", "OPEN HAT", "MID TOM", "MID TOM 2", "CRASH", "HIGH TOM", "RIDE")),
        DrumKitDefinition("gm_808909", "808 / 909", "Bateria eletrônica clássica para trap e hip-hop", 12, listOf("KICK 808", "RIM", "SNARE 808", "CLAP", "SNARE ALT", "LOW TOM", "CLOSED HAT", "FLOOR TOM", "PEDAL HAT", "LOW TOM 2", "OPEN HAT", "MID TOM", "MID TOM 2", "CRASH", "HIGH TOM", "RIDE")),
        DrumKitDefinition("gm_dance", "Dance Floor", "Kit de dança com ataque definido para groove e disco", 13, listOf("KICK DANCE", "RIM", "SNARE DANCE", "CLAP", "SNARE ALT", "LOW TOM", "CLOSED HAT", "FLOOR TOM", "PEDAL HAT", "LOW TOM 2", "OPEN HAT", "MID TOM", "MID TOM 2", "CRASH", "HIGH TOM", "RIDE")),
        DrumKitDefinition("gm_orchestral", "Orchestral Percussion", "Percussão sinfônica para arranjos cinematográficos", 14, listOf("TIMPANI L", "TIMPANI M", "TIMPANI H", "SNARE ORCH", "CYMBAL", "GONG", "TAM TAM", "BASS DRUM", "TAIKO L", "TAIKO H", "CASTANETS", "WOOD BLOCK", "TRIANGLE", "CHIME", "BELL", "CYMBAL ROLL")),
        DrumKitDefinition("gm_sfx", "SFX Percussion", "Efeitos e percussões especiais do SoundFont", 15, listOf("FX KICK", "FX SNARE", "FX HIT", "REVERSE", "METAL HIT", "LOW FX", "HIGH FX", "SWEEP", "IMPACT", "NOISE", "PERC 1", "PERC 2", "PERC 3", "PERC 4", "PERC 5", "PERC 6")),
        DrumKitDefinition("gm_latin", "Latin Percussion", "Bongôs, congas, timbales, agogôs e claves", 16, listOf("HI BONGO", "LOW BONGO", "MUTE CONGA", "OPEN CONGA", "LOW CONGA", "HI TIMBALE", "LOW TIMBALE", "HI AGOGO", "LOW AGOGO", "CABASA", "MARACAS", "WHISTLE S", "WHISTLE L", "GUIRO S", "GUIRO L", "CLAVES")),
        DrumKitDefinition("gm_standard2", "Standard Studio 2", "Variação do kit GM para ritmos de banda", 17, listOf("KICK", "RIM", "SNARE", "CLAP", "SNARE ALT", "LOW TOM", "CLOSED HAT", "FLOOR TOM", "PEDAL HAT", "LOW TOM 2", "OPEN HAT", "MID TOM", "MID TOM 2", "CRASH", "HIGH TOM", "RIDE")),

        DrumKitDefinition(
            id = "jazz_live", name = "Virtuosity Jazz — Live",
            description = "Bateria acústica gravada para jazz, blues, bossa e lo-fi · CC0",
            nativeKitId = 7,
            padLabels = listOf("KICK", "RIM", "SNARE", "CLAP", "SNARE ALT", "LOW TOM", "CLOSED HAT", "FLOOR TOM", "PEDAL HAT", "LOW TOM 2", "OPEN HAT", "MID TOM", "MID TOM 2", "CRASH", "HIGH TOM", "RIDE"),
            assetDirectory = "drumkits/genres/jazz_live", sampleFiles = jazzLiveSamples
        ),
        DrumKitDefinition(
            id = "urban_808", name = "Urban 808 — CC0",
            description = "Sub 808, kicks, snares, hats e percussões projetados para trap e hip-hop",
            nativeKitId = 12,
            padLabels = listOf("808 SUB", "808 DEEP", "KICK PUNCH", "KICK TIGHT", "SNARE BODY", "SNAP", "CLAP DRY", "CLAP WIDE", "CLOSED HAT", "HAT CRUNCH", "OPEN HAT", "OPEN HAT WIDE", "BLIP", "SHAKER", "CRASH", "SUB FX"),
            assetDirectory = "drumkits/genres/urban_808", sampleFiles = urban808Samples
        ),
        DrumKitDefinition(
            id = "house_core", name = "House Core — CC0",
            description = "Kicks definidos, claps, hats, shakers e percussões para house e dance",
            nativeKitId = 13,
            padLabels = listOf("KICK PUNCH", "KICK DEEP", "KICK SUB", "KICK TIGHT", "SNARE BODY", "CLAP 1", "CLAP 2", "CLOSED HAT", "OPEN HAT", "CRASH", "RIDE", "SHAKER", "BLIP", "TICK", "TOM LOW", "TOM HIGH"),
            assetDirectory = "drumkits/genres/house_core", sampleFiles = houseCoreSamples
        ),
        DrumKitDefinition(
            id = "worship_morada", name = "Worship · Morada WAV Pack",
            description = "16 slots prontos para os WAVs do pack Worship Drums/Morada. Importe os samples licenciados para carregar os sons reais.",
            nativeKitId = 6,
            padLabels = listOf(
                "KICK / BOOM", "SNARE VERB", "CRASH", "HAT / CYMBAL",
                "CLAP", "DRUM FILL", "RISER UP", "REVERSE",
                "SHIMMER", "WIDE SWELL", "SUB HIT", "PERC 1",
                "PERC 2", "WOOD FX", "VOICE FX", "PIANO FX"
            )
        ),
        DrumKitDefinition(
            id = "estacoes_dunamis", name = "Estações · Dunamis WAVs",
            description = "Banco dedicado para os stems/sample WAV de bateria, percussão, piano, pad, arpejador e synth de Estações.",
            nativeKitId = 3,
            padLabels = listOf(
                "DRUMS", "PERCUSSÃO", "BASS", "PIANO",
                "PAD BASE", "ARPEJADOR", "LEAD SYNTH", "GTR CLEAN",
                "GTR DELAY", "GTR DRIVE", "TREMOLO", "GTR TEMA",
                "IMPACT", "RISER", "REVERSE", "SHIMMER"
            )
        )
    )

    /** Best-effort filename mapping for multi-file WAV imports. Unknown files fill the next free slot. */
    fun suggestedPadIndexForFile(kitId: String, fileName: String): Int? {
        val name = fileName.substringAfterLast('/').substringBeforeLast('.').lowercase()
            .replace(Regex("[^a-z0-9áéíóúãõç]+"), " ")
        if (kitId == "estacoes_dunamis" && listOf("click", "guide", "guia", "vocal", "voz", "backing", "coral").any { token -> name.contains(token) }) {
            return null
        }
        val rules = when (kitId) {
            "worship_morada" -> listOf(
                0 to listOf("kick", "bumbo", "boom"),
                1 to listOf("snare", "caixa"),
                2 to listOf("crash", "cymbal", "prato"),
                3 to listOf("hat", "chimbal", "hi hat"),
                4 to listOf("clap", "palma"),
                5 to listOf("fill", "virada", "roll", "crescendo"),
                6 to listOf("riser", "up", "subida"),
                7 to listOf("reverse", "reverso"),
                8 to listOf("shimmer"),
                9 to listOf("swell", "wash", "ambience", "ambiente"),
                10 to listOf("sub", "impact", "impacto"),
                11 to listOf("perc 1", "percussion 1", "percussao 1"),
                12 to listOf("perc 2", "percussion 2", "percussao 2"),
                13 to listOf("wood", "block", "madeira"),
                14 to listOf("voice", "vocal fx", "voz fx"),
                15 to listOf("piano", "keys fx")
            )
            "estacoes_dunamis" -> listOf(
                0 to listOf("drum", "bateria"),
                1 to listOf("perc", "percuss"),
                2 to listOf("bass", "baixo"),
                3 to listOf("piano", "rhodes", "keys"),
                4 to listOf("pad", "ambience", "ambiente"),
                5 to listOf("arpeggiator", "arpejador", "arp"),
                6 to listOf("lead", "synth", "sintetizador"),
                7 to listOf("gtr clean", "guitar clean", "guitarra clean", "violao"),
                8 to listOf("gtr delay", "guitar delay", "delay guitar"),
                9 to listOf("gtr drive", "guitar drive", "drive guitar"),
                10 to listOf("tremolo"),
                11 to listOf("gtr tema", "guitar theme", "tema"),
                12 to listOf("impact", "hit", "impacto"),
                13 to listOf("riser", "up", "subida"),
                14 to listOf("reverse", "reverso"),
                15 to listOf("shimmer", "swell")
            )
            else -> emptyList()
        }
        return rules.firstOrNull { (_, tokens) -> tokens.any { token -> name.contains(token) } }?.first
    }

    fun byId(id: String): DrumKitDefinition = kits.firstOrNull { it.id == id } ?: kits.first()
}
