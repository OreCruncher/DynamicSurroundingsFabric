---
paths:
  - "**/dsconfigs/**"
  - "**/config/biome/**"
  - "**/config/libraries/**"
  - "**/config/data/**"
  - "**/config/block/**"
  - "**/config/ScriptDefinitionLoader.java"
  - "**/lib/scripting/**"
  - "**/lib/resources/**"
  - "**/tags/**"
  - "**/runtime/variables/**"
  - "**/commands/DumpCommand.java"
  - "**/commands/ScriptCommand.java"
---

# Shipped configs: script definitions, client-side tags, biome traits

(Split from AGENTS.md; loaded when Claude reads a matching file.)

## Script definitions
- Script definitions (`dsconfigs/scripts.json`, any namespace; `config/ScriptDefinitionLoader`, `lib/scripting/ScriptDefinitions`):
  `constants`, `biome` and `conditions` sections, names written bare and used as `def.NAME` / `def.name()`. Loaded at
  VERY_HIGH, before the biome library checks its rules; ours first, a later file's name replaces (logged, whatever its
  section). Constants go to both engines (`BiomeConditionEvaluator` for `biomeSelector`, `ConditionEvaluator` for
  the rest), each section's functions to its own (`defineScripts`). `Environment` keeps them in a layer of their own,
  replaced whole each reload; `def.` is reserved, so code can't use it and a definition can't replace code. Functions
  take no arguments, may use each other (compiled in dependency order; loops and unknown or other-section names are
  reported and left out with what uses them); one of constants and pure functions folds to a constant. Names ignore
  case, as every script name does. `ConfigFuzz` skips the file; `ScriptDefinitionsTests` fuzzes it.
  `ExecutionContext`'s caches of compiled scripts are one object each reload replaces whole, once the engine has the
  new definitions (`Compiled`); a compile keeps its result in the caches it took as it began. Clearing shared maps, a
  compile on another thread that had checked the definitions were current could store an old result after the
  clearing, kept until the next reload (`ExecutionContextReloadTests`; found in OreLib 3.7.0's copy, 2026-12-20).
  An unknown name's error suggests the nearest known one, code names and `def.` names alike (`engine/NameSuggestions`,
  from OreLib 3.7.0: within a quarter of the name's length in edits, ignoring case): "Unable to locate variable
  'diurnal.isDayy' (did you mean 'diurnal.isDay'?)", and for a call `RpnConverter` names the function ("Unexpected
  '(': Unable to locate function 'math.sqr' (did you mean 'math.sqrt'?)").
  A `Float` from the game (a function's result, a variable's value: `Call`, `Variable`) reaches scripts as the
  decimal it reads as (`ScriptHelpers.fromGame`/`decimalOf`, `Double.parseDouble(Float.toString(f))` without the
  text, `GameFloatTests`): widened, a jungle's 0.95F was 0.949999988 and failed `biome.getTemperature() >= 0.95`, 0.4F
  failed `<= 0.4`, and every game value failed `==` against the number it shows as. Hand floats over as they are.

## Tags
- Tags in `dsconfigs/tags/<registry>/...` are client-side tag definitions. Reference other tags with `#`
  (`#c:is_cold`); a plain `c:` entry is a mistake (a test checks).
  Tagging a biome's kind stops `BiomeEffectsAnalyzer` (music, loops, grass) for it altogether, so whatever else that
  guess gave goes too: compare the biome's traits in `/dsdump biomes` before and after, and tag what it should keep
  (Incendium's weeping valley lost SPOOKY, Terralith's warped mesa SANDY, SPARSE_VEGETATION and WASTELAND).

## Biome traits
- Biome traits (`config/biome/biometraits`) hold tables of what vanilla has, so **on every Minecraft version upgrade
  bring them up to date** from the new game's data (`data/minecraft/worldgen/biome/*.json` in the game jar, and its
  biome tags): `VanillaBiomeAnalyzer` needs an entry for each new biome (and removed ones dropped);
  `BiomeEffectsAnalyzer` each biome's `background_music` and ambient `loop` sound ids (unzip the biome files and grep
  `"sound"`/`"loop"`: 26.2 added `music.overworld.sulfur_caves`, 26.3 the `dappled_forest` biome); `BiomeNameFallbackAnalyzer` any new naming words;
  the `dsconfigs/tags` `is_*` files any vanilla tag changes, and every vanilla tag a `dsconfigs/tags` file names (26.2
  emptied `#minecraft:dirt` of grass, podzol, mycelium, mud and moss, into `#grass_blocks`, `#mud`, `#moss_blocks`;
  `#substrate_overworld` holds them all). 26.3 moved `worldgen/configured_feature` to `worldgen/feature`, flat with no
  `config`, added weighted selectors, and moved spawns into the `minecraft:gameplay/natural_mob_spawns` attribute, all of
  which `BiomeDefinitions` reads. Also check how the client gets music and climate:
  `BiomeEvidence.of` reads music from environment attributes on 26.2 (it was `BiomeSpecialEffects` on 1.21.1).
  `everySoundInTheTableIsVanillas` catches only removed ids, not new ones.
