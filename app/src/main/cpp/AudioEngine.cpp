#include "AudioEngine.h"

#define TSF_IMPLEMENTATION
#include "tsf.h"

#include <algorithm>
#include <cmath>
#include <cstring>
#include <chrono>
#include <thread>
#include <android/log.h>

#define LOG_TAG "SMK37AudioEngine"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {
constexpr double kPi = 3.14159265358979323846;

float nextNoise(uint32_t& state) {
    state = state * 1664525u + 1013904223u;
    return (static_cast<float>((state >> 8) & 0x00ffffffu) / 8388607.5f) - 1.0f;
}

WavSampleBuffer synthesizeAmbientPad(int padIndex, uint32_t sampleRate) {
    WavSampleBuffer sample;
    sample.sampleRate = sampleRate;
    sample.numChannels = 2;
    sample.valid = true;

    // Evolving worship pad: a harmonically rich, softly detuned multi-oscillator
    // texture. The loop is long and phase-coherent so held notes remain seamless.
    constexpr double loopSeconds = 12.0;
    constexpr double loopRate = 1.0 / loopSeconds;
    static constexpr double notes[16] = {
        130.81,138.59,146.83,155.56,164.81,174.61,185.00,196.00,
        207.65,220.00,233.08,246.94,261.63,277.18,293.66,311.13
    };
    const double fundamental = notes[std::clamp(padIndex, 0, 15)];
    const size_t frames = std::max<size_t>(2, static_cast<size_t>(sampleRate * loopSeconds));
    sample.samples.resize(frames * 2);
    const auto coherent = [=](double hz) {
        return std::max(0.083333333, std::round(hz * loopSeconds) * loopRate);
    };

    // Keep the fundamental warm but not dominant; upper partials give the sound
    // the body and presence missing from the previous bass-heavy sine stack.
    const double f[9] = {
        coherent(fundamental * 0.5), coherent(fundamental),
        coherent(fundamental * 1.5), coherent(fundamental * 2.0),
        coherent(fundamental * 3.0), coherent(fundamental * 4.0),
        coherent(fundamental * 5.0), coherent(fundamental * 6.0),
        coherent(fundamental * 8.0)
    };
    constexpr double gain[9] = {0.035, 0.205, 0.125, 0.175, 0.105, 0.070, 0.040, 0.022, 0.012};
    for (size_t i = 0; i < frames; ++i) {
        const double t = static_cast<double>(i) / sampleRate;
        const double breathe = 0.84 + 0.10 * std::sin(2.0 * kPi * 0.075 * t)
                                    + 0.06 * std::sin(2.0 * kPi * 0.041 * t + 1.3);
        const double slowPan = std::sin(2.0 * kPi * 0.055 * t + 0.4);
        const double slowTone = 0.5 + 0.5 * std::sin(2.0 * kPi * 0.083 * t + 0.9);
        double left = 0.0;
        double right = 0.0;
        for (int h = 0; h < 9; ++h) {
            const double brightness = (h >= 4) ? (0.58 + 0.42 * slowTone) : 1.0;
            const double base = 2.0 * kPi * f[h] * t;
            // Slightly different detuning on each side creates gentle chorus width
            // without a separate effect block or a distracting cyclic wobble.
            const double detuneL = coherent(f[h] * (1.0 - (0.0012 + h * 0.00010)));
            const double detuneR = coherent(f[h] * (1.0 + (0.0012 + h * 0.00010)));
            left += gain[h] * brightness * (0.72 * std::sin(base) + 0.28 * std::sin(2.0 * kPi * detuneL * t + 0.12));
            right += gain[h] * brightness * (0.72 * std::sin(base + 0.025) + 0.28 * std::sin(2.0 * kPi * detuneR * t - 0.12));
        }
        // A soft, octave-up airy layer adds the floating/choir-like sheen.
        const double airL = std::sin(2.0 * kPi * coherent(fundamental * 2.01) * t + 0.2)
                          + 0.35 * std::sin(2.0 * kPi * coherent(fundamental * 3.01) * t);
        const double airR = std::sin(2.0 * kPi * coherent(fundamental * 1.99) * t - 0.2)
                          + 0.35 * std::sin(2.0 * kPi * coherent(fundamental * 2.99) * t);
        const double panL = 0.90 - 0.07 * slowPan;
        const double panR = 0.90 + 0.07 * slowPan;
        left = (left + 0.055 * airL) * breathe * panL;
        right = (right + 0.055 * airR) * breathe * panR;
        // Headroom is deliberately preserved for the engine's master/effect stage.
        sample.samples[i * 2] = static_cast<float>(std::clamp(left * 0.58, -0.78, 0.78));
        sample.samples[i * 2 + 1] = static_cast<float>(std::clamp(right * 0.58, -0.78, 0.78));
    }
    return sample;
}

WavSampleBuffer synthesizeFactoryPad(int kitId, int padIndex, uint32_t sampleRate) {
    WavSampleBuffer sample;
    sample.sampleRate = sampleRate;
    sample.numChannels = 1;
    if (kitId == 0 || padIndex < 0 || padIndex >= 16 || sampleRate == 0) return sample;

    // Original synthesized one-shots. Worship FX focuses on roomy, musical impacts;
    // Trap 808 focuses on tight transients, low subs and short rhythmic textures.
    double duration = 0.55;
    double fStart = 145.0, fEnd = 43.0, decay = 0.22;
    double bodyHz = 190.0, noiseAmount = 0.65, snap = 0.22;
    int kind = 0;

    if (kitId == 1) { // Worship FX
        switch (padIndex) {
            case 0: duration=.66; fStart=118; fEnd=42; decay=.24; kind=0; break;
            case 1: duration=.84; fStart=102; fEnd=36; decay=.34; kind=0; break;
            case 2: duration=.92; bodyHz=190; noiseAmount=1.15; snap=.48; kind=1; break;
            case 3: duration=.82; noiseAmount=1.0; kind=2; break;
            case 4: duration=.86; fStart=145; fEnd=55; decay=.52; kind=3; break;
            case 5: duration=.62; fStart=265; fEnd=115; decay=.36; kind=3; break;
            case 6: duration=.27; bodyHz=920; kind=4; break;
            case 7: duration=1.75; kind=5; break;
            case 8: duration=.72; kind=6; break;
            case 9: duration=.44; kind=7; break;
            case 10: duration=.58; kind=8; break;
            case 11: duration=1.40; bodyHz=784; kind=9; break;
            case 12: duration=1.05; fStart=92; fEnd=31; decay=.48; kind=0; snap=.40; break;
            case 13: duration=1.30; kind=10; break;
            case 14: duration=1.25; kind=11; break;
            case 15: duration=1.10; bodyHz=205; noiseAmount=1.0; kind=12; break;
            default: break;
        }
    } else if (kitId == 2) { // Trap 808
        switch (padIndex) {
            case 0: duration=.95; fStart=73; fEnd=48; decay=.86; kind=13; break;
            case 1: duration=1.85; fStart=67; fEnd=42; decay=1.55; kind=13; break;
            case 2: duration=.56; fStart=158; fEnd=47; decay=.19; kind=0; snap=.36; break;
            case 3: duration=.62; bodyHz=205; noiseAmount=1.30; snap=.62; kind=1; break;
            case 4: duration=.53; kind=2; break;
            case 5: duration=.22; bodyHz=1100; kind=4; break;
            case 6: duration=.085; kind=6; break;
            case 7: duration=.48; kind=6; break;
            case 8: duration=.11; bodyHz=1450; kind=4; break;
            case 9: duration=.50; bodyHz=540; kind=14; break;
            case 10: duration=.29; kind=7; break;
            case 11: duration=.88; kind=15; break;
            case 12: duration=1.15; fStart=144; fEnd=34; decay=.40; kind=13; break;
            case 13: duration=1.35; kind=5; break;
            case 14: duration=.56; fStart=1580; fEnd=100; decay=.16; kind=16; break;
            case 15: duration=1.25; kind=17; break;
            default: break;
        }
    } else if (kitId == 4) { // Stage Drums Pro: practical original one-shots for live arrangements.
        switch (padIndex) {
            case 0: duration=.52; fStart=156; fEnd=48; decay=.17; snap=.48; kind=0; break;
            case 1: duration=.92; fStart=82; fEnd=36; decay=.72; snap=.38; kind=13; break;
            case 2: duration=.42; bodyHz=205; noiseAmount=1.18; snap=.70; kind=1; break;
            case 3: duration=.86; bodyHz=185; noiseAmount=1.28; snap=.76; kind=1; break;
            case 4: duration=.48; kind=2; break;
            case 5: duration=.19; bodyHz=1250; kind=4; break;
            case 6: duration=.075; kind=6; break;
            case 7: duration=.52; kind=6; break;
            case 8: duration=.72; fStart=118; fEnd=58; decay=.42; kind=3; break;
            case 9: duration=.54; fStart=245; fEnd=112; decay=.31; kind=3; break;
            case 10: duration=1.45; kind=5; break;
            case 11: duration=.95; bodyHz=4200; kind=6; break;
            case 12: duration=1.20; fStart=58; fEnd=29; decay=.92; kind=13; break;
            case 13: duration=1.15; fStart=190; fEnd=62; decay=.68; kind=3; break;
            case 14: duration=1.60; kind=10; break;
            case 15: duration=1.10; bodyHz=210; noiseAmount=1.25; kind=1; break;
            default: break;
        }
    } else if (kitId == 3) { // Worship Atmosphere FX: long impacts, swells and cinematic textures.
        switch (padIndex) {
            case 0: duration=5.0; fStart=92; fEnd=28; decay=1.55; snap=.50; kind=18; break;
            case 1: duration=5.6; fStart=72; fEnd=22; decay=2.05; snap=.38; kind=18; break;
            case 2: duration=4.7; fStart=128; fEnd=31; decay=1.35; snap=.72; kind=25; break;
            case 3: duration=4.2; bodyHz=178; noiseAmount=1.35; snap=.82; kind=19; break;
            case 4: duration=3.8; noiseAmount=1.2; kind=20; break;
            case 5: duration=6.2; bodyHz=54; kind=21; break;
            case 6: duration=5.0; bodyHz=440; kind=22; break;
            case 7: duration=4.6; fStart=180; fEnd=38; decay=1.25; kind=23; break;
            case 8: duration=5.8; bodyHz=261.63; kind=24; break;
            case 9: duration=6.4; bodyHz=880; kind=26; break;
            case 10: duration=3.9; bodyHz=710; kind=27; break; // Replaced with licensed real eagle call WAV at load time.
            case 11: duration=5.8; bodyHz=710; kind=27; break; // Replaced with reverberant eagle call WAV at load time.
            case 12: duration=4.0; fStart=164; fEnd=43; decay=1.20; snap=.65; kind=25; break;
            case 13: duration=5.5; fStart=78; fEnd=24; decay=1.85; snap=.42; kind=18; break;
            case 14: duration=6.3; bodyHz=6200; kind=28; break;
            case 15: duration=4.8; bodyHz=145; kind=29; break;
            default: break;
        }
    } else if (kitId == 6) { // Booms & Transitions Pro: original stage-ready one-shots.
        switch (padIndex) {
            case 0: duration=5.4; fStart=78; fEnd=24; decay=1.9; kind=18; break;
            case 1: duration=4.8; fStart=62; fEnd=20; decay=2.1; kind=18; break;
            case 2: duration=3.8; bodyHz=185; noiseAmount=1.25; kind=19; break;
            case 3: duration=4.2; kind=20; break;
            case 4: duration=5.0; bodyHz=48; kind=21; break;
            case 5: duration=4.8; bodyHz=392; kind=22; break;
            case 6: duration=4.4; fStart=170; fEnd=34; decay=1.1; kind=23; break;
            case 7: duration=5.2; bodyHz=330; kind=24; break;
            case 8: duration=3.5; fStart=150; fEnd=38; decay=1.0; kind=25; break;
            case 9: duration=5.7; bodyHz=1046; kind=26; break;
            case 10: duration=4.1; bodyHz=710; kind=27; break;
            case 11: duration=5.0; bodyHz=5200; kind=28; break;
            case 12: duration=4.4; fStart=68; fEnd=22; decay=1.7; kind=18; break;
            case 13: duration=4.6; kind=29; break;
            case 14: duration=3.2; kind=11; break;
            case 15: duration=2.8; bodyHz=220; noiseAmount=1.0; kind=12; break;
            default: break;
        }
    } else {
        return sample;
    }

    const size_t frames = std::max<size_t>(2, static_cast<size_t>(duration * sampleRate));
    sample.samples.resize(frames, 0.0f);
    uint32_t rng = 0x37A5B19Du ^ (static_cast<uint32_t>(kitId) * 7919u) ^ (static_cast<uint32_t>(padIndex) * 104729u);
    float previousNoise = 0.0f;
    float lowNoise = 0.0f;
    const double tau = (kind == 13) ? .045 : .035;

    for (size_t i = 0; i < frames; ++i) {
        const double t = static_cast<double>(i) / sampleRate;
        const double progress = t / duration;
        const float white = nextNoise(rng);
        const float highNoise = white - previousNoise * .84f;
        previousNoise = white;
        lowNoise += .25f * (highNoise - lowNoise);
        double value = 0.0;

        switch (kind) {
            case 0: { // punchy/round kick or worship impact
                const double phase = 2.0 * kPi * (fEnd * t + (fStart - fEnd) * tau * (1.0 - std::exp(-t / tau)));
                const double env = std::exp(-t / decay);
                value = (std::sin(phase) + .18 * std::sin(phase * 2.02)) * env;
                value += white * std::exp(-t / .005) * snap;
                break;
            }
            case 1: { // roomy snare: bright noise crack with a resonant body
                value = lowNoise * std::exp(-t / .24) * noiseAmount * .92;
                value += std::sin(2.0 * kPi * bodyHz * t) * std::exp(-t / .14) * .38;
                value += white * std::exp(-t / .018) * snap;
                break;
            }
            case 2: { // layered arena clap
                double env = 0.0;
                const double starts[4] = {0.0, .012, .027, .052};
                const double decays[4] = {.018, .026, .035, .18};
                const double gains[4] = {.95, .70, .46, .23};
                for (int layer=0; layer<4; ++layer) {
                    if (t >= starts[layer]) env += gains[layer] * std::exp(-(t-starts[layer])/decays[layer]);
                }
                value = white * env;
                break;
            }
            case 3: { // tom with a descending pitch
                const double phase = 2.0 * kPi * (fEnd * t + (fStart - fEnd) * .13 * (1.0 - std::exp(-t / .13)));
                value = (std::sin(phase) + .14 * std::sin(phase * 2.3)) * std::exp(-t / decay);
                value += white * std::exp(-t / .009) * .07;
                break;
            }
            case 4: { // rim/click
                value = white * std::exp(-t / .003) * .75;
                value += std::sin(2.0 * kPi * bodyHz * t) * std::exp(-t / .045) * .45;
                value += std::sin(2.0 * kPi * (bodyHz * 1.58) * t) * std::exp(-t / .045) * .20;
                break;
            }
            case 5: // crash cymbal / metallic wash
            case 6: // open or closed hat
            case 7: // shaker
            case 8: { // tambourine
                const double env = (kind == 6)
                    ? std::exp(-t / (duration < .12 ? .025 : .19))
                    : std::exp(-t / (kind == 7 ? .20 : (kind == 8 ? .12 : .52)));
                const double metallic = std::sin(2*kPi*6200*t) + .65*std::sin(2*kPi*8350*t) + .42*std::sin(2*kPi*10100*t);
                value = (highNoise * (kind == 7 ? .60 : .72) + metallic * (kind == 5 ? .20 : .28)) * env;
                if (kind == 7) value *= (.65 + .35 * std::sin(2*kPi*13*t));
                if (kind == 8) value *= (.55 + .45 * std::sin(2*kPi*8*t));
                break;
            }
            case 9: { // bell/chime
                value = (std::sin(2*kPi*bodyHz*t)*.42 + std::sin(2*kPi*bodyHz*2.76*t+.4)*.20
                    + std::sin(2*kPi*bodyHz*4.08*t+1.1)*.10 + std::sin(2*kPi*bodyHz*5.4*t+.3)*.05) * std::exp(-t/.72);
                value += white * std::exp(-t/.002) * .08;
                break;
            }
            case 10: // reverse cymbal swell
            case 11: { // rising whoosh
                const double rise = std::pow(std::clamp(progress, 0.0, 1.0), kind == 10 ? 1.8 : 1.45);
                const double env = (kind == 10) ? rise : rise * (.55 + .45*std::sin(2*kPi*(80+120*t)*t));
                value = highNoise * env * .72;
                break;
            }
            case 12: { // quick snare/hat roll pulses
                const double pulseRate = (padIndex == 11 && kitId == 2) ? 13.0 : 9.0;
                const double pulse = std::pow(std::max(0.0, std::sin(2*kPi*pulseRate*t)), 8.0);
                value = (highNoise * .75 + std::sin(2*kPi*bodyHz*t)*.18) * pulse * (.35 + .65*progress);
                break;
            }
            case 13: { // 808/sub drop
                const double phase = 2.0*kPi*(fEnd*t + (fStart-fEnd)*.23*(1.0-std::exp(-t/.23)));
                const double env = std::exp(-t/decay);
                value = (std::sin(phase) + .24*std::sin(phase*2.0) + .08*std::sin(phase*3.01)) * env;
                if (kitId == 2 && padIndex < 2) value = std::tanh(value*2.0) * env;
                break;
            }
            case 14: { // cowbell
                value = (std::sin(2*kPi*540*t) + .8*std::sin(2*kPi*845*t) + .3*std::sin(2*kPi*1210*t)) * std::exp(-t/.22) * .43;
                value += white * std::exp(-t/.004) * .15;
                break;
            }
            case 15: { // rapid hat roll
                const double pulse = std::pow(std::max(0.0, std::sin(2*kPi*19*t)), 12.0);
                value = highNoise * pulse * (.45 + .45*progress);
                break;
            }
            case 16: { // descending laser effect
                const double phase = 2*kPi*(fEnd*t + (fStart-fEnd)*.085*(1.0-std::exp(-t/.085)));
                value = (std::sin(phase)+.25*std::sin(phase*2.4))*std::exp(-t/.16);
                value += white*std::exp(-t/.006)*.22;
                break;
            }
            case 17: { // short trap percussion fill
                const double pulse = std::pow(std::max(0.0, std::sin(2*kPi*7.0*t)), 10.0);
                value = (highNoise*.82 + std::sin(2*kPi*(170.0-70.0*progress)*t)*.25) * pulse * (.40+.55*progress);
                break;
            }
            case 18: { // cinematic boom with a long sub body and a crisp front edge
                const double phase = 2.0*kPi*(fEnd*t + (fStart-fEnd)*.19*(1.0-std::exp(-t/.19)));
                const double env = std::exp(-t/decay);
                value = (std::sin(phase) + .28*std::sin(phase*1.51) + .10*std::sin(phase*2.04)) * env;
                value += white*std::exp(-t/.014)*snap;
                break;
            }
            case 19: { // wide snare with hall-like noisy tail
                const double tail = std::exp(-t/1.18);
                value = highNoise*std::exp(-t/.014)*.94 + lowNoise*tail*.52;
                value += std::sin(2*kPi*bodyHz*t)*std::exp(-t/.48)*.28;
                value += std::sin(2*kPi*(bodyHz*1.73)*t+.3)*std::exp(-t/.31)*.12;
                break;
            }
            case 20: { // layered arena clap with several reflections
                const double starts[6] = {0.0, .035, .082, .155, .255, .42};
                const double decays[6] = {.020, .042, .075, .16, .28, .62};
                const double gains[6] = {1.0, .72, .52, .38, .24, .12};
                double env = 0.0;
                for (int layer=0; layer<6; ++layer) if (t >= starts[layer]) env += gains[layer]*std::exp(-(t-starts[layer])/decays[layer]);
                value = highNoise*env*.68 + lowNoise*std::exp(-t/.9)*.15;
                break;
            }
            case 21: { // distant thunder: filtered rumble and slowly shifting low tones
                const double rumble = std::sin(2*kPi*(34.0 + 11.0*std::sin(2*kPi*.19*t))*t);
                value = lowNoise*std::exp(-t/2.75)*.72 + rumble*std::exp(-t/2.15)*.28;
                value += std::sin(2*kPi*48.0*t + .7*std::sin(2*kPi*.31*t))*std::exp(-t/3.4)*.18;
                break;
            }
            case 22: { // long rising tonal/noise riser
                const double rise = std::pow(std::clamp(progress, 0.0, 1.0), 1.7);
                const double sweepHz = 110.0 + 1250.0*progress*progress;
                value = highNoise*rise*.47 + std::sin(2*kPi*sweepHz*t)*rise*.20;
                value += std::sin(2*kPi*(bodyHz*.5)*t)*rise*.10;
                break;
            }
            case 23: { // reverse impact, swelling from silence into a wide hit
                const double rise = std::pow(std::clamp(progress, 0.0, 1.0), 2.5);
                const double phase = 2*kPi*(fEnd*t + (fStart-fEnd)*.11*(1.0-std::exp(-t/.11)));
                value = (highNoise*.52 + std::sin(phase)*.42)*rise;
                value += std::sin(2*kPi*bodyHz*t)*rise*.12;
                break;
            }
            case 24: { // warm sustained chord and air texture
                const double swell = std::pow(std::clamp(progress, 0.0, 1.0), 1.35) * (1.0-.18*progress);
                const double chord = std::sin(2*kPi*261.63*t) + .78*std::sin(2*kPi*329.63*t+.2)
                    + .62*std::sin(2*kPi*392.0*t+.5) + .34*std::sin(2*kPi*523.25*t+.8);
                value = chord*.16*swell + lowNoise*.20*swell;
                break;
            }
            case 25: { // taiko-like impact, deep body and wooden transient
                const double phase = 2*kPi*(fEnd*t + (fStart-fEnd)*.14*(1.0-std::exp(-t/.14)));
                value = std::sin(phase)*std::exp(-t/decay)*.72;
                value += std::sin(2*kPi*(bodyHz > 200.0 ? 118.0 : 76.0)*t)*std::exp(-t/.72)*.24;
                value += white*std::exp(-t/.008)*snap;
                break;
            }
            case 26: { // long shimmer with inharmonic bell partials
                const double partials = .38*std::sin(2*kPi*bodyHz*t)
                    + .24*std::sin(2*kPi*bodyHz*2.71*t+.3)
                    + .15*std::sin(2*kPi*bodyHz*4.13*t+.7)
                    + .09*std::sin(2*kPi*bodyHz*5.82*t+1.1)
                    + .05*std::sin(2*kPi*bodyHz*8.17*t+.4);
                value = partials*std::exp(-t/2.45) + white*std::exp(-t/.003)*.045;
                break;
            }
            case 27: { // fallback eagle-like cry; replaced by an authentic call recording when available
                const double sweep = 920.0 - 370.0*std::sin(2*kPi*.43*t) - 190.0*progress;
                const double vibrato = 1.0 + .035*std::sin(2*kPi*7.2*t);
                const double envelope = std::pow(std::max(0.0, std::sin(kPi*progress)), .72);
                value = (std::sin(2*kPi*sweep*vibrato*t) + .30*std::sin(2*kPi*sweep*2.03*t+.4)
                    + .12*std::sin(2*kPi*sweep*3.07*t+.8))*envelope*.48;
                value += highNoise*envelope*.08;
                break;
            }
            case 28: { // wide, long-tail crash wash
                const double env = std::exp(-t/2.05);
                const double metallic = std::sin(2*kPi*5100*t) + .72*std::sin(2*kPi*7300*t+.2)
                    + .51*std::sin(2*kPi*9100*t+.7) + .28*std::sin(2*kPi*11700*t);
                value = (highNoise*.72 + metallic*.24)*env;
                value += white*std::exp(-t/.002)*.16;
                break;
            }
            case 29: { // spacious build roll with accelerating pulses and low tom layer
                const double rate = 3.0 + 13.0*progress;
                const double pulse = std::pow(std::max(0.0, std::sin(2*kPi*rate*t)), 5.0);
                value = (highNoise*.65 + std::sin(2*kPi*(150.0-72.0*progress)*t)*.34)*pulse*(.15+.85*progress);
                break;
            }
        }
        sample.samples[i] = static_cast<float>(value);
    }

    // Small room reflections on worship snare/clap/toms and trap snare/clap.
    if ((kitId == 1 && (padIndex == 2 || padIndex == 3 || padIndex == 4 || padIndex == 5 || padIndex == 15)) ||
        (kitId == 2 && (padIndex == 3 || padIndex == 4))) {
        const size_t taps[] = {static_cast<size_t>(sampleRate*.031), static_cast<size_t>(sampleRate*.053), static_cast<size_t>(sampleRate*.091)};
        const float gains[] = {.17f, .10f, .055f};
        for (int tap=0; tap<3; ++tap) {
            for (size_t i=taps[tap]; i<frames; ++i) sample.samples[i] += sample.samples[i-taps[tap]] * gains[tap];
        }
    }
    if (kitId == 4 && (padIndex == 2 || padIndex == 3 || padIndex == 4 || padIndex == 8 || padIndex == 9 || padIndex == 15)) {
        const size_t taps[] = {static_cast<size_t>(sampleRate*.024), static_cast<size_t>(sampleRate*.047), static_cast<size_t>(sampleRate*.083)};
        const float gains[] = {.12f, .075f, .035f};
        for (int tap=0; tap<3; ++tap) {
            for (size_t i=taps[tap]; i<frames; ++i) sample.samples[i] += sample.samples[i-taps[tap]] * gains[tap];
        }
    }
    if (kitId == 3) {
        // A multi-tap feedback network gives this kit longer, audible hall/plate-style tails.
        const double delaySeconds[] = {.037, .061, .089, .131, .173, .241, .317, .421, .557, .739};
        const float gains[] = {.25f, .22f, .19f, .16f, .135f, .115f, .095f, .078f, .060f, .045f};
        for (int tap=0; tap<10; ++tap) {
            const size_t delayFrames = std::max<size_t>(1, static_cast<size_t>(sampleRate*delaySeconds[tap]));
            for (size_t i=delayFrames; i<frames; ++i) sample.samples[i] += sample.samples[i-delayFrames]*gains[tap];
        }
    }

    float peak = 0.0f;
    for (float value : sample.samples) peak = std::max(peak, std::abs(value));
    if (peak > .0001f) {
        const float gain = .86f / peak;
        for (float& value : sample.samples) value *= gain;
    }
    sample.valid = true;
    return sample;
}
} // namespace

AudioEngine::AudioEngine() {
    mLayerVolumes[0].store(0.85f);
    mLayerAppliedVolumes[0] = 0.85f;
    for (int layer = 1; layer < NUM_LAYERS; ++layer) {
        mLayerVolumes[layer].store(0.0f);
        mLayerAppliedVolumes[layer] = 0.0f;
    }
    for (int layer = 0; layer < NUM_LAYERS; ++layer) {
        mLayerPans[layer].store(0.5f);
        mLayerMuted[layer].store(false);
        mLayerSolo[layer].store(false);
        mLayerOctaveShifts[layer].store(0);
        mLayerLastNotes[layer].fill(-1);
    }
    for (int i = 0; i < NUM_PADS; ++i) {
        mPadVolumes[i].store(0.85f);
        mPadPlaybackModes[i].store(0);
        mPadTrimStarts[i].store(0.0f);
        mPadTrimEnds[i].store(1.0f);
        mPadNormalize[i].store(false);
        mPadNormalizeGains[i].store(1.0f);
        mPadAftertouchValues[i].store(0, std::memory_order_relaxed);
    }
}

AudioEngine::AudioMutationGuard::AudioMutationGuard(AudioEngine& engine)
    : engine_(engine) {
    engine_.beginAudioMutation();
}

AudioEngine::AudioMutationGuard::~AudioMutationGuard() {
    engine_.endAudioMutation();
}

void AudioEngine::beginAudioMutation() {
    // Only control threads enter this gate. The Oboe callback never waits:
    // it observes the request, outputs silence for that block, and returns.
    mAudioMutationMutex.lock();
    mAudioMutationRequested.store(true, std::memory_order_release);
    while (mAudioCallbackActive.load(std::memory_order_acquire)) {
        std::this_thread::yield();
    }
}

void AudioEngine::endAudioMutation() {
    mAudioMutationRequested.store(false, std::memory_order_release);
    mAudioMutationMutex.unlock();
}

bool AudioEngine::enqueueAudioCommand(const AudioCommand& command, bool emergencyOnFull) {
    if (mAudioCommandQueue.tryPush(command)) return true;
    mDroppedAudioCommands.fetch_add(1, std::memory_order_relaxed);
    if (emergencyOnFull) {
        // A lost Note Off must never leave a held synth/pad voice stuck.
        mEmergencyAllNotesOff.store(true, std::memory_order_release);
    }
    return false;
}

AudioEngine::~AudioEngine() {
    stop();
    stopRecording();
    AudioMutationGuard mutation(*this);
    std::lock_guard<std::mutex> lock(mSynthMutex);
    closeLayerSynthsLocked();
    closePadSynthsLocked();
    if (mTsf) {
        tsf_close(mTsf);
        mTsf = nullptr;
    }
}

void AudioEngine::closeLayerSynthsLocked() {
    for (auto& synth : mLayerTsfs) {
        if (synth) {
            tsf_close(synth);
            synth = nullptr;
        }
    }
}

void AudioEngine::rebuildLayerSynthsLocked() {
    closeLayerSynthsLocked();
    if (!mTsf) return;
    for (int layer = 0; layer < NUM_LAYERS; ++layer) {
        tsf* synth = tsf_copy(mTsf);
        if (!synth) {
            LOGE("Could not allocate independent SoundFont synth for layer %d", layer);
            continue;
        }
        tsf_set_output(synth, TSF_STEREO_INTERLEAVED,
                       mSampleRate > 0 ? mSampleRate : 48000, 0.0f);
        mLayerTsfs[layer] = synth;
    }
}

void AudioEngine::closePadSynthsLocked() {
    for (auto& synth : mPadTsfs) {
        if (synth) {
            tsf_close(synth);
            synth = nullptr;
        }
    }
}

void AudioEngine::rebuildPadSynthsLocked() {
    closePadSynthsLocked();
    if (!mTsf) return;
    const int channel = mPadMidiChannel.load(std::memory_order_relaxed);
    for (int pad = 0; pad < NUM_PADS; ++pad) {
        tsf* synth = tsf_copy(mTsf);
        if (!synth) {
            LOGE("Could not allocate independent SoundFont synth for pad %d", pad);
            continue;
        }
        tsf_set_output(synth, TSF_STEREO_INTERLEAVED,
                       mSampleRate > 0 ? mSampleRate : 48000, 0.0f);
        applyPadDrumProgramLocked(synth, channel);
        mPadTsfs[pad] = synth;
    }
}

void AudioEngine::setPreferredOutputDeviceId(int32_t deviceId) {
    mPreferredOutputDeviceId.store(deviceId, std::memory_order_release);
}

bool AudioEngine::start() {
    std::lock_guard<std::mutex> lock(mStreamMutex);
    if (mIsRunning.load() && mStream) {
        return true;
    }

    const int32_t preferredDeviceId = mPreferredOutputDeviceId.load(std::memory_order_acquire);
    oboe::AudioStreamBuilder builder;
    builder.setDirection(oboe::Direction::Output)
        ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
        ->setUsage(oboe::Usage::Media)
        ->setContentType(oboe::ContentType::Music)
        ->setSharingMode(oboe::SharingMode::Exclusive)
        ->setFormat(oboe::AudioFormat::Float)
        ->setChannelCount(oboe::ChannelCount::Stereo)
        ->setSampleRateConversionQuality(oboe::SampleRateConversionQuality::Medium)
        ->setDataCallback(this)
        ->setErrorCallback(this);
    if (preferredDeviceId >= 0) builder.setDeviceId(preferredDeviceId);

    oboe::Result result = builder.openStream(mStream);
    if (result != oboe::Result::OK || !mStream) {
        LOGE("Exclusive low-latency stream failed (%s), retrying Shared mode...",
             oboe::convertToText(result));
        oboe::AudioStreamBuilder fallbackBuilder;
        fallbackBuilder.setDirection(oboe::Direction::Output)
            ->setPerformanceMode(oboe::PerformanceMode::LowLatency)
            ->setUsage(oboe::Usage::Media)
            ->setContentType(oboe::ContentType::Music)
            ->setSharingMode(oboe::SharingMode::Shared)
            ->setFormat(oboe::AudioFormat::Float)
            ->setChannelCount(oboe::ChannelCount::Stereo)
            ->setDataCallback(this)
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
    }

    mSampleRate = mStream->getSampleRate();
    mChannelCount = mStream->getChannelCount();

    // Pre-allocate each insert bus outside the real-time callback.
    const size_t scratchFrames = static_cast<size_t>(std::max(1024, mStream->getBufferCapacityInFrames()));
    const size_t delayFrames = static_cast<size_t>(std::max(16, mSampleRate * 95 / 100));
    const size_t reverbLineFrames = static_cast<size_t>(std::max(16, mSampleRate * 30 / 100));
    const size_t layerChorusBufferFrames = static_cast<size_t>(std::max(16, mSampleRate / 20));
    const auto initializeInsertFx = [&](LayerFxState& fx) {
        fx.delayBuffer.assign(delayFrames * 2u, 0.0f);
        fx.reverbBuffer.assign(reverbLineFrames * 2u * 4u, 0.0f);
        fx.chorusBuffer.assign(layerChorusBufferFrames * 2u, 0.0f);
        fx.delayWriteFrame = 0;
        fx.reverbWriteFrame = 0;
        fx.chorusWriteFrame = 0;
        fx.chorusPhase = 0.0;
        fx.reverbFilterState = {};
        fx.eqLowState = {};
        fx.eqUpperState = {};
        fx.eqLowGainCurrent = 1.0f;
        fx.eqMidGainCurrent = 1.0f;
        fx.eqHighGainCurrent = 1.0f;
    };
    for (int layer = 0; layer < NUM_LAYERS; ++layer) {
        mLayerRenderBuffers[layer].assign(scratchFrames * 2u, 0.0f);
        initializeInsertFx(mLayerFx[layer]);
    }
    for (int pad = 0; pad < NUM_PADS; ++pad) {
        mPadRenderBuffers[pad].assign(scratchFrames * 2u, 0.0f);
        initializeInsertFx(mPadFx[pad]);
    }

    // Two bursts are Oboe's usual low-latency starting point. The previous
    // default buffer could be several bursts larger and make live MIDI feel soft.
    // Oboe clamps this request to the stream's supported capacity on each device.
    const int32_t framesPerBurst = std::max(1, mStream->getFramesPerBurst());
    const int32_t requestedBufferFrames = framesPerBurst * 2;
    (void)mStream->setBufferSizeInFrames(requestedBufferFrames);
    LOGI("Low-latency buffer: requested=%d actual=%d capacity=%d bursts=%d",
         requestedBufferFrames,
         mStream->getBufferSizeInFrames(),
         mStream->getBufferCapacityInFrames(),
         framesPerBurst);
    const size_t effectBufferFrames = static_cast<size_t>(std::max(1, mSampleRate * 2));
    mDelayBuffer.assign(effectBufferFrames * 2, 0.0f);
    mReverbBuffers.assign(effectBufferFrames * 2 * 4, 0.0f);
    const size_t chorusFrames = static_cast<size_t>(std::max(8, mSampleRate / 12));
    mChorusBuffer.assign(chorusFrames * 2, 0.0f);
    mDelayWriteFrame = 0;
    mReverbWriteFrame = 0;
    mChorusWriteFrame = 0;
    mChorusPhase = 0.0;
    mReverbFilterState = {};

    {
        std::lock_guard<std::mutex> synthLock(mSynthMutex);
        if (mTsf) tsf_set_output(mTsf, TSF_STEREO_INTERLEAVED, mSampleRate, 0.0f);
        for (auto* synth : mLayerTsfs) {
            if (synth) tsf_set_output(synth, TSF_STEREO_INTERLEAVED, mSampleRate, 0.0f);
        }
    }

    result = mStream->requestStart();
    if (result != oboe::Result::OK) {
        LOGE("Failed to start Oboe stream: %s", oboe::convertToText(result));
        mStream->close();
        mStream.reset();
        return false;
    }

    mIsRunning.store(true);
    LOGI("Oboe audio stream started: sampleRate=%d, channels=%d, framesPerBurst=%d",
         mSampleRate, mChannelCount, mStream->getFramesPerBurst());
    return true;
}

void AudioEngine::stop() {
    std::lock_guard<std::mutex> lock(mStreamMutex);
    mIsRunning.store(false);
    if (mStream) {
        mStream->stop();
        mStream->close();
        mStream.reset();
    }
}

bool AudioEngine::loadSoundFontFromPath(const std::string& path) {
    tsf* loaded = tsf_load_filename(path.c_str());
    if (!loaded) {
        LOGE("Failed to load SoundFont from path: %s", path.c_str());
        return false;
    }

    tsf_set_output(loaded, TSF_STEREO_INTERLEAVED, mSampleRate > 0 ? mSampleRate : 48000, 0.0f);

    AudioMutationGuard mutation(*this);
    std::lock_guard<std::mutex> lock(mSynthMutex);
    closeLayerSynthsLocked();
    closePadSynthsLocked();
    if (mTsf) tsf_close(mTsf);
    mTsf = loaded;
    rebuildLayerSynthsLocked();
    mCurrentPresetIndex = 0;
    const int presetCount = tsf_get_presetcount(mTsf);
    if (presetCount > 0) {
        for (int channel = 0; channel < 16; ++channel) {
            tsf_channel_set_presetindex(mTsf, channel, 0);
        }
        applyPerformanceLayerPresetsLocked();
    }
    if (presetCount > 0) applyPadDrumProgramLocked(mPadMidiChannel.load());
    rebuildPadSynthsLocked();
    LOGI("SoundFont loaded (%d presets) from %s", presetCount, path.c_str());
    return true;
}

bool AudioEngine::loadSoundFontFromBytes(const uint8_t* data, size_t size) {
    if (!data || size == 0) return false;
    tsf* loaded = tsf_load_memory(data, static_cast<int>(size));
    if (!loaded) {
        LOGE("Failed to load SoundFont from memory (%zu bytes)", size);
        return false;
    }

    tsf_set_output(loaded, TSF_STEREO_INTERLEAVED, mSampleRate > 0 ? mSampleRate : 48000, 0.0f);

    AudioMutationGuard mutation(*this);
    std::lock_guard<std::mutex> lock(mSynthMutex);
    closeLayerSynthsLocked();
    closePadSynthsLocked();
    if (mTsf) tsf_close(mTsf);
    mTsf = loaded;
    rebuildLayerSynthsLocked();
    mCurrentPresetIndex = 0;
    const int presetCount = tsf_get_presetcount(mTsf);
    if (presetCount > 0) {
        for (int channel = 0; channel < 16; ++channel) {
            tsf_channel_set_presetindex(mTsf, channel, 0);
        }
        applyPerformanceLayerPresetsLocked();
    }
    if (presetCount > 0) applyPadDrumProgramLocked(mPadMidiChannel.load());
    rebuildPadSynthsLocked();
    LOGI("SoundFont loaded from memory (%d presets)", presetCount);
    return true;
}

int AudioEngine::getPresetCount() const {
    AudioMutationGuard mutation(*const_cast<AudioEngine*>(this));
    std::lock_guard<std::mutex> lock(const_cast<std::mutex&>(mSynthMutex));
    return mTsf ? tsf_get_presetcount(mTsf) : 0;
}

std::string AudioEngine::getPresetName(int index) const {
    AudioMutationGuard mutation(*const_cast<AudioEngine*>(this));
    std::lock_guard<std::mutex> lock(const_cast<std::mutex&>(mSynthMutex));
    if (!mTsf || index < 0 || index >= tsf_get_presetcount(mTsf)) {
        return "";
    }
    const char* name = tsf_get_presetname(mTsf, index);
    return name ? std::string(name) : "";
}

void AudioEngine::selectPreset(int index) {
    AudioMutationGuard mutation(*this);
    std::lock_guard<std::mutex> lock(mSynthMutex);
    if (!mTsf) return;
    int count = tsf_get_presetcount(mTsf);
    if (index >= 0 && index < count) {
        mCurrentPresetIndex = index;
        tsf_note_off_all(mTsf);
        for (auto* synth : mLayerTsfs) if (synth) tsf_note_off_all(synth);
        for (int channel = 0; channel < 16; ++channel) {
            tsf_channel_set_presetindex(mTsf, channel, index);
        }
        applyPerformanceLayerPresetsLocked();
        applyPadDrumProgramLocked(mPadMidiChannel.load());
        rebuildPadSynthsLocked();
    }
}

void AudioEngine::applyPerformanceLayerPresetsLocked() {
    if (!mTsf) return;

    // Every layer uses an independent TinySoundFont playback instance.
    // tsf_copy shares the SF2 sample data but isolates voices and channel state.
    for (int layer = 0; layer < NUM_LAYERS; ++layer) {
        tsf* synth = mLayerTsfs[layer];
        if (!synth) continue;
        const int program = mLayerPrograms[layer];
        if (layer == 0 && program < 0) {
            tsf_channel_set_presetindex(synth, 0, mCurrentPresetIndex);
        } else if (!tsf_channel_set_presetnumber(synth, 0, program, 0)) {
            tsf_channel_set_presetindex(synth, 0, mCurrentPresetIndex);
        }
        const float volume = effectiveLayerVolume(layer);
        const float pan = std::clamp(mLayerPans[layer].load(), 0.0f, 1.0f);
        tsf_channel_set_volume(synth, 0, volume);
        tsf_channel_set_pan(synth, 0, pan);
        tsf_channel_set_pitchrange(synth, 0, 2.0f); // Standard ±2-semitone physical pitch-wheel range.
        mLayerAppliedVolumes[layer] = volume;
        mLayerAppliedPans[layer] = pan;
    }
}

void AudioEngine::applyPadDrumProgramLocked(tsf* synth, int channel) {
    if (!synth || channel < 0 || channel > 15) return;
    // General MIDI percussion bank 128: the kit program is selected by genre.
    int drumProgram = 0;
    switch (mCurrentBuiltinKit.load()) {
        case 7: drumProgram = 32; break; // Jazz
        case 8: drumProgram = 40; break; // Brush
        case 9: drumProgram = 8; break;  // Room
        case 10: drumProgram = 16; break; // Power
        case 11: drumProgram = 24; break; // Electronic
        case 12: drumProgram = 25; break; // 808/909
        case 13: drumProgram = 26; break; // Dance
        case 14: drumProgram = 48; break; // Orchestral
        case 15: drumProgram = 56; break; // SFX
        case 16: drumProgram = 0; break;  // GM standard map remapped to Latin percussion notes below
        case 17: drumProgram = 1; break;  // Standard 2
        default: drumProgram = 0; break;
    }
    if (!tsf_channel_set_presetnumber(synth, channel, drumProgram, 1)) {
        tsf_channel_set_presetindex(synth, channel, mCurrentPresetIndex);
    }
}

void AudioEngine::applyPadDrumProgramLocked(int channel) {
    applyPadDrumProgramLocked(mTsf, channel);
}

void AudioEngine::setPadMidiConfig(int channel, int baseNote) {
    const int safeChannel = std::clamp(channel, 0, 15);
    const int safeBase = std::clamp(baseNote, 0, 112);
    AudioMutationGuard mutation(*this);
    const int previousChannel = mPadMidiChannel.exchange(safeChannel);
    mPadBaseNote.store(safeBase);
    std::lock_guard<std::mutex> lock(mSynthMutex);
    if (mTsf && previousChannel != safeChannel) {
        tsf_channel_set_presetindex(mTsf, previousChannel, mCurrentPresetIndex);
    }
    if (mTsf) applyPadDrumProgramLocked(safeChannel);
    for (auto* synth : mPadTsfs) {
        if (!synth) continue;
        if (previousChannel != safeChannel) {
            tsf_channel_set_presetindex(synth, previousChannel, mCurrentPresetIndex);
        }
        applyPadDrumProgramLocked(synth, safeChannel);
    }
}

bool AudioEngine::loadPadWavFromPath(int padIndex, const std::string& path) {
    if (padIndex < 0 || padIndex >= NUM_PADS) return false;
    uint32_t targetRate = static_cast<uint32_t>(mSampleRate > 0 ? mSampleRate : 48000);
    WavSampleBuffer wav = WavLoader::loadFromFile(path, targetRate);
    if (!wav.valid) return false;

    float peak = 0.0f;
    for (float value : wav.samples) peak = std::max(peak, std::abs(value));
    const float normalizationGain = peak > 0.0001f ? std::min(4.0f, 0.92f / peak) : 1.0f;
    AudioMutationGuard mutation(*this);
    std::lock_guard<std::mutex> lock(mPadMutex);
    mPadSamples[padIndex] = std::move(wav);
    mPadNormalizeGains[padIndex].store(normalizationGain);
    return true;
}

bool AudioEngine::loadPadWavFromBytes(int padIndex, const uint8_t* data, size_t size) {
    if (padIndex < 0 || padIndex >= NUM_PADS) return false;
    uint32_t targetRate = static_cast<uint32_t>(mSampleRate > 0 ? mSampleRate : 48000);
    WavSampleBuffer wav = WavLoader::loadFromBytes(data, size, targetRate);
    if (!wav.valid) return false;

    float peak = 0.0f;
    for (float value : wav.samples) peak = std::max(peak, std::abs(value));
    const float normalizationGain = peak > 0.0001f ? std::min(4.0f, 0.92f / peak) : 1.0f;
    AudioMutationGuard mutation(*this);
    std::lock_guard<std::mutex> lock(mPadMutex);
    mPadSamples[padIndex] = std::move(wav);
    mPadNormalizeGains[padIndex].store(normalizationGain);
    return true;
}

bool AudioEngine::loadBuiltinPadKit(int kitId) {
    if (kitId < 0 || kitId > 17) return false;
    const uint32_t targetRate = static_cast<uint32_t>(mSampleRate > 0 ? mSampleRate : 48000);
    std::array<WavSampleBuffer, NUM_PADS> samples{};
    if (kitId == 5) {
        for (int pad = 0; pad < NUM_PADS; ++pad) samples[pad] = synthesizeAmbientPad(pad, targetRate);
    } else if (kitId >= 1 && kitId <= 6) {
        for (int pad = 0; pad < NUM_PADS; ++pad) {
            samples[pad] = synthesizeFactoryPad(kitId, pad, targetRate);
            if (!samples[pad].valid) return false;
        }
    }
    {
        AudioMutationGuard mutation(*this);
        std::lock_guard<std::mutex> lock(mPadMutex);
        mPadSamples = std::move(samples);
        for (int pad = 0; pad < NUM_PADS; ++pad) {
            float peak = 0.0f;
            for (float value : mPadSamples[pad].samples) peak = std::max(peak, std::abs(value));
            mPadNormalizeGains[pad].store(peak > 0.0001f ? std::min(4.0f, 0.92f / peak) : 1.0f);
        }
        mCurrentBuiltinKit.store(kitId);
        for (auto& voice : mPadVoices) {
            voice.active = false;
            voice.frameCursor = 0;
        }
    }
    // GM-backed kits fall through to the selected SoundFont percussion bank until
    // their genre-specific WAV samples are loaded by the Android layer.
    {
        AudioMutationGuard mutation(*this);
        std::lock_guard<std::mutex> synthLock(mSynthMutex);
        const int channel = mPadMidiChannel.load();
        if (mTsf) applyPadDrumProgramLocked(channel);
        for (auto* synth : mPadTsfs) {
            if (synth) applyPadDrumProgramLocked(synth, channel);
        }
    }
    LOGI("Built-in pad kit %d loaded", kitId);
    return true;
}

void AudioEngine::setPadVolume(int padIndex, float volume) {
    if (padIndex >= 0 && padIndex < NUM_PADS) {
        mPadVolumes[padIndex].store(std::clamp(volume, 0.0f, 1.5f));
    }
}

float AudioEngine::getPadVolume(int padIndex) const {
    if (padIndex >= 0 && padIndex < NUM_PADS) {
        return mPadVolumes[padIndex].load();
    }
    return 0.0f;
}

void AudioEngine::setPadPlaybackMode(int padIndex, int mode) {
    if (padIndex < 0 || padIndex >= NUM_PADS) return;
    mPadPlaybackModes[padIndex].store(std::clamp(mode, 0, 2));
}

void AudioEngine::setPadTrim(int padIndex, float start, float end) {
    if (padIndex < 0 || padIndex >= NUM_PADS) return;
    const float safeStart = std::clamp(start, 0.0f, 0.94f);
    const float safeEnd = std::clamp(end, safeStart + 0.05f, 1.0f);
    mPadTrimStarts[padIndex].store(safeStart);
    mPadTrimEnds[padIndex].store(safeEnd);
}

void AudioEngine::setPadNormalize(int padIndex, bool enabled) {
    if (padIndex < 0 || padIndex >= NUM_PADS) return;
    mPadNormalize[padIndex].store(enabled);
}

void AudioEngine::setMasterVolume(float volume) {
    mMasterVolume.store(std::clamp(volume, 0.0f, 1.5f));
}

float AudioEngine::effectiveLayerVolume(int layerIndex) const {
    if (layerIndex < 0 || layerIndex >= NUM_LAYERS) return 0.0f;
    bool anySolo = false;
    for (int layer = 0; layer < NUM_LAYERS; ++layer) anySolo = anySolo || mLayerSolo[layer].load(std::memory_order_relaxed);
    const bool muted = mLayerMuted[layerIndex].load(std::memory_order_relaxed);
    const bool solo = mLayerSolo[layerIndex].load(std::memory_order_relaxed);
    if (muted || (anySolo && !solo)) return 0.0f;
    return std::clamp(mLayerVolumes[layerIndex].load(std::memory_order_relaxed), 0.0f, 1.0f);
}

void AudioEngine::setLayerVolume(int layerIndex, float volume) {
    if (layerIndex < 0 || layerIndex >= NUM_LAYERS) return;
    mLayerVolumes[layerIndex].store(std::clamp(volume, 0.0f, 1.0f), std::memory_order_release);
}

void AudioEngine::setLayerPan(int layerIndex, float pan) {
    if (layerIndex < 0 || layerIndex >= NUM_LAYERS) return;
    mLayerPans[layerIndex].store(std::clamp(pan, 0.0f, 1.0f), std::memory_order_release);
}

void AudioEngine::setLayerMute(int layerIndex, bool muted) {
    if (layerIndex < 0 || layerIndex >= NUM_LAYERS) return;
    mLayerMuted[layerIndex].store(muted, std::memory_order_release);
}

void AudioEngine::setLayerSolo(int layerIndex, bool solo) {
    if (layerIndex < 0 || layerIndex >= NUM_LAYERS) return;
    mLayerSolo[layerIndex].store(solo, std::memory_order_release);
}

void AudioEngine::setLayerEffects(int layerIndex, float delayMix, float delayFeedback, int delayTimeMs,
                                  float reverbMix, float reverbSize, float reverbDamping,
                                  float chorusMix, float chorusRate, float drive, float stereoWidth,
                                  float eqLowDb, float eqMidDb, float eqHighDb) {
    if (layerIndex < 0 || layerIndex >= NUM_LAYERS) return;
    auto& fx = mLayerFx[layerIndex];
    fx.delayMix.store(std::clamp(delayMix, 0.0f, 0.75f), std::memory_order_relaxed);
    fx.delayFeedback.store(std::clamp(delayFeedback, 0.0f, 0.82f), std::memory_order_relaxed);
    fx.delayTimeMs.store(std::clamp(delayTimeMs, 80, 900), std::memory_order_relaxed);
    fx.reverbMix.store(std::clamp(reverbMix, 0.0f, 0.65f), std::memory_order_relaxed);
    fx.reverbSize.store(std::clamp(reverbSize, 0.0f, 1.0f), std::memory_order_relaxed);
    fx.reverbDamping.store(std::clamp(reverbDamping, 0.0f, 1.0f), std::memory_order_relaxed);
    fx.chorusMix.store(std::clamp(chorusMix, 0.0f, 0.5f), std::memory_order_relaxed);
    fx.chorusRate.store(std::clamp(chorusRate, 0.10f, 2.50f), std::memory_order_relaxed);
    fx.drive.store(std::clamp(drive, 0.0f, 0.75f), std::memory_order_relaxed);
    fx.stereoWidth.store(std::clamp(stereoWidth, 0.65f, 1.35f), std::memory_order_relaxed);
    fx.eqLowDb.store(std::clamp(eqLowDb, -9.0f, 9.0f), std::memory_order_relaxed);
    fx.eqMidDb.store(std::clamp(eqMidDb, -9.0f, 9.0f), std::memory_order_relaxed);
    fx.eqHighDb.store(std::clamp(eqHighDb, -9.0f, 9.0f), std::memory_order_relaxed);
}

void AudioEngine::setPadEffects(int padIndex, float delayMix, float delayFeedback, int delayTimeMs,
                                float reverbMix, float reverbSize, float reverbDamping,
                                float chorusMix, float chorusRate, float drive, float stereoWidth,
                                float eqLowDb, float eqMidDb, float eqHighDb) {
    if (padIndex < 0 || padIndex >= NUM_PADS) return;
    auto& fx = mPadFx[padIndex];
    fx.delayMix.store(std::clamp(delayMix, 0.0f, 0.75f), std::memory_order_relaxed);
    fx.delayFeedback.store(std::clamp(delayFeedback, 0.0f, 0.82f), std::memory_order_relaxed);
    fx.delayTimeMs.store(std::clamp(delayTimeMs, 80, 900), std::memory_order_relaxed);
    fx.reverbMix.store(std::clamp(reverbMix, 0.0f, 0.65f), std::memory_order_relaxed);
    fx.reverbSize.store(std::clamp(reverbSize, 0.0f, 1.0f), std::memory_order_relaxed);
    fx.reverbDamping.store(std::clamp(reverbDamping, 0.0f, 1.0f), std::memory_order_relaxed);
    fx.chorusMix.store(std::clamp(chorusMix, 0.0f, 0.5f), std::memory_order_relaxed);
    fx.chorusRate.store(std::clamp(chorusRate, 0.10f, 2.50f), std::memory_order_relaxed);
    fx.drive.store(std::clamp(drive, 0.0f, 0.75f), std::memory_order_relaxed);
    fx.stereoWidth.store(std::clamp(stereoWidth, 0.65f, 1.35f), std::memory_order_relaxed);
    fx.eqLowDb.store(std::clamp(eqLowDb, -9.0f, 9.0f), std::memory_order_relaxed);
    fx.eqMidDb.store(std::clamp(eqMidDb, -9.0f, 9.0f), std::memory_order_relaxed);
    fx.eqHighDb.store(std::clamp(eqHighDb, -9.0f, 9.0f), std::memory_order_relaxed);
}

bool AudioEngine::setLayerProgram(int layerIndex, int programNumber) {
    if (layerIndex < 0 || layerIndex >= NUM_LAYERS || programNumber < -1 || programNumber > 127) return false;
    if (programNumber == -1 && layerIndex != 0) return false;
    AudioMutationGuard mutation(*this);
    std::lock_guard<std::mutex> lock(mSynthMutex);
    tsf* synth = mLayerTsfs[layerIndex];
    if (synth) {
        const bool ok = (layerIndex == 0 && programNumber == -1)
            ? (tsf_channel_set_presetindex(synth, 0, mCurrentPresetIndex) != 0)
            : (tsf_channel_set_presetnumber(synth, 0, programNumber, 0) != 0);
        if (!ok) return false;
        tsf_channel_set_volume(synth, 0, effectiveLayerVolume(layerIndex));
        tsf_channel_set_pan(synth, 0, mLayerPans[layerIndex].load());
    }
    mLayerPrograms[layerIndex] = programNumber;
    return true;
}

void AudioEngine::setLayerOctaveShift(int layerIndex, int octaves) {
    if (layerIndex < 0 || layerIndex >= NUM_LAYERS) return;
    mLayerOctaveShifts[layerIndex].store(std::clamp(octaves, -2, 2));
}

void AudioEngine::setOctaveShift(int octaves) {
    mOctaveShift.store(std::clamp(octaves, -3, 3));
}

void AudioEngine::setDelayMix(float mix) {
    mDelayMix.store(std::clamp(mix, 0.0f, 0.75f));
}

void AudioEngine::setDelayFeedback(float feedback) {
    mDelayFeedback.store(std::clamp(feedback, 0.0f, 0.82f));
}

void AudioEngine::setDelayTimeMs(int milliseconds) {
    mDelayTimeMs.store(std::clamp(milliseconds, 80, 900));
}

void AudioEngine::setReverbMix(float mix) {
    mReverbMix.store(std::clamp(mix, 0.0f, 0.65f));
}

void AudioEngine::setReverbSize(float size) {
    mReverbSize.store(std::clamp(size, 0.0f, 1.0f));
}

void AudioEngine::setReverbDamping(float damping) {
    mReverbDamping.store(std::clamp(damping, 0.0f, 1.0f));
}

void AudioEngine::setChorusMix(float mix) {
    mChorusMix.store(std::clamp(mix, 0.0f, 0.5f));
}

void AudioEngine::setChorusRate(float rateHz) {
    mChorusRate.store(std::clamp(rateHz, 0.10f, 2.50f));
}

void AudioEngine::setDrive(float amount) {
    mDrive.store(std::clamp(amount, 0.0f, 0.75f), std::memory_order_relaxed);
}

void AudioEngine::setStereoWidth(float width) {
    mStereoWidth.store(std::clamp(width, 0.65f, 1.35f), std::memory_order_relaxed);
}

void AudioEngine::setEqualizer(float lowDb, float midDb, float highDb) {
    mEqLowDb.store(std::clamp(lowDb, -9.0f, 9.0f), std::memory_order_relaxed);
    mEqMidDb.store(std::clamp(midDb, -9.0f, 9.0f), std::memory_order_relaxed);
    mEqHighDb.store(std::clamp(highDb, -9.0f, 9.0f), std::memory_order_relaxed);
}

void AudioEngine::setAmbientEnabled(bool enabled) {
    const bool previous = mAmbientEnabled.exchange(enabled, std::memory_order_acq_rel);
    if (previous && !enabled) {
        // The audio callback owns PadVoice state; request the release without
        // touching voices or taking a lock from this control-thread setter.
        mAmbientReleaseRequested.store(true, std::memory_order_release);
    }
}

void AudioEngine::triggerPad(int padIndex, int velocity) {
    if (padIndex < 0 || padIndex >= NUM_PADS) return;
    const float velGain = std::clamp(static_cast<float>(velocity) / 127.0f, 0.05f, 1.0f);
    const float padVol = mPadVolumes[padIndex].load();
    const int mode = mPadPlaybackModes[padIndex].load();

    mPadAftertouchValues[padIndex].store(0, std::memory_order_release);
    const WavSampleBuffer& sample = mPadSamples[padIndex];
    if (!sample.valid) return;
    const size_t totalFrames = sample.samples.size() / sample.numChannels;
    if (totalFrames < 2) return;

    // A second tap toggles an already-running loop off with a short release.
    if (mode == 2) {
        for (auto& voice : mPadVoices) {
            if (voice.active && voice.padIndex == padIndex && voice.looping) {
                voice.looping = false;
                voice.held = false;
                voice.releaseFrames = std::max(1, static_cast<int>(mSampleRate * 0.12f));
                voice.releaseTotalFrames = voice.releaseFrames;
                return;
            }
        }
    }

    int slot = -1;
    for (int i = 0; i < MAX_PAD_VOICES; ++i) {
        if (!mPadVoices[i].active) { slot = i; break; }
    }
    if (slot < 0) slot = 0; // deterministic voice stealing

    const float trimStart = mPadTrimStarts[padIndex].load();
    const float trimEnd = mPadTrimEnds[padIndex].load();
    const size_t startFrame = std::min(totalFrames - 1, static_cast<size_t>(trimStart * totalFrames));
    const size_t endFrame = std::clamp(static_cast<size_t>(trimEnd * totalFrames), startFrame + 1, totalFrames);
    const float normalizeGain = mPadNormalize[padIndex].load() ? mPadNormalizeGains[padIndex].load() : 1.0f;

    auto& voice = mPadVoices[slot];
    voice.active = true;
    voice.padIndex = padIndex;
    voice.startFrame = startFrame;
    voice.endFrame = endFrame;
    voice.frameCursor = startFrame;
    voice.gain = velGain * padVol * normalizeGain;
    voice.held = (mode == 1) || ((mCurrentBuiltinKit.load() == 5) && mAmbientEnabled.load());
    voice.looping = mode == 2;
    voice.releaseFrames = 0;
    voice.releaseTotalFrames = 0;
    voice.attackFrames = std::max(1, static_cast<int>(mSampleRate * 0.008));
}

void AudioEngine::noteOn(int channel, int note, int velocity) {
    if (channel < 0 || channel > 15 || note < 0 || note > 127) return;
    if (velocity <= 0) {
        noteOff(channel, note);
        return;
    }
    enqueueAudioCommand({AudioCommandType::NoteOn, channel, note, velocity});
}

void AudioEngine::noteOff(int channel, int note) {
    if (channel < 0 || channel > 15 || note < 0 || note > 127) return;
    enqueueAudioCommand({AudioCommandType::NoteOff, channel, note, 0}, true);
}

void AudioEngine::processNoteOn(int channel, int note, int velocity) noexcept {
    if (channel < 0 || channel > 15 || note < 0 || note > 127 || velocity <= 0) return;

    const int padChannel = mPadMidiChannel.load(std::memory_order_relaxed);
    if (channel == padChannel) {
        static constexpr int kPadMidiOffsets[NUM_PADS] = {
            4, 5, 6, 7, 12, 13, 14, 15,
            0, 1, 2, 3, 8, 9, 10, 11
        };
        const int midiOffset = note - mPadBaseNote.load(std::memory_order_relaxed);
        int padIndex = -1;
        for (int i = 0; i < NUM_PADS; ++i) {
            if (kPadMidiOffsets[i] == midiOffset) { padIndex = i; break; }
        }

        if (padIndex >= 0 && padIndex < NUM_PADS) {
            mPadAftertouchValues[padIndex].store(0, std::memory_order_release);
            if (mPadSamples[padIndex].valid) {
                triggerPad(padIndex, velocity);
                return;
            }
        }

        // No WAV loaded? Play the matching note from the SF2 percussion bank.
        // The callback is the sole owner of all TinySoundFont runtime calls.
        const float velFloat = std::clamp(static_cast<float>(velocity) / 127.0f, 0.0f, 1.0f);
        int drumNote = note;
        const int selectedKit = mCurrentBuiltinKit.load(std::memory_order_relaxed);
        if (padIndex >= 0 && selectedKit == 16) {
            drumNote = 60 + padIndex;
        } else if (padIndex >= 0 && selectedKit >= 7 && selectedKit <= 17) {
            drumNote = 36 + padIndex;
        }
        tsf* padSynth = (padIndex >= 0 && padIndex < NUM_PADS && mPadTsfs[padIndex])
            ? mPadTsfs[padIndex] : mTsf;
        if (padSynth) {
            applyPadDrumProgramLocked(padSynth, channel);
            if (padIndex >= 0 && padIndex < NUM_PADS) {
                tsf_channel_set_volume(padSynth, channel,
                    std::clamp(mPadVolumes[padIndex].load(std::memory_order_relaxed), 0.0f, 1.0f));
            }
            tsf_channel_note_on(padSynth, channel, drumNote, velFloat);
        }
        return;
    }

    const int transposed = std::clamp(note + (mOctaveShift.load(std::memory_order_relaxed) * 12), 0, 127);
    const float velFloat = std::clamp(static_cast<float>(velocity) / 127.0f, 0.0f, 1.0f);
    for (int layer = 0; layer < NUM_LAYERS; ++layer) {
        const int layerNote = std::clamp(
            transposed + (mLayerOctaveShifts[layer].load(std::memory_order_relaxed) * 12), 0, 127
        );
        mLayerLastNotes[layer][note] = layerNote;
        if (mLayerTsfs[layer]) tsf_channel_note_on(mLayerTsfs[layer], 0, layerNote, velFloat);
    }
}

void AudioEngine::processNoteOff(int channel, int note) noexcept {
    if (channel < 0 || channel > 15 || note < 0 || note > 127) return;
    if (channel == mPadMidiChannel.load(std::memory_order_relaxed)) {
        static constexpr int kPadMidiOffsets[NUM_PADS] = {
            4, 5, 6, 7, 12, 13, 14, 15,
            0, 1, 2, 3, 8, 9, 10, 11
        };
        const int midiOffset = note - mPadBaseNote.load(std::memory_order_relaxed);
        int padIndex = -1;
        for (int i = 0; i < NUM_PADS; ++i) {
            if (kPadMidiOffsets[i] == midiOffset) { padIndex = i; break; }
        }
        if (padIndex >= 0 && padIndex < NUM_PADS) {
            mPadAftertouchValues[padIndex].store(0, std::memory_order_release);
            if (mPadSamples[padIndex].valid) {
                const int mode = mPadPlaybackModes[padIndex].load(std::memory_order_relaxed);
                if ((mode == 1) || (mCurrentBuiltinKit.load(std::memory_order_relaxed) == 5)) {
                    for (auto& voice : mPadVoices) {
                        if (voice.active && voice.padIndex == padIndex && voice.held) {
                            voice.held = false;
                            voice.releaseFrames = static_cast<int>(mSampleRate * 0.18f);
                            voice.releaseTotalFrames = voice.releaseFrames;
                        }
                    }
                }
                return; // One-shot finishes; loop mode is toggled off by tapping again.
            }
        }
        int drumNote = note;
        const int selectedKit = mCurrentBuiltinKit.load(std::memory_order_relaxed);
        if (padIndex >= 0 && selectedKit == 16) {
            drumNote = 60 + padIndex;
        } else if (padIndex >= 0 && selectedKit >= 7 && selectedKit <= 17) {
            drumNote = 36 + padIndex;
        }
        tsf* padSynth = (padIndex >= 0 && padIndex < NUM_PADS && mPadTsfs[padIndex])
            ? mPadTsfs[padIndex] : mTsf;
        if (padSynth) {
            applyPadDrumProgramLocked(padSynth, channel);
            tsf_channel_note_off(padSynth, channel, drumNote);
        }
        return;
    }

    const int transposed = std::clamp(note + (mOctaveShift.load(std::memory_order_relaxed) * 12), 0, 127);
    for (int layer = 0; layer < NUM_LAYERS; ++layer) {
        const int lastNote = mLayerLastNotes[layer][note];
        const int layerNote = lastNote >= 0 ? lastNote : std::clamp(
            transposed + (mLayerOctaveShifts[layer].load(std::memory_order_relaxed) * 12), 0, 127
        );
        if (mLayerTsfs[layer]) tsf_channel_note_off(mLayerTsfs[layer], 0, layerNote);
        mLayerLastNotes[layer][note] = -1;
    }
}

void AudioEngine::processControlChange(int channel, int controller, int value) noexcept {
    if (!mTsf || channel < 0 || channel > 15) return;
    if (channel == mPadMidiChannel.load(std::memory_order_relaxed)) {
        tsf_channel_midi_control(mTsf, channel, controller, value);
        for (auto* synth : mPadTsfs) {
            if (synth) tsf_channel_midi_control(synth, channel, controller, value);
        }
    } else {
        for (int layer = 0; layer < NUM_LAYERS; ++layer) {
            if (mLayerTsfs[layer]) tsf_channel_midi_control(mLayerTsfs[layer], 0, controller, value);
        }
    }
}

void AudioEngine::processAllNotesOff() noexcept {
    resetAftertouch();
    if (mTsf) tsf_note_off_all(mTsf);
    for (auto* synth : mLayerTsfs) if (synth) tsf_note_off_all(synth);
    for (auto* synth : mPadTsfs) if (synth) tsf_note_off_all(synth);
    for (auto& layerNotes : mLayerLastNotes) layerNotes.fill(-1);

    const bool ambientKit = (mCurrentBuiltinKit.load(std::memory_order_relaxed) == 5);
    for (auto& voice : mPadVoices) {
        if (ambientKit && voice.active && (voice.held || voice.releaseFrames > 0)) {
            voice.held = false;
            voice.releaseFrames = static_cast<int>(mSampleRate * 4.5);
            voice.releaseTotalFrames = voice.releaseFrames;
        } else {
            voice.active = false;
            voice.frameCursor = 0;
            voice.releaseFrames = 0;
            voice.releaseTotalFrames = 0;
            voice.attackFrames = 0;
        }
    }
}

void AudioEngine::processAmbientRelease() noexcept {
    for (auto& voice : mPadVoices) {
        if (voice.active && voice.held) {
            voice.held = false;
            voice.releaseFrames = std::max(1, static_cast<int>(mSampleRate * 0.85f));
            voice.releaseTotalFrames = voice.releaseFrames;
        }
    }
}

void AudioEngine::processAudioCommands() noexcept {
    if (mEmergencyAllNotesOff.exchange(false, std::memory_order_acq_rel)) {
        processAllNotesOff();
    }
    if (mAmbientReleaseRequested.exchange(false, std::memory_order_acq_rel)) {
        processAmbientRelease();
    }

    // Bound work per callback so a busy MIDI producer cannot starve audio render.
    constexpr int kMaxCommandsPerCallback = 256;
    AudioCommand command;
    for (int processed = 0; processed < kMaxCommandsPerCallback &&
         mAudioCommandQueue.tryPop(command); ++processed) {
        switch (command.type) {
            case AudioCommandType::NoteOn:
                processNoteOn(command.channel, command.data1, command.data2);
                break;
            case AudioCommandType::NoteOff:
                processNoteOff(command.channel, command.data1);
                break;
            case AudioCommandType::ControlChange:
                processControlChange(command.channel, command.data1, command.data2);
                break;
            case AudioCommandType::AllNotesOff:
                processAllNotesOff();
                break;
        }
    }
}

void AudioEngine::controlChange(int channel, int controller, int value) {
    if (channel < 0 || channel > 15 || controller < 0 || controller > 127) return;
    const int safeValue = std::clamp(value, 0, 127);

    // TinySoundFont does not implement SF2 modulators; CC1 drives a dedicated
    // vibrato LFO. All other channel controls, including sustain CC64, are
    // serialized through the lock-free audio command queue.
    if (controller == 1) {
        mModulationValue.store(safeValue, std::memory_order_release);
        return;
    }
    enqueueAudioCommand({AudioCommandType::ControlChange, channel, controller, safeValue}, controller == 64);
}

void AudioEngine::allNotesOff() {
    resetAftertouch();
    enqueueAudioCommand({AudioCommandType::AllNotesOff, 0, 0, 0}, true);
}

void AudioEngine::setPitchBend(int value) {
    mPitchBendValue.store(std::clamp(value, 0, 16383), std::memory_order_release);
}

void AudioEngine::setChannelAftertouch(int channel, int pressure) {
    if (channel < 0 || channel > 15) return;
    const int safePressure = std::clamp(pressure, 0, 127);
    if (channel == mPadMidiChannel.load(std::memory_order_acquire)) {
        mPadChannelAftertouchValue.store(safePressure, std::memory_order_release);
    } else {
        mChannelAftertouchValue.store(safePressure, std::memory_order_release);
    }
}

void AudioEngine::setPadAftertouch(int padIndex, int pressure) {
    if (padIndex < 0 || padIndex >= NUM_PADS) return;
    mPadAftertouchValues[padIndex].store(std::clamp(pressure, 0, 127), std::memory_order_release);
}

void AudioEngine::resetAftertouch() {
    mChannelAftertouchValue.store(0, std::memory_order_release);
    mPadChannelAftertouchValue.store(0, std::memory_order_release);
    for (auto& pressure : mPadAftertouchValues) {
        pressure.store(0, std::memory_order_release);
    }
}

void AudioEngine::renderPadVoices(std::array<std::vector<float>, NUM_PADS>& padBuffers, int32_t numFrames) {
    for (auto& voice : mPadVoices) {
        if (!voice.active) continue;
        if (voice.padIndex < 0 || voice.padIndex >= NUM_PADS) {
            voice.active = false;
            continue;
        }
        auto& padBuffer = padBuffers[voice.padIndex];
        const size_t requiredSamples = static_cast<size_t>(numFrames) * 2u;
        if (requiredSamples > padBuffer.size()) continue;
        float* padOut = padBuffer.data();
        const WavSampleBuffer& sample = mPadSamples[voice.padIndex];
        if (!sample.valid || sample.samples.empty()) {
            voice.active = false;
            continue;
        }

        const size_t totalFrames = sample.samples.size() / sample.numChannels;
        const size_t endFrame = std::clamp(voice.endFrame, voice.startFrame + 1, totalFrames);
        const int polyPressure = mPadAftertouchValues[voice.padIndex].load(std::memory_order_relaxed);
        const int channelPressure = mPadChannelAftertouchValue.load(std::memory_order_relaxed);
        const int pressure = std::max(polyPressure, channelPressure);
        const float aftertouchGain = 1.0f + (static_cast<float>(pressure) / 127.0f) * 0.50f;
        for (int32_t f = 0; f < numFrames; ++f) {
            if (voice.frameCursor >= endFrame) {
                if (voice.held || voice.looping || voice.releaseFrames > 0) voice.frameCursor = voice.startFrame;
                else { voice.active = false; break; }
            }
            float releaseGain = 1.0f;
            if (voice.attackFrames > 0) {
                const int totalAttack = std::max(1, static_cast<int>(mSampleRate * 0.025));
                const float attackPosition = 1.0f - static_cast<float>(voice.attackFrames) / totalAttack;
                releaseGain *= std::clamp(attackPosition, 0.0f, 1.0f);
                --voice.attackFrames;
            }
            if (!voice.held && voice.releaseFrames > 0) {
                const float releasePosition = std::clamp(static_cast<float>(voice.releaseFrames) / static_cast<float>(std::max(1, voice.releaseTotalFrames)), 0.0f, 1.0f);
                releaseGain *= releasePosition * releasePosition * (3.0f - 2.0f * releasePosition);
                --voice.releaseFrames;
                if (voice.releaseFrames <= 0) { voice.active = false; voice.releaseTotalFrames = 0; break; }
            }
            float left = 0.0f;
            float right = 0.0f;
            if (sample.numChannels == 1) {
                float s = sample.samples[voice.frameCursor] * voice.gain * releaseGain * aftertouchGain;
                left = s;
                right = s;
            } else {
                left = sample.samples[voice.frameCursor * sample.numChannels] * voice.gain * releaseGain * aftertouchGain;
                right = sample.samples[voice.frameCursor * sample.numChannels + 1] * voice.gain * releaseGain * aftertouchGain;
            }
            padOut[f * 2] += left;
            padOut[f * 2 + 1] += right;
            voice.frameCursor++;
        }
    }
}


namespace {
void writeLe16(std::ostream& out, uint16_t value) {
    const char bytes[2] = {static_cast<char>(value & 0xff), static_cast<char>((value >> 8) & 0xff)};
    out.write(bytes, 2);
}
void writeLe32(std::ostream& out, uint32_t value) {
    const char bytes[4] = {static_cast<char>(value & 0xff), static_cast<char>((value >> 8) & 0xff),
                           static_cast<char>((value >> 16) & 0xff), static_cast<char>((value >> 24) & 0xff)};
    out.write(bytes, 4);
}
}

bool AudioEngine::startRecording(const std::string& path) {
    stopRecording();
    if (path.empty()) return false;

    mRecordFile.open(path, std::ios::binary | std::ios::out | std::ios::trunc);
    if (!mRecordFile.is_open()) {
        LOGE("Unable to open recording output: %s", path.c_str());
        return false;
    }

    mRecordSampleRate = mSampleRate > 0 ? mSampleRate : 48000;
    mRecordFile.write("RIFF", 4);
    writeLe32(mRecordFile, 36);
    mRecordFile.write("WAVE", 4);
    mRecordFile.write("fmt ", 4);
    writeLe32(mRecordFile, 16);
    writeLe16(mRecordFile, 1); // PCM
    writeLe16(mRecordFile, 2); // stereo
    writeLe32(mRecordFile, static_cast<uint32_t>(mRecordSampleRate));
    writeLe32(mRecordFile, static_cast<uint32_t>(mRecordSampleRate * 4));
    writeLe16(mRecordFile, 4); // block align
    writeLe16(mRecordFile, 16);
    mRecordFile.write("data", 4);
    writeLe32(mRecordFile, 0);

    constexpr size_t ringSeconds = 8;
    mRecordRing.assign(static_cast<size_t>(mRecordSampleRate) * 2 * ringSeconds, 0.0f);
    mRecordWriteIndex.store(0, std::memory_order_relaxed);
    mRecordReadIndex.store(0, std::memory_order_relaxed);
    mRecordDataBytes.store(0, std::memory_order_relaxed);
    mRecordingPaused.store(false, std::memory_order_relaxed);
    mIsRecording.store(true, std::memory_order_release);
    mRecordWriterThread = std::thread(&AudioEngine::recordingWriterLoop, this);
    LOGI("Internal audio recording started: %s (%d Hz)", path.c_str(), mRecordSampleRate);
    return true;
}

bool AudioEngine::stopRecording() {
    const bool wasRecording = mIsRecording.exchange(false, std::memory_order_acq_rel);
    mRecordingPaused.store(false, std::memory_order_release);
    while (mRecordCallbackWriters.load(std::memory_order_acquire) > 0) {
        std::this_thread::sleep_for(std::chrono::milliseconds(1));
    }
    if (mRecordWriterThread.joinable()) mRecordWriterThread.join();
    if (!mRecordFile.is_open()) return !wasRecording;

    const uint64_t rawBytes = mRecordDataBytes.load(std::memory_order_acquire);
    const uint32_t dataBytes = static_cast<uint32_t>(std::min<uint64_t>(rawBytes, 0xffffffffULL - 36ULL));
    mRecordFile.seekp(4, std::ios::beg);
    writeLe32(mRecordFile, 36U + dataBytes);
    mRecordFile.seekp(40, std::ios::beg);
    writeLe32(mRecordFile, dataBytes);
    mRecordFile.flush();
    mRecordFile.close();
    mRecordRing.clear();
    LOGI("Internal audio recording stopped: %u PCM bytes", dataBytes);
    return true;
}

void AudioEngine::setRecordingPaused(bool paused) {
    mRecordingPaused.store(paused, std::memory_order_release);
}

void AudioEngine::enqueueRecordingSamples(const float* samples, int32_t sampleCount) {
    if (!mIsRecording.load(std::memory_order_relaxed) ||
        mRecordingPaused.load(std::memory_order_relaxed) || sampleCount <= 0 || mRecordRing.empty()) return;
    mRecordCallbackWriters.fetch_add(1, std::memory_order_acq_rel);
    if (!mIsRecording.load(std::memory_order_acquire) || mRecordingPaused.load(std::memory_order_relaxed)) {
        mRecordCallbackWriters.fetch_sub(1, std::memory_order_release);
        return;
    }

    const uint64_t writeIndex = mRecordWriteIndex.load(std::memory_order_relaxed);
    const uint64_t readIndex = mRecordReadIndex.load(std::memory_order_acquire);
    const uint64_t capacity = static_cast<uint64_t>(mRecordRing.size());
    if (static_cast<uint64_t>(sampleCount) > capacity - std::min<uint64_t>(capacity, writeIndex - readIndex)) {
        // Preserve the audio callback's real-time guarantee rather than blocking it.
        mRecordCallbackWriters.fetch_sub(1, std::memory_order_release);
        return;
    }

    for (int32_t i = 0; i < sampleCount; ++i) {
        mRecordRing[static_cast<size_t>((writeIndex + static_cast<uint64_t>(i)) % capacity)] = samples[i];
    }
    mRecordWriteIndex.store(writeIndex + static_cast<uint64_t>(sampleCount), std::memory_order_release);
    mRecordCallbackWriters.fetch_sub(1, std::memory_order_release);
}

void AudioEngine::recordingWriterLoop() {
    constexpr size_t chunkSamples = 8192;
    std::vector<int16_t> pcm(chunkSamples);
    const uint64_t capacity = static_cast<uint64_t>(mRecordRing.size());

    while (mIsRecording.load(std::memory_order_acquire) ||
           mRecordReadIndex.load(std::memory_order_relaxed) < mRecordWriteIndex.load(std::memory_order_acquire)) {
        const uint64_t readIndex = mRecordReadIndex.load(std::memory_order_relaxed);
        const uint64_t writeIndex = mRecordWriteIndex.load(std::memory_order_acquire);
        const uint64_t available = writeIndex > readIndex ? writeIndex - readIndex : 0;
        if (available == 0) {
            std::this_thread::sleep_for(std::chrono::milliseconds(2));
            continue;
        }

        const size_t count = static_cast<size_t>(std::min<uint64_t>(available, chunkSamples));
        for (size_t i = 0; i < count; ++i) {
            const float sample = std::clamp(mRecordRing[static_cast<size_t>((readIndex + i) % capacity)], -1.0f, 1.0f);
            pcm[i] = static_cast<int16_t>(std::lrintf(sample * 32767.0f));
        }
        mRecordFile.write(reinterpret_cast<const char*>(pcm.data()), static_cast<std::streamsize>(count * sizeof(int16_t)));
        if (!mRecordFile.good()) {
            LOGE("Error writing internal audio recording");
            mIsRecording.store(false, std::memory_order_release);
            break;
        }
        mRecordDataBytes.fetch_add(static_cast<uint64_t>(count * sizeof(int16_t)), std::memory_order_relaxed);
        mRecordReadIndex.store(readIndex + count, std::memory_order_release);
    }
}

void AudioEngine::renderInsertEffects(LayerFxState& fx, float* stereo, int32_t numFrames) {
    if (!stereo || numFrames <= 0) return;
    const size_t delayCapacity = fx.delayBuffer.size() / 2u;
    const size_t reverbLineCapacity = fx.reverbBuffer.size() / 8u;
    const size_t chorusCapacity = fx.chorusBuffer.size() / 2u;
    if (delayCapacity < 4 || reverbLineCapacity < 4 || chorusCapacity < 4) return;

    const float delayMix = fx.delayMix.load(std::memory_order_relaxed);
    const float feedback = fx.delayFeedback.load(std::memory_order_relaxed);
    const int delayMs = fx.delayTimeMs.load(std::memory_order_relaxed);
    const float reverbMix = fx.reverbMix.load(std::memory_order_relaxed);
    const float reverbSize = fx.reverbSize.load(std::memory_order_relaxed);
    const float damping = 0.12f + fx.reverbDamping.load(std::memory_order_relaxed) * 0.72f;
    const float chorusMix = fx.chorusMix.load(std::memory_order_relaxed);
    const float chorusRate = fx.chorusRate.load(std::memory_order_relaxed);
    const float drive = fx.drive.load(std::memory_order_relaxed);
    const float width = fx.stereoWidth.load(std::memory_order_relaxed);

    const float lowGain = std::pow(10.0f, fx.eqLowDb.load(std::memory_order_relaxed) / 20.0f);
    const float midGain = std::pow(10.0f, fx.eqMidDb.load(std::memory_order_relaxed) / 20.0f);
    const float highGain = std::pow(10.0f, fx.eqHighDb.load(std::memory_order_relaxed) / 20.0f);
    const float lowAlpha = 1.0f - std::exp(-2.0f * static_cast<float>(kPi) * 180.0f /
                                          static_cast<float>(std::max(1, mSampleRate)));
    const float upperAlpha = 1.0f - std::exp(-2.0f * static_cast<float>(kPi) * 2600.0f /
                                            static_cast<float>(std::max(1, mSampleRate)));
    const float gainSmooth = 1.0f - std::exp(-1.0f / (0.02f * static_cast<float>(std::max(1, mSampleRate))));
    const size_t delayFrames = std::clamp<size_t>(
        static_cast<size_t>(static_cast<int64_t>(mSampleRate) * delayMs / 1000), 1, delayCapacity - 1);
    const float roomScale = 0.90f + reverbSize * 2.15f;
    const size_t reverbBaseDelayMs[4] = {47, 61, 73, 89};
    const float reverbBaseFeedback[4] = {0.60f, 0.58f, 0.56f, 0.54f};
    const float reverbGains[4] = {0.20f, 0.18f, 0.16f, 0.14f};
    const double chorusStep = 6.283185307179586 * static_cast<double>(chorusRate) /
                              static_cast<double>(std::max(1, mSampleRate));
    const size_t chorusBaseDelay = static_cast<size_t>(mSampleRate * 0.016f);
    const size_t chorusDepth = static_cast<size_t>(mSampleRate * 0.004f);
    float lowCurrent = fx.eqLowGainCurrent;
    float midCurrent = fx.eqMidGainCurrent;
    float highCurrent = fx.eqHighGainCurrent;

    for (int32_t frame = 0; frame < numFrames; ++frame) {
        const size_t dRead = (fx.delayWriteFrame + delayCapacity - delayFrames) % delayCapacity;
        const float delayedL = fx.delayBuffer[dRead * 2];
        const float delayedR = fx.delayBuffer[dRead * 2 + 1];

        const double phaseL = std::sin(fx.chorusPhase);
        const double phaseR = std::sin(fx.chorusPhase + 1.5707963267948966);
        const size_t delayL = std::clamp<size_t>(
            chorusBaseDelay + static_cast<size_t>((phaseL * 0.5 + 0.5) * chorusDepth),
            1, chorusCapacity - 1);
        const size_t delayR = std::clamp<size_t>(
            chorusBaseDelay + static_cast<size_t>((phaseR * 0.5 + 0.5) * chorusDepth),
            1, chorusCapacity - 1);
        const size_t cReadL = (fx.chorusWriteFrame + chorusCapacity - delayL) % chorusCapacity;
        const size_t cReadR = (fx.chorusWriteFrame + chorusCapacity - delayR) % chorusCapacity;
        const float chorusL = fx.chorusBuffer[cReadL * 2];
        const float chorusR = fx.chorusBuffer[cReadR * 2 + 1];

        float inputL = stereo[frame * 2];
        float inputR = stereo[frame * 2 + 1];

        fx.delayBuffer[fx.delayWriteFrame * 2] = inputL + delayedR * feedback;
        fx.delayBuffer[fx.delayWriteFrame * 2 + 1] = inputR + delayedL * feedback;
        fx.chorusBuffer[fx.chorusWriteFrame * 2] = inputL;
        fx.chorusBuffer[fx.chorusWriteFrame * 2 + 1] = inputR;

        float roomL = 0.0f;
        float roomR = 0.0f;
        for (size_t line = 0; line < 4; ++line) {
            const size_t base = line * reverbLineCapacity * 2u;
            const size_t lineDelay = std::clamp<size_t>(
                static_cast<size_t>(static_cast<double>(mSampleRate) *
                    static_cast<double>(reverbBaseDelayMs[line]) * roomScale / 1000.0),
                1, reverbLineCapacity - 1);
            const size_t readFrame = (fx.reverbWriteFrame + reverbLineCapacity - lineDelay) % reverbLineCapacity;
            const float echoL = fx.reverbBuffer[base + readFrame * 2];
            const float echoR = fx.reverbBuffer[base + readFrame * 2 + 1];
            float& filterL = fx.reverbFilterState[line][0];
            float& filterR = fx.reverbFilterState[line][1];
            filterL += damping * (echoL - filterL);
            filterR += damping * (echoR - filterR);
            const float lineFeedback = std::clamp(reverbBaseFeedback[line] + reverbSize * 0.13f, 0.0f, 0.78f);
            fx.reverbBuffer[base + fx.reverbWriteFrame * 2] = inputL + filterR * lineFeedback;
            fx.reverbBuffer[base + fx.reverbWriteFrame * 2 + 1] = inputR + filterL * lineFeedback;
            roomL += filterL * reverbGains[line];
            roomR += filterR * reverbGains[line];
        }

        float wetL = inputL * (1.0f - delayMix * 0.18f) + delayedL * delayMix;
        float wetR = inputR * (1.0f - delayMix * 0.18f) + delayedR * delayMix;
        wetL += roomL * reverbMix + chorusL * chorusMix * 0.36f;
        wetR += roomR * reverbMix + chorusR * chorusMix * 0.36f;

        const float midSide = (wetL + wetR) * 0.5f;
        const float side = (wetL - wetR) * 0.5f * width;
        wetL = midSide + side;
        wetR = midSide - side;

        lowCurrent += gainSmooth * (lowGain - lowCurrent);
        midCurrent += gainSmooth * (midGain - midCurrent);
        highCurrent += gainSmooth * (highGain - highCurrent);
        float* channels[2] = {&wetL, &wetR};
        for (int channel = 0; channel < 2; ++channel) {
            const float input = *channels[channel];
            float& lowState = fx.eqLowState[static_cast<size_t>(channel)];
            float& upperState = fx.eqUpperState[static_cast<size_t>(channel)];
            lowState += lowAlpha * (input - lowState);
            upperState += upperAlpha * (input - upperState);
            const float lowBand = lowState;
            const float midBand = upperState - lowState;
            const float highBand = input - upperState;
            *channels[channel] = lowBand * lowCurrent + midBand * midCurrent + highBand * highCurrent;
        }

        if (drive > 0.0001f) {
            const float gain = 1.0f + drive * 4.0f;
            const float compensation = std::max(1.0f, std::tanh(gain));
            wetL = std::tanh(wetL * gain) / compensation;
            wetR = std::tanh(wetR * gain) / compensation;
        }
        stereo[frame * 2] = wetL;
        stereo[frame * 2 + 1] = wetR;

        fx.delayWriteFrame = (fx.delayWriteFrame + 1) % delayCapacity;
        fx.reverbWriteFrame = (fx.reverbWriteFrame + 1) % reverbLineCapacity;
        fx.chorusWriteFrame = (fx.chorusWriteFrame + 1) % chorusCapacity;
        fx.chorusPhase += chorusStep;
        if (fx.chorusPhase >= 6.283185307179586) fx.chorusPhase -= 6.283185307179586;
    }
    fx.eqLowGainCurrent = lowCurrent;
    fx.eqMidGainCurrent = midCurrent;
    fx.eqHighGainCurrent = highCurrent;
}

oboe::DataCallbackResult AudioEngine::onAudioReady(
    oboe::AudioStream* /*audioStream*/,
    void* audioData,
    int32_t numFrames
) {
    float* out = static_cast<float*>(audioData);
    const int32_t totalSamples = numFrames * 2;
    std::memset(out, 0, static_cast<size_t>(totalSamples) * sizeof(float));

    // The callback never waits for the control thread. A resource mutation
    // requests a short pause; this block returns silence until it is complete.
    if (mAudioMutationRequested.load(std::memory_order_acquire)) {
        return oboe::DataCallbackResult::Continue;
    }
    mAudioCallbackActive.store(true, std::memory_order_release);
    if (mAudioMutationRequested.load(std::memory_order_acquire)) {
        mAudioCallbackActive.store(false, std::memory_order_release);
        return oboe::DataCallbackResult::Continue;
    }

    processAudioCommands();

    // 1. Render each melodic instrument through its own synth and insert FX.
    {
        const int modulation = mModulationValue.load(std::memory_order_acquire);
        constexpr double twoPi = 6.28318530717958647692;
        constexpr double vibratoRateHz = 5.2;
        const double phaseStep = twoPi * vibratoRateHz * static_cast<double>(numFrames) /
                                 static_cast<double>(std::max(1, mSampleRate));
        const float vibratoDepth = static_cast<float>(modulation) / 127.0f;
        const float vibrato = static_cast<float>(std::sin(mModulationPhase)) * vibratoDepth;
        // The physical 14-bit pitch wheel is independent from CC1 modulation.
        // CC1 remains a bipolar vibrato offset around the user's actual pitch bend.
        const int basePitchWheel = mPitchBendValue.load(std::memory_order_acquire);
        // Keep CC1 vibrato expressive but subtle (±0.20 semitones),
        // independent from the full ±2-semitone physical pitch wheel.
        constexpr float kVibratoWheelDepth = 819.1f; // 10% of the full 14-bit wheel span.
        const int modulationOffset = modulation > 0
            ? static_cast<int>(std::lrintf(vibrato * kVibratoWheelDepth))
            : 0;
        const int pitchWheel = std::clamp(basePitchWheel + modulationOffset, 0, 16383);
        const float smoothing = std::min(1.0f, static_cast<float>(numFrames) /
            std::max(1.0f, static_cast<float>(mSampleRate) * 0.030f));
        const float targetAftertouchGain = 1.0f +
            (static_cast<float>(mChannelAftertouchValue.load(std::memory_order_acquire)) / 127.0f) * 0.35f;
        mChannelAftertouchGainCurrent +=
            (targetAftertouchGain - mChannelAftertouchGainCurrent) * smoothing;
        const float channelAftertouchGain = mChannelAftertouchGainCurrent;
        const size_t requiredSamples = static_cast<size_t>(numFrames) * 2u;

        for (int layer = 0; layer < NUM_LAYERS; ++layer) {
            tsf* synth = mLayerTsfs[layer];
            auto& scratch = mLayerRenderBuffers[layer];
            if (!synth || requiredSamples > scratch.size()) continue;

            tsf_channel_set_pitchwheel(synth, 0, pitchWheel);
            const float targetVolume = effectiveLayerVolume(layer);
            float appliedVolume = mLayerAppliedVolumes[layer];
            appliedVolume += (targetVolume - appliedVolume) * smoothing;
            if (std::abs(targetVolume - appliedVolume) < 0.0005f) appliedVolume = targetVolume;
            mLayerAppliedVolumes[layer] = appliedVolume;
            tsf_channel_set_volume(synth, 0, appliedVolume);

            const float targetPan = std::clamp(mLayerPans[layer].load(std::memory_order_relaxed), 0.0f, 1.0f);
            if (std::abs(targetPan - mLayerAppliedPans[layer]) > 0.0005f) {
                tsf_channel_set_pan(synth, 0, targetPan);
                mLayerAppliedPans[layer] = targetPan;
            }

            tsf_render_float(synth, scratch.data(), numFrames, 0);
            renderInsertEffects(mLayerFx[layer], scratch.data(), numFrames);
            for (size_t sample = 0; sample < requiredSamples; ++sample) {
                out[sample] += scratch[sample] * channelAftertouchGain;
            }
        }
        if (modulation > 0) {
            mModulationPhase += phaseStep;
            while (mModulationPhase >= twoPi) mModulationPhase -= twoPi;
        }

        // Keep the root SoundFont instance dedicated to physical drum fallback.
        if (mTsf) tsf_render_float(mTsf, out, numFrames, 1);
    }

    // 2. The legacy master bus below processes only the melodic mix.
    // WAV pads are added later from isolated per-pad buses, preventing
    // keyboard delay/reverb from bleeding into dry pads.
    const float master = mMasterVolume.load();
    for (int32_t i = 0; i < totalSamples; ++i) {
        float s = out[i] * master;
        out[i] = std::tanh(s);
    }

    // Musical FX bus. All buffers are allocated before the real-time callback;
    // no heap work or locks are performed while rendering audio.
    const size_t effectFrames = mDelayBuffer.size() / 2;
    const size_t chorusFrames = mChorusBuffer.size() / 2;
    if (effectFrames > 4 && chorusFrames > 4 && mReverbBuffers.size() >= effectFrames * 8) {
        const float delayMix = mDelayMix.load(std::memory_order_relaxed);
        const float delayFeedback = mDelayFeedback.load(std::memory_order_relaxed);
        const int delayMs = mDelayTimeMs.load(std::memory_order_relaxed);
        const float reverbMix = mReverbMix.load(std::memory_order_relaxed);
        const float reverbSize = mReverbSize.load(std::memory_order_relaxed);
        const float reverbDamping = mReverbDamping.load(std::memory_order_relaxed);
        const float chorusMix = mChorusMix.load(std::memory_order_relaxed);
        const float chorusRate = mChorusRate.load(std::memory_order_relaxed);
        const float drive = mDrive.load(std::memory_order_relaxed);
        const float stereoWidth = mStereoWidth.load(std::memory_order_relaxed);
        const float eqLowGain = std::pow(10.0f, mEqLowDb.load(std::memory_order_relaxed) / 20.0f);
        const float eqMidGain = std::pow(10.0f, mEqMidDb.load(std::memory_order_relaxed) / 20.0f);
        const float eqHighGain = std::pow(10.0f, mEqHighDb.load(std::memory_order_relaxed) / 20.0f);
        const float eqLowAlpha = 1.0f - std::exp(-2.0f * static_cast<float>(kPi) * 180.0f / static_cast<float>(std::max(1, mSampleRate)));
        const float eqUpperAlpha = 1.0f - std::exp(-2.0f * static_cast<float>(kPi) * 2600.0f / static_cast<float>(std::max(1, mSampleRate)));
        const float eqGainSmoothing = 1.0f - std::exp(-1.0f / (0.02f * static_cast<float>(std::max(1, mSampleRate))));
        const size_t delayFrames = std::clamp<size_t>(
            static_cast<size_t>(static_cast<int64_t>(mSampleRate) * delayMs / 1000), 1, effectFrames - 1);
        constexpr size_t reverbBaseDelayMs[4] = {47, 61, 73, 89};
        constexpr float reverbBaseFeedback[4] = {0.67f, 0.65f, 0.63f, 0.61f};
        constexpr float reverbGain[4] = {0.20f, 0.18f, 0.16f, 0.14f};
        const float roomScale = 0.90f + reverbSize * 2.15f;
        const float dampingCoefficient = 0.12f + (1.0f - reverbDamping) * 0.78f;
        const double chorusPhaseStep = 6.283185307179586 * static_cast<double>(chorusRate)
            / static_cast<double>(std::max(1, mSampleRate));
        const double chorusBaseDelay = static_cast<double>(mSampleRate) * 0.018;
        const double chorusDepth = static_cast<double>(mSampleRate) * 0.0048;

        float eqLowGainCurrent = mEqLowGainCurrent;
        float eqMidGainCurrent = mEqMidGainCurrent;
        float eqHighGainCurrent = mEqHighGainCurrent;
        for (int32_t frame = 0; frame < numFrames; ++frame) {
            eqLowGainCurrent += eqGainSmoothing * (eqLowGain - eqLowGainCurrent);
            eqMidGainCurrent += eqGainSmoothing * (eqMidGain - eqMidGainCurrent);
            eqHighGainCurrent += eqGainSmoothing * (eqHighGain - eqHighGainCurrent);
            float dryL = out[frame * 2];
            float dryR = out[frame * 2 + 1];

            // Three-band tone control: split the signal into low, mid and high
            // bands with two one-pole filters. State is local to the audio callback.
            float* dryChannels[2] = {&dryL, &dryR};
            for (int channel = 0; channel < 2; ++channel) {
                const float input = *dryChannels[channel];
                float& lowState = mEqLowState[static_cast<size_t>(channel)];
                float& upperState = mEqUpperState[static_cast<size_t>(channel)];
                lowState += eqLowAlpha * (input - lowState);
                upperState += eqUpperAlpha * (input - upperState);
                const float lowBand = lowState;
                const float midBand = upperState - lowState;
                const float highBand = input - upperState;
                *dryChannels[channel] = lowBand * eqLowGainCurrent + midBand * eqMidGainCurrent + highBand * eqHighGainCurrent;
            }

            // Gentle stereo chorus: two phase-offset modulated taps add width and motion.
            const size_t chorusWrite = mChorusWriteFrame;
            mChorusBuffer[chorusWrite * 2] = dryL;
            mChorusBuffer[chorusWrite * 2 + 1] = dryR;
            const double modL = std::sin(mChorusPhase);
            const double modR = std::sin(mChorusPhase + 1.5707963267948966);
            const auto readChorus = [&](int channel, double delaySamples) -> float {
                double readPosition = static_cast<double>(chorusWrite) - delaySamples;
                while (readPosition < 0.0) readPosition += static_cast<double>(chorusFrames);
                while (readPosition >= static_cast<double>(chorusFrames)) readPosition -= static_cast<double>(chorusFrames);
                const size_t indexA = static_cast<size_t>(readPosition);
                const size_t indexB = (indexA + 1) % chorusFrames;
                const float fraction = static_cast<float>(readPosition - static_cast<double>(indexA));
                const float sampleA = mChorusBuffer[indexA * 2 + static_cast<size_t>(channel)];
                const float sampleB = mChorusBuffer[indexB * 2 + static_cast<size_t>(channel)];
                return sampleA * (1.0f - fraction) + sampleB * fraction;
            };
            const float chorusL = readChorus(0, chorusBaseDelay + modL * chorusDepth);
            const float chorusR = readChorus(1, chorusBaseDelay + modR * chorusDepth);
            const float inputL = dryL + chorusL * chorusMix * 0.38f;
            const float inputR = dryR + chorusR * chorusMix * 0.38f;
            mChorusWriteFrame = (mChorusWriteFrame + 1) % chorusFrames;
            mChorusPhase += chorusPhaseStep;
            if (mChorusPhase >= 6.283185307179586) mChorusPhase -= 6.283185307179586;

            // Cross-feedback makes each repeat travel across the stereo field (ping-pong).
            const size_t writeFrame = mDelayWriteFrame;
            const size_t delayRead = (writeFrame + effectFrames - delayFrames) % effectFrames;
            const float delayedL = mDelayBuffer[delayRead * 2];
            const float delayedR = mDelayBuffer[delayRead * 2 + 1];
            mDelayBuffer[writeFrame * 2] = inputL + delayedR * delayFeedback;
            mDelayBuffer[writeFrame * 2 + 1] = inputR + delayedL * delayFeedback;

            // Four damped, cross-coupled comb lines provide adjustable room size and tone.
            float roomL = 0.0f;
            float roomR = 0.0f;
            for (size_t line = 0; line < 4; ++line) {
                const size_t lineDelay = std::clamp<size_t>(
                    static_cast<size_t>(static_cast<double>(mSampleRate)
                        * static_cast<double>(reverbBaseDelayMs[line]) * roomScale / 1000.0),
                    1, effectFrames - 1);
                const size_t readFrame = (mReverbWriteFrame + effectFrames - lineDelay) % effectFrames;
                const size_t base = line * effectFrames * 2;
                const float echoL = mReverbBuffers[base + readFrame * 2];
                const float echoR = mReverbBuffers[base + readFrame * 2 + 1];
                float& filterL = mReverbFilterState[line][0];
                float& filterR = mReverbFilterState[line][1];
                filterL += dampingCoefficient * (echoL - filterL);
                filterR += dampingCoefficient * (echoR - filterR);
                const float feedback = std::clamp(reverbBaseFeedback[line] + reverbSize * 0.11f, 0.0f, 0.79f);
                mReverbBuffers[base + mReverbWriteFrame * 2] = inputL + filterR * feedback;
                mReverbBuffers[base + mReverbWriteFrame * 2 + 1] = inputR + filterL * feedback;
                roomL += filterL * reverbGain[line];
                roomR += filterR * reverbGain[line];
            }

            const float wetL = inputL + delayedL * delayMix + roomL * reverbMix;
            const float wetR = inputR + delayedR * delayMix + roomR * reverbMix;

            // Mid/side width keeps the center anchored while letting pads and
            // stereo returns breathe. The bounded range avoids extreme phase spread.
            const float mid = (wetL + wetR) * 0.5f;
            const float side = (wetL - wetR) * 0.5f * stereoWidth;
            const float wideL = mid + side;
            const float wideR = mid - side;

            // Musical soft drive: adds harmonic density to synths and drums while
            // compensating output level so turning it up does not simply get louder.
            const float driveBlend = drive * 0.72f;
            const float driveGain = 1.0f + drive * 5.0f;
            const float driveCompensation = driveGain;
            const float drivenL = std::tanh(wideL * driveGain) / driveCompensation;
            const float drivenR = std::tanh(wideR * driveGain) / driveCompensation;
            out[frame * 2] = std::tanh(wideL * (1.0f - driveBlend) + drivenL * driveBlend);
            out[frame * 2 + 1] = std::tanh(wideR * (1.0f - driveBlend) + drivenR * driveBlend);
            mDelayWriteFrame = (mDelayWriteFrame + 1) % effectFrames;
            mReverbWriteFrame = (mReverbWriteFrame + 1) % effectFrames;
        }
        mEqLowGainCurrent = eqLowGainCurrent;
        mEqMidGainCurrent = eqMidGainCurrent;
        mEqHighGainCurrent = eqHighGainCurrent;
    }

    // Render each WAV pad through its own insert FX state after the melodic
    // master bus. No insert buffer or scratch memory is allocated in this callback.
    const float padMaster = mMasterVolume.load(std::memory_order_relaxed);
    for (auto& padBuffer : mPadRenderBuffers) {
        if (static_cast<size_t>(totalSamples) <= padBuffer.size()) {
            std::fill_n(padBuffer.data(), totalSamples, 0.0f);
        }
    }
    renderPadVoices(mPadRenderBuffers, numFrames);
    for (int pad = 0; pad < NUM_PADS; ++pad) {
        auto& padBuffer = mPadRenderBuffers[pad];
        if (static_cast<size_t>(totalSamples) > padBuffer.size()) continue;
        if (!mPadSamples[pad].valid && mPadTsfs[pad]) {
            tsf_render_float(mPadTsfs[pad], padBuffer.data(), numFrames, 1);
        }
        auto& fx = mPadFx[pad];
        const bool fxEnabled =
            fx.delayMix.load(std::memory_order_relaxed) > 0.0001f ||
            fx.reverbMix.load(std::memory_order_relaxed) > 0.0001f ||
            fx.chorusMix.load(std::memory_order_relaxed) > 0.0001f ||
            fx.drive.load(std::memory_order_relaxed) > 0.0001f ||
            std::abs(fx.stereoWidth.load(std::memory_order_relaxed) - 1.0f) > 0.0001f ||
            std::abs(fx.eqLowDb.load(std::memory_order_relaxed)) > 0.0001f ||
            std::abs(fx.eqMidDb.load(std::memory_order_relaxed)) > 0.0001f ||
            std::abs(fx.eqHighDb.load(std::memory_order_relaxed)) > 0.0001f;
        if (fxEnabled) renderInsertEffects(fx, padBuffer.data(), numFrames);
        for (int sample = 0; sample < totalSamples; ++sample) {
            out[sample] += padBuffer[static_cast<size_t>(sample)] * padMaster;
        }
    }
    for (int sample = 0; sample < totalSamples; ++sample) {
        out[sample] = std::tanh(out[sample]);
    }

    // Tap the final digital mix (SoundFont + isolated WAV pad buses + master level + effects).
    enqueueRecordingSamples(out, totalSamples);

    mAudioCallbackActive.store(false, std::memory_order_release);
    return oboe::DataCallbackResult::Continue;
}

void AudioEngine::onErrorAfterClose(
    oboe::AudioStream* /*obsoletedStream*/,
    oboe::Result error
) {
    LOGE("Oboe stream error after close: %s. Restarting...", oboe::convertToText(error));
    mIsRunning.store(false);
    start();
}
