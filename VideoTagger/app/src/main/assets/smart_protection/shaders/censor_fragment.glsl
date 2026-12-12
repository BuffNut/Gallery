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
uniform int uFitMode;    // 0 = fit (keep proportions), 1 = fill (crop to cover), 2 = stretch to the box
uniform int uAutoRotate; // 1 = turn the picture 90 degrees when that matches the box orientation
uniform int uBoxCount;
// Each box: left, bottom, right, top in texture space (bottom-up).
uniform vec4 uBoxes[40];
// Each box: x = 1 for an elliptical (face) region, y = box width/height in video pixels.
uniform vec4 uBoxInfo[40];

// Gaussian blur on a 5x5 grid of taps spaced across the blur radius. The taps are weighted by a binomial
// kernel (1 4 6 4 1), so the falloff is smooth and there is no doubled image from far-apart samples.
vec4 blurVideo(vec2 uv) {
  vec2 spacing = uTexelSize * uBlurRadius * 0.5;
  const float w0 = 1.0;
  const float w1 = 4.0;
  const float w2 = 6.0;
  float wx[5];
  wx[0] = w0; wx[1] = w1; wx[2] = w2; wx[3] = w1; wx[4] = w0;
  vec4 c = vec4(0.0);
  float total = 0.0;
  for (int j = 0; j < 5; j++) {
    for (int i = 0; i < 5; i++) {
      float w = wx[i] * wx[j];
      vec2 o = vec2(float(i - 2), float(j - 2)) * spacing;
      c += texture2D(uVideo, clamp(uv + o, vec2(0.0), vec2(1.0))) * w;
      total += w;
    }
  }
  return c / total;
}

// 1 when a sample a border-width away (in video pixels) falls outside the region, i.e. the pixel is inside its
// border. Checks a ring of samples so the border width follows the slider, like the box borders do.
float gridEdge(vec2 uv) {
  vec2 reach = uTexelSize * max(uBorderPixels, 1.0);
  for (int i = 0; i < 16; i++) {
    float angle = float(i) * 0.39269908;
    vec2 offset = vec2(cos(angle), sin(angle)) * reach;
    if (texture2D(uDetectionMap, clamp(uv + offset, vec2(0.0), vec2(1.0))).r <= 0.003) return 1.0;
  }
  return 0.0;
}

// Picture coordinates for a box-local position (0..1). xy is the picture UV, z is 1 when the position lies on
// the picture (fit mode leaves empty bands around it). rotated is set when the picture is turned 90 degrees.
vec3 pictureCoords(vec2 local, float boxAspect, out bool rotated) {
  float imageAspect = uImageAspect;
  rotated = false;
  if (uAutoRotate == 1 && ((imageAspect > 1.0) != (boxAspect > 1.0))) {
    rotated = true;
    imageAspect = 1.0 / imageAspect;
  }
  vec2 fit = vec2(1.0);
  if (uFitMode == 0) {
    if (imageAspect > boxAspect) fit.y = boxAspect / imageAspect; else fit.x = imageAspect / boxAspect;
  } else if (uFitMode == 1) {
    if (imageAspect > boxAspect) fit.x = imageAspect / boxAspect; else fit.y = boxAspect / imageAspect;
  }
  vec2 displayFit = fit * uImageScale;
  vec2 imageUv = (local - (1.0 - displayFit) * 0.5) / displayFit;
  float inside = step(0.0, imageUv.x) * step(imageUv.x, 1.0) * step(0.0, imageUv.y) * step(imageUv.y, 1.0);
  return vec3(imageUv, inside);
}

// Samples the custom picture at picture coordinates p. The texture is stored top-down, so y is flipped.
vec4 sampleCustom(vec2 p, bool rotated) {
  vec2 t = rotated ? vec2(p.y, 1.0 - p.x) : vec2(p.x, 1.0 - p.y);
  return texture2D(uCustomImage, t);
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
    bool rotated;
    vec3 picture = pictureCoords(local, boxAspect, rotated);
    if (picture.z > 0.0) {
      vec2 imageUv = picture.xy;
      vec2 texel = rotated ? uImageTexelSize.yx : uImageTexelSize;
      float alpha = sampleCustom(imageUv, rotated).a;
      vec2 edgeStep = texel * uBorderPixels;
      float nearestImageEdge = min(min(imageUv.x / texel.x, (1.0 - imageUv.x) / texel.x),
          min(imageUv.y / texel.y, (1.0 - imageUv.y) / texel.y));
      float imageEdge = step(nearestImageEdge, uBorderPixels);
      vec2 sampleStep = max(edgeStep, texel);
      float nearbyAlpha = min(min(sampleCustom(imageUv + vec2(sampleStep.x, 0.0), rotated).a,
          sampleCustom(imageUv - vec2(sampleStep.x, 0.0), rotated).a),
          min(sampleCustom(imageUv + vec2(0.0, sampleStep.y), rotated).a,
          sampleCustom(imageUv - vec2(0.0, sampleStep.y), rotated).a));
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
    bool rotated;
    vec3 picture = pictureCoords(local, boxAspect, rotated);
    censored = sampleCustom(picture.xy, rotated);
    mask *= picture.z;
  }
  float alpha = uEffect == 3 ? mask * uOpacity * censored.a : mask;
  gl_FragColor = mix(original, censored, alpha);
}
