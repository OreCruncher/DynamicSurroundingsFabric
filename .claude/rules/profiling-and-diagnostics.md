---
paths:
  - "**/profiling/**"
  - "**/bench/*.java"
  - "**/gui/overlay/**"
  - "**/commands/PerformanceCommand.java"
  - "**/commands/ProfileCommand.java"
  - "BENCHMARKS.md"
  - "scripts/jfr-summary.py"
  - "scripts/bench-summary.py"
---

# Profiling (/dsprofile), the performance advisor (/dsperf), overlays

(Split from AGENTS.md; loaded when Claude reads a matching file.)

## Performance advisor (/dsperf)
- Performance advisor (`profiling/PerformanceAdvisor`, 2026-12-14): `/dsperf` and a chat hint once a launch for each effect over 25% (each on its own)
  (`generalOptions.performanceHints`). Once a second in a world it takes `FrameTimes`' frames (its own buffer, apart
  from a recording's) and each `RenderTimers.ALL` timer not stale; seconds paused, with a screen open, throttled by
  vanilla (idle, minimized), in the first minute after joining, while `/dsprofile` or a bench run goes, are left out;
  a settings change starts it afresh. `PerformanceWindow` (no game classes, tested with the GT 720 recordings' cases)
  holds the thresholds: budget the frame limit up to 60 fps, over for 30 s, an effect named at 2 ms and 10% of the
  frame, a hint after 60 s over with one at 25%. `PerformanceAdvice` maps each top-level timer to steps (cheaper
  first, off last; a test checks every timer has an entry and every step applies): a new render timer needs an
  entry. The GPU dust moves to the CPU first when it is most of the precipitation and the CPU has room (the 35% chain).
  Advice applies through `PresetConfirmScreen.ask` (the presets' confirmation); it never changes a setting by itself.
  Taking advice keeps the minute before (`PerformanceAdvisor.Change`); 30 s after, a chat line sets after against
  before (any other settings change drops it). Over budget, `/dsperf` and the follow-up offer `/dsprofile` (where JFR
  is available): the advisor times only our effects, a recording shows everything. The frame total includes other
  mods' work, so "outside this mod" is all it can say of the rest; the particle layer timers wrap vanilla's loop and
  take in what another mod hooks there. Without the `FRAME_TIMES` hook nothing is measured, and `/dsperf` says so.
  `/dsperf overlay on|off` (`gui/overlay/PerformanceOverlay`, session only; rows in `PerformanceGauge`, tested): the
  frame, GPU and CPU (blue labels, a line under them), the mod's total, each top-level timer, and each tick handler's
  `TimerEMA` (`Handlers.forEachTickTime`; where beach foam, rings and footprints show, drawn in vanilla's particle
  layers); a timer gone stale stays 5 s grayed with its last value, out of the total. Hidden while the diagnostics
  overlay's text shows (`DiagnosticsOverlay.isShowingText`), as both take the left edge. The hint, an over-budget report
  and the follow-up link the docs page (`PerformanceAdvisor.HELP_URL`, DynamicSurroundingsDocs
  `troubleshooting/performance.rst`; `/dsperf help` too): a change to the chat or the overlay goes on that page.

## Profiling (/dsprofile)
- Profiling: `/dsprofile [scene] [seconds]` records a JFR file, zipped, to `config/dsurround/profiles` with the mod's
  GPU/CPU render timers in it (`dsurround.RenderTimer` events, set against the whole frame's drawing and the frames'
  lengths in `dsurround.Frames`, once a second; a timer of something run on the tick (the clouds' field) is made with
  `perTick`, and recordings set its time a frame (20 a second over the frames) against the frame's; precipitation's
  carry a `count` of drops/spots/window streaks a frame, so two recordings can be checked for the same storm), each client tick
  handler's time every tick
  (`dsurround.HandlerTick`, through `profiling/HandlerTicks`), what random block effects sampled, found, started,
  spawned and played by 1-block distance shell once a second (`dsurround.RandomBlockSamples`, through `profiling/RandomBlockSamples`),
  the classic aurora's shape (bands, distance, height...) and the pixels its quads covered a frame, overdraw counted,
  once a second while drawn (`dsurround.Aurora`, through `profiling/AuroraSamples`; `AuroraCoverage` clips the quads),
  the realistic aurora's night (activity, color, phase, arcs, ray field), quality and the pixels its shader marched a
  frame (`dsurround.RealisticAurora`, through `profiling/RealisticAuroraSamples`; `RealisticAuroraFrame.marchedShare`
  takes the shader's horizon, a test keeps the two in step), each kind of particle's CPU time once a second, the mod's
  classes one by one and all others as `Others` (`dsurround.Particles`, through `profiling/ParticleSamples`: ticks and
  extracts timed one by one from `MixinParticleGroup`/`MixinQuadParticleGroup`, `OptionalHook.PARTICLE_COSTS`), and our
  particle layers' drawing as render timers (`Particles: Mist` and the others, `effects/particles/ParticleLayerTimers`;
  with Improved Transparency off only, as its stages draw each layer three times),
  what enhanced sound processing did once a second (`dsurround.EnhancedSounds`, through `profiling/SoundSamples`:
  calculations as sounds start, on the sound engine's thread, which waits for them; the workers' updates and passes;
  uploads; each calculation traced (timed), shared, reused or skipped; whether it ran at all),
  what it was made on (`dsurround.Environment`: graphics card, settings, frame size, frame rate limit, the potato run used) and each
  optional hook's status, conflict and non-text setting (`dsurround.Feature`, from `ProfileFeature`) and each installed mod's id and
  version, nothing else of it (`dsurround.Mod`, from `ProfileMod`, cleaned of anything path-like; `jfr-summary.py --mods`), and what the mod's block and biome queries cost once a second
  (`dsurround.BlockQueries`, through `profiling/BlockQuerySamples`: the scanner's blocks (`SphereScanner.onTickWorked`), the blocks sound
  rays tested (`RayWalk.Counts`, read around each calculation's traces), random block samples, the level oracle's
  biome, temperature and precipitation lookups, and the season provider's temperature and precipitation questions
  (`AbstractSeasonProvider`, final methods over the providers' `temperatureAt`/`precipitationAt`/`precipitates`: Serene
  Seasons answers past the oracle), each timed; which kind is slow says what a pack hooks: shapes for rays, level lookups
  for random samples, biomes for the oracle, the seasons mod for the season questions; the scanner only works while the player moves, and rays need
  sounds, so compare recordings of alike scenes), and what building chunk sections cost once a second
  (`dsurround.SectionBuilds`, through `profiling/SectionBuildSamples`: each build timed around `SectionCompiler.compile`
  from `MixinSectionCompiler`'s `@WrapMethod`s, a build counted once though NeoForge's overload nests in vanilla's; in
  one section in eight, a thread's, our seasonal colors (the seasonal part, not the game's tint we wrap) and leaf
  thinning timed a block at a time, those builds kept apart as the timing makes them dearer; Sodium's builds the same
  way, around its meshing task (`mixins/sodium/MixinSodiumMeshingTask`); none timed when another mod builds chunks); unzip
  it and read it with the JDK's `jfr` (`jfr print --json --events ...`), or summarize it with
  `python scripts/jfr-summary.py <zip or jfr>` (frames; timers: mean and end of the running averages, share of the frame (weighed by the seconds each measured in, of the recording's: `bench-summary.py` weighs its means the same way, so a timer drawn for a moment isn't read as every frame's), and peak (CPU peaks a JVM pause could explain left out: a GC pause inside a timed draw reads as its spike); for a
  timer measured rarely, once a second or less, trust the end, not the mean; handler percentiles per tick (ticks a GC pause or other JVM stop landed in left out) and what
  running them in parallel would gain at best, `--dispatch-us`/`--worth-ms` for its cost and threshold, dependencies
  in `FIRST_HANDLERS`/`HANDLER_CHAINS`; random block effects' rate a block by distance against what
  `RandomBlockSampler` means (its constants are copied into the script: keep them in step), `--shell-width` rows; the
  classic aurora's shape and coverage against its GPU time (ns a covered pixel); the realistic aurora's against the pixels
  marched (ns a marched pixel); particles by kind (alive, drawn, tick and extract time, share); enhanced sounds' work a second; threads,
  mod packages, our frames, allocation (from Java 8's TLAB events in a 1.12.2 recording, which has no allocation
  samples), GC;
  `--callers <method>` for who calls something).
  Each zip also holds a short summary (`ProfileSummary`, made from the finished recording, under 1900 characters to
  fit a Discord message), which chat offers as a [Copy summary] button with a headline (fps, costliest effect's share).
  Players can make them too, so nothing private may get in: a recording keeps only `dsurround.*` events and those in
  `ProfileRecording.ALLOWED` (an allow list: another mod's, a new JDK's or one turned on by a recording running
  alongside are dropped), never `PRIVATE`'s. An event wanted from the JDK or the game needs a look at what it carries
  before it goes in `ALLOWED`; a new `jdk.jfr` user needs a look at `Redaction`. The first recording since the game started waits
  `Profiler.WARM_UP_SECONDS` longer, with a throwaway recording running (`ProfileRecording.warmUp`): JFR's first start
  slowed the game for about 8 seconds (frames up to a second in ATM10), and later recordings showed nothing of it. A
  recording soon after joining a world still shows the pack settling in. Record under Run, not IntelliJ's Debug (its async stack trace agent
  throws thousands of Throwables a second). A scene (`ProfileScene`) holds its look only from the start of the recording
  (the weather scene, a full thunderstorm), so a bench run's warm-up isn't its recording's scene: compare recordings
  with recordings. JFR's own cost is within the difference between launches (`BENCHMARKS.md`, 2026-11-17).

## Target portrait
- Target portrait (`gui/overlay/TargetPortraitOverlay`): framed by height and width (`headBlocks`), with horses set by hand. A mob's effects aren't sent to clients, only the particles of the visible ones, so `TargetEffects` matches those back by color or type.
