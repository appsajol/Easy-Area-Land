# Easy Area — Pro Land Measurement

**Easy Area** is a modern Android land measurement and cadastral surveying application built with Kotlin, Jetpack Compose, and Material 3. It unifies GPS/Satellite map surveying, calibrated Mouza/blueprint measurement, geometric and irregular plot triangulation, exact land-unit conversion, and optional Google Cloud Firestore auto-sync.

---

## Key Features

- **Image / Mouza Map Workspace (Default Launch)**:
  - Includes the bundled high-resolution **Joyra-67** cadastral survey sheet (`assets/joyra_67_mouza.jpg`).
  - Import up to **3 custom blueprints/maps** via Android Photo Picker with automatic smart compression.
  - Deep-zoom and pan canvas with **2-point Scale Calibration** (`1 Chain = 66 ft, 10 Chains = 660 ft`), draggable corner pins, Shoelace area computation, edge length badges (`ft`), and multi-layer parcel totals.
- **Free GPS & Satellite Map Workspace (Zero API Key)**:
  - Uses free **OpenStreetMap** (Standard Street) and **Esri World Imagery + Reference Labels** (Satellite/Hybrid) tiles via OSMDroid—no Google Maps billing or API key required.
  - **My Location** GPS centering and free place search (Android `Geocoder` + OpenStreetMap Nominatim fallback).
  - Tap-to-place draggable markers computing spherical polygon area (Earth radius `6,371,008.8 m`) and Haversine segment distances.
- **Shared 2-Tier Floating HUD & Layers Sheet**:
  - Live Area and Perimeter / `SqFt` readouts with interactive unit selectors and single-line action controls (`Mark`, `Search`/`Calibrate`, `Save`, `Layers` badge, `Add Layer`, `Undo`, `Clear`).
- **Plot Shapes Calculator**:
  - Supports **Square, Rectangle, Triangle** (3 sides Heron & Base/Height), **Trapezoid, Circle**, and **Custom N-Corner Irregular Plots** (triangulated via sides and diagonals using Heron's formula with triangle-inequality validation).
- **Area Unit Converter**:
  - Instant conversion with exact international-foot factors across **Shotok**, **Sq Foot**, **Sq Meter**, **Sq Yard**, **Acre**, **Hectare**, **Katha**, **Bigha (Bengal/Assam)**, **Bigha (Gujarat/Rajasthan)**, **Bigha-Pucca**, **Biswa**, **Guntha**, plus custom user units.
- **Saved Logs & Cloud Auto-Sync**:
  - Offline-first Room & DataStore storage with **View Details** restoration directly back into Map or Image mode.
  - Optional **Google Sign-In** (Jetpack Credential Manager) that auto-syncs measurements, custom units, uploaded maps, and preferences to Cloud Firestore.

---

## For Users: Downloading & Installing the APK

1. Open the repository's **Releases** page on GitHub (`https://github.com/<owner>/<repo>/releases`).
2. Under the latest release, download **`EasyArea-vX.Y.Z.apk`** to your Android phone.
3. Tap the downloaded `.apk` file in your browser downloads or file manager.
4. If prompted, tap **Settings** and enable **"Allow from this source"** (or **"Install unknown apps"**) for your browser or file manager, then tap **Install**.

---

## For Developers: Build, Secrets & Release Setup

### 1. Local Firebase Configuration

Place your Firebase config at `app/google-services.json` (git-ignored). No Maps API key is required.

### 2. Generate a Release Keystore

```bash
keytool -genkeypair -v \
  -keystore release.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

> [!IMPORTANT]
> **Add the RELEASE Keystore SHA-1 Fingerprint!**
> Run `keytool -list -v -keystore release.jks -alias upload` and add the **SHA-1** (and SHA-256) fingerprint to **Firebase Console → Project Settings → Your Android App** so Google Sign-In via Credential Manager works in release APKs.

### 3. GitHub Actions Secrets (Optional for Sideloading, Recommended for Production)

The release workflow works **out of the box** for APK sideloading even before secrets are added (it falls back to `debug.keystore.base64` and builds offline-ready). For production signing and Firebase Google Sign-In, add these secrets under **Repository → Settings → Secrets and variables → Actions**:

| Secret Name | How to Generate / Value |
| --- | --- |
| `KEYSTORE_BASE64` | `base64 -w0 release.jks` (on macOS: `base64 -i release.jks \| tr -d '\n'`) |
| `KEYSTORE_PASSWORD` | Keystore password used with `keytool` |
| `KEY_ALIAS` | Key alias (e.g. `upload`) |
| `KEY_PASSWORD` | Key password used with `keytool` |
| `GOOGLE_SERVICES_JSON_BASE64` | `base64 -w0 app/google-services.json` |

### 4. Releasing a New Version

**Option A — One-Click from GitHub Actions UI (Recommended):**
1. Open **Actions → Build and Release APK → Run workflow** in your GitHub repository.
2. Enter a version name (e.g. `1.0.0`) and keep **Publish APK to GitHub Releases** checked.
3. Once complete, `EasyArea-v1.0.0.apk` is automatically published under **Releases** for mobile download.

**Option B — Push a Version Tag:**
```bash
git tag v1.0.1
git push origin v1.0.1
```

GitHub Actions runs unit tests, builds the minified signed `EasyArea-vX.Y.Z.apk`, uploads a workflow artifact, and publishes the APK directly to GitHub Releases.

---

## Firestore Security Rules

All cloud-synced user data under `/users/{uid}/**` is strictly isolated to the authenticated owner (`request.auth.uid == uid`) with schema validation in `firestore.rules`:

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /{document=**} {
      allow read, write: if false;
    }

    match /users/{userId}/{collection}/{docId} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
    }
  }
}
```

*(See `firestore.rules` in the repository root for the full field-level schema validation rules.)*
