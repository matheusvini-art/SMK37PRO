package com.smk37.companion.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.smk37.companion.R

/** Original extended welcome motif. SoundPool keeps playback responsive without starting a music stream. */
class StartupChime(context: Context) {
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(1)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private var soundId: Int = 0
    private var isLoaded = false
    private var playPending = false
    private var released = false

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (sampleId == soundId && status == 0 && !released) {
                isLoaded = true
                if (playPending) {
                    playPending = false
                    playNow()
                }
            }
        }
        soundId = soundPool.load(context.applicationContext, R.raw.smk37_startup, 1)
    }

    @Synchronized
    fun play() {
        if (released) return
        if (isLoaded) playNow() else playPending = true
    }

    @Synchronized
    private fun playNow() {
        if (!released && soundId != 0) {
            soundPool.play(soundId, 0.30f, 0.30f, 1, 0, 1.0f)
        }
    }

    @Synchronized
    fun release() {
        if (released) return
        released = true
        soundPool.release()
    }
}
