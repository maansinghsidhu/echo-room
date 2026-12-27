# EchoRoom — Design Identity Specification

- **App Name:** EchoRoom (`com.northfield.echoroom`)
- **Design Archetype:** Nordic Birch & Acoustic Felt Studio Blueprint (Tactile Instrument + Architectural Studio)
- **UX Navigation Paradigm:** Spatial Room Plan Canvas + Impulse Decay Dual-View

## 1. Verified Color System (`>= 4.5:1` WCAG AA)

### Light Theme — Nordic Birch Paper
- `background`: `#F4F2ED` (Warm Nordic Birch)
- `surface`: `#F4F2ED`
- `surfaceContainerLowest`: `#FFFFFF`
- `surfaceContainerLow`: `#ECE9E2`
- `surfaceContainer`: `#E4E0D7`
- `surfaceContainerHigh`: `#DBD6CB`
- `onBackground` / `onSurface`: `#191C19` (Studio Ink — `14.9:1` on `#F4F2ED`)
- `onSurfaceVariant`: `#464C46` (Slate Felt — `7.6:1` on `#F4F2ED`)
- `primary`: `#B94422` (Terracotta Copper — `5.45:1` with `#FFFFFF` `onPrimary`; `#D95D39` reserved for canvas ray traces, acoustic highlight accents, and brand strokes)
- `primaryContainer`: `#FADCD2` (`onPrimaryContainer`: `#5C1B09`, `10.5:1`)
- `secondary`: `#3A6B5C` (Acoustic Felt Spruce — `6.07:1` with `#FFFFFF` `onSecondary`)
- `secondaryContainer`: `#D4E7E0` (`onSecondaryContainer`: `#12362B`, `10.8:1`)
- `tertiary`: `#4B596E` (Blueprint Steel — `7.1:1` with `#FFFFFF` `onTertiary`)
- `outline`: `#767C74` / `outlineVariant`: `#C7C3B8`

### Dark Theme — Acoustic Charcoal Felt
- `background`: `#141614` (Charcoal Felt)
- `surface`: `#141614`
- `surfaceContainerLowest`: `#0D0F0D`
- `surfaceContainerLow`: `#1B1E1B`
- `surfaceContainer`: `#222622`
- `surfaceContainerHigh`: `#2B302B`
- `onBackground` / `onSurface`: `#ECE9E2` (`14.8:1` on `#141614`)
- `onSurfaceVariant`: `#B8BEB7` (`9.2:1` on `#141614`)
- `primary`: `#EE7B56` (`6.5:1` on `#141614`; `onPrimary`: `#2A0B02`, `8.9:1`)
- `primaryContainer`: `#7D2F18` (`onPrimaryContainer`: `#FFDDD1`, `9.4:1`)
- `secondary`: `#6FB09B` (`7.6:1` on `#141614`; `onSecondary`: `#0A261D`, `9.8:1`)
- `secondaryContainer`: `#23473C` (`onSecondaryContainer`: `#C9E8DD`, `9.5:1`)
- `tertiary`: `#9FB3CC` (`onTertiary`: `#101E2E`)
- `outline`: `#8C938B` / `outlineVariant`: `#3D433D`

Material You dynamic color is exposed as an optional Settings toggle (defaults to `false` so the Nordic Birch & Acoustic Felt Studio Blueprint palette defines first impression and Play screenshots).

## 2. Typography Pairing
- **Display & UI Sans:** `Plus Jakarta Sans` (Regular 400, Medium 500, SemiBold 600, Bold 700) bundled in `res/font/`.
- **Instrument & Acoustic Telemetry:** `IBM Plex Mono` (Regular 400, Medium 500, SemiBold 600) with `fontFeatureSettings = "tnum"` on all numeric RT60/EDT/T20/T30 values, octave Hz labels, room dimensions, reflection coordinates, and Play pricing.
- Supports system font scaling up to `150%` (`fontScale = 1.5f`) via `FlowRow` / `widthIn` / adaptive wrapping without clipping.

## 3. Signature Interactive Canvas & Tactile Motion
- **2D Top-Down Mirror-Image Ray-Trace Canvas:** Interactive floorplan with draggable Left Speaker, Right Speaker, and Listening Position handles (`HapticFeedbackType.TextHandleMove` when snapping near symmetry axes or first-reflection wall strike points), rendering live 1st-order mirror-image wall reflections, early-reflection delay in ms, and recommended broadband panel zones.
- **Octave RT60 Target-Band + Schroeder EDC Plot:** Tap any 63 Hz–8 kHz bar to animate the Schroeder backward-integration decay curve (`-5 dB` to `-65 dB`) and inspect EDT, T20, and T30 slopes.

## 4. Native Android Superpowers
1. **Android `UNPROCESSED` Raw Audio Source Bypass** (`AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED` + `MediaRecorder.AudioSource.UNPROCESSED` fallback chain) to eliminate phone OS AGC distortion below 125 Hz.
2. **External Measurement Mic (`.cal` / `.txt`) SAF Import** (`ActivityResultContracts.OpenDocument`) parsing UMIK-1 / EMM-6 calibration curves.
3. **Shareable Calibrated Log-Sine Sweep WAV Output** (`FileProvider` + Android Share Sheet).
4. **Jetpack Glance Home Widget (`EchoRoomWidget`)** + **App Shortcuts (`shortcuts.xml`)** for instant 1-tap studio measurement.
