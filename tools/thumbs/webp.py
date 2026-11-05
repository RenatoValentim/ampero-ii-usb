"""PNG renders -> app/src/main/assets/thumbs/*.webp (lossy, alpha kept)."""
import os, sys
from PIL import Image
here = os.path.dirname(os.path.abspath(__file__))
src = os.path.join(here, 'out')
dst = os.path.join(here, '..', '..', 'app', 'src', 'main', 'assets', 'thumbs')
os.makedirs(dst, exist_ok=True)
for f in sorted(os.listdir(src)):
    if f.endswith('.png'):
        Image.open(os.path.join(src, f)).save(os.path.join(dst, f[:-4] + '.webp'), 'WEBP', quality=82, method=6)
total = sum(os.path.getsize(os.path.join(dst, f)) for f in os.listdir(dst))
print(len(os.listdir(dst)), 'files', total // 1024, 'KB')
