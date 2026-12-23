package com.smk37.companion.audio

import android.content.Context

/**
 * One process-wide focus/route observer shared by the Stage and Studio activities.
 * Separate observers used to race each other while opening/closing the recorder,
 * repeatedly stopping and reopening the same native Oboe stream.
 */
object SharedInstrumentAudioFocus {
    @Volatile
    private var current: InstrumentAudioFocus? = null

    fun get(context: Context): InstrumentAudioFocus = synchronized(this) {
        current ?: InstrumentAudioFocus(context.applicationContext).also { current = it }
    }

    fun release() = synchronized(this) {
        current?.release()
        current = null
    }
}
