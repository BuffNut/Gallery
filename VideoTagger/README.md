# VideoTagger

A small Android prototype for browsing local video folders. This is an early scaffold, not the complete feature set previously discussed.

## Build with GitHub Actions

The included workflow at `.github/workflows/build.yml` builds a debug APK on every push and on manual workflow dispatch. After a successful run, download the `VideoTagger-debug` artifact from the Actions run page and extract `app-debug.apk`.

## Current prototype functionality

- Select a folder using Android's system folder picker.
- Recursively scan that folder and its subfolders for common video formats.
- Display detected videos in a simple list.
- Open a selected video in an installed video player.

## Not yet implemented

Manual tag assignment, metadata filters, Shorts feed and watched-state database, grid/list modes, sorting controls, per-folder playback behavior, in-app Media3 player, file operations, duplicate detection, and the complete settings interface remain future work.

Minimum Android version: Android 8.0 (API 26). Compile SDK: 35. JDK: 17. Gradle: 8.9.
