# PuryFi parity tools

Regenerates the Kotlin parity fixtures in `VideoTagger/app/src/test/resources/puryfi-parity` from the original
extension's pipeline. Run this if the model, the extension version or the fixture images change.

## Requirements

- Node.js with Playwright and Chromium (`npm i playwright`, then `npx playwright install chromium`).
- `npm i @tensorflow/tfjs@4.22.0` in this folder, so `node_modules/@tensorflow/tfjs/dist/tf.min.js` exists.
- Python 3 with `numpy`, `onnxruntime` and `Pillow`.
- The extension's `web_model/` folder (`model.json` and its shards) from PuryFi 0.8.6.3.
- A folder to serve, called `<serve>` below, containing `oracle.html`, `tf.min.js`, `web_model/` and
  `sample_face.jpg` (copy it from `VideoTagger/app/src/main/assets/smart_protection/sample_face.jpg`).

## Steps

1. Serve the folder: `cd <serve> && python3 -m http.server 8123`
2. Make the generated images: `python3 make_inputs.py <serve>`
3. Run the oracle for each image from this folder. Save each result as `oracle_<name>.json`, where `<name>` is
   `sample_face`, `collage` or `gradient`:
   - `node oracle.js <out>/oracle_sample_face.json sample_face.jpg`
   - `node oracle.js <out>/oracle_collage.json fixtures/collage.jpg`
   - `node oracle.js <out>/oracle_gradient.json fixtures/gradient.png`
4. Build the fixtures:
   `python3 make_fixtures.py <out> VideoTagger/app/src/main/assets/smart_protection/puryfi/puryfi-body-320.onnx VideoTagger/app/src/test/resources/puryfi-parity`

`make_fixtures.py` fails if the Python port of the decoder does not reproduce the extension. Its data is the oracle
output; `source` in each fixture records the origin.
