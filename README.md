# SitePilot

**100% offline, zero-cloud, peer-to-peer field inspection and snag-reporting Android app** built by **Team Chanakya4Code** (Aditya Chaudhari & Kartik Choube).

SitePilot is engineered for construction basements, metro tunnels, mines, and remote industrial sites where cellular signal stops. Every workflow — photo hashing, multilingual voice transcription, LLM ticket structuring, cryptographic signing, multi-hop relay sync, and PDF reporting — runs natively on standard Android devices with **no internet permission** and **no cloud backend**.

---

## How It Works

```mermaid
flowchart LR
    A["1. Capture\nPhoto + Compass/GPS\n+ Auto-Detect Voice"] --> B["2. Local AI\nWhisper Small int8\n→ Gemma 3 1B-IT"]
    B --> C["3. Hash & Sign\nSHA-256 Digest\n+ Keystore ECDSA"]
    C --> D["4. Multi-Hop Relay\nNearby P2P_CLUSTER\n(Wi-Fi Direct + BT)"]
    D --> E["5. Govern & Export\nSupervisor PIN Sign-Off\n+ A4 PDF Report"]
    E -. "Signed status sync back" .-> D
```

---

## Key Capabilities

- **Strict Zero-Cloud Guarantee:** Explicitly removes `android.permission.INTERNET` via `tools:node="remove"` and enforces `usesCleartextTraffic="false"`. All records live locally in Room (SQLite) and synchronize solely peer-to-peer.
- **On-Device Capture Pipeline:**
  - CameraX defect photography auto-oriented via EXIF, scaled to `<= 1024 px`, JPEG-compressed (`<= 300 KB`), and **SHA-256** hashed.
  - Compass bearing (`TYPE_ROTATION_VECTOR` with accelerometer/magnetometer fallback) and optional last-known GPS stamp (gracefully nullable underground).
- **Multilingual Auto-Detect Voice → Structured English Ticket (Sequential Edge AI):**
  - Speak naturally in **English, Hindi, Hinglish, Marathi, or Kannada** — **no spoken-language selector required**.
  - **Stage 1 — Speech-to-Text:** **Sherpa-ONNX 2.0.4** running **Whisper Small (`int8`)** multilingual (`small-encoder.int8.onnx`, `small-decoder.int8.onnx`, `tokens.txt`), 16 kHz mono PCM, with Android offline `SpeechRecognizer` / manual input fallback.
  - **Stage 2 — Structured Extraction:** **LiteRT-LM `0.21.0`** running **`gemma-3-1b-it.litertlm`** outputs clean **English** fields (`Title`, `Severity`, `Trade / Category`, `Location`, `Action Required`, `Technical Description`), backed by a deterministic keyword & location-normalization fallback guard.
  - **Sequential Memory Safety:** Native STT resources are released before LLM inference loads so both models never compete for RAM or spike device thermals.
- **4-Language App UI Localization:**
  - Switch menus and labels instantly between **English (`EN`)**, **Hindi (`हिन्दी`)**, **Marathi (`मराठी`)**, and **Kannada (`ಕನ್ನಡ`)** from the home header dropdown while ticket records stay standardized in English.
- **Store-and-Forward Multi-Hop P2P Mesh:**
  - Google Nearby Connections (`Strategy.P2P_CLUSTER`) over Wi-Fi Direct + Bluetooth in a `connectedDevice` foreground service — **works with Airplane Mode ON** (Wi-Fi & Bluetooth enabled, no router or cell tower).
  - **Multi-hop pass-on relay** forwards signed tickets and photos across rooms/floors (e.g., `Basement B2 → Crew P2 → Engineer P3 → Supervisor P4`).
  - **Integrity-first forwarding & loop prevention:** Late-arriving photos trigger relay only after SHA-256 verification succeeds, and `excludeEndpointId` stops sender bounce-backs.
  - **Site / Crew Code scoping** isolates sync traffic between teams at discovery, connection, manifest, and merge layers.
- **Offline Identity, Shared-Phone Multi-Profile & Tamper Evidence:**
  - Create multiple local profiles on a single shared phone with fast account switching and salted **`PBKDF2WithHmacSHA256`** PIN locking.
  - Each profile holds a non-exportable **Android Keystore ECDSA P-256** signing key. Ticket creations and Supervisor `RESOLVED` approvals are signed over canonical UTF-8 payloads and verified locally (`Verified` / `Unsigned` / `Invalid`).
  - **Role-gated sign-off:** `INSPECTOR` and `ENGINEER` profiles capture and mark progress; only `SUPERVISOR` profiles (+ PIN when set) can mark tickets `Resolved` or reopen them.
- **Offline A4 PDF Reports:** Generates single-ticket and full-shift inspection reports using Android `PdfDocument` (photos, metadata, Keystore badge fingerprints, SHA-256 digests, and approval signatures), shared via `FileProvider`.
- **Daylight Industrial Design:** Glare-free warm linen & sandstone palette with heritage terracotta, deep forest pine, and ochre accents, plus a toggleable **Proof Telemetry Bar** (`Radios Active` / `Offline Verified`, `Peers`, `AI` state, battery `Temp`, and `RAM`).
- **Self-Contained First-Launch Provisioning:** When built with `-PbundleModels=true`, `BundledModelExtractor` unpacks bundled model assets into `filesDir/models/` once on first launch using a 1 MB buffer, `StatFs` free-space check, atomic `.tmp` rename, and `bundle_manifest.txt` size verification.

---

## Tech Stack

| Layer | Technology / Version |
| --- | --- |
| Language & Build | Kotlin `2.4.21` · AGP `9.5.3` · Gradle `9.6.0` · KSP `2.3.4` · JVM target `17` |
| Android SDK | `minSdk 29` (Android 10+) · `compileSdk 37` · `targetSdk 37` |
| UI & Navigation | Jetpack Compose (BOM `2026.02.01`, Material 3) · Navigation Compose `2.10.2` · Coil `2.7.0` |
| Persistence | Room `2.8.5` (SQLite, exported schema v2) · `kotlinx.serialization` `1.9.0` |
| Capture & Sensors | CameraX `1.7.0` · ExifInterface `1.4.2` · Play Services Location `21.4.0` · `SensorManager` |
| On-Device AI | Sherpa-ONNX `2.0.4` (`whisper-small int8`) · LiteRT-LM `0.21.0` (`gemma-3-1b-it.litertlm`) |
| P2P Transport | Google Play Services Nearby `19.3.0` (`Strategy.P2P_CLUSTER`) |
| Security & Export | Android Keystore (`ECDSA P-256`) · `PBKDF2WithHmacSHA256` · `SHA-256` · Android `PdfDocument` |

---

## Repository Structure

```text
app/
├── schemas/                 # Exported Room database schema (v2)
├── src/main/
│   ├── AndroidManifest.xml  # INTERNET removed; Camera, Audio, BT/Wi-Fi Nearby permissions
│   ├── keepRules/           # R8 keep rules for Room, serialization, Sherpa-ONNX & LiteRT-LM
│   ├── res/                 # Adaptive icons, themes & localized strings (en, hi, mr, kn)
│   └── java/com/chanakya4code/sitepilot/
│       ├── ai/              # Whisper Small STT, Gemma 3 1B LLM, sequential coordinator, BundledModelExtractor
│       ├── data/            # Room entities/DAOs, protocol models & repositories
│       ├── di/              # Manual DI container (AppContainer)
│       ├── export/          # Native offline A4 PDF exporter
│       ├── hardware/        # Image compression + SHA-256, compass, GPS & telemetry monitor
│       ├── mesh/            # NearbyMeshManager, MeshProtocolHandler (multi-hop relay), foreground service
│       ├── security/        # Keystore ECDSA manager, PBKDF2 PIN hasher, canonical payload verifier
│       └── ui/              # Compose screens (Feed, Capture, Detail, Mesh Radar, Profile) & EN/HI/MR/KN i18n
└── src/test/                # Unit tests (relay, security, prompt extraction, localization, utilities)
```

> Large binaries, signing keys, and third-party model weights (`*.apk`, `*.aar`, `*.onnx`, `*.litertlm`, `*.jks`, `keystore.properties`, `/models_staging/`, `/release_dist/`, `/pitch_deck/`) are intentionally excluded from Git.

---

## Build, AI Provisioning & Verification

### 1. Required On-Device AI Files

1. **Sherpa-ONNX Runtime (`.aar` compiled into APK):**
   Download `sherpa-onnx-2.0.4.aar` from [k2-fsa/sherpa-onnx Releases](https://github.com/k2-fsa/sherpa-onnx/releases) and place it at `app/libs/sherpa-onnx-2.0.4.aar`.
2. **Gemma 3 1B-IT (`.litertlm`):**
   Accept the license at [litert-community/Gemma3-1B-IT](https://huggingface.co/litert-community/Gemma3-1B-IT), download `Gemma3-1B-IT_multi-prefill-seq_q4_ekv4096.litertlm`, and rename it to `gemma-3-1b-it.litertlm`.
3. **Whisper Small `int8` Multilingual STT Model:**
   Download `sherpa-onnx-whisper-small.tar.bz2` from [k2-fsa/sherpa-onnx `asr-models`](https://github.com/k2-fsa/sherpa-onnx/releases), extract `small-encoder.int8.onnx`, `small-decoder.int8.onnx`, and rename `small-tokens.txt` to `tokens.txt`.

> For standalone bundling, place the LLM at `models_staging/llm/gemma-3-1b-it.litertlm` and the three STT files at `models_staging/stt/`.

### 2. Build Commands

**Development build (push models once via `adb`):**

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --no-configuration-cache
```

Push models after installing the debug APK:

```bash
adb shell "run-as com.chanakya4code.sitepilot mkdir -p files/models/llm files/models/stt"
adb push gemma-3-1b-it.litertlm /data/local/tmp/
adb shell "run-as com.chanakya4code.sitepilot cp /data/local/tmp/gemma-3-1b-it.litertlm files/models/llm/"
adb push small-encoder.int8.onnx small-decoder.int8.onnx tokens.txt /data/local/tmp/
adb shell "run-as com.chanakya4code.sitepilot cp /data/local/tmp/small-encoder.int8.onnx /data/local/tmp/small-decoder.int8.onnx /data/local/tmp/tokens.txt files/models/stt/"
adb shell "rm -f /data/local/tmp/gemma-3-1b-it.litertlm /data/local/tmp/small-encoder.int8.onnx /data/local/tmp/small-decoder.int8.onnx /data/local/tmp/tokens.txt"
```

**Standalone APK (models bundled inside `arm64-v8a` release APK):**

Configure a local `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`), then run:

```powershell
.\gradlew.bat :app:assembleRelease -PbundleModels=true --no-configuration-cache
```

*(Pass `-PcompressModels=true` as well to DEFLATE-compress model weights inside the APK.)*

> Release builds currently keep R8 shrinking disabled (`isMinifyEnabled = false`, `optimization { enable = false }`) for compatibility with AGP 9.x and reflection-loaded native/serialization boundaries.

---

## Multi-Phone Offline Verification Checklist

1. Install SitePilot on 2–4 Android phones and grant Camera, Microphone, Location, Bluetooth, and Nearby Wi-Fi permissions.
2. Create local profiles on each phone using the same **Site Code** (e.g., `SITE-B2`), or leave blank for open sync. Assign at least one **Supervisor** profile (with optional PIN).
3. Enable **Airplane Mode** on every phone, then turn **Wi-Fi ON** and **Bluetooth ON** (do not connect to a router).
4. Open **Nearby Mesh & Reports** and confirm peer discovery (`Peers >= 1`).
5. On Phone 1, tap **New Snag**, take a photo, record a voice note in English, Hindi, Hinglish, Marathi, or Kannada, let **Whisper Small → Gemma 3 1B** structure the English ticket, and tap **Save & Broadcast to Crew**.
6. Verify the ticket and SHA-256-verified photo propagate across nearby phones (including multi-hop relay when end phones are spaced out of direct range).
7. On the **Supervisor** profile, tap **Sign Off with PIN & Resolve**, confirm the signed update syncs back, and tap **Export PDF** to generate the shareable A4 report.

---

## Team

**Team Chanakya4Code** — Aditya Chaudhari & Kartik Choube
