# Gallery Android app

This Android app is an offline video library built with Kotlin, Jetpack Compose, DocumentFile, and Media3. Minimum Android version is API 26; the project uses Java 17 and compiles against SDK 35.

## Current functionality

- Add and persist multiple folders selected with Android's Storage Access Framework.
- Optionally scan shared internal storage directly after granting Android's All files access permission; SAF folder selection remains available as a fallback.
- Include or exclude individual subfolders in each source, with an automatic rescan after changes.
- Recursively scan folders away from the UI thread and show scan progress.
- Reuse cached metadata for unchanged files and deduplicate overlapping folder sources.
- Filter the library by source and search filenames.
- Switch between grid and list layouts.
- Adjust the minimum grid tile size.
- Sort by filename, modified date, file size, duration, or resolution.
- Load video thumbnails asynchronously and cache them in memory.
- Play videos in the integrated full-screen Media3 player. Next and previous follow the current displayed order.
- Persist folder sources, scanned video records, tags, and video/tag relationships in Room.
- Create, rename, and delete manual tags; assign or remove tags from selected videos in batches.
- Filter videos by selected tags with ANY (OR) or ALL (AND) matching.
- Edit tags on an individual video directly from its card or row.
- Cache duration, dimensions, and audio presence, with orientation/audio/resolution filters and metadata sorting.
- Store aspect ratio and display generated technical tags separately from custom manual tags.
- Fall back to an extracted video frame when the folder provider has no thumbnail.
- Browse a vertical Shorts feed with saved duration, orientation, folder, and tag filters.
- Persist Shorts watched state, with a reset action and a prompt when unseen videos run out.
- Save playback positions, set playback speed and repeat, lock controls, and configure seek/brightness/volume gestures.
- Choose which file details, tags, folder, and progress appear in the player info panel.
- Keep Shorts immersive with hidden navigation and tap-to-reveal video information and controls.
- Configure each source to play the next video, repeat the current video, or stop at the end.
- Rename, move, or delete selected files through the folder provider, with confirmation before deletion.
- Find exact duplicates from the Folders screen; compare same-size files by SHA-256, then review groups manually.
- Navigate Folders, Shorts, and Tags from the bottom bar; open videos inside Folders and return with Back; open Settings from the toolbar.
- Browse folders first, then switch to a compact three-column thumbnail grid or list with a consistent dark Material 3 theme.

File operations depend on the capabilities of each Android folder provider. Deleting files in direct internal storage is permanent and requires confirmation.

## Build

Run `gradle assembleDebug` from this directory. The repository workflow runs the same command and uploads `app/build/outputs/apk/debug/app-debug.apk` as the `VideoTagger-debug` artifact.
