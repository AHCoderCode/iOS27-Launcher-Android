# iOS 27-inspired Android Dashboard

A standalone, lightweight Android dashboard with a Liquid Glass-inspired visual direction. It opens like a normal app and launches installed Android apps through Android's standard launcher intents.

## Important behavior

- This app is **not** registered as the Android HOME launcher.
- It does not replace Android, XOS, the lock screen, notification shade, or system navigation.
- Opening an app from the dashboard starts that app normally.
- Pressing Android Home returns to the device's existing home screen. The dashboard also has a visible **Exit to XOS** button; Android Back closes the dashboard normally.
- It does not request root, internet, accessibility, overlay, contacts, SMS, storage, package-usage, install-package, or unrestricted all-apps permissions.
- It does not include ad SDKs, analytics SDKs, or background services.
- App discovery uses a limited launcher-intent query in the manifest, not `QUERY_ALL_PACKAGES`.

## Features

- Dark, layered glass-style dashboard with a live clock and date.
- Installed-app grid with horizontal swipe paging.
- Four-item quick dock, selected from available installed apps.
- Searchable app library.
- Smooth press and page transitions, with a setting to disable motion.
- Persistent exit control to return to the existing Android home screen.

## Compatibility

- Minimum Android version: Android 8.0 (API 26).
- Built with Android SDK 35.
- The Infinix Note 10 Pro running Android 11 is within the supported Android version range.
- Visual blur is simulated with translucent panels and highlights rather than an always-on GPU blur, to keep rendering lighter on mid-range devices.

## Build

The GitHub Actions workflow at `.github/workflows/android-build.yml` installs the Android SDK and Gradle, runs the manifest safety check, builds an installable debug APK, and uploads it as **iOS27-Dashboard-debug-apk**. Artifacts are retained for 14 days.

The debug APK is a test build, not a Play Store release.

## Safety verification

Run locally from the repository root:

```bash
python3 scripts/verify_manifest.py
```

The check fails if selected high-risk permissions are added or if the app registers the Android HOME category. It is a guardrail, not a malware scanner or proof that every future code change is safe.

## Limitations

This is an Android app inspired by iOS visual patterns, not iOS itself. It cannot reproduce Apple's private system features, system animations, Control Center, notification system, lock screen, or proprietary assets. Hands-on testing on the target phone is still required before calling a release production-ready.
