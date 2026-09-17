# The seed library

Thirty courses that install themselves on every deployment, so a visitor who has not
registered lands on something worth reading rather than an empty page.

| | |
|---|---|
| Source of truth | `content/src/main/resources/seed/courses.json` |
| Installed by | `SeedContentLoader`, on `ApplicationReadyEvent` |
| Covered by | `SeedContentTest` — 10 tests |
| Size | 30 courses, 103 chapters, ~12 500 words |

## What is in it

| Matière | Cours | | Niveau | Cours |
|---|---|---|---|---|
| Mathématiques | 5 | | Collège | 5 |
| Informatique | 4 | | Lycée | 14 |
| Physique | 3 | | Université | 11 |
| Biologie | 3 | | | |
| Économie | 3 | | | |
| Chimie, Commerce, Droit, Langues, Littérature, Médecine | 2 each | | | |

Eleven subjects and three levels, which is the point: a library of three courses is
technically non-empty and still answers "nothing here for you" to almost every visitor.
`theLibraryIsBroad` holds a floor well below what is shipped — it exists to catch a
collapse, not to freeze the contents.

Content is francophone and written for students in West Africa, so worked examples use
CFA francs, Lomé, mobile money, OHADA law, the local disease burden and the local
coastline. That is not decoration — an example a student recognises is one they can
check against what they already know.

## Attribution, and why it says what it says

**Every course here is text written for EduNova+.** It is not a copy or a translation
of anyone else's material. So `sourceName` is `EduNova+`, and `licence` is `CC BY 4.0` —
the licence *we* publish it under.

Naming an open textbook there instead would be a misattribution in the direction people
forget to look for. CC BY exists to make sure credit reaches the author; putting
"Siyavula Education" under a text Siyavula never wrote does not honour that, it
launders our work into someone else's name and makes them answerable for its errors.

The reader phrases the two cases differently, because they mean opposite things:

| Case | What the reader shows |
|---|---|
| Our own text | *Texte original EduNova+, réutilisable sous licence CC BY 4.0* |
| Adapted from a third party | *D'après <source> — sous licence <licence>* |

`CourseReaderComponent.isOwnText` decides between them. If a genuinely adapted course is
ever seeded, set its real source and the second sentence appears.

Outside material belongs in `link` blocks inside a chapter, named and licensed where it
sits. That keeps the credit next to the thing being credited.

`SeedContentLoader` refuses to install a course missing any of the three fields, and
logs an error rather than failing the deployment. Attribution is a licence condition,
not a nicety.

## Changing it

The JSON is generated, not hand-edited — 160 KB of nested structure is not a thing to
edit by hand, and the loader's forgiveness makes a typo silent. The sources live in
`scratchpad/lib/` (`part_maths.py`, `part_info.py`, `part_sciences.py`,
`part_sociales.py`, `part_lettres.py`) with `build.py` merging them.

`build.py` validates before writing and **refuses** on any problem: unknown domain or
level, a non-url-safe slug, a duplicate slug or block id, a chapter with no blocks, a
list with no items, a link with no url, an unclosed `**` or backtick. That last one
matters because the reader renders inline Markdown — an unclosed marker reaches the
student as a literal asterisk and reads as a typo.

The checks live in the builder rather than the loader on purpose. The loader is
deliberately forgiving: a malformed seed file logs an error and lets the deployment
continue, because an empty catalogue is a bad first impression and not an outage. That
is right for a deploy and wrong for authoring, where a course that silently fails to
install looks exactly like a course nobody wrote.

Block types the reader supports: `paragraph`, `heading`, `list`, `quote`, `code`,
`link`, `image`, `video`. Inline Markdown works in the first four — `**bold**`,
`*italic*`, `` `code` ``, `[texte](url)`.

## What this does not do

It is a starting library, not a syllabus. Each course is a primer: enough to be worth a
student's time and to show what the platform is for, not enough to replace a textbook.
Depth is meant to come from the AI generation — guides and quizzes built around what a
particular student is stuck on, which is the part still waiting on API credits.
