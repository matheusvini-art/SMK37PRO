# SMK-37 PRO — Commercial Redesign Specification
Branch: `smk37-commercial-redesign-20261219`
Baseline: Android 2.7.3 base with the v34–v40 integration patch stack + current Windows x64 source.

## 1. Audit summary

This is a source-level UI audit. The current conversation did not include live screenshots captured from a physical Android phone, tablet, or Windows PC, so pixel-perfect runtime claims are intentionally excluded.

### Android phone/tablet
- The application shell and StageScreen both expose navigation and preset context; active preset information is repeated.
- The Android shell switches to its stacked header below 900 dp, while StageScreen switches to its phone layout below 600 dp. This creates a 600–899 dp range where the header behaves like a phone but the content behaves like a tablet/compact desktop.
- StageScreen uses a side rail for non-phone widths, but tablet portrait and compact landscape need distinct layouts rather than a single broad breakpoint.
- The virtual 37-key keyboard is only 58 dp high, too short for comfortable performance use.
- The drum-pad workspace reserves 620 dp on phone and 680 dp on larger layouts regardless of available height.
- The mixer and global-control screens are visually dense; several labels are small and many controls are represented as status/progress rather than directly adjustable controls.
- The six FX processors are presented as a long vertical stack, especially costly on phone.
- The RGB page has a hardware preview, but the preview logic is a simplified approximation and is not driven by the exact effect-frame data used by the hardware controller.
- The RGB page contains stale copy: the catalog has 60 modes (58 animated plus Static and Touch Reactive), while another paragraph says “49 effects”.
- UI copy mixes Portuguese and English, including status labels, section names and helper text.
- The current theme uses mint as its primary token, but StageScreen still contains hard-coded purple selection colors. Theme tokens are not applied consistently.

### Windows desktop
- The desktop UI is drawn with Win32/GDI+ using fixed pixel coordinates and manually registered hit rectangles.
- The minimum window size is 1200 × 760, but some page content uses fixed vertical offsets. At the minimum height, mixer, timbre and FX controls can extend beyond their card bounds.
- There is no complete DPI-aware layout system or explicit high-DPI adaptation.
- The desktop theme still uses purple as the primary accent, unlike the current Android mint theme.
- RGB uses a grouped context menu instead of the visual effect browser and preview used on Android.
- The desktop Pads page is simpler than Android: the Android experience supports individual WAV assignment, packs, trim, normalization, playback modes and per-pad volume; the desktop page does not expose equivalent editing.
- The Windows interface does not expose the same K1–K8 global-control learning workspace as Android.
- The desktop app has no equivalent Studio recording workspace.
- The welcome/banner image is a cropped keyboard photograph; it can remain a supporting brand asset but should not dominate the performance workspace.

### Build readiness note
The audit baseline came from an earlier Android source snapshot. The callback and MIDI event paths were reconciled in the redesign branch by reusing the existing controller methods and removing duplicate implementations. The new Android 3.1.0 build is undergoing CI compilation; the Windows x64 redesign has compiled successfully. Neither build has yet been validated on a physical SMK-37 keyboard, phone or tablet.

## 2. What should disappear from the interface

- Repeated MIDI/USB connection badges in the global header and the page body.
- Repeated active-preset cards when the preset is already editable in the global header.
- Two competing navigation systems for the same destination.
- Fixed-height cards that reserve empty space or push controls below the visible area.
- Tiny all-caps labels used as normal instructions.
- Deeply nested cards that make every control look equally important.
- English helper text mixed into the Portuguese interface.
- Decorative hero banners that take space away from the live keyboard, pads and mixer.
- RGB mode counts that do not match the actual mode catalog.
- Hardware previews that imply exact animation timing when they are only illustrative.

## 3. Product design principles

1. One product identity across phone, tablet and Windows.
2. Responsive layouts, not scaled copies of one screen.
3. Keep every existing musical function; remove visual duplication, not capability.
4. Put live-performance controls first; place advanced setup in contextual inspectors or expandable sections.
5. Show connection, audio route, active preset and performance state clearly without repeating them in multiple headers.
6. Make the physical keyboard and on-screen controls feel like one instrument.
7. Make every control's label, value, state and hit area visually coherent.
8. Portuguese (Brazil) is the default product language; all strings must use one consistent terminology.
9. RGB preview must be generated from the same mode/frame definitions as the hardware sender.
10. Build and test each form factor independently before public release.

## 4. New visual direction — “SMK37 Studio”

A new visual system and information architecture, not a recolor of the current card layout.

### Color tokens
- Canvas: `#0B1016`
- Main surface: `#121A23`
- Raised panel: `#192530`
- Interactive surface: `#22313D`
- Border: `#2B3B47`
- Primary accent: warm studio amber `#F2B968`
- Secondary accent: sea-glass teal `#59D7C2`
- Data accent: cool blue `#79B9F2`
- Text primary: `#F4F6F7`
- Text secondary: `#A6B4BE`
- Positive state: `#55D6A6`
- Warning/error: `#FF8178`

Use amber for primary actions and selection, teal for live signal/activity, blue for data/secondary controls. Do not use accent colors as decoration on every card.

### Typography and control geometry
- Use a single sans-serif family with clear title/body/label hierarchy.
- Body copy should normally be 14–16 sp on Android; compact metadata should not fall below 12 sp.
- Use tabular numerals for BPM, volume, MIDI channel and values.
- Minimum touch targets: 48 dp for primary controls; 44 dp minimum for secondary controls.
- Use 12–16 dp radii for controls and 18–24 dp for major panels.
- Use fewer nested cards, more whitespace and consistent alignment.
- Reserve all-caps for short section labels, not paragraphs or button instructions.

## 5. New information architecture

### Shared destinations
- **Palco:** live performance overview and quick preset selection.
- **Mixer:** four independent sound layers, volume, program, octave, fader mapping, test and patch mode.
- **Timbres:** searchable SoundFont library, categories, favorites, layer assignment and virtual keyboard.
- **Efeitos:** six processors, scenes and advanced parameters.
- **Pads:** 4×4 drum matrix, kits, WAVs and per-pad inspector.
- **RGB:** 16-LED hardware preview, 60 modes, custom colors and BPM.
- **Studio:** audio/video recording, preview, save and share.

No duplicate navigation systems. Each destination has one clear route.

### Phone
- Compact top bar: brand, MIDI state and audio-route shortcut.
- Bottom navigation with the most-used performance destinations; secondary destinations grouped under “Mais”.
- Preset selector is a single compact control, not repeated in multiple cards.
- One-column workspaces, bottom sheets for pad/timbre inspectors, collapsible FX modules.
- Keyboard and pads receive enough vertical space for actual interaction.

### Tablet
- Landscape: expandable navigation rail and two-column workspace.
- Portrait: compact rail or top-level segmented navigation with a single content column; do not force the landscape dashboard into a narrow width.
- Larger preview and control targets than phone; use the extra width for side-by-side inspector and workspace.

### Windows
- Resizable application shell with a left navigation rail, top connection/preset bar and persistent status strip.
- Main content uses a responsive grid with minimum card sizes and scrollable workspaces.
- Support 1280×720 and larger, plus 100%, 125%, 150% and 200% display scaling.
- Keep the existing native audio/MIDI engine separate from the new presentation layer.

## 6. Screen-level requirements

### Palco
- Show one active preset, setlist and connection summary.
- Provide quick switching, favorite, duplicate and create actions.
- Show four active layers with instrument, level and status.
- Provide a usable 37-key keyboard preview and recent MIDI activity.
- Avoid repeating connection or preset information already visible in the app shell.

### Mixer
- Four aligned channel strips with instrument name, volume, octave, patch target, mute/solo-ready visual slots and MIDI learn state.
- K1–K8 mappings displayed as compact, consistent control tiles with live values.
- Modulation and sustain/pitch-bend/aftertouch status are visible where relevant.
- Digital volume controls must be usable with touch and mouse, not only status bars.

### Timbres
- Searchable SoundFont preset library.
- Filters and favorites; no long horizontal chip-only browsing.
- Clear active layer assignment and preview action.
- Virtual keyboard should be at least 140 dp high on phone and scale up on tablet/desktop.
- Preserve 37-key range, correct black-key geometry, pressed-note feedback and simultaneous notes.

### Efeitos
- Six processors: Master EQ, Delay, Reverb, Chorus, Drive and Stereo Width.
- Quick scenes at the top.
- Processor cards arranged in a grid on tablet/desktop and collapsible groups on phone.
- Primary controls visible first; advanced controls expand on demand.
- Clearly show BPM sync, time division and bypass/active states.

### Pads
- 4×4 grid with consistent spacing, readable labels and clear active/selected/loaded states.
- Per-pad inspector: sample/WAV, volume, trim start/end, normalization, one-shot/hold/loop and color.
- Kit and WAV-pack import controls remain accessible.
- MIDI channel and base note are advanced routing controls, not dominant visual elements.
- Phone grid must fit the usable viewport without a fixed 620 dp card.

### RGB
- Exact 2×8 hardware layout with selected/active states.
- Searchable 60-mode browser grouped by movement, patterns, atmosphere, rhythm, blackout and figures.
- Exact preview driven by the same effect frames as the MIDI/SysEx sender.
- Individual color picker, preset swatches, apply-to-all, BPM and send-to-device actions.
- Show protocol/firmware compatibility as a concise, expandable note.
- Remove stale “49 effects” copy; count modes from the enum rather than hardcoding text.

### Studio
- Large camera preview with clear source and permission state.
- One primary record action; Audio WAV and Video + Audio as explicit modes.
- Clear pause/resume/stop/save states.
- Saved recordings show format, duration, file size and share/export actions.
- Add a Windows Studio destination with equivalent recording capabilities or explicitly scope it as a separate platform phase before public marketing.

## 7. Feature parity checklist

- [ ] SoundFont load, preset selection and 4 sound layers
- [ ] Master volume and octave/transposition
- [ ] Virtual 37-key keyboard and note feedback
- [ ] Sustain, pitch bend, modulation, aftertouch and MIDI CC handling
- [ ] Physical fader and knob learning, test and patch workflow
- [ ] Six real-time effects and quick scenes
- [ ] 16 pads, kits, per-pad WAV, trim, normalize, volume and playback mode
- [ ] 60 RGB modes, per-pad colors, custom color, BPM and physical pad response
- [ ] Presets: create, duplicate, favorite and setlist
- [ ] Startup sound setting
- [ ] USB MIDI connection, audio output selection, reconnect and diagnostics
- [ ] Studio WAV/video recording and export

Any feature not yet implemented on one platform must be marked as a parity gap, not silently omitted from the design.

## 8. Validation and release gates

Test screenshots and interaction at:
- Android phone: 360×800, 390×844, 430×932 dp.
- Android tablet portrait: 768×1024 dp.
- Android tablet landscape: 1024×768 and 1280×800 dp.
- Windows: 1280×720, 1366×768 and 1920×1080 at 100%, 125%, 150% and 200% scaling.

Release criteria:
- No clipped labels, overlapping controls or off-card content.
- No unexplained horizontal scrolling.
- Touch targets and keyboard/mouse focus states are consistent.
- Contrast and status indicators remain clear.
- All primary features have parity or a documented platform scope.
- RGB preview matches the real sender's mode data.
- Audio/MIDI code remains isolated from presentation refactors.
- Android and Windows builds pass before artifacts are distributed.
