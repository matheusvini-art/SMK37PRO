package com.smk37.companion.midi

import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt

/**
 * Reverse-engineered RGB field writes for the stock M-VAVE SMK-37 Pro v15 USB MIDI path.
 * The vendor manual does not publish this SysEx format. Community captures of Midi Suite
 * 1.15.0 verified the framing, all 16 first-bank RGB offsets and a ~100 ms write interval
 * on one physical Pro v15. Elite, firmware v16+, BLE and modified presets are not verified.
 * These writes update the preset's in-memory RGB fields; this app deliberately sends no Save.
 */
enum class RgbEffectGroup(val label: String) {
    MOVEMENT("Movimento"),
    PATTERNS("Padrões"),
    ATMOSPHERE("Atmosfera"),
    RHYTHM("Ritmo"),
    BLACKOUT("Apagões"),
    FIGURES("Figuras e duas cores")
}

enum class RgbLightingMode(
    val label: String,
    val group: RgbEffectGroup? = null,
    val isAnimated: Boolean = false,
    val usesFullBlackouts: Boolean = false,
    val usesColorFrames: Boolean = false
) {
    STATIC("Estático"),
    TOUCH_REACTIVE("Reativo ao Toque"),

    // Efeitos originais mantidos para preservar os presets já salvos.
    WAVE("Onda", RgbEffectGroup.MOVEMENT, true),
    RAINBOW("Arco-íris", RgbEffectGroup.ATMOSPHERE, true),
    BPM_PULSE("Pulso BPM", RgbEffectGroup.RHYTHM, true),

    CHASE_FORWARD("Perseguição", RgbEffectGroup.MOVEMENT, true),
    CHASE_REVERSE("Perseguição reversa", RgbEffectGroup.MOVEMENT, true),
    DOUBLE_CHASE("Perseguição dupla", RgbEffectGroup.MOVEMENT, true),
    DUAL_BOUNCE("Dois rebotes", RgbEffectGroup.MOVEMENT, true),
    CENTER_OUT("Centro para fora", RgbEffectGroup.MOVEMENT, true),
    CENTER_IN("Bordas para o centro", RgbEffectGroup.MOVEMENT, true),
    TOP_ROW("Fileira superior", RgbEffectGroup.MOVEMENT, true),
    BOTTOM_ROW("Fileira inferior", RgbEffectGroup.MOVEMENT, true),
    COLUMN_SCAN("Varredura vertical", RgbEffectGroup.MOVEMENT, true),
    SNAKE("Cobrinha", RgbEffectGroup.MOVEMENT, true),
    ZIGZAG("Zigue-zague", RgbEffectGroup.MOVEMENT, true),
    ORBIT("Órbita", RgbEffectGroup.MOVEMENT, true),
    ORBIT_REVERSE("Órbita reversa", RgbEffectGroup.MOVEMENT, true),
    COMET("Cometa", RgbEffectGroup.MOVEMENT, true),

    ROW_ALTERNATE("Fileiras alternadas", RgbEffectGroup.PATTERNS, true),
    COLUMN_ALTERNATE("Colunas alternadas", RgbEffectGroup.PATTERNS, true),
    CHECKERBOARD("Tabuleiro", RgbEffectGroup.PATTERNS, true),
    CORNERS("Quatro cantos", RgbEffectGroup.PATTERNS, true),
    DIAGONAL("Diagonal", RgbEffectGroup.PATTERNS, true),
    CROSS("Cruz", RgbEffectGroup.PATTERNS, true),
    EDGES("Moldura", RgbEffectGroup.PATTERNS, true),
    INSIDE_OUT("Explosão", RgbEffectGroup.PATTERNS, true),
    OUTSIDE_IN("Implosão", RgbEffectGroup.PATTERNS, true),
    STARFIELD("Céu estrelado", RgbEffectGroup.PATTERNS, true),
    GLOW_TRAIL("Rastro luminoso", RgbEffectGroup.PATTERNS, true),
    RIPPLE("Ondas circulares", RgbEffectGroup.PATTERNS, true),

    SPARKLE("Brilhos", RgbEffectGroup.ATMOSPHERE, true),
    RANDOM_SPARK("Faíscas aleatórias", RgbEffectGroup.ATMOSPHERE, true),
    METEOR("Meteoro", RgbEffectGroup.ATMOSPHERE, true),
    WATERFALL("Cachoeira", RgbEffectGroup.ATMOSPHERE, true),
    FIRE("Chamas", RgbEffectGroup.ATMOSPHERE, true),

    HEARTBEAT("Batimento", RgbEffectGroup.RHYTHM, true),
    ALTERNATE_STROBE("Flash alternado", RgbEffectGroup.RHYTHM, true),
    DIAGONAL_STROBE("Flash diagonal", RgbEffectGroup.RHYTHM, true),
    DRUM_ROLL("Rufar", RgbEffectGroup.RHYTHM, true),
    BPM_DOUBLE("Pulso BPM rápido", RgbEffectGroup.RHYTHM, true),
    BPM_HALF("Pulso BPM lento", RgbEffectGroup.RHYTHM, true),

    // Efeitos de apagão: os pads selecionados recebem RGB (0, 0, 0) de verdade,
    // e a cor original completa é restaurada quando saem do quadro escuro.
    BLACKOUT_CHASE("Perseguição apagada", RgbEffectGroup.BLACKOUT, true, true),
    BLACKOUT_BOUNCE("Apagão vai e volta", RgbEffectGroup.BLACKOUT, true, true),
    BLACKOUT_SNAKE("Cobrinha no escuro", RgbEffectGroup.BLACKOUT, true, true),
    BLACKOUT_ORBIT("Órbita apagada", RgbEffectGroup.BLACKOUT, true, true),
    BLACKOUT_DOUBLE("Apagão duplo", RgbEffectGroup.BLACKOUT, true, true),
    BLACKOUT_SPARK("Faísca escura", RgbEffectGroup.BLACKOUT, true, true),
    BLACKOUT_RANDOM("Apagões aleatórios", RgbEffectGroup.BLACKOUT, true, true),
    BLACKOUT_HEARTBEAT("Batimento no escuro", RgbEffectGroup.BLACKOUT, true, true),
    NIGHTFALL("Anoitecer e amanhecer", RgbEffectGroup.BLACKOUT, true, true),

    // Figuras usam a matriz física de duas fileiras por oito pads. Todo pad não
    // incluído no quadro recebe RGB 0,0,0; os demais recebem as cores indicadas.
    HEART_STENCIL("Coração branco", RgbEffectGroup.FIGURES, true, true, true),
    HEART_DUOTONE("Coração amarelo/azul", RgbEffectGroup.FIGURES, true, true, true),
    HEART_PULSE_COLOR("Coração pulsante", RgbEffectGroup.FIGURES, true, true, true),
    CODE_RAIN("Chuva de código", RgbEffectGroup.FIGURES, true, true, true),
    CODE_BINARY("Código binário", RgbEffectGroup.FIGURES, true, true, true),
    DUAL_COLOR_WAVE("Onda branco/azul", RgbEffectGroup.FIGURES, true, true, true),
    GOLD_BLUE_CHECKER("Tabuleiro amarelo/azul", RgbEffectGroup.FIGURES, true, true, true),
    WHITE_SCANNER("Ponto branco no escuro", RgbEffectGroup.FIGURES, true, true, true),
    MATRIX_CODE("Matriz azul/branca", RgbEffectGroup.FIGURES, true, true, true)
}

object Smk37RgbProtocol {
    const val PAD_COUNT = 16
    private const val RGB_BASE = 0x11B
    private const val PAD_STRIDE = 74
    // Captured default SMK-37 pad-note order: top row first, then bottom row.
    private val MIDI_NOTE_OFFSETS = intArrayOf(4, 5, 6, 7, 12, 13, 14, 15, 0, 1, 2, 3, 8, 9, 10, 11)

    fun midiNoteForPad(padIndex: Int, baseNote: Int): Int {
        require(padIndex in 0 until PAD_COUNT)
        return baseNote.coerceIn(0, 112) + MIDI_NOTE_OFFSETS[padIndex]
    }

    fun padIndexForMidiNote(note: Int, baseNote: Int): Int =
        MIDI_NOTE_OFFSETS.indexOf(note - baseNote.coerceIn(0, 112))

    /** Continuous little-endian bit packing into 7-bit SysEx data bytes. */
    fun pack7(data: ByteArray): ByteArray {
        var accumulator = 0
        var bits = 0
        val output = ArrayList<Byte>(data.size + 2)
        data.forEach { value ->
            accumulator = accumulator or ((value.toInt() and 0xFF) shl bits)
            bits += 8
            while (bits >= 7) {
                output += (accumulator and 0x7F).toByte()
                accumulator = accumulator ushr 7
                bits -= 7
            }
        }
        if (bits > 0) output += (accumulator and 0x7F).toByte()
        return output.toByteArray()
    }

    /** Builds a single one-byte RGB field write for a physical pad (component 0=R, 1=G, 2=B). */
    fun buildPadComponentMessage(padIndex: Int, component: Int, value: Int): ByteArray {
        require(padIndex in 0 until PAD_COUNT) { "Pad index must be between 0 and 15" }
        require(component in 0..2) { "RGB component must be 0, 1 or 2" }
        val address = RGB_BASE + padIndex * PAD_STRIDE + component
        val body = byteArrayOf(
            0x05,
            (address and 0xFF).toByte(),
            ((address ushr 8) and 0xFF).toByte(),
            ((address ushr 16) and 0xFF).toByte(),
            ((address ushr 24) and 0xFF).toByte(),
            0x01, 0x00, 0x00,
            value.coerceIn(0, 255).toByte()
        )
        val checksum = ((body.sumOf { it.toInt() and 0xFF }.inv()) and 0xFF).toByte()
        val raw = byteArrayOf(0x00, 0x59, 0x22, 0x09, 0x00, 0x00) + body + byteArrayOf(checksum)
        return byteArrayOf(0xF0.toByte()) + pack7(raw) + byteArrayOf(0xF7.toByte())
    }

    /** Returns three paced one-byte writes (R, G, B) for a physical pad 0..15. */
    fun buildPadColorMessages(padIndex: Int, color: Color): List<ByteArray> {
        require(padIndex in 0 until PAD_COUNT) { "Pad index must be between 0 and 15" }
        val rgb = intArrayOf(
            (color.red.coerceIn(0f, 1f) * 255f).roundToInt(),
            (color.green.coerceIn(0f, 1f) * 255f).roundToInt(),
            (color.blue.coerceIn(0f, 1f) * 255f).roundToInt()
        )
        return (0..2).map { component ->
            buildPadComponentMessage(padIndex, component, rgb[component])
        }
    }
}
