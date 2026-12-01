# Gallery

Gallery is an offline Android video library for browsing and playing videos in folders selected by the user. The Android project lives in `VideoTagger/` and is built from that directory by the existing GitHub Actions workflow.

## Current milestone

- Multiple SAF folder sources, persisted across app restarts.
- Optional direct scanning of shared internal storage with Android's All files access permission; SAF folder selection remains available as a fallback.
- Background recursive scanning with progress and a manual rescan action.
- Persistent per-source subfolder include/exclude rules; changing a rule refreshes the library.
- Incremental record updates that reuse cached metadata for unchanged videos and deduplicate overlapping sources.
- Search by filename and filter by source folder.
- Grid and list layouts with name, modified-date, and file-size sorting.
- Adjustable grid tile size.
- Asynchronous video thumbnails with a bounded in-memory cache.
- Integrated full-screen Media3 playback following the visible library order.
- Gallery app name and a custom adaptive launcher icon.
- Room-backed persistence for folder sources, scanned videos, manual tags, and video/tag assignments.
- Create, rename, and delete manual tags; assign or remove tags from one or multiple videos.
- Filter the library by selected tags using ANY or ALL matching.
- Assign tags directly from each video card, with a separate batch selection workflow.
- Show cached duration, resolution, orientation, and audio metadata; filter and sort by those details.
- Store aspect ratios and show automatic technical tags separately from manual tags.
- Browse a vertical Shorts feed with configurable duration, orientation, folder, and tag filters.
- Persist Shorts-only watched state and prompt to reset or stop when unseen videos run out.
- Save playback positions, choose playback speed, repeat a video, lock controls, and configure gestures.
- Customize which file details, tags, folder, and progress appear in the player info panel.
- Keep Shorts immersive with hidden navigation and tap-to-reveal video information and controls.
- Set per-folder autoplay behavior: play next, repeat current, or stop.
- Generate a video frame preview when the selected folder provider cannot supply a thumbnail.
- Rename, move, and delete files through Android's folder provider with a confirmation before deletion.
- Find exact duplicates from Settings; compare same-size files by SHA-256, then review groups manually.
- Export and restore manual video tags with SHA-256 fingerprints, progress, cancellation, and retained unmatched records.
- Customize Shorts order and scaling, player volume warnings and double-tap seek duration, library grid details, density, accent color, and AMOLED black theme.
- Hide videos persistently from the library, preview duplicate candidates, and expose provider-supported Trash separately from permanent deletion.
- Extract and cache available MIME, codec, bitrate, and frame-rate details alongside existing video metadata.
- Navigate Folders, Shorts, and Tags from the bottom bar; open videos inside Folders and return with Back; open Settings from the toolbar.
- Use a compact dark Material 3 interface with folder browsing, pill filters, thumbnail grids, and matching player controls.

File operations depend on the capabilities of each Android folder provider. Deleting files in direct internal storage is permanent and requires confirmation.

## Build

The GitHub Actions workflow is `.github/workflows/build.yml`. It uses JDK 17, Gradle 8.9, and Android SDK 35, runs `gradle assembleDebug` from `VideoTagger/`, and uploads `VideoTagger-debug`.
