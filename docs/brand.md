# Brand assets

One source file, `Documentation/Logo.png`, becomes every icon the three clients need.

## The logo

A white atom on a disc that runs violet → blue → teal, above the EDUNOVA+ wordmark with
an orange `+`, above the tagline *Study smarter, together, anywhere*.

The gradient is the palette the apps already use — `--secondary` `#7C3AED` through
`--primary` `#2563EB` to roughly `--success` — so the mark sits in the interface rather
than on top of it. That was luck, not planning, and it is worth not breaking.

**The `+` is orange.** Nothing else in the product is; it is the one accent the logo
carries and the interface does not. The wordmark in a header is typographic rather than
an image, so it does not reproduce that — an orange superscript beside a full-colour
mark reads as two logos, not one.

**The tagline is in English**, and the product is in French. It is left out of every
in-app placement: the landing hero already says the same thing in French one line down,
and the line is unreadable below about 200px wide anyway.

## Where it appears

| Client | Placement |
|---|---|
| Web | Header on landing, auth, catalogue, reader, verify, sidebar footer — all via `app-logo` |
| Web | `favicon.ico`, PWA icons 72–512, maskable 512, `apple-touch-icon.png` |
| Android | Launcher icon, legacy and adaptive, five densities |
| Shared (Android + iOS) | The welcome screen, via `Res.drawable.logo_mark` |

On the web, `src/shared/logo-component/` is the only place that draws it. Seven
templates each had their own copy before — the same placeholder "layers" glyph inlined
as SVG, the same `EduNova<sup>+</sup>` carrying the same inline `font-size:0.65em`.
That is how a brand ends up with six slightly different versions of itself, and it is
what made swapping in the real mark a seven-file change instead of a one-file change.

## Regenerating

```bash
python tools/brand/extract.py          # Logo.png -> tools/brand/build/
python tools/brand/install_web.py      # -> studyplatform-web/public/
python tools/brand/install_android.py  # -> androidApp/res/ and shared composeResources
```

The two installers write into sibling repositories that live under different GitHub
accounts, so their paths are machine paths at the top of each file rather than anything
portable. `build/` is git-ignored.

**Everything ships with real transparency.** The source already carries an alpha
channel — a fact worth stating, because an earlier version of the extractor rebuilt
alpha from how far each pixel sat from white, which punched the white atom straight out
of the disc it is drawn on. A white box behind a logo is invisible until something that
is not white sits behind it, and then it is the only thing anyone sees.

### Two things that are not the disc

**The adaptive launcher icon** does not use the mark. Android crops an adaptive icon's
layers to whatever shape the launcher prefers, keeping the middle 72 of 108dp, and
animates the two layers against each other on some devices. A disc drawn into that gets
its rim shaved and parallaxes against its own background. So the foreground is the atom
alone, inset, over a flat gradient that can be cropped without losing anything. The atom
is lifted out of the source rather than redrawn — it is white artwork on a coloured
gradient, so "white pixels inside the disc" recovers it exactly.

**The maskable web icon** is padded for the same reason, at 66% on a solid `#2563EB`.

### The favicon

A tab strip renders it at 16px. The disc and its colour survive that; the atom inside
does not, and there is nothing to be done beyond not pretending otherwise.

## The manifest, which was never linked

`public/manifest.webmanifest` listed eight icon files. None of them existed, and
`index.html` never linked the manifest at all — so the app was not installable, and
nothing said so, because a PWA without a manifest simply behaves like a website and a
missing icon is a 404 the browser shrugs at. Both are fixed; the icons the manifest was
always asking for now exist.
