# Gallery Android app

This Android app is an offline video library built with Kotlin, Jetpack Compose, DocumentFile, and Media3. Minimum Android version is API 26; the project uses Java 17 and compiles against SDK 35.

## Current functionality

- Add and persist multiple folders selected with Android's Storage Access Framework.
- Recursively scan folders away from the UI thread and show scan progress.
- Filter the library by source and search filenames.
- Switch between grid and list layouts.
- Sort by filename, modified date, or file size.
- Load video thumbnails asynchronously and cache them in memory.
- Play videos in the integrated full-screen Media3 player. Next and previous follow the current displayed order.
- Persist folder sources, scanned video records, tags, and video/tag relationships in Room.
- Create, rename, and delete manual tags; assign or remove tags from selected videos in batches.
- Filter videos by selected tags with ANY (OR) or ALL (AND) matching.

Shorts, technical metadata filters, file operations, and advanced playback settings are not implemented yet.

## Build

Run `gradle assembleDebug` from this directory. The repository workflow runs the same command and uploads `app/build/outputs/apk/debug/app-debug.apk` as the `VideoTagger-debug` artifact.
