---
name: bench
description: >-
  Run and read Dynamic Surroundings performance and visual test runs: bench scenarios and chains, the client leak check, modpack runs, low-end stand-ins, RenderDoc frames. Use when asked to bench, measure, profile, compare settings or frame times, check for leaks, or try the mod in a modpack.
---

# Bench runs, leak check, modpack runs, frame captures

Read `.claude/rules/profiling-and-diagnostics.md` too before reading or comparing recordings: what each event and timer
means, and how `scripts/jfr-summary.py` weighs them. Results worth keeping go in `BENCHMARKS.md`.

## Bench scenarios
- Bench scenarios (`scripts/bench/README.md`): `./gradlew :fabric:runClientBench -Pscenario=<file>` (or
  `runClientBenchPotatoCpu`) opens or makes a world in `<platform>/run-bench`, records each run's settings in its scene
  (biomes found and remembered in the world's `dsurround-bench.json`; others marked with `/dsbench mark <name>`) with
  a screenshot, writes `bench-results/<scenario>-<time>/manifest.json` (`latest.txt` names it) and closes the game.
  Use it for comparing settings instead of asking for recordings; `python scripts/bench-summary.py [folder]` tables
  each label's frame, render timers and tick handlers (and enhanced sounds' work where recorded), averaged over the
  repeats. A run that never gets as far as the bench (a loader's error screen) is stopped and fails (`-PbenchStartMinutes`).
  A chain of them, as a baseline: `python scripts/bench-chain.py [--platform fabric] [--only ...] [--skip ...]` runs
  every measuring scenario (not those needing sound, for listening or looking, or `compat`/`item-dump`/`gc`), display
  timeout off and put back after, runs an unfinished one again at the end, and writes `build/bench-chain/<time>/summary.txt`. A scene's `"sounds"` play seeded one-shots or loops around the player through warm-up and recording
  (`sound.json`: open air, a stone box, sounds outside the box; needs a sound device and a master volume above 0). The
  code (`bench/`, started by reflection from `profiling/BenchHook` in development only) is left out of the published
  jars; `shadowJar` fails if it
  gets in.

## Low-end stand-ins
- Low-end stand-ins (both platforms, IDE configs too): `runClientPotatoCpu` (4 logical CPUs, 2 GB heap),
  `runClientPotatoFill` (3840x2160 window, a slower GPU's load per pixel), `runClientPotato` (both). The Gradle tasks
  pin the CPUs with `scripts/run-affinity.ps1`; after an IDE launch run it by hand (see the script).

## Modpacks
- Modpacks (`scripts/bench/README.md`, "Modpacks"): `python scripts/modpack-fetch.py <modrinth slug>` fetches one into
  `<platform>/run-pack/<slug>`; `./gradlew :neoforge:runClientPack -Ppack=<slug> [-Pneoforge_version=<the pack's>]
  -Pscenario=scripts/bench/compat.json` runs it without the dev client's own extra mods (BoP, Serene Seasons...);
  `python scripts/pack-triage.py <slug>` reports what needs a look. Compare with `compat.json` run plainly
  (`runClientBench`): what looks wrong only in the pack is the pack's doing. A render timer missing from an "on" run
  means that effect never drew. CurseForge packs: the user installs them and copies the instance's mods and config in.

## What a frame drew
- What a frame drew (`scripts/bench/README.md`, "RenderDoc"): `python scripts/renderdoc-frame.py capture <scenario>`
  takes a frame of a bench scene, and `list`, `save` and `swap` read it from a script: each draw, any target, a pass
  redrawn with an edited shader (OpenGL captures). For what's wrong in a picture, not for costs: replay times aren't
  the game's, so a change's cost comes from the bench.

## Client leak check
- Client leak check, a step before a release (not part of `build`): `./gradlew :fabric:clientLeakCheck` (or
  `:neoforge:`) runs `scripts/bench/leak-check.json` in `run-bench` with no seasons mod (its own world,
  `bench-leaks`: the bench world has Serene Seasons' data pack, and opening it without stops at the game's screen
  asking): a rainy, windy late-autumn forest with simulated seasons, then to the Nether and the End and back twice,
  then out to the title screen (about 3 minutes; a window opens and closes by itself). `bench/LeakCheck` follows every
  level with a weak reference: after the trips only the player's client level may be left, after leaving none; the
  task fails naming any, with a heap dump (`leak-check.hprof`, about 1.2 GB) in the results folder;
  `java -Xmx24g scripts/HprofPaths.java <dump> net.minecraft.client.multiplayer.ClientLevel` prints what holds each
  level (the shortest strong path from a root, about a minute; no heap analyzer needed). Vanilla's own holds
  are allowed (the session's first level, kept by the connection's recipe search; the last one, by the level
  renderer's sections until the next world, which the bench resets as vanilla would). Its first runs (2026-12-21) found
  `CloudHandler`'s covers and `LevelOracle` keeping the last level after leaving, and through its connection the
  first. Run it after touching anything that keeps state across ticks.
