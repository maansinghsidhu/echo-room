# EchoRoom (`echo-room`) — Bespoke Commercial Google Play Specification

- **Global Portfolio Number:** App #18 of 150 (Wave 1 · Position #18/30)
- **Package ID:** `com.northfield.echoroom`
- **Google Play Title (`<= 30` chars):** `EchoRoom: RT60 Room Acoustics`
- **Cluster & Pillar:** `B4` — Audio DSP, Acoustic Physics, Timegrapher, Bioacoustics & Signal Labs (Pillar B — Multimodal AI Scanner, Vision, Audio & Document Studios)
- **Research Rubric Score:** **91/100**
- **Firebase Blaze Project:** `fleet-02-maani`
- **Identity Platform Auth Tenant ID (`FIREBASE_TENANT_ID`):** `echo-room-ikx71`
- **Named Cloud Firestore Database ID (`FIRESTORE_DATABASE_ID`):** `echo-room`
- **Privacy Policy URL:** `https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#echo-room`

---

## 1. Market Research & Competitor Gap Evidence
- **Value Proposition:** Impulse & sweep RT60 decay lab with first-reflection panel placement map
- **Competitor Gap Verified:** Play Store competitors (SoundRoom, RoomLab, RT60 Reverberation Meter, AcousticPro) suffer from unusable sub-125 Hz decay curves caused by phone OS AGC/noise-cancellation distortion, steep Schroeder/Sabine jargon without DIY panel placement help, and outdated Material 2 layouts.
- **Primary ASO Keyword:** `room acoustics rt60`
- **Secondary ASO Keywords:** `reverb time analyzer`, `acoustic panel calculator`, `studio reflection finder`

## 2. Strictly Bespoke UX & Visual Identity (ZERO Starter Templates Allowed)
- **UX Navigation Paradigm (Build Ground-Up):** **Spatial Room Plan Canvas + Impulse Decay Dual-View**
- **Design Archetype:** Nordic Birch & Acoustic Felt Studio Blueprint
- **Verified Light/Dark Brand Palette (`>= 4.5:1` WCAG Contrast):**
  - Light Surface: `#F4F2ED` · Dark Surface: `#141614`
  - Primary Accent: `#D95D39` · Secondary Accent: `#3A6B5C`
- **Typography Pairing:** Plus Jakarta Sans + IBM Plex Mono (use `fontFeatureSettings = "tnum"` on all numeric metrics/calculators).
- **Signature Custom Compose `Canvas` / Interactive Control:** Interactive 2D top-down room ray-trace mirror-image canvas showing speaker-to-listener reflection strike points alongside octave RT60 target-band bars
- **Native Android Superpower:** Android UNPROCESSED Raw Audio Source Bypass, External Measurement Mic (.cal/.txt) SAF Import, and Shareable Test Sweep WAV Output
- **Permissions Policy:** `android.permission.RECORD_AUDIO`

## 3. Core Pure-Kotlin Domain Engine
Clap impulse and log-sine-sweep deconvolution engine computing 63 Hz-8 kHz octave-band EDT, T20, T30, and RT60 via Schroeder backward integration, coupled with axial/tangential room-mode standing-wave solver and mirror-image first-reflection wall strike geometry.

## 4. Two-Tier Commercial Value & Monetization (Google Play Billing Library v8)

### Generous Free Tier (100% Offline-Capable, Zero Forced Login, Zero Ads)
- 100% offline clap-impulse and sine-sweep RT60 analyzer across 63 Hz-8 kHz octave bands with zero account wall or ads
- Interactive 2D rectangular room dimension solver highlighting axial standing-wave modes and speaker/listener first-reflection coordinates
- Android AudioManager UNPROCESSED raw mic path toggle and single-room decay curve visualization
- Basic CSV octave-band decay export and plain-text room mode summary share

### High-Converting Paid Pro Tier (`com.android.billingclient:billing-ktx:8.0.0`)
- **Play Billing Product IDs & Pricing:**
  - Monthly Subscription (`echoroom_pro_monthly`): `$5.99/mo`
  - Annual Subscription (`echoroom_pro_yearly`): `$34.99/yr` *(highlighted best-value plan)*
  - Lifetime One-Time Unlock (`echoroom_pro_lifetime`): `$69.99`
- **Pro Features:**
- Firebase AI Logic (gemini-2.5-flash) room-photo + RT60 JSON acoustic treatment planner with DIY vs. pro panel recommendations
- Multi-device studio project sync via Firebase Auth (Google Sign-In) and Named Cloud Firestore DB
- Client-ready branded PDF acoustic report with Schroeder decay plots, mode table, and scaled reflection map
- Unlimited multi-room before/after comparison matrix and custom Sabine absorption material presets
- **Firebase AI Logic (`com.google.firebase:firebase-ai` -> `gemini-2.5-flash`):**
  Multimodal room-photo acoustic audit via Firebase AI Logic (gemini-2.5-flash) combining wall/corner photos from Photo Picker with measured RT60 octave JSON to output a prioritized bass-trap and panel placement plan with exact inch coordinates.
  *(Must support deterministic offline/CI preview fallback when `google-services.json` is absent in untrusted PR CI or device is offline, and live `Firebase.ai.generativeModel("gemini-2.5-flash")` when `google-services.json` is present!)*
- **Multi-Device Cloud Sync (Identity Platform Tenant + Named Firestore DB):**
  - Tenant-scoped `FirebaseAuth`: `FirebaseAuth.getInstance().apply { tenantId = BuildConfig.FIREBASE_TENANT_ID }` + Google Credential Manager sign-in (strictly optional in Settings/Sync — never block cold start!).
  - Named `FirebaseFirestore`: `FirebaseFirestore.getInstance(FirebaseApp.getInstance(), BuildConfig.FIRESTORE_DATABASE_ID)` syncing owner-scoped collections (`rooms`, `rt60_sweeps`, `treatment_plans`) under `/users/{uid}/records/<collection>/items/{docId}`, `/users/{uid}/backups/{docId}`, `/users/{uid}/preferences/{docId}`, and `/users/{uid}/ai_history/{docId}`.

## 5. Required Skills for This App's Dedicated Builder Chat
- `android-design-craft`
- `ui-ux-craft`
- `firebase-ai-logic-basics`
- `firebase-auth-basics`
- `firestore-rules-author`
- `android-qa-testing`
- `android-release-aso`
- `release-readiness-gate`

## 6. Mandatory Maestro KVM E2E Flows
- `.maestro/01-impulse-rt60-capture.yaml`
- `.maestro/02-room-reflection-raytrace.yaml`
- `.maestro/03-external-mic-cal-import.yaml`
