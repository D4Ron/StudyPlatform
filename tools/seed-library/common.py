# -*- coding: utf-8 -*-
"""Shared helpers for building the seed library.

Attribution note. Every course below is text written for EduNova+, not a copy or
a translation of someone else's material. So the source is EduNova+ and the
licence is the one we release it under, CC BY 4.0. Naming an open textbook here
instead would claim a provenance that does not exist, which is its own kind of
licence problem. Genuine outside material appears as `link` blocks inside the
chapters, each naming its own source and licence where it sits.
"""

OWN_SOURCE = 'EduNova+'
OWN_URL = 'https://github.com/D4Ron/StudyPlatform'
OWN_LICENCE = 'CC BY 4.0'


def p(text):
    return {'type': 'paragraph', 'text': text}


def h(text):
    return {'type': 'heading', 'text': text}


def ul(*items):
    return {'type': 'list', 'items': list(items)}


def quote(text):
    return {'type': 'quote', 'text': text}


def code(text):
    return {'type': 'code', 'text': text}


def link(text, url, caption=None, kind='resource'):
    b = {'type': 'link', 'text': text, 'url': url, 'linkKind': kind}
    if caption:
        b['caption'] = caption
    return b


def chapter(cid, title, *blocks):
    numbered = []
    for i, b in enumerate(blocks):
        b = dict(b)
        b['id'] = '%s-b%d' % (cid, i + 1)
        numbered.append(b)
    return {'id': cid, 'title': title, 'blocks': numbered}


def course(slug, title, summary, domain, level, *chapters):
    return {
        'slug': slug,
        'title': title,
        'summary': summary,
        'domain': domain,
        'level': level,
        'sourceName': OWN_SOURCE,
        'sourceUrl': OWN_URL,
        'licence': OWN_LICENCE,
        'content': {'chapters': list(chapters)},
    }
