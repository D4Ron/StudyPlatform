# EduNova+ inside a course on the school's Moodle

How EduNova+ becomes part of a course on a Moodle platform such as IPNET's Learning
Hub (Moodle, Edwiser RemUI theme), as opposed to being a separate site: what exists
now, and what a real deployment would need.

## What the student sees

- **An EduNova+ block in the course's right-hand drawer.** Moodle 4 already has a block
  drawer there. The block knows which course it is in and recommends what to revise:
  this week's chapters first, then course material that has no guide yet, then what
  is already prepared. Each concept offers *Guide* and *Quiz*.
- **"✨ Guide" and "Quiz" buttons next to the course's own documents and weeks.** They ask
  the block to generate for that document's concept, and turn into "✓ Ouvrir le
  guide" once it is ready.
- **Results open over the course page**, in EduNova's compact layout, with a
  "Revenir au cours" button. The student never leaves the course.

## How it is built

**The block is a page of the web app: `/lms/panel`**
(`src/app/pages/lms/panel-component`). It handles its own sign-in (email or demo mode)
inside the frame, generates through the existing guide and quiz job endpoints, and
follows the job over the WebSocket. If the network blocks the WebSocket, it polls
`GET /api/jobs/{id}` instead. For each concept it remembers in the browser which
guide or quiz it produced.

**The LMS page and the block talk through `postMessage`:**

| From | Message | Meaning |
|---|---|---|
| block | `ready` | loaded, send me the course |
| LMS | `context` `{course, concepts[]}` | the course and what it contains, marking this week |
| LMS | `generate` `{conceptId, kind}` | a button on the course page was pressed |
| block | `status` `{conceptId, guide, quiz}` | what exists for a concept, so the page can update its buttons |
| block | `open` `{path}` | show this guide or quiz over the course |

The block accepts messages only from origins listed in `environment.lmsOrigins`.
Any page can frame it, but only the school's platform can tell it what to generate.

**Embedded mode.** Any page of the web app opened in a frame, or with `?embed=1`,
uses a compact layout: a collapsed sidebar, tighter spacing, no floating widgets,
and a "Plein écran" link.

## The demonstration page

`tools/lms-demo/index.html` recreates the CSC 360 course page in the RemUI style and
does the LMS side of the table above. It is a mock-up, it does not connect to the
real platform, and a banner says so.

```
python -m http.server 5500 --directory tools/lms-demo
```

Open `http://localhost:5500/`. By default it uses the web app at
`http://localhost:4200`; add `?app=https://…` to use a deployed one.

## What a real deployment needs

1. **A Moodle block plugin (`block_edunova`)**, installed by the platform's
   administrator. It renders the drawer frame, sends the course outline (Moodle's
   course API already provides sections and resources), and adds the buttons next to
   resources through a small JavaScript module. It replaces the demo page's script
   and nothing else.
2. **The web app's host must allow framing by the platform:**
   `Content-Security-Policy: frame-ancestors 'self' https://ipnetlearninghub.com`, and
   no `X-Frame-Options: DENY`.
3. **Document content.** Today a guide is generated from the concept's name. Sending
   the PDF itself (Moodle can serve it to a plugin) would let EduNova+ use the
   existing document-based generation, so guides follow the teacher's own material.

## Future work: LTI 1.3

The plugin above still needs the student to sign in to EduNova+ once. LTI 1.3,
Moodle's standard for external tools, would remove that step and add more:

- sign-in carried over from Moodle (an OIDC launch);
- the course and role passed with the launch, so EduNova+ could create or join the
  matching group;
- quiz scores sent back to the Moodle gradebook (Assignment and Grade Services).
