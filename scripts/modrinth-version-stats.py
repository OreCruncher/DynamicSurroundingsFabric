#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
# Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

"""Download share by Minecraft version (1.20+) for a set of Modrinth projects.

Usage: python scripts/modrinth-version-stats.py [--from VERSION] [slug ...] > tables.md
Prints one Markdown table per project. No API key needed. --from counts versions from an older one
(--from 1.12.2, say); 1.20 by default.
"""
import re
import sys
from collections import defaultdict
from pathlib import Path

# The scripts' shared Modrinth code, beside this one
sys.path.insert(0, str(Path(__file__).resolve().parent))
import modrinth_api as api  # noqa: E402

DEFAULT_SLUGS = ['dynamicsurroundingsfabric', 'fabric-api', 'sodium', 'iris', 'jei']
LOADERS = ('fabric', 'neoforge', 'forge', 'quilt')


def key(v):
    return [int(x) for x in re.findall(r'\d+', v)]


FROM = [1, 20]


def wanted(v):
    # Release versions only (no snapshots/pre-releases), from FROM on, the year-based 26.x+ included
    if not re.fullmatch(r'[\d.]+', v):
        return False
    k = key(v)
    return k[0] >= 26 or (k[0] == 1 and k >= FROM)


def fetch(slug):
    return api.get_json(f'{api.API}/project/{slug}/version')


def report(slug):
    total = defaultdict(float)
    loaders = defaultdict(lambda: defaultdict(float))
    for ver in fetch(slug):
        gvs = [g for g in ver['game_versions'] if wanted(g)]
        if not gvs:
            continue
        # A file listing several game versions has its downloads split evenly between them
        share = ver['downloads'] / len(gvs)
        lds = [l for l in ver['loaders'] if l in LOADERS] or ['other']
        for g in gvs:
            total[g] += share
            for l in lds:
                loaders[g][l] += share / len(lds)
    s = sum(total.values())
    since = '.'.join(map(str, FROM))
    print(f'### {slug}\n\n{since}+ downloads: {s:,.0f}\n')
    print('| Version | Downloads | Share | Loaders |')
    print('|---|---:|---:|---|')
    for g in sorted(total, key=key):
        ld = ', '.join(f'{l} {v / total[g]:.0%}' for l, v in sorted(loaders[g].items(), key=lambda x: -x[1]))
        print(f'| {g} | {total[g]:,.0f} | {total[g] / s:.1%} | {ld} |')
    print()


if __name__ == '__main__':
    args = sys.argv[1:]
    if args[:1] == ['--from']:
        FROM = key(args[1])
        args = args[2:]
    for slug in args or DEFAULT_SLUGS:
        report(slug)
