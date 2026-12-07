# Builds the two generated fixture images from the app's own sample photo. Non-explicit by design.
# Usage: python3 make_inputs.py <serve-dir>   (serve-dir gets fixtures/collage.jpg and fixtures/gradient.png)
import os, sys
from PIL import Image
serve = sys.argv[1]
os.makedirs(os.path.join(serve, 'fixtures'), exist_ok=True)
src = Image.open(os.path.join(serve, 'sample_face.jpg')).convert('RGB')
half = src.resize((960, 540))
collage = Image.new('RGB', (1920, 1080))
for i, (x, y) in enumerate([(0, 0), (960, 0), (0, 540), (960, 540)]):
    collage.paste(half if i % 2 == 0 else half.transpose(Image.FLIP_LEFT_RIGHT), (x, y))
collage.save(os.path.join(serve, 'fixtures', 'collage.jpg'), quality=92)
grad = Image.new('RGB', (640, 360))
px = grad.load()
for y in range(360):
    for x in range(640):
        px[x, y] = (x // 3 % 256, y % 256, (x + y) // 4 % 256)
grad.save(os.path.join(serve, 'fixtures', 'gradient.png'))
print('wrote fixtures to', os.path.join(serve, 'fixtures'))
