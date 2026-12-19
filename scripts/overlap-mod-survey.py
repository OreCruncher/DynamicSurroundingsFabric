#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
# Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric
"""
Finds mods that may do what one of our features does (rain, fog, clouds, auroras, waves, footsteps, reverb...), for
lib/platform/FeatureConflict: Modrinth's client mods for a Minecraft version, searched by each feature's words, past a
download count (50k by default), less libraries, shaders, resource packs and datapacks. Each is fetched (Modrinth's
SHA-1 checked; Fabric's file first, else NeoForge's), only ever read as a zip, never run, and its jar scored against
each feature by what it holds:

  lang      its en_us text (settings and their tooltips): strong, it says what it does
  assets    its asset files' names (textures, particles, sounds, shaders)
  classes   its class names
  mixins    the game classes its mixin classes name (the weather renderer, the cloud renderer, the sound engine...):
            the strongest sign it changes what one of ours changes

Mods whose id KnownMod already names are marked "known". The jars go in build/overlap-mods/<version>/ (and, with
--copy-to, into a folder of your own as well), and the report into overlap-report.txt there: each mod by how likely
an overlap is, with the evidence. Judge it by reading the mods themselves (their settings, effect files, class names),
then add the overlaps to KnownMod and FeatureConflict.

    python scripts/overlap-mod-survey.py                           26.3, 50k downloads or more
    python scripts/overlap-mod-survey.py --version 26.4 --min-downloads 100000
    python scripts/overlap-mod-survey.py --slug immersivevfx      those only, whatever their downloads
    python scripts/overlap-mod-survey.py --list                   only list what the searches find
    python scripts/overlap-mod-survey.py --copy-to C:/mods        also copy each jar there

CurseForge-only mods aren't searched (its API needs a key): look those up by hand. Modrinth's search matches titles
and descriptions, so a mod that describes itself in other words can still be missed.
"""
import argparse
import hashlib
import json
import os
import re
import shutil
import sys
import zipfile
from pathlib import Path

# The scripts' shared Modrinth code, beside this one
sys.path.insert(0, str(Path(__file__).resolve().parent))
import modrinth_api as api  # noqa: E402

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
KNOWN_MOD = os.path.join(REPO, 'common', 'src', 'main', 'java', 'org', 'orecruncher', 'dsurround', 'lib', 'platform',
                         'KnownMod.java')
LOADERS = ('fabric', 'neoforge', 'quilt')
LEAVE_OUT = ('library', 'datapack', 'resourcepack', 'shader')

# Each feature of ours: the words searched for on Modrinth, the pattern its evidence must match in a jar's text and
# names, and the game classes (simple names) a mixin of a mod doing the same would target
FEATURES = {
    'particle weather': dict(
        queries=['rain', 'snow', 'weather', 'precipitation', 'storm'],
        words=r'rain(?!bow)|snowfall|snowflake|precipitation|raindrop|puddle|sandstorm|dust storm|blizzard',
        targets=r'WeatherEffectRenderer|ClientLevel.*tickRain|WeatherRenderState'),
    'ground fog / fog': dict(
        queries=['fog', 'mist', 'atmosphere', 'haze'],
        words=r'fog|mist|haze|atmospher',
        targets=r'FogRenderer|FogEnvironment|AtmosphericFog|FogData'),
    'clouds': dict(
        queries=['clouds', 'sky'],
        words=r'cloud',
        targets=r'CloudRenderer'),
    'aurora / sky': dict(
        queries=['aurora', 'northern lights', 'sky'],
        words=r'aurora|northern light|borealis|night sky|starfield|shooting star',
        targets=r'SkyRenderer'),
    'lightning': dict(
        queries=['lightning', 'thunder'],
        words=r'lightning|thunder',
        targets=r'LightningBolt|LightningBoltRenderer'),
    'water: waves, ripples, wakes, foam': dict(
        queries=['waves', 'ripples', 'water effects', 'splash', 'wakes', 'foam'],
        words=r'wave|ripple|wake|foam|splash|shore|surf',
        targets=r'WaterFluid|BoatRenderer|Boat\b'),
    'waterfalls': dict(
        queries=['waterfall'],
        words=r'waterfall|cascade',
        targets=r''),
    'falling leaves / wind': dict(
        queries=['falling leaves', 'leaves', 'wind'],
        words=r'falling lea|leaf (?:particle|drop)|leaves fall|wind(?!ow)|gust|breeze|sway',
        targets=r'FallingLeavesBlock|LeafLitter|TintedParticleLeavesBlock'),
    'wind debris / settling leaves': dict(
        queries=['debris', 'tumbleweed', 'wind particles', 'leaf litter', 'falling leaves'],
        words=r'debris|tumbleweed|blowing (?:grass|leaves|petals)|wind.?blown|leaf (?:pile|litter)|leaves (?:settle|pile|land)|petal',
        targets=r'FallingParticle|FallingLeavesParticle|FallingLeavesBlock'),
    'fireflies / ambient particles': dict(
        queries=['fireflies', 'ambient particles', 'particles'],
        words=r'firefl|ambient particle|dust mote|pollen',
        targets=r'ParticleEngine|FireflyBush'),
    'footsteps / footprints': dict(
        queries=['footsteps', 'footprints', 'footstep sounds'],
        words=r'footstep|footprint|step sound|walking sound',
        targets=r'playStepSound|SoundType'),
    'sound: reverb, occlusion, ambience': dict(
        queries=['sound physics', 'reverb', 'ambient sounds', 'ambience', 'sound'],
        words=r'reverb|occlusion|echo|acoustic|ambien(?:t|ce) sound|cave sound|biome sound',
        targets=r'SoundEngine|ChannelAccess|Channel\b|SoundManager|Library'),
    'music': dict(
        queries=['music'],
        words=r'music|soundtrack|song',
        targets=r'MusicManager|MusicInfo'),
    'seasons': dict(
        queries=['seasons'],
        words=r'season|autumn|winter|spring|summer',
        targets=r''),
    'heat haze': dict(
        queries=['heat haze', 'heat distortion', 'shimmer'],
        words=r'heat (?:haze|shimmer|distortion|wave)|mirage',
        targets=r''),
    'breath / mob effects': dict(
        queries=['breath', 'frost breath', 'immersive'],
        words=r'frost breath|cold breath|breath',
        targets=r''),
    'dynamic lights': dict(
        queries=['dynamic lights'],
        words=r'dynamic light',
        targets=r'LightTexture|LevelLightEngine'),
}

GAME_CLASS = re.compile(rb'net/minecraft/[A-Za-z0-9_/$]+')
WORD = {name: re.compile(f['words'], re.I) for name, f in FEATURES.items()}
TARGET = {name: re.compile(f['targets']) for name, f in FEATURES.items() if f['targets']}


def known_ids():
    """The mod ids KnownMod names, normalized"""
    with open(KNOWN_MOD, encoding='utf-8') as f:
        text = f.read()
    ids = set()
    for args in re.findall(r'^\s*[A-Z_]+\((.*?)\)\s*[,;]', text, re.M):
        ids.update(api.normal_id(i) for i in re.findall(r'"([^"]+)"', args))
    return ids


def candidates(version, min_downloads, queries, log):
    """Client mods for a version matching any query, past the count, each once, with the queries that found it"""
    facets = [['versions:' + version], ['project_type:mod'], ['client_side:required', 'client_side:optional']]
    found = {}
    for query in queries:
        hits = api.search(facets, min_downloads, query=query, leave_out=LEAVE_OUT)
        log('  "%s": %d' % (query, len(hits)))
        for hit in hits:
            entry = found.setdefault(hit['slug'], dict(hit, queries=[]))
            entry['queries'].append(query)
    return sorted(found.values(), key=lambda h: -h['downloads'])


def file_for(slug, version):
    """The mod's newest primary file for the version, on the first loader it has, and the loaders that version runs on"""
    versions = api.get_json(api.API + '/project/%s/version' % slug, game_versions=[version])
    for loader in LOADERS:
        for v in versions:
            if loader in v['loaders']:
                files = [f for f in v['files'] if f.get('primary')] or v['files']
                return v['version_number'], v['loaders'], files[0]
    return None, None, None


def fetch(slug, version, folder):
    number, loaders, file = file_for(slug, version)
    if file is None:
        return None, 'no file for %s' % version, []
    path = os.path.join(folder, file['filename'])
    if not os.path.exists(path):
        with open(path, 'wb') as out:
            out.write(api.get(file['url']))
    with open(path, 'rb') as f:
        if hashlib.sha1(f.read()).hexdigest() != file['hashes']['sha1']:
            os.remove(path)
            return None, 'SHA-1 mismatch: removed', []
    return path, number, loaders


def mixin_classes(z, names):
    """The class files of the jar's mixins, from its mixin configs' package and class lists"""
    configs = [n for n in names if n.endswith('.json') and 'mixins' in n.rsplit('/', 1)[-1] and '/' not in n.strip('/')]
    classes = set()
    for config in configs:
        try:
            data = json.loads(z.read(config).decode('utf-8', 'replace'), strict=False)
        except ValueError:
            continue
        package = (data.get('package') or '').replace('.', '/')
        for key in ('mixins', 'client', 'server'):
            for c in data.get(key) or []:
                classes.add('%s/%s.class' % (package, c.replace('.', '/')))
    return [c for c in classes if c in names]


def lang_text(z, names):
    """Its en_us lang entries, keys and text, from any namespace"""
    lines = []
    for n in names:
        if re.match(r'^assets/[^/]+/lang/en_us\.json$', n):
            try:
                data = json.loads(z.read(n).decode('utf-8', 'replace'), strict=False)
                lines += ['%s = %s' % (k, v) for k, v in data.items() if isinstance(v, str)]
            except ValueError:
                pass
        elif re.match(r'^assets/[^/]+/lang/en_us\.lang$', n):
            lines += z.read(n).decode('utf-8', 'replace').splitlines()
    return lines


def scan(jar):
    """For each feature: (score, evidence lines)"""
    with zipfile.ZipFile(jar) as z:
        names = z.namelist()
        lang = lang_text(z, names)
        assets = [n for n in names if n.startswith('assets/') and not n.endswith('/') and '/lang/' not in n]
        classes = [n for n in names if n.endswith('.class')]
        targets = set()
        for c in mixin_classes(z, set(names)):
            for t in GAME_CLASS.findall(z.read(c)):
                targets.add(t.decode().rsplit('/', 1)[-1])
    result = {}
    for name in FEATURES:
        word = WORD[name]
        lang_hits = [line for line in lang if word.search(line)]
        asset_hits = [a for a in assets if word.search(a.rsplit('/', 1)[-1].replace('_', ' '))]
        class_hits = [c for c in classes if word.search(re.sub(r'(?<=[a-z])(?=[A-Z])', ' ', c.rsplit('/', 1)[-1]))]
        target_hits = sorted(t for t in targets if name in TARGET and TARGET[name].search(t))
        score = 3 * min(len(lang_hits), 10) + min(len(asset_hits), 10) + min(len(class_hits), 10) + 8 * len(target_hits)
        if score:
            evidence = ['mixins: ' + ', '.join(target_hits)] if target_hits else []
            evidence += ['lang: ' + line[:150] for line in lang_hits[:4]]
            if asset_hits:
                evidence.append('assets (%d): %s' % (len(asset_hits), ', '.join(a.rsplit('/', 1)[-1] for a in asset_hits[:5])))
            if class_hits:
                evidence.append('classes (%d): %s' % (len(class_hits), ', '.join(c.rsplit('/', 1)[-1][:-6] for c in class_hits[:6])))
            result[name] = (score, evidence)
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--version', default='26.3')
    parser.add_argument('--min-downloads', type=int, default=50_000)
    parser.add_argument('--slug', action='append', default=[], help='these mods only, whatever their downloads')
    parser.add_argument('--list', action='store_true', help='only list what the searches find')
    parser.add_argument('--out', default=None, help='where jars and the report go (build/overlap-mods/<version>)')
    parser.add_argument('--copy-to', default=None, help='also copy each jar into this folder')
    args = parser.parse_args()
    # Mod titles carry emoji, which Windows' console code page can't print
    sys.stdout.reconfigure(encoding='utf-8', errors='replace')
    log = lambda text: print(text, flush=True)  # noqa: E731

    if args.slug:
        mods = [{'slug': s, 'title': s, 'downloads': None, 'queries': []} for s in args.slug]
    else:
        queries = sorted({q for f in FEATURES.values() for q in f['queries']})
        log('Searching Modrinth for %s, %d or more downloads:' % (args.version, args.min_downloads))
        mods = candidates(args.version, args.min_downloads, queries, log)
    if not mods:
        sys.exit('Nothing found')
    if args.list:
        for m in mods:
            print('%-34s %10s  %-40s %s' % (m['slug'], m['downloads'] if m['downloads'] is not None else '-',
                                             m['title'][:40], ', '.join(m['queries'])))
        print('%d mods' % len(mods))
        return

    folder = args.out or os.path.join(REPO, 'build', 'overlap-mods', args.version)
    os.makedirs(folder, exist_ok=True)
    if args.copy_to:
        os.makedirs(args.copy_to, exist_ok=True)
    known = known_ids()
    rows = []
    for n, m in enumerate(mods, 1):
        log('[%d/%d] %s' % (n, len(mods), m['slug']))
        try:
            jar, number, loaders = fetch(m['slug'], args.version, folder)
        except Exception as e:  # one mod's failure (a removed file, a timeout) costs only itself
            jar, number, loaders = None, 'fetch failed: %s' % e, []
        if jar is None:
            rows.append((0, m, number, [], set(), {}))
            continue
        if args.copy_to:
            shutil.copy2(jar, os.path.join(args.copy_to, os.path.basename(jar)))
        ids = api.mod_ids(jar)
        try:
            found = scan(jar)
        except zipfile.BadZipFile:
            found = {}
        best = max((s for s, _ in found.values()), default=0)
        rows.append((best, m, number, loaders, ids, found))

    report = os.path.join(folder, 'overlap-report.txt')
    with open(report, 'w', encoding='utf-8') as out:
        out.write('Mods for %s that may overlap our features, most likely first (score: lang x3, mixin target x8,\n'
                  'assets and classes x1, each capped). "known": KnownMod names it already.\n\n' % args.version)
        for best, m, number, loaders, ids, found in sorted(rows, key=lambda r: -r[0]):
            flag = ' [known]' if ids & known else ''
            out.write('== %s (%s)%s  %s downloads, %s %s, ids %s\n' % (
                m['title'], m['slug'], flag, m['downloads'] if m['downloads'] is not None else '?', number,
                '/'.join(loaders), ', '.join(sorted(ids)) or '?'))
            if m.get('description'):
                out.write('   %s\n' % m['description'][:200])
            for name, (score, evidence) in sorted(found.items(), key=lambda kv: -kv[1][0]):
                if score < 3:
                    continue
                out.write('   %-36s %3d\n' % (name, score))
                for line in evidence:
                    out.write('      %s\n' % line)
            out.write('\n')
    log('Report: %s' % os.path.relpath(report, REPO).replace(os.sep, '/'))


if __name__ == '__main__':
    main()
