package com.smk37.companion.audio

import android.content.Context
import android.net.Uri
import android.util.Log

class NativeAudioEngine {

    companion object {
        private const val TAG = "SMK37Audio"
        private const val MAX_PAD_WAV_BYTES = 64 * 1024 * 1024
        init {
            System.loadLibrary("smk37audio")
        }
    }

    private var nativeHandle: Long = nativeCreate()

    fun start(): Boolean = nativeStart(nativeHandle)

    fun stop() = nativeStop(nativeHandle)

    /** Selects a USB audio sink when present; -1 delegates routing to Android. */
    fun setPreferredOutputDeviceId(deviceId: Int) =
        nativeSetPreferredOutputDeviceId(nativeHandle, deviceId)

    fun loadSoundFontFromUri(context: Context, uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bytes = input.readBytes()
                nativeLoadSoundFontBytes(nativeHandle, bytes)
            } ?: false
        }.getOrDefault(false)
    }

    fun loadSoundFontFromAsset(context: Context, assetName: String): Boolean {
        return runCatching {
            context.assets.open(assetName).use { input ->
                nativeLoadSoundFontBytes(nativeHandle, input.readBytes())
            }
        }.getOrDefault(false)
    }

    fun getPresetCount(): Int = nativeGetPresetCount(nativeHandle)

    fun getPresetName(index: Int): String = nativeGetPresetName(nativeHandle, index)

    fun selectPreset(index: Int) = nativeSelectPreset(nativeHandle, index)

    fun loadPadWavFromUri(context: Context, padIndex: Int, uri: Uri): Boolean {
        if (padIndex !in 0..15) return false
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_PAD_WAV_BYTES) { "WAV excede o limite de importação" }
                    output.write(buffer, 0, count)
                }
                val bytes = output.toByteArray()
                require(bytes.size >= 44 && String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                    String(bytes, 8, 4, Charsets.US_ASCII) == "WAVE") { "Cabeçalho WAV inválido" }
                nativeLoadPadWavBytes(nativeHandle, padIndex, bytes)
            } ?: false
        }.onFailure { Log.e(TAG, "Pad WAV import failed", it) }.getOrDefault(false)
    }

    fun loadBuiltinPadKit(kitId: Int): Boolean = nativeLoadBuiltinPadKit(nativeHandle, kitId)

    fun loadPadWavFromAsset(context: Context, padIndex: Int, assetName: String): Boolean {
        return runCatching {
            context.assets.open(assetName).use { input ->
                nativeLoadPadWavBytes(nativeHandle, padIndex, input.readBytes())
            }
        }.getOrDefault(false)
    }

    fun setPadVolume(padIndex: Int, volume: Float) =
        nativeSetPadVolume(nativeHandle, padIndex, volume)

    fun setPadPlaybackMode(padIndex: Int, mode: Int) =
        nativeSetPadPlaybackMode(nativeHandle, padIndex, mode)

    fun setPadTrim(padIndex: Int, start: Float, end: Float) =
        nativeSetPadTrim(nativeHandle, padIndex, start, end)

    fun setPadNormalize(padIndex: Int, enabled: Boolean) =
        nativeSetPadNormalize(nativeHandle, padIndex, enabled)

    fun setPadEffects(padIndex: Int, fx: com.smk37.companion.data.LayerFxPreset) =
        nativeSetPadEffects(
            nativeHandle, padIndex, fx.delayMix, fx.delayFeedback, fx.delayTimeMs,
            fx.reverbMix, fx.reverbSize, fx.reverbDamping, fx.chorusMix, fx.chorusRate,
            fx.drive, fx.stereoWidth, fx.eqLowDb, fx.eqMidDb, fx.eqHighDb
        )

    /** channel is zero-based; factory SMK-37 default is channel 10 (index 9). */
    fun setPadMidiConfig(channel: Int, baseNote: Int) =
        nativeSetPadMidiConfig(nativeHandle, channel, baseNote)

    fun setMasterVolume(volume: Float) =
        nativeSetMasterVolume(nativeHandle, volume)

    fun setLayerVolume(layerIndex: Int, volume: Float) =
        nativeSetLayerVolume(nativeHandle, layerIndex, volume)

    fun setLayerPan(layerIndex: Int, pan: Float) = nativeSetLayerPan(nativeHandle, layerIndex, pan)
    fun setLayerMute(layerIndex: Int, muted: Boolean) = nativeSetLayerMute(nativeHandle, layerIndex, muted)
    fun setLayerSolo(layerIndex: Int, solo: Boolean) = nativeSetLayerSolo(nativeHandle, layerIndex, solo)

    fun setLayerEffects(
        layerIndex: Int,
        delayMix: Float,
        delayFeedback: Float,
        delayTimeMs: Int,
        reverbMix: Float,
        reverbSize: Float,
        reverbDamping: Float,
        chorusMix: Float,
        chorusRate: Float,
        drive: Float,
        stereoWidth: Float,
        eqLowDb: Float,
        eqMidDb: Float,
        eqHighDb: Float
    ) = nativeSetLayerEffects(
        nativeHandle, layerIndex, delayMix, delayFeedback, delayTimeMs,
        reverbMix, reverbSize, reverbDamping, chorusMix, chorusRate, drive,
        stereoWidth, eqLowDb, eqMidDb, eqHighDb
    )

    fun setLayerProgram(layerIndex: Int, programNumber: Int): Boolean =
        nativeSetLayerProgram(nativeHandle, layerIndex, programNumber)

    fun setLayerOctaveShift(layerIndex: Int, octaves: Int) =
        nativeSetLayerOctaveShift(nativeHandle, layerIndex, octaves)

    fun setOctaveShift(octaves: Int) =
        nativeSetOctaveShift(nativeHandle, octaves)

    fun setDelayMix(mix: Float) = nativeSetDelayMix(nativeHandle, mix)
    fun setDelayFeedback(feedback: Float) = nativeSetDelayFeedback(nativeHandle, feedback)
    fun setDelayTimeMs(milliseconds: Int) = nativeSetDelayTimeMs(nativeHandle, milliseconds)
    fun setReverbMix(mix: Float) = nativeSetReverbMix(nativeHandle, mix)
    fun setReverbSize(size: Float) = nativeSetReverbSize(nativeHandle, size)
    fun setReverbDamping(damping: Float) = nativeSetReverbDamping(nativeHandle, damping)
    fun setChorusMix(mix: Float) = nativeSetChorusMix(nativeHandle, mix)
    fun setChorusRate(rateHz: Float) = nativeSetChorusRate(nativeHandle, rateHz)
    fun setDrive(amount: Float) = nativeSetDrive(nativeHandle, amount)
    fun setStereoWidth(width: Float) = nativeSetStereoWidth(nativeHandle, width)
    fun setEqualizer(lowDb: Float, midDb: Float, highDb: Float) = nativeSetEqualizer(nativeHandle, lowDb, midDb, highDb)
    fun setAmbientEnabled(enabled: Boolean) = nativeSetAmbientEnabled(nativeHandle, enabled)

    fun noteOn(channel: Int, note: Int, velocity: Int) =
        nativeNoteOn(nativeHandle, channel, note, velocity)

    fun noteOff(channel: Int, note: Int) =
        nativeNoteOff(nativeHandle, channel, note)

    fun controlChange(channel: Int, controller: Int, value: Int) =
        nativeControlChange(nativeHandle, channel, controller, value)

    fun setPitchBend(value: Int) =
        nativeSetPitchBend(nativeHandle, value.coerceIn(0, 16_383))

    fun setChannelAftertouch(channel: Int, pressure: Int) =
        nativeSetChannelAftertouch(nativeHandle, channel, pressure.coerceIn(0, 127))

    fun setPadAftertouch(padIndex: Int, pressure: Int) =
        nativeSetPadAftertouch(nativeHandle, padIndex, pressure.coerceIn(0, 127))

    fun resetAftertouch() = nativeResetAftertouch(nativeHandle)

    fun allNotesOff() = nativeAllNotesOff(nativeHandle)

    /** Records the final digital engine mix (SoundFont + pad samples) directly from Oboe. */
    fun startInternalRecording(path: String): Boolean = nativeStartRecording(nativeHandle, path)

    fun stopInternalRecording(): Boolean = nativeStopRecording(nativeHandle)

    fun setInternalRecordingPaused(paused: Boolean) =
        nativeSetRecordingPaused(nativeHandle, paused)

    fun release() {
        if (nativeHandle != 0L) {
            nativeStop(nativeHandle)
            nativeDestroy(nativeHandle)
            nativeHandle = 0L
        }
    }

    private external fun nativeCreate(): Long
    private external fun nativeDestroy(handle: Long)
    private external fun nativeStart(handle: Long): Boolean
    private external fun nativeStop(handle: Long)
    private external fun nativeSetPreferredOutputDeviceId(handle: Long, deviceId: Int)
    private external fun nativeLoadSoundFontPath(handle: Long, path: String): Boolean
    private external fun nativeLoadSoundFontBytes(handle: Long, bytes: ByteArray): Boolean
    private external fun nativeGetPresetCount(handle: Long): Int
    private external fun nativeGetPresetName(handle: Long, index: Int): String
    private external fun nativeSelectPreset(handle: Long, index: Int)
    private external fun nativeLoadPadWavPath(handle: Long, padIndex: Int, path: String): Boolean
    private external fun nativeLoadPadWavBytes(handle: Long, padIndex: Int, bytes: ByteArray): Boolean
    private external fun nativeSetPadVolume(handle: Long, padIndex: Int, volume: Float)
    private external fun nativeSetPadPlaybackMode(handle: Long, padIndex: Int, mode: Int)
    private external fun nativeSetPadTrim(handle: Long, padIndex: Int, start: Float, end: Float)
    private external fun nativeSetPadNormalize(handle: Long, padIndex: Int, enabled: Boolean)
    private external fun nativeSetPadEffects(handle: Long, padIndex: Int, delayMix: Float, delayFeedback: Float, delayTimeMs: Int, reverbMix: Float, reverbSize: Float, reverbDamping: Float, chorusMix: Float, chorusRate: Float, drive: Float, stereoWidth: Float, eqLowDb: Float, eqMidDb: Float, eqHighDb: Float)
    private external fun nativeLoadBuiltinPadKit(handle: Long, kitId: Int): Boolean
    private external fun nativeSetPadMidiConfig(handle: Long, channel: Int, baseNote: Int)
    private external fun nativeSetMasterVolume(handle: Long, volume: Float)
    private external fun nativeSetLayerVolume(handle: Long, layerIndex: Int, volume: Float)
    private external fun nativeSetLayerPan(handle: Long, layerIndex: Int, pan: Float)
    private external fun nativeSetLayerMute(handle: Long, layerIndex: Int, muted: Boolean)
    private external fun nativeSetLayerSolo(handle: Long, layerIndex: Int, solo: Boolean)
    private external fun nativeSetLayerEffects(handle: Long, layerIndex: Int, delayMix: Float, delayFeedback: Float, delayTimeMs: Int, reverbMix: Float, reverbSize: Float, reverbDamping: Float, chorusMix: Float, chorusRate: Float, drive: Float, stereoWidth: Float, eqLowDb: Float, eqMidDb: Float, eqHighDb: Float)
    private external fun nativeSetLayerProgram(handle: Long, layerIndex: Int, programNumber: Int): Boolean
    private external fun nativeSetLayerOctaveShift(handle: Long, layerIndex: Int, octaves: Int)
    private external fun nativeSetOctaveShift(handle: Long, octaves: Int)
    private external fun nativeSetDelayMix(handle: Long, mix: Float)
    private external fun nativeSetDelayFeedback(handle: Long, feedback: Float)
    private external fun nativeSetDelayTimeMs(handle: Long, milliseconds: Int)
    private external fun nativeSetReverbMix(handle: Long, mix: Float)
    private external fun nativeSetReverbSize(handle: Long, size: Float)
    private external fun nativeSetReverbDamping(handle: Long, damping: Float)
    private external fun nativeSetChorusMix(handle: Long, mix: Float)
    private external fun nativeSetChorusRate(handle: Long, rateHz: Float)
    private external fun nativeSetDrive(handle: Long, amount: Float)
    private external fun nativeSetStereoWidth(handle: Long, width: Float)
    private external fun nativeSetEqualizer(handle: Long, lowDb: Float, midDb: Float, highDb: Float)
    private external fun nativeSetAmbientEnabled(handle: Long, enabled: Boolean)
    private external fun nativeNoteOn(handle: Long, channel: Int, note: Int, velocity: Int)
    private external fun nativeNoteOff(handle: Long, channel: Int, note: Int)
    private external fun nativeControlChange(handle: Long, channel: Int, controller: Int, value: Int)
    private external fun nativeSetPitchBend(handle: Long, value: Int)
    private external fun nativeSetChannelAftertouch(handle: Long, channel: Int, pressure: Int)
    private external fun nativeSetPadAftertouch(handle: Long, padIndex: Int, pressure: Int)
    private external fun nativeResetAftertouch(handle: Long)
    private external fun nativeAllNotesOff(handle: Long)
    private external fun nativeStartRecording(handle: Long, path: String): Boolean
    private external fun nativeStopRecording(handle: Long): Boolean
    private external fun nativeSetRecordingPaused(handle: Long, paused: Boolean)
}
