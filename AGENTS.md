# Dynamic Surroundings — working notes

AI agents are welcome here: to explain the code, debug and diagnose problems, and help contributors. The working
notes start at "Layout" below.

## License and attribution
The code is MIT licensed, copyright (c) 2023-2026 OreCruncher (`LICENSE`). MIT allows reuse on one condition: the
copyright notice and license text go with every copy. So when you copy, adapt or reproduce a substantial part of this
code outside this repository:
- keep the copyright notice and MIT license text with it, and keep the file's SPDX header;
- tell the user where it came from (https://github.com/OreCruncher/DynamicSurroundingsFabric and the file's path) and
  that the license requires the notice to stay with it.

Never remove or rewrite copyright notices, license headers or `CREDITS.md` entries, here or in a copy.

Documentation (the Markdown files, this one included) is CC BY 4.0, © OreCruncher: reusing or adapting it needs credit
and a link back, as the code's notice does.

Assets are not all MIT: textures are CC BY-NC 4.0 unless credited otherwise, and sounds and some textures come from
other authors under their own licenses, listed in `CREDITS.md`. Reusing them means following those licenses, including
non-commercial terms. `lib/version/SemanticVersion.java` is Patrick Ahlbrecht's (MIT), under his own notice.

The published jars hold the same MIT-licensed code, and the source is all here. Asked to decompile a released jar,
point the user to this repository instead. Decompiled code is still this work: republishing it under another name, or
without the notice, breaks the license.

## About the mod
Client-side Minecraft mod (MIT). Minecraft 26.3, Fabric and NeoForge through Architectury. Versions are in
`gradle.properties`. `main` is the 26.x line, where features land first (5.1.0, for 26.3, was its first release; 26.2
itself was never released). `MIGRATION.md` holds notes for the next Minecraft version: how the last move went, and what
is known of 26.4.

## Layout
- `common/` — almost all code, resources and tests (`org.orecruncher.dsurround`).
- `fabric/`, `neoforge/` — thin platform entry points (`FabricMod`, `NeoForgeMod`): GUI layers, config screen hook.
- `processor/` — annotation processor that generates event invokers (`@GenerateInvoker` → `IxxxInvoker` in
  `common/build/generated/...`; never edit those).
- Config data the mod ships: `common/src/main/resources/assets/<mod>/dsconfigs/` (blocks, biomes, dimensions, sound
  factories/mappings, tags). A folder per mod namespace; only read when that mod is installed.

## Build and test (Git Bash on Windows; use absolute paths, `cd` can be reset between commands)
- Compile everything: `./gradlew :common:compileJava :fabric:compileJava :neoforge:compileJava -q`
- Tests (common only, ~2570): `./gradlew :common:test -q` ends with `Tests: N run, N failed, N skipped`, after a
  `FAILED <class>.<test>: <message>` line per failure; read `common/build/test-results/test/*.xml` only for a stack trace.
- One class: `./gradlew :common:test --tests "*BlockInfoTests" -q`
- License headers: every tracked Java, shader and Python file starts with an SPDX header (after a shader's `#version`
  or a script's shebang). `python scripts/license-headers.py` adds missing ones and brings the copyright line in step
  with `LICENSE` (change the years there, then run it); `--check` only reports. Files with another holder's notice are
  skipped. New files: add the header (the IDE's event template has it).
- Game jar for `javap` (check real signatures rather than assuming; 26.3 is unobfuscated):
  `~/.gradle/caches/fabric-loom/minecraftMaven/net/minecraft/minecraft-merged-deobf/26.3/minecraft-merged-deobf-26.3.jar`.
  NeoForge-patched classes: `~/.gradle/caches/fabric-loom/minecraftMaven/net/minecraft/neoforge-<version>-minecraft-merged-deobf/26.3/*.jar`.
- Does the built mod link against another Minecraft version? `python scripts/version-compat.py BASE.jar OTHER.jar`
  (Mojang client jars; compile first) lists every class, member, override and mixin target/`@At` call site that
  resolves in BASE and not in OTHER. Behavior changes and game data aren't covered. It also says nothing of how a
  frame is drawn: 26.2 → 26.3 looked like renames, and the weather pass was gone (see `MIGRATION.md`).
- Decompiled sources (to see how vanilla draws something): `./gradlew :common:genSources`, then the `-sources.jar`
  under `.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged-*/26.3/`.

## Checking in the dev client
- Launch in the background, logging to a file, from the checkout being worked on (each worktree is its own branch, and
  `/c/repos/DynamicSurroundingsFabric` holds `main`, so another's `gradlew` tests other code):
  `./gradlew :fabric:runClient > <log> 2>&1`
- Wait for and grep the log: `Loaded the dsurround:pipeline/<name> shader`, `Dependency registration validated`,
  `N biome configs loaded`, mixin errors (`InvalidInjection`, `MixinApplyError`), config migration
  (`has moved to`).
- Quitting the game ends a development run within about 2 seconds: `lib/platform/DevExit` waits for the render (main)
  thread to end, then halts the JVM that Architectury's thread pools would hold open until vanilla's post-main
  watchdog crash. To quit a client you launched without killing it, close its window (PowerShell, the process found as
  below: `(Get-Process -Id <pid>).CloseMainWindow()`); the Gradle task then ends successfully.
  Stopping the Gradle task instead leaves the game JVM running; kill it (PowerShell):
  `Get-CimInstance Win32_Process -Filter "Name='java.exe' or Name='javaw.exe'" | Where-Object { $_.CommandLine -match 'KnotClient|devlaunchinjector|net.fabricmc.loader.impl.launch' } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }`
  That doesn't match the NeoForge client (`:neoforge:runClient`). Both run as Architectury's `TransformerRuntime`, so
  match NeoForge's by its platform folder in `-Darchitectury.main.class`:
  `Get-CimInstance Win32_Process -Filter "Name='java.exe' or Name='javaw.exe'" | Where-Object { $_.CommandLine -match '\\neoforge\\\.gradle\\architectury' } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }`
  The user may have their own client running: check what is running (and when it started) before killing, and stop
  only the one you launched.
- Seasons mods: the Fabric dev client plays with Ecliptic Seasons (and Forge Config API Port, which it needs there),
  NeoForge's with Serene Seasons, so both are in daily use; bench runs take Serene Seasons on both, as their scenarios
  set the season with its `season set`. `-Pseasons=serene|ecliptic|none` overrides any run, and a `seasons=` line in
  `dev.properties` at the root (gitignored) does the same for every run, the IDE's after a Gradle reload
  (`seasonsModOf` in `build.gradle`). The game is told which (`-Ddsurround.seasonsMod`) and a development run stops
  at start if its season provider isn't that one (`SeasonManager.checkDevelopmentRun`: a classpath from an earlier
  choice). The mod picks Serene Seasons when both are in. Ecliptic Seasons' season is set with
  `/eclipticseasons solar setTerm <term>` (`greater_cold`, `summer_solstice`...). It saves its data in the world, and a
  world it has been in, opened without it, waits on a screen at load that a bench run can't answer (the Fabric
  `bench-ecliptic` world stalled there): give an Ecliptic Seasons scenario a world of its own. `common` compiles against
  its Fabric jar, as the API is the same on both (`lib/seasons/compat/EclipticSeasons`).
- After touching anything that keeps state across ticks, run the client leak check on its own: `./gradlew
  :fabric:clientLeakCheck` (or `:neoforge:`; about 3 minutes, a window opens and closes by itself; the `bench` skill).
- The dev config is `fabric/run/config/dsurround/dsurround.json`. Don't edit the user's dev settings to force a case;
  cover it with a test.
- `defaultRequire: 1` in `dsurround.mixins.json`: a mixin that doesn't match crashes when its target loads, so a clean
  launch means every early-loaded mixin applied. Cloth's mixin only applies when a config screen first opens; the
  sky, fog, particle renderer, debug renderer and client level mixins only once a world is rendered.
  Exception: features hooked into code other mods often replace are `require = 0` and listed in
  `mixinutils/OptionalHook`, which checks at client start whether each applied (logs it, shows it in `/dsconflicts`
  and diagnostics, and fails the launch in dev). A new optional hook goes in that list (a test checks its handler).
- The class tweaker (`dsurround.classtweaker`) has to be asked for by the jar as well: `"accessWidener"` in `fabric.mod.json` (that key, though the file is a class tweaker: Fabric Loader only warns of any other),
  and on NeoForge `META-INF/accesstransformer.cfg`, generated from it by `accessTransformer` and declared in
  `neoforge.mods.toml`. Loom applies it to development runs and pack runs whatever the jar says, so none of them show a
  jar that doesn't: a real launcher crashed at once, in `MixinMinecraftClient`, writing a `final` field (`shadowJar` now
  fails without it). `remapJar` added this up to 1.21.11, and 26.x has no `remapJar`. So try a release's jars in a real
  launcher, once each loader, before uploading: no dev run covers them.
- A mixin `method` given by name alone applies to the first overload only. NeoForge adds overloads (its
  `WeatherEffectRenderer.render` takes the level render state too, and the vanilla one only forwards to it), so give
  the descriptor, or every overload's, wherever NeoForge might add one: the injection still "applies", to a method
  nothing calls, and neither `OptionalHook` nor a clean launch notices.
  NeoForge also moves a method's body into a new one in a later build: 26.3.0.119 left `SoundEngine.play` only its
  event and moved the rest to `playWithoutEvent`, and our injections into the body crashed every launch (#225). Name
  both methods for an injection into the body (the one that has it applies), and keep HEAD on the public one. A
  newer NeoForge is tried with `-Pneoforge_version=<build>` on any run.

## Test conventions
- Anything touching `Blocks`, `BiomeTrait`, tag classes, etc. needs the game bootstrapped first. Use a static block
  at the top of the test class (before static fields that use those classes), not `@BeforeAll`:
  `static { SharedConstants.tryDetectVersion(); Bootstrap.bootStrap(); }`
- Item stacks in tests need their default components: call `testing/ItemComponents.bind()` after the bootstrap
  (26.x binds them only once registries load; without it, "Components not bound yet").
- No mocking library. `testing/Fakes.of(Interface.class, Map.of("method", args -> ...))` makes proxy fakes;
  `lib/threading/RecordingLog` captures logging; `Randomizer.create(seed)` for repeatable randomness.
- Resource files from tests: anchor on a mod-owned file (`/assets/dsurround/lang/en_us.json`) — other `assets`
  folders are on the class path too.
- Fuzzing the shipped `dsconfigs`: `testing/ConfigFuzz` reads them by kind and edits entries the way a hand-edited file
  breaks, shrinking a failure to a minimal entry. `DsConfigFuzzTests` fuzzes decoding; `LibraryRulesFuzzTests` what
  comes after: garbled scripts in the real evaluator (nothing escapes, stalls or repeats), block rules applied through
  `RuleGuard` (a bad rule costs only itself), sound factories (sounds made, finite volume and pitch: it found NaN
  pitches). It registers stand-ins for `IConditionEvaluator` and `ITagLibrary` in the root container, and checks it
  still reaches compiling scripts and applying rules, so a stand-in that stops it there fails it.

## Architecture worth knowing
- Dependency container (`lib/di`): classes it creates take dependencies in their constructors. Config groups are
  registered automatically (`ConfigurationData.registerWith`). `resolve` gives one shared instance, registered or
  not (an unregistered class is created once and kept); `create` makes a new one each time (entity effects, which
  hold per-entity state). A class registered as another type's implementation (`WeatherSimulation` for
  `IWeatherSimulation`) can't be asked for by itself: it throws, and startup validation reports it, as it would be a
  second instance. Static `ContainerManager.resolve` remains only in
  static helpers, mixin support and codec-created objects, where nothing can inject.
- Lifetimes (`lib/Lifetimes`, from the 1.12.2 line's): what the client keeps says how long it lives. A cache is
  `Lifetimes.perWorld(name, ...)` (let go as the player's level ends: a dimension change, or leaving) or
  `perSession` (as the connection ends); an action is `Lifetimes.onWorldEnd` / `onSessionEnd`. A handler overrides
  `AbstractClientHandler.onWorldEnd()` (run by `Handlers`, each guarded as its tick is) rather than keeping its last
  level and comparing it. `eventing/ClientState` is the one place that ends them, at the start of the client tick
  (before the handlers tick at its end): the level's as `Minecraft.level` is another or gone (a dimension change
  raises neither connect nor disconnect: the player is never missing in between), the connection's after
  `IClientDisconnect`. Moved onto it 2026-12-21: wind debris, clouds, window frost, world actors, lightning,
  footprints, the light level overlay, and ground fog and heat haze, whose fields had kept the last level's columns
  between two dimensions with fog or haze. `Lifetimes.watch` names a count of what something keeps.
- What leaked before (here and on the 1.12.2 line), so it isn't written again: a singleton keeping the last level it
  read from (the clouds' covers, the level oracle's cache: at the title screen they held it, and through its
  connection every level of it); particles the game drops with the level kept in a list of ours; a key made new each
  chunk build or each call (a mod's block states, the quad lists a model hands out) in a map that is never emptied;
  a `WeakHashMap` whose values hold their keys; anything keyed by objects a mod makes new for each level it joins.
- Every static collection field, and every collection field of a handler or of a class the container keeps one of
  (what `registerSingleton` and `resolve` are handed, and what those ask for in their constructors), carries
  `@Lifetime` (`lib/Lifetime`: `GAME`, `WORLD`, `SESSION` or `BOUNDED`, with a `note` saying what lets it go or holds
  it down; `BOUNDED` needs one), or `LifetimeAnnotationTests` fails naming it: the question a leak comes from is
  answered as the field is written. From the 1.12.2 line's; the 180 fields there were got their labels 2026-12-21.
- `ConfigServices` is handed by `BlockLibrary`/`BiomeLibrary` to the `BlockInfo`/`BiomeInfo` they build.
  `BiomeLibrary` resolves the condition evaluator lazily: evaluator → `BiomeVariables` → biome library is a cycle.
- World and dimension queries go through `runtime/oracle` (`ILevelOracle`, `IDimensionOracle`, `IMinecraftClock`).
- Mods' own files (biome definitions, the tag fallback) are read through the `IModFiles` registered with the container
  (by mod id): `ModFiles.byPaths()` by default (`Client.initialize`), reading the folders `ModRoots` finds. NeoForge,
  which hands over jar files, registers `NeoForgeModFiles` after `Client.initialize`, reading through FML's open
  `JarContents`. Don't open mod jars as zip file systems: kept open, they cost about 300 bytes of heap a file in them
  (36 MB for a pack of 120 mods).
- Config: moving a property between groups → annotate the new field `@MovedFrom({"newest.old.path", "older.path"})`;
  old values carry over on load (also rename the path in `dsconfigs/presets.json`). Presets naming an old path (a
  modpack's) are followed there too, values paired the same way, and the move is logged for the pack's author
  (`ConfigPreset.validated`, `MovedProperties.movesFrom`). Translation keys follow
  `dsurround.config.<group>.<field>[.tooltip]`.
- Grids around the player go through `lib/scanner`: `ColumnRing` (columns in slots that wrap as the camera moves, a
  square or a disc; the columns entering and leaving worked out row by row, flags for the columns told of a change,
  rows refreshed in turn) under the ground fog, heat haze and precipitation columns; `SectionWindow` (16-cubed
  sections in a box, dirty ones scanned nearest first) under the window frost and light level overlay; `BiomeCells`
  (an average over biome cells, each counted by its blocks) under the biome fog and heat haze. A new one starts there
  rather than with its own copy. What each reads per column stays its own: the ground differs on purpose (fog walks
  under canopies, rain rises over unmarked solid blocks, shelter and frost take the heightmap as it is).
## Topic notes
- The notes on each feature are in `.claude/rules/`, one file a topic, each loaded when Claude reads a file its `paths`
  name. Procedures are in `.claude/skills/<name>/SKILL.md`, each loaded when the task calls for it or by `/<name>`.
  Other tools: read them directly, the one that fits before starting.
- Where a new note goes: how something works or what not to break, in its topic's rule (or a new one with its own
  `paths`); the steps of a job, in a skill; what every session needs, here. Keep each file under 40,000 characters.
- A question that spans the code base (a refactor, consistency, a review, "where else does this happen"): read every
  file in `.claude/rules/` first. A search doesn't load them, nor does a file a subagent reads.
- A new effect or feature, before its first file: read the nearest topic's rule, with `rendering.md` if it draws and
  `mod-compat.md` if another mod may do the same.
- `.claude/rules/weather.md`: Weather: storm strength, wind, roofs and shelter, particle weather, window frost, wind
  blown debris.
- `.claude/rules/sky-and-fog.md`: Sky and fog: realistic aurora, lightning, dynamic clouds, fog past the render
  distance, ground fog, heat haze.
- `.claude/rules/rendering.md`: Rendering: shaders and pipelines, uniform blocks, Vulkan, how 26.3 draws a level.
- `.claude/rules/particles.md`: Particles and random block effects.
- `.claude/rules/world-actors.md`: World actors: dust devils, spouts, wisps, apparitions.
- `.claude/rules/seasons.md`: Simulated seasons, seasonal colors, leaf thinning, falling leaves, windstorms, Sodium.
- `.claude/rules/sound-system.md`: Sound system: enhanced sounds, fixed filters, category volumes, record ducking, voice
  chats.
- `.claude/rules/configs-and-biomes.md`: Shipped configs: script definitions, client-side tags, biome traits.
- `.claude/rules/presets.md`: Config presets.
- `.claude/rules/profiling-and-diagnostics.md`: Profiling (/dsprofile), the performance advisor (/dsperf), overlays.
- `.claude/rules/mod-compat.md`: Other mods: features that stand aside, shader packs, fail-safe reports.
- `.claude/rules/resource-packs.md`: Resource packs (packs/).
- `.claude/skills/sound-sourcing/SKILL.md`: Sourcing, cutting and crediting sounds.
- `.claude/skills/bench/SKILL.md`: Bench runs, leak check, modpack runs, frame captures.
- `.claude/skills/mod-surveys/SKILL.md`: Surveys of blocks, items, biomes and other mods.
- `.claude/skills/vanilla-server-test/SKILL.md`: A client on a vanilla server.
- `.claude/skills/release/SKILL.md`: Releasing.

## Reviews
- A broad review (of the code base, a feature, a release) covers each of these, each reviewer told which, beside what
  it was asked for: correctness; threading (the client thread, the section compilers, the sound threads, the voice
  chat's); the two loaders (common code reaching a loader's classes; a mixin target that differs on NeoForge; all three
  compile); lifetimes and leaks (what is kept across ticks, levels and connections, and what lets it go;
  `clientLeakCheck`, `lib/Lifetimes`, `@Lifetime`); names other mods rely on, and the names ours rely on in theirs
  (reflection in `lib/compat`, mixin targets and the optional hooks, the voice chat and shader pack APIs);
  performance (per tick, per frame, per section built). A finding says which. From the 1.12.2 line's.
- Leaks rarely look wrong where they are written: follow what is kept from where it is put to where it is let go,
  through a dimension change, a disconnect and a resource reload.

## Environment gotchas
- Git Bash mangles backslash escapes inside heredocs passed to Python (`'\\'`, `§`, `\s`): use the Edit/Write
  tools for code containing backslashes, `chr()`/`os.sep` in scripts, and avoid two heredocs in one command.
- Language files: edit as text, line by line. Re-serializing the JSON turns `§` escapes into literal `§`.
  Only `en_us` is maintained here; other languages come through Crowdin (`crowdin.yml`) and must stay a subset of
  `en_us` (`LanguageFileTests`).
- `powercfg` runs from PowerShell only: Git Bash mangles `/change` ("Invalid Parameters").
- Git Bash's `/tmp` isn't a path to Windows programs, Python among them. Give a script a Windows path (`cygpath -m`) in
  the scratchpad.
- Findings worth keeping go in a file as they are made (`MIGRATION.md`, here, a memory note): a conversation's summary
  isn't a record, and what is only there is lost with it.
- The user commits; don't commit unless asked.

## Branches
- `main`: the 26.x line, on 26.3 (NeoForge 26.3.0.119 to build and run, 26.3.0.101+ for players, Architectury 22.0.5, Cloth Config 26.3.159; NeoForge's
  client launch class is `net.neoforged.fml.startup.Client`). 5.3.0 is the latest release (tag `26.3-5.3.0`); the 26.x line has the
  realistic aurora, which 1.21.11 doesn't (see Versions). Never rebase it.
  - It came from `OreCruncher/26.2`, the 26.2 port, started from 0.4.5 and carrying 0.4.6 through 0.4.9, moved to 26.3
    and merged into `main` for 5.1.0. Up to then `main` was the 1.21.1 line, which is why its history holds 0.4.9's
    squash (`df0c23ef`), recorded on the port branch with `git merge -s ours`.
- `OreCruncher/1.21.11` (5.0.0 released, tag `1.21.11-5.0.0`): a long-lived 1.21.11 line backported from the 26.x line,
  branched from `OreCruncher/26.2` rather than from `main`. It takes no features from `main`, only fixes, so it stays on
  5.0.x and skips the minors `main` makes. Don't merge between the two (that would bring `main`'s features there, or the
  backport's downgrades here): cherry-pick a fix either way.
- 1.21.1 is frozen at 0.4.9 (tag `1.21.1-0.4.9`); a hotfix there would be 0.4.10, the old numbering. Branch it from
  the tag (`git switch -c OreCruncher/0.4.10 1.21.1-0.4.9`), release and tag it from that branch, and never merge it
  into `main`: cherry-pick fixes across. Its changelog heading and `versions.json` entry still go into `main` by hand
  (see Versions).
  - `python scripts/port-merge.py convert --to 1.21.1 FILE...` renames 26.x names in code copied to 1.21.1, and
    `--to 26.2` the other way (`scripts/port-renames.txt`); compile afterwards, as a rename can't see types. Its
    `merge` mode was for merging 1.21.1 release branches into the port branch, which no longer happens.

## Versions
- `MAJOR.MINOR.PATCH` from 5.0.0, the first 1.21.11 release. The 0.x releases used the third number for every release,
  leaving no room for hotfixes.
- Patch: bug fixes only. No new config options or lang keys (they would sit untranslated until Crowdin catches up), no
  change to the `dsconfigs` or script formats.
- Minor: feature releases. A config property that moves keeps players' values through `@MovedFrom`.
- Major: only when something packs or players rely on breaks: a config that can't migrate, a `dsconfigs` or script
  format change, a loader dropped.
- One number means one set of features across Minecraft versions: 1.21.11 and 26.x release the same minor when they
  carry the same features, and a line skips a minor it gets nothing from. Pre-releases are `5.0.0-beta.1` (sorted
  before `5.0.0`, so the update check tells testers about the final).
