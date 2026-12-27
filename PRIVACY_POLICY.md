# PRIVACY POLICY

**Effective Date:** January 1, 2026  
**Last Updated:** January 1, 2026  

Northfield Software LTD ("we", "our", or "us") respects your privacy. This Privacy Policy describes how **EchoRoom** (`echo-room`) handles your information.

## 1. Information Collection & Usage
EchoRoom is built with an **offline-first** architecture:
- **Audio Recording (`RECORD_AUDIO`):** EchoRoom accesses your device microphone solely to capture room acoustic impulse responses and sine sweeps (63 Hz – 8 kHz) to compute RT60 reverberation times. Raw audio is processed strictly locally on your device and is never uploaded.
- **Microphone Calibration:** Any imported `.cal` or `.txt` calibration files remain strictly local on your device.
- **Optional Cloud Sync & Google Sign-In:** If you choose to enable Pro Cloud Sync via Google Sign-In (Firebase Identity Platform Tenant `echo-room-ikx71` and Cloud Firestore database `echo-room`), your room acoustic profiles, measurement sweeps, and treatment plans are securely synced under your private user ID (`/users/{uid}/...`).
- **Firebase AI Room Planner:** If you initiate the Pro AI room-photo planner, selected room photos and measured RT60 metrics are processed via Firebase AI Logic (`gemini-2.5-flash`) solely to generate your acoustic panel placement plan.
- **Google Play Billing:** Pro subscriptions (`echoroom_pro_monthly`, `echoroom_pro_yearly`) and lifetime unlocks (`echoroom_pro_lifetime`) are processed exclusively by Google Play Billing. Northfield Software LTD never receives or stores your payment card details.

## 2. Data Retention & Account Deletion
- Local measurements and room profiles stay on your device until you delete them or uninstall EchoRoom.
- Cloud-synced data is retained only while your optional cloud account is active. You can permanently delete all synced cloud rooms, measurements, AI history, preferences, and your auth record directly inside the app via **Studio -> EchoRoom Cloud Sync -> Delete Cloud Data & Sign Out**, or by emailing `maanindersinghsidhu@gmail.com`.

## 3. Data Security
We implement robust security measures to protect your data. Cloud data is encrypted in transit (TLS) and at rest using Google Cloud Firebase security standards and tenant-scoped Firestore Security Rules.

## 4. Contact Us
For any privacy questions or data deletion requests, please contact:
- **Legal Entity:** Northfield Software LTD
- **Registered Address:** 89 Queens Head Road, Birmingham, UK
- **Contact Email:** maanindersinghsidhu@gmail.com
- **Privacy Portal:** [EchoRoom Privacy Policy](https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#echo-room)
