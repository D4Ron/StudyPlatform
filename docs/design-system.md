# Design system

One set of design decisions, applied by three codebases that cannot share a build.

The backend, the web app and the mobile app live in separate repositories under
different accounts, so there is no package to depend on and no generator to run. What
holds them together is this document plus two token files that mirror it:

| Client | Token file |
|---|---|
| Web | `studyplatform-web/src/styles.scss` — the `:root` block |
| Android **and** iOS | `shared/src/commonMain/.../ui/theme/Color.kt`, `Type.kt`, `Theme.kt` |

Changing a token means changing it in both. That is the cost of separate repositories,
and it is worth naming rather than pretending a shared package exists.

The mobile half stopped being a mirror when the UI moved into `commonMain`: Android and
iOS now read the same Kotlin, and the Kotlin compiler will not let common code touch a
platform API, so those values are provably shared rather than kept in step by hand. Only
the web/mobile boundary still needs the discipline this document describes.

---

## Colour

These already agreed before this document existed — every hex below was identical in
both clients. That is worth locking down rather than congratulating: it agreed by luck,
and nothing would have caught it drifting.

| Token | Web | Mobile | Value |
|---|---|---|---|
| Primary | `--primary` | `Primary` | `#2563EB` |
| Primary light | `--primary-light` | `PrimaryLight` | `#DBEAFE` |
| Secondary | `--secondary` | `Secondary` | `#7C3AED` |
| Secondary light | `--secondary-light` | `SecondaryLight` | `#EDE9FE` |
| Success | `--success` | `Success` | `#059669` |
| Success light | `--success-light` | `SuccessLight` | `#D1FAE5` |
| Warning | `--warning` | `Warning` | `#D97706` |
| Warning light | `--warning-light` | `WarningLight` | `#FEF3C7` |
| Accent / danger | `--accent` | `Accent` | `#E11D48` |
| Accent light | `--accent-light` | `AccentLight` | `#FFE4E6` |
| Page background | `--bg-page` | `Background` | `#F8FAFC` |
| Surface | `--bg-card` | `Surface` | `#FFFFFF` |
| Text primary | `--text-primary` | `TextPrimary` | `#0F172A` |
| Text secondary | `--text-secondary` | `TextSecondary` | `#334155` |
| Text muted | `--text-muted` | `TextMuted` | `#64748B` |
| Border | `--border` | `Border` | `#E2E8F0` |

**Web-only:** `--primary-dark` (`#1D4ED8`) for hover states, and `--border-focus`
(`#93C5FD`) for focus rings. Neither has a mobile equivalent because neither has a
mobile use — a touch target has no hover, and Compose draws focus differently.

## Type scale

| Step | Web | px | Mobile |
|---|---|---|---|
| xs | `--text-xs` | 11 | `labelSmall` |
| sm | `--text-sm` | 12 | `bodySmall`, `labelMedium` |
| base | `--text-base` | 14 | `bodyMedium`, `titleSmall`, `labelLarge` |
| md | `--text-md` | 16 | `bodyLarge`, `titleMedium` |
| lg | `--text-lg` | 18 | `titleLarge` |
| xl | `--text-xl` | 19 | `headlineSmall` |
| 2xl | `--text-2xl` | 22 | `headlineMedium` |
| 3xl | `--text-3xl` | 28 | `headlineLarge` |
| 4xl | `--text-4xl` | 32 | `displayMedium` |
| 5xl | `--text-5xl` | 40 | `displayLarge` |

The web had no scale before this. Forty distinct ad-hoc `rem` values — `0.65`, `0.66`,
`0.68`, `0.7`, `0.72`, `0.74`, `0.75`, `0.76`, `0.78`, `0.8`, `0.82`, `0.84`, `0.85`,
`0.86`, `0.875`, `0.88`, `0.9`, `0.92`, `0.95` and on up — were spread across the global
stylesheet and all fifty component stylesheets, no two components agreeing on a size and
no way to reason about the result. All 406 declarations now name a step above.

Most of them barely moved: 104 were already exactly on a step, 394 of 406 land within
1px of where they were, and the largest single change is 2.4px. The twelve that moved
more than 1px are the ones worth knowing about, because they are the ones where the
scale made a decision rather than just renamed a number:

| Was | Now | Where |
|---|---|---|
| 25.6px | `3xl` (28) | page and section titles — seven of them, now the same size as `headlineLarge` on mobile |
| 24px | `2xl` (22) | the auth tagline, a KPI value, the reader title's mobile override |
| 20.8px | `xl` (19) | two sub-headings that sat between steps |
| 38.4px | `5xl` (40) | the catalogue hero |

Two literals that were within 1px of each other — `1.25rem` and `1.3rem` — would have
landed on different steps under a nearest-neighbour rule, and would then have rendered
3px apart having started 0.8px apart. Clusters like that are mapped together, by what
the elements are rather than by arithmetic.

**Glyph sizing is deliberately not on the scale.** Thirty-one declarations still carry
literals, and should: an emoji crown, a medal, the initial in an avatar circle, the big
letter on a course cover, a wordmark. Those are artwork that happens to be a character,
sized against the box around them. The type scale has nothing to say about how big a
crown should be, and snapping them to it would be a regression dressed as consistency.

Leading is not tokenised in the component stylesheets — 77 literal `line-height` values
remain. Lower stakes than size, but the same job.

## Radius

| Step | Web | Mobile | Value |
|---|---|---|---|
| xs | `--radius-xs` | `extraSmall` | 8px |
| sm | `--radius-sm` | `small` | 10px |
| md | `--radius-md` | `medium` | 14px |
| lg | `--radius-lg` | `large` | 18px |
| xl | `--radius-xl` | `extraLarge` | 26px |
| pill | `--radius-pill` | — | 100px |

These *were* drifting: web had `md: 12` and `lg: 16` against mobile's 14 and 18, for no
reason either side could name. The web moved to match, so a card is the same shape on
both.

## Spacing

`--space-1` through `--space-10`, on a 4px base, so half-steps exist without anyone
inventing a value. Compose uses `.dp` literals directly; the same ladder applies by
convention rather than by token.

---

## Where the platforms deliberately differ

Not everything should match, and the differences below are decisions rather than drift.

**Typeface.** The web loads Space Grotesk, Plus Jakarta Sans and JetBrains Mono from
Google Fonts. The mobile app uses the system serif and sans — see the note in `Type.kt`
— so that it "looks the same on a phone that has never had a good connection". Both are
defensible for their platform, and forcing either to match the other would lose
something real.

That said, the reasoning behind the mobile decision applies to the web too, and was not
applied there. A render-blocking `@import` of three families is a slow first paint on
exactly the connections this platform is built for. Worth revisiting: self-host the two
faces actually used, subset them to Latin, and drop the mono family unless something
renders code.

**Elevation.** The web uses four box-shadow tokens; Compose uses Material elevation in
`dp`. These are different rendering models and a shared token would be a fiction.

**Focus and hover.** Web-only, as above.

---

## Adding a token

1. Add it here first, with what it is for.
2. Add it to `:root` in `styles.scss`.
3. Add it to the matching mobile theme file.

A token that exists in one client and not the other is how the two drifted in the first
place, and the radii above are what that looks like a year later.
