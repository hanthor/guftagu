#!/usr/bin/env python3
"""Checks the App Store text: every file is there, fits Apple's limit, and the description keeps the credit and the warning."""
import pathlib
import sys

LISTING = pathlib.Path(__file__).resolve().parent / 'app-store'
# Apple counts keywords and review notes in bytes, the rest in characters.
LIMITS = {
    'name.txt': (30, 'characters'),
    'subtitle.txt': (30, 'characters'),
    'keywords.txt': (100, 'bytes'),
    'description.txt': (4000, 'characters'),
    'review-notes.txt': (4000, 'bytes'),
}
REQUIRED = ('IndicVoices', 'AI4Bharat', 'CC BY 4.0', 'Nobody has listened to every')


def problems(listing):
    found = []
    for name, (limit, unit) in LIMITS.items():
        file = listing / name
        if not file.is_file():
            found.append(f'{name} is missing')
            continue
        text = file.read_text(encoding='utf-8').strip()
        size = len(text.encode()) if unit == 'bytes' else len(text)
        if not text:
            found.append(f'{name} is empty')
        elif size > limit:
            found.append(f'{name} has {size} {unit}; the limit is {limit}')
        if name == 'description.txt':
            found += [f'{name} must say "{phrase}"' for phrase in REQUIRED if phrase not in text]
    return found


if __name__ == '__main__':
    found = problems(LISTING)
    print('\n'.join(found) or 'The App Store text is ready.')
    sys.exit(bool(found))
