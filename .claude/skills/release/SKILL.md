---
name: release
description: >-
  Prepare, check or publish a Dynamic Surroundings release: pre-release checks, mod_version, changelog heading, versions.json, tags, upload order, and version popularity stats. Use when a release is being prepared or its checklist is asked for.
---

# Releasing

How versions are numbered is in `AGENTS.md`, "Versions". Also before a release: the client leak check (the `bench` skill)
and the jars tried in a real launcher, once each loader (`AGENTS.md`, the class tweaker). The user commits, tags and
uploads; don't unless asked.

## Steps
- Before a release, launch each loader once with the other seasons mod (`-Pseasons=serene` on Fabric,
  `-Pseasons=ecliptic` on NeoForge): the clock shows the season, rain or snow follows it (a winter solar term snows on
  plains with Ecliptic Seasons) and so does frost breath. Daily runs only cover the pairing each loader plays with.
- A release sets `mod_version` in `gradle.properties`, adds a changelog heading `DynamicSurroundings-<mc>-<version>`
  and a `versions.json` entry, and `recommend`, under its Minecraft version (the update check compares only within a
  Minecraft version, so 0.4.8 and 5.0.0 never meet), and is tagged `<mc>-<version>` (`1.21.11-5.0.1`). The jar's name
  already carries the Minecraft version.
- The update check reads `versions.json` from `main`, so upload the jars before that entry reaches `main`, or players
  are told about a version they can't download.
- Every line's changelog links in `versions.json` point at `main`'s one `CHANGELOG.md` (`blob/main/CHANGELOG.md#...`),
  whichever branch the release came from, so a heading has to be in `main`'s copy for its link to work.

## Version popularity
- Minecraft version popularity: `python scripts/modrinth-version-stats.py [slug ...]` prints Modrinth's download
  share by game version and loader, for refreshing `VERSION_STATS.md` (its "How to refresh" says how).
