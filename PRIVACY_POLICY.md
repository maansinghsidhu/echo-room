# PRIVACY POLICY

**Effective Date:** January 1, 2026  
**Last Updated:** January 1, 2026  

Northfield Software LTD ("we", "our", or "us") respects your privacy. This Privacy Policy describes how **EchoRoom** (`echo-room`) handles your information.

## 1. Information Collection & Usage
EchoRoom is built with an **offline-first** architecture:
- **Audio Recording:** EchoRoom accesses your device microphone solely to capture room acoustic impulse responses and sine sweeps (63 Hz - 8 kHz) to compute RT60 reverberation times. Audio is processed locally on your device.
- **Microphone Calibration:** Any imported `.cal` or `.txt` calibration files remain strictly local.
- **Optional Cloud Sync & Google Sign-In:** If you choose to enable Pro Cloud Sync via Google Sign-In (Firebase Identity Platform Tenant `echo-room-ikx71` and Cloud Firestore database `echo-room`), your room acoustic profiles, measurement sweeps, and treatment plans are securely synced to your private user storage.
- **Firebase AI Room Planner:** If you use the AI room-photo planner, photos are securely processed via Firebase AI Logic (`gemini-2.5-flash`) to generate acoustic panel placement recommendations.

## 2. Data Security
We implement robust security measures to protect your data. Cloud data is encrypted in transit and at rest using Google Cloud Firebase security standards.

## 3. Contact Us
For any privacy questions or data requests, please contact:
- **Legal Entity:** Northfield Software LTD
- **Registered Address:** 89 Queens Head Road, Birmingham, UK
- **Contact Email:** maanindersinghsidhu@gmail.com
- **Privacy Portal:** [EchoRoom Privacy Policy](https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#echo-room)
