precision mediump float;
varying vec2 vTexSamplingCoord;
uniform sampler2D uVideo;
uniform sampler2D uDetectionMap;
uniform sampler2D uCustomImage;
uniform vec2 uTexelSize;
uniform float uBlockPixels;
uniform float uBlurRadius;
uniform float uImageAspect;
uniform vec2 uImageTexelSize;
uniform float uVideoAspect;
uniform float uImageScale;
uniform vec4 uSolidColor;
uniform float uOpacity;
uniform int uBorderOn;
uniform float uBorderPixels;
uniform vec4 uBorderColor;
uniform int uEffect;
uniform int uEnabled;
uniform int uReverse;
uniform int uBoxCount;
// Each box: left, bottom, right, top in texture space (bottom-up).
uniform vec4 uBoxes[40];
// Each box: x = 1 for an elliptical (face) region, y = box width/height in video pixels.
uniform vec4 uBoxInfo[40];

vec4 blurVideo(vec2 uv) {
  vec2 d = uTexelSize * uBlurRadius;
  vec4 c = texture2D(uVideo, uv) * 0.20;
  c += texture2D(uVideo, uv + vec2( d.x, 0.0)) * 0.10;
  c += texture2D(uVideo, uv + vec2(-d.x, 0.0)) * 0.10;
  c += texture2D(uVideo, uv + vec2(0.0,  d.y)) * 0.10;
  c += texture2D(uVideo, uv + vec2(0.0, -d.y)) * 0.10;
  c += texture2D(uVideo, uv + vec2( d.x,  d.y)) * 0.10;
  c += texture2D(uVideo, uv + vec2(-d.x,  d.y)) * 0.10;
  c += texture2D(uVideo, uv + vec2( d.x, -d.y)) * 0.10;
  c += texture2D(uVideo, uv + vec2(-d.x, -d.y)) * 0.10;
  return c;
}

// The detection grid is MASK_SIZE (256) texels across. Used to find the outer edge of grid-based regions.
const float GRID_TEXEL = 1.0 / 256.0;

// 1 when a neighbouring grid texel is outside the region, i.e. the pixel sits on the region's edge.
float gridEdge(vec2 uv) {
  float edge = 0.0;
  if (texture2D(uDetectionMap, uv + vec2(GRID_TEXEL, 0.0)).r <= 0.003) edge = 1.0;
  if (texture2D(uDetectionMap, uv - vec2(GRID_TEXEL, 0.0)).r <= 0.003) edge = 1.0;
  if (texture2D(uDetectionMap, uv + vec2(0.0, GRID_TEXEL)).r <= 0.003) edge = 1.0;
  if (texture2D(uDetectionMap, uv - vec2(0.0, GRID_TEXEL)).r <= 0.003) edge = 1.0;
  return edge;
}

void main() {
  vec2 uv = clamp(vTexSamplingCoord, vec2(0.0), vec2(1.0));
  vec4 original = texture2D(uVideo, uv);
  if (uEnabled == 0) { gl_FragColor = original; return; }

  float mask = 0.0;
  vec2 local = vec2(0.0);
  float boxAspect = 1.0;
  // Distance from the pixel to the nearest box edge, in video pixels; only set when the pixel is inside a box.
  float borderDistance = 1e6;
  for (int i = 0; i < 40; i++) {
    if (i >= uBoxCount) break;
    vec4 b = uBoxes[i];
    if (uv.x < b.x || uv.x > b.z || uv.y < b.y || uv.y > b.w) continue;
    if (uBoxInfo[i].x > 0.5) {
      vec2 center = vec2(b.x + b.z, b.y + b.w) * 0.5;
      vec2 radius = vec2(b.z - b.x, b.w - b.y) * 0.5;
      vec2 q = (uv - center) / radius;
      float len = sqrt(dot(q, q));
      if (len > 1.0) continue;
      vec2 radiusPx = radius / uTexelSize;
      borderDistance = (1.0 - len) * min(radiusPx.x, radiusPx.y);
    } else {
      vec2 fromLowerLeft = (uv - b.xy) / uTexelSize;
      vec2 fromUpperRight = (b.zw - uv) / uTexelSize;
      borderDistance = min(min(fromLowerLeft.x, fromLowerLeft.y), min(fromUpperRight.x, fromUpperRight.y));
    }
    mask = 1.0;
    local = vec2((uv.x - b.x) / (b.z - b.x), (b.w - uv.y) / (b.w - b.y));
    boxAspect = uBoxInfo[i].y;
    break;
  }
  if (uBorderOn == 1 && mask > 0.0 && uEffect != 3 && borderDistance <= uBorderPixels) {
    gl_FragColor = mix(original, vec4(uBorderColor.rgb, 1.0), uBorderColor.a);
    return;
  }
  if (mask <= 0.0) {
    // Non-face categories: per-pixel masks from the grid. Red = alpha, green/blue = local x/y, alpha = aspect / 10.
    vec4 region = texture2D(uDetectionMap, uv);
    if (region.r > 0.003) {
      mask = region.r;
      local = vec2(region.g, region.b);
      boxAspect = max(region.a * 10.0, 0.1);
      // Grid regions have no pixel size, so their border follows the outer edge of the region.
      if (uBorderOn == 1 && uEffect != 3 && gridEdge(uv) > 0.0) {
        gl_FragColor = mix(original, vec4(uBorderColor.rgb, 1.0), uBorderColor.a);
        return;
      }
    }
  }
  if (uReverse == 1) {
    mask = 1.0 - mask;
    local = uv;
    boxAspect = uVideoAspect;
  }
  if (mask <= 0.003) { gl_FragColor = original; return; }

  // For custom images, outline the visible image alpha contour instead of the detector's invisible box.
  if (uBorderOn == 1 && uEffect == 3 && uReverse == 0) {
    vec2 fit = vec2(1.0);
    if (uImageAspect > boxAspect) fit.y = boxAspect / uImageAspect;
    else fit.x = uImageAspect / boxAspect;
    vec2 displayFit = fit * uImageScale;
    vec2 imageUv = (local - (1.0 - displayFit) * 0.5) / displayFit;
    float insideImage = step(0.0, imageUv.x) * step(imageUv.x, 1.0) * step(0.0, imageUv.y) * step(imageUv.y, 1.0);
    if (insideImage > 0.0) {
      float alpha = texture2D(uCustomImage, vec2(imageUv.x, 1.0 - imageUv.y)).a;
      vec2 edgeStep = uImageTexelSize * uBorderPixels;
      float nearestImageEdge = min(min(imageUv.x / uImageTexelSize.x, (1.0 - imageUv.x) / uImageTexelSize.x),
          min(imageUv.y / uImageTexelSize.y, (1.0 - imageUv.y) / uImageTexelSize.y));
      float imageEdge = step(nearestImageEdge, uBorderPixels);
      vec2 sampleStep = max(edgeStep, uImageTexelSize);
      float nearbyAlpha = min(min(texture2D(uCustomImage, vec2(imageUv.x + sampleStep.x, 1.0 - imageUv.y)).a,
          texture2D(uCustomImage, vec2(imageUv.x - sampleStep.x, 1.0 - imageUv.y)).a),
          min(texture2D(uCustomImage, vec2(imageUv.x, 1.0 - imageUv.y + sampleStep.y)).a,
          texture2D(uCustomImage, vec2(imageUv.x, 1.0 - imageUv.y - sampleStep.y)).a));
      float transparentContour = step(0.01, alpha) * (1.0 - step(0.01, nearbyAlpha));
      if (alpha > 0.01 && (imageEdge > 0.0 || transparentContour > 0.0)) {
        gl_FragColor = mix(original, vec4(uBorderColor.rgb, 1.0), uBorderColor.a);
        return;
      }
    }
  }

  vec4 censored = original;
  if (uEffect == 0) {
    censored = uSolidColor;
  } else if (uEffect == 1) {
    vec2 pixelSize = uTexelSize * uBlockPixels;
    vec2 quantized = (floor(uv / pixelSize) + 0.5) * pixelSize;
    censored = texture2D(uVideo, clamp(quantized, vec2(0.0), vec2(1.0)));
  } else if (uEffect == 2) {
    censored = blurVideo(uv);
  } else if (uEffect == 3) {
    vec2 fit = vec2(1.0);
    if (uImageAspect > boxAspect) fit.y = boxAspect / uImageAspect;
    else fit.x = uImageAspect / boxAspect;
    vec2 displayFit = fit * uImageScale;
    vec2 imageUv = (local - (1.0 - displayFit) * 0.5) / displayFit;
    float insideImage = step(0.0, imageUv.x) * step(imageUv.x, 1.0) * step(0.0, imageUv.y) * step(imageUv.y, 1.0);
    censored = texture2D(uCustomImage, vec2(imageUv.x, 1.0 - imageUv.y));
    mask *= insideImage;
  }
  float alpha = uEffect == 3 ? mask * uOpacity * censored.a : mask;
  gl_FragColor = mix(original, censored, alpha);
}
