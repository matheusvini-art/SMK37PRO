#!/usr/bin/env python3
from pathlib import Path
import sys

root = Path(sys.argv[1]).resolve()

def read(rel):
    p = root / rel
    return p, p.read_text(encoding='utf-8')

def put(p, s):
    p.write_text(s, encoding='utf-8')

def replace_once(src, old, new, name):
    n = src.count(old)
    if n != 1:
        raise SystemExit(f"{name}: expected one anchor, found {n}: {old[:100]!r}")
    return src.replace(old, new, 1)

# 1) Oboe route selection: pin the stream to the SMK USB sink when Android exposes it;
# otherwise use Android's default media route (normally the phone/tablet speaker).
p, s = read('app/src/main/cpp/AudioEngine.h')
s = replace_once(s, '    bool start();\n    void stop();\n',
                 '    bool start();\n    void stop();\n    void setPreferredOutputDeviceId(int32_t deviceId);\n', 'AudioEngine.h API')
s = replace_once(s, '    std::atomic<bool> mIsRunning{false};\n',
                 '    std::atomic<bool> mIsRunning{false};\n    std::atomic<int32_t> mPreferredOutputDeviceId{-1};\n', 'AudioEngine.h route state')
put(p, s)

p, s = read('app/src/main/cpp/AudioEngine.cpp')
s = replace_once(s, 'bool AudioEngine::start() {\n',
                 'void AudioEngine::setPreferredOutputDeviceId(int32_t deviceId) {\n    mPreferredOutputDeviceId.store(deviceId, std::memory_order_release);\n}\n\nbool AudioEngine::start() {\n', 'AudioEngine.cpp route setter')
s = replace_once(s,
'''    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
''',
'''    const int32_t preferredDeviceId = mPreferredOutputDeviceId.load(std::memory_order_acquire);
    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
''', 'AudioEngine.cpp builder setup')
s = replace_once(s,
'''        ->setDataCallback(this)
        ->setErrorCallback(this);

    oboe::Result result = builder.openStream(mStream);
''',
'''        ->setDataCallback(this)
        ->setErrorCallback(this);
    if (preferredDeviceId >= 0) builder.setDeviceId(preferredDeviceId);

    oboe::Result result = builder.openStream(mStream);
''', 'AudioEngine.cpp preferred output')
s = replace_once(s,
'''            ->setDataCallback(this)
            ->setErrorCallback(this);

        result = fallbackBuilder.openStream(mStream);
        if (result != oboe::Result::OK || !mStream) {
            LOGE("Failed to open Oboe stream: %s", oboe::convertToText(result));
            return false;
        }
''',
'''            ->setDataCallback(this)
            ->setErrorCallback(this);
        if (preferredDeviceId >= 0) fallbackBuilder.setDeviceId(preferredDeviceId);

        result = fallbackBuilder.openStream(mStream);
        if ((result != oboe::Result::OK || !mStream) && preferredDeviceId >= 0) {
            // The USB device may have been unplugged between Android's device
            // callback and openStream(). Retry on the system default route so
            // the instrument continues through the phone/tablet speaker.
            LOGE("Preferred audio output disappeared; retrying Android default output");
            oboe::AudioStreamBuilder defaultBuilder;
            defaultBuilder.setDirection(oboe::Direction::Output)
                ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
                ->setUsage(oboe::Usage::Media)
                ->setContentType(oboe::ContentType::Music)
                ->setSharingMode(oboe::SharingMode::Shared)
                ->setFormat(oboe::AudioFormat::Float)
                ->setChannelCount(oboe::ChannelCount::Stereo)
                ->setDataCallback(this)
                ->setErrorCallback(this);
            result = defaultBuilder.openStream(mStream);
        }
        if (result != oboe::Result::OK || !mStream) {
            LOGE("Failed to open Oboe stream: %s", oboe::convertToText(result));
            return false;
        }
''', 'AudioEngine.cpp fallback output')
put(p, s)

p, s = read('app/src/main/cpp/native-lib.cpp')
s = replace_once(s,
'''JNIEXPORT void JNICALL
Java_com_smk37_companion_audio_NativeAudioEngine_nativeStop(JNIEnv* /*env*/, jobject /*thiz*/, jlong handle) {
    AudioEngine* engine = getEngine(handle);
    if (engine) engine->stop();
}
''',
'''JNIEXPORT void JNICALL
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
''', 'native-lib preferred output JNI')
put(p, s)

p, s = read('app/src/main/java/com/smk37/companion/audio/NativeAudioEngine.kt')
s = replace_once(s, '    fun start(): Boolean = nativeStart(nativeHandle)\n\n    fun stop() = nativeStop(nativeHandle)\n',
'''    fun start(): Boolean = nativeStart(nativeHandle)

    fun stop() = nativeStop(nativeHandle)

    /** Selects a USB audio sink when present; -1 delegates routing to Android. */
    fun setPreferredOutputDeviceId(deviceId: Int) =
        nativeSetPreferredOutputDeviceId(nativeHandle, deviceId)
''', 'NativeAudioEngine route method')
s = replace_once(s, '    private external fun nativeStop(handle: Long)\n',
                 '    private external fun nativeStop(handle: Long)\n    private external fun nativeSetPreferredOutputDeviceId(handle: Long, deviceId: Int)\n',
                 'NativeAudioEngine JNI declaration')
put(p, s)

# 2) Route monitor: react to USB audio add/remove on a dedicated thread, restart once,
# and recover on the Android default output if the SMK USB audio interface disappears.
p, s = read('app/src/main/java/com/smk37/companion/audio/InstrumentAudioFocus.kt')
new_focus = '''package com.smk37.companion.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log

/**
 * Keeps the low-latency instrument stream alive and follows USB audio hot-plug.
 * The SMK USB sink is selected explicitly when available. When it disappears,
 * the native engine is reopened with an unspecified device so Android routes
 * media to the phone/tablet's normal output instead of leaving a dead USB stream.
 */
class InstrumentAudioFocus(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val routeThread = HandlerThread("SMK37-AudioRoute").apply { start() }
    private val routeHandler = Handler(routeThread.looper)
    private val engine = SharedAudioEngine.instance
    private var request: AudioFocusRequest? = null
    private var retryTask: Runnable? = null
    private var routeTask: Runnable? = null
    private var retryIndex = 0
    private var lastOutputSignature: String? = null
    private var lastPreferredDeviceId: Int? = null
    @Volatile private var released = false
    private val retryDelaysMs = longArrayOf(120L, 250L, 500L, 850L, 1_300L)

    private val listener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> restoreAudioStream()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // Keep the stream open for short interruptions; the gain callback
                // below verifies the stream and reopens it only if necessary.
                Log.i(TAG, "Temporary audio focus interruption: $change")
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                runCatching { engine.allNotesOff() }
                cancelRetry()
                Log.i(TAG, "Permanent audio focus loss")
            }
        }
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            scheduleRouteRefresh()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            scheduleRouteRefresh()
        }
    }

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching { audioManager.registerAudioDeviceCallback(deviceCallback, routeHandler) }
                .onFailure { Log.e(TAG, "Unable to observe audio device changes", it) }
        }
    }

    fun request() {
        if (released) return
        cancelRetry()
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(audioAttributes)
                .setOnAudioFocusChangeListener(listener, mainHandler)
                .setWillPauseWhenDucked(false)
                .setAcceptsDelayedFocusGain(true)
                .build()
            request = focusRequest
            audioManager.requestAudioFocus(focusRequest)
        } else {
            @Suppress("DEPRECATION")
