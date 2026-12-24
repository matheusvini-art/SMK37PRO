package com.smk37.companion.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
        private val KEY_FADER_LAYER_MAP = stringPreferencesKey("fader_layer_map")
        private val KEY_GLOBAL_CC_MAP = stringPreferencesKey("global_cc_map")
        private val KEY_AMBIENCE_ENABLED = booleanPreferencesKey("ambience_enabled")
        private val KEY_MODULATION_ENABLED = booleanPreferencesKey("modulation_enabled")
        private val KEY_MODULATION_CC = intPreferencesKey("modulation_cc")
        private val KEY_PATCH_MODE_ENABLED = booleanPreferencesKey("patch_mode_enabled")
        private val KEY_PATCH_TARGET_LAYER = intPreferencesKey("patch_target_layer")
        private val KEY_USB_MIDI_ENABLED = booleanPreferencesKey("usb_midi_enabled")
        private val KEY_RGB_FAVORITE_MODES = stringSetPreferencesKey("rgb_favorite_modes")
        private val KEY_ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        private val KEY_STUDIO_PREFERENCES = stringPreferencesKey("studio_preferences_json")
    }

    val presetsFlow: Flow<List<CompanionPreset>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_PRESETS]
        if (raw.isNullOrBlank()) {
            listOf(
                CompanionPreset(id = "default-1", name = "Padrão de palco"),
                CompanionPreset(id = "default-2", name = "Ao vivo · Groove")
            )
        } else {
            runCatching {
                json.decodeFromString<List<CompanionPreset>>(raw).map(PresetLayerMigration::normalize)
            }.getOrElse {
                listOf(CompanionPreset(id = "default-1", name = "Padrão de palco"))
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

    /** Physical fader index -> internal instrument layer. Defaults: acoustic, synth/pad, electric piano, bass. */
    val faderLayerTargetsFlow: Flow<List<Int>> = context.dataStore.data.map { prefs ->
        val defaults = listOf(0, 1, 2, 3)
        val values = prefs[KEY_FADER_LAYER_MAP]?.split(',').orEmpty()
        val parsed = List(4) { index -> values.getOrNull(index)?.toIntOrNull()?.takeIf { it in 0..7 } ?: defaults[index] }
        if (parsed.distinct().size == 4) parsed else defaults
    }

    val modulationEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_MODULATION_ENABLED] ?: true
    }

    val modulationCcFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[KEY_MODULATION_CC] ?: 1).coerceIn(0, 119)
    }

    val patchModeEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_PATCH_MODE_ENABLED] ?: true
    }

    val patchTargetLayerFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[KEY_PATCH_TARGET_LAYER] ?: 0).coerceIn(0, 7)
    }

    val globalMidiMapFlow: Flow<List<String?>> = context.dataStore.data.map { prefs ->
        val values = prefs[KEY_GLOBAL_CC_MAP]?.split(',').orEmpty()
        List(8) { index ->
            val raw = values.getOrNull(index)?.trim()?.takeIf { it.isNotEmpty() && it != "-" }
            when {
                raw == null -> null
                raw.startsWith("CC:") -> normalizeGlobalBinding(raw)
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
            raw.startsWith("CC:") -> {
                val parts = raw.split(':')
                when (parts.size) {
                    2 -> parts[1].toIntOrNull()?.takeIf { it in 0..119 }?.let { "CC:$it" }
                    3 -> {
                        val channel = parts[1].toIntOrNull()
                        val controller = parts[2].toIntOrNull()
                        if (channel != null && channel in 0..15 && controller != null && controller in 0..119)
                            "CC:$channel:$controller" else null
                    }
                    4 -> {
                        val port = parts[1].toIntOrNull()
                        val channel = parts[2].toIntOrNull()
                        val controller = parts[3].toIntOrNull()
                        if (port != null && port in 0..255 && channel != null && channel in 0..15 &&
                            controller != null && controller in 0..119) "CC:$port:$channel:$controller" else null
                    }
                    else -> null
                }
            }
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


    val rgbFavoriteModeIdsFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[KEY_RGB_FAVORITE_MODES] ?: emptySet()
    }

    val onboardingCompleteFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_ONBOARDING_COMPLETE] ?: false
    }

    val studioPreferencesFlow: Flow<StudioPreferences> = context.dataStore.data.map { prefs ->
        prefs[KEY_STUDIO_PREFERENCES]?.let { raw ->
            runCatching { json.decodeFromString<StudioPreferences>(raw).normalized() }.getOrNull()
        } ?: StudioPreferences()
    }

    suspend fun saveStudioPreferences(preferences: StudioPreferences) {
        context.dataStore.edit { prefs ->
            prefs[KEY_STUDIO_PREFERENCES] = json.encodeToString(preferences.normalized())
        }
    }

    suspend fun saveRgbFavoriteModeIds(ids: Set<String>) {
        context.dataStore.edit { prefs -> prefs[KEY_RGB_FAVORITE_MODES] = ids }
    }

    suspend fun saveOnboardingComplete(complete: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_ONBOARDING_COMPLETE] = complete }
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

    suspend fun saveFaderLayerTargets(targets: List<Int>) {
        val requested = List(4) { index -> targets.getOrNull(index)?.coerceIn(0, 7) ?: listOf(0, 1, 2, 3)[index] }
        val normalized = if (requested.distinct().size == 4) requested else listOf(0, 1, 2, 3)
        context.dataStore.edit { prefs -> prefs[KEY_FADER_LAYER_MAP] = normalized.joinToString(",") }
    }

    suspend fun saveModulationEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_MODULATION_ENABLED] = enabled }
    }

    suspend fun saveModulationCc(controller: Int) {
        context.dataStore.edit { prefs -> prefs[KEY_MODULATION_CC] = controller.coerceIn(0, 119) }
    }

    suspend fun savePatchModeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_PATCH_MODE_ENABLED] = enabled }
    }

    suspend fun savePatchTargetLayer(layer: Int) {
        context.dataStore.edit { prefs -> prefs[KEY_PATCH_TARGET_LAYER] = layer.coerceIn(0, 7) }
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

    suspend fun exportBackupJson(): String {
        val prefs = context.dataStore.data.first()
        val storedPresets = prefs[KEY_PRESETS]
        val presets = storedPresets?.takeIf { it.isNotBlank() }
            ?.let { json.decodeFromString<List<CompanionPreset>>(it).map(PresetLayerMigration::normalize) }
            ?: listOf(
                CompanionPreset(id = "default-1", name = "Padrão de palco"),
                CompanionPreset(id = "default-2", name = "Ao vivo · Groove")
            )
        val backup = PresetBackupV2(
            presets = presets,
            activePresetId = prefs[KEY_ACTIVE_PRESET_ID] ?: presets.first().id,
            padMidiChannel = prefs[KEY_PAD_MIDI_CHANNEL] ?: 10,
            padBaseNote = prefs[KEY_PAD_BASE_NOTE] ?: 36,
            startupSoundEnabled = prefs[KEY_STARTUP_SOUND_ENABLED] ?: true,
            faderCcMap = prefs[KEY_FADER_CC_MAP],
            faderLayerMap = prefs[KEY_FADER_LAYER_MAP],
            globalCcMap = prefs[KEY_GLOBAL_CC_MAP],
            ambienceEnabled = prefs[KEY_AMBIENCE_ENABLED] ?: true,
            modulationEnabled = prefs[KEY_MODULATION_ENABLED] ?: true,
            modulationCc = prefs[KEY_MODULATION_CC] ?: 1,
            patchModeEnabled = prefs[KEY_PATCH_MODE_ENABLED] ?: true,
            patchTargetLayer = prefs[KEY_PATCH_TARGET_LAYER] ?: 0,
            usbMidiEnabled = prefs[KEY_USB_MIDI_ENABLED] ?: true,
            rgbFavoriteModeIds = prefs[KEY_RGB_FAVORITE_MODES] ?: emptySet(),
            studioPreferences = prefs[KEY_STUDIO_PREFERENCES]?.let { runCatching { json.decodeFromString<StudioPreferences>(it) }.getOrNull() } ?: StudioPreferences()
        )
        return json.encodeToString(backup)
    }

    suspend fun importBackupJson(rawJson: String) {
        require(rawJson.length <= 8 * 1024 * 1024) { "Arquivo de backup muito grande" }
        val backup = json.decodeFromString<PresetBackupV2>(rawJson)
        require(backup.schemaVersion in 1..2) { "Versão de backup não compatível" }
        require(backup.presets.isNotEmpty()) { "O backup não contém presets" }
        require(backup.presets.size <= 200) { "Quantidade de presets acima do limite" }
        require(backup.presets.map { it.id }.distinct().size == backup.presets.size) { "O backup contém IDs de preset repetidos" }
        val normalizedPresets = backup.presets.map(PresetLayerMigration::normalize)
        val activeId = backup.activePresetId.takeIf { id -> normalizedPresets.any { it.id == id } } ?: normalizedPresets.first().id
        context.dataStore.edit { prefs ->
            prefs[KEY_PRESETS] = json.encodeToString(normalizedPresets)
            prefs[KEY_ACTIVE_PRESET_ID] = activeId
            prefs[KEY_PAD_MIDI_CHANNEL] = backup.padMidiChannel.coerceIn(1, 16)
            prefs[KEY_PAD_BASE_NOTE] = backup.padBaseNote.coerceIn(0, 112)
            prefs[KEY_STARTUP_SOUND_ENABLED] = backup.startupSoundEnabled
            backup.faderCcMap?.let { prefs[KEY_FADER_CC_MAP] = it }
            backup.faderLayerMap?.let { prefs[KEY_FADER_LAYER_MAP] = it }
            backup.globalCcMap?.let { prefs[KEY_GLOBAL_CC_MAP] = it }
            prefs[KEY_AMBIENCE_ENABLED] = backup.ambienceEnabled
            prefs[KEY_MODULATION_ENABLED] = backup.modulationEnabled
            prefs[KEY_MODULATION_CC] = backup.modulationCc.coerceIn(0, 119)
            prefs[KEY_PATCH_MODE_ENABLED] = backup.patchModeEnabled
            prefs[KEY_PATCH_TARGET_LAYER] = backup.patchTargetLayer.coerceIn(0, 7)
            prefs[KEY_USB_MIDI_ENABLED] = backup.usbMidiEnabled
            prefs[KEY_RGB_FAVORITE_MODES] = backup.rgbFavoriteModeIds
            prefs[KEY_STUDIO_PREFERENCES] = json.encodeToString(backup.studioPreferences.normalized())
        }
    }

    suspend fun savePresets(presets: List<CompanionPreset>, activeId: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_PRESETS] = json.encodeToString(presets.map(PresetLayerMigration::normalize))
            prefs[KEY_ACTIVE_PRESET_ID] = activeId
        }
    }
}

@kotlinx.serialization.Serializable
private data class PresetBackupV2(
    val schemaVersion: Int = 2,
    val presets: List<CompanionPreset>,
    val activePresetId: String,
    val padMidiChannel: Int,
    val padBaseNote: Int,
    val startupSoundEnabled: Boolean,
    val faderCcMap: String? = null,
    val faderLayerMap: String? = null,
    val globalCcMap: String? = null,
    val ambienceEnabled: Boolean = true,
    val modulationEnabled: Boolean = true,
    val modulationCc: Int = 1,
    val patchModeEnabled: Boolean = true,
    val patchTargetLayer: Int = 0,
    val usbMidiEnabled: Boolean = true,
    val rgbFavoriteModeIds: Set<String> = emptySet(),
    val studioPreferences: StudioPreferences = StudioPreferences()
)
