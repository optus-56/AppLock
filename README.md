# Lockly

**Your apps. Your eyes only.**

Lockly is a native Android app locker built with Kotlin, Jetpack Compose, and Material 3. It
guards the apps you choose with the device's real biometric or screen-lock verification, then
steps out of the way until the next time the app needs to be unlocked.

- AMOLED-first dark interface with lavender, violet, and blue accents
- Full-screen lock experience with a pulsing fingerprint and success animation
- App picker with search, multi-select toggles, and clear protected states
- Configurable re-lock timing: immediately, 15 s, 30 s (default), 1 min, or 5 min
- No account, no network permission, no analytics, and no biometric data stored by Lockly
- Custom lavender lock-and-L launcher icon with a matching monochrome themed icon

---

## What it looks like

| Screen | Purpose |
| --- | --- |
| **Home** | Protection status, protected-app count, setup checklist, quick access to the app picker |
| **Applications** | Searchable list of launchable apps with per-app protection toggles |
| **Settings** | Protection switch, re-lock timing, required/recommended access, privacy and platform notes |
| **Lock screen** | Full-screen "App Locked" surface with system biometric prompt, PIN fallback, and close-app action |

The app uses a custom pill navigation bar (Home / Apps) and a gear entry point to Settings. All
visuals are drawn with Compose and vector drawables — there are no downloaded fonts or photos.

---

## Requirements

- Android **9.0 (API 28)** or newer
- A secure screen lock: PIN, pattern, password, or enrolled biometric
- **Usage access** (required)
- **Display over other apps** (required for reliable locking)
- Notifications and an unrestricted battery setting (recommended)

Lockly refuses to activate when the required access is missing rather than pretending to protect
apps.

### Permissions used

| Permission | Why |
| --- | --- |
| `PACKAGE_USAGE_STATS` | Detect foreground app changes. Read-only package names. |
| `SYSTEM_ALERT_WINDOW` | Show the lock screen above the protected app from a background service. |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE` | Keep the monitor alive with a visible notification. |
| `POST_NOTIFICATIONS` | Show the ongoing protection notification on Android 13+. |
| `USE_BIOMETRIC` | Invoke the platform biometric prompt. |
| `RECEIVE_BOOT_COMPLETED` | Restore protection after a reboot. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Offer the user Samsung's "Unrestricted" battery mode. |
| `VIBRATE` | Reserved for lock-screen feedback. |

There is **no `INTERNET` permission**. Lockly cannot upload anything.

---

## Building

### Toolchain used for verification

- JDK 21 (JDK 17 also works; the project targets Java 17 bytecode)
- Android SDK Platform 36 and Build-Tools 36.0.0
- Gradle 8.14.3 (wrapper included)
- Android Gradle Plugin 8.13.2
- Kotlin 2.2.20
- Jetpack Compose BOM 2025.10.01
- `compileSdk = 36`, `targetSdk = 36`, `minSdk = 28`

The dependency set is intentionally pinned to versions that build against SDK 36 with AGP 8.x.
The newest AndroidX releases (for example core 1.19.1 and Compose 2026.12.00) require AGP 9.1+
and `compileSdk 37`.

### Commands

```bash
export JAVA_HOME=/path/to/jdk21
export ANDROID_HOME=/path/to/Android/Sdk

./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:assembleRelease
```

Artifacts:

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Local release APK: `app/build/outputs/apk/release/app-release.apk` (currently signed with the project's debug key)

Install the debug build:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The release build has R8 minification and resource shrinking enabled. Configure your own release
signing key before distribution; the current Gradle configuration uses debug signing for local
device testing. For example, to sign a release artifact with your own keystore:

```bash
./gradlew :app:assembleRelease
apksigner sign --ks /path/to/release.jks \
  --out lockly-release.apk \
  app/build/outputs/apk/release/app-release.apk
```

---

## First-run setup

1. **Choose apps** on the Home screen or Apps tab. Toggles save automatically.
2. Open **Settings** and review the access checklist.
3. Grant **Usage access** and **Display over other apps**. Both are required.
4. Make sure the device has a secure lock; optionally enroll a supported face or fingerprint.
5. Turn on **App protection**. The ongoing notification confirms the monitor is running.
6. Open a protected app. Lockly should present the full-screen lock screen within a fraction of a
   second.
7. Verify with a supported face, fingerprint, or your device PIN. The app opens.
8. Switch away for longer than the selected re-lock interval and return — verification is required
   again.

---
