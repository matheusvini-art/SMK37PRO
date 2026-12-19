package com.smk37.companion.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "smk37_companion_prefs")

class PresetDataStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }

    companion object {
        private val KEY_PRESETS = stringPreferencesKey("presets_json")
        private val KEY_ACTIVE_PRESET_ID = stringPreferencesKey("active_preset_id")
        private val KEY_PAD_MIDI_CHANNEL = intPreferencesKey("pad_midi_channel")
        private val KEY_PAD_BASE_NOTE = intPreferencesKey("pad_base_note")
        private val KEY_STARTUP_SOUND_ENABLED = booleanPreferencesKey("startup_sound_enabled")
        private val KEY_FADER_CC_MAP = stringPreferencesKey("fader_cc_map")
        private val KEY_GLOBAL_CC_MAP = stringPreferencesKey("global_cc_map")
        private val KEY_AMBIENCE_ENABLED = booleanPreferencesKey("ambience_enabled")
        private val KEY_USB_MIDI_ENABLED = booleanPreferencesKey("usb_midi_enabled")
    }

    val presetsFlow: Flow<List<CompanionPreset>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_PRESETS]
        if (raw.isNullOrBlank()) {
            listOf(
                CompanionPreset(id = "default-1", name = "Stage Default"),
                CompanionPreset(id = "default-2", name = "Live Beat & Synth")
            )
        } else {
            runCatching {
                json.decodeFromString<List<CompanionPreset>>(raw)
            }.getOrElse {
                listOf(CompanionPreset(id = "default-1", name = "Stage Default"))
            }
        }
    }

    val activePresetIdFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_ACTIVE_PRESET_ID] ?: "default-1"
    }

    val padMidiChannelFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[KEY_PAD_MIDI_CHANNEL] ?: 10).coerceIn(1, 16)
    }

    val padBaseNoteFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[KEY_PAD_BASE_NOTE] ?: 36).coerceIn(0, 112)
    }

    val startupSoundEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_STARTUP_SOUND_ENABLED] ?: true
    }

    val faderCcMapFlow: Flow<List<Int?>> = context.dataStore.data.map { prefs ->
        val values = prefs[KEY_FADER_CC_MAP]?.split(',').orEmpty()
        List(4) { index ->
            values.getOrNull(index)?.toIntOrNull()?.takeIf { it in 0..119 }
        }
    }

    val globalMidiMapFlow: Flow<List<String?>> = context.dataStore.data.map { prefs ->
        val values = prefs[KEY_GLOBAL_CC_MAP]?.split(',').orEmpty()
        List(8) { index ->
            val raw = values.getOrNull(index)?.trim()?.takeIf { it.isNotEmpty() && it != "-" }
            when {
                raw == null -> null
                raw.startsWith("CC:") -> raw.substringAfter(':').toIntOrNull()
                    ?.takeIf { it in 0..119 }?.let { "CC:$it" }
                raw.startsWith("AT:") -> raw.substringAfter(':').toIntOrNull()
                    ?.takeIf { it in 0..15 }?.let { "AT:$it" }
                raw.startsWith("PAT:") -> raw.substringAfter(':').toIntOrNull()
                    ?.takeIf { it in 0..15 }?.let { "PAT:$it" }
                raw.startsWith("PB:") -> raw.substringAfter(':').toIntOrNull()
                    ?.takeIf { it in 0..15 }?.let { "PB:$it" }
                raw.startsWith("NOTE:") -> normalizeGlobalBinding(raw)
                else -> raw.toIntOrNull()?.takeIf { it in 0..119 }?.let { "CC:$it" }
            }
        }
    }

    /**
     * A single, conflict-free view of the physical controls. Fader assignments
     * win over global knobs when old preferences contain the same CC twice;
     * this prevents a bass fader from also changing master volume.
     */
    val controlMidiMappingsFlow: Flow<Pair<List<Int?>, List<String?>>> = context.dataStore.data.map { prefs ->
        val rawFaders = prefs[KEY_FADER_CC_MAP]?.split(',').orEmpty()
        val faders = List(4) { index ->
            rawFaders.getOrNull(index)?.toIntOrNull()?.takeIf { it in 0..119 }
        }
        val rawGlobals = prefs[KEY_GLOBAL_CC_MAP]?.split(',').orEmpty()
        val globals = List(8) { index -> normalizeGlobalBinding(rawGlobals.getOrNull(index)) }

        val claimed = mutableSetOf<String>()
        val uniqueFaders = faders.map { cc ->
            cc?.takeIf { claimed.add("CC:$it") }
        }
        val uniqueGlobals = globals.map { binding ->
            binding?.takeIf { claimed.add(it) }
        }
        uniqueFaders to uniqueGlobals
    }

    private fun normalizeGlobalBinding(value: String?): String? {
        val raw = value?.trim()?.takeIf { it.isNotEmpty() && it != "-" } ?: return null
        return when {
            raw.startsWith("CC:") -> raw.substringAfter(':').toIntOrNull()
                ?.takeIf { it in 0..119 }?.let { "CC:$it" }
            raw.startsWith("AT:") -> raw.substringAfter(':').toIntOrNull()
                ?.takeIf { it in 0..15 }?.let { "AT:$it" }
            raw.startsWith("PAT:") -> raw.substringAfter(':').toIntOrNull()
                ?.takeIf { it in 0..15 }?.let { "PAT:$it" }
            raw.startsWith("PB:") -> raw.substringAfter(':').toIntOrNull()
                ?.takeIf { it in 0..15 }?.let { "PB:$it" }
            raw.startsWith("NOTE:") -> {
                val parts = raw.split(':')
                val channel = parts.getOrNull(1)?.toIntOrNull()
                val note = parts.getOrNull(2)?.toIntOrNull()
                if (channel != null && channel in 0..15 && note != null && note in 0..127) "NOTE:$channel:$note" else null
            }
            else -> raw.toIntOrNull()?.takeIf { it in 0..119 }?.let { "CC:$it" }
        }
    }

    val ambienceEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_AMBIENCE_ENABLED] ?: true
    }

    /** MIDI USB is enabled by default to preserve the previous auto-connect behavior. */
    val usbMidiEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_USB_MIDI_ENABLED] ?: true
    }

    suspend fun saveUsbMidiEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_USB_MIDI_ENABLED] = enabled }
    }

    /** Atomically persist all fader and global knob MIDI ownership. */
    suspend fun saveControlMidiMappings(
        faderAssignments: List<Int?>,
        globalAssignments: List<String?>
    ) {
        val claimed = mutableSetOf<String>()
        val faders = List(4) { index ->
            faderAssignments.getOrNull(index)?.takeIf { it in 0..119 }
                ?.takeIf { claimed.add("CC:$it") }
        }
        val globals = List(8) { index ->
            normalizeGlobalBinding(globalAssignments.getOrNull(index))
                ?.takeIf { claimed.add(it) }
        }
        context.dataStore.edit { prefs ->
            prefs[KEY_FADER_CC_MAP] = faders.joinToString(",") { it?.toString() ?: "-" }
            prefs[KEY_GLOBAL_CC_MAP] = globals.joinToString(",") { it ?: "-" }
        }
    }

    suspend fun saveGlobalMidiMap(assignments: List<String?>) {
        context.dataStore.edit { prefs ->
            prefs[KEY_GLOBAL_CC_MAP] = List(8) { index ->
                val binding = assignments.getOrNull(index)
                when {
                    binding?.startsWith("CC:") == true -> binding.substringAfter(':').toIntOrNull()
                        ?.takeIf { it in 0..119 }?.let { "CC:$it" } ?: "-"
                    binding?.startsWith("AT:") == true -> binding.substringAfter(':').toIntOrNull()
                        ?.takeIf { it in 0..15 }?.let { "AT:$it" } ?: "-"
                    binding?.startsWith("PAT:") == true -> binding.substringAfter(':').toIntOrNull()
                        ?.takeIf { it in 0..15 }?.let { "PAT:$it" } ?: "-"
                    binding?.startsWith("PB:") == true -> binding.substringAfter(':').toIntOrNull()
                        ?.takeIf { it in 0..15 }?.let { "PB:$it" } ?: "-"
                    binding?.startsWith("NOTE:") == true -> normalizeGlobalBinding(binding) ?: "-"
                    else -> "-"
                }
            }.joinToString(",")
        }
    }

    suspend fun saveAmbienceEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_AMBIENCE_ENABLED] = enabled }
    }

    suspend fun saveFaderCcMap(assignments: List<Int?>) {
        context.dataStore.edit { prefs ->
            prefs[KEY_FADER_CC_MAP] = List(4) { index ->
                assignments.getOrNull(index)?.coerceIn(0, 119)?.toString() ?: "-"
            }.joinToString(",")
        }
    }

    suspend fun saveStartupSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_STARTUP_SOUND_ENABLED] = enabled
        }
    }

    suspend fun savePadMidiConfig(channel: Int, baseNote: Int) {
        context.dataStore.edit { prefs ->
            prefs[KEY_PAD_MIDI_CHANNEL] = channel.coerceIn(1, 16)
            prefs[KEY_PAD_BASE_NOTE] = baseNote.coerceIn(0, 112)
        }
    }

    suspend fun savePresets(presets: List<CompanionPreset>, activeId: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_PRESETS] = json.encodeToString(presets)
            prefs[KEY_ACTIVE_PRESET_ID] = activeId
        }
    }
}
