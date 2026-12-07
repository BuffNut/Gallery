// Runs the extension's background pipeline in Chromium and writes the oracle result as JSON.
// Usage: node oracle.js <out.json> <image-url-under-serve-dir>
// Requires: the static server from README.md on localhost:8123 and tfjs in node_modules (see README.md).
const { chromium } = require('playwright');
const fs = require('fs');
const out = process.argv[2];
const image = process.argv[3] || 'sample_face.jpg';
(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage();
  page.on('console', m => { if (m.type() === 'error') console.error('page:', m.text()); });
  await page.goto('http://localhost:8123/oracle.html');
  const result = await page.evaluate(async (img) => {
    await tf.setBackend('cpu'); await tf.ready();
    return await window.run(img, 320);
  }, image);
  fs.writeFileSync(out, JSON.stringify({ image, backend: 'cpu', tfjs: '4.22.0', ...result }));
  console.log('shapes', JSON.stringify(result.shapes), 'valid', result.valid, 'image', result.imageWidth, result.imageHeight);
  await browser.close();
})().catch(e => { console.error(e); process.exit(1); });
