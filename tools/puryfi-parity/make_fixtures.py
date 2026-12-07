# Builds the Kotlin parity fixtures from oracle outputs.
# Usage: python3 make_fixtures.py <oracle-dir> <model.onnx> <out-dir>
#   <oracle-dir> holds oracle_sample_face.json, oracle_collage.json, oracle_gradient.json from oracle.js.
# For each image it checks that the ONNX model's raw outputs, decoded with the same NMS rules as
# PuryFiDecoder.decodeAgnostic, reproduce the extension's final detections. Fails loudly if they differ.
import base64, json, math, os, sys
import numpy as np
import onnxruntime as ort

OUT_DIR_ARGS = sys.argv[1:]
if len(OUT_DIR_ARGS) != 3:
    sys.exit(__doc__)
oracle_dir, onnx_path, out_dir = OUT_DIR_ARGS
os.makedirs(out_dir, exist_ok=True)

CHANNELS = ["belly_exposed", "belly_covered", "buttocks_exposed", "buttocks_covered", "female_breast_exposed",
            "female_breast_covered", "female_genitalia_exposed", "female_genitalia_covered", "male_genitalia_covered",
            "male_genitalia_exposed", "male_breast_exposed", "male_breast_covered", "face_female", "face_male",
            "feet_covered", "feet_exposed", "armpits_covered", "armpits_exposed", "anus_covered", "anus_exposed"]
KEYS = ["BELLY_EXPOSED", "BELLY_COVERED", "BUTTOCKS_EXPOSED", "BUTTOCKS_COVERED", "FEMALE_BREAST_EXPOSED",
        "FEMALE_BREAST_COVERED", "FEMALE_GENITALIA_EXPOSED", "FEMALE_GENITALIA_COVERED", "MALE_GENITALIA_COVERED",
        "MALE_GENITALIA_EXPOSED", "MALE_BREAST_EXPOSED", "MALE_BREAST_COVERED", "FACE_FEMALE", "FACE_MALE",
        "FEET_COVERED", "FEET_EXPOSED", "ARMPITS_COVERED", "ARMPITS_EXPOSED", "ANUS_COVERED", "ANUS_EXPOSED"]

def iou(a, b):
    iw = max(0.0, min(a[2], b[2]) - max(a[0], b[0])); ih = max(0.0, min(a[3], b[3]) - max(a[1], b[1]))
    inter = iw * ih; union = (a[2]-a[0])*(a[3]-a[1]) + (b[2]-b[0])*(b[3]-b[1]) - inter
    return 0.0 if union <= 0 else inter / union

def decode(boxes, scores, max_out=100, floor=0.4, iou_t=0.5):
    """Same rules as PuryFiDecoder.decodeAgnostic with every channel enabled."""
    cands = []
    for a in range(scores.shape[0]):
        c = int(np.argmax(scores[a])); s = float(scores[a, c])
        if not np.isfinite(s) or s < floor: continue
        cands.append((s, c, boxes[a].astype(float)))
    cands.sort(key=lambda t: -t[0])
    kept = []
    for s, c, b in cands:
        if len(kept) >= max_out: break
        if all(iou(k[2], b) <= iou_t for k in kept): kept.append((s, c, b))
    return kept

sess = ort.InferenceSession(onnx_path, providers=['CPUExecutionProvider'])
for name in ['sample_face', 'collage', 'gradient']:
    o = json.load(open(os.path.join(oracle_dir, f'oracle_{name}.json')))
    rgb = np.frombuffer(base64.b64decode(o['rgbB64']), dtype=np.uint8).reshape(1, 320, 320, 3)
    boxes, mul = sess.run(['model/tf.concat/concat:0', 'model/tf.math.multiply/Mul:0'],
                          {'x:0': rgb.astype(np.float32) / 255.0})
    boxes, mul = boxes[0], mul[0]
    kept = decode(boxes, mul)
    expected = [(int(o['classes'][r]), o['scores'][r], o['boxes'][4*r:4*r+4]) for r in range(int(o['valid'][0]))]
    assert len(kept) == len(expected), (name, len(kept), len(expected))
    for (s, c, b), (ec, es, eb) in zip(kept, expected):
        assert c == ec, (name, c, ec)
        assert abs(s - es) < 1e-3, (name, s, es)
        assert np.max(np.abs(np.array(b) - np.array(eb))) < 1e-3, (name, b, eb)
    cand = [a for a in range(mul.shape[0]) if mul[a].max() >= 0.4]
    fixture = {
        'source': 'Extension pipeline (PuryFi 0.8.6.3 background bundle) run in Chromium with tfjs 4.22.0; '
                  'raw candidates from the shipped ONNX model on the identical 320x320 RGB bytes',
        'image': name, 'imageWidth': o['imageWidth'], 'imageHeight': o['imageHeight'],
        'candidates': [{'anchor': a, 'box': [float(v) for v in boxes[a]], 'scores': [float(v) for v in mul[a]]}
                       for a in cand],
        'expected': [{'channel': c, 'key': KEYS[c], 'label': CHANNELS[c], 'score': float(s),
                      'box': [float(v) for v in b],
                      'pixelBox': [math.ceil(float(b[0]) * o['imageWidth']), math.ceil(float(b[1]) * o['imageHeight']),
                                   math.ceil(float(b[2]) * o['imageWidth']), math.ceil(float(b[3]) * o['imageHeight'])]}
                     for c, s, b in expected],
    }
    json.dump(fixture, open(os.path.join(out_dir, f'{name}.json'), 'w'), indent=1)
    print(name, 'detections', len(expected), 'candidates', len(cand), 'port matches extension')
