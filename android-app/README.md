# Our Player Android MVP

Minimal Android player shell using the Audio Engine native library.

## Build

The repository workflow builds the debug APK with GitHub Actions. It checks out
the engine's git submodules, runs initialize_files.py, installs Android SDK/NDK
and builds from this directory.

## Current MVP scope

- Android application shell and local audio document picker.
- Native C++ bridge to the engine's C ABI.
- Basic play, pause, stop and playback-state display.
- No custom DSP effects yet.
- USB DAC selection and background media service are subsequent milestones.

The app intentionally starts with the engine's default AAudio output. USB routing
will be added after the first successful APK build and playback smoke test.
