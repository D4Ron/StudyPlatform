# -*- coding: utf-8 -*-
"""Cuts the brand assets out of Documentation/Logo.png.

The source is one 4000x4000 PNG holding three things stacked: the atom mark in its
gradient disc, the EDUNOVA+ wordmark, and the tagline. Each is used in a different
place at a different size, so each is cut separately rather than scaling the whole
sheet down and hoping.

The source already carries a correct alpha channel — the background is transparent,
not white — so this only has to crop. An earlier version of this script rebuilt alpha
from how far each pixel sat from white, which punched the white atom straight out of
the disc it is drawn on.
"""
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.normpath(os.path.join(HERE, '..', '..', 'Documentation', 'Logo.png'))
OUT = os.path.join(HERE, 'build')
os.makedirs(OUT, exist_ok=True)

# Row-occupancy scan of the source put the three pieces at these boundaries.
BANDS = {
    'mark': (1000, 2566),
    'wordmark': (2570, 3070),
    'tagline': (3070, 3240),
}


def cut(src, top, bottom):
    band = src.crop((0, top, src.width, bottom))
    box = band.getbbox()
    return band.crop(box) if box else band


def square(im):
    """Centres on a transparent square so every export has the same optical weight."""
    side = max(im.size)
    canvas = Image.new('RGBA', (side, side), (0, 0, 0, 0))
    canvas.paste(im, ((side - im.width) // 2, (side - im.height) // 2), im)
    return canvas


def main():
    src = Image.open(SRC).convert('RGBA')
    pieces = {n: cut(src, *b) for n, b in BANDS.items()}
    for name, im in pieces.items():
        print('%-9s %s' % (name, im.size))

    square(pieces['mark']).save(os.path.join(OUT, 'mark.png'))
    pieces['wordmark'].save(os.path.join(OUT, 'wordmark.png'))
    pieces['tagline'].save(os.path.join(OUT, 'tagline.png'))

    # The lockup: mark over wordmark, as the source stacks them, without the tagline.
    # The tagline is unreadable much below 200px wide, and says in English what the
    # landing hero already says in French one line down.
    m, wm = pieces['mark'], pieces['wordmark']
    gap = int(m.height * 0.09)
    scale = (m.width * 1.4) / wm.width
    wm_s = wm.resize((round(wm.width * scale), round(wm.height * scale)), Image.LANCZOS)
    width = max(m.width, wm_s.width)
    lock = Image.new('RGBA', (width, m.height + gap + wm_s.height), (0, 0, 0, 0))
    lock.paste(m, ((width - m.width) // 2, 0), m)
    lock.paste(wm_s, ((width - wm_s.width) // 2, m.height + gap), wm_s)
    lock.save(os.path.join(OUT, 'lockup.png'))
    print('lockup    %s' % (lock.size,))

    # Previewed on a dark ground: a white halo or a washed-out gradient is invisible
    # against white, which is exactly how it would ship unnoticed.
    for name in ('mark', 'lockup', 'wordmark'):
        im = Image.open(os.path.join(OUT, name + '.png'))
        im.thumbnail((360, 360))
        bg = Image.new('RGBA', im.size, (15, 23, 42, 255))
        bg.alpha_composite(im)
        bg.convert('RGB').save(os.path.join(OUT, name + '-preview.png'))


if __name__ == '__main__':
    sys.exit(main())
