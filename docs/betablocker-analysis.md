# Beta Blocker 2.3: analysis and integration options for Gallery (Stage 1)

Status: analysis only. No application code was changed. The Gallery censor (PuryFi model, GPU shader, tracker,
MediaProjection capture) stays as it is.

Input: `BetaBlocker-2.3.apk` (295 MB, 1291 entries), taken from the release asset linked in the brief.

Each finding is tagged:

- **[Verified]**: read from the APK's files or model graphs in this pass.
- **[Stated]**: written in the app's own notices or code comments. Not checked against an independent measurement.
- **[Unverified]**: a hypothesis or something that could not be reconstructed.

---

## 1. Gallery today (what we would integrate with)

Verified in `origin/main` and the `system-wide` branch.

- **Detector.** `SmartProtectionDetector` runs the PuryFi ONNX model (`puryfi/puryfi-body-320.onnx`, 320 x 320 NHWC,
  20 classes, NMS in the graph, score floor 0.4). Outputs are boxes only.
- **Segmentation.** None on the PuryFi branch. The earlier YOLO11 segmentation prototype (erax model) is in
  `YoloSegmentationRuntime.kt` on `system-wide`, not on `main`. See the licence section.
- **Masks.** Boxes are painted onto a 256 x 256 grid (`SmartProtectionGpuState`). The GL shader
  (`censor_fragment.glsl`) draws ellipses for faces, rectangles for other boxes, and grid regions for body parts.
- **Tracking.** `SmartProtectionTracker`: IoU matching (>= 0.1), smoothing toward the new box, velocity coasting for
  a few missed checks. Time-based on the system path (2 s), count-based in the app.
- **Capture paths.** In-app player and Shorts read the decoded video frame inside the GL effect, before censoring.
  System-wide capture uses MediaProjection (`SystemProtectionCaptureService`).
- **Coverage.** Censoring is applied in the main player (`InAppVideoPlayer`), Shorts and the settings preview.
  I did not find a call to the censor overlay in library thumbnails, the image viewer, the browser or downloads.
  [Unverified: a full search of every screen was not done in this pass.]
- **Exports.** The still renderer (`SmartProtectionStillRenderer`) exists. No offline video export is wired in.

## 2. What the APK contains

Verified from the archive listing.

| Part | Content |
|---|---|
| `assets/320n.onnx`, `320n_fp16.onnx` | Detector, 18 classes (see section 3). |
| `assets/body_outline.onnx`, `_fp16` | Person instance segmentation (RTMDet-Ins-tiny). |
| `assets/skin_parts.onnx` | Skin / hair / clothes semantic segmentation (MediaPipe selfie multiclass). |
| `assets/skin_depth.onnx` | Monocular depth (Depth Anything V2 Small, 16-bit weights). |
| `assets/skin_inpaint.onnx` | Background inpainting (MI-GAN). |
| `assets/chaquopy/app.imy` | Python 3.10 sources and bytecode for the detection and skin code (zip). |
| `classes.dex` | Java/Kotlin app code. R8-obfuscated (classes are named like `La2/a;`). |
| `lib/*/libonnxruntime.so` | ONNX Runtime with NNAPI, XNNPACK, CPU, and also CoreML, DirectML and OpenVINO builds. |
| `lib/*/libpython3.10.so`, Chaquopy `.so` files | Embedded Python runtime. |
| `assets/skin/catalog.json`, `engine.json` | Skin style catalogue (10 styles) and engine hash record. |
| `assets/notices/*.txt` | Model and licence notices. |

The app's code is obfuscated. Class names from the brief (`SkinService`, `BodyOutline`, `OverlayController`,
`ScreenCaptureService` and others) appear only as string constants in the DEX, not as usable class names. The
processing logic is mostly in the Python bundle, which keeps its names.

## 3. Model identities (verified from the graphs and metadata)

| File | What it is | Evidence | Input / output | Licence |
|---|---|---|---|---|
| `320n.onnx` | **Ultralytics YOLOv8n** detector, trained on a NudeNet-style dataset. The brief's "NudeNet-style" hypothesis is right about the class set, not the architecture or weights origin. | Metadata: `task: detect`, `imgsz: [320, 320]`, `stride: 32`, `author: Ultralytics`. Output `[1, 22, N]` = 4 box values + 18 classes. | `images` float `[batch, 3, h, w]`; `output0` float `[batch, 22, anchors]` | **AGPL-3.0** (metadata). Not mentioned in the app's notices. |
| `320n_fp16.onnx` | Same graph, fp16 weights. Smaller file, same structure. | Same metadata and tensor names. | Same | AGPL-3.0 (metadata) |
| `body_outline.onnx` | **RTMDet-Ins-tiny** (MMDetection), person class only, with normalisation inside the graph. Exported by Vivre Tech. | Three scales (cls, box, kernel of 169 = 13 x 13, 8-channel prototype), which is the RTMDet-Ins head. Notice matches. | `images` `[1, 3, h, w]`; `cls_*`, `box_*`, `ker_*`, `proto` | Apache-2.0 (code); COCO annotations CC BY 4.0. Notice present. |
| `body_outline_fp16.onnx` | Same graph in fp16. | Same outputs. | Same | As above |
| `skin_parts.onnx` | **MediaPipe selfie multiclass** (256 x 256), converted by tf2onnx. | Input `[1, 256, 256, 3]` NHWC; output `[1, 256, 256, 6]` (six classes). Notice matches. | float NHWC -> 6 class logits | Apache-2.0. Notice present. |
| `skin_depth.onnx` | **Depth Anything V2 Small**, HF-style names (`pixel_values` -> `predicted_depth`). | File size (49.6 MB) matches about 24.8 M parameters at 16 bits, which fits the notice's 16-bit storage claim. | `pixel_values` float `[b, 3, h, w]`, sides multiples of 14 | Apache-2.0 for the Small model. Confirm on the upstream model card. |
| `skin_inpaint.onnx` | **MI-GAN** inpainting pipeline. | Inputs `image` and `mask` as uint8, output uint8. Notice matches. | uint8 image + uint8 mask -> uint8 | MIT. Notice present. |

Two hypotheses in the brief were checked and corrected:

- The detector is not a NudeNet model in the strict sense. Its classes follow NudeNet's naming, and the weights come
  from an Ultralytics YOLOv8n training run.
- `skin_depth.onnx` is consistent with Depth Anything V2 Small. The 16-bit storage matches the file size.

The FP16 files are the same graphs with fp16 weights. Their speed and accuracy were **not measured** here.
[Unverified]

## 4. Detection and segmentation pipeline

Verified from `body_outline.pyc` and `bb_skin.pyc` docstrings and symbol tables.

1. **Parts.** The NudeNet-style detector finds parts (faces, breasts, genitals, buttocks, anus, belly, armpits, feet).
2. **Outlines.** RTMDet-Ins-tiny finds person instances. Each outline is a mask.
3. **Assignment.** Each part goes to the person whose outline contains most of it. A person's gender comes from votes
   of their face, breast and genital parts. No votes means unknown.
4. **Decision.** Modes: "Nude only" covers a person when an exposed explicit part is theirs; "Nude and clothed"
   covers every person of the chosen gender.
5. **Fallback.** An exposed part with no outline gets a grown box. Any model error turns the outline model off for the
   session, and the box censor keeps working.
6. **Reverse mode.** Each outline becomes a clear hole. Disabled during session locks and escalation plans.

So the app does distinguish people, and it does use instance masks. Verified: the masks are used to decide who is
covered and to shape the censor ("blocky outline": strips of blocks inside the outline, with an optional matte).

Relevance to Gallery: the outline is the mechanism for "censor the person, not the rectangle". Our shader already has a
per-pixel grid path, so a person mask could feed it with less change than a new renderer.

## 5. Temporal processing and tracking (what is verified)

The APK does **not** contain the tracker that the outline code refers to. `ObjectTracker` and the constants
`BODY_TRACK_HOLD_S` and `BODY_MOTION_GROW` appear in `body_outline.pyc` only in docstrings and as names. The tracking
implementation is in the Windows core, which is not in the APK. [Verified: not present. Unverified: how it works.]

The skin path has a concrete motion mechanism in `bb_skin.pyc`:

- **Optical flow.** `cv2.DISOpticalFlow_create` with `DISOPTICAL_FLOW_PRESET_MEDIUM`, run on a small grey copy of the
  frame (`FLOW_SIDE` sets the size). [Verified]
- **Carry-over.** `_Motion` keeps, for each pixel, what was read on frames up to `most` frames ago, plus a per-step
  error ("how well the picture there matches this one"). Where the error is low, the earlier result is moved along the
  flow and not read again. Where it is high, the model runs again. Thresholds: `off`, `peak`, `far`. [Verified: names and
  logic from the docstrings. Numeric values not extracted.]
- **Scheduling.** `SCAN_AGE` limits how old carried results may be. `RELIEF_EVERY` and `RELIEF_SIDE` set how often and
  at what size the fine depth read runs. [Verified names; values not extracted.]
- **Per-person skin is always read in full.** The docstring says each person's own skin is found on every frame. [Stated]

This is the most useful part for Gallery. It is a cheap way to avoid running expensive models on every frame, and it
does not need the tracker to be reproduced exactly. It is also a motion-compensated mask reuse, which is what our
system-wide path lacks.

Not verified: whether the carry-over is used for the body outline (the Python bodies only mention the tracker).

## 6. Performance (as the developers state it)

- The skin engine's code comment says a 1080p frame takes **12.5 s** on a Galaxy A56, of which **11 s** are model
  runs (7 close-up depth reads, 27 skin reads) and 1 s everything else. Pinning to the fast cores brings it to 9.3 s.
  [Stated, dated 2026-11-24. Not measured here.]
- The conclusion is that skin processing is not real-time on a phone. It belongs in offline export, not in playback.
- The "Use graphics card" option is DirectML, which is Windows-only. On Android the code uses the processor, with
  the NNAPI and XNNPACK providers present in the native build. [Verified: provider names in the binary. Unverified:
  which provider the Android build chooses.]

Our current in-app detector is about 320 px per inference on the processor, so the body outline model would add a
second model at similar size. [Unverified timing for either model on our test device.]

## 7. Android integration (what Beta Blocker does)

Verified from the DEX strings, manifest references and Python code.

- Screen capture: `MediaProjection`, `VirtualDisplay`, `ImageReader`, `PixelCopy` and `ScreenCaptureService` are
  referenced in the DEX, so Beta Blocker also has a screen-capture path. Our system-wide prototype already does the
  same.
- Accessibility: `AccessibilityService` and `ScreenshotAccessibilityService` are referenced. This is the route we
  already ruled out for Play distribution (plan v2 section 2).
- Overlays: `OverlayController` and `CensorPreviewView` exist.
- Exports: `VideoCensorExporter` and `GifCensorExporter` exist. They use the same models, so export is offline, as the
  brief expected.
- The Python side runs in-process through Chaquopy, so the models run inside the app process. Model files are assets
  and are copied on first use [Stated in `bb_skin.py`].

Not verified: how the screen capture hands frames to Python, and which of the capture classes are used in the
normal build.

## 8. Licensing

**Blocker: `320n` and `320n_fp16`.** The metadata says AGPL-3.0 (Ultralytics). Shipping an AGPL model in a
distributed app can require releasing the corresponding source, and the app's own notices do not mention it. This
needs a legal decision before we use this model. Beta Blocker's own notices should also be checked on this point.

**The same issue applies to the erax YOLO11 model** that was on `main` before the reset (commit `b81330d`). Its metadata
says AGPL-3.0 as well. It is no longer on `main`, and it is on `system-wide` as `YoloSegmentationRuntime.kt`.
Decision needed before any release: remove it, or obtain a licence.

**Acceptable with attribution:**

| Component | Licence | Obligation |
|---|---|---|
| RTMDet-Ins-tiny (body outline) | Apache-2.0 | Keep the notice. |
| COCO annotations | CC BY 4.0 | Credit COCO. |
| MediaPipe selfie multiclass | Apache-2.0 | Keep the notice. |
| Depth Anything V2 Small | Apache-2.0 | Keep the notice. Confirm on the model card. |
| MI-GAN | MIT | Keep the notice. |
| ONNX Runtime | MIT | Keep the notice. |
| OpenCV 4.5.1, NumPy, Python 3.10, Chaquopy | Apache-2.0 / BSD / PSF / MIT | Keep the notices. GPL runtime exception for libgfortran. |

**Not checked:** the PuryFi ONNX model (`puryfi-body-320.onnx`) has no licence metadata. Its licence should be confirmed
before release. [Unverified]

## 9. What is worth taking, and what is not

Worth evaluating:

1. **Person outlines for censor shape.** Body-outline masks (Apache-2.0) would let us censor a person's region instead of a
   rectangle. Fits the existing grid path. Largest quality gain for the least renderer change.
2. **Motion-compensated mask reuse.** Optical flow (DIS medium preset) plus error-gated carry-over. Directly addresses the
   latency and inference-rate problems we have on the system path. Needs our own implementation, since the tracker code
   is not in the APK.
3. **Per-part assignment rules.** The vote-based gender and "exposed explicit part" logic is a clear, testable set of rules.
   Our current decision logic is simpler.

Not worth it for censorship:

- The skin styles (mannequin, metal, glass, hologram and so on), the depth-based body shape, and the MI-GAN background
  plate. They change the look, they are slow (see section 6), and they are not needed for accurate censoring.
- The Windows DirectML path.

## 10. Integration options

**Option A: use the body outline only** (no new detector). Add the RTMDet-Ins-tiny model as a second, optional stage. The
existing PuryFi detector stays the part detector. The mask feeds the grid path. Needs the Apache-2.0 notice and an
evaluation of accuracy on our clips.

**Option B: replace the detector with a licensed one.** Only if we find a permissive part detector of comparable quality.
Not found in this pass. The Ultralytics model cannot be used without a licence.

**Option C: adopt the motion mechanism.** Implement optical-flow carry-over for the system path and for the in-app path. Independent of
the models. The first thing to prototype, because it reduces inference rate on both paths.

Recommended order: C first (no licence questions, benefits both paths), then A (needs a licence check on the outline
model's notice, which is already Apache-2.0), with the detector question left open until a licence answer exists.

## 11. Open questions

1. Is the AGPL-3.0 model (`320n`) acceptable to ship, or must we avoid it? Same question for the erax model on
   `system-wide`.
2. Which licence applies to `puryfi-body-320.onnx`?
3. Does the body-outline model improve on our box-only censoring, measured on our test clips?
4. Time per frame of the body outline model and the optical-flow step on the test phone.

## 12. Limits of this pass

- Some numeric constants (thresholds, hold times, sizes) are in `.pyc` bytecode, which this environment cannot load
  (Python 3.10 files, Python 3.13 runtime). Their names and roles are verified; their values are not.
- The Kotlin code is obfuscated, so class-level behaviour was not reconstructed.
- No model was run. No timing or accuracy numbers come from this pass.
- The Gallery review covered the censor path only. The coverage list in section 1 was not checked screen by screen.
