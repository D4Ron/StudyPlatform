# -*- coding: utf-8 -*-
"""Writes every icon size the web app declares, from the extracted mark.

The manifest already listed eight icon files. None of them existed — installing the
PWA got a blank tile, and nothing warned about it because a missing icon is a 404 the
browser shrugs at. This produces the files the manifest was always asking for.
"""
import os
import sys

import numpy as np
from PIL import Image, ImageFilter

HERE = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'build')
# The web app lives in its own repository under a different account, so there is
# no relative path from here to it. Edit this if yours sits elsewhere.
WEB = r'C:\Angularv2\studyplatform-web\public'

# Manifest sizes, plus 16/32 for the favicon and 180 for iOS.
PWA = [72, 96, 128, 144, 152, 192, 384, 512]

# The page background the app actually uses. iOS ignores transparency on a home-screen
# icon and composites onto black, so that one ships opaque on purpose.
BG = (248, 250, 252, 255)


def resized(mark, size):
    out = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    im = mark.resize((size, size), Image.LANCZOS)
    out.alpha_composite(im)
    return out


def favicon_png(mark, size):
    """The mark at tab size, with the atom thickened enough to survive it.

    Straight downsampling to 16px turns the atom into a smudge: its strokes are about
    3% of the disc's width, which is half a pixel. Dilating the white artwork before
    the image is reduced keeps the same shape and gives each stroke a pixel to land
    on. Below 24px this is the difference between a recognisable mark and a coloured
    blob; above it, nothing needs doing and nothing is done.
    """
    if size >= 24:
        return resized(mark, size)

    arr = np.array(mark.convert('RGBA'))
    inside = arr[..., 3] > 128
    white = (arr[..., :3].min(axis=2) > 170) & inside

    # Dilate by a radius proportional to how far the image is about to shrink.
    radius = max(1, int(mark.width / size * 0.55))
    grown = Image.fromarray((white * 255).astype(np.uint8), 'L').filter(
        ImageFilter.MaxFilter(radius * 2 + 1))

    bold = Image.fromarray(arr, 'RGBA')
    bold.paste(Image.new('RGBA', bold.size, (255, 255, 255, 255)), (0, 0), grown)
    # The dilation spills past the rim; the disc's own alpha puts it back.
    bold.putalpha(Image.fromarray(arr[..., 3], 'L'))

    out = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    out.alpha_composite(bold.resize((size, size), Image.LANCZOS))
    return out


def main():
    mark = Image.open(os.path.join(HERE, 'mark.png')).convert('RGBA')
    icons = os.path.join(WEB, 'icons')
    os.makedirs(icons, exist_ok=True)

    for size in PWA:
        resized(mark, size).save(os.path.join(icons, 'icon-%dx%d.png' % (size, size)))
    print('wrote %d pwa icons' % len(PWA))

    # Maskable: Android crops an adaptive icon to whatever shape the launcher wants,
    # keeping only the middle ~80%. A full-bleed disc loses its rim to that crop, so
    # this one is padded down to sit inside the safe zone.
    side = 512
    safe = int(side * 0.66)
    maskable = Image.new('RGBA', (side, side), (37, 99, 235, 255))
    inner = mark.resize((safe, safe), Image.LANCZOS)
    maskable.alpha_composite(inner, ((side - safe) // 2, (side - safe) // 2))
    maskable.save(os.path.join(icons, 'icon-maskable-512x512.png'))

    apple = Image.new('RGBA', (180, 180), BG)
    apple.alpha_composite(mark.resize((180, 180), Image.LANCZOS))
    apple.convert('RGB').save(os.path.join(WEB, 'apple-touch-icon.png'))

    # Favicons. A .ico holds several frames and the browser picks one; a tab strip
    # usually takes 16, and everything else — bookmarks, history, the task bar — takes
    # a larger one. Pillow builds the frames itself from `sizes`; passing them as
    # `append_images` silently writes a single-frame file, which is what happened here
    # first and left the tab with a 16px-only icon.
    ico_frames = [(16, 16), (32, 32), (48, 48), (64, 64)]
    resized(mark, 256).save(os.path.join(WEB, 'favicon.ico'), sizes=ico_frames)

    # PNG favicons alongside it, because browsers prefer these when offered and they
    # are sharper than a frame out of an .ico.
    for size in (16, 32):
        favicon_png(mark, size).save(os.path.join(WEB, 'favicon-%dx%d.png' % (size, size)))

    # In-app artwork.
    resized(mark, 256).save(os.path.join(WEB, 'logo-mark.png'))
    lock = Image.open(os.path.join(HERE, 'lockup.png')).convert('RGBA')
    lock.thumbnail((640, 640), Image.LANCZOS)
    lock.save(os.path.join(WEB, 'logo-lockup.png'))

    for root, _, names in os.walk(WEB):
        for n in sorted(names):
            p = os.path.join(root, n)
            print('  %-42s %6.1f KB' % (os.path.relpath(p, WEB), os.path.getsize(p) / 1024))


if __name__ == '__main__':
    sys.exit(main())
