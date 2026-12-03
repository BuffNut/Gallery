# Smart Protection model sources

## NSFW anatomy segmentation

These ONNX files are exports of the YOLO11s checkpoints from [NSFW-API/NSFW_Segmentation](https://huggingface.co/NSFW-API/NSFW_Segmentation):

| Packaged model | Upstream checkpoint | Classes used by Gallery | Upstream mask mAP@0.5:0.95 |
| --- | --- | --- | ---: |
| `nsfw-seg-breast-s.onnx` | `nsfw-seg-breast-s.pt` | `nipple` | 0.636 |
| `nsfw-seg-vagina-s.onnx` | `nsfw-seg-vagina-s.pt` | `vagina` | 0.871 |
| `nsfw-seg-penis-s.onnx` | `nsfw-seg-penis-s.pt` | `penis` | 0.975 |

The model card reports its training and evaluation details but does not state a model-weight license. No redistribution permission is asserted here. The app package includes the exports for this user's requested personal, non-commercial build; the user is responsible for evaluating the applicable terms.

The ONNX files are 640-pixel YOLO11s segmentation exports. SHA-256 digests are pinned in `SmartProtectionModelManager.kt` and verified before the files are copied to private app storage.

## Face detection and contours

Face detection uses Google's bundled Android ML Kit dependency `com.google.mlkit:face-detection:16.1.7`. The bundled variant includes its model in the app, works without downloading a model at runtime, and exposes face-outline contour points. Gallery rasterizes those points into a compact mask; when the contour is missing, Gallery uses the detector's face rectangle. See the [official Android setup and model-installation documentation](https://developers.google.com/ml-kit/vision/face-detection/android).

## Existing five-class fallback

The existing EraX Anti-NSFW YOLO11n model remains the fallback for `anus` and `make_love`, and remains active while an anatomy segmentation mask cannot be used. Its source card identifies the model as Apache-2.0: [EraX-Anti-NSFW-V1.1](https://huggingface.co/erax-ai/EraX-Anti-NSFW-V1.1).
