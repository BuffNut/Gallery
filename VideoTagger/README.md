# VideoTagger

A small Android prototype for browsing local video folders. This is an early scaffold, not the complete feature set previously discussed. Current prototype version: 0.2.0.

## Build with GitHub Actions

The included workflow at `.github/workflows/build.yml` builds a debug APK on every push and on manual workflow dispatch. After a successful run, download the `VideoTagger-debug` artifact from the Actions run page and extract `app-debug.apk`.

## Current prototype functionality

- Select a folder using Android's system folder picker.
- Recursively scan that folder and its subfolders for common video formats.
- Display detected videos in a simple list.
- Play videos inside the app in a full-screen Media3 player.
- Tap the video to show or hide controls.
- Previous/next controls and automatic next-video playback follow the displayed alphabetical library order.
- Seek bar, elapsed/total time, and in-session playback-position memory.

## Not yet implemented

Manual tag assignment, metadata filters, Shorts feed and watched-state database, grid/list modes, sorting controls, per-folder playback behavior, advanced player settings (speed, loop, configurable gestures and persistent playback position), file operations, duplicate detection, and the complete settings interface remain future work.

Minimum Android version: Android 8.0 (API 26). Compile SDK: 35. JDK: 17. Gradle: 8.9.
