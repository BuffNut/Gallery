# Smart Protection model sources

## NSFW anatomy segmentation

These ONNX files are exports of the YOLO11s checkpoints from [NSFW-API/NSFW_Segmentation](https://huggingface.co/NSFW-API/NSFW_Segmentation):

| Packaged model | Upstream checkpoint | Classes used by Gallery | Upstream mask mAP@0.5:0.95 |
| --- | --- | --- | ---: |
| `nsfw-seg-breast-s.onnx` | `nsfw-seg-breast-s.pt` | `nipple` (`nipple`/`areola`) and `nude_breasts` (`breast`) | 0.636 |
| `nsfw-seg-vagina-s.onnx` | `nsfw-seg-vagina-s.pt` | `vagina` | 0.871 |
| `nsfw-seg-penis-s.onnx` | `nsfw-seg-penis-s.pt` | `penis` | 0.975 |

The model card reports its training and evaluation details but does not state a model-weight license. No redistribution permission is asserted here. The app package includes the exports for this user's requested personal, non-commercial build; the user is responsible for evaluating the applicable terms.

The ONNX files are 640-pixel YOLO11s segmentation exports. SHA-256 digests are pinned in `SmartProtectionModelManager.kt` and verified before the files are copied to private app storage.

## Face detection and contours

Face detection uses Google's bundled Android ML Kit dependency `com.google.mlkit:face-detection:16.1.7`. The bundled variant includes its model in the app, works without downloading a model at runtime, and exposes face-outline contour points. Gallery rasterizes those points into a compact mask; when the contour is missing, Gallery uses the detector's face rectangle. See the [official Android setup and model-installation documentation](https://developers.google.com/ml-kit/vision/face-detection/android).

## Existing detector fallback

The existing EraX Anti-NSFW YOLO11n model remains the box fallback for `anus` and for anatomy categories while their segmentation model is unavailable. Its source card identifies the model as Apache-2.0: [EraX-Anti-NSFW-V1.1](https://huggingface.co/erax-ai/EraX-Anti-NSFW-V1.1). Its legacy second output slot is retained only as `__disabled_class_1` in the model's class-index table because removing a tensor slot would shift the trained indices. Gallery does not map that output to a category, expose it in Settings or persist it.

## Reviewed alternatives not yet integrated

| Candidate | Coverage / output | Android suitability | License and size | Decision |
| --- | --- | --- | --- | --- |
| [BlurGuard NudeNet 320n](https://huggingface.co/enaser/blurguard-models) | 18 NudeNet classes, including exposed and covered breasts/genitalia/buttocks/anus, feet, armpits and belly; YOLO boxes, no masks | Fixed 640×640 TFLite input and 8400-anchor output; needs a LiteRT runtime/parser and per-class NMS | AGPL-3.0; 6.2 MB | Strong coverage candidate for `non_nude`, `feet`, `armpits` and `belly_stomach`, but not integrated yet. It does not provide pixel masks, `oral_sex`, underwear/lingerie classes or a belly-button class. |
| [BlurGuard NudeNet 640m](https://huggingface.co/enaser/blurguard-models) | Same 18-class box detector as 320n | TFLite-compatible; much larger and likely more expensive on mobile; no OnePlus 13 benchmark available | AGPL-3.0; 51.9 MB | Not selected over 320n without evidence the larger model improves target-device accuracy enough to justify its memory and latency cost. |
| [Specialized armpit YOLOv8 segmentation](https://huggingface.co/mata91/2d_armpit_yolov8_segmentation) | Dedicated armpit mask; repository includes Ultralytics `.pt` weights and segmentation metrics | 177 MB repository; no Android-ready ONNX/TFLite export verified; would need export and output validation | CC-BY-NC-SA-4.0 | Promising for precise armpit masks, but not integrated because only a large PyTorch checkpoint is provided and its converted Android output has not been validated. |
| [FASHN human parser ONNX](https://huggingface.co/faisal-shohag/fashn-human-parser-onnx) | Semantic classes include face, torso, arms, legs and feet; no genital/anus/nipple classes | ONNX exports from 67 MB int8 to 257 MB fp32; mobile latency and pixel accuracy on Gallery videos are unmeasured | Inherits NVIDIA Source Code License; non-commercial | Possible coarse feet/body localization, not a substitute for intimate-region detection; not integrated. |
| [Foot Refinement ONNX](https://huggingface.co/RabbitDaisuke/Foot-Refinement-onnx) | Foot pose keypoints, not a segmentation mask | ONNX and mobile-oriented YOLO pose format, but no Gallery benchmark | AGPL-3.0 | Could locate foot landmarks, but the available output is not suitable as a censor mask without additional validated region reconstruction. |

These are research notes, not claims that those models have been benchmarked on Gallery or the OnePlus 13. The covered-region labels are the most relevant available path toward the requested `non_nude` behavior; clothing-aware box detections should be presented as approximate localization, not precise segmentation.

## PuryFi body and face detector (this branch)

`assets/smart_protection/puryfi/puryfi-body-320.onnx` is a TensorFlow.js graph from the PuryFi browser extension (version 0.8.6.3, developer 0131), converted to ONNX with its in-graph NMS loop removed. Input 320x320 RGB, floats in [0, 1], NHWC. Outputs: boxes `[1, 6300, 4]` (normalised x1, y1, x2, y2) and class probabilities `[1, 6300, 20]`. Channel k is class k (see `PuryFiDecoder.CHANNELS`).

The original project was made by a friend, who gave permission for this app. The archive has no licence file, and the permission is not written down. The file SHA-256 is `747a1de4e8f99973993de75f213aec5b532f58c595e86acd756ee348296495ab`. Confirm the licence status before distributing a build outside this project.
