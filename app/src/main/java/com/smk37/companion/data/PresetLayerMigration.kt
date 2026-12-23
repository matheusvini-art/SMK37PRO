package com.smk37.companion.data

/** Expands four-layer presets without altering their existing instrument settings. */
object PresetLayerMigration {
    fun normalize(preset: CompanionPreset): CompanionPreset = preset.copy(
        layerPrograms = List(PerformanceLayerCatalog.LAYER_COUNT) { index ->
            preset.layerPrograms.getOrNull(index) ?: PerformanceLayerCatalog.defaultPrograms[index]
        },
        layerOctaves = List(PerformanceLayerCatalog.LAYER_COUNT) { index ->
            preset.layerOctaves.getOrNull(index) ?: PerformanceLayerCatalog.defaultOctaves[index]
        },
        layerVolumes = List(PerformanceLayerCatalog.LAYER_COUNT) { index ->
            preset.layerVolumes.getOrNull(index) ?: if (index == 0) 0.85f else 0f
        },
        layerPans = List(PerformanceLayerCatalog.LAYER_COUNT) { index ->
            LayerMixerRules.normalizePan(preset.layerPans.getOrNull(index) ?: 0.5f)
        },
        layerMutes = List(PerformanceLayerCatalog.LAYER_COUNT) { index ->
            preset.layerMutes.getOrNull(index) ?: false
        },
        layerSolos = List(PerformanceLayerCatalog.LAYER_COUNT) { index ->
            preset.layerSolos.getOrNull(index) ?: false
        }
    )
}
