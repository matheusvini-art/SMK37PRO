package com.smk37.companion.audio

/** One audio engine instance shared by the stage and Studio Recorder activities. */
object SharedAudioEngine {
    val instance: NativeAudioEngine by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        NativeAudioEngine()
    }
}
