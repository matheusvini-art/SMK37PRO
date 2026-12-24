#include <jni.h>
#include <string>
#include <vector>
#include "AudioEngine.h"

namespace {
AudioEngine* getEngine(jlong ptr) {
    return reinterpret_cast<AudioEngine*>(ptr);
}
}

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeCreate(JNIEnv* /*env*/, jobject /*thiz*/) {
    auto* engine = new AudioEngine();
    return reinterpret_cast<jlong>(engine);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeDestroy(JNIEnv* /*env*/, jobject /*thiz*/, jlong handle) {
    AudioEngine* engine = getEngine(handle);
    delete engine;
}

JNIEXPORT jboolean JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeStart(JNIEnv* /*env*/, jobject /*thiz*/, jlong handle) {
    AudioEngine* engine = getEngine(handle);
    return engine ? engine->start() : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeStartRecording(
    JNIEnv* env, jobject /*thiz*/, jlong handle, jstring path
) {
    AudioEngine* engine = getEngine(handle);
    if (!engine || !path) return JNI_FALSE;
    const char* chars = env->GetStringUTFChars(path, nullptr);
    if (!chars) return JNI_FALSE;
    const bool ok = engine->startRecording(chars);
    env->ReleaseStringUTFChars(path, chars);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeStopRecording(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle
) {
    AudioEngine* engine = getEngine(handle);
    return engine && engine->stopRecording() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetRecordingPaused(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jboolean paused
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setRecordingPaused(paused == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeStop(JNIEnv* /*env*/, jobject /*thiz*/, jlong handle) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->stop();
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetPreferredOutputDeviceId(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint deviceId
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setPreferredOutputDeviceId(static_cast<int32_t>(deviceId));
}

JNIEXPORT jboolean JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeLoadSoundFontPath(
    JNIEnv* env, jobject /*thiz*/, jlong handle, jstring path
) {
    AudioEngine* engine = getEngine(handle);
    if (!engine || !path) return JNI_FALSE;
    const char* chars = env->GetStringUTFChars(path, nullptr);
    bool ok = engine->loadSoundFontFromPath(chars ? chars : "");
    if (chars) env->ReleaseStringUTFChars(path, chars);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeLoadSoundFontBytes(
    JNIEnv* env, jobject /*thiz*/, jlong handle, jbyteArray bytes
) {
    AudioEngine* engine = getEngine(handle);
    if (!engine || !bytes) return JNI_FALSE;
    jsize len = env->GetArrayLength(bytes);
    if (len <= 0) return JNI_FALSE;
    std::vector<uint8_t> buffer(static_cast<size_t>(len));
    env->GetByteArrayRegion(bytes, 0, len, reinterpret_cast<jbyte*>(buffer.data()));
    return engine->loadSoundFontFromBytes(buffer.data(), buffer.size()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeGetPresetCount(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle
) {
    AudioEngine* engine = getEngine(handle);
    return engine ? engine->getPresetCount() : 0;
}

JNIEXPORT jstring JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeGetPresetName(
    JNIEnv* env, jobject /*thiz*/, jlong handle, jint index
) {
    AudioEngine* engine = getEngine(handle);
    std::string name = engine ? engine->getPresetName(index) : "";
    return env->NewStringUTF(name.c_str());
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSelectPreset(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint index
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->selectPreset(index);
}

JNIEXPORT jboolean JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeLoadPadWavPath(
    JNIEnv* env, jobject /*thiz*/, jlong handle, jint padIndex, jstring path
) {
    AudioEngine* engine = getEngine(handle);
    if (!engine || !path) return JNI_FALSE;
    const char* chars = env->GetStringUTFChars(path, nullptr);
    bool ok = engine->loadPadWavFromPath(padIndex, chars ? chars : "");
    if (chars) env->ReleaseStringUTFChars(path, chars);
    return ok ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeLoadPadWavBytes(
    JNIEnv* env, jobject /*thiz*/, jlong handle, jint padIndex, jbyteArray bytes
) {
    AudioEngine* engine = getEngine(handle);
    if (!engine || !bytes) return JNI_FALSE;
    jsize len = env->GetArrayLength(bytes);
    if (len <= 0) return JNI_FALSE;
    std::vector<uint8_t> buffer(static_cast<size_t>(len));
    env->GetByteArrayRegion(bytes, 0, len, reinterpret_cast<jbyte*>(buffer.data()));
    return engine->loadPadWavFromBytes(padIndex, buffer.data(), buffer.size()) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetPadMidiConfig(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint channel, jint baseNote
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setPadMidiConfig(channel, baseNote);
}

JNIEXPORT jboolean JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeLoadBuiltinPadKit(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint kitId
) {
    AudioEngine* engine = getEngine(handle);
    return engine && engine->loadBuiltinPadKit(kitId) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetPadVolume(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint padIndex, jfloat volume
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setPadVolume(padIndex, volume);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetPadPlaybackMode(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint padIndex, jint mode
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setPadPlaybackMode(padIndex, mode);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetPadTrim(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint padIndex, jfloat start, jfloat end
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setPadTrim(padIndex, start, end);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetPadNormalize(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint padIndex, jboolean enabled
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setPadNormalize(padIndex, enabled == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetLayerVolume(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint layerIndex, jfloat volume
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setLayerVolume(layerIndex, volume);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetLayerPan(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint layerIndex, jfloat pan
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setLayerPan(layerIndex, pan);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetLayerMute(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint layerIndex, jboolean muted
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setLayerMute(layerIndex, muted == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetLayerSolo(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint layerIndex, jboolean solo
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setLayerSolo(layerIndex, solo == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetLayerEffects(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint layerIndex,
    jfloat delayMix, jfloat delayFeedback, jint delayTimeMs,
    jfloat reverbMix, jfloat reverbSize, jfloat reverbDamping,
    jfloat chorusMix, jfloat chorusRate, jfloat drive, jfloat stereoWidth,
    jfloat eqLowDb, jfloat eqMidDb, jfloat eqHighDb
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setLayerEffects(layerIndex, delayMix, delayFeedback, delayTimeMs,
        reverbMix, reverbSize, reverbDamping, chorusMix, chorusRate, drive,
        stereoWidth, eqLowDb, eqMidDb, eqHighDb);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetPadEffects(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint padIndex,
    jfloat delayMix, jfloat delayFeedback, jint delayTimeMs,
    jfloat reverbMix, jfloat reverbSize, jfloat reverbDamping,
    jfloat chorusMix, jfloat chorusRate, jfloat drive, jfloat stereoWidth,
    jfloat eqLowDb, jfloat eqMidDb, jfloat eqHighDb
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setPadEffects(padIndex, delayMix, delayFeedback, delayTimeMs,
        reverbMix, reverbSize, reverbDamping, chorusMix, chorusRate, drive,
        stereoWidth, eqLowDb, eqMidDb, eqHighDb);
}

JNIEXPORT jboolean JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetLayerProgram(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint layerIndex, jint programNumber
) {
    AudioEngine* engine = getEngine(handle);
    return engine && engine->setLayerProgram(layerIndex, programNumber) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetLayerOctaveShift(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint layerIndex, jint octaves
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setLayerOctaveShift(layerIndex, octaves);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetMasterVolume(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jfloat volume
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setMasterVolume(volume);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetDelayMix(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jfloat mix
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setDelayMix(mix);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetDelayFeedback(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jfloat feedback
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setDelayFeedback(feedback);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetDelayTimeMs(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint milliseconds
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setDelayTimeMs(milliseconds);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetReverbMix(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jfloat mix
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setReverbMix(mix);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetReverbSize(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jfloat size
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setReverbSize(size);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetReverbDamping(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jfloat damping
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setReverbDamping(damping);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetChorusMix(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jfloat mix
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setChorusMix(mix);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetChorusRate(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jfloat rateHz
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setChorusRate(rateHz);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetDrive(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jfloat amount
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setDrive(amount);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetStereoWidth(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jfloat width
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setStereoWidth(width);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetEqualizer(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jfloat lowDb, jfloat midDb, jfloat highDb
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setEqualizer(lowDb, midDb, highDb);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetAmbientEnabled(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jboolean enabled
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setAmbientEnabled(enabled == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetOctaveShift(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint octaves
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setOctaveShift(octaves);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeNoteOn(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint channel, jint note, jint velocity
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->noteOn(channel, note, velocity);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeNoteOff(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint channel, jint note
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->noteOff(channel, note);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetPitchBend(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint value
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setPitchBend(value);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetChannelAftertouch(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint channel, jint pressure
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setChannelAftertouch(channel, pressure);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeSetPadAftertouch(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint padIndex, jint pressure
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->setPadAftertouch(padIndex, pressure);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeResetAftertouch(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->resetAftertouch();
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeControlChange(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle, jint channel, jint controller, jint value
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->controlChange(channel, controller, value);
}

JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeAllNotesOff(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle
) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->allNotesOff();
}

} // extern "C"
