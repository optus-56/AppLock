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

## How protection works

Lockly's standard monitoring path combines three platform features and does not require enabling
an accessibility service. The project also contains an optional window-event accessibility service;
it does not request access to window content.

1. **Foreground detection — `UsageStatsManager`**
   A foreground service (`AppMonitorService`) targets a 30 ms polling interval while
   the screen is on. It reads package names only: it cannot read screen contents, keystrokes, or
   personal data. Usage access is a special access the user grants in system settings. Query
   time counts toward the polling interval; slow queries and scheduling can exceed that target.
   Android 15+ filters activity-resume events in the system query to avoid transferring unrelated
   events. Older versions use the original query and filter its results locally.
   The effective protected-package set is cached until selections change or the excluded-package
   cache refreshes, avoiding a set allocation on every poll.

2. **Lock presentation — a separate full-screen activity**
   After detecting a protected package, the monitor immediately adds an opaque, touch-blocking
   privacy cover using the existing overlay permission, then launches `LockActivity` in its own
   task. Android normally restricts background activity starts; granting **Display over other
   apps** (`SYSTEM_ALERT_WINDOW`) is what makes this reliable. The activity uses `FLAG_SECURE` to
   block screenshots and screen recording while it is visible. The temporary cover is removed
   after the lock window's first draw. An opaque black starting window also covers activity
   creation. If startup fails or exceeds five seconds, the cover attempts to return Home and
   then removes itself so it cannot leave the phone stuck behind a black window.

3. **Verification — AndroidX BiometricPrompt**
   Android performs the actual face, fingerprint, or device-credential check. Lockly only receives a
   success/failure callback. On Android 11+ the prompt offers `BIOMETRIC_WEAK | DEVICE_CREDENTIAL`
   in one flow. On Android 9–10, Lockly uses the biometric prompt and falls back to
   `KeyguardManager.createConfirmDeviceCredentialIntent` for the PIN/pattern/password path.
   The initial prompt is scheduled with a 100 ms window-attachment delay, reduced from 260 ms.

   `BIOMETRIC_WEAK` accepts Android Class 2 and Class 3 biometrics, allowing enrolled face
   recognition where the manufacturer exposes it to apps. This includes less spoof-resistant
   methods than the previous Class 3-only setting. Android chooses the available methods and
   may require confirmation after recognizing a face. Screen-unlock-only face recognition is
   unavailable to Lockly; fingerprint and device credentials remain alternatives. Lockly does
   not access the camera or implement its own face matching.

   On the tested Samsung, enrolling both face and fingerprint adds a method switch to the
   system prompt. One UI controls which sensor is active; the public biometric API does not
   let Lockly hide this switch or force both sensors to authenticate simultaneously.

After a successful verification the package is authorized **in memory only**. Authorization
survives brief app switches for the configured grace period. Leaving for longer, turning the
screen off, removing the app from the protected set, or killing the process requires a fresh
verification. A failed, cancelled, timed-out, or locked-out attempt never grants access.

Open protected apps through their normal icons, notifications, links, or Recents. Each uses
foreground monitoring and its detection delay. Android does not let an ordinary app pause every
other app's launch or prevent another app from doing background work.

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
│   ├── PrivacyCover.kt           Shared opaque cover during lock-window startup
│   ├── LockAccessibilityService.kt Optional window-event monitor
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
- `./gradlew :app:testDebugUnitTest` — **passes** (17 tests covering authorization, settings, and preferences)
- `./gradlew :app:lintDebug` — **passes** with warnings only (dependency update suggestions and
  platform notes)
- `./gradlew :app:assembleRelease` — **passes**, including R8 minification and resource shrinking

Hardware checks were performed on a Samsung Galaxy A15 5G (SM-A156E), Android 16 / One UI 8.0.5:

- December 6, 2026: protected-app interception, fingerprint and device-PIN success, cancellation
  and Home exit, re-lock timing, screen-off revocation, unprotecting an authorized app, notification
  settings, and reboot restore were exercised. Boot broadcast delivery was delayed by about
  90 seconds before the monitor started automatically.
- December 7, 2026: repeated Brave launches exercised the new privacy cover with accessibility
  disabled. Debug logs confirmed the cover drew at 1080 × 2340 during lock-screen startup and
  was removed after the first lock-window draw; fingerprint success and cancellation were also
  checked. The final release APK was installed and cancellation/Home exit were checked again.
  These checks do **not** prove that
  zero protected-app frames appear before foreground detection.
- December 7, 2026: normal Brave launcher intents were measured before and after the 30 ms
  polling / filtered-query change and reduction of the prompt delay. Across six launches per
  version, median launch-request-to-cover-pre-draw time was 190 ms before and 187 ms after;
  this small difference does not demonstrate a meaningful cover-speed improvement. Median
  lock-activity-creation-to-authentication-request time fell from 394 ms to 247 ms. These are
  debug-log timings from one device, not frame-exposure measurements or guaranteed latency.
  The final release APK was installed and normal-launch interception, cancellation, retry,
  and PIN success were checked. Battery impact and the older-Android query branch remain untested.
- December 7, 2026: the cleanup and new launcher icon were built and the release APK installed.
  Normal Brave interception, cancellation, retry, and device-PIN return to Brave were checked.
  Enrolled face authentication also succeeded: Samsung's face-provider log recorded a successful
  sensor authentication and Brave became the top resumed activity. Android's prompt listed both
  the enrolled face sensor and fingerprint sensor as eligible. The device's protected apps remained
  Brave, Calculator, and Telegram, and notifications remained hidden. Earlier pinned launch
  shortcuts belonging to Lockly were cleared from the device.

Wrong-fingerprint/lockout behavior, Android 9–10 credential fallback, other One UI versions,
and the cover's failure/timeout recovery still need device testing. The failure-injection check
was blocked by this device's restriction on changing the non-exported activity's component state.
Visual zero-frame exposure and battery impact have not been established.

### Manual test checklist

- [ ] Fresh install shows the setup checklist and refuses activation without Usage access
- [ ] Granting Usage access is reflected on return from system settings
- [ ] Refuses activation without Display over other apps
- [ ] Refuses activation without a secure screen lock
- [x] Turning protection on shows the ongoing notification
- [x] Opening a protected app launches the lock screen (initial-frame exposure remains a limitation)
- [x] Fingerprint success returns to the protected app
- [x] Face recognition success on the tested Samsung with an enrolled, app-eligible face sensor
- [ ] Wrong fingerprint stays on the lock screen and never opens the app
- [x] Cancel stays locked; Back goes Home
- [x] Device PIN fallback works on the tested Android 16 device (Android 9–10 still untested)
- [x] After the re-lock interval, leaving and returning requires verification again
- [x] Brief switch inside the grace period does not re-prompt
- [x] Unprotecting an app while it is authorized revokes access
- [x] Screen off then on requires verification
- [x] Reboot restores protection on the tested device, after delayed boot-broadcast delivery
- [ ] Force-stopping Lockly disables protection until it is reopened (expected — see limitations)
- [ ] Uninstalling Lockly removes protection entirely (expected)

---

## Known limitations

Lockly is a **privacy speed bump, not a tamper-proof security boundary**. These are platform
limits, not bugs that can be fully fixed in a normal app:

- **Detection is sampled.** The privacy cover reduces exposure between detection and lock-screen
  rendering. Usage events still arrive after an app resumes; neither the cover nor faster polling
  can guarantee hiding the app's very first frames or Android's preview of that app. Lockly cannot
  change another app's Recents snapshots. A guarantee of authentication before any app content is
  visible requires platform support or control of the app's launch path.
- **Responsiveness has a battery cost.** The 30 ms target checks more often than the previous
  60 ms loop while the screen is on. Battery impact has not been measured; polling stops while
  the screen is off.
- **The user is in control.** A device owner can force-stop Lockly, revoke Usage access, uninstall
  it, boot into Safe Mode, or use developer tools. Lockly cannot prevent that without device-owner
  provisioning.
- **Optional accessibility monitoring.** The existing window-event service is optional. The
  polling path and privacy cover work without it; even window events do not provide a platform
  guarantee of interception before the first frame.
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
Make sure supported face recognition, a fingerprint, or secure PIN/pattern/password is enrolled. On Android 9–10, use the
"Use device PIN" button. Check that the system biometric service is not locked out after too many
attempts.

**Protection stops after a while**
Android or One UI killed the service. Remove battery restrictions, keep the notification enabled,
and reopen Lockly to restart the monitor. Reboot restore is best-effort and may be denied by the OS.

---

## License

This project was generated as a complete reference implementation. Add your preferred license
before distributing it.
