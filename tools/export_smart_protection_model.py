import hashlib
import json
import os
import pathlib
import shutil
import urllib.request

import numpy as np
import onnxruntime as ort
import ultralytics
from ultralytics import YOLO

REPO = pathlib.Path(__file__).resolve().parents[1]
WEIGHTS_URL = "https://huggingface.co/erax-ai/EraX-Anti-NSFW-V1.1/resolve/90878ab981060833413ae1a24df72f5e1fff66bc/erax-anti-nsfw-yolo11n-v1.1.pt"
WEIGHTS_SHA256 = "2df45339e529097f2aaca26fb5a56a0e8f01bafa0ded4cec6cc48ff3aba84eb2"
OUTPUT_DIR = REPO / "VideoTagger/app/src/main/assets/smart_protection"
MODEL_PATH = OUTPUT_DIR / "erax-anti-nsfw-yolo11n-v1.1.onnx"
WORK_DIR = REPO / ".smart-protection-model-work"
EXPECTED_NAMES = {"anus", "make_love", "nipple", "penis", "vagina"}


def main():
    if ultralytics.__version__ != "8.4.225":
        raise SystemExit(f"Expected ultralytics 8.4.225, got {ultralytics.__version__}")
    WORK_DIR.mkdir(parents=True, exist_ok=True)
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    weights = WORK_DIR / "source.pt"
    request = urllib.request.Request(WEIGHTS_URL, headers={"User-Agent": "Gallery-Smart-Protection/1.0"})
    with urllib.request.urlopen(request, timeout=180) as response, weights.open("wb") as output:
        shutil.copyfileobj(response, output)
    digest = hashlib.sha256(weights.read_bytes()).hexdigest()
    if digest != WEIGHTS_SHA256:
        raise SystemExit(f"Source model SHA-256 mismatch: {digest}")

    model = YOLO(str(weights), task="detect")
    names = {str(name) for name in model.names.values()}
    if names != EXPECTED_NAMES:
        raise SystemExit(f"Unexpected model classes: {sorted(names)}")
    exported = pathlib.Path(model.export(format="onnx", imgsz=640, opset=17, simplify=False,
                                         dynamic=False, half=False, nms=False))
    shutil.copy2(exported, MODEL_PATH)

    session = ort.InferenceSession(str(MODEL_PATH), providers=["CPUExecutionProvider"])
    input_meta = session.get_inputs()[0]
    if input_meta.shape != [1, 3, 640, 640]:
        raise SystemExit(f"Unexpected model input shape: {input_meta.shape}")
    outputs = session.run(None, {input_meta.name: np.zeros((1, 3, 640, 640), dtype=np.float32)})
    output_shapes = [list(value.shape) for value in outputs]
    if not output_shapes or len(output_shapes[0]) != 3 or output_shapes[0][1] != 9:
        raise SystemExit(f"Expected YOLO output [1,9,N] (4 boxes + 5 classes), got {output_shapes}")

    metadata = {
        "model": "EraX Anti-NSFW YOLO11n v1.1",
        "license": "Apache-2.0",
        "source": "https://huggingface.co/erax-ai/EraX-Anti-NSFW-V1.1",
        "revision": "90878ab981060833413ae1a24df72f5e1fff66bc",
        "source_weights_sha256": WEIGHTS_SHA256,
        "exporter": f"ultralytics {ultralytics.__version__}",
        "input": {"name": input_meta.name, "shape": input_meta.shape, "format": "RGB float32 NCHW [0,1] letterboxed 640x640"},
        "output": {"name": session.get_outputs()[0].name, "shape": output_shapes[0], "layout": "xywh + 5 class scores"},
        "classes": ["anus", "make_love", "nipple", "penis", "vagina"],
    }
    (OUTPUT_DIR / "model_metadata.json").write_text(json.dumps(metadata, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(metadata, indent=2))
    weights.unlink(missing_ok=True)


if __name__ == "__main__":
    main()
