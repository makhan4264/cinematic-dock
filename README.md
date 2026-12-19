# Cinematic Dock

A lightweight native Android TV launcher developed for a Fire TV Cube 3rd Gen running Fire OS 7 / Android 9. Current source version: **0.2.4** (`versionCode 11`). Package: `com.makha.cinematic`.

## Features

- Cinematic Home with a wallpaper, floating glass dock, app-colored focus lighting and soft reflections.
- Gallery Grid with installed-app discovery, Apps / Tools & Files sections, app launching, hiding and custom ordering.
- Multi-app arrangement: pick up an app, reposition it with the D-pad, press OK to place it, select another, and press Back to finish and save. The same flow is available on Home.
- Separate Fire TV Settings and launcher Customize controls.
- Persistent wallpaper, dock, theme, color, focus and motion preferences with Preview / Apply / Cancel.
- Configurable Home-only idle wallpaper mode; no wake lock or sleep override.
- Continue Watching infrastructure remains disabled until supported integrations exist.

The app uses Java and native Android Views, with no third-party runtime dependency, requested permission, root requirement, background service or network access. Android HOME intent support is included. Installing it does not configure Fire TV Home routing automatically.

## Build

The project compiles with Android SDK 35 / build-tools 34.0.0, AGP 8.7.3 and Gradle 8.9. It targets API 28, with API 28 as the minimum. The included Gradle wrapper works with a locally configured SDK and compatible JDK (17 or newer; the original Windows toolchain uses JDK 21).

On Windows, the optional setup script downloads an isolated toolchain into this workspace and accepts Android SDK licenses. Review it before running:

```powershell
.\tools\Setup-Toolchain.ps1
.\tools\Build.ps1
```

Alternatively, configure `JAVA_HOME` and `ANDROID_HOME` for your existing tools, then run:

```powershell
cd launcher
.\gradlew.bat assembleDebug lintDebug
```

Output: `launcher/app/build/outputs/apk/debug/app-debug.apk`.

An ordinary fresh build uses that machine's Android debug signing key. Updating an existing installation requires the original signing key; keys are intentionally excluded from this repository. Keep a separate secure backup of the original key. Do not uninstall an existing launcher to work around a signing mismatch without a recovery plan.

## Validation status

This is a debug-signed prototype, not a store release. The latest recorded build and lint checks passed. Focused local API 28 tests cover multi-app arrangement and idle wallpaper behavior. Full regression and performance testing of the latest version remains pending; older device measurements are not evidence for every subsequent update.

To run the local tests explicitly:

```powershell
.\tools\Build.ps1 -RunTests
.\tools\Test-Core.ps1
```

No device is contacted by these commands. Device-specific installation, Home routing and cleanup scripts are not included.

## Repository scope

This repository contains the Android source, resources, Gradle wrapper and local build/test helpers. Device diagnostics, private configuration backups, screenshots, reference media, local reports, generated APKs, downloaded tools and signing keys remain local and are excluded. Deployment changes to Amazon packages/screensaver settings are not performed by this source project.
