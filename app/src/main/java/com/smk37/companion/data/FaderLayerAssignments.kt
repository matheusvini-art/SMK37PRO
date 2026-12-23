package com.smk37.companion.data

/**
 * Keeps the four physical faders assigned to distinct targets among eight software layers.
 * This pure policy is shared by the UI state and unit tests.
 */
object FaderLayerAssignments {
    const val COUNT = 4
    const val LAYER_COUNT = 8

    fun assign(current: List<Int>, faderIndex: Int, targetLayer: Int): List<Int> {
        if (faderIndex !in 0 until COUNT || targetLayer !in 0 until LAYER_COUNT) return current.toList()
        val targets = current.toMutableList()
        while (targets.size < COUNT) targets.add(targets.size)
        val previousTarget = targets[faderIndex]
        val displacedFader = targets.indexOf(targetLayer)
        targets[faderIndex] = targetLayer
        if (displacedFader >= 0 && displacedFader != faderIndex) {
            targets[displacedFader] = previousTarget
        }
        return targets
    }
}
