# -*- coding: utf-8 -*-
"""Merges the parts into the seed file, refusing to write anything malformed.

The loader is deliberately forgiving — a broken seed file logs an error and the
deployment carries on with an empty catalogue rather than failing. That is the
right call for a deployment and the wrong one for authoring, because a course
that silently fails to install looks exactly like a course nobody wrote. So the
checks live here instead, and they are fatal.
"""
import io
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import part_maths, part_info, part_sciences, part_sociales, part_lettres

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.normpath(os.path.join(
    HERE, '..', '..', 'content', 'src', 'main', 'resources', 'seed', 'courses.json'))

LEVELS = {'MIDDLE_SCHOOL', 'HIGH_SCHOOL', 'UNIVERSITY'}
DOMAINS = {
    'Informatique', 'Mathématiques', 'Physique', 'Biologie', 'Chimie',
    'Langues', 'Littérature', 'Économie', 'Droit', 'Médecine', 'Commerce',
}
BLOCK_TYPES = {'paragraph', 'heading', 'list', 'quote', 'code', 'link',
               'image', 'video'}

courses = (part_maths.COURSES + part_info.COURSES + part_sciences.COURSES
           + part_sociales.COURSES + part_lettres.COURSES)

errors = []
seen_slugs = set()
seen_ids = set()

for c in courses:
    slug = c['slug']
    where = 'course %s' % slug

    if slug in seen_slugs:
        errors.append('%s: duplicate slug' % where)
    seen_slugs.add(slug)

    if not re.match(r'^[a-z0-9]+(-[a-z0-9]+)*$', slug):
        errors.append('%s: slug is not url-safe' % where)
    if c['level'] not in LEVELS:
        errors.append('%s: unknown level %r' % (where, c['level']))
    if c['domain'] not in DOMAINS:
        errors.append('%s: unknown domain %r' % (where, c['domain']))
    for field in ('title', 'summary', 'sourceName', 'sourceUrl', 'licence'):
        if not c.get(field, '').strip():
            errors.append('%s: %s is blank' % (where, field))

    chapters = c['content']['chapters']
    if len(chapters) < 2:
        errors.append('%s: only %d chapter(s)' % (where, len(chapters)))

    for ch in chapters:
        cid = '%s/%s' % (slug, ch['id'])
        if cid in seen_ids:
            errors.append('%s: duplicate chapter id' % cid)
        seen_ids.add(cid)
        if not ch['blocks']:
            errors.append('%s: no blocks' % cid)
        for b in ch['blocks']:
            bid = '%s/%s' % (cid, b['id'])
            if bid in seen_ids:
                errors.append('%s: duplicate block id' % bid)
            seen_ids.add(bid)
            if b['type'] not in BLOCK_TYPES:
                errors.append('%s: unknown block type %r' % (bid, b['type']))
            if b['type'] == 'list' and not b.get('items'):
                errors.append('%s: list with no items' % bid)
            if b['type'] == 'link' and not b.get('url'):
                errors.append('%s: link with no url' % bid)
            if b['type'] in ('paragraph', 'heading', 'quote', 'code'):
                if not b.get('text', '').strip():
                    errors.append('%s: %s with no text' % (bid, b['type']))
            # An unclosed ** or ` renders as a literal asterisk or backtick in
            # the reader, which looks like a typo to the student.
            for text in [b.get('text', '')] + list(b.get('items', [])):
                if b['type'] == 'code':
                    continue
                if text.count('`') % 2:
                    errors.append('%s: odd number of backticks' % bid)
                if text.count('**') % 2:
                    errors.append('%s: unclosed bold marker' % bid)

if errors:
    print('REFUSING TO WRITE — %d problem(s):' % len(errors))
    for e in errors:
        print('  ' + e)
    sys.exit(1)

payload = {
    '_comment': (
        "Bibliothèque publique EduNova+. Texte original, publié sous CC BY 4.0 — "
        "voir docs/seed-library.md. Généré par scratchpad/lib/build.py ; "
        "modifier les sources plutôt que ce fichier."
    ),
    'courses': courses,
}

with io.open(OUT, 'w', encoding='utf-8', newline='\n') as f:
    json.dump(payload, f, ensure_ascii=False, indent=2)
    f.write('\n')

# Report
by_domain = {}
by_level = {}
blocks = words = 0
for c in courses:
    by_domain[c['domain']] = by_domain.get(c['domain'], 0) + 1
    by_level[c['level']] = by_level.get(c['level'], 0) + 1
    for ch in c['content']['chapters']:
        for b in ch['blocks']:
            blocks += 1
            words += len((b.get('text', '') + ' '
                          + ' '.join(b.get('items', []))).split())

print('wrote %s' % OUT)
print('%d courses, %d chapters, %d blocks, ~%d words'
      % (len(courses),
         sum(len(c['content']['chapters']) for c in courses),
         blocks, words))
print('by domain: ' + ', '.join('%s %d' % kv for kv in sorted(by_domain.items())))
print('by level:  ' + ', '.join('%s %d' % kv for kv in sorted(by_level.items())))
print('size: %.0f KB' % (os.path.getsize(OUT) / 1024.0))
