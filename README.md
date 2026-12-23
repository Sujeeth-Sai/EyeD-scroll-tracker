# EyeD

**EyeD** is a calm, minimal, 100% offline Android wellbeing app that tracks how much time you spend scrolling **Instagram Reels** and **YouTube Shorts** — and nothing else.

- **Zero network access:** no `INTERNET` permission, no login, no backend, no ads, no analytics.
- **Targeted detection:** uses a scoped `AccessibilityService` limited strictly to `com.instagram.android` and `com.google.android.youtube`.
- **Privacy by design:** inspects only package names, window class names, and structural resource view IDs. Never reads, stores, or logs messages, captions, usernames, or typed text.
- **Calm, dark-first UI:** Material 3 with Jetpack Compose, full light & dark mode support, home screen widget, CSV export, and gentle (never shaming) wellbeing alerts.

---

## Screenshots

Place real device or emulator captures in [`docs/screenshots/`](docs/screenshots/) using the filenames below, then uncomment the table to display them on GitHub.

<!--
| Today (Light) | Today (Dark) | History | Settings | Onboarding |
| :---: | :---: | :---: | :---: | :---: |
| ![Today Light](docs/screenshots/today_light.png) | ![Today Dark](docs/screenshots/today_dark.png) | ![History](docs/screenshots/history.png) | ![Settings](docs/screenshots/settings.png) | ![Onboarding](docs/screenshots/onboarding.png) |
-->

---

## Key Features

- **Today screen:** circular progress ring (green → amber → red with explicit status label), daily limit subtitle, side-by-side Reels and Shorts split cards (time + videos watched), sessions / longest / average-per-video stats, hourly distribution bar chart, and live `Active` / `Off` tracking status chip.
- **History screen:** Day / Week / Month toggle, comparison vs previous period (e.g., *"18% less than last week"*), stacked Reels/Shorts bar chart with tap-to-filter, and detailed session list.
- **Settings screen:** daily limit slider (10–180 min) with 80% and 100% alerts, continuous scrolling break reminder, theme selector (Dark / Light / System), live permission status, SAF CSV export, Delete All Data, Privacy Policy, and in-memory Detection Debug Screen.
- **Onboarding:** 3 swipeable screens explaining tracking, privacy guarantees, explicit Accessibility consent, live permission checkmarks, and Android 13+ **"Allow restricted settings"** guidance for sideloaded APKs.
- **Home screen widget:** displays today's scrolling time, circular progress ring, and Reels/Shorts split.
- **Reliability:** event-driven with debouncing (no continuous polling), merges pauses under 10 seconds, stops immediately on screen off/lock/app switch, splits sessions cleanly across midnight and timezone changes, and handles reboot via `BOOT_COMPLETED`.

---

## Build & Install

### Requirements
- Android Studio (latest stable) or JDK 17+ with Android SDK 37
- Min SDK: **26** (Android 8.0 Oreo)
- Target SDK: **37**

### Debug Build
```bash
./gradlew :app:assembleDebug
```
Install via ADB:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Sideloaded Install on Android 13+ ("Allow restricted settings")
Because Android restricts Accessibility services for APKs installed outside Google Play:
1. Install EyeD and open it once.
2. When you tap to open Accessibility settings, if the EyeD toggle is greyed out:
   - Open **Android Settings → Apps → EyeD** (or tap **Open App Info** inside EyeD).
   - Tap the **⋮** menu (top-right corner) → **Allow restricted settings**.
   - Confirm with your PIN/biometrics.
3. Return to **Settings → Accessibility → Downloaded apps → EyeD** and turn it on.

### UPI & Banking Apps Compatibility
Many Indian UPI and banking apps (PhonePe, Google Pay, Paytm, YONO, HDFC, etc.) check whether *any* non-system or sideloaded app has an active Accessibility service and block payments while it is enabled — even though EyeD is strictly limited to `com.instagram.android` and `com.google.android.youtube` and cannot see payment apps.

- **One-tap pause:** Open **Settings → Pause for UPI & banking apps** to turn off EyeD's Accessibility service immediately (`disableSelf()`), then tap the **Turn back on** notification when your payment is done.
- **Quick Settings tile:** Pull down the notification shade, tap Edit (pencil icon), and add the **EyeD Pause** tile to toggle off before opening UPI apps without leaving them.

---

## Running Tests

Unit tests cover session timing, `<10s` gap merging, swipe counting & deduplication, midnight rollover splitting, timezone changes, `DetectionEngine` Reels/Shorts filtering (including excluding Home feed, DMs, search, and long-form YouTube videos), and History aggregation/comparisons.

```bash
./gradlew :app:testDebugUnitTest
```

### Manual Verification Checklist
1. Complete onboarding (verify consent checkbox unlocks the Accessibility settings button).
2. Enable EyeD Accessibility and confirm the checkmark updates live and Today shows **Active**.
3. Open **Settings → Detection Debug** after visiting:
   - Instagram Home feed → should show `IDLE` (excluded)
   - Instagram DMs / Search → should show `IDLE` (excluded)
   - Instagram Reels → should show `COUNTING` and increment video count on each swipe
   - YouTube long-form video → should show `IDLE` (excluded)
   - YouTube Shorts → should show `COUNTING` and increment video count on each swipe
4. Turn screen off or switch apps during a session and confirm the timer stops immediately.
5. Add the **EyeD** widget to your home screen and verify it reflects today's time and split.
6. Test **Settings → Export CSV** and confirm a valid CSV opens locally.

---

## Updating Detection Rules

Instagram and YouTube occasionally rename internal resource view IDs. All package names, player view IDs, exclusion IDs, swipe container IDs, and thresholds live in **one single file**:

```
app/src/main/java/com/example/tracking/DetectionConfig.kt
```

Use **Settings → Detection debug screen** in the app to inspect observed structural resource IDs (no text is ever displayed or logged) and copy a snapshot to update `DetectionConfig.kt`.

---

## Release Build Setup

1. Generate an upload keystore (keep it private, never commit it):
   ```bash
   keytool -genkey -v -keystore my-upload-key.jks \
     -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. Export signing environment variables (or configure in your CI/CD secrets):
   ```bash
   export KEYSTORE_PATH=/path/to/my-upload-key.jks
   export STORE_PASSWORD=your_store_password
   export KEY_PASSWORD=your_key_password
   ```
3. Build the signed Android App Bundle (`.aab`) for Google Play:
   ```bash
   ./gradlew :app:bundleRelease
   ```
   Or APK:
   ```bash
   ./gradlew :app:assembleRelease
   ```

---

## Privacy Policy

**Effective date:** December 2026

EyeD is a strictly offline digital wellbeing utility.

- **No network access:** EyeD does not declare the `INTERNET` or `ACCESS_NETWORK_STATE` permissions (both are explicitly removed at manifest merge time).
- **No data collection or sharing:** EyeD has no accounts, no cloud sync, no ads, no analytics, and no third-party SDKs that transmit data. Cloud auto-backup (`allowBackup="false"`) is disabled.
- **AccessibilityService data handling:** Restricted strictly to `com.instagram.android` and `com.google.android.youtube`. EyeD inspects only package names, window class names, structural view resource IDs, and scroll indices/deltas. It **never** reads, stores, or logs text content, messages, comments, captions, usernames, or keystrokes.
- **Local storage:** Session summaries (`app`, `start_time`, `end_time`, `duration`, `video_count`, `date`, `hour_of_day`, `timezone`) are stored exclusively in an on-device Room database.
- **User control:** You may disable tracking anytime in Android Accessibility Settings, export your records as CSV via the Android Storage Access Framework, or permanently delete all data inside **Settings → Delete all data**.

---

## Google Play Store Accessibility Declaration Draft

Use the following answers when completing the Accessibility API declaration form in Google Play Console:

- **Does your app use the AccessibilityService API?** Yes.
- **App category / core functionality:** Digital Wellbeing / Screen-time tracking utility.
- **Why does your app need AccessibilityService?**
  > EyeD helps users understand and reduce excessive short-form video scrolling by tracking time and video swipes strictly inside the **Instagram Reels** and **YouTube Shorts** players — excluding regular feeds, direct messages, search, and long-form videos. Standard `UsageStatsManager` only reports total foreground time for Instagram or YouTube as a whole and cannot distinguish Reels/Shorts from messaging or educational long-form video.
- **What data is accessed?**
  > Only structural metadata (`packageName`, `className`, `viewIdResourceName`, and scroll event indices/deltas) strictly from `com.instagram.android` and `com.google.android.youtube` via `android:packageNames` in the service config. EyeD never accesses, reads, stores, transmits, or logs user text, messages, captions, usernames, or screen contents.
- **Is any data collected or transmitted off-device?**
  > No. EyeD declares zero network permissions (`INTERNET` is explicitly removed) and stores only numeric session totals locally on the device.
- **Prominent Disclosure & Consent:**
  > Before opening Android Accessibility settings, EyeD displays a dedicated onboarding screen explaining exactly what is and isn't read and requires explicit user checkbox consent. Users can revoke consent and delete all local data at any time.
- **Is the app claiming to be an accessibility tool for users with disabilities?**
  > No (`isAccessibilityTool="false"`).
