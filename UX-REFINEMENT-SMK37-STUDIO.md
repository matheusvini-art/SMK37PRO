# SMK37 Studio — UX refinement pass 2

Branch: `smk37-commercial-redesign-20261219`

## Design objective

Move the product from a set of attractive control panels to a coherent musical instrument workspace. Every visual choice must reduce search time, clarify cause and effect, or make live operation safer and more predictable.

## Findings addressed in this pass

### Windows desktop

- The same MIDI/audio connection state was repeated in the header, navigation sidebar and status bar. The sidebar now uses its lower area for a contextual usage hint; live connection/diagnostic detail remains in the global status areas.
- “PRESET” and “PRESETS RÁPIDOS” could be interpreted as the same thing. The primary sound selector is now identified as “SOM PRINCIPAL”, while performance combinations are identified as “CENAS DE PALCO”.
- The pad information panel previously used the broad title “CONFIGURAÇÃO DOS PADS” and displayed a SoundFont-loading action unrelated to pad operation. It now describes its actual role (routing and device state), and the unrelated SoundFont action was removed from that page. SoundFont loading remains in Timbres.
- Fader tracks were visually narrow and had a small mouse hit region. Their invisible interaction area now measures 44 px high and extends slightly beyond the visible track, improving adjustment accuracy without changing the audio engine.
- One residual purple glow conflicted with the amber studio selection language; it was changed to a restrained amber glow.
- Layer naming on Mixer and Timbres was unified in Portuguese.

## UX rules to enforce across Android, tablet and Windows

1. **One meaning per label.** Use “Timbre” for an individual sound, “Cena” for a group of performance settings, and “Kit” for a pad collection. Avoid using “preset” for several different concepts.
2. **One source of truth for status.** A connection badge is shown where the user acts on the connection; detailed diagnostics live in a dedicated status/diagnostics area. Do not repeat the same online/offline state in every panel.
3. **Progressive disclosure.** Keep live controls visible. Put advanced routing, trim, normalization, MIDI mapping and detailed effect parameters in a contextual inspector or expandable section.
4. **Contextual actions only.** The Pads page should not contain SoundFont actions; Timbres should not contain pad-kit editing; RGB should not become a home for unrelated global settings.
5. **Operational clarity.** Every primary control needs a clear label, current value/state, and obvious feedback. A control should not look adjustable if it is only informational.
6. **Large interaction areas.** Use at least 48 dp for primary touch actions and a 44 px target for desktop sliders and compact actions where practical. The visible drawing may be smaller than the hit area.
7. **Responsive by intent.** Phone uses a focused single-column task flow, tablet landscape uses workspace plus inspector, tablet portrait avoids compressed side-by-side cards, and desktop uses a persistent navigation rail with a resizable work area.
8. **Performance-first hierarchy.** During live use, prioritize the active timbre/cena, MIDI/audio health, layers, keyboard and pads. Move file management and advanced setup away from the primary performance path.
9. **Truthful capability language.** Do not label a panel as an editor if its real controls are not implemented. Missing cross-platform functions remain visible as roadmap gaps rather than implied capabilities.
10. **Protect audio/MIDI stability.** UX refactoring must not alter note routing, audio thread behavior, MIDI timing, sustain, pitch bend, modulation, aftertouch, fader/knob CC handling or SysEx transmission.

## Next visual validation

Capture and review real runtime screenshots for:

- Android phone in portrait at 360×800, 390×844 and 430×932 dp.
- Android tablet portrait at 768×1024 dp.
- Android tablet landscape at 1024×768 and 1280×800 dp.
- Windows at 1280×720, 1366×768 and 1920×1080, including 100%, 125%, 150% and 200% display scaling.

For every capture, inspect clipping, text truncation, keyboard/pad prominence, reachable actions, visual state clarity and unused space. A successful build is not a substitute for this visual review.

## Scope note

The Windows changes in this pass have been committed to the redesign branch and require a fresh Windows CI build. The Android 3.1.0 debug build had passed CI before this pass; it has not been visually validated on a physical phone or tablet. No claim is made about physical MIDI or latency validation.
