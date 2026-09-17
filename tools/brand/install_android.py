# -*- coding: utf-8 -*-
"""Replaces the Android Studio default launcher icon with the real mark.

Two icon systems have to be fed, because Android kept both:

  * **Legacy** `mipmap-*dpi/ic_launcher.png` — a finished square image, used below
    API 26 and by some launchers and stores regardless.
  * **Adaptive** (API 26+) — a background and a foreground layer, each 108dp, of which
    the launcher may crop everything outside the middle 72dp to whatever shape it
    likes. A full-bleed disc handed to that system loses its rim, so the foreground
    here is the atom alone, inset, over a gradient background that can be cropped
    without losing anything.

The atom is lifted out of the disc rather than redrawn: it is white artwork on a
coloured gradient, so "white pixels inside the disc" recovers it exactly.
"""
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'build')
# Likewise the mobile repository: a sibling checkout, not a submodule.
APP = r'C:\Users\Ron4e\AndroidStudioProjects\StudyPlatform\androidApp\src\main\res'
SHARED = (r'C:\Users\Ron4e\AndroidStudioProjects\StudyPlatform\shared\src\commonMain'
          r'\composeResources\drawable')

# Legacy launcher icon, then adaptive layer, per density bucket.
DENSITIES = {
    'mdpi': (48, 108),
    'hdpi': (72, 162),
    'xhdpi': (96, 216),
    'xxhdpi': (144, 324),
    'xxxhdpi': (192, 432),
}

# The adaptive safe zone is 72 of 108dp. The atom is set a little inside even that,
# so a circular mask does not shave its outer orbit.
SAFE = 72.0 / 108.0 * 0.82


def atom_from(mark):
    """The white glyph on its own, with the disc removed."""
    arr = np.array(mark.convert('RGBA'))
    inside = arr[..., 3] > 128
    whiteness = arr[..., :3].min(axis=2).astype(np.int16)

    # Fully white inside the disc is the glyph; the gradient never gets near white.
    alpha = np.clip((whiteness - 170) * 3, 0, 255).astype(np.uint8)
    alpha[~inside] = 0

    rgb = np.full(arr[..., :3].shape, 255, dtype=np.uint8)
    out = Image.fromarray(np.dstack([rgb, alpha]), 'RGBA')
    box = out.getbbox()
    out = out.crop(box) if box else out

    # The atom is taller than it is wide. Pad it to a square here, because every
    # caller below resizes to a square — which would otherwise squash it.
    side = max(out.size)
    canvas = Image.new('RGBA', (side, side), (0, 0, 0, 0))
    canvas.alpha_composite(out, ((side - out.width) // 2, (side - out.height) // 2))
    return canvas


def write(path, im):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path)


def circle_mask(im):
    mask = Image.new('L', im.size, 0)
    from PIL import ImageDraw
    ImageDraw.Draw(mask).ellipse((0, 0, im.width - 1, im.height - 1), fill=255)
    out = im.copy()
    out.putalpha(mask)
    return out


def main():
    mark = Image.open(os.path.join(HERE, 'mark.png')).convert('RGBA')
    atom = atom_from(mark)
    write(os.path.join(HERE, 'atom.png'), atom)
    print('atom %s' % (atom.size,))

    for bucket, (legacy, adaptive) in DENSITIES.items():
        square = mark.resize((legacy, legacy), Image.LANCZOS)
        write(os.path.join(APP, 'mipmap-' + bucket, 'ic_launcher.png'), square)
        # The mark is already a disc; the round variant is the same image, masked so a
        # launcher that does not round it itself still gets clean edges.
        write(os.path.join(APP, 'mipmap-' + bucket, 'ic_launcher_round.png'),
              circle_mask(square))

        layer = Image.new('RGBA', (adaptive, adaptive), (0, 0, 0, 0))
        side = int(adaptive * SAFE)
        glyph = atom.resize((side, side), Image.LANCZOS)
        layer.alpha_composite(glyph, ((adaptive - side) // 2, (adaptive - side) // 2))
        write(os.path.join(APP, 'mipmap-' + bucket, 'ic_launcher_foreground.png'), layer)

    print('wrote launcher icons for %d densities' % len(DENSITIES))

    # In-app mark for Compose. One PNG rather than per-density copies: Compose scales
    # it, and the largest place it appears is 76dp.
    inapp = mark.resize((256, 256), Image.LANCZOS)
    write(os.path.join(SHARED, 'logo_mark.png'), inapp)
    print('wrote shared/composeResources/drawable/logo_mark.png')


if __name__ == '__main__':
    sys.exit(main())
