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

---

## What it looks like

| Screen | Purpose |
| --- | --- |
| **Home** | Protection status, protected-app count, setup checklist, quick access to the app picker |
| **Applications** | Searchable list of launchable apps with per-app protection toggles |
| **Settings** | Protection switch, re-lock timing, required/recommended access, privacy and platform notes |
| **Lock screen** | Full-screen "App Locked" surface with fingerprint prompt, PIN fallback, and close-app action |

The app uses a custom pill navigation bar (Home / Apps) and a gear entry point to Settings. All
visuals are drawn with Compose and vector drawables — there are no downloaded fonts or photos.

---

## How protection works

Lockly combines three platform features. There is no AccessibilityService and no hidden screen
scraping.

1. **Foreground detection — `UsageStatsManager`**
   A foreground service (`AppMonitorService`) polls recent usage events roughly every 350 ms while
   the screen is on. It reads package names only: it cannot read screen contents, keystrokes, or
   personal data. Usage access is a special access the user grants in system settings.

2. **Lock presentation — a separate full-screen activity**
   When a protected package becomes the foreground app, `LockActivity` is launched in its own
   task. Android normally restricts background activity starts; granting **Display over other
   apps** (`SYSTEM_ALERT_WINDOW`) is what makes this reliable. The activity uses `FLAG_SECURE` to
   block screenshots and screen recording while it is visible.

3. **Verification — AndroidX BiometricPrompt**
   Android performs the actual fingerprint or device-credential check. Lockly only receives a
   success/failure callback. On Android 11+ the prompt offers `BIOMETRIC_STRONG | DEVICE_CREDENTIAL`
   in one flow. On Android 9–10, Lockly uses the biometric prompt and falls back to
   `KeyguardManager.createConfirmDeviceCredentialIntent` for the PIN/pattern/password path.

After a successful verification the package is authorized **in memory only**. Authorization
survives brief app switches for the configured grace period. Leaving for longer, turning the
screen off, removing the app from the protected set, or killing the process requires a fresh
verification. A failed, cancelled, timed-out, or locked-out attempt never grants access.

### The exact security rules

`AuthorizationPolicy` is a pure Kotlin state machine with no Android dependencies, so the
security-critical decisions are unit tested:

- Only one package can be authorized at a time.
- A protected app without a valid authorization receives `LOCK`.
- An authorized app receives `ALLOW` while it remains foreground.
- Leaving the app starts the re-lock timer. Returning within the timeout cancels the timer.
- Returning at or after the timeout requires a new verification.
- With "Immediately" selected, the next observed transition away and back requires verification.
- Unselecting the currently authorized app immediately revokes its session.
- Unlocking one protected app never unlocks another.
- Back from the lock screen sends the user Home rather than revealing the protected app.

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
- Release APK (unsigned): `app/build/outputs/apk/release/app-release-unsigned.apk`

Install the debug build:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The release build has R8 minification and resource shrinking enabled. Sign it with your own keystore
before distribution:

```bash
./gradlew :app:assembleRelease
apksigner sign --ks /path/to/release.jks \
  --out lockly-release.apk \
  app/build/outputs/apk/release/app-release-unsigned.apk
```

---

## First-run setup

1. **Choose apps** on the Home screen or Apps tab. Toggles save automatically.
2. Open **Settings** and review the access checklist.
3. Grant **Usage access** and **Display over other apps**. Both are required.
4. Make sure the device has a secure lock and ideally an enrolled fingerprint.
5. Turn on **App protection**. The ongoing notification confirms the monitor is running.
6. Open a protected app. Lockly should present the full-screen lock screen within a fraction of a
   second.
7. Verify with a fingerprint or your device PIN. The app opens.
8. Switch away for longer than the selected re-lock interval and return — verification is required
   again.

---

## Samsung / One UI notes

One UI is more aggressive than stock Android about background battery management. Lockly works on
One UI, but these steps make it reliable:

1. **Settings → Apps → Lockly → Battery → Unrestricted.**
   The setup checklist links to the battery exemption dialog.
2. **Settings → Battery → Background usage limits** and confirm Lockly is not in *Sleeping apps* or
   *Deep sleeping apps*. If it is, remove it.
3. Turn off **Put unused apps to sleep** or add Lockly to **Never auto sleeping apps**.
4. Keep the Lockly notification enabled. It is the foreground-service notification Android requires.
5. Do **not** use Samsung's **Force stop** on Lockly, and do not swipe it out of Recents expecting it
   to keep protecting — the service should stay alive thanks to the foreground notification.
6. If your device uses **Secure Folder** or a **work profile**, apps inside those containers are
   managed separately. Lockly does not cover them.
7. After installing a system update, open Lockly once and confirm the status still shows
   *Protection active*.

Samsung's own "App lock" (Secure Folder / device care) is a separate feature. Lockly is an
independent third-party lock.

---

## Architecture

```
app/src/main/java/com/lockly/app
├── LocklyApplication.kt          Application + manual dependency container
├── AppContainer.kt               Repositories, lock manager, protection controller
├── MainActivity.kt               Edge-to-edge Compose host, resumes protection state
├── data/
│   ├── model/InstalledApp.kt
│   ├── preferences/              DataStore preferences + LockRepository
│   └── repository/               Launchable-app discovery (PackageManager)
├── domain/model/LockSettings.kt  Persisted settings, timeout options, normalization
├── monitoring/
│   ├── AppMonitorService.kt      Foreground service: polling, notification, lock launch
│   ├── ForegroundAppDetector.kt  UsageStatsManager event parsing
│   ├── BootReceiver.kt           Restores protection after boot/update
│   └── MonitorRuntime.kt         Observable service state + lock-screen visibility flag
├── security/
│   ├── AuthorizationPolicy.kt    Pure, unit-tested authorization state machine
│   ├── AppLockManager.kt         Process-wide gate shared by service and lock activity
│   ├── BiometricAuthenticator.kt BiometricPrompt wrapper
│   └── ProtectionController.kt   Enable/disable/ensure-state coordination
├── system/
│   ├── ProtectionAccess.kt       Special-access checks and settings intents
│   └── AccessRepository.kt       Observable access snapshot
└── ui/
    ├── LocklyApp.kt              Navigation host + bottom bar
    ├── components/               Background, cards, buttons, toggles, setup checklist, etc.
    ├── dashboard/                Home screen + ViewModel
    ├── applist/                  Searchable app picker + ViewModel
    ├── settings/                 Protection, timing, access, about + ViewModel
    ├── lockscreen/               LockActivity + full-screen Compose lock surface
    ├── navigation/Routes.kt
    ├── theme/                    AMOLED colors, type scale, shapes
    └── ViewModelFactory.kt
```

State flows one way: DataStore → `LockRepository` → ViewModels → Compose. Access state is a
`StateFlow` refreshed on resume and by the service. Authorization state is deliberately not
persisted.

---

## Verification status

Verified locally in this workspace:

- `./gradlew :app:assembleDebug` — **passes**
- `./gradlew :app:testDebugUnitTest` — **passes** (12 `AuthorizationPolicy` unit tests)
- `./gradlew :app:lintDebug` — **passes** with warnings only (dependency update suggestions and
  platform notes)
- `./gradlew :app:assembleRelease` — **passes**, including R8 minification and resource shrinking

**Not verified on hardware.** No physical Samsung device, and no KVM-backed emulator, was
available in this environment. As a result these have not been exercised end to end on a real
device:

- actual fingerprint/PIN prompts and their failure/lockout callbacks
- background activity launch success across One UI versions
- boot restore, battery-optimization behavior, and notification permission flows
- visual layout on specific screen sizes and One UI system bar configurations

Do not treat a successful build as proof that the runtime behavior has been tested on your
Samsung device. Use the checklist below.

### Manual test checklist

- [ ] Fresh install shows the setup checklist and refuses activation without Usage access
- [ ] Granting Usage access is reflected on return from system settings
- [ ] Refuses activation without Display over other apps
- [ ] Refuses activation without a secure screen lock
- [ ] Turning protection on shows the ongoing notification
- [ ] Opening a protected app shows the lock screen, not the app content
- [ ] Fingerprint success returns to the protected app
- [ ] Wrong fingerprint stays on the lock screen and never opens the app
- [ ] Cancel stays locked; Back goes Home
- [ ] Device PIN fallback works (Android 9–10 via Keyguard; 11+ inside BiometricPrompt)
- [ ] After the re-lock interval, leaving and returning requires verification again
- [ ] Brief switch inside the grace period does not re-prompt
- [ ] Unprotecting an app while it is authorized revokes access
- [ ] Screen off then on requires verification
- [ ] Reboot restores protection
- [ ] Force-stopping Lockly disables protection until it is reopened (expected — see limitations)
- [ ] Uninstalling Lockly removes protection entirely (expected)

---

## Known limitations

Lockly is a **privacy speed bump, not a tamper-proof security boundary**. These are platform
limits, not bugs that can be fully fixed in a normal app:

- **Detection is sampled.** Usage events can lag. A protected app may be visible for a fraction of
  a second before the lock screen appears, especially on a cold start.
- **The user is in control.** A device owner can force-stop Lockly, revoke Usage access, uninstall
  it, boot into Safe Mode, or use developer tools. Lockly cannot prevent that without device-owner
  provisioning.
- **No AccessibilityService.** Lockly intentionally does not use accessibility monitoring, so it
  cannot inspect UI content or instantly intercept every window change.
- **Overlay permission matters.** Without Display over other apps, Android may silently block the
  background activity start. Lockly requires it for activation and warns if it is removed.
- **OEM battery managers.** One UI, and similar layers, can kill background services. The
  foreground notification and Unrestricted battery mode are the supported mitigation.
- **Multi-window, split-screen, and picture-in-picture** can expose more than one app at once.
  Lockly targets the most recent foreground package; side-by-side behavior is not a hard boundary.
- **Work profiles and Secure Folder** are separate user spaces and are not covered.
- **Launchers, Settings, and system UI** are intentionally not protected. Lockly also cannot lock
  itself out of its own settings.
- **Android 9–10 credential fallback** is a separate Keyguard screen, not a combined in-prompt
  fallback. Android 11+ uses the unified BiometricPrompt.
- **Clocks and time changes** do not grant access: re-lock timing uses the monotonic
  `SystemClock.elapsedRealtime()`.
- **A compromised or rooted device** can bypass any third-party app lock.
- **Screenshots of a protected app itself** are not blocked by Lockly; only the lock screen has
  `FLAG_SECURE`.

Lockly does not claim to be unhackable, and it does not hide these trade-offs behind marketing
language.

---

## Privacy

- Selections and the re-lock timeout are stored in Preferences DataStore on the device.
- Biometric material never leaves the secure hardware. Lockly receives only success/failure.
- No analytics, ad SDK, account system, or Internet permission.
- Backups are explicitly excluded through `backup_rules.xml` and `data_extraction_rules.xml`.
- The lock screen is excluded from Recents and uses `FLAG_SECURE`.

---

## Troubleshooting

**Protection says "Action needed"**
Usage access, overlay permission, or the screen lock was removed. Open Settings → Access &
reliability and restore it.

**Protected app opens without the lock screen**
Confirm Display over other apps is allowed. On Samsung, also confirm Lockly is Unrestricted and not
in Sleeping apps. Check that the ongoing notification is present.

**The lock screen appears but verification never starts**
Make sure a fingerprint or secure PIN/pattern/password is enrolled. On Android 9–10, use the
"Use device PIN" button. Check that the system biometric service is not locked out after too many
attempts.

**Protection stops after a while**
Android or One UI killed the service. Remove battery restrictions, keep the notification enabled,
and reopen Lockly to restart the monitor. Reboot restore is best-effort and may be denied by the OS.

---

## License

This project was generated as a complete reference implementation. Add your preferred license
before distributing it.
