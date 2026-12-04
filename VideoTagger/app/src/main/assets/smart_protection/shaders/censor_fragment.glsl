precision mediump float;
varying vec2 vTexSamplingCoord;
uniform sampler2D uVideo;
uniform sampler2D uDetectionMap;
uniform sampler2D uCustomImage;
uniform vec2 uTexelSize;
uniform float uBlockPixels;
uniform float uBlurRadius;
uniform float uImageAspect;
uniform float uVideoAspect;
uniform float uImageScale;
uniform vec4 uSolidColor;
uniform float uOpacity;
uniform int uEffect;
uniform int uEnabled;
uniform int uReverse;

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

void main() {
  vec2 uv = clamp(vTexSamplingCoord, vec2(0.0), vec2(1.0));
  vec4 original = texture2D(uVideo, uv);
  if (uEnabled == 0) { gl_FragColor = original; return; }
  vec4 region = texture2D(uDetectionMap, uv);
  float mask = uReverse == 1 ? 1.0 - region.r : region.r;
  if (mask <= 0.003) { gl_FragColor = original; return; }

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
    vec2 local = uReverse == 1 ? uv : vec2(region.g, region.b);
    float boxAspect = uReverse == 1 ? uVideoAspect : max(region.a * 10.0, 0.1);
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
