# Gallery

Gallery is an offline Android video library for browsing and playing videos in folders selected by the user. The Android project lives in `VideoTagger/` and is built from that directory by the existing GitHub Actions workflow.

## Current milestone

- Multiple SAF folder sources, persisted across app restarts.
- Background recursive scanning with progress and a manual rescan action.
- Search by filename and filter by source folder.
- Grid and list layouts with name, modified-date, and file-size sorting.
- Asynchronous video thumbnails with a bounded in-memory cache.
- Integrated full-screen Media3 playback following the visible library order.
- Gallery app name and a custom adaptive launcher icon.

The project is still an early foundation. Tags, technical metadata filters, Shorts, Room-backed persistence, file operations, and advanced player preferences remain planned work.

## Build

The GitHub Actions workflow is `.github/workflows/build.yml`. It uses JDK 17, Gradle 8.9, and Android SDK 35, runs `gradle assembleDebug` from `VideoTagger/`, and uploads `VideoTagger-debug`.
