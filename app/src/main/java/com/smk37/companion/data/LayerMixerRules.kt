package com.smk37.companion.data

/** Pure, unit-testable mixer rules. The native callback mirrors this policy. */
object LayerMixerRules {
    fun normalizePan(value: Float): Float = if (value.isFinite()) value.coerceIn(0f, 1f) else 0.5f
    fun effectiveVolume(volume: Float, muted: Boolean, solo: Boolean, anySolo: Boolean): Float =
        if (muted || (anySolo && !solo)) 0f else volume.coerceIn(0f, 1f)
    fun panLabel(pan: Float): String {
        val value = normalizePan(pan)
        return when {
            value in 0.48f..0.52f -> "CENTRO"
            value < 0.5f -> "L ${((0.5f - value) * 200f).toInt()}%"
            else -> "R ${((value - 0.5f) * 200f).toInt()}%"
        }
    }
}
