# Halo Companion (Independent NoiseFit Halo Companion)

An independent, free, privacy-first native Android companion application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, and **Android Bluetooth Low Energy (BLE)** APIs.

> **Engineering Integrity Notice:** This application does **not** fabricate health metrics, invent proprietary BLE command opcodes, or simulate watch-face uploads. Any NoiseFit Halo feature whose proprietary binary protocol is undocumented is explicitly marked as *Protocol Pending / Unverified* rather than mocked.

---

## Verified vs. Unverified NoiseFit Halo Protocol Matrix

### Hardware & Platform Findings
- **SoC Platform:** Realtek single-chip Bluetooth calling smartwatch architecture (typically RTL8763 series) with a **466 × 466 px round AMOLED** display.
- **Companion Ecosystem:** Proprietary NoiseFit / Realtek RTOS firmware. Not supported out-of-the-box by Gadgetbridge.
- **Advertising Behavior:** Does **not** reliably include its 128-bit custom service UUID in initial scan responses, so scanning is intentionally unfiltered and devices are classified conservatively by broadcast name, Realtek company ID (`0x005D`), and advertised services.

### Feature & Protocol Status

| Capability | Protocol / UUID | Status |
|---|---|---|
| BLE Device Scanning & Identification | Android `BluetoothLeScanner` + `NoiseHaloClassifier` | **Implemented (Real BLE)** |
| Connection, Discovery, Timeout & Auto-Reconnect | `BluetoothGatt` with serialized Mutex command queue | **Implemented (Real BLE)** |
| Battery Level | Standard SIG `0x180F` / `0x2A19` (Read + Notify) | **Implemented (if exposed by watch)** |
| Device Information (Model, FW, HW, Serial) | Standard SIG `0x180A` (`0x2A24`–`0x2A29`) | **Implemented (if exposed by watch)** |
| Heart Rate Stream | Standard SIG `0x180D` / `0x2A37` (Notify) | **Implemented (if exposed by watch)** |
| Blood Oxygen (SpO2) | Standard SIG `0x1822` / `0x2A5E`, `0x2A5F` | **Implemented (if exposed by watch)** |
| Watch Time Sync | Standard SIG Current Time `0x1805` / `0x2A2B` | **Implemented (only if exposed writable)** |
| Live GATT Protocol Inspector & Report Export | Discovered live services + `ACTION_SEND` share | **Implemented** |
| Watch Face Gallery, Photo Picker & `.bin` Import | Android Photo Picker (`PickVisualMedia`) + SAF + Room | **Implemented (local library & preview)** |
| Watch Face `.bin` Upload over BLE | Proprietary Realtek RTOS binary transfer | **Blocked / Unverified** (opcodes & checksum validation undocumented) |
| Vendor Service Detection | Community-reported `16186f00-0000-1000-8000-00807f9b34fb` | **Read-only detection (Unverified)** |
| Steps, Distance, Calories, Sleep Stages, Workouts | Proprietary vendor opcodes | **Pending Protocol Verification** |
| Push Call/Message Alerts to Watch | Proprietary vendor opcodes | **Preferences stored locally; watch push pending** |
| Firmware Flashing / OTA | Proprietary Realtek DFU | **Intentionally omitted for device safety** |

---

## Privacy & Permissions
- **No accounts, no cloud servers, no subscriptions, no analytics.**
- All synced telemetry, paired watch metadata, preferences, and custom dials are stored locally via **Room** and **DataStore**.
- Android 12+ requests only `BLUETOOTH_SCAN` (`neverForLocation`) and `BLUETOOTH_CONNECT`.
- Android 11 and lower requests `BLUETOOTH`, `BLUETOOTH_ADMIN`, and `ACCESS_FINE_LOCATION` strictly capped with `maxSdkVersion="30"`.
- Custom photo watch faces use the zero-permission **Android Photo Picker**.
- Optional `.bin` inspection uses the **Storage Access Framework**.

## Build & Testing Instructions
1. Open the project in Android Studio or build via Gradle:
   ```bash
   ./gradlew assembleDebug
   ./gradlew :app:testDebugUnitTest
   ```
2. Install on a physical Android device with Bluetooth LE hardware.
3. Grant **Nearby Devices** permission when prompted and ensure Bluetooth is enabled.
4. Go to the **Device** tab and tap **Scan for Watch**.
5. Pair with your NoiseFit Halo and expand the **GATT Protocol Inspector** to inspect live services and export a shareable GATT report (`text/plain`).

## Next Steps for Protocol Verification
Because proprietary NoiseFit Halo packet formats vary by firmware revision, you can safely capture and verify your watch's exact GATT handles using:
1. This app's **Export GATT Report** feature on the Device tab.
2. Android **Developer Options → Bluetooth HCI snoop log** while using the official companion app, analyzed in Wireshark.

---

## Automated GitHub Releases & In-App Updates

The repository includes `.github/workflows/release-apk.yml` and `.github/workflows/ci.yml`:

### 1. Versioning Scheme (`versionName` & `versionCode`)
- Release tags follow SemVer: `vMAJOR.MINOR.PATCH` (for example `v1.0.0`, `v1.0.1`, `v1.1.0`).
- Gradle automatically derives:
  - `versionName` = `MAJOR.MINOR.PATCH` (e.g., `1.0.1`)
  - `versionCode` = `MAJOR * 10000 + MINOR * 100 + PATCH` (e.g., `10001`), strictly increasing so newer releases always upgrade older installations cleanly.
  - `BuildConfig.GITHUB_REPO` = `${{ github.repository }}` embedded at build time so downloaded release APKs automatically know which GitHub repository to check.

### 2. Required GitHub Repository Secrets (So Newer APKs Upgrade Older Ones)
Android requires every APK upgrade to be signed by the **exact same keystore certificate**. Before triggering your first release:
1. Generate a persistent upload keystore once (keep it safe, never commit it):
   ```bash
   keytool -genkeypair -v -keystore my-upload-key.jks -alias upload \
     -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Base64-encode it:
   ```bash
   base64 -w 0 my-upload-key.jks
   ```
3. In your GitHub repo **Settings → Secrets and variables → Actions**, add:
   - `KEYSTORE_BASE64`: the base64 string of `my-upload-key.jks`
   - `STORE_PASSWORD`: your keystore password
   - `KEY_PASSWORD`: your `upload` key password

### 3. Publishing a Release
- **Automatic on push to `main`/`master`:** Update the root `VERSION` file (e.g., `1.0.0`, `1.0.1`) and push. If `v<VERSION>` does not yet exist on GitHub Releases, **Release Android APK** automatically runs tests, builds `HaloCompanion-v<version>.apk` + `.sha256`, and publishes the release.
- **Or by tag / manual dispatch:** Push a SemVer tag (`git tag v1.0.1 && git push origin v1.0.1`) or run **Actions → Release Android APK → Run workflow**.

### 4. In-App Update Notifications
- On launch (when enabled) or via **Device → App Version & Updates → Check Updates**, the app queries `https://api.github.com/repos/<owner>/<repo>/releases/latest` (zero personal health data is ever sent).
- When a newer SemVer tag is published, the app displays an update banner on **Home**, posts a local Android update notification (if notification permission is granted), and opens the signed `.apk` asset from GitHub Releases for an in-place upgrade.

