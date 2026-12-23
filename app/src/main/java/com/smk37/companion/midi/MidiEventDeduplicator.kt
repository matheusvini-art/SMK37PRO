package com.smk37.companion.midi

/**
 * Suppresses near-simultaneous mirrored MIDI messages from different Android ports.
 *
 * A suppressed packet is paired with the already delivered packet. It does not
 * replace the reference packet, so repeating the same gesture from either source
 * remains deliverable instead of being swallowed by a previous duplicate.
 */
class MidiEventDeduplicator(
    private val duplicateWindowNanos: Long = 12_000_000L,
    private val retentionNanos: Long = 250_000_000L,
    private val maxEntries: Int = 256
) {
    private data class EventWindow(
        val timestampNanos: Long,
        val sourcePorts: MutableSet<Int>
    )

    private val recent = LinkedHashMap<String, EventWindow>()

    @Synchronized
    fun shouldDeliver(fingerprint: String, sourcePortIndex: Int, nowNanos: Long): Boolean {
        if (fingerprint.isBlank()) return true
        val previous = recent[fingerprint]
        val insideWindow = previous != null &&
            nowNanos >= previous.timestampNanos &&
            nowNanos - previous.timestampNanos <= duplicateWindowNanos

        val deliver = when {
            !insideWindow -> {
                recent[fingerprint] = EventWindow(nowNanos, mutableSetOf(sourcePortIndex))
                true
            }
            previous!!.sourcePorts.add(sourcePortIndex) -> {
                false
            }
            else -> {
                // Same source repeated the gesture: accept it and start a new pair window.
                recent[fingerprint] = EventWindow(nowNanos, mutableSetOf(sourcePortIndex))
                true
            }
        }

        val iterator = recent.entries.iterator()
        while (iterator.hasNext()) {
            val timestamp = iterator.next().value.timestampNanos
            if (nowNanos >= timestamp && nowNanos - timestamp > retentionNanos) iterator.remove()
        }
        while (recent.size > maxEntries) {
            val oldest = recent.entries.iterator()
            if (oldest.hasNext()) {
                oldest.next()
                oldest.remove()
            } else {
                break
            }
        }
        return deliver
    }

    @Synchronized
    fun clear() {
        recent.clear()
    }
}
