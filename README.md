# SitePilot

**100% offline, zero-cloud, peer-to-peer field inspection and snag-reporting Android app** built in Kotlin, Jetpack Compose (Material 3), Room (SQLite), CameraX, LiteRT-LM (Gemma 3 1B-IT), Sherpa-ONNX (Whisper `tiny.en` int8), and Google Nearby Connections (`P2P_CLUSTER`).

---

## Key Capabilities

- **Zero-Cloud Architecture:** Explicitly removes `android.permission.INTERNET` and disables cleartext traffic. All data stays locally on-device in SQLite (Room) and syncs peer-to-peer over Wi-Fi Direct + Bluetooth.
- **On-Device Capture Pipeline:**
  - CameraX defect photography auto-oriented via EXIF, scaled to `<= 1024 px`, JPEG-compressed (`<= 300 KB`), and SHA-256 hashed.
  - Compass azimuth (`TYPE_ROTATION_VECTOR` with accelerometer/magnetometer fallback) and last-known GPS stamp (2 s timeout, nullable underground).
- **Sequential Offline AI Pipeline (RAM & Thermal Safe):**
  - **Speech-to-Text:** Sherpa-ONNX 2.0.4 (`tiny.en` int8 Whisper) running 16 kHz mono PCM, with Android offline `SpeechRecognizer` fallback when model files are absent.
  - **Structured Extraction:** LiteRT-LM (`com.google.ai.edge.litertlm:litertlm-android:0.21.0`) running `gemma-3-1b-it.litertlm` (GPU → CPU fallback, 3-minute idle unload), with deterministic heuristic fallback.
  - STT native resources are released before LLM inference starts so both models never compete for RAM.
- **Store-and-Forward Multi-Hop P2P Mesh:**
  - `Strategy.P2P_CLUSTER` foreground service (`connectedDevice`) exchanges batched ticket manifests, diffs missing/newer tickets and photos, transfers photos via `Payload.fromFile`, and merges conflicts via Last-Write-Wins (`updatedAtEpochMs`).
  - Late-2026 radio state guard prompts users to toggle Wi-Fi and Bluetooth ON while keeping Airplane Mode enabled.
- **Offline Accounts, Multi-Profile Shared Phones & Tamper Evidence:**
  - Supports **multiple local profiles on a single shared phone** with quick account switching, profile editing, and local **PBKDF2WithHmacSHA256** salted PIN hashing (5-attempt lockout cooldown).
  - Each profile owns a non-exportable **Android Keystore ECDSA P-256 (`secp256r1`)** signing key. Ticket creations and Supervisor `RESOLVED` sign-offs are signed using length-prefixed canonical UTF-8 payloads and verified locally (`VERIFIED` / `UNSIGNED` / `INVALID`) — tampered payloads and unsigned overwrites are rejected.
  - **Site / Crew Code scoping** isolates sync traffic at discovery, connection, manifest, and merge layers.
  - **Role-gated approvals:** Only `SUPERVISOR` profiles (plus PIN if configured) can mark tickets `RESOLVED` or reopen resolved tickets.
- **Offline A4 PDF Reports:** Generates multi-page shift inspection reports via Android `PdfDocument` with photos, compass/GPS stamps, roles, Keystore badge fingerprints, and signature verification status, shared via `FileProvider`.
- **Daylight Enterprise UI:** Warm architectural linen & sandstone palette, heritage terracotta & forest pine accents, crisp hairline cards, tabular numerals, smooth transitions, and a toggleable **Proof Telemetry Bar** (`Offline Verified`, `Peers`, `AI latency`, `Battery Temp`, `App RAM`).

---

## Project Setup

### Prerequisites
- Android Studio (AGP `9.5.3`, Gradle `9.6.0`, Kotlin `2.4.21`, JDK `17+` target / `25` daemon)
- Android `minSdk 29` (Android 10+), `compileSdk 37`, `targetSdk 37`

### Optional On-Device AI Provisioning
Large binaries and third-party model weights are excluded from Git:

1. **Sherpa-ONNX Runtime (`.aar` compiled into APK):**
   - Download `sherpa-onnx-2.0.4.aar` from [k2-fsa/sherpa-onnx Releases](https://github.com/k2-fsa/sherpa-onnx/releases) and place it at `app/libs/sherpa-onnx-2.0.4.aar`.
2. **Gemma 3 1B-IT (`.litertlm` pushed to device):**
   - Accept the Gemma license at [litert-community/Gemma3-1B-IT](https://huggingface.co/litert-community/Gemma3-1B-IT), download `Gemma3-1B-IT_multi-prefill-seq_q4_ekv4096.litertlm`, and rename it to `gemma-3-1b-it.litertlm`.
3. **Whisper `tiny.en` int8 STT Model (pushed to device):**
   - Download `sherpa-onnx-whisper-tiny.en.tar.bz2` from [k2-fsa/sherpa-onnx `asr-models`](https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-whisper-tiny.en.tar.bz2), extract `tiny.en-encoder.int8.onnx`, `tiny.en-decoder.int8.onnx`, and rename `tiny.en-tokens.txt` to `tokens.txt`.

Push models once per device (after installing the debug APK):

```bash
adb shell "run-as com.chanakya4code.sitepilot mkdir -p files/models/llm files/models/stt"
adb push gemma-3-1b-it.litertlm /data/local/tmp/
adb shell "run-as com.chanakya4code.sitepilot cp /data/local/tmp/gemma-3-1b-it.litertlm files/models/llm/"
adb push tiny.en-encoder.int8.onnx tiny.en-decoder.int8.onnx tokens.txt /data/local/tmp/
adb shell "run-as com.chanakya4code.sitepilot cp /data/local/tmp/tiny.en-encoder.int8.onnx /data/local/tmp/tiny.en-decoder.int8.onnx /data/local/tmp/tokens.txt files/models/stt/"
adb shell "rm -f /data/local/tmp/gemma-3-1b-it.litertlm /data/local/tmp/tiny.en-encoder.int8.onnx /data/local/tmp/tiny.en-decoder.int8.onnx /data/local/tmp/tokens.txt"
```

---

## Build & Verify

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --no-configuration-cache
```

## Two-Phone Offline Verification Checklist

1. Install `app/build/outputs/apk/debug/app-debug.apk` on both phones and grant Camera, Microphone, Location, Bluetooth, and Nearby Wi-Fi permissions.
2. Complete first-launch local profile setup on both phones (use the same **Site Code**, e.g. `SITE-B2`, or leave both blank for open sync).
3. Turn **Airplane Mode ON** on both phones, then toggle **Wi-Fi ON** and **Bluetooth ON** (do not connect to any router).
4. Verify the telemetry bar shows `Offline Verified` and `Peers: 1` within ~5–10 seconds.
5. Capture a photo + voice snag on Phone A and tap **Save & Broadcast to Crew**.
6. Verify the ticket and photo appear automatically on Phone B with a **Verified** signature badge.
7. Under a **Supervisor** profile on Phone B, tap **Mark Resolved & Sign Off** (+ PIN if set) and verify status propagates back to Phone A.
8. Tap **Export PDF** inside **Nearby Mesh & Reports** to generate and share the signed A4 inspection report.
