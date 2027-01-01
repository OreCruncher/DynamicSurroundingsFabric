---
name: mod-surveys
description: >-
  Survey what blocks, items, biomes and overlapping mods need from Dynamic Surroundings' configs: block effect tags, item sound classes, popular Modrinth mods, FeatureConflict candidates, biome selector and biome dump comparisons. Use when adding support for a mod, after a Minecraft upgrade, or when rewriting biome selectors.
---

# Surveys of blocks, items, biomes and other mods

What the findings are written into (tags, biome traits, scripts) is in `.claude/rules/configs-and-biomes.md`; features
standing aside for a mod are in `.claude/rules/mod-compat.md`.

## Block effects and biome mods
- Block effects by block: `python scripts/block-effect-survey.py` lists each block new since 1.21.1 (`--all` every
  block, `--mod <jar>` a mod's, `--untagged` only those with none) with the effect tags and `blocks.json` rules it gets
  and the vanilla/`c:` tags that say what it is, for judging what is missing; first it lists our entries naming a block
  or tag the jars don't have (a rename drops a block from an effect silently). Run it on every Minecraft upgrade.
  For mods: `python scripts/biome-mod-survey.py [--version 26.3] [--min-downloads N] [--slug s ...] [--list]` finds
  Modrinth's biome mods for the version past a download count (a million by default; less libraries and datapacks),
  fetches each (SHA-1 checked, read only as a zip) into `build/biome-mods/<version>/`, drops those with no blocks and
  writes each survey beside it. Judge them, then add entries to `assets/<mod id>/dsconfigs/tags/block/effects/`, each
  `"required": false`; prefer the mod's own tags (`#promenade:leaf_piles`, BetterX's `#wover:vegetation/vines`).

## Item sounds
- Item sounds by mod: an item's class and armor family come from its components, set in code, so the survey runs the
  game. `python scripts/item-mod-survey.py fetch [--min-downloads N] [--slug s] [--leave-out id] [--list]` puts
  Modrinth's NeoForge equipment mods past 250k downloads (only those adding items) and their required dependencies in
  `neoforge/run-pack/item-survey`, and prints the run: `./gradlew :neoforge:runClientPack -Ppack=item-survey
  [-Pneoforge_version=...] -Pscenario=scripts/bench/item-dump.json` (writes `/dsdump items`, closes the game); then
  `item-mod-survey.py report` lists each mod's armor families, classes and the dump's "needs a look" lines (also in
  `build/item-mods/<version>/report.txt`). Fixes go in `assets/<mod id>/dsconfigs/tags/item/effects/`
  (`is_<family>_armor`, `is_<class>`), each `"required": false`. `/dsdump items <namespace>` dumps one mod's items.

## Overlapping mods
- Mods that may do what one of our features does, for `FeatureConflict`: `python scripts/overlap-mod-survey.py
  [--version 26.3] [--min-downloads N] [--slug s ...] [--list] [--copy-to DIR]` searches Modrinth's client mods for the
  version by each feature's words (past 50k downloads, less libraries, shaders and packs), fetches each (SHA-1 checked,
  read only as a zip) into `build/overlap-mods/<version>/`, and scores each jar per feature by its en_us text, asset
  and class names, and the game classes its mixins name (`overlap-report.txt` there; mods `KnownMod` names are marked
  known). Read the likely ones' settings and files before adding a conflict; CurseForge-only mods aren't searched.
  The scripts reading Modrinth share `scripts/modrinth_api.py` (search past a download count, the hash-checked
  download cache in `build/modpack-cache`, a jar's mod ids): a new one imports it rather than its own copy.

## Biome selectors and dumps
- Rewriting biome selectors (moving a fragment into `scripts.json`, say): `python scripts/biome-selector-diff.py
  [--since REV] [--dump biomes.txt]` checks each rule matches the same biomes as at REV (HEAD by default), def.
  functions expanded: proved over every combination of its traits and terms, and checked on each biome of a
  `/dsdump biomes` file (the newest found). Rules pair by position. Exits 1 on any difference. `--match "SELECTOR"`
  lists the biomes a dump has that a new rule's selector matches.
- Biome dumps: `python scripts/dump-diff.py OLD NEW [--sounds]` lists only what changed (traits, their sources, the
  "Biomes to check" list); `--keep DUMP` saves a copy to `build/dumps` before the next dump overwrites it.
