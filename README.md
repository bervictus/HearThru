<p align="center">
  <img src="play_store/feature_graphic_1024x500.png" alt="HearThru Banner" width="100%" />
</p>

<h1 align="center">HearThru</h1>

<p align="center">
  Offline ambient sound alert and live pass-through app for headphone users.<br/>
  <strong>100% on-device. No internet permission. No ads. No tracking.</strong>
</p>

<p align="center">
  <a href="README.tr.md">Türkçe README</a> &middot;
  <a href="https://github.com/bervictus/HearThru/releases/latest">Latest Release</a> &middot;
  <a href="https://bervictus.github.io/HearThru/privacy-policy.html">Privacy Policy</a> &middot;
  <a href="GITHUB_RELEASE_GUIDE.md">Release Guide (TR)</a>
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-FF4D00?style=flat-square" alt="License GPL-3.0" /></a>
  <img src="https://img.shields.io/badge/Android-9%2B%20(API%2028)-0C0C0E?style=flat-square&logo=android&logoColor=F4F3EE" alt="Android 9+" />
  <a href="https://github.com/bervictus/HearThru/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/bervictus/HearThru/ci.yml?branch=main&style=flat-square&label=CI" alt="CI Status" /></a>
  <img src="https://img.shields.io/badge/network-none%20(offline)-0C0C0E?style=flat-square" alt="100% Offline" />
</p>

---

## Features

- **8 On-Device Sound Categories + Custom Sounds (YAMNet / MediaPipe)**
  Car horn, siren and alarm, glass break, human calling (plus volume-gated speech), baby cry, dog bark, doorbell/knock, and appliance alerts. Plus **Custom Sound Enrollment** (teach up to 8 personal sounds with two 3-second samples; only a 32-band fingerprint is kept on-device).
- **Live Ambient Pass-Through (`HearThru`)**
  Low-latency 48 kHz microphone-to-headphone pass-through with a smooth `tanh` soft peak limiter, `1.0x` / `1.5x` / `2.0x` gain presets, and 3 DSP EQ modes (`Natural`, `Voice Focus`, `Wind Guard` with Android `NoiseSuppressor`). Opens automatically for 5 seconds on alerts (extendable with `+5s`) or manually anytime.
- **Smart False Alarm Reduction**
  Requires 2 consecutive hops for sustained sound categories while keeping impulsive hazards instant, and lets you mark false alarms in History to automatically tighten sensitivity or custom sound thresholds.
- **Smart Media & Alert Policies**
  Choose between Pause & Resume, Duck Volume (automatically upgrades to full pause on `CRITICAL` sounds), or Pause Manually. Combine custom ringtones, urgency-scaled vibration waveforms, optional TTS readout, and rear LED flash pulses.
- **Environment Profiles & Per-Category Tuning**
  Quickly switch between `Street`, `Home`, `Office`, and `Custom` profiles. Adjust global sensitivity or fine-tune each sound category individually (`Strict`, `Normal`, `Sensitive`).
- **Background Automation**
  Persistent foreground monitoring (`microphone` service type) with headset-only standby, automatic pause during phone calls, scheduled Quiet Hours, and quick `15m / 30m / 1h` snooze controls.
- **Quick Access & History**
  Responsive Jetpack Glance home-screen widget (`2x2` and `4x2`), two Quick Settings tiles (Monitoring & Hear Around), searchable alert history with single-record delete, and CSV export.
- **5 Languages**
  English (`en`), Turkish (`tr`), German (`de`), French (`fr`), and Spanish (`es`).
- **Industrial Minimalism UI**
  Jetpack Compose + Material 3 Expressive with matte anthracite dark theme, bone paper light theme, signal orange accents, and optional Android 12+ Dynamic Color.

---

## Privacy by Architecture

HearThru is built to be auditable:

- **`android.permission.INTERNET` is NOT requested** in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml).
- Audio classification and live pass-through run strictly in memory on your device.
- No audio is ever recorded, saved to disk, or uploaded anywhere.
- Preferences and the latest 50 alert history entries live locally in Jetpack DataStore and can be deleted anytime.

### Permissions Used

| Permission | Purpose |
| :--- | :--- |
| `RECORD_AUDIO` | Real-time on-device sound detection and live pass-through |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MICROPHONE` | Reliable monitoring when the screen is off or in another app |
| `VIBRATE` | Urgency-scaled haptic alert patterns |
| `POST_NOTIFICATIONS` | Ongoing monitoring notification, heads-up alerts, and optional headset connect prompt |

---

## Installation

### 1. GitHub Releases (Direct APK)
Download the latest signed APK from [Releases](https://github.com/bervictus/HearThru/releases/latest):
- **`app-arm64-v8a-release.apk`** for almost all modern Android phones (recommended)
- **`app-armeabi-v7a-release.apk`** for older 32-bit ARM devices

Verify the file integrity using the SHA-256 checksums listed in the release notes.

### 2. Obtainium (Automatic Updates)
1. Install [Obtainium](https://github.com/ImranR98/Obtainium).
2. Tap **Add App** and paste:
   ```text
   https://github.com/bervictus/HearThru
   ```
3. Obtainium will detect signed release APKs directly from GitHub Releases and keep HearThru updated automatically.

### 3. IzzyOnDroid (Coming Soon)
Fastlane metadata for IzzyOnDroid is included under [`fastlane/metadata/android/`](fastlane/metadata/android/). Once listed, you will be able to install and update HearThru directly via F-Droid / Droid-ify using the IzzyOnDroid repository.

> **Note:** On Bluetooth headsets, HearThru recommends keeping the **phone's built-in microphone** selected to preserve high-quality A2DP stereo audio playback.

---

## Building from Source

### Requirements
- JDK 17
- Android SDK (API 35)
- Gradle wrapper (included)

### Commands
```bash
# Run unit tests and Android Lint
./gradlew testDebugUnitTest lintDebug --no-daemon

# Build release APKs (arm64-v8a & armeabi-v7a)
# Without keystore.properties, Gradle falls back to the debug signing config.
./gradlew assembleRelease --no-daemon

# Build signed release bundle (separate invocation disables ABI splits)
./gradlew bundleRelease --no-daemon
```

To sign release builds with your own key, copy `keystore.properties.example` to `keystore.properties` and fill in your credentials. Never commit `keystore/` or `keystore.properties`.

---

## Third-Party Attributions

- **YAMNet** audio event classification model (via Google **MediaPipe Tasks Audio**), licensed under [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0).
- Built with Kotlin, Jetpack Compose, Material 3, AndroidX DataStore, and Jetpack Glance.

---

## Support & Contributing

HearThru is free and open-source. Contributions, bug reports, and translation improvements are welcome; see [CONTRIBUTING.md](CONTRIBUTING.md) and [SECURITY.md](SECURITY.md).

If HearThru helps you stay safe and aware, you can voluntarily support development via [GitHub Sponsors](https://github.com/sponsors/bervictus). The app itself will always remain free of ads and trackers.

## License

Copyright (C) 2026 bervictus

This program is free software: you can redistribute it and/or modify it under the terms of the **GNU General Public License v3.0** as published by the Free Software Foundation. See [LICENSE](LICENSE) for the full text.
