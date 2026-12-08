# PuryFi parity: preprocessing, outputs and coordinates

This compares the Android port with the original PuryFi browser extension (0.8.6.3). The reference is the
extension's own pipeline, not only its ONNX model. The ONNX model is byte-identical to the shipped asset.

## Status at a glance

- **Verified against the extension:** input layout and scaling, the box convention, the output tensors, the NMS rules
  and the pixel rounding. Channel order and names match all 20 extension classes.
- **Fixed in this change:**
  1. NMS now runs over all classes and only then keeps the enabled ones. The extension does this; the old code did
     NMS over enabled classes only, so a disabled class could not suppress an enabled box.
  2. The model now sees only the video. In Fit mode the captured TextureView can include bars around the video. These
     are cropped before detection, as the extension never sees them.
  3. Decoded boxes are no longer clamped or dropped when degenerate, to match the graph output. Clipping happens when
     a box is drawn.
  4. Pixel boxes follow the extension's `ceil(normalised x size)` rule in double precision. The helper is tested, but
     rendering keeps float coordinates, which differ by less than one pixel.
- **Custom, not confirmed against PuryFi:** the interpolation between sampled frames (see below).
- **Residual differences, not fixed:** resampling engine, capture resolution, colour path, Zoom mode (see table).

## Extension pipeline (traced)

Source: `background/background.bundle.js` in the extension package.

1. **Decode.** `createImageBitmap(blob)` keeps the source size. The extension uses the original frame, not a preview.
2. **Resize.** A 320 x 320 `OffscreenCanvas` receives `drawImage(bitmap, 0, 0, 320, 320)`. This stretches the image
   to a square with no letterbox. The canvas uses its default bilinear smoothing.
3. **Pixels.** `getImageData` gives RGBA. `tf.browser.fromPixels` with 3 channels gives RGB and drops alpha.
4. **Normalise.** `.div(255)` and `expandDims(0)` give a float32 tensor `[1, 320, 320, 3]`, NHWC.
5. **Run.** `executeAsync` returns the graph's own NMS outputs: boxes `[1,100,4]`, scores `[1,100]`,
   classes `[1,100]`, valid count `[1]`. The helper `T0` reads them in that order.
6. **Map to the image.** `$0(width, height, allowedKeys, …)` keeps the first `valid` entries whose class key is enabled.
   Each box is `[x1, y1, x2, y2]`, multiplied by the image width for x and height for y, then `Math.ceil`.
   An overlay on `sample_face.jpg` confirms this order.
7. **Confidence.** The extension does not filter output by the `confidence` setting. That value is only the match
   threshold for GIF interpolation (`M0`). Output is whatever the graph keeps, with a score floor of 0.4.

Graph constants (`web_model/model.json`): class-agnostic `NonMaxSuppressionV3` over the per-anchor maximum score,
`score_threshold` 0.4, `iou_threshold` 0.5, `max_output_size` 100. The NMS input score is the "Mul" tensor
(objectness × class).

## Class table

The extension's class table (`ae`) has 20 entries. Index, enum name and our label agree for every channel. Channel 15
is `FEET_EXPOSED` in the extension, with display name "Foot" and body part index 14. The label `feet_exposed` is
therefore the extension's own name. Whether that channel fires only on feet is still unverified (see open items).

## Android pipeline and differences

| # | Step | Extension | Android (now) | Status |
|---|------|-----------|---------------|--------|
| 1 | NMS scope | All 20 classes, then keep enabled ones | All 20 classes, then keep enabled ones | Fixed (was enabled classes only) |
| 2 | Model input | Whole frame, stretched to 320 | Video content only in Fit (`PuryFiGeometry.cropRegion`) | Fixed; no change when the view already matches the video |
| 3 | Boxes | Raw graph values, no clamp, no degenerate drop | Raw values; clamping and drop only when drawing | Fixed |
| 4 | Pixel boxes | `ceil(norm × size)` in double | Same rule in `PuryFiGeometry.pixelBox`, tested; rendering uses floats | Helper matches; render differs by < 1 px |
| 5 | Score and class | "Mul" score, argmax class | Same | Verified |
| 6 | Box order | `[x1, y1, x2, y2]` | Same | Verified (overlay) |
| 7 | Input layout | RGB, NHWC, /255 | RGB, NHWC, /255 | Verified |
| 8 | Resampling | Canvas bilinear from full-resolution frame | GPU bilinear downscale to ≤ 960 px on the long side, then read back; model resize to 320 | Residual: same kernel family, not identical pixels |
| 9 | Colour path | `createImageBitmap` from the decoded image | RGBA read back from the GPU input frame (before the censor is drawn) | Residual: not compared |
| 10 | Zoom mode | Whole frame visible | Only the visible crop reaches the model | Limitation (app shows a crop) |
| 11 | Output threshold | None (graph floor 0.4 only) | User threshold, default 0.6 (test value) | By design: app setting |
| 12 | Box refinement, smoothing, tracking, view-to-video mapping | None | `tightenCensorBounds`, `smoothCensorDetections`, `updateSmartTracks`, `mapToVideoFrame` | By design: app additions |

## Android input path (current)

Detection reads the decoded video frame inside the GPU effect, before the censor is drawn on it. It does not read the
TextureView, which shows the censored output; reading that caused the censor to hide the face from the model.

1. The effect copies the input texture into a target at most 960 px on its long side, using a passthrough shader
   and bilinear filtering, then reads only that target back to the CPU.
2. The frame is flipped to upright and passed to the worker. The model then resizes it to 320 × 320 as before.
3. The frame is the full video, not the view. Fit and Zoom mapping therefore reduce to the identity:
   `PuryFiGeometry.cropRegion` returns null, and `mapToVideoFrame` maps boxes unchanged.
4. Mask boxes are written in video coordinates, and the effect places them on the video frame.

The readback waits at most one second for the GPU. If it times out, that sample is skipped.

## Track continuation: custom, not in PuryFi

The detector runs at the setting minus 0.2 (0.4 at the default 0.6). A detection below the setting is kept only if it
matches an existing track (IoU ≥ 0.1). A new track starts only from a detection at or above the setting, or the
per-category threshold where one is set. This is an app rule. It does not change which boxes the model returns.

## Interpolation between sampled frames: custom, not confirmed

What we have: between two consecutive samples, each face box moves linearly toward its best IoU match (IoU ≥ 0.1)
in the next sample. An unmatched face holds its last position. Body-part grids hold on the earlier sample. Tracks
still coast for up to three missed checks. This was written by us and has not been compared with PuryFi.

What the extension does (GIF export path, `M0`/`R0`/`D0`/`u`): interpolation over sampled frames with
`scanRate`, `confidence` as the match threshold, a lookahead window of `max(1, 2 × extraInterpolation)` frames, and a
lookbehind of `extraInterpolation` frames. Boxes that match across frames are interpolated linearly. Unmatched boxes
extend up to `extraInterpolation` frames. Matching uses `intersection / mean area`, not IoU, and only among boxes of
the same body part. The nude flag decides how interpolated frames are split between two classes. The live scan path
was not traced.

Differences that remain: different match metric and gate, no extrapolation or backward fill, no body-part matching
rule, and our sampling does not follow `scanRate`. Keep this marked custom until both pipelines are run on an identical
sequence of sampled frames and compared.

## How this was verified

- **Oracle.** `tools/puryfi-parity` runs the extension's model in Chromium with tfjs 4.22.0, using the extension's
  stretch-and-read steps. It was run on three images: the app's sample photo, a 2 × 2 collage of it (7 detections,
  including class 5), and a gradient (0 detections).
- **Port check.** The shipped ONNX model's raw outputs, decoded with the rules above, match the extension for count,
  class, score (±1e-3) and box (±1e-3) on all three images.
- **Model identity.** The converted model and the shipped asset have the same md5.
- **Unit tests.** `app/src/test`: 15 JVM tests covering decode parity, pixel rounding, channel filtering after NMS,
  channel names, crop, Fit and Zoom mapping, and pixel rounding. The test resources are the oracle fixtures.
  The Kotlin files were compiled and the tests run locally with Kotlin 2.0.21 and JUnit 4.13.2, using stand-ins for
  org.json and the Android-only detector type. CI now runs `testDebugUnitTest` against the real project.
- **Mutation check.** Moving the channel filter ahead of NMS makes `disabledClassStillSuppresses` fail.

Not verified here: the `MainActivity` capture change (no Android SDK in this environment), on-device output, and
pixel-level equality of the resampling.

## Open items

- Channel 15: no fixture contains bare hands or arms, so whether it fires only on feet is unknown.
- Interpolation parity with the extension (see above).
- Censoring quality on device: the user has not yet described which areas were missed or over-covered.
