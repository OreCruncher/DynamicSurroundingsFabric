# Benchmarks

What Dynamic Surroundings' effects cost to draw, and what enhanced sound processing costs, measured by the bench
runner, with the numbers the Performance presets (Low/Medium/High) were chosen from. Kept as a baseline: after a change to an effect, rerun its scenario and compare.

## Contents

- [Method](#method)
  - [Machine and versions](#machine-and-versions)
- [Results](#results)
  - [Ground fog (`swamp-fog.json`)](#ground-fog-swamp-fogjson)
  - [Rain and snow (`precipitation.json`)](#rain-and-snow-precipitationjson)
  - [Waterfalls and flame jets, crowd, dust range (`performance-rest.json`)](#waterfalls-and-flame-jets-crowd-dust-range-performance-restjson)
  - [Burning mobs (`burning-lights.json`)](#burning-mobs-burning-lightsjson)
  - [Dust storm, default against Low (`dust-low.json`)](#dust-storm-default-against-low-dust-lowjson)
  - [Enhanced sounds (`sound.json`)](#enhanced-sounds-soundjson)
- [Results, 2026-11-03: lightning, clouds, aurora, NeoForge](#results-2026-11-03-lightning-clouds-aurora-neoforge)
  - [Lightning (`lightning.json`)](#lightning-lightningjson)
  - [Dynamic clouds (`clouds.json`)](#dynamic-clouds-cloudsjson)
  - [Aurora, classic (`aurora.json`)](#aurora-classic-aurorajson)
  - [NeoForge against Fabric (`precipitation.json`, `swamp-fog.json`)](#neoforge-against-fabric-precipitationjson-swamp-fogjson)
- [Results, 2026-11-04: 26.3, OpenGL against Vulkan](#results-2026-11-04-263-opengl-against-vulkan)
  - [Vulkan against OpenGL](#vulkan-against-opengl)
  - [Is the gap ours?](#is-the-gap-ours)
  - [Firefly lights (`fireflies.json`)](#firefly-lights-firefliesjson)
  - [Rain and snow on 26.3](#rain-and-snow-on-263)
  - [The rest](#the-rest)
  - [Aurora on 26.3 (`aurora.json`, at y 245)](#aurora-on-263-aurorajson-at-y-245)
  - [Enhanced sounds (`sound.json`)](#enhanced-sounds-soundjson-1)
- [Results, 2026-11-05: boats (`boats.json`)](#results-2026-11-05-boats-boatsjson)
- [Results, 2026-11-05: beach waves (`shore.json`)](#results-2026-11-05-beach-waves-shorejson)
- [Results, 2026-11-05: G1 against ZGC (`gc.json`)](#results-2026-11-05-g1-against-zgc-gcjson)
- [Results, 2026-11-07: rays skip air, random block check](#results-2026-11-07-rays-skip-air-random-block-check)
- [Results, 2026-11-07: firefly bushes (`firefly-bushes.json`)](#results-2026-11-07-firefly-bushes-firefly-bushesjson)
- [Results, 2026-11-07: dust devils (`dust-devils.json`)](#results-2026-11-07-dust-devils-dust-devilsjson)
- [Results, 2026-11-07: waterspouts (`waterspouts.json`)](#results-2026-11-07-waterspouts-waterspoutsjson)
- [Results, 2026-11-07: snowspouts (`snowspouts.json`)](#results-2026-11-07-snowspouts-snowspoutsjson)
  - [Rays skip sections of air (`sound.json`)](#rays-skip-sections-of-air-soundjson)
  - [Random block effects' ignore check](#random-block-effects-ignore-check)
- [Results, 2026-11-19: rainbow (`rainbow.json`)](#results-2026-11-19-rainbow-rainbowjson)
- [Field recordings](#field-recordings)
- [Results, 2026-11-18: NeoForge chain (5.3.0)](#results-2026-11-18-neoforge-chain-530)
- [Results, 2026-11-19: Fabric chain (5.3.0)](#results-2026-11-19-fabric-chain-530)
- [Results, 2026-11-21: cinematic aurora (`aurora-cinematic.json`)](#results-2026-11-21-cinematic-aurora-aurora-cinematicjson)
- [Results, 2026-11-21: rain and snow made on the GPU (`gpu-drops.json`)](#results-2026-11-21-rain-and-snow-made-on-the-gpu-gpu-dropsjson)
- [Results, 2026-11-24: Serene Seasons through its API (`sound-rain.json`, `precipitation.json`)](#results-2026-11-24-serene-seasons-through-its-api-sound-rainjson-precipitationjson)
- [Results, 2026-11-28: NeoForge chain (5.3.0)](#results-2026-11-28-neoforge-chain-530)
- [Results, 2026-12-09: ground fog cells kept (`ground-fog-field.json`)](#results-2026-12-09-ground-fog-cells-kept-ground-fog-fieldjson)
- [Results, 2026-12-09: random block effects from the game's display tick](#results-2026-12-09-random-block-effects-from-the-games-display-tick)
- [Measured, 2026-12-09: the biome survey and building a biome](#measured-2026-12-09-the-biome-survey-and-building-a-biome)
- [Results, 2026-12-09: simulated seasons and heat haze](#results-2026-12-09-simulated-seasons-and-heat-haze)
- [Results, 2026-12-10: NeoForge chain (5.4.0)](#results-2026-12-10-neoforge-chain-540)
  - [Not the same world as 5.3.0's chain](#not-the-same-world-as-530s-chain)
  - [Long frames vary by session, not by code](#long-frames-vary-by-session-not-by-code)
  - [The baseline, label by label](#the-baseline-label-by-label)
- [Results, 2026-12-14: NeoForge chain at 35% GPU clock (5.4.0)](#results-2026-12-14-neoforge-chain-at-35-gpu-clock-540)
  - [What a slower card pays for each effect](#what-a-slower-card-pays-for-each-effect)
  - [The 35% baseline, label by label](#the-35-baseline-label-by-label)
- [Measured, 2026-12-14: reverb tail length against Sound Physics](#measured-2026-12-14-reverb-tail-length-against-sound-physics)
- [Results, 2026-12-15: dust as motes against puffs (`dust-motes.json`)](#results-2026-12-15-dust-as-motes-against-puffs-dust-motesjson)
- [Results, 2026-12-15: wind blown debris (`wind-debris.json`)](#results-2026-12-15-wind-blown-debris-wind-debrisjson)
- [Results, 2026-12-16: the CPU fallback's quads in shares (`quads-split.json`)](#results-2026-12-16-the-cpu-fallbacks-quads-in-shares-quads-splitjson)
- [Results, 2026-12-17: frost breath drawn plain](#results-2026-12-17-frost-breath-drawn-plain)
- [Results, 2026-12-22: seasons under Sodium (`seasons.json`, `seasons-mesh.json`)](#results-2026-12-22-seasons-under-sodium-seasonsjson-seasons-meshjson)
- [Results, 2026-12-23: NeoForge chain with Sodium (5.4.0)](#results-2026-12-23-neoforge-chain-with-sodium-540)
- [Results, 2026-12-25: Sodium on Vulkan, and the Fabric chain with Sodium](#results-2026-12-25-sodium-on-vulkan-and-the-fabric-chain-with-sodium)
- [Results, 2026-12-25: OpenGL against Vulkan, with Sodium and without](#results-2026-12-25-opengl-against-vulkan-with-sodium-and-without)
- [Rerunning](#rerunning)

## Method

The bench runner (`scripts/bench/README.md`) is a development client that plays a scenario by itself: for each run it
applies some settings, goes to a scene in a fixed world (seed 20261030 up to 5.3.0, 20261208 from 5.4.0), waits for the
terrain and a warm-up, takes a screenshot and records a `/dsprofile`. Every scenario runs its list twice, the second
time reversed (A B C, C B A), so a drift during the session (heat, the world settling) falls on every label alike.

    ./gradlew :fabric:runClientBench -Pscenario=scripts/bench/<scenario>.json
    python scripts/bench-summary.py <results folder> --spread

- **Frame GPU ms** is the GPU time to draw a frame (the world and the screen over it), mean over the recording; the
  range after it is the lowest and highest of the two repeats. It is the number to compare: with vsync off and no
  frame limit, fps mostly follows the CPU, and our effects mostly cost GPU.
- **Timer ms** are our render timers (`dsurround.RenderTimer`), GPU/CPU a frame. A `*` timer runs on the tick; its time
  is a tick's.
- Differences under about 0.05 ms of frame GPU are within the noise between repeats.

### Machine and versions

| | |
|---|---|
| CPU | AMD Ryzen 5 3600 (6 cores, 12 threads) |
| Memory | 64 GB |
| GPU | AMD Radeon RX 7600, driver 32.0.32015.7029, OpenGL |
| OS | Windows 11 Home 10.0.26300 |
| Java | 25.0.4.1 (Eclipse Adoptium) |
| Game | Minecraft 1.21.11, Fabric Loader 0.19.5, Fabric API 0.141.6+1.21.11, Architectury 19.0.1 |
| Mod | 5.0.0, commit `aed3d02f` on `OreCruncher/1.21.11` |
| Video | 1920x1080, Fancy graphics, render distance 16, vsync off, no frame limit (260) |

Recorded 2026-11-02.

## Results

### Ground fog (`swamp-fog.json`)

A swamp at dawn, standing on its floor in the mist.

| Run | Frame GPU ms | Ground Fog GPU | March | Smooth | Composite |
|---|---|---|---|---|---|
| off | 1.203 (1.195-1.211) | - | - | - | - |
| Fast | 1.290 (1.280-1.301) | 0.288 | 0.112 | 0.042 | 0.105 |
| Fancy | 1.500 (1.491-1.508) | 0.486 | 0.280 | 0.071 | 0.106 |
| Fabulous | 2.546 (2.533-2.560) | 1.522 | 1.118 | 0.252 | 0.121 |

The fog's own CPU time is 0.02 ms in each case; Ground Fog Handler takes 0.04 ms a tick.

**Fewer reads in the march (2026-11-09, 5.2.0, Fabric, OpenGL):** the swirl's two directions from one read of a noise
texture with a second noise in green (`noise2`), and the scene's distance from the depth the march already read rather
than reading it again. The same session, before and after (`off` frames 0.775 and 0.772):

| Run | Frame GPU ms, before / after | Ground Fog GPU | March |
|---|---|---|---|
| Fast | 0.997 / 0.978 | 0.213 / 0.195 | 0.121 / 0.103 |
| Fancy | 1.194 / 1.155 | 0.395 / 0.357 | 0.292 / 0.255 |
| Fabulous | 2.156 / 2.023 | 1.336 / 1.203 | 1.157 / 1.026 |

The march 11-15% cheaper; smooth and composite unchanged.

At 2560x1369, the size of the window the ATM10 recordings were made in, on the same floor (a one-off scenario, not
committed): Fancy 0.83 ms of fog GPU, Fabulous 2.64 ms (march 1.94).

**Why High uses Fancy:** Fabulous costs about three times as much as Fancy for a difference mostly at the mist's
edges.

**Where you stand matters:** an earlier version of this scene stood on a treetop above the mist and measured Fabulous
at 0.86 ms at 2560x1369, a third of what it costs inside the mist. A fog scene should stand in the fog.

### Rain and snow (`precipitation.json`)

A cleared, floored stage with a wall of clear glass ahead and the wind behind the player, in a full storm. Low is
density 50 and range 10, Medium is the default 100 and 14, and High is 100 and 20.

| Run | Frame GPU ms | Precipitation GPU/CPU | Drops GPU/CPU | Waiting for Quads CPU | Precipitation Handler ms/tick |
|---|---|---|---|---|---|
| rain Low | 1.093 (1.072-1.114) | 0.015/0.041 | 0.009/0.021 | 0.001 | 0.105 |
| rain Medium | 1.134 (1.124-1.143) | 0.029/0.085 | 0.022/0.052 | 0.003 | 0.133 |
| rain High | 1.177 (1.170-1.184) | 0.040/0.320 | 0.033/0.096 | 0.171 | 0.246 |
| snow Low | 1.449 (1.444-1.453) | 0.014/0.040 | 0.014/0.029 | 0.001 | 0.090 |
| snow Medium | 1.503 (1.493-1.513) | 0.022/0.088 | 0.022/0.077 | 0.001 | 0.165 |
| snow High | 1.598 (1.594-1.602) | 0.038/0.215 | 0.038/0.152 | 0.050 | 0.283 |

Precipitation's GPU cost is small at every setting. What grows with range is CPU: the drops' step (the handler's tick)
and, at High, waiting for the quads' thread (`DropMeshes.WAIT_NANOS` bounds the wait at 2 ms a frame). Snow scenes
also draw window frost (about 0.10 ms GPU), which no precipitation setting changes.

### Waterfalls and flame jets, crowd, dust range (`performance-rest.json`)

**Waterfalls and flame jets** are built on a stage by the scene's commands. These five runs were rerun on their own
after `waterfall-default` was made to set the block range to 40 itself (the bench folder's config had it at 32).

| Run | Frame GPU ms | Frame CPU ms | Point Lights GPU | Area Block Effects ms/tick |
|---|---|---|---|---|
| default (block range 40) | 0.921 (0.882-0.960) | 1.124 | 0.106 | 0.267 |
| block range 32 | 0.930 (0.900-0.961) | 1.212 | 0.121 | 0.246 |
| block range 64 | 0.955 (0.947-0.963) | 1.216 | 0.045 | 0.448 |
| no flame or firefly lights | 0.940 (0.939-0.942) | 1.203 | 0 | 0.246 |
| no mist or froth | 0.814 (0.808-0.820) | 1.016 | 0.148 | 0.221 |

Mist and froth are the costliest part: about 0.11 ms of GPU and 0.1-0.2 ms of CPU a frame. The block range changes
little on the GPU; 64 costs about 0.2 ms a tick more in Area Block Effects than 32 or 40. Point Lights varies from
run to run with how many flame jets are burning, so its column says little about the settings.

The same scene and camera in the full `performance-rest` session an hour earlier measured every label about 0.25 ms
of GPU and 0.4 ms of CPU cheaper (default 0.684, no mist 0.639, the others 0.675-0.679), with mist and froth saving
0.04 ms. Compare labels within one session, not across sessions.

**Foam rotation once a tick** (`988aa231`): each foam patch had worked out its rotation from its slope and spin every
frame; it now does so once a tick and blends the last two each frame. The waterfall scene at its defaults, the old and
the new build back to back, render thread CPU samples in two recordings each:

| Build | fps | `WaterFoam` samples | of which its rotation |
|---|---|---|---|
| before | 870 | 199, 193 | 92, 99 |
| after | 880 | 90, 76 | 10, 12 |

The foam's share of the render thread fell from about 12% to about 5.5%. The frame rate doesn't follow in a scene this
small, but by a large waterfall the saving is render thread time freed (see Field recordings).

**Crowd** (entity effect range):

| Run | Frame GPU ms | EntityEffect Handler ms/tick |
|---|---|---|
| range 16 | 1.060 (1.046-1.074) | 0.026 |
| range 32 | 1.060 (1.045-1.075) | 0.030 |
| range 48 | 1.068 (1.046-1.090) | 0.032 |

The entity effect range makes no measurable difference here.

**Dust storm** (precipitation range):

| Run | Frame GPU ms | Drops GPU/CPU | Precipitation Handler ms/tick |
|---|---|---|---|
| default (range 14) | 1.430 (1.329-1.532) | 0.678/0.027 | 0.155 |
| range 20 (High) | 1.343 (1.326-1.360) | 0.612/0.034 | 0.235 |

The dust's GPU cost doesn't grow with range: the far puffs are few and small on screen. The default's repeats are
0.2 ms apart, so the two are within the noise.

### Burning mobs (`burning-lights.json`)

Zombies kept burning all night in plains.

| Run | Frame GPU ms | Point Lights GPU | EntityEffect Handler ms/tick |
|---|---|---|---|
| default | 1.113 (1.104-1.122) | 0.075 | 0.068 |
| no light | 1.082 (1.080-1.083) | 0 | 0.067 |
| no flames | 1.047 (1.046-1.049) | 0 | 0.028 |

The scene is viewed from a distance. In ATM10, standing right beside a pen of burning zombies, the lights took about
1.05 ms of GPU (see Field recordings). Each light is drawn over every pixel it may reach, so the cost depends on how
close the camera is.

### Dust storm, default against Low (`dust-low.json`)

| Run | Frame GPU ms | Drops GPU/CPU | Cloud Handler ms/tick |
|---|---|---|---|
| default | 1.398 (first repeat) | 0.573/0.024 | 0.371 |
| Low (density 50, range 10, no dynamic clouds) | 1.258 (1.253-1.263) | 0.408/0.018 | 0.002 |

The default's second repeat had a 2-second hitch (its frame GPU mean read 2.28 ms), so only the first is shown. Low
saves about 0.2 ms of dust GPU and the clouds' 0.37 ms a tick.

### Enhanced sounds (`sound.json`)

Button clicks played around the player 20 times a second and 8 beacon hums kept playing, at y 245, out of the reverb
rays' reach of the ground: in open air (sounds 1.5-6 blocks away), inside a hollow stone box 13 blocks across (1.5-5
blocks away), and in the box with the sounds outside it (13-16 blocks away). The mod's ambient sounds are off. Measured
at the commit that added this scenario (after `787ccf11`); master volume 5%.

- **Trace** is the rays of one calculation that traced (occlusion and reverb), mean.
- **Start** is a sound's calculation and upload as it starts. It runs on the sound engine's thread, which waits for
  it. **Starts ms/s** is that thread's time on it each second.
- **Update ms/s** is the worker threads' time on the recalculations, each sound about three times a second.
- Calculations a second: **traced**; **reused**, the sound's own last result while nothing changed. Almost none took
  another sound's result (shared), so that column is left out: the clicks rarely land on the same block.

| Run | Trace ms | Start ms | Starts ms/s | Update ms/s | Traced/s | Reused/s |
|---|---|---|---|---|---|---|
| open | 0.528 | 0.520 | 10.5 | 3.8 | 26.2 | 45.4 |
| open, occlusion on | 0.560 | 0.555 | 11.1 | 3.8 | 25.9 | 45.1 |
| enclosed | 0.508 | 0.482 | 9.8 | 3.6 | 25.5 | 45.9 |
| enclosed, simplified shared airspace | 0.366 | 0.349 | 7.1 | 2.9 | 26.2 | 45.0 |
| occluded | 0.597 | 0.589 | 11.9 | 3.5 | 25.3 | 38.0 |
| occluded, occlusion on | 0.615 | 0.610 | 12.3 | 3.1 | 24.2 | 39.0 |

A trace costs about 0.5-0.6 ms wherever it is. Open air costs as much as the box: every ray travels its full 128
blocks. Simplified shared airspace makes a trace about 28% cheaper, and occlusion adds 3-4%. The cost that matters is
the starts: at 20 new sounds a second, 10-12 ms of every second on the sound engine's thread. The updates cost less
because most reuse their result. Frame times don't change between runs (about 1500 fps throughout): none of this is on
the render thread.

Since then, two changes (same scenario, later session):

- **Chunk kept in hand between block reads** (`ChunkCachingView`): a trace 23-28% cheaper. Open 0.405 ms, enclosed
  0.391, occluded 0.429; the sound engine's thread spends 7.5-8.5 ms a second on starts.
- **Start budget** (`StartBudget`, 2 ms of start calculations every 50 ms): the `burst` scene starts 150 clicks a
  second in the box. 96 a second are calculated as they start and 54 (37%) start without effects, calculated on the
  workers' next pass; the sound engine's thread spends 30.6 ms a second on starts instead of about 48. At 20 a second
  (`enclosed`) none are deferred.

About 17 calculations a second are skipped in every scene. Six minecarts in a mineshaft about 240 blocks below play
silent riding loops, which are skipped as out of range. The occluded scene skips about 9 more: hums 15-16 blocks
away, just past their range.

## Results, 2026-11-03: lightning, clouds, aurora, NeoForge

Same machine and settings, commit `dd14609e` (no change to what is drawn since `988aa231`), NeoForge 21.11.48 beside
Fabric. Three new scenarios: `lightning.json` and `clouds.json` on a beach (open, flat, and it rains there), and
`aurora.json` facing north (auroras lie north, within 30 degrees). A repeat with a 2.5-second stall (see Rerunning)
is left out where it moved the frame by more than the noise; such rows give the clean repeat alone.

### Lightning (`lightning.json`)

A held thunderstorm at night, 90-second recordings (sky strikes come by chance, about 0.3 a second), with dynamic
clouds (strikes light them from inside) and without (the glow drawn as patches).

| Run | Fabric frame GPU ms | NeoForge frame GPU ms | Lightning GPU peak | Lightning CPU |
|---|---|---|---|---|
| on | 1.472 (1.459-1.484) | 1.543 (1.539-1.548) | 0.003-0.014 | 0.02-0.07 |
| off | 1.462 (1.458-1.467) | 1.528 (1.518-1.539) | - | - |
| no clouds, on | 1.438 (1.435-1.442) | 1.480 (1.461-1.499) | 0.014 | 0.05-0.09 |
| no clouds, off | 1.448 (1.445-1.450) | 1.486 (1.468-1.503) | - | - |

Lightning makes no difference to the frame beyond the noise, with or without the clouds: the highest any frame's
lightning took was 0.014 ms of GPU. Its CPU depends on how many strikes a run gets. One NeoForge recording read 0.34 ms;
it was made while the previous scenario's recordings were being summarized on the same machine. The camera looks a
little down at the sea, so most sky strikes are out of view; a bolt filling the screen would cost more.

### Dynamic clouds (`clouds.json`)

Dynamic clouds against vanilla's: fair weather in the afternoon, a held storm (its lowered deck), and `/dsprofile`'s
clouds scene (a storm with the sky half covered by tall, broken clouds). Lightning off. Vanilla's clouds have no timer,
so the frame's difference is ours less theirs.

| Run | Fabric frame GPU ms | NeoForge frame GPU ms | Clouds GPU | Cloud Handler ms/tick |
|---|---|---|---|---|
| fair, dynamic | 1.205 (1.140-1.270) | 1.196 | 0.022 | 0.33-0.40 |
| fair, vanilla | 1.188 | 1.212 | - | 0.002 |
| storm, dynamic | 1.430 | 1.504 (one repeat) | 0.107-0.110 | 0.30-0.35 |
| storm, vanilla | 1.364 | 1.405 | - | 0.002 |
| tall clouds, dynamic | 1.407 (one repeat) | 1.462 | 0.117-0.122 | 0.29-0.34 |
| tall clouds, vanilla | 1.361 | 1.407 | - | 0.002 |

Drawing ours costs at most about 0.1 ms of GPU more than vanilla's, in the storm and the tall clouds. Their cost is on
the tick: working out the field (`- Field *`) is about 0.3 ms a tick in every weather, about half of all the handlers'
time in these scenes.

**A cheaper field (2026-11-09, 5.2.0, Fabric, OpenGL, Cloud Distance 64 so the grid at its 97 by 97 most; vanilla's
default, 128, is the same):** a recording put half the field's time in the cells' noise and half in looking up the
biome under each cell, half of that in `BiomeManager.getBiome`'s blurred borders. Now the biome is the 4 by 4 square's
own (`getNoiseBiome`), and cells past 24 from the camera's (`CloudField.NEAR_CELLS`, three quarters of that grid) are
worked out once in 3 rounds of turns rather than every round. Cloud Handler a tick, each repeat, the same session:

| Run | Before | After | fps, before / after |
|---|---|---|---|
| fair, dynamic | 0.34, 0.33 | 0.24, 0.22 | 1104 / 1092 |
| storm, dynamic | 0.39, (2.45) | 0.31, 0.30 | 784 / 856 |
| tall clouds, dynamic | 0.35, 0.35 | 0.29, 0.28 | 822 / 872 |

The 2.45 is one repeat whose 95th percentile tick was 1.04 ms: a few long ticks, most likely the whole grid worked out
at once as `/dsweather clouds` took hold (every cell, with the biome cache cold), skew its mean. That full rework is
still the field's longest tick.

### Aurora, classic (`aurora.json`)

A clear winter night facing north, every night with an aurora (chance 100), standing on the ground. The scene has
since moved up to y 245, above the ice spikes and the clouds (on the ground they could hide much of the aurora); a
rerun there won't compare with these.

| Run | Aurora GPU, Fabric / NeoForge | Screen covered | Aurora CPU |
|---|---|---|---|
| default (up to 3 bands; 2 that night) | 0.030 / 0.026 | 28-29% | 0.14-0.18 |
| one band | 0.020 / 0.017 | 16-17% | 0.07-0.10 |

The aurora costs about 0.05 ms of GPU per million pixels it covers. Its CPU in a recording includes the recording's own
coverage count (`AuroraCoverage`, run only while recording, inside the timer), so players pay less than that. The two
platforms' scenes stood in different places (Fabric's bench world remembered the scene from when it was on snowy
plains), so only the aurora's own timer compares between them.

### NeoForge against Fabric (`precipitation.json`, `swamp-fog.json`)

Fabric's precipitation was run again the same day to compare with:

| Run | Fabric frame GPU ms | NeoForge frame GPU ms | Precipitation GPU/CPU, Fabric / NeoForge |
|---|---|---|---|
| rain Low | 1.284 | 1.342 | 0.016/0.060 / 0.019/0.053 |
| rain Medium | 1.355 | 1.345 | 0.033/0.111 / 0.035/0.091 |
| rain High | 1.453 | 1.427 | 0.050/0.209 / 0.052/0.168 |
| snow Low | 1.673 | 1.678 | 0.015/0.057 / 0.015/0.050 |
| snow Medium | 1.769 | 1.719 | 0.024/0.114 / 0.022/0.098 |
| snow High | 1.845 | 1.772 | 0.040/0.190 / 0.040/0.171 |

| Ground fog | Fabric fog GPU (2026-11-02) | NeoForge fog GPU |
|---|---|---|
| Fast | 0.288 | 0.348 |
| Fancy | 0.486 | 0.522 |
| Fabulous | 1.522 | 1.500 |

The two platforms draw our effects at the same cost, and the whole frame within the noise. Fabric's frames read about
0.2 ms higher than the day before in every precipitation scene: drift between sessions, not the platform.

## Results, 2026-11-04: 26.3, OpenGL against Vulkan

The first baseline on 26.3 and the first on Vulkan: every scenario on each, in one evening, the two back to back. Enhanced sounds were run the next morning (see below). Each session's `dsurround.Environment` event was checked for its backend
and each scenario's screenshots compared between the two: no effect was missing from either.

| | |
|---|---|
| GPU | AMD Radeon RX 7600, driver 26.10.1.261008 |
| Game | Minecraft 26.3, NeoForge 26.3.0.101, Architectury 22.0.5 |
| Mod | 5.1.0 in development, commit `de723b88` on `OreCruncher/26.2`, with `scripts/bench/fireflies.json` added |
| Video | 1920x1080, Fancy graphics, Improved Transparency off, render distance 16, vsync off, no frame limit (260) |

CPU, memory, OS and Java as above. Not measured: Fabric, Improved Transparency on, any other graphics card.

    ./gradlew :neoforge:runClientBench -PgraphicsBackend=vulkan -Pscenario=scripts/bench/<scenario>.json

NeoForge's early window is OpenGL, so a Vulkan run needs `earlyWindowControl = false` in
`neoforge/run-bench/config/fml.toml`.

Frames here read much lower than 1.21.11's in the same scenarios (rain Medium 0.633 ms against 1.345 on NeoForge). That
wasn't looked into, and sessions drift (see Rerunning), so compare within this section.

### Vulkan against OpenGL

| Scene | OpenGL frame GPU ms | Vulkan frame GPU ms | Difference | fps, OpenGL / Vulkan |
|---|---|---|---|---|
| rain Low | 0.536 (0.528-0.543) | 0.691 (0.683-0.699) | +0.155 | 1006 / 828 |
| rain Medium | 0.633 (0.630-0.637) | 0.829 (0.816-0.841) | +0.196 | 844 / 698 |
| rain High | 0.775 (0.729-0.821) | 1.015 (0.969-1.061) | +0.240 | 539 / 499 |
| snow Low | 0.812 (0.812-0.813) | 0.999 (0.992-1.006) | +0.187 | 744 / 618 |
| snow Medium | 0.909 (0.905-0.913) | 1.119 (1.115-1.123) | +0.210 | 668 / 551 |
| snow High | 1.219 (1.210-1.228) | 1.395 (1.394-1.396) | +0.176 | 478 / 440 |
| swamp, fog off | 0.771 (0.770-0.772) | 0.912 (0.910-0.914) | +0.141 | 906 / 854 |
| swamp, Fast | 0.993 (0.990-0.996) | 1.150 (1.145-1.155) | +0.157 | 754 / 722 |
| swamp, Fancy | 1.203 (1.192-1.213) | 1.369 (1.359-1.378) | +0.166 | 653 / 636 |
| swamp, Fabulous | 2.197 (2.184-2.209) | 2.330 (2.318-2.342) | +0.133 | 395 / 387 |
| waterfall | 0.512 (0.487-0.536) | 0.676 (0.662-0.691) | +0.164 | 1106 / 863 |
| crowd (range 32) | 0.353 (0.353-0.353) | 0.512 (0.506-0.518) | +0.159 | 1477 / 1074 |
| burning mobs | 0.360 (0.353-0.368) | 0.526 (0.520-0.531) | +0.166 | 1495 / 1071 |
| fireflies | 1.388 (1.366-1.410) | 1.601 (1.584-1.617) | +0.213 | 578 / 553 |
| dust (`performance-rest`) | 1.339 (1.333-1.345) | 1.293 (1.095-1.491) | -0.046 | 580 / 654 |
| dust (`dust-low`) | 1.131 (0.978-1.284) | 1.196 (1.153-1.238) | +0.065 | 674 / 688 |
| dust, Low | 0.697 (0.651-0.743) | 0.784 (0.773-0.796) | +0.087 | 999 / 837 |
| thunderstorm | 0.891 (0.885-0.897) | 1.065 (1.055-1.074) | +0.174 | 676 / 573 |
| clouds, fair | 0.581 (0.579-0.582) | 0.718 (0.712-0.724) | +0.137 | 1118 / 836 |
| clouds, overcast | 0.823 (0.798-0.847) | 1.070 (1.054-1.085) | +0.247 | 726 / 567 |
| clouds, towers | 0.778 (0.770-0.785) | 1.032 (1.020-1.045) | +0.254 | 766 / 586 |
| aurora off | 0.246 (0.240-0.252) | 0.317 (0.316-0.317) | +0.071 | 1624 / 1488 |
| aurora, realistic Fancy | 0.351 (0.351-0.351) | 0.419 (0.418-0.420) | +0.068 | 1494 / 1382 |

Vulkan's frame costs 0.07-0.25 ms more GPU in every scene but dust, where the two are about even and the repeats are
further apart than the difference, with no stall in either. Fps falls most where it is highest, and the gap closes as
the scene gets heavier. The extra is mostly not in our effects: it is there with them off.

What our own effects cost, GPU ms, OpenGL / Vulkan:

| Effect | OpenGL | Vulkan |
|---|---|---|
| Ground fog Fast | 0.213 | 0.224 |
| Ground fog Fancy | 0.408 | 0.421 |
| Ground fog Fabulous | 1.380 | 1.368 |
| Drops, rain Medium | 0.024 | 0.071 |
| Drops, rain High | 0.057 | 0.139 |
| Drops, snow High | 0.039 | 0.130 |
| Damp spots, rain High | 0.033 | 0.072 |
| Dust (`dust-low`) | 0.596 | 0.516 |
| Dust (`performance-rest`) | 0.802 | 0.614 |
| Window frost, snow High | 0.119 | 0.113 |
| Clouds, snow High | 0.133 | 0.076 |
| Clouds, overcast | 0.127 | 0.112 |
| Aurora, classic | 0.028 | 0.036 |
| Aurora, realistic Fancy | 0.224 | 0.226 |

Fog, frost and the aurora cost the same on both. Drops and damp spots cost two to three times as much on Vulkan,
though still under 0.15 ms. Dust and clouds are a little cheaper. CPU timers of small things that run every frame read
higher on Vulkan even with nothing to draw (Precipitation 0.006 ms against 0.031 in a clear swamp); it doesn't add up
in the frame's CPU, which is lower on Vulkan in rain and snow and within 0.1 ms either way elsewhere. Point Lights took
0.009 ms in dust on Vulkan alone; not explained.

### Is the gap ours?

Uploads in the middle of a frame, passes of a few draws and many small draws all cost more on Vulkan than on OpenGL, and
we do some of each. Turning what we draw off tells how much of the gap that is. Two scenes on each backend, NeoForge at
1920x1080, two repeats: effects as shipped, then every effect's switch off (weather, clouds, fog, aurora, block and
entity effects; the storm's rain is then vanilla's).

| Scene | OpenGL frame GPU ms | Vulkan frame GPU ms | Gap | fps, OpenGL / Vulkan |
|---|---|---|---|---|
| fair weather, effects on | 0.609 | 0.754 | 0.145 | 1048 / 797 |
| fair weather, effects off | 0.603 | 0.724 | 0.121 | 1072 / 840 |
| full storm, effects on | 0.611 | 0.831 | 0.220 | 884 / 688 |
| full storm, effects off | 0.433 | 0.642 | 0.209 | 1271 / 895 |

Off takes 0.024 ms from the gap in fair weather and 0.011 ms in the storm: 83-95% of it is there with nothing of ours
drawing. The storm's effects cost about the same on both, 0.178 ms on OpenGL and 0.189 ms on Vulkan. So batching our
uploads or merging our passes could save 0.01-0.02 ms a frame at most, which isn't worth doing.

Off isn't the mod absent: handlers and timers still run, and no run without the mod was made. They are mostly CPU work,
and this gap is GPU time. The scenes were made for this test and aren't in `scripts/bench`.

### Firefly lights (`fireflies.json`)

New: the worst case for lights. A 49 by 49 field of poppies at night in a cleared birch forest, the player among them.
Point lights are capped at 64 drawn, of radius 1.75, and a light within reach of the camera is a full-screen quad, so
what counts is how many are near it. Fireflies aren't seeded, so that differs a little from run to run.

| Run | OpenGL frame GPU ms | Vulkan frame GPU ms | Point Lights GPU, OpenGL / Vulkan |
|---|---|---|---|
| default | 1.388 (1.366-1.410) | 1.601 (1.584-1.617) | 0.487 / 0.540 |
| no lights | 0.899 (0.899-0.900) | 1.049 (1.047-1.051) | 0 / 0 |
| no glow | 1.421 (1.421-1.421) | 1.609 (1.583-1.635) | 0.522 / 0.552 |
| off | 0.891 (0.887-0.896) | 1.046 (1.039-1.052) | 0 / 0 |

The lights take about 0.5 ms, a third of the frame. The fireflies themselves and their glow are too small to measure.
Lowering the cap or skipping lights close to the camera are the places to save; recordings don't yet carry how many
lights were drawn. A block's effects are made as the config loads, so the scene runs `dsreload` for `enableFireflies`
to take effect, and to undo it in the next run.

**The projection's inverse out of the shader (2026-11-08, 5.2.0, Fabric, OpenGL):** `point_light.fsh` inverted
`ProjMat` for each pixel of each light; `PointLights` now works it out once a frame (`InvProjMat` in its block). The
same session, before and after (`fireflies.json`, `burning-lights.json`, two runs a label):

| Run | Frame GPU ms, before / after | Point Lights GPU, before / after |
|---|---|---|
| fireflies default | 1.397 / 1.241 | 0.515 / 0.350 |
| fireflies no glow | 1.424 / 1.211 | 0.546 / 0.332 |
| burning default | 0.359 / 0.373 | 0.037 / 0.033 |

About a third off the lights where there are many (fireflies aren't seeded, so a little of it is the swarm). The burning
crowd's lights are too few to tell.

**All the lights in one pass (2026-11-09, 5.2.0, Fabric, OpenGL):** in place of a square a light, each pixel reading the
depth and working out where it is for every light over it, two triangles over the part of the screen the lights cover
between them, each pixel reading the depth once and testing each light's square (`PointLightFrame.place` works the
squares out). Against the runs above with the inverse out of the shader (the night before; `off` and `nolights` frames
within 0.01 ms of them):

| Run | Frame GPU ms, before / after | Point Lights GPU, before / after |
|---|---|---|
| fireflies default | 1.241 / 1.068 | 0.350 / 0.204 |
| fireflies no glow | 1.211 / 1.062 | 0.332 / 0.203 |
| burning default | 0.373 / 0.330 | 0.033 / 0.029 |

From 0.52 ms before either change to 0.20: the lights went from a third of the frame to a fifth. The screenshots' lights
add as much brightness as before.

**Cap of 128 lights instead of 64** (fading from 96 instead of 48; one-pass lights, same morning, `off` and `nolights`
within 0.01 ms): Point Lights 0.294 and 0.306 ms (default, no glow) against 0.204 and 0.203, frame GPU 1.155 against
1.068. Half as much again for lights further off, which the screenshots barely show (a little more faint glow toward the
back of the field). The cap stays at 64.

### Rain and snow on 26.3

| Run | Precipitation GPU/CPU, OpenGL | Vulkan | Waiting for Quads CPU, OpenGL / Vulkan | Precipitation Handler ms/tick |
|---|---|---|---|---|
| rain Low | 0.018/0.134 | 0.059/0.077 | 0.041 / 0.011 | 0.117 |
| rain Medium | 0.042/0.475 | 0.112/0.294 | 0.346 / 0.201 | 0.159 |
| rain High | 0.089/1.068 | 0.212/0.767 | 0.867 / 0.623 | 0.297 |
| snow Low | 0.013/0.069 | 0.042/0.070 | 0.002 / 0.008 | 0.097 |
| snow Medium | 0.020/0.299 | 0.078/0.165 | 0.168 / 0.076 | 0.171 |
| snow High | 0.040/0.815 | 0.138/0.579 | 0.608 / 0.448 | 0.295 |

**The drops' upload on Vulkan (2026-11-09, 5.2.0, Fabric, AMD 26.10.1, a fresh bench world):** a temporary GPU timer
around `MeshDraw.upload` for the rain and snow drops alone (the largest mesh; a timer measures one span a frame, so the
flecks', streaks' and spots' uploads aren't in it), against "- Drops", which holds it and the dust, flecks and streaks:

| Run | Precipitation GPU | - Drops | - Drops Upload | - Damp Spots |
|---|---|---|---|---|
| rain Low | 0.049 | 0.030 | 0.010 | 0.018 |
| rain Medium | 0.088 | 0.061 | 0.030 | 0.027 |
| rain High | 0.151 | 0.106 | 0.059 | 0.044 |
| snow Low | 0.042 | 0.036 | 0.012 | 0.006 |
| snow Medium | 0.079 | 0.072 | 0.038 | 0.006 |
| snow High | 0.138 | 0.130 | 0.074 | 0.008 |

The copy of the drops' vertices is about half of "- Drops" from Medium up, and grows with the drops; the drawing is the
rest, flecks and dust included. Fewer bytes a drop (a smaller vertex, or an instance a drop) is where the GPU time is.
The timer was taken out again. (The bench world was deleted first: raised stages other scenarios build over the shared
plains and snowy plains spots, the firespouts' lava lake at y 88-90 and the snowspouts' platform at y 199-200, had
roofed the precipitation stages, and no drops were drawn.)

**Vanilla's weather left unprepared (2026-11-09, 5.2.0, Fabric, OpenGL):** vanilla still worked out its rain and snow
columns every frame (`WeatherEffectRenderer.extractRenderState`, from `LevelExtractor.extract`), only for their drawing
to be canceled; a recording of rain High had it in a quarter of the render thread's samples, with Serene Seasons'
temperature lookup for each column (its `getPrecipitationAt` hook) and 860 MB of allocations in 43 seconds between them.
`MixinLevelExtractor` skips that call while particle weather replaces vanilla's (`OptionalHook.VANILLA_WEATHER_SKIPPED`).
The same session, the skip turned off for "before":

| Run | fps, before / after | Frame ms (1000 / fps) | Frame GPU ms |
|---|---|---|---|
| rain Low | 976 / 1026 | 1.025 / 0.975 | 0.651 / 0.641 |
| rain Medium | 840 / 973 | 1.190 / 1.028 | 0.712 / 0.673 |
| rain High | 609 / 798 | 1.642 / 1.253 | 0.976 / 0.764 |
| snow Low | 820 / 860 | 1.220 / 1.163 | 0.772 / 0.778 |
| snow Medium | 754 / 844 | 1.326 / 1.185 | 0.815 / 0.801 |
| snow High | 507 / 593 | 1.972 / 1.686 | 1.184 / 0.998 |

The GPU gains too (vanilla's `prepare` built and uploaded vertices from those columns). The frame's CPU column isn't
the measure here: with the render thread done sooner, it waits longer for the quads' thread ("Waiting for Quads" at
snow High 0.511 ms before, 1.103 after), which is now what holds a heavy storm's frame.

**Open:** waiting for the quads' thread has grown. Precipitation's CPU on NeoForge 1.21.11 was 0.091 ms at rain Medium
and 0.168 at High; here 0.475 and 1.068, and at High the wait is over half of the frame's CPU. The step's own time
has grown far less (Precipitation Handler at High, 0.246 ms a tick on Fabric 1.21.11, 0.297 here). The cause isn't
confirmed; the first thing to check is where in the frame the quads are now collected.

**The wait looked into (2026-11-17, 5.3.0, NeoForge, OpenGL; Medium and High, density 100, two repeats, run one after
the other):** the wait is the build itself. The quads' thread builds the quads as `renderLevel` begins, and the render
thread now reaches the weather in less time than the build takes. At snow High the build takes about 0.87 ms of the
thread a frame, where a test building the same field alone takes 0.4-0.5 ms (16,667 drops, about 25 ns a drop). The
thread's samples gather at the first line that uses the drops' arrays, so in game the build waits on memory: about
1 MB of drops read and 0.4 MB of vertices written a frame, with the render and server threads using the same caches.

Leaving out drops past the edges of the view, not only behind it (`PrecipitationRenderer.Sides`, from the level's
projection), cuts the quads written by 42% (snow High 6,512 to 3,773 in the test) and the render thread's upload and
draw of them ("- Drops" CPU, snow High 0.242 to 0.103 ms, rain High 0.180 to 0.092). The build a frame stayed about
the same (thread samples a frame 3.99 before, 3.84 after), so the wait grew as the render thread got faster: snow High
0.456 to 0.603 ms, rain High 0.585 to 0.740. Frames went from 514 to 698 fps at snow High, but timers for code that
didn't change fell by up to a quarter in the second run (clouds GPU 0.135 to 0.098), so frames and GPU times are within
this session's drift. Results: `neoforge/run-bench/bench-results/precip-mh-20261117-113932` (before) and
`-115053` (after), with a scenario of Medium and High only.

**Packed drops and an earlier start (same day, same scenario, each pair run one after the other):**

- The drops packed once a tick into one array of records (`PackedDrops`, about 1% of the quads' thread to pack), in
  place of reading a dozen arrays every frame: the drops' build 14-16% cheaper (quads' thread samples a frame, rain
  High 3.62 to 3.05; snow High's drops part 3.12 to 2.69). Wait, rain High 0.673 to 0.559 ms, Medium 0.209 to 0.174;
  snow High unchanged (0.471 to 0.488: its snow flecks, not packed, varied from run to run). fps rain High 782 to 847.
  Results `precip-mh-20261117-121843` (culling only) and `-122948` (packed).
- The build started as soon as the frame's camera is set, in `GameRenderer.extract` before `LevelExtractor.extract`,
  instead of at the head of `renderLevel`: little gained, as extracting this scene is short beside a build of about
  0.8 ms. Wait, snow High 0.497 to 0.449, Medium 0.095 to 0.023, rain High 0.551 to 0.560, Medium 0.159 to 0.144
  (`-125612` at `renderLevel`, `-130814` early). A first early run (`-124457`) read far less (snow High 0.157), but
  every GPU timer in it was slower, unchanged effects too (frost 0.074 to 0.090): a slower GPU held the render thread
  before the weather pass, giving the build more time. Kept, as it costs nothing.

So the build is still about 0.8 ms of one thread at High, against about 0.5 ms of the render thread before the
weather.

**Each kind's build, timed on the quads' thread (same day, rain High and snow High, ms a frame; timed with
`System.nanoTime` around each kind, logged every 10 s, then taken out):**

| Kind | rain High | snow High |
|---|---|---|
| drops (packed) | 0.27-0.31 warm-up, 0.46-0.49 recording | 0.22-0.39 warm-up, 0.58-0.62 recording |
| snow flecks | - | 0.11-0.15 |
| damp spots | 0.11-0.12 warm-up, 0.14-0.15 recording | - |
| window streaks | 0.08-0.09 warm-up, 0.10-0.13 recording | - |

- **The recording phase has twice the storm, not a slower build.** The build is 50-90% longer once a run records
  than in its warm-up. First put down to JFR (and so said in commit b8cc8697), it isn't: the `weather` profile scene
  holds a full thunderstorm (`ProfileScene.WEATHER`: `weather thunder`, strength 1) from the start of `/dsprofile`, and
  the warm-up runs on whatever weather the world had. Checked the same day by launching rain High four times with
  parts of the recording switched off (a temporary switch, taken out), the build timed directly on the quads' thread:

  | Recording | warm-up build | record build | record / warm-up |
  |---|---|---|---|
  | as made | 0.53-0.57 ms | 0.97-1.02 ms | about 1.8 |
  | no JFR recording at all | 0.36-0.43 ms | 0.78-0.82 ms | about 1.9 |
  | our samplers off (handler ticks, frame timer, random block and sound counts) | 0.42-0.51 ms | 0.74-0.79 ms | about 1.6 |
  | the JDK's thread samplers off | 0.32-0.35 ms | 0.66-0.69 ms | about 1.95 |

  The jump is there with no recording at all, so a recording's "- Waiting for Quads" is a full storm's, as meant.
  JFR's own cost is within the difference from one launch to the next (warm-up alone 0.32-0.57 ms): compare
  recordings with recordings, and a warm-up with a warm-up.
- **The surfaces are a third of the build** in a scene like the bench's stage, where nearly every fleck, spot and
  streak lies ahead (rain High 40%, snow High 28%). Packing them as the drops are (tried, and taken out again)
  made no difference beyond the run's noise (spots 0.150 to 0.145, streaks 0.132 to 0.104, flecks 0.140 to 0.158).
  Their cost is the vertices they write: in game they write about three times the quads per item that a test with the
  same counts did (most of its items faded or out of view), and a quad costs about twice what it does alone, as the
  drops' do. Another thread reading each frame's vertices, as the upload does, didn't slow a build in a test. What's left to try: splitting the build across two threads (the packed drops halve into two ranges; the snow
flecks, streaks and spots build beside the drops), or building the quads on the GPU from data uploaded once a tick.

### The rest

| Run | OpenGL frame GPU ms | Vulkan frame GPU ms | Timer or handler, OpenGL / Vulkan |
|---|---|---|---|
| waterfall, default (block range 40) | 0.512 (0.487-0.536) | 0.676 (0.662-0.691) | Area Block Effects 0.233 / 0.223 ms a tick |
| waterfall, block range 32 | 0.530 (0.530-0.530) | 0.657 (0.656-0.659) | 0.202 / 0.193 |
| waterfall, block range 64 | 0.506 (0.492-0.521) | 0.658 (0.658-0.658) | 0.373 / 0.365 |
| waterfall, no flame or firefly lights | 0.510 (0.505-0.514) | 0.653 (0.653-0.654) | 0.222 / 0.209 |
| waterfall, no mist or froth | 0.397 (0.392-0.401) | 0.563 (0.563-0.564) | 0.193 / 0.186 |
| crowd, range 16 | 0.353 (0.347-0.360) | 0.514 (0.508-0.519) | EntityEffect Handler 0.022 / 0.021 |
| crowd, range 48 | 0.355 (0.347-0.364) | 0.520 (0.519-0.521) | 0.025 / 0.017 |
| burning mobs, default | 0.360 (0.353-0.368) | 0.526 (0.520-0.531) | Point Lights GPU 0.027 / 0.034 |
| burning mobs, no light | 0.359 (0.351-0.368) | 0.516 (0.510-0.521) | - |
| burning mobs, no flames | 0.340 (0.337-0.343) | 0.492 (0.492-0.493) | - |
| dust, range 20 (High) | 1.454 (1.395-1.513) | 1.350 (1.331-1.369) | Dust GPU 0.912 / 0.661 |
| lightning on | 0.891 (0.885-0.897) | 1.065 (1.055-1.074) | Lightning CPU 0.035 / 0.033 |
| lightning off | 0.879 (0.868-0.889) | 1.050 (1.045-1.055) | - |
| no clouds, lightning on | 0.851 (0.841-0.861) | 1.006 (1.006-1.006) | Lightning CPU 0.042 / 0.042 |
| no clouds, lightning off | 0.847 (0.847-0.848) | 1.007 (1.004-1.010) | - |
| clouds, fair, vanilla | 0.582 (0.578-0.586) | 0.701 (0.700-0.702) | - |
| clouds, overcast, vanilla | 0.754 (0.751-0.758) | 0.992 (0.986-0.997) | - |
| clouds, towers, vanilla | 0.753 (0.742-0.764) | 0.987 (0.981-0.993) | - |

The findings of 1.21.11 hold: mist and froth are the waterfall's costly part (about 0.11 ms on both), block range
64 costs about 0.17 ms a tick more than 32, the entity effect range changes nothing, and neither do lightning's
strikes. Dynamic clouds cost at most 0.08 ms of frame GPU over vanilla's, and Cloud Handler 0.33-0.42 ms a tick.

### Aurora on 26.3 (`aurora.json`, at y 245)

| Run | OpenGL frame GPU ms | Vulkan frame GPU ms | Aurora GPU, OpenGL / Vulkan |
|---|---|---|---|
| realistic Fancy | 0.351 (0.351-0.351) | 0.419 (0.418-0.420) | 0.224 / 0.226 |
| realistic Fast | 0.295 (0.293-0.297) | 0.350 (0.346-0.354) | 0.119 / 0.110 |
| classic, default | 0.300 (0.266-0.335) | 0.366 (0.349-0.383) | 0.028 / 0.036 |
| classic, one band | 0.292 (0.278-0.306) | 0.353 (0.351-0.355) | 0.021 / 0.028 |
| off | 0.246 (0.240-0.252) | 0.317 (0.316-0.317) | - |

Those are an ordinary night at 1920x1080, which understates the worst case. The cost follows the pixels and how active
the aurora is. Measured again on 2026-11-05 by frame size, with a storm held (`/dsaurora activity storm`, `phase breakup`;
one-off scenarios from `aurora.json`, 30-second recordings), NeoForge, OpenGL, Aurora GPU ms:

| Frame size | Ordinary night, Fancy | Storm, Fancy | Storm, Fast | Frame GPU ms, storm Fancy |
|---|---|---|---|---|
| 1920x1080 | 0.224 | 0.552 | 0.176 | 0.677 (0.676-0.679) |
| 2560x1369 | 0.392 | 0.981 | 0.270 | 1.194 (1.180-1.208) |
| 3840x2160 | 0.933 | 2.410 | 0.648 | 2.865 (2.850-2.879) |

A storm costs about 2.5 times an ordinary night, and Fast a quarter to a third of Fancy, so Low uses it. Fabric at 2560x1369
is the same (0.391, 0.979). Fast was measured before its composite took four reads in place of one and before it
doubled its samples of the ray field, below; the numbers below are what it costs now.

**Grain on Fast:** dark gaps between a storm's rays were grainy, and the grain wasn't the dither. A frame captured with
RenderDoc and redrawn with edited shaders (`aurora_realistic.fsh`, same frame, storm at breakup, 960x540 march) showed
it. Noise in the gaps, rms of 255, and how they looked once composited:

| March shader | Noise in the gaps | Composited |
|---|---|---|
| as it was | 28 | grain |
| dither off | 25 | large blotches |
| ray field samples x2 | 21 | faint texture |
| ray field samples x4 | 17 | smooth |

A line of sight's samples hit a narrow ray or miss it, and in the gaps that decides the pixel. The dither only turns that
into grain, so changing it wouldn't help. Fast now samples the ray field twice over (`AuroraQuality.fieldSamples`), and
in game the grain is gone. Aurora GPU ms, NeoForge, OpenGL, before and after in one session, two repeats:

| Frame size | Storm, Fast | Ordinary night, Fast | Storm, Fancy (unchanged) |
|---|---|---|---|
| 1920x1080 | 0.163 to 0.232 | 0.109 to 0.114 | 0.558 to 0.558 |
| 2560x1369 | 0.279 to 0.395 | 0.139 to 0.141 | 0.985 to 0.983 |
| 3840x2160 | 0.665 to 0.952 | 0.332 to 0.334 | 2.410 to 2.401 |

That is 42% more in a storm, still about 40% of Fancy, and nothing on an ordinary night, when the ray field does almost
no work. Replay times are no guide to a change like this (x2 read the same as the original, x4 2.4 times it): bench it.
Fancy shows some grain too; it wasn't tested and is left as it was.

**The 26.2 number:** the realistic aurora measured 2.09 ms of GPU on 26.2 (Fabric, 2560x1369), about twice this worst
case at that size, which isn't explained; the recording is gone. It was made minutes before `a469ef76` took
`MappableRingBuffer` out of this renderer, the fence behind 2.2 ms a frame on 1.21.11, but that isn't the answer on 26.3:
with the ring buffer put back, back to back on Fabric at 2560x1369, the aurora read 0.390 / 0.390 (night), 0.981 / 0.982
(storm, Fancy) and 0.269 / 0.268 (storm, Fast). Other drivers may still differ, so our uniform blocks stay plain buffers.
Use these numbers, not the 26.2 one.

### Enhanced sounds (`sound.json`)

The evening's session ran with no sound device (`Failed to open OpenAL device`; every run's manifest said
`enhancedSounds: false`), so it measured nothing. Rerun on 2026-11-05 on OpenGL with a device (every run
`enhancedSounds: true`), after moving `sound.json` to savanna and setting the season (below). Columns as in the first
sound table above.

| Run | Trace ms | Start ms | Starts ms/s | Update ms/s | Traced/s | Reused/s |
|---|---|---|---|---|---|---|
| open | 0.418 | 0.402 | 8.1 | 12.5 | 49.7 | 20.7 |
| open, occlusion on | 0.409 | 0.402 | 8.0 | 10.2 | 44.3 | 26.2 |
| enclosed | 0.371 | 0.372 | 7.4 | 7.5 | 39.6 | 30.5 |
| enclosed, simplified shared airspace | 0.263 | 0.260 | 5.3 | 5.2 | 38.8 | 32.5 |
| occluded | 0.409 | 0.410 | 8.3 | 7.0 | 36.8 | 26.4 |
| occluded, occlusion on | 0.417 | 0.417 | 8.3 | 6.4 | 34.7 | 26.6 |
| burst | 0.347 | 0.331 | 29.2 | 45.4 | 213.2 | 111.0 |

Costs are about as on 1.21.11 with the chunk kept in hand (0.39-0.43 ms a trace, 8 ms a second on starts). Simplified
shared airspace is about 29% cheaper, and occlusion adds nothing measurable. In `burst`, 88 sounds a second are
calculated as they start and 62 (41%, was 37%) start without effects. Frames stay at about 1700 fps: none of this is on
the render thread.

**What moved.** This set took three tries, and each changed the picture:

| `sound.json` run | Trace ms, open / enclosed | Reused/s, enclosed | Update ms/s, enclosed |
|---|---|---|---|
| plains, winter, zombies beside the player | 0.298 / 0.326 | 5.2 | 16.8 |
| plains, summer, zombies gone | 0.331 / 0.345 | 26.6 | 9.5 |
| savanna, summer | 0.418 / 0.371 | 30.5 | 7.5 |

- **The stage.** The plains scenes share one spot, one above another, and what they leave stays: `compat.json`'s dirt
  stage at y 245, with `burning-lights.json`'s zombies on it. `open` clears only 8 blocks around the player, so its rays
  found the stage. In real open air a trace costs more, as every ray runs its full 128 blocks. The zombies also added
  about 0.5 sound starts a second and 0.02-0.03 ms of Point Lights. Only this morning's plains runs are affected:
  `burning-lights.json` ran after the rain and crowd scenes in the evening's set, whose recordings show no Point Lights.
- **Winter.** A season set by one scenario stays in the world: `aurora.json`'s `mid_winter` was still on, through Serene
  Seasons (NeoForge's dev client only). A short run that logged what changed found 13 block changes a second with the
  player standing still: water freezing (9 a second) and dirt turning to grass (3.7), most of them about 170 blocks away
  and none nearer than 69. `WorldChangeTracker` counts a change anywhere, and each sound updates about three times a
  second, so one change every third of a second ends every result. Summer took reuse from 5 a second to about 27.
  Killing every entity first moved it from 5-6 to 7-8.

**Closed the same day:** reuse was still below 1.21.11's 45 a second, so updates cost 5-12 ms a second against 3.8.
`WorldChangeTracker` now counts only changes within 64 blocks of the player. `sound.json` again, the same spot and
season, before and after:

| Run | Reused/s | Traced/s | Update ms/s |
|---|---|---|---|
| open | 21 to 50 | 50 to 20 | 12.5 to 0.47 |
| open, occlusion | 26 to 50 | 44 to 20 | 10.2 to 0.30 |
| enclosed | 31 to 50 | 40 to 20 | 7.5 to 0.41 |
| enclosed, simplified | 33 to 50 | 39 to 20 | 5.2 to 0.29 |
| occluded | 26 to 42 | 37 to 22 | 7.0 to 0.82 |
| occluded, occlusion | 27 to 42 | 35 to 21 | 6.4 to 0.58 |
| burst | 111 to 182 | 213 to 142 | 45 to 19 |

The 20 traces a second left are the 20 sounds a second starting, whose first calculation is always a trace. Starts cost
what they did, about 8 ms a second. The workers' time, not the render thread's.

## Results, 2026-11-05: boats (`boats.json`)

Eight boats kept going around the player at 0.35 blocks a tick (`"boatSpeed"`) on a pool built in the air, each leaving
a wake of rings and shedding foam from its stern. NeoForge, OpenGL, 1920x1080, two repeats:

| Run | Frame GPU ms | Frame CPU ms | Boat Rings, ms a tick |
|---|---|---|---|
| rings off | 0.768 (0.764-0.771) | 0.489 | 0.001 |
| wake, no foam | 0.777 (0.772-0.782) | 0.491 | 0.015 |
| wake and foam | 0.783 | 0.496 | 0.028 |

The wake and foam row is its second repeat: the first was the session's first run, still settling (1.099 ms). An earlier
session, with some of the boats stopped, read the same 0.028 ms a tick, and 864 fps against 879 with rings off, about 2%.

Eight boats cost about 0.015 ms of GPU and under 0.01 ms of CPU a frame, and 0.028 ms a tick for the handler, half of it
the foam. Finding the boats every tick doesn't show apart from that. Not in these numbers: the game ticks particles on
its own time, outside the handlers' timers, and each boat keeps about 70 patches of foam going.

Set the season in a scene with water: `aurora.json` leaves the bench world in winter, the pool froze, and the boats ended
up on the bottom.

## Results, 2026-11-05: beach waves (`shore.json`)

Waves on nearly 190 blocks of shore in range of the player, a pool in the air with a sandstone rim level with the water:
more than most beaches. NeoForge, OpenGL, 1920x1080, two repeats:

| Run | fps | Frame GPU ms | Frame CPU ms | Shore Waves, ms a tick |
|---|---|---|---|---|
| calm, off | 924 | 0.735 (0.733-0.737) | 0.416 | 0.001 |
| calm, waves | 904 | 0.738 (0.734-0.743) | 0.434 | 0.038 |
| storm, off | 795 | 0.841 (0.839-0.844) | 0.624 | 0.001 |
| storm, waves | 753 | 0.861 (0.858-0.863) | 0.659 | 0.041 |

About 2% of the frame rate in calm weather and 5% in a storm, whose pulses come closer together and keep more foam
going. Looking over some 4,200 columns a tick for where a pulse has reached doesn't show apart from the handler's
0.04 ms. As with boats, the game ticks the foam on its own time, outside the handlers' timers, so the frame rate is the
better guide to the whole. The barrier the player stands on counts as land, adding a little shore around them.

**Thicker storm foam, 2026-11-06.** In a storm the waves came 1.5 times as often and ran 2.5 times as far with the same
patches, so the foam thinned out. Now a full storm has about twice the patches, 1.3 times the size, and only one in five
runs the full reach. Rerun on the same day, NeoForge, OpenGL, 1920x1080, two repeats:

| Run | fps | Frame GPU ms | Frame CPU ms | Shore Waves, ms a tick |
|---|---|---|---|---|
| calm, off | 900 | 0.746 (0.737-0.756) | 0.532 | 0.001 |
| calm, waves | 888 | 0.745 (0.745-0.745) | 0.540 | 0.039 |
| storm, off | 643 | 0.960 (0.953-0.968) | 0.829 | 0.001 |
| storm, waves | 540 | 1.128 (1.099-1.158) | 0.928 | 0.053 |

A storm's waves went from 0.02 ms of GPU to about 0.17, in a scene with far more shore than most beaches and the camera
beside the foam: overdraw, from more and larger patches. Both tables are of one session each, so compare within a table.

## Results, 2026-11-05: G1 against ZGC (`gc.json`)

NeoForge 26.3, the dev client's mods, 2560x1369, render distance 32 (`options.txt` in `neoforge/run-bench`, put back to 16
after), flying east at 11 blocks a second at height 230, 43 seconds a pass. `-Pgc=zgc` for ZGC, a world of its own on the
same seed for each, no heap limit given. New terrain is each world's first flight; generated terrain is two more over
the same ground, in a later session of the game.

| | G1 | ZGC |
| --- | --- | --- |
| New terrain: fps | 313 | 310 |
| New terrain: GC pauses | 39, 535 ms in all, longest 33 ms | none over 1 ms |
| New terrain: worst frame of a second, median | 47.3 ms | 47.8 ms |
| New terrain: seconds with a frame over 33 ms, of 43 | 30 | 33 |
| New terrain: seconds with a frame over 50 ms, of 43 | 20 | 19 |
| New terrain: longest frame | 145 ms | 160 ms |
| Generated terrain: fps, two passes | 454, 499 | 450, 495 |
| Generated terrain: GC pauses | 16, 15, about 17 ms each | none over 1 ms |
| Generated terrain: worst frame of a second, median | 18.1, 13.7 ms | 10.1, 9.5 ms |
| Generated terrain: seconds with a frame over 16.7 ms | 24, 16 | 6, 7 |
| Peak heap used | 2.6 to 2.9 GB | 13.4 to 13.9 GB |

- On generated terrain the hitches are G1's pauses: ZGC about halves the worst frames, at no cost in frame rate.
- On new terrain they aren't: the spikes stay with the pauses gone, so they come with the terrain being generated and
  built. What in the frame takes the time isn't known; CPU samples show `buildTerrain`, world generation and the
  workers busy, but can't name one slow frame. Dynamic Surroundings is about 10% of the render thread on both.
- ZGC stays opt-in. With no limit it took about five times the heap, and it hasn't been run under a pack's `-Xmx`; G1
  stays the default so runs compare with the rest of this file. The mod can't choose a collector: for players it is a
  launcher setting.

## Results, 2026-11-07: rays skip air, random block check

Fabric, OpenGL, 1920x1080, the machine above, on `OreCruncher/26.3-5.2.0` (5.2.0 work).

### Rays skip sections of air (`sound.json`)

Sound traces now go through `lib/block/RayWalk` (`ChunkCachingView.clip`): the same blocks in the same order as the
level's own trace, each tested the same way, but nothing read in a section (16 by 16 by 16) that holds only air. The
hits are the level's (`RayWalkTests` compares 40,000 rays), so the acoustics are unchanged. Before is the same code with
`clip` handed back to the level's trace, run straight after; each label two repeats. Sound device on (the Bose
headphones: they had disconnected while idle, and the first try started with `Error starting SoundSystem`).

| Run | Trace ms, before | after | Start ms/s, before | after |
|---|---|---|---|---|
| open | 0.413 | 0.189 (-54%) | 8.4 | 4.0 |
| open, occlusion on | 0.416 | 0.200 (-52%) | 8.6 | 4.1 |
| enclosed | 0.362 | 0.326 (-10%) | 7.1 | 6.3 |
| enclosed, simplified shared airspace | 0.259 | 0.233 (-10%) | 5.1 | 4.6 |
| occluded | 0.391 | 0.154 (-61%) | 8.0 | 3.3 |
| occluded, occlusion on | 0.398 | 0.162 (-59%) | 8.2 | 3.4 |
| burst | 0.341 | 0.299 (-12%) | 30.3 | 31.0 |

- Open air was where a trace spent its time: every reverb ray ran its full 128 blocks, reading each. Now a ray through
  open sky reads almost nothing. The box's sections hold blocks, so the enclosed scenes gain only what their rays cross
  outside it.
- In `burst`, sounds starting without effects (past the start budget) went from 54.9 a second to 37.6.
- Reuse and sharing are as they were (about 52 reused a second in the open), as they should be: only the cost of a
  trace changed. Frames are unaffected, none of this being on the render thread.
- Left as it is: occlusion still starts a new trace after each block it passes (`ReusableRaycastIterator`). Each is far
  cheaper now; walking it in one pass would change how occlusion is measured, so the acoustics with it.

### Random block effects' ignore check

The 2026-10-27 profiles put a third of a random block sample in the `BLOCKS_TO_IGNORE` set lookup. Tried in its place:
`state.isAir()` (a flag on the state), then barrier and command block by identity, checked against the set for every
vanilla block state. Plains, swamp and birch forest, 40 s each, three repeats; Area Block Effects, median ms a tick:

| Scene | Set lookup | `isAir()` |
|---|---|---|
| plains | 0.127 / 0.122 / 0.121 | 0.134 / 0.127 / 0.121 |
| swamp | 0.173 / 0.167 / 0.156 | 0.179 / 0.177 / 0.162 |
| birch forest | 0.194 / 0.186 / 0.180 | 0.211 / 0.198 / 0.183 |

No gain, within the noise if anything slower, and reverted: the time is the first read of the block state, which only
moves to the next line. Not worth trying again.

## Field recordings

These are `/dsprofile` recordings made in play on the same machine, mostly from the ATM10 modpack (NeoForge, 0.4.9 on
Minecraft 1.21.1) at 2560x1369. They are not repeatable like the bench, but show how a large pack or a big scene
changes the picture.

- **Ground fog, swamp:** Fabulous 4.0 ms of fog GPU. This led to the floor-level bench scene and to High using Fancy.
- **Rain, plains:** before 0.4.9, some frames waited 10-30 ms for the quads' thread, which the busy pack starved.
  After the bounded wait, the wait peaks at about 2 ms.
- **Burning mobs, beside a pen of zombies:** Point Lights went from about 0.18 to 1.05 ms of GPU, half the frame's GPU.
  This is parked until players report it.
- **Waterfall foam, beside a large waterfall** (dev client, Fabric 0.4.9, 120 fps limit; 60 seconds before and after
  the foam's rotation was worked out once a tick): the rotation went from 6.1% of the render thread to 0.4%, and the
  foam's whole share from about 19% to 13%; the rest is writing its vertices. Both held the 120 fps limit. Not the same
  amount of foam in each, so the figures are close, not exact.
- **Waterfall foam in ATM10** (0.4.9 with the foam's rotation once a tick, 120 fps limit, block effect range 64):
  foam took 3.7% of the render thread (its rotation 0.4%) and the mist puffs 1.8%; the frame was held by the pack's
  other mods and its own server, at 95 fps.
- **The first recording after the client starts:** Java Flight Recorder's first start slowed the game for about 8
  seconds, with frames up to a second. Since 0.4.9 the first recording waits 10 seconds longer, with a throwaway
  recording running.

## Results, 2026-11-07: firefly bushes (`firefly-bushes.json`)

Firefly bushes give the mod's fireflies in place of the game's: they wink, with a halo and a light, and their bodies
stay seen between flashes. The game still says when a bush makes one. The scene is `fireflies.json`'s stage with a row
of bushes every fourth row, 637 bushes and no poppies, at night. OpenGL, Fabric, the machine above; commit `6d2556f9`
with the change uncommitted. Two repeats each, A B C then C B A.

| Run | Frame GPU ms | Frame CPU ms | Point Lights GPU/CPU ms |
|---|---|---|---|
| mod's fireflies | 1.531 (1.507-1.555) | 0.556 | 0.782 / 0.026 |
| mod's fireflies, no lights | 0.733 (0.729-0.737) | 0.508 | 0 |
| game's fireflies (`enableFireflies` off) | 0.734 (0.732-0.735) | 0.475 | 0.008 / 0.009 |

The fireflies themselves cost nothing measurable against the game's: without lights the frame is the same. All of the
difference is the lights, 0.78 ms, more than the poppy field's 0.49 ms (`fireflies.json`, 2026-11-04): the bushes make
more fireflies near the camera, and the lights are capped at 64 drawn, so this is close to their worst. A natural patch
is a handful of bushes, not 637. Lowering the cap or skipping lights close to the camera remain the places to save,
as for the poppies. `enableLight` turns them off, and the Low performance preset already does.

## Results, 2026-11-07: dust devils (`dust-devils.json`)

Dust devils, the first world actors: puffs of dust whirled up a funnel, a skirt at the foot, debris, and a gust of the
game's sand wind every couple of seconds. Summoned with `/dsactor` on a flat platform of sand over a desert, at night so
none start on their own, facing downwind so they travel away from the camera and stay in view (a first pass facing
south lost them off the side of the frame, and with them their drawing). OpenGL, Fabric, the machine above; commit
`97b2504f`. Two repeats each, A B C then C B A. A summoned one has a random size and path, so the spreads are wide.

| Run | Frame GPU ms | Frame CPU ms | World Actors ms a tick | Sounds started a second |
|---|---|---|---|---|
| 4 dust devils | 0.445 (0.440-0.449) | 0.395 | 0.061 | 2.4 |
| 12 dust devils | 0.635 (0.625-0.645) | 0.585 | 0.092 | 6.3 |
| none (`enableDustDevils` off) | 0.384 (0.382-0.385) | 0.249 | 0.005 | 0.5 |

Each dust devil in view costs about 0.02 ms of GPU and 0.03 ms of CPU a frame (its particles, a few hundred puffs, drawn
soft), and about 0.007 ms of tick. Four, more than are ever likely in view at once naturally, add 0.06 ms of GPU and 0.15
ms of CPU a frame. Their gusts went through enhanced sound processing for about 0.6 ms a second with four and 1.6 with
twelve. Nothing here calls for a cut; the game's Particles option thins them (Decreased) or turns them off (Minimal).

## Results, 2026-11-07: waterspouts (`waterspouts.json`)

Waterspouts: a funnel of cloud from the sea to the clouds (about 130 blocks, ten puffs a tick through it), a ring of
spray and splashes at the foot, and a rush of water every few seconds. Summoned with `/dsactor` from a block of stone at
sea level in a deep ocean, by day, facing downwind and a little up. All summoned ones start at the same spot, so six
stand together, overlapping close to the camera: a worst case for overdraw. OpenGL, Fabric, the machine above; commit
`34f50a15` with the waterspouts uncommitted. Two repeats each, A B C then C B A.

| Run | Frame GPU ms | Frame CPU ms | World Actors ms a tick | Sounds started a second |
|---|---|---|---|---|
| 2 waterspouts | 0.847 (0.825-0.869) | 0.499 | 0.039 | 0.6 |
| 6 waterspouts | 0.976 (0.962-0.990) | 0.499 | 0.057 | 1.4 |
| none (`enableWaterspouts` off) | 0.758 (0.751-0.765) | 0.404 | 0.005 | 0 |

A waterspout costs about 0.04 ms of GPU a frame and well under 0.1 ms of CPU (the CPU frame is the same with two and
six, so the difference is mostly noise around 0.1 ms), and 0.01 ms of tick, about what a dust devil costs: more puffs,
but most of them far off and small on the screen. Two, as a storm might show, add 0.09 ms of GPU. Their rush of water
plays long clips, which enhanced sound processing keeps updating: 1.4 ms a second with two, 2.6 with six. Nothing here
calls for a cut.

The first runs found two things: the clip carried only 22 blocks, so a waterspout drifting off past that was silent
(its factory's volume is now 2.2, heard out to about 48 blocks), and the bench timed out arriving over deep ocean, as
the player sinks there (it now allows a few blocks up or down, `ScenarioRunner.ARRIVE_DRIFT`).

## Results, 2026-11-07: snowspouts (`snowspouts.json`)

Snowspouts: a dust devil of powder snow (`GroundVortex`, as dust devils now are), with the game's snowflakes whirling
in it. Summoned with `/dsactor` on a platform of snow over snowy plains, at night, facing downwind, as in
`dust-devils.json`. An aurora was up and the player's breath showed, in every run alike. OpenGL, Fabric, the machine
above; commit `91057c06` with the snowspouts uncommitted. Two repeats each, A B C then C B A.

| Run | Frame GPU ms | Frame CPU ms | World Actors ms a tick | Sounds started a second |
|---|---|---|---|---|
| 4 snowspouts | 0.683 (0.640-0.727) | 0.400 | 0.059 | 1.6 |
| 12 snowspouts | 0.778 (0.760-0.796) | 0.585 | 0.111 | 5.2 |
| none (`enableSnowspouts` off) | 0.612 (0.607-0.617) | 0.306 | 0.005 | 0 |

A snowspout costs what a dust devil does: about 0.015 ms of GPU and 0.025 ms of CPU a frame, and 0.009 ms of tick.
The snowflakes add little. Nothing here calls for a cut.

## Results, 2026-11-08: firespouts (`firespouts.json`)

Firespouts: big flame tongues whirled up a funnel 10 to 22 blocks tall, about 7 of them lighting what is around, with
smoke, sparks and lava drops. Summoned with `/dsactor` from the middle of a walled lava lake built at height 90, at
night, facing downwind and a little up: the two over a desert, the six over plains, as one can live 90 seconds and six
left over spoiled the next run's two in a first try. The six aren't set against an off run of their own, and two of
them started close to the camera, so their range is wide. OpenGL, Fabric, the machine above; commit `aa52627e` with the
firespouts uncommitted. Two repeats each, A B C then C B A.

| Run | Frame GPU ms | Frame CPU ms | Point Lights GPU ms | World Actors ms a tick |
|---|---|---|---|---|
| 2 firespouts | 0.546 (0.523-0.570) | 0.490 | 0.065 | 0.030 |
| 6 firespouts | 0.903 (0.805-1.002) | 0.603 | 0.232 | 0.063 |
| none (`enableFirespouts` off) | 0.474 (0.468-0.479) | 0.411 | 0.054 | 0.006 |

A firespout costs about 0.04 ms of GPU and 0.04 ms of CPU a frame, and 0.01 ms of tick, at a fair distance: twice a
dust devil, for flames many times a dust puff's size. Close to the camera its flames and lights fill more of the screen:
with six, two of them near, about 0.07 ms of GPU each, a third or more of it its light. The lake's popping lava starts about 15 sounds a second in every run; the firespouts' roar adds little.
Nothing here calls for a cut.

## Results, 2026-11-08: wisps (`wisps.json`)

Wisps: one to four small lights each, a halo and a core, shedding motes, each casting a faint light of 4 blocks (the
fireflies' light option, on in every run). Summoned with `/dsactor` 16 blocks ahead, at night, over a walled sheet of
water built at height 130: the two over plains, the six over savanna, as one can live three minutes. A first try in
real swamps put the player on the canopy, with the leaves hiding most of the lights. The six aren't set against an off
run of their own. OpenGL, Fabric, the machine above; commit `542b52a8` with the wisps uncommitted. Two repeats each,
A B C then C B A.

| Run | Frame GPU ms | Point Lights GPU ms | World Actors ms a tick |
|---|---|---|---|
| 2 wisps | 0.790 (0.664-0.917) | 0.023 | 0.022 |
| 6 wisps | 0.767 (0.763-0.771) | 0.045 | 0.020 |
| none (`enableWisps` off) | 0.633 (0.624-0.643) | 0 | 0.007 |

The first two-wisp run read high (0.917), as a session's first run does; its twin, 0.664, is 0.03 ms over the off
runs. Six over savanna came to 0.13 ms more than the off runs over plains. So a wisp costs about 0.015-0.02 ms of GPU a
frame, its lights a third of it to a half, and well under 0.01 ms of tick. The CPU frame isn't in the table: every
recording, the off runs too, had a frame of half a second to a second and a CPU mean from 0.4 to 2 ms, with nothing to
tie it to the wisps. Nothing here calls for a cut.

## Results, 2026-11-17: particles and the realistic aurora in recordings

5.3.0, NeoForge, OpenGL, 1920x1080. First recordings with `dsurround.Particles` (each kind of particle's CPU time,
the mod's apart from all others), the particle layer timers (`Particles: Mist` and the others) and
`dsurround.RealisticAurora` (see `AGENTS.md`, Profiling). Results: `neoforge/run-bench/bench-results/`
`aurora-20261117-151528`, `fireflies-20261117-153001`, `burning-lights-20261117-153908`, `shore-20261117-154613`
and `waterfall-mist-20261117-155417` (a scenario of `performance-rest.json`'s waterfall runs only).

**Particles**, first repeat of each run. Tick ms is a particle tick's (20 a second), extract ms a frame's (writing the
quads of those in view); each particle is timed, two clock reads each, so they read a little dearer than they are:

| Scene | Kind | Alive | Tick ms | Drawn | Extract ms | Layer GPU ms |
|---|---|---:|---:|---:|---:|---:|
| waterfall | WaterfallMist | 495 | 0.137 | 494 | 0.059 | 0.133 |
| waterfall | WaterFoam | 443 | 0.220 | 442 | 0.043 | in vanilla's |
| waterfall | others (vanilla) | 609 | 0.689 | 581 | 0.115 | - |
| shore, storm | ShoreFoam | 2,099 | 0.517 | 680 | 0.114 | in vanilla's |
| shore, storm | WaterRippleParticle | 2,827 | 0.252 | 1,192 | 0.127 | in vanilla's |
| shore, storm | others | 858 | 0.565 | 285 | 0.062 | - |
| fireflies | FireflyParticle | 486 | 0.195 | 192 | 0.041 | 0.005 |
| burning mobs | FlameTongue | 126 | 0.011 | 42 | 0.010 | 0.004 |

- Waterfall mist is the one whose drawing costs: 0.133 ms GPU for 494 puffs (soft, large and overlapping), against
  0.06 ms extracting them a frame. Its tick is cheap. If mist becomes a system of its own, as
  `effects/particles/package-info.java` weighs, its GPU time is what to compare.
- A storm at the shore has the most particles of ours: 4,900 foam and ripples, 0.77 ms of ticks a tick and 0.24 ms of
  extraction a frame, more than vanilla's particles there. Foam ticks at 0.25 us each, ripples at 0.09.
- Fireflies and flames cost little. A firefly's tick (0.4 us) is its flight; flames tick at 0.09 us each.

**Realistic aurora** (`aurora.json`, its first repeat): the bench leaves the night as it is (a quiet night in growth, one
arc), and the scene looks high enough that the whole screen is marched. Fancy: 0.321 ms GPU for 2.07 Mpx marched,
0.15 ns a pixel. Fast: 0.165 ms for 0.52 Mpx, 0.32 ns a pixel (two field samples a step, and the composite).

## Results, 2026-11-18: NeoForge chain (5.3.0)

5.3.0 on NeoForge 26.3.0.101, OpenGL, the machine above (Minecraft 26.3); commit `34b88f3e` on `OreCruncher/26.3-5.3.0`
with `frost.json`, `apparitions.json` and `crowd.json` uncommitted. 1920x1080, Fancy, render distance 16, vsync off,
limit 260. Two repeats each, A B C then C B A. One chain of eleven scenarios, unattended, 75 minutes: the three new
scenes, then the 5.2.0 scenes measured only on Fabric so far. Waterspouts timed out arriving over the deep ocean once
(`01-spouts-2: arrive`) and passed run again alone; its numbers are from that run. Results in
`neoforge/run-bench/bench-results/<scenario>-20261118-<time>`.

### Window frost (`frost.json`)

An open-topped room of glass over snowy plains at noon, the camera inside, frost held at 100% (`/dsweather frost`):
every pane frosted, close to the camera, about its worst.

| Run | Frame GPU ms | Frame CPU ms | Window Frost GPU/CPU ms | Window Frost Handler ms a tick |
|---|---|---|---|---|
| frost 100% | 0.677 (0.664-0.690) | 0.454 | 0.089 / 0.038 | 0.026 |
| frost off (`enableWindowFrost`) | 0.606 (0.599-0.613) | 0.402 | - | 0.002 |

Frost costs 0.07 ms of frame GPU and 0.05 ms of CPU a frame with the room frosted all round. Nothing to cut.

### Apparitions (`apparitions.json`)

A sheet of grass at night, high over plains (one apparition) and over savanna (three, apart from the first one's
leftovers). The three aren't set against an off run of their own.

| Run | Frame GPU ms | Frame CPU ms | World Actors ms a tick |
|---|---|---|---|
| 1 apparition (plains) | 0.546 (0.544-0.549) | 0.357 | 0.038 |
| none (plains; `enableApparitions` off) | 0.537 (0.531-0.543) | 0.327 | 0.009 |
| 3 apparitions (savanna) | 0.889 (0.888-0.889) | 0.436 | 0.018 |

One apparition costs nothing measurable in the frame's GPU (0.01 ms, within the noise), 0.03 ms of CPU a frame and
0.03 ms of tick, its route finding included. The three over savanna say little: the stage and view differ, so most of
the 0.889 is the place. Apparitions have no render timer of their own, and the scene needs an off run over savanna
before the three can be judged.

### Crowd (`crowd.json`)

48 cows, sheep and pigs wandering a fenced pen of snow over snowy plains at noon, looking down on them a little.
Wandering mobs make the repeats differ more than usual.

| Run | Frame GPU ms | Frame CPU ms | EntityEffect Handler ms a tick | Particles: Mist GPU ms |
|---|---|---|---|---|
| default | 0.920 (0.884-0.956) | 0.893 | 0.076 | 0.018 |
| no footprints (`enableFootprints`) | 0.901 (0.885-0.916) | 0.832 | 0.056 | 0.016 |
| no breath (`enableBreathEffect`) | 0.897 (0.878-0.917) | 0.893 | 0.044 | 0 |

Both are within the frame's noise. Footprints take about 0.02 ms of the handler a tick (and perhaps 0.06 ms of CPU a
frame, inside the spread), breath 0.03 ms a tick and 0.02 ms of GPU for its puffs. Nothing to cut.

### World actors

Summoned with `/dsactor` as before (the Fabric sections of 2026-11-07 and 11-08). Particles: Mist is the soft
particles' layer timer, new since those runs: the whirls' puffs are drawn there.

| Run | Frame GPU ms | Off run | Difference | Layer GPU ms | World Actors ms a tick | Fabric difference (11-07/08) |
|---|---|---|---|---|---|---|
| 4 dust devils | 0.728 (0.701-0.755) | 0.599 | +0.13 | Mist 0.042 | 0.022 | +0.06 |
| 12 dust devils | 0.988 (0.984-0.992) | 0.599 | +0.39 | Mist 0.315 | 0.052 | +0.25 |
| 2 waterspouts | 1.071 (0.970-1.172) | 0.745 | +0.33 | Mist 0.161 | 0.040 | +0.09 |
| 6 waterspouts | 1.274 (1.015-1.534) | 0.745 | +0.53 | Mist 0.376 | 0.043 | +0.22 |
| 4 snowspouts | 0.876 (0.840-0.912) | 0.657 | +0.22 | Mist 0.126 (off 0.013, breath) | 0.048 | +0.07 |
| 12 snowspouts | 1.267 (1.235-1.299) | 0.657 | +0.61 | Mist 0.402 | 0.052 | +0.17 |
| 2 firespouts | 0.676 (0.628-0.724) | 0.638 | +0.04 | Flames 0.030, Mist 0.021, Point Lights 0.066 (off 0.053) | 0.034 | +0.07 |
| 6 firespouts (plains, no off run) | 0.929 (0.918-0.940) | - | - | Flames 0.125, Mist 0.075, Point Lights 0.128 | 0.052 | (0.903) |
| 2 wisps | 1.170 (1.016-1.324) | 1.097 | within noise | Point Lights 0.019 | 0.029 | +0.03 |
| 6 wisps (no off run) | 0.794 (0.791-0.796) | - | - | Point Lights 0.028 | 0.031 | - |

- Firespouts and wisps cost what they did on Fabric. The first two-wisp run read high again, as a session's first
  run does. In one six-firespout repeat a firespout started on the camera, but the two repeats still agree.
- The whirls (dust devils, waterspouts, snowspouts) read two to four times the Fabric figures, all of it in their
  puffs' drawing (the Mist layer), while their ticks are as before. Dust devils run again on Fabric the same afternoon,
  on this build (`fabric/run-bench/bench-results/dust-devils-20261118-125618`), gave +0.001 ms for four (Mist 0.005:
  they drifted out of view) and Mist 0.200 for twelve, against NeoForge's 0.042 and 0.315. A summoned whirl's size
  and path are random, and how much of the screen its puffs cover sets its cost: in a six-waterspout run one stood close in
  front of the camera (screenshot `02-spouts-6.png`), and both waterspout labels' repeats are far apart. So these runs can't tell a
  platform or build difference from the luck of the draw. What they show is the range: a whirl that comes near costs
  0.1-0.2 ms of GPU, one far off 0.01-0.03.
- Since these runs `/dsactor` takes a seed (`dsactor dust_devil 3`), and the actor scenes give each summons a fixed
  one, so every run summons the same sizes and paths. Rerun them before comparing actors across platforms or builds.

### Firefly bushes (`firefly-bushes.json`)

| Run | Frame GPU ms | Frame CPU ms | Point Lights GPU/CPU ms |
|---|---|---|---|
| mod's fireflies | 0.981 (0.977-0.985) | 0.514 | 0.232 / 0.033 |
| mod's fireflies, no lights | 0.857 (0.853-0.861) | 0.490 | 0 |
| game's fireflies (`enableFireflies` off) | 0.988 (0.982-0.993) | 0.463 | 0.014 / 0.010 |

The lights are 0.23 ms, a third of Fabric's 0.78 (2026-11-07), as `9cfff1da` (point lights drawn in one pass) said they
would be. The mod's fireflies with their lights now cost what the game's do. Without lights they read 0.13 ms cheaper
than the game's, where on Fabric the two were the same.

### Dynamic clouds (`clouds.json`)

| Run | Frame GPU ms | Clouds GPU ms | Cloud Handler ms a tick |
|---|---|---|---|
| fair, dynamic | 0.679 (0.664-0.694) | 0.037 | 0.233 |
| fair, vanilla | 0.637 (0.634-0.639) | - | 0.001 |
| overcast, dynamic | 0.992 (0.978-1.006) | 0.136 | 0.298 |
| overcast, vanilla | 0.851 (0.838-0.865) | - | 0.002 |
| towers, dynamic | 0.927 (0.918-0.935) | 0.101 | 0.281 |
| towers, vanilla | 0.849 (0.845-0.852) | - | 0.002 |

As on Fabric: at most 0.14 ms of GPU over vanilla's clouds, and the field 0.23-0.30 ms a tick (the cheaper field of
2026-11-09).

### Ground fog (`swamp-fog.json`)

| Run | Frame GPU ms | Ground Fog GPU | March | Smooth | Composite |
|---|---|---|---|---|---|
| off | 0.781 (0.775-0.787) | - | - | - | - |
| Fast | 0.983 (0.981-0.985) | 0.198 | 0.105 | 0.011 | 0.052 |
| Fancy | 1.165 (1.156-1.174) | 0.368 | 0.265 | 0.021 | 0.053 |
| Fabulous | 2.051 (2.044-2.059) | 1.231 | 1.049 | 0.078 | 0.067 |

The same as Fabric after the march's fewer reads (2026-11-09): 0.20, 0.36 and 1.20 ms there. The fog's CPU is 0.03 ms
a frame; Ground Fog Handler 0.04 ms a tick.

## Results, 2026-11-19: rainbow (`rainbow.json`)

5.3.0 before commit, NeoForge, OpenGL, 1920x1080, two repeats. A beach at time 11500 (the sun 20 degrees up in the
west), facing the bow in the east, held at full strength with `/dsweather rainbow 100` (with the secondary bow) and
`100 primary`, against Rainbows off. Recorded before the patches were softened (a shader constant change, not a cost
change).

| Run | Frame GPU ms | Rainbow GPU / CPU ms |
|---|---|---|
| both bows | 0.555 | 0.026 / 0.007 |
| primary only | 0.556 | 0.026 / 0.007 |
| off | 0.526 | - |

The pass costs the same with or without the secondary bow: a pixel reads both rows of the color table either way, and
the ones further than 56 degrees from the point opposite the sun stop after one dot product. About the classic
aurora's cost; it draws only with a low sun as rain clears, and is skipped entirely otherwise.

**Rainbow style Blocky (same day, Fabric, a look check):** one repeat of 3-second recordings in three views (the
scene above, looking up at the top of the bow, and at sunset, time 12300): Rainbow GPU 0.035-0.046 ms Blocky against
0.027-0.034 Realistic. A little more (the grid and the stripes' lookup), still small. `rainbow.json` now has a Blocky
run for the full measure.

## Results, 2026-11-19: Fabric chain (5.3.0)

5.3.0 on Fabric, OpenGL, the machine above (Minecraft 26.3), commit `c2276834` on `OreCruncher/26.3-5.3.0` (the
aurora's feathery rays, curvier arcs and near nights), clean tree. 1920x1080, Fancy, render distance 16, vsync off,
limit 260. Two repeats each, A B C then C B A. Every scenario but `sound.json`, `compat.json`, `item-dump.json` and
`gc.json`: 21 in one unattended chain, 3 hours 10 minutes, all finished, every screenshot where its scene means it to be.
Results in `fabric/run-bench/bench-results/<scenario>-20261119-<time>`. Frame GPU ms is the mean of the two repeats,
lowest and highest in brackets.

The manifests list every scene's `gamerule ... false` and `time set` as failed commands: 26.3 answers "is already set
to" when nothing changes, which the runner didn't take for "nothing to change" (fixed since). Harmless, and in
yesterday's NeoForge chain too.

| Scenario | Scene | Run | fps | Frame GPU ms | Frame CPU ms |
|---|---|---|---:|---|---:|
| `apparitions` | apparitions | apparitions-1 | 1230 | 0.452 (0.423-0.481) | 0.518 |
| `apparitions` | apparitions | apparitions-off | 1280 | 0.435 (0.419-0.452) | 0.491 |
| `apparitions` | apparitions-many | apparitions-3 | 831 | 0.870 (0.869-0.871) | 0.474 |
| `aurora` | aurora | realistic-fancy | 1504 | 0.363 (0.354-0.372) | 0.161 |
| `aurora` | aurora | realistic-fast | 1715 | 0.277 (0.276-0.277) | 0.194 |
| `aurora` | aurora | classic-default | 1526 | 0.279 (0.277-0.281) | 0.415 |
| `aurora` | aurora | classic-bands1 | 1529 | 0.273 (0.265-0.281) | 0.364 |
| `aurora` | aurora | aurora-off | 1690 | 0.242 (0.239-0.246) | 0.208 |
| `boats` | boats | wake | 742 | 0.925 (0.922-0.928) | 0.708 |
| `boats` | boats | wake-nofoam | 762 | 0.923 (0.920-0.926) | 0.667 |
| `boats` | boats | off | 772 | 0.913 (0.913-0.913) | 0.649 |
| `burning-lights` | crowd | burning-default | 938 | 0.669 (0.667-0.670) | 0.607 |
| `burning-lights` | crowd | burning-nolights | 1028 | 0.624 (0.622-0.626) | 0.548 |
| `burning-lights` | crowd | burning-noflames | 1074 | 0.611 (0.610-0.612) | 0.508 |
| `clouds` | fair | fair-dynamic | 1109 | 0.584 (0.582-0.586) | 0.477 |
| `clouds` | fair | fair-vanilla | 1126 | 0.580 (0.580-0.580) | 0.457 |
| `clouds` | overcast | overcast-dynamic | 834 | 0.722 (0.715-0.730) | 0.667 |
| `clouds` | overcast | overcast-vanilla | 888 | 0.677 (0.667-0.687) | 0.629 |
| `clouds` | towers | towers-dynamic | 847 | 0.708 (0.698-0.717) | 0.665 |
| `clouds` | towers | towers-vanilla | 904 | 0.664 (0.658-0.670) | 0.628 |
| `crowd` | pen | crowd-default | 878 | 0.739 (0.739-0.739) | 0.847 |
| `crowd` | pen | crowd-noprints | 924 | 0.719 (0.703-0.735) | 0.758 |
| `crowd` | pen | crowd-nobreath | 886 | 0.730 (0.726-0.735) | 0.843 |
| `dust-devils` | devils | devils-4 | 916 | 0.630 (0.619-0.641) | 0.589 |
| `dust-devils` | devils | devils-off | 1320 | 0.459 (0.455-0.462) | 0.371 |
| `dust-devils` | many | devils-12 | 583 | 0.923 (0.918-0.928) | 0.770 |
| `dust-low` | dust | default | 662 | 1.163 (1.100-1.225) | 0.476 |
| `dust-low` | dust | low | 958 | 0.759 (0.733-0.785) | 0.408 |
| `fireflies` | field | fireflies-default | 704 | 1.079 (1.075-1.083) | 0.470 |
| `fireflies` | field | fireflies-nolights | 828 | 0.889 (0.887-0.892) | 0.452 |
| `fireflies` | field | fireflies-noglow | 710 | 1.080 (1.076-1.084) | 0.457 |
| `fireflies` | field | fireflies-off | 832 | 0.891 (0.887-0.896) | 0.423 |
| `firefly-bushes` | bushes | bushes-mod | 753 | 0.962 (0.958-0.965) | 0.502 |
| `firefly-bushes` | bushes | bushes-nolights | 882 | 0.741 (0.741-0.741) | 0.515 |
| `firefly-bushes` | bushes | bushes-vanilla | 872 | 0.742 (0.742-0.743) | 0.463 |
| `firespouts` | firespouts | firespouts-2 | 1122 | 0.498 (0.487-0.510) | 0.466 |
| `firespouts` | firespouts | firespouts-off | 1383 | 0.401 (0.398-0.404) | 0.417 |
| `firespouts` | firespouts-plains | firespouts-6 | 815 | 0.721 (0.712-0.730) | 0.578 |
| `frost` | frost | frost-100 | 1057 | 0.634 (0.630-0.638) | 0.445 |
| `frost` | frost | frost-off | 1220 | 0.519 (0.516-0.522) | 0.404 |
| `lightning` | thunderstorm | lightning-on | 816 | 0.757 (0.756-0.758) | 0.681 |
| `lightning` | thunderstorm | lightning-off | 824 | 0.752 (0.747-0.757) | 0.675 |
| `lightning` | thunderstorm | noclouds-lightning-on | 866 | 0.716 (0.711-0.722) | 0.643 |
| `lightning` | thunderstorm | noclouds-lightning-off | 876 | 0.710 (0.708-0.712) | 0.628 |
| `performance-rest` | waterfall | waterfall-default | 935 | 0.607 (0.589-0.625) | 0.494 |
| `performance-rest` | waterfall | waterfall-range32 | 938 | 0.608 (0.595-0.621) | 0.493 |
| `performance-rest` | waterfall | waterfall-range64 | 928 | 0.611 (0.606-0.616) | 0.491 |
| `performance-rest` | waterfall | waterfall-nolights | 952 | 0.593 (0.586-0.600) | 0.482 |
| `performance-rest` | waterfall | waterfall-nomist | 1174 | 0.463 (0.457-0.468) | 0.411 |
| `performance-rest` | crowd | crowd-range16 | 1060 | 0.605 (0.603-0.607) | 0.597 |
| `performance-rest` | crowd | crowd-range32 | 1028 | 0.607 (0.604-0.609) | 0.636 |
| `performance-rest` | crowd | crowd-range48 | 1058 | 0.615 (0.608-0.621) | 0.603 |
| `performance-rest` | dust | dust-default | 721 | 1.040 (0.914-1.167) | 0.484 |
| `performance-rest` | dust | dust-range20 | 717 | 1.055 (1.053-1.058) | 0.472 |
| `precipitation` | rain | rain-low | 954 | 0.676 (0.671-0.681) | 0.711 |
| `precipitation` | rain | rain-medium | 922 | 0.690 (0.688-0.692) | 0.766 |
| `precipitation` | rain | rain-high | 877 | 0.720 (0.718-0.723) | 0.879 |
| `precipitation` | snow | snow-low | 883 | 0.762 (0.761-0.763) | 0.589 |
| `precipitation` | snow | snow-medium | 872 | 0.774 (0.774-0.775) | 0.622 |
| `precipitation` | snow | snow-high | 794 | 0.804 (0.802-0.805) | 0.917 |
| `rainbow` | both | rainbow-both | 1152 | 0.546 (0.544-0.548) | 0.448 |
| `rainbow` | both | rainbow-off | 1186 | 0.516 (0.515-0.517) | 0.427 |
| `rainbow` | primary | rainbow-primary | 1176 | 0.545 (0.543-0.547) | 0.429 |
| `shore` | shore-calm | calm-waves | 792 | 0.897 (0.897-0.898) | 0.608 |
| `shore` | shore-calm | calm-off | 804 | 0.901 (0.897-0.906) | 0.587 |
| `shore` | shore-storm | storm-waves | 564 | 1.107 (1.095-1.120) | 0.907 |
| `shore` | shore-storm | storm-off | 669 | 0.996 (0.994-0.999) | 0.810 |
| `snowspouts` | snowspouts | snowspouts-4 | 1059 | 0.593 (0.582-0.604) | 0.458 |
| `snowspouts` | snowspouts | snowspouts-off | 1122 | 0.587 (0.586-0.587) | 0.403 |
| `snowspouts` | snowspouts-many | snowspouts-12 | 924 | 0.671 (0.662-0.679) | 0.529 |
| `swamp-fog` | swamp | off | 888 | 0.804 (0.800-0.809) | 0.465 |
| `swamp-fog` | swamp | fast | 756 | 0.994 (0.990-0.998) | 0.489 |
| `swamp-fog` | swamp | fancy | 657 | 1.197 (1.183-1.211) | 0.489 |
| `swamp-fog` | swamp | fabulous | 396 | 2.168 (2.157-2.179) | 0.544 |
| `waterspouts` | spouts | spouts-2 | 868 | 0.780 (0.753-0.806) | 0.482 |
| `waterspouts` | spouts | spouts-off | 942 | 0.734 (0.733-0.734) | 0.443 |
| `waterspouts` | spouts-many | spouts-6 | 786 | 0.891 (0.889-0.892) | 0.514 |
| `wisps` | wisps-marsh | wisps-2 | 878 | 0.807 (0.806-0.808) | 0.482 |
| `wisps` | wisps-marsh | wisps-off | 881 | 0.808 (0.807-0.808) | 0.462 |
| `wisps` | wisps-marsh-many | wisps-6 | 901 | 0.784 (0.783-0.784) | 0.451 |

- The realistic aurora after this week's look changes (a hair strand and a sway sample more a step): Aurora (realistic)
  0.232 ms GPU Fancy, 0.110 Fast, against 0.224 / 0.119 on 2026-11-04 (NeoForge; the bench's night differs from run
  to run). The two extra noise samples cost nothing measurable.
- Dust's default runs are the widest apart again (1.100-1.225 and 0.914-1.167), as in earlier sessions.

## Results, 2026-11-21: cinematic aurora (`aurora-cinematic.json`)

The cinematic aurora (an experiment, uncommitted, not in any release), measured for the first time: the realistic
style's scene from `aurora.json` (up above the ice spikes, time 18000, facing north 35 degrees up) and one looking
nearly straight up. NeoForge, OpenGL, 1920x1080, RX 7600. Two repeats a label for the full runs; the experiments are
one 20-second run each (`cinematic-fancy` only), against a baseline run the same way (10.9 ms, as the full runs).

| Run | Frame GPU ms | Aurora GPU ms |
|---|---|---|
| realistic, Fancy | 0.388 | 0.228 |
| cinematic, Fancy | 11.515 | 11.550 |
| cinematic, Fast | 3.151 | 2.883 |
| cinematic, Fancy, overhead | 11.047 | 11.073 |
| cinematic, Fancy, curls off (a build with no curls) | 10.772 | 10.806 |
| cinematic, Fast, curls off | 2.825 | 2.573 |
| auroras off | 0.248 | - |

- Fifty times the realistic aurora. Curls (a twist of the layer, steps near one cut into up to 24 pieces) add about
  0.75 ms of it; the rest was there in the parked version, never measured before.
- Where the time goes (single runs, each change alone, then undone): steps that go through only a ribbon's halo (six
  times as wide as its sheet, its light 0.008 of the sheet's) ran the full lighting, rays, patches and curl and all:
  without them 4.9 ms. Half the steps (10, not 20) with that: 2.8 ms, but the ripples the 20 steps were set to stop
  came back on dim curtains.
- Kept: the halo alone lit plainly (`halo_light`: its height and color, no noise), in steps and in pieces of steps
  that hold no sheet: **5.9 ms**. Steps stay at 20. The screenshots show the same aurora.
- Still about twenty-five times the realistic one at Fancy (whose Fast is 0.11 ms). What is left is the 20 steps a
  ribbon, each working out the sheet and the halo with the error function, for up to four ribbons, at every pixel, and
  the full lighting where there is sheet.
- Then the rays' blur measured, not worked out (how fast the line of sight runs along the ribbon and across its sheet,
  from the layer looked up a little further along it): fine arcs in curls seen from the ground were gone, for **6.1 ms**
  (one run; about 0.2 more).
- Then three cuts, each timed alone in one run: steps that stay on one side of a ribbon, past four of its halo's
  widths, passed over, and a curl's twist skipped where it has faded (q > 16): -0.4 ms. The halo lit once a step
  (plainly) where no curl is near, the pieces looking only at the sheet: -0.35 ms. Kept both. Tried and dropped:
  pieces only as many as the step rises in 2 km (-0.1 ms). What the time is in, found by taking parts out: the 4
  pieces of each lit step about 3 ms of it (with SUBSTEPS 1, 2.6 ms in all; curl pieces cut from 24 to 4 changed
  nothing in this scene), the full lighting about 1.3 ms (the halo's plain light in its place).
- The full scenario again with all of it:

| Run | Frame GPU ms | Aurora GPU ms |
|---|---|---|
| realistic, Fancy | 0.376 | 0.229 |
| cinematic, Fancy | 5.761 | 5.669 |
| cinematic, Fast | 1.688 | 1.483 |
| cinematic, Fancy, overhead | 6.166 | 6.082 |
| auroras off | 0.198 | - |

  Half of the first full run's, Fancy and Fast. Fancy still twenty-five times the realistic one; Fast (half the size
  each way) about six times.

## Results, 2026-11-21: rain and snow made on the GPU (`gpu-drops.json`)

A spike, uncommitted: with `weatherOptions.precipitation.gpuDrops` on, the rain and snow are no longer written as quads
by the CPU each frame. The drops packed once a tick (`PackedDrops`, padded to five texels of four floats) go into a
texel buffer when they change, and the vertex shader (`precipitation_gpu.vsh`) makes each drop's quad from its record,
as vanilla's clouds read their faces. Dust, snow flecks, window streaks and damp spots are still built on the CPU.
`precipitation.json`'s scenes, NeoForge, OpenGL, 1920x1080, RX 7600, two repeats a label. The screenshots show the
same rain and snow both ways.

| Run | fps | Frame GPU ms | Frame CPU ms | Precipitation CPU ms | Waiting for Quads ms | Drops GPU ms |
|---|---|---|---|---|---|---|
| rain, Medium, CPU | 1337 | 0.405 | 0.455 | 0.181 | 0.115 | 0.013 |
| rain, Medium, GPU | 1374 | 0.397 | 0.323 | 0.040 | 0.003 | 0.011 |
| rain, High, CPU | 820 | 0.621 | 1.035 | 0.744 | 0.594 | 0.049 |
| rain, High, GPU | 1214 | 0.470 | 0.489 | 0.174 | 0.079 | 0.026 |
| snow, High, CPU | 780 | 0.827 | 0.958 | 0.456 | 0.338 | 0.023 |
| snow, High, GPU | 829 | 0.805 | 0.538 | 0.050 | 0.002 | 0.015 |

- The wait for the quads is nearly gone (rain High 0.594 to 0.079 ms; what is left is the flecks, streaks and spots
  still built on the CPU), and the frame's CPU time halves at High. The quads' thread no longer builds the drops at all.
- The GPU's own time for the drops fell too (rain High 0.049 to 0.026 ms): the vertex buffer uploaded each frame, four
  vertices a drop, became an upload of the records once a tick.
- Known limit: a texel buffer is only guaranteed 65,536 texels. Range 20 holds up to about 61,000; range 32 about
  157,000. Desktop GPUs allow far more; not checked on Intel.

The same on Vulkan (AMD driver 26.11.2, `-PgraphicsBackend=vulkan`, `earlyWindowControl = false` for the run): it draws
the same, with no errors, and gains the same way.

| Run | fps | Frame GPU ms | Frame CPU ms | Precipitation CPU ms | Waiting for Quads ms | Drops GPU ms |
|---|---|---|---|---|---|---|
| rain, Medium, CPU | 888 | 0.649 | 0.498 | 0.112 | 0.026 | 0.046 |
| rain, Medium, GPU | 979 | 0.589 | 0.415 | 0.070 | 0.005 | 0.034 |
| rain, High, CPU | 660 | 0.866 | 0.847 | 0.453 | 0.326 | 0.108 |
| rain, High, GPU | 908 | 0.652 | 0.490 | 0.102 | 0.008 | 0.064 |
| snow, High, CPU | 586 | 1.050 | 0.832 | 0.202 | 0.104 | 0.075 |
| snow, High, GPU | 675 | 0.935 | 0.665 | 0.072 | 0.006 | 0.046 |

At the widest range (32, `gpu-drops-wide.json`): about 31,000 drops, drawn on the GPU in three batches of 12,800, each
from a buffer of its own. The first try bound parts of one buffer, which the game refuses ("Uniform texel buffers do
not support a slice of a buffer, must be entire buffer"); every GPU run fell back to the CPU, and only the log and the
missing "- Drops on the GPU" timer showed it. One buffer a batch, both backends, the screenshots the same:

| Run | fps | Frame GPU ms | Frame CPU ms | Precipitation CPU ms | Waiting for Quads ms | Drops on the GPU, GPU ms |
|---|---|---|---|---|---|---|
| OpenGL, rain, CPU | 414 | 0.849 | 2.034 | 1.484 | 1.196 | - |
| OpenGL, rain, GPU | 878 | 0.615 | 0.841 | 0.358 | 0.169 | 0.039 |
| OpenGL, snow, CPU | 380 | 1.292 | 1.994 | 1.156 | 0.889 | - |
| OpenGL, snow, GPU | 728 | 0.847 | 0.778 | 0.118 | 0.002 | 0.036 |
| Vulkan, rain, CPU | 360 | 1.118 | 1.841 | 1.309 | 1.086 | - |
| Vulkan, rain, GPU | 706 | 0.794 | 0.720 | 0.241 | 0.055 | 0.058 |
| Vulkan, snow, CPU | 326 | 1.566 | 1.938 | 1.042 | 0.831 | - |
| Vulkan, snow, GPU | 556 | 1.070 | 0.885 | 0.141 | 0.007 | 0.053 |

- The frame rate about doubles at range 32, on both backends: the CPU build there took over a millisecond, nearly all of
  it waited on. The GPU's frame time falls too.

The dust too (`gpu-dust.json`, `performance-rest.json`'s dust storm, ranges 14 and 20, both backends): drawn on the GPU
in its own pass, soft as before, the screenshots the same. No measurable change either way. Building the dust on the
CPU was already about 0.02 ms (a few thousand puffs), and the dust's GPU time is filling the screen with large soft
puffs, which both ways draw alike: 0.45 to 0.95 ms a frame, varying as much between repeats of a label (CPU at range
14 on OpenGL, 0.556 and 0.748) as between CPU and GPU. The GPU way sends every puff (2,041 at range 14, 4,165 at 20)
where the CPU sent those in view (about half), and clipping the rest costs it nothing to speak of. Kept for one way of
drawing drops, with no dust build left on the CPU.

Then what the drops leave (snow flecks, window streaks, damp spots) on the GPU as well, packed once a tick (`PackedMarks`)
and shaped by `precipitation_marks.vsh`, and the packing moved to the quads' thread (each frame's build only packs what
changed since the tick; the render thread only uploads). `gpu-drops-wide.json` again, range 32, the screenshots the same
(beads and trails on the glass, damp patches on the grass, flecks on the snow):

| Run | fps | Frame GPU ms | Frame CPU ms | Precipitation CPU ms | Waiting for Quads ms | Damp Spots GPU ms |
|---|---|---|---|---|---|---|
| OpenGL, rain, CPU | 371 | 0.852 | 2.224 | 1.734 | 1.453 | 0.083 |
| OpenGL, rain, GPU | 1161 | 0.486 | 0.435 | 0.057 | 0.005 | 0.042 |
| OpenGL, snow, CPU | 338 | 1.278 | 2.225 | 1.383 | 1.123 | - |
| OpenGL, snow, GPU | 780 | 0.810 | 0.686 | 0.065 | 0.002 | - |
| Vulkan, rain, CPU | 388 | 1.086 | 1.800 | 1.346 | 1.165 | 0.134 |
| Vulkan, rain, GPU | 944 | 0.631 | 0.464 | 0.084 | 0.010 | 0.050 |
| Vulkan, snow, CPU | 350 | 1.515 | 1.871 | 1.087 | 0.920 | - |
| Vulkan, snow, GPU | 679 | 0.946 | 0.649 | 0.075 | 0.005 | - |

- The wait is gone (OpenGL rain 0.169 ms with only the drops on the GPU, now 0.005), and rain at range 32 runs at
  three times the CPU way's frame rate on OpenGL (878 with only the drops on the GPU). The damp spots' GPU time halved:
  a vertex buffer a frame became records a tick.

## Results, 2026-11-24: Serene Seasons through its API (`sound-rain.json`, `precipitation.json`)

5.3.0 before commit, NeoForge, OpenGL, 1920x1080, two repeats, Serene Seasons 26.1.2.0.7 (the dev run's). The season
provider's rain-or-snow question moved from Serene Seasons' `SeasonHooks.getPrecipitationAtSeasonal` to vanilla's
`Biome.getPrecipitationAt`, which Serene Seasons' client mixin answers with the same hook after looking the biome up
again; whether anything falls moved to its API (`SeasonHelper.usesTropicalSeasons` and the cached season state).
Each scenario was run with the new `SereneSeasons.java`, then with the last commit's (`4a241de3`), back to back.
`sound-rain.json` (new) plays `sound.json`'s scenes in the rain in a forest, where each sound's calculation asks what
falls three times. Figures are the recordings' block queries (`jfr-summary.py`), each label's two runs.

| Scene | Precipitation question, old | New | Work a second, old / new | fps old / new |
|---|---|---|---|---|
| sound open | 1.33-1.38 us | 1.72-1.88 us | 0.60 / 0.82 ms | 976 / 1016 |
| sound enclosed | 1.25-1.31 us | 1.66-1.70 us | 0.59 / 0.77 ms | 962 / 967 |
| sound occluded | 1.34-1.46 us | 1.67-1.82 us | 0.61 / 0.75 ms | 950 / 973 |
| sound burst (1270 a second) | 0.87-0.92 us | 1.14-1.15 us | 1.14 / 1.46 ms | 920 / 936 |
| rain (Low to High, columns; each build's first run, 0.7-0.9 us, left out) | 0.39-0.47 us | 0.37-0.45 us | 0.09-0.17 / 0.09-0.16 ms | |
| snow (Low to High, columns) | 0.43-0.65 us | 0.40-0.53 us | 0.13-0.22 / 0.12-0.19 ms | |

- The rain-or-snow question costs about 0.4 us more (a quarter) where sounds ask it: the extra biome lookup in Serene
  Seasons' mixin and its callback. At 450 questions a second that is 0.15-0.25 ms of the sound workers' time a second,
  0.3 ms in the burst; sound starts (0.16-0.33 ms each) and frames show none of it.
- The precipitation scenes' question is mostly whether anything falls (a column each), now through the API: the same
  or a little less.
- Temperature (unchanged, still `SeasonHooks.getBiomeTemperature`, now guarded) came out the same to 10% lower in the
  new runs, and so did biome lookups in the precipitation scenes: the spread between launches, not the change.
  Frame rates were higher in every new run for the same reason.
- The new build's first precipitation runs (rain Low, Medium) overlapped an analysis of the sound runs for about two
  minutes; the figures above agree with the reversed second half, which ran alone.

## Results, 2026-11-28: NeoForge chain (5.3.0)

5.3.0 on NeoForge 26.3.0.101, OpenGL, the machine above (Minecraft 26.3), commit `079e8bfa` on
`OreCruncher/26.3-5.3.0` (only `scripts/bench-chain.py`, which ran it, not yet committed). 1920x1080, Fancy, render
distance 16, vsync off, limit 260. Two repeats each, A B C then C B A. The first chain run by `bench-chain.py`: 25
scenarios unattended, 4.2 hours, every one finished, no failed commands, every screenshot where its scene means it to
be. Left out: `sound.json` and `sound-rain.json` (a sound device), `rain-surfaces.json` and `record-ducking.json`
(for listening), `steam.json` (for looking), `compat.json`, `item-dump.json` and `gc.json`. Results in
`neoforge/run-bench/bench-results/<scenario>-20261128-<time>` and `-20261129-<time>`.

The first half hour read high: `apparitions` (its off run 0.14 ms over Fabric's), every label of `aurora` and the
realistic run of `aurora-cinematic`. From `boats` on the chain agrees with earlier runs. Those three were run again
alone the next morning, and their rows below are from those runs (`apparitions-20261129-040837`,
`aurora-20261129-035219`, `aurora-cinematic-20261129-041428`).

Frame GPU ms is the mean of the two repeats, lowest and highest in brackets; the last two columns set it against the
Fabric chain of 2026-11-19 (the same scenes, by label).

| Scenario | Scene | Run | fps | Frame GPU ms | Frame CPU ms | Fabric (11-19) GPU ms | Difference |
|---|---|---|---:|---|---:|---|---|
| `apparitions` | apparitions | apparitions-1 | 1240 | 0.511 (0.509-0.513) | 0.470 | 0.452 | +0.059 |
| `apparitions` | apparitions | apparitions-off | 1362 | 0.462 (0.461-0.463) | 0.419 | 0.435 | +0.027 |
| `apparitions` | apparitions-many | apparitions-3 | 878 | 0.881 (0.881-0.882) | 0.470 | 0.870 | +0.011 |
| `aurora` | aurora | realistic-fancy | 1682 | 0.366 (0.358-0.375) | 0.167 | 0.363 | +0.003 |
| `aurora` | aurora | realistic-fast | 1996 | 0.266 (0.265-0.267) | 0.180 | 0.277 | -0.011 |
| `aurora` | aurora | classic-default | 1812 | 0.269 (0.251-0.288) | 0.360 | 0.279 | -0.010 |
| `aurora` | aurora | classic-bands1 | 1874 | 0.252 (0.245-0.258) | 0.321 | 0.273 | -0.021 |
| `aurora` | aurora | aurora-off | 2157 | 0.214 (0.211-0.218) | 0.168 | 0.242 | -0.028 |
| `aurora-cinematic` | aurora | realistic-fancy | 1223 | 0.502 (0.382-0.621) | 0.190 | - |  |
| `aurora-cinematic` | aurora | cinematic-fancy | 152 | 6.092 (5.754-6.431) | 0.305 | - |  |
| `aurora-cinematic` | aurora | cinematic-fast | 484 | 1.793 (1.754-1.833) | 0.225 | - |  |
| `aurora-cinematic` | aurora | aurora-off | 1012 | 0.306 (0.282-0.331) | 0.186 | - |  |
| `aurora-cinematic` | overhead | cinematic-overhead | 138 | 6.607 (6.576-6.639) | 0.336 | - |  |
| `boats` | boats | wake | 687 | 1.012 (1.001-1.024) | 0.741 | 0.925 | +0.087 |
| `boats` | boats | wake-nofoam | 712 | 0.972 (0.968-0.976) | 0.730 | 0.923 | +0.049 |
| `boats` | boats | off | 748 | 0.945 (0.944-0.946) | 0.669 | 0.913 | +0.032 |
| `burning-lights` | crowd | burning-default | 1108 | 0.552 (0.544-0.560) | 0.338 | 0.669 | -0.117 |
| `burning-lights` | crowd | burning-nolights | 1136 | 0.532 (0.531-0.534) | 0.324 | 0.624 | -0.092 |
| `burning-lights` | crowd | burning-noflames | 1144 | 0.531 (0.528-0.534) | 0.295 | 0.611 | -0.080 |
| `clouds` | fair | fair-dynamic | 961 | 0.686 (0.664-0.708) | 0.477 | 0.584 | +0.102 |
| `clouds` | fair | fair-vanilla | 1030 | 0.643 (0.635-0.650) | 0.462 | 0.580 | +0.063 |
| `clouds` | overcast | overcast-dynamic | 696 | 0.963 (0.942-0.984) | 0.661 | 0.722 | +0.241 |
| `clouds` | overcast | overcast-vanilla | 772 | 0.859 (0.855-0.862) | 0.632 | 0.677 | +0.182 |
| `clouds` | towers | towers-dynamic | 724 | 0.931 (0.924-0.939) | 0.651 | 0.708 | +0.223 |
| `clouds` | towers | towers-vanilla | 774 | 0.857 (0.852-0.861) | 0.639 | 0.664 | +0.193 |
| `crowd` | pen | crowd-default | 806 | 0.843 (0.806-0.879) | 0.889 | 0.739 | +0.104 |
| `crowd` | pen | crowd-noprints | 863 | 0.786 (0.782-0.790) | 0.762 | 0.719 | +0.067 |
| `crowd` | pen | crowd-nobreath | 826 | 0.811 (0.796-0.827) | 0.871 | 0.730 | +0.081 |
| `dust-devils` | devils | devils-4 | 888 | 0.710 (0.692-0.728) | 0.453 | 0.630 | +0.080 |
| `dust-devils` | devils | devils-off | 1053 | 0.597 (0.596-0.597) | 0.371 | 0.459 | +0.138 |
| `dust-devils` | many | devils-12 | 754 | 0.829 (0.828-0.829) | 0.572 | 0.923 | -0.094 |
| `dust-low` | dust | default | 634 | 1.236 (1.227-1.246) | 0.455 | 1.163 | +0.073 |
| `dust-low` | dust | low | 904 | 0.811 (0.795-0.828) | 0.393 | 0.759 | +0.052 |
| `fireflies` | field | fireflies-default | 684 | 1.110 (1.087-1.133) | 0.466 | 1.079 | +0.031 |
| `fireflies` | field | fireflies-nolights | 796 | 0.905 (0.903-0.906) | 0.436 | 0.889 | +0.016 |
| `fireflies` | field | fireflies-noglow | 692 | 1.091 (1.090-1.091) | 0.459 | 1.080 | +0.011 |
| `fireflies` | field | fireflies-off | 809 | 0.901 (0.901-0.902) | 0.418 | 0.891 | +0.010 |
| `firefly-bushes` | bushes | bushes-mod | 727 | 0.990 (0.979-1.000) | 0.518 | 0.962 | +0.028 |
| `firefly-bushes` | bushes | bushes-nolights | 846 | 0.812 (0.809-0.816) | 0.479 | 0.741 | +0.071 |
| `firefly-bushes` | bushes | bushes-vanilla | 726 | 0.946 (0.938-0.954) | 0.474 | 0.742 | +0.204 |
| `firespouts` | firespouts | firespouts-2 | 834 | 0.722 (0.707-0.736) | 0.508 | 0.498 | +0.224 |
| `firespouts` | firespouts | firespouts-off | 1032 | 0.586 (0.578-0.594) | 0.382 | 0.401 | +0.185 |
| `firespouts` | firespouts-plains | firespouts-6 | 628 | 1.010 (1.001-1.020) | 0.659 | 0.721 | +0.289 |
| `frost` | frost | frost-100 | 1033 | 0.659 (0.649-0.669) | 0.422 | 0.634 | +0.025 |
| `frost` | frost | frost-off | 1118 | 0.587 (0.581-0.592) | 0.372 | 0.519 | +0.068 |
| `gpu-drops` | rain | rain-medium-cpu | 956 | 0.623 (0.621-0.625) | 0.524 | - |  |
| `gpu-drops` | rain | rain-medium-gpu | 986 | 0.617 (0.613-0.620) | 0.412 | - |  |
| `gpu-drops` | rain | rain-high-cpu | 753 | 0.716 (0.713-0.718) | 1.055 | - |  |
| `gpu-drops` | rain | rain-high-gpu | 900 | 0.702 (0.659-0.744) | 0.460 | - |  |
| `gpu-drops` | snow | snow-high-cpu | 612 | 1.113 (1.105-1.120) | 0.944 | - |  |
| `gpu-drops` | snow | snow-high-gpu | 724 | 0.959 (0.955-0.963) | 0.609 | - |  |
| `gpu-drops-wide` | rain | rain-32-cpu | 406 | 0.857 (0.843-0.871) | 2.104 | - |  |
| `gpu-drops-wide` | rain | rain-32-gpu | 812 | 0.785 (0.741-0.829) | 0.485 | - |  |
| `gpu-drops-wide` | snow | snow-32-cpu | 388 | 1.282 (1.276-1.288) | 2.006 | - |  |
| `gpu-drops-wide` | snow | snow-32-gpu | 606 | 1.139 (1.112-1.167) | 0.686 | - |  |
| `gpu-dust` | dust | dust-14-cpu | 632 | 1.226 (1.086-1.365) | 0.458 | - |  |
| `gpu-dust` | dust | dust-14-gpu | 618 | 1.247 (1.205-1.288) | 0.448 | - |  |
| `gpu-dust` | dust | dust-20-cpu | 638 | 1.220 (1.118-1.323) | 0.455 | - |  |
| `gpu-dust` | dust | dust-20-gpu | 591 | 1.364 (1.224-1.504) | 0.452 | - |  |
| `lightning` | thunderstorm | lightning-on | 654 | 1.044 (1.017-1.071) | 0.730 | 0.757 | +0.287 |
| `lightning` | thunderstorm | lightning-off | 666 | 1.027 (1.012-1.042) | 0.702 | 0.752 | +0.275 |
| `lightning` | thunderstorm | noclouds-lightning-on | 736 | 0.928 (0.906-0.950) | 0.678 | 0.716 | +0.212 |
| `lightning` | thunderstorm | noclouds-lightning-off | 750 | 0.911 (0.897-0.926) | 0.649 | 0.710 | +0.201 |
| `performance-rest` | waterfall | waterfall-default | 940 | 0.690 (0.651-0.728) | 0.412 | 0.607 | +0.083 |
| `performance-rest` | waterfall | waterfall-range32 | 968 | 0.675 (0.660-0.690) | 0.407 | 0.608 | +0.067 |
| `performance-rest` | waterfall | waterfall-range64 | 946 | 0.690 (0.689-0.692) | 0.404 | 0.611 | +0.079 |
| `performance-rest` | waterfall | waterfall-nolights | 958 | 0.681 (0.669-0.694) | 0.410 | 0.593 | +0.088 |
| `performance-rest` | waterfall | waterfall-nomist | 1080 | 0.583 (0.580-0.587) | 0.328 | 0.463 | +0.120 |
| `performance-rest` | crowd | crowd-range16 | 1168 | 0.516 (0.508-0.524) | 0.327 | 0.605 | -0.089 |
| `performance-rest` | crowd | crowd-range32 | 1180 | 0.514 (0.508-0.521) | 0.327 | 0.607 | -0.093 |
| `performance-rest` | crowd | crowd-range48 | 1175 | 0.520 (0.505-0.536) | 0.330 | 0.615 | -0.095 |
| `performance-rest` | dust | dust-default | 641 | 1.204 (1.111-1.298) | 0.422 | 1.040 | +0.164 |
| `performance-rest` | dust | dust-range20 | 658 | 1.206 (1.051-1.360) | 0.422 | 1.055 | +0.151 |
| `precipitation` | rain | rain-low | 1014 | 0.598 (0.597-0.599) | 0.418 | 0.676 | -0.078 |
| `precipitation` | rain | rain-medium | 975 | 0.631 (0.630-0.633) | 0.489 | 0.690 | -0.059 |
| `precipitation` | rain | rain-high | 803 | 0.750 (0.706-0.794) | 0.992 | 0.720 | +0.030 |
| `precipitation` | snow | snow-low | 812 | 0.851 (0.820-0.881) | 0.552 | 0.762 | +0.089 |
| `precipitation` | snow | snow-medium | 788 | 0.884 (0.867-0.901) | 0.589 | 0.774 | +0.110 |
| `precipitation` | snow | snow-high | 689 | 1.008 (0.987-1.028) | 0.873 | 0.804 | +0.204 |
| `rainbow` | both | rainbow-both | 994 | 0.664 (0.646-0.682) | 0.447 | 0.546 | +0.118 |
| `rainbow` | both | rainbow-blocky | 1001 | 0.657 (0.652-0.662) | 0.444 | - |  |
| `rainbow` | both | rainbow-off | 1024 | 0.636 (0.625-0.647) | 0.416 | 0.516 | +0.120 |
| `rainbow` | primary | rainbow-primary | 1005 | 0.653 (0.648-0.658) | 0.440 | 0.545 | +0.108 |
| `shore` | shore-calm | calm-waves | 725 | 0.968 (0.947-0.990) | 0.663 | 0.897 | +0.071 |
| `shore` | shore-calm | calm-off | 768 | 0.923 (0.911-0.936) | 0.627 | 0.901 | +0.022 |
| `shore` | shore-storm | storm-waves | 446 | 1.436 (1.431-1.441) | 1.101 | 1.107 | +0.329 |
| `shore` | shore-storm | storm-off | 514 | 1.355 (1.338-1.371) | 0.919 | 0.996 | +0.359 |
| `snowspouts` | snowspouts | snowspouts-4 | 881 | 0.764 (0.758-0.771) | 0.429 | 0.593 | +0.171 |
| `snowspouts` | snowspouts | snowspouts-off | 1008 | 0.658 (0.652-0.664) | 0.397 | 0.587 | +0.071 |
| `snowspouts` | snowspouts-many | snowspouts-12 | 797 | 0.851 (0.849-0.853) | 0.430 | 0.671 | +0.180 |
| `swamp-fog` | swamp | off | 887 | 0.792 (0.786-0.798) | 0.457 | 0.804 | -0.012 |
| `swamp-fog` | swamp | fast | 750 | 1.002 (0.998-1.006) | 0.503 | 0.994 | +0.008 |
| `swamp-fog` | swamp | fancy | 662 | 1.179 (1.177-1.180) | 0.504 | 1.197 | -0.018 |
| `swamp-fog` | swamp | fabulous | 414 | 2.061 (2.051-2.071) | 0.540 | 2.168 | -0.107 |
| `waterspouts` | spouts | spouts-2 | 802 | 0.869 (0.866-0.872) | 0.470 | 0.780 | +0.089 |
| `waterspouts` | spouts | spouts-off | 892 | 0.772 (0.767-0.777) | 0.444 | 0.734 | +0.038 |
| `waterspouts` | spouts-many | spouts-6 | 700 | 1.107 (1.079-1.134) | 0.487 | 0.891 | +0.216 |
| `wisps` | wisps-marsh | wisps-2 | 823 | 0.853 (0.831-0.876) | 0.491 | 0.807 | +0.046 |
| `wisps` | wisps-marsh | wisps-off | 844 | 0.829 (0.823-0.836) | 0.464 | 0.808 | +0.021 |
| `wisps` | wisps-marsh-many | wisps-6 | 864 | 0.802 (0.794-0.811) | 0.462 | 0.784 | +0.018 |

- The effects' own timers are what they were on NeoForge on 2026-11-18: window frost 0.084 ms GPU (0.089), firefly
  bush lights 0.235 (0.232), dynamic clouds 0.032 / 0.134 / 0.103 fair, overcast and towers (0.037 / 0.136 / 0.101),
  ground fog 0.203 / 0.373 / 1.239 Fast, Fancy and Fabulous (0.198 / 0.368 / 1.231).
- Where NeoForge's frame reads well over Fabric's (the thunderstorm, the stormy shore, overcast clouds: 0.2-0.36 ms),
  the off runs read as much over: the platform's or the scene's, not the effect's. Set an effect against its own off
  run, as below, not against the other platform.
- **Realistic aurora:** 0.240 ms GPU at Fancy, as on 2026-11-19 and 11-21 (0.229-0.232). In the chain it read 0.358,
  with the same night (one quiet red arc) and the same 2.07 Mpx marched: 0.18 ns a marched pixel against 0.11-0.12.
  The only change to its shader since 11-21 is the arc count's cap (`min(..., MAX_ARCS)`, `283d004e`); run without it
  and with it, back to back, it was 0.242 and 0.240. Not the cap, then, nor the code: in the `aurora-cinematic` rerun
  the first realistic repeat was 0.241 ms and the last 0.364, in one launch. The aurora's time per pixel steps between
  the two, most likely with the GPU's clocks. Compare it by `jfr-summary.py`'s ns a marched pixel over several runs.
- **Cinematic aurora:** 5.99 ms Fancy, 1.57 Fast, 6.48 overhead (the chain's runs 6.04 / 1.57 / 6.50), against
  2026-11-21's 5.67 / 1.48 / 6.08: about 6% more, both runs.
- **Rain and snow on the GPU:** the CPU's gains hold. Rain at High: the frame's CPU 1.055 ms the CPU way, 0.460 the
  GPU way. Range 32 (`gpu-drops-wide.json`): the wait for the quads 1.33 ms to 0.005, rain 406 fps to 812, snow 388 to
  606. The frames' GPU time reads 0.1-0.3 ms over 2026-11-21's in every label, CPU way and GPU way alike, and agrees
  with this chain's `precipitation.json` and with Fabric's of 11-19: the spike's runs were the low ones. The dust
  (`gpu-dust.json`) is the same either way, with the widest spreads of the chain again (1.086-1.365 ms in one label).
- **World actors**, now that every summons is seeded (the same sizes and paths every run): Particles: Mist, where the
  whirls' puffs are drawn, 0.069 ms for four dust devils and 0.183 for twelve; 0.057 for two waterspouts and 0.409 for
  six (one comes close to the camera, screenshot `02-spouts-6.png`); 0.065 for four snowspouts and 0.160 for twelve.
  Six firespouts: Flames 0.108, Mist 0.133, Point Lights 0.168. Wisps: Point Lights 0.015 for two, 0.036 for six.
  World Actors 0.02-0.05 ms a tick throughout. These are the numbers to compare the next platform or build with.
- **Apparitions:** one costs 0.05 ms of frame GPU and 0.05 of CPU over none, as on Fabric (0.02 / 0.03).
- **Rainbow:** 0.041 ms GPU Realistic at full strength, both bows or the primary alone, and 0.052 Blocky. More than
  2026-11-19's 0.026, measured before the moonbows and the softened patches; the frame still shows only 0.02-0.03 ms
  over Rainbows off.
- One screenshot out of place: `gpu-drops/11-rain-medium-gpu.png` has a dark, see-through quad over the left third of
  the view, its edge slanting as the rain does: something drawn at the camera, perhaps a drop or damp spot passing
  through it (neither the CPU's drops nor the GPU's are kept back from the camera). The other repeat of the label, and
  every other screenshot of the scene, are clear. Not looked into.

## Results, 2026-12-09: ground fog cells kept (`ground-fog-field.json`)

NeoForge, OpenGL, 1920x1080, the machine above, on `OreCruncher/26.3-5.4.0` (5.4.0 work). `GroundFogField` took 1.12.2's
incremental field (its b9ed85ef): the cells are kept in the column cache's wrap-around order and worked out again only
within `REACH` (3) of a column that changed or came into the area, summed in the same order, so every cell is the same
float (`cellsKeptAsTheCameraMovesAreTheSameAsWorkedOutWhole`; a planted `REACH = 2` fails it at step 2). It also
skips the shape where no column has any mist. Before is the same commit with the old field, run straight before.
Fancy quality, a swamp at dawn standing in the mist and flying east at 0.4 blocks a tick, three repeats each; Ground
Fog Handler, ms a tick, the repeats' range:

| Run | Mean, before | after | p95, before | after |
|---|---|---|---|---|
| still | 0.051-0.055 | 0.016-0.020 | 0.068-0.073 | 0.020-0.026 |
| flying | 0.171-0.184 | 0.066-0.070 | 0.425-0.464 | 0.142-0.154 |

- The scenario has a world of its own: the first flight makes the terrain. It read the same as the later two here.
- The field's columns were already looked at only where they changed (78ba1d7e); what was left was the derived cells,
  all 6,561 worked out again every block the camera moved, and every slot gone through every tick.

## Results, 2026-12-09: random block effects from the game's display tick

NeoForge, OpenGL, 1920x1080, the machine above, on `OreCruncher/26.3-5.4.0` (5.4.0 work). `RandomBlockEffectSystem`
took 1.12.2's display tick reuse (its 025749ce): `MixinClientLevel` hands each block vanilla's `doAnimateTick` reads
to `DisplayTickSamples`, and the system takes them the next tick instead of drawing and reading the same spreads
again. Before is the same code with the handed-over blocks thrown away (a temporary edit), run straight before, from
a temporary scenario (a forest at noon, standing and flying at 0.4 blocks a tick, three repeats, 30 s recordings).
Area Block Effects, ms a tick, and the random block queries, ns a sample:

| Run | Handler, before | after | Random queries, before | after |
|---|---|---|---|---|
| still | 0.183 | 0.102 | 111-121 | 54-55 |
| flying | 0.149 | 0.104 | 65-68 | 33-34 |

- What is left of a sample is the block's effects and sounds, looked up by its state.
- Vanilla's spread is `nextInt(16) - nextInt(16)`, a block short of 16 either side; `RandomBlockSampler` drew one a
  block wider. The game's samples showed it (the rate within 2 blocks 16% over what the sampler meant, the rim
  under), so the sampler and its model now take vanilla's spread (`TAIL_RATE` 1.0e-3, `SHELL_START` 29), and the
  measured rates match it in every band. Sounds near the player play as often as vanilla's own display tick effects,
  a little more often than before.

## Measured, 2026-12-09: the biome survey and building a biome

NeoForge, the machine above, `OreCruncher/26.3-5.4.0` after 09b36dd6, the dev client's mods (Biomes O' Plenty among
them); timed with `System.nanoTime` around each call (a temporary change, not kept), flying and walking through a forest
for a minute each. Asked by 1.12.2's notes before changing either.

- **`BiomeScanner`'s survey** (648 zoomed lookups, each through `resolveBiome`): 160-245 us mean a survey over each 100,
  most 2.2 ms (one in a few hundred), at most every 4 ticks while the player moves: about 0.04-0.06 ms a tick on the
  move. Reading each noise cell once (about 100 instead of 648) would save some of that; not worth its change now.
- **Building a biome's info** (`BiomeLibrary.buildInfo`, on the render thread at the biome's first lookup, so mostly
  while flying into new country): vanilla biomes 0.3-0.8 ms; Biomes O' Plenty's 2.5-6 ms, as a mod biome's worldgen
  JSON and features are read from its jar for its trees (`BiomeDefinitions`, kept for the game's life, so only the
  first build in a session pays it). The first build after joining took 67 ms (classes loading), the first mod biome
  32 ms (its jar's files opened), one ocean 12 ms. 23 biomes were built in two minutes, the last two minutes in. A
  build's selectors are compiled once (kept on the script and by its text), so a biome built late costs the same.

## Results, 2026-12-09: simulated seasons and heat haze

NeoForge, OpenGL unless marked, 1920x1080, the machine above, on `OreCruncher/26.3-5.4.0` (5.4.0 work, `faccd1c6` with
the changes below uncommitted). Two repeats of each label, A B, B A. Seasons scenarios ran with `-Pseasons=none`
(`bench-chain.py` adds it), as with Serene Seasons, the bench's default, simulated seasons stand aside. New in the
bench for these: commands part way through a recording (`recordCommands`), a run's own window size and render distance,
and scenes in another dimension. Frame GPU and CPU are ms a frame, means over the recording.

### Seasons standing still (`seasons.json`)

A forest at noon, simulated seasons off against on, each season held with `/dsseason`.

| Run | fps | Frame GPU | Frame CPU |
|---|---|---|---|
| summer off / on | 853 / 863 | 0.835 / 0.822 | 0.482 / 0.478 |
| autumn off / on | 864 / 862 | 0.822 / 0.826 | 0.479 / 0.470 |
| winter off / on | 869 / 917 | 0.820 / 0.758 | 0.475 / 0.484 |
| winter on, leaves not thinned | 844 | 0.840 | 0.510 |
| dark forest winter off / on | 649 / 666 | 1.176 / 1.159 | 0.487 / 0.472 |
| late autumn gale, falling leaves off / on | 832 / 816 | 0.862 / 0.863 | 0.498 / 0.511 |

- Seasonal colors cost nothing once a season is drawn: they are in the chunk meshes.
- Thinned winter leaves draw faster than full ones (GPU 0.758 against 0.820 off, 0.840 with thinning off).
- Falling leaves in a gale (up to 30% a display tick sample) cost about 2% of the frame rate, on the CPU (0.511
  against 0.498).
- The Seasonal Tints handler isn't among the seven costliest handlers in any run (under about 0.015 ms a tick).

### A change of season (`seasons-mesh.json`, `seasons-far.json`)

Mid summer to late autumn 10 seconds into the recording, early winter at 20 (`recordCommands`). Longest frame and
lowest frame rate (of `dsurround.Frames`' once-a-second samples) in the 6 seconds after each change, each repeat:

| Build, run | Season on | Season off | Elsewhere in the recordings |
|---|---|---|---|
| Before, OpenGL | 67.0 ms, 122 ms | 13.0 ms, 13.0 ms | 10-20 ms |
| Before, potato CPU | 86.7 ms, 81.3 ms | 7.2 ms (and 193 ms, the session's first run) | 10-25 ms |
| `RingRebuild`, OpenGL | 15.8 ms, 10.3 ms | 20.5 ms, 8.5 ms | 13-17 ms |
| `RingRebuild`, potato CPU | 12.7 ms, 7.5 ms | 23.4 ms, 10.1 ms | 11-17 ms |
| `RingRebuild`, Vulkan | 13.0 ms, 11.8 ms | 34.1 ms, 10.7 ms | 11-20 ms |
| `RingRebuild`, render distance 32 | 12.0 ms, 12.3 ms | 17.9 ms, 16.0 ms | 11-19 ms |

- Before, a change marked every section in view dirty at once (`setSectionRangeDirty`). They rebuilt within a few
  frames, and the burst of mesh uploads made the game's next `StagedVertexBuffer` pool buffer stall as it was mapped
  (`glMapNamedBufferRange`), holding one frame for 36-122 ms: the render thread's samples in the long frames were
  there.
- `effects/seasons/RingRebuild` marks a ring of columns at a time from the camera out, over 100 ticks
  (`SPREAD_TICKS`), and the long frame is gone: what is left is no longer than the off runs' own spikes.
- The rebuild costs frame rate while it runs instead: at render distance 32 the lowest second was 711-780 fps against
  about 880 around it, for about 4 seconds a change. A change comes once a game day.
- The off runs' longer frames (20.5, 23.4, 34.1, 17.9 ms, and the potato's 193 ms) are all repeat 1 of `turn-off`, which
  with A B, B A is the session's first recording: the game settling. The Vulkan one had 6 GC pauses, the longest
  27.3 ms. Their repeat 2, later in the same sessions, was 7.2-16 ms. Both scenarios now start with a `prime` run made
  once (`"once": true`), so no measured label is the session's first; these numbers are from before that.
- The Vulkan run was made with the ring rebuild already in (the chain recompiles for each scenario), so it has no
  before.
- Flying over the forest in late autumn at 0.55 blocks a tick, new chunks built with seasonal colors and thinning:
  906 fps on against 914 off, frame GPU 0.732 against 0.721 (`seasons-mesh.json`'s `flying` runs).
- The potato runs are `runClientBenchPotatoCpu` (4 logical CPUs, 2 GB heap).

### Section builds with seasons (`seasons-mesh.json`, `dsurround.SectionBuilds`)

The section build event (`profiling/SectionBuildSamples`), run twice the same evening. Clean builds are the sections
that didn't time our work, ms a section on the builder threads:

| Run | Sections a second | Seasons off | Seasons on |
|---|---|---|---|
| Flying over new autumn terrain, first run | about 40 | 3.78 / 3.63 | 4.36 / 4.46 |
| Same, second run | about 38 | 3.95 / 3.64 | 4.18 / 4.18 |
| Season change | 1-2 off / 34 on | 2.1-2.2 (almost nothing rebuilt) | 3.2 (184-190 in the busiest second) |

- With seasons on a section takes 0.4-0.7 ms longer to build (10-19%), on the game's builder threads: the frame rate
  didn't move (flying 1008 fps on against 998 off).
- In the sampled sections (one in eight): seasonal colors 60-80 a section at 0.5-0.7 us, about 1% of a build; leaf
  thinning's stage, worked out once a leaf block from its neighbors, 1,900-2,200 blocks a section at 68-81 ns, 3-5%.
  The rest of the difference is likely the 11,000-12,600 quad lists a section asks for while thinning (a lookup a
  face, counted, not timed), and anything else the hooks touch.
- The first run timed thinning at every quad list: two clock reads each were most of a call's time, and the sampled
  builds came out 0.6-1.3 ms dearer than the clean ones. It now times the stage once a block; the sampled builds are
  within the clean ones' spread.
- Both runs had long frames this event doesn't explain: 96 and 123 ms in seasons-off change windows of the first,
  24 and 32.5 ms in seasons-on windows of the second (10-16 ms in the earlier sessions). No GC pause at them, the
  render thread's few samples ordinary. The machine wasn't idle (a browser open on it); check again in an idle chain.

### Heat haze (`heat-haze.json`, `screen-passes.json`, `nether-haze.json`)

The haze is one screen pass, so its cost follows the pixels and the haze's reach; the heat field (lava, magma, hot
fluids near the camera) is cheap on the CPU (Heat Haze Handler about 0.02 ms a tick, its CPU draw time about 0.01 ms).
Heat Haze timer GPU ms a frame, and the frame:

| Scene | Haze GPU | Frame GPU off / on | fps off / on |
|---|---|---|---|
| Desert, held at 100% (`screen-passes.json`) | 0.133 | 0.551 / 0.599 | 1142 / 1098 |
| Desert, held at 100%, 3840x2160 | 0.578 | 0.818 / 1.403 | 800 / 538 |
| Swamp in rain, ground fog and haze held (`screen-passes.json`) | 0.105 | 1.157 / 1.230 | 626 / 619 |
| Same, 3840x2160 | 0.592 | 3.351 / 3.955 | 236 / 210 |
| Nether wastes, a lava sea's shore (`nether-haze.json`) | 0.251 | 0.736 / 0.970 | 962 / 785 |
| Basalt deltas, among lava pools | 0.234 | 0.541 / 0.690 | 1210 / 1017 |
| Crimson forest, no lava near | 0.115 | 0.966 / 1.079 | 800 / 731 |

On Vulkan (`-PgraphicsBackend=vulkan`), the same scenes: desert 0.128 ms (0.647 at 4K), swamp stack 0.105 (0.623 at 4K
over ground fog's 1.76), and `heat-haze.json`'s pool of lava dug in the plains 0.26 ms (frame GPU 0.863 against 1.123).
On OpenGL, on 2026-12-08, that pool, a lavafall and lava from a ceiling each added 0.24-0.25 ms of frame GPU.

- No hitches: the longest frames with haze on are no longer than with it off (Nether wastes 12.5 against 21.5 ms).
- Near lava it costs about twice the desert's, as more of the screen is bent. At 4K the desert's is 0.58 ms, so a
  Nether scene at 4K is likely about 1 ms (not measured). The Low preset turns it off.
- Screenshots compared off against on showed the haze drawn on both renderers (the desert's on Vulkan changed 7.1% of
  the pixels, 9.9% on OpenGL; over lava 37%).
- The Nether scenes stand on the ground nearest a little above the lava sea, in air, with 40 blocks of clear view
  ahead, and put out fire near the player as they arrive and as the warm-up starts (`SceneFinder.groundY`,
  `openView`). The first tries stood on the bedrock roof, in fire (the fire's overlay filled the screen), and facing a
  netherrack wall: check a roofed scene's screenshots.
- Lava in a cave under the ground (2026-12-10, from the 1.12.2 line's seasons bench): the heat field's band reaches 32
  to 39 blocks under the eyes, and any surface it held had the pass drawn over the whole screen. In the fireflies
  scene (birch forest at night, `ff-20261210-114237`) 12 columns of cave lava at Y 35-37, none under the sky, drew it
  for 0.093 ms of GPU. Surfaces not under the sky now count only while the camera isn't out in the open (sky light
  under 8 at the eyes): the same scene draws none (`ff-20261210-193548`), and `heat-haze-20261210-191342` draws as
  before (Heat Haze 0.13-0.14 ms in the desert and savanna, 0.25 over the lava pool, fall and ceiling source). The
  plains spot of the burning and depth-copy scratch scenes (1760, -575) has a real lava pool on the surface: its haze
  there is as it should be.

## Results, 2026-12-10: NeoForge chain (5.4.0)

5.4.0 on NeoForge 26.3.0.119, OpenGL, the machine above, commit `8df6e776` on `OreCruncher/26.3-5.4.0`, a clean tree.
1920x1080, Fancy, render distance 16 (32 in `seasons-far`), vsync off, limit 260. Two repeats each, A B C then C B A.
`bench-chain.py` overnight: 32 scenarios, 5.6 hours, every one finished. `waterspouts` timed out once getting to its
scene, after the server fell 5.5 s behind, and finished when run again at the end. Left out, as in 5.3.0's chain: the
scenarios needing sound or for listening and looking, `compat.json`, `item-dump.json` and `gc.json`. The headphones
dropped out from `clouds` on, which none of these need. Results in
`neoforge/run-bench/bench-results/<scenario>-20261209-<time>` and `-20261210-<time>`.

### Not the same world as 5.3.0's chain

These runs are in a different world from the 2026-11-28 chain's. `heat-haze.json`, `nether-haze.json` and
`screen-passes.json` name the world `bench` with seed 20261208, the rest then named 20261030. A scenario's seed only counts
when its world is made, and the 5.4.0 worktree had no bench world until `heat-haze.json` ran first (2026-12-08). So
every scenario since has run in the 20261208 world, whatever seed it names (each run's `manifest.json` gives the seed it
got). Every scenario on the `bench` world now names 20261208 (2026-12-10), so that world is 5.4.0's baseline. Every
scene stands in other terrain, and a label's frame is no measure against 5.3.0's: off runs moved by as much as their
effects, -0.39 to +0.52 ms GPU. The table below sets each effect against its off run in the same chain instead. Runs
whose effect has a scene of its own, apart from the off run (`apparitions-3`, `devils-12`, `snowspouts-12`, `spouts-6`,
`firespouts-6`, `wisps-6`), are left out.

| Scenario | Run | Against | 5.3.0 GPU ms | 5.4.0 GPU ms | 5.3.0 CPU ms | 5.4.0 CPU ms |
|---|---|---|---:|---:|---:|---:|
| `apparitions` | apparitions-1 | apparitions-off | +0.049 | +0.023 | +0.051 | +0.054 |
| `aurora` | realistic-fancy | aurora-off | +0.152 | +0.334 | -0.001 | -0.002 |
| `aurora` | realistic-fast | aurora-off | +0.052 | +0.182 | +0.012 | -0.006 |
| `aurora` | classic-default | aurora-off | +0.055 | +0.028 | +0.192 | +0.148 |
| `aurora` | classic-bands1 | aurora-off | +0.038 | +0.022 | +0.153 | +0.117 |
| `aurora-cinematic` | realistic-fancy | aurora-off | +0.196 | +0.299 | +0.004 | +0.017 |
| `aurora-cinematic` | cinematic-fancy | aurora-off | +5.786 | +5.862 | +0.119 | +0.049 |
| `aurora-cinematic` | cinematic-fast | aurora-off | +1.487 | +1.526 | +0.039 | +0.025 |
| `aurora-cinematic` | cinematic-overhead | aurora-off | +6.301 | +6.324 | +0.150 | +0.054 |
| `boats` | wake | off | +0.067 | +0.053 | +0.072 | +0.040 |
| `boats` | wake-nofoam | off | +0.027 | +0.042 | +0.061 | +0.008 |
| `burning-lights` | burning-default | burning-noflames | +0.021 | +0.074 | +0.043 | +0.069 |
| `burning-lights` | burning-nolights | burning-noflames | +0.001 | +0.016 | +0.029 | +0.038 |
| `clouds` | fair-dynamic | fair-vanilla | +0.043 | +0.010 | +0.015 | +0.031 |
| `clouds` | overcast-dynamic | overcast-vanilla | +0.104 | +0.097 | +0.029 | +0.013 |
| `clouds` | towers-dynamic | towers-vanilla | +0.074 | +0.066 | +0.012 | +0.031 |
| `crowd` | crowd-default | crowd-noprints | +0.057 | +0.040 | +0.127 | +0.097 |
| `crowd` | crowd-nobreath | crowd-noprints | +0.025 | +0.017 | +0.109 | +0.089 |
| `dust-devils` | devils-4 | devils-off | +0.113 | +0.037 | +0.082 | +0.018 |
| `dust-low` | default | low | +0.425 | +0.197 | +0.062 | +0.054 |
| `fireflies` | fireflies-default | fireflies-off | +0.209 | +0.244 | +0.048 | +0.083 |
| `fireflies` | fireflies-nolights | fireflies-off | +0.004 | +0.003 | +0.018 | +0.019 |
| `fireflies` | fireflies-noglow | fireflies-off | +0.190 | +0.222 | +0.041 | +0.055 |
| `firefly-bushes` | bushes-mod | bushes-nolights | +0.178 | +0.226 | +0.039 | +0.016 |
| `firefly-bushes` | bushes-vanilla | bushes-nolights | +0.134 | +0.119 | -0.005 | -0.055 |
| `firespouts` | firespouts-2 | firespouts-off | +0.136 | +0.038 | +0.126 | +0.028 |
| `frost` | frost-100 | frost-off | +0.072 | +0.049 | +0.050 | +0.046 |
| `gpu-drops` | rain-medium-gpu | rain-medium-cpu | -0.006 | -0.070 | -0.112 | -0.062 |
| `gpu-drops` | rain-high-gpu | rain-high-cpu | -0.014 | -0.026 | -0.595 | -0.100 |
| `gpu-drops` | snow-high-gpu | snow-high-cpu | -0.154 | -0.168 | -0.335 | -0.517 |
| `gpu-drops-wide` | rain-32-gpu | rain-32-cpu | -0.072 | -0.087 | -1.619 | -0.643 |
| `gpu-drops-wide` | snow-32-gpu | snow-32-cpu | -0.143 | -0.165 | -1.320 | -1.644 |
| `lightning` | lightning-on | lightning-off | +0.017 | +0.000 | +0.028 | +0.031 |
| `lightning` | noclouds-lightning-on | noclouds-lightning-off | +0.017 | +0.007 | +0.029 | +0.017 |
| `performance-rest` | waterfall-default | waterfall-nomist | +0.107 | +0.131 | +0.084 | +0.092 |
| `performance-rest` | waterfall-nolights | waterfall-nomist | +0.098 | +0.086 | +0.082 | +0.077 |
| `precipitation` | rain-high | rain-low | +0.152 | +0.087 | +0.574 | -0.040 |
| `precipitation` | snow-high | snow-low | +0.157 | +0.050 | +0.321 | -0.020 |
| `rainbow` | rainbow-both | rainbow-off | +0.028 | +0.013 | +0.031 | +0.017 |
| `rainbow` | rainbow-blocky | rainbow-off | +0.021 | +0.011 | +0.028 | +0.015 |
| `rainbow` | rainbow-primary | rainbow-off | +0.017 | +0.009 | +0.024 | +0.013 |
| `shore` | calm-waves | calm-off | +0.045 | +0.018 | +0.036 | -0.005 |
| `shore` | storm-waves | storm-off | +0.081 | +0.151 | +0.182 | +0.099 |
| `snowspouts` | snowspouts-4 | snowspouts-off | +0.106 | +0.102 | +0.032 | +0.080 |
| `swamp-fog` | fast | off | +0.210 | +0.177 | +0.046 | +0.040 |
| `swamp-fog` | fancy | off | +0.387 | +0.369 | +0.047 | +0.067 |
| `swamp-fog` | fabulous | off | +1.269 | +1.258 | +0.083 | +0.089 |
| `waterspouts` | spouts-2 | spouts-off | +0.097 | +0.063 | +0.026 | +0.030 |
| `wisps` | wisps-2 | wisps-off | +0.024 | +0.009 | +0.027 | +0.032 |

- The effects cost what they did in 5.3.0, within the spread between scenes: clouds, ground fog, firefly lights,
  rain and snow made on the GPU, world actors, lightning, frost, rainbows, wakes and footprints.
- **Realistic aurora**, the one difference: 0.33 ms over its off run at Fancy, against 0.15. No line of it changed
  since 5.3.0. It drew the same 2.07 Mpx at 0.17-0.20 ns a marched pixel, the higher of the two speeds noted in the
  2026-11-28 chain and put down to the GPU's clocks.
- **Rain made on the CPU** gains less from the GPU than in 5.3.0 (Rain High's frame CPU 0.10 ms less, against 0.60).
  The drops are the same (16,600 simulated, 3,400 drawn), but the frame's wait for the quads built ahead was 0.013 ms
  against 0.375. That thread finished in time in this session. No weather code changed since 5.3.0.

### Long frames vary by session, not by code

Nearly every recording in the chain has one frame of 50-115 ms, at any second, with the effect off as well as on, and
in runs that still had a sound device. The render thread spends those frames waiting on the GPU (`glClientWaitSync`,
`glMapNamedBufferRange`), with no GC pause, safepoint or deoptimization at them. `seasons-far.json`, in the same world,
on the same code:

| Run | Longest frame of each recording |
|---|---|
| 2026-12-09 18:29, before `df1d9399` | 8-19 ms |
| Overnight chain, `8df6e776` | 60-114 ms |
| 2026-12-10 05:47, `8df6e776` | 30-37 ms |
| 2026-12-10 06:01, `8df6e776` without the SectionBuilds timing | 26-57 ms |

The same code read 60-114 ms overnight and 30-37 ms the next morning, and taking the SectionBuilds timing out (the one
change to chunk building in `df1d9399`) moved nothing past the spread between runs. The machine's state decides it,
the GPU's most likely, as it does the realistic aurora's speed. Compare longest frames only within a session.

### The baseline, label by label

Frame GPU and CPU are ms a frame, means of the two repeats. p95 worst is the worst second's 95th percentile; longest is
the longest frame (see above before trusting it).

| Scenario | Run | fps | Frame GPU ms | Frame CPU ms | p95 worst ms | Longest ms |
|---|---|---:|---:|---:|---:|---:|
| `apparitions` | apparitions-1 | 732 | 1.006 | 0.528 | 4.21 | 53.5 |
| `apparitions` | apparitions-off | 752 | 0.983 | 0.474 | 3.54 | 44.0 |
| `apparitions` | apparitions-3 | 892 | 0.767 | 0.463 | 3.11 | 63.7 |
| `aurora` | realistic-fancy | 1080 | 0.597 | 0.180 | 2.77 | 48.0 |
| `aurora` | realistic-fast | 1268 | 0.445 | 0.176 | 1.45 | 68.2 |
| `aurora` | classic-default | 1532 | 0.291 | 0.330 | 1.75 | 71.5 |
| `aurora` | classic-bands1 | 1540 | 0.285 | 0.299 | 1.80 | 69.2 |
| `aurora` | aurora-off | 1632 | 0.263 | 0.182 | 1.45 | 58.6 |
| `aurora-cinematic` | realistic-fancy | 1195 | 0.557 | 0.136 | 1.59 | 38.1 |
| `aurora-cinematic` | cinematic-fancy | 154 | 6.120 | 0.168 | 11.22 | 29.2 |
| `aurora-cinematic` | cinematic-fast | 495 | 1.784 | 0.144 | 3.79 | 49.8 |
| `aurora-cinematic` | aurora-off | 1822 | 0.258 | 0.119 | 0.88 | 34.8 |
| `aurora-cinematic` | cinematic-overhead | 142 | 6.582 | 0.173 | 12.95 | 64.7 |
| `boats` | wake | 907 | 0.750 | 0.399 | 3.13 | 45.7 |
| `boats` | wake-nofoam | 919 | 0.739 | 0.367 | 3.62 | 43.8 |
| `boats` | off | 972 | 0.697 | 0.359 | 1.78 | 44.9 |
| `burning-lights` | burning-default | 660 | 1.101 | 0.648 | 4.75 | 73.1 |
| `burning-lights` | burning-nolights | 700 | 1.043 | 0.617 | 4.33 | 47.7 |
| `burning-lights` | burning-noflames | 714 | 1.027 | 0.579 | 4.86 | 46.4 |
| `clouds` | fair-dynamic | 1000 | 0.611 | 0.444 | 2.60 | 38.8 |
| `clouds` | fair-vanilla | 1029 | 0.601 | 0.413 | 1.90 | 57.2 |
| `clouds` | overcast-dynamic | 798 | 0.774 | 0.552 | 4.20 | 58.6 |
| `clouds` | overcast-vanilla | 886 | 0.677 | 0.539 | 2.79 | 46.0 |
| `clouds` | towers-dynamic | 836 | 0.745 | 0.546 | 3.52 | 60.8 |
| `clouds` | towers-vanilla | 896 | 0.679 | 0.515 | 2.81 | 38.9 |
| `crowd` | crowd-default | 805 | 0.807 | 0.873 | 3.60 | 44.0 |
| `crowd` | crowd-noprints | 865 | 0.767 | 0.776 | 4.26 | 58.2 |
| `crowd` | crowd-nobreath | 831 | 0.784 | 0.865 | 7.37 | 59.9 |
| `dust-devils` | devils-4 | 956 | 0.648 | 0.404 | 1.94 | 64.3 |
| `dust-devils` | devils-off | 1026 | 0.611 | 0.386 | 1.88 | 41.9 |
| `dust-devils` | devils-12 | 876 | 0.709 | 0.460 | 5.56 | 42.6 |
| `dust-low` | default | 829 | 0.844 | 0.406 | 4.21 | 49.8 |
| `dust-low` | low | 1039 | 0.647 | 0.352 | 2.58 | 44.8 |
| `fireflies` | fireflies-default | 624 | 1.258 | 0.530 | 5.05 | 60.9 |
| `fireflies` | fireflies-nolights | 749 | 1.017 | 0.466 | 2.84 | 37.9 |
| `fireflies` | fireflies-noglow | 636 | 1.236 | 0.502 | 3.38 | 72.5 |
| `fireflies` | fireflies-off | 750 | 1.014 | 0.447 | 2.62 | 39.0 |
| `firefly-bushes` | bushes-mod | 640 | 1.163 | 0.544 | 6.23 | 55.6 |
| `firefly-bushes` | bushes-nolights | 757 | 0.937 | 0.528 | 4.40 | 48.2 |
| `firefly-bushes` | bushes-vanilla | 660 | 1.056 | 0.473 | 6.39 | 42.0 |
| `firespouts` | firespouts-2 | 815 | 0.812 | 0.415 | 4.33 | 59.4 |
| `firespouts` | firespouts-off | 834 | 0.774 | 0.387 | 2.27 | 140.3 |
| `firespouts` | firespouts-6 | 686 | 1.060 | 0.629 | 5.70 | 45.7 |
| `frost` | frost-100 | 1080 | 0.617 | 0.411 | 1.57 | 39.1 |
| `frost` | frost-off | 1126 | 0.568 | 0.365 | 1.69 | 36.1 |
| `gpu-drops` | rain-medium-cpu | 600 | 1.197 | 0.810 | 5.93 | 64.0 |
| `gpu-drops` | rain-medium-gpu | 636 | 1.127 | 0.748 | 5.33 | 61.5 |
| `gpu-drops` | rain-high-cpu | 554 | 1.294 | 0.916 | 7.33 | 64.8 |
| `gpu-drops` | rain-high-gpu | 562 | 1.268 | 0.816 | 12.89 | 57.8 |
| `gpu-drops` | snow-high-cpu | 679 | 0.968 | 1.002 | 4.71 | 50.3 |
| `gpu-drops` | snow-high-gpu | 836 | 0.800 | 0.485 | 3.44 | 58.8 |
| `gpu-drops-wide` | rain-32-cpu | 396 | 1.697 | 1.508 | 7.79 | 62.1 |
| `gpu-drops-wide` | rain-32-gpu | 437 | 1.610 | 0.865 | 7.88 | 48.2 |
| `gpu-drops-wide` | snow-32-cpu | 384 | 1.098 | 2.189 | 6.15 | 40.6 |
| `gpu-drops-wide` | snow-32-gpu | 718 | 0.933 | 0.545 | 3.83 | 48.7 |
| `gpu-dust` | dust-14-cpu | 638 | 1.202 | 0.446 | 4.64 | 68.9 |
| `gpu-dust` | dust-14-gpu | 658 | 1.158 | 0.428 | 3.85 | 33.2 |
| `gpu-dust` | dust-20-cpu | 633 | 1.236 | 0.474 | 4.66 | 45.6 |
| `gpu-dust` | dust-20-gpu | 738 | 1.010 | 0.423 | 4.15 | 36.6 |
| `ground-fog-field` | still | 647 | 1.206 | 0.508 | 3.08 | 60.6 |
| `ground-fog-field` | flying | 989 | 0.701 | 0.341 | 1.86 | 45.6 |
| `heat-haze` | off | 1109 | 0.551 | 0.349 | 2.44 | 55.5 |
| `heat-haze` | on | 1089 | 0.599 | 0.350 | 1.55 | 37.6 |
| `heat-haze` | strong | 1093 | 0.601 | 0.337 | 1.83 | 44.8 |
| `heat-haze` | desert-sun | 1100 | 0.591 | 0.351 | 2.10 | 55.5 |
| `heat-haze` | desert-afternoon | 1061 | 0.617 | 0.366 | 2.35 | 39.2 |
| `heat-haze` | savanna-sun | 875 | 0.817 | 0.317 | 2.96 | 77.0 |
| `heat-haze` | lava-off | 849 | 0.812 | 0.643 | 3.42 | 56.0 |
| `heat-haze` | lava-on | 710 | 1.034 | 0.629 | 3.75 | 28.9 |
| `heat-haze` | lavafall-off | 888 | 0.766 | 0.570 | 2.67 | 56.5 |
| `heat-haze` | lavafall-on | 746 | 0.976 | 0.591 | 3.54 | 49.7 |
| `heat-haze` | ceiling-off | 880 | 0.776 | 0.592 | 3.33 | 51.9 |
| `heat-haze` | ceiling-on | 744 | 0.986 | 0.600 | 3.11 | 52.0 |
| `lightning` | lightning-on | 807 | 0.798 | 0.543 | 3.73 | 41.3 |
| `lightning` | lightning-off | 814 | 0.798 | 0.512 | 4.54 | 37.5 |
| `lightning` | noclouds-lightning-on | 917 | 0.704 | 0.492 | 3.17 | 38.4 |
| `lightning` | noclouds-lightning-off | 924 | 0.697 | 0.475 | 2.12 | 29.6 |
| `nether-haze` | wastes-off | 892 | 0.772 | 0.924 | 2.43 | 52.3 |
| `nether-haze` | wastes-on | 756 | 0.984 | 0.933 | 3.37 | 75.9 |
| `nether-haze` | deltas-off | 1128 | 0.573 | 0.300 | 1.73 | 31.8 |
| `nether-haze` | deltas-on | 992 | 0.701 | 0.321 | 1.93 | 33.9 |
| `nether-haze` | crimson-off | 782 | 0.974 | 0.465 | 2.15 | 62.5 |
| `nether-haze` | crimson-on | 714 | 1.090 | 0.493 | 2.44 | 66.8 |
| `performance-rest` | waterfall-default | 703 | 1.010 | 0.584 | 4.55 | 39.5 |
| `performance-rest` | waterfall-range32 | 720 | 0.992 | 0.573 | 4.04 | 37.3 |
| `performance-rest` | waterfall-range64 | 700 | 1.010 | 0.589 | 5.61 | 54.2 |
| `performance-rest` | waterfall-nolights | 731 | 0.965 | 0.569 | 4.12 | 55.1 |
| `performance-rest` | waterfall-nomist | 803 | 0.879 | 0.492 | 3.22 | 59.7 |
| `performance-rest` | crowd-range16 | 750 | 0.967 | 0.705 | 3.35 | 51.1 |
| `performance-rest` | crowd-range32 | 745 | 0.974 | 0.704 | 3.29 | 53.5 |
| `performance-rest` | crowd-range48 | 739 | 0.974 | 0.708 | 4.17 | 46.1 |
| `performance-rest` | dust-default | 735 | 1.012 | 0.445 | 3.56 | 54.6 |
| `performance-rest` | dust-range20 | 577 | 1.360 | 0.461 | 4.36 | 70.0 |
| `precipitation` | rain-low | 648 | 1.105 | 0.846 | 5.95 | 76.8 |
| `precipitation` | rain-medium | 640 | 1.122 | 0.830 | 4.90 | 53.8 |
| `precipitation` | rain-high | 594 | 1.192 | 0.806 | 5.85 | 60.4 |
| `precipitation` | snow-low | 916 | 0.734 | 0.470 | 3.08 | 56.4 |
| `precipitation` | snow-medium | 892 | 0.746 | 0.444 | 3.63 | 55.4 |
| `precipitation` | snow-high | 852 | 0.784 | 0.450 | 4.33 | 34.4 |
| `rainbow` | rainbow-both | 1120 | 0.575 | 0.402 | 2.17 | 59.5 |
| `rainbow` | rainbow-blocky | 1132 | 0.573 | 0.400 | 1.41 | 52.3 |
| `rainbow` | rainbow-off | 1134 | 0.562 | 0.385 | 1.44 | 52.3 |
| `rainbow` | rainbow-primary | 1125 | 0.571 | 0.398 | 1.85 | 68.4 |
| `screen-passes` | desert-off | 1059 | 0.572 | 0.385 | 1.69 | 55.0 |
| `screen-passes` | desert-on | 998 | 0.653 | 0.399 | 1.93 | 36.3 |
| `screen-passes` | desert-off-4k | 781 | 0.824 | 0.382 | 2.85 | 46.6 |
| `screen-passes` | desert-on-4k | 540 | 1.402 | 0.416 | 3.87 | 47.4 |
| `screen-passes` | stack-off | 619 | 1.160 | 0.607 | 4.97 | 51.6 |
| `screen-passes` | stack-on | 610 | 1.218 | 0.621 | 4.78 | 54.9 |
| `screen-passes` | stack-off-4k | 234 | 3.354 | 0.839 | 9.85 | 54.6 |
| `screen-passes` | stack-on-4k | 209 | 3.956 | 0.874 | 8.59 | 53.3 |
| `seasons` | summer-off | 825 | 0.852 | 0.526 | 3.45 | 38.0 |
| `seasons` | summer-on | 825 | 0.865 | 0.524 | 3.05 | 66.5 |
| `seasons` | autumn-off | 834 | 0.855 | 0.526 | 3.36 | 48.2 |
| `seasons` | autumn-on | 833 | 0.849 | 0.518 | 3.45 | 38.5 |
| `seasons` | winter-off | 836 | 0.853 | 0.538 | 2.62 | 52.1 |
| `seasons` | winter-on | 873 | 0.815 | 0.540 | 3.04 | 45.0 |
| `seasons` | winter-unthinned | 828 | 0.865 | 0.530 | 2.59 | 46.5 |
| `seasons` | dark-winter-off | 660 | 1.172 | 0.457 | 3.19 | 46.9 |
| `seasons` | dark-winter-on | 657 | 1.173 | 0.483 | 3.95 | 78.0 |
| `seasons` | gale-no-falling | 816 | 0.879 | 0.506 | 2.81 | 35.6 |
| `seasons` | gale-on | 802 | 0.879 | 0.512 | 3.29 | 53.6 |
| `seasons-far` | prime | 825 | 0.884 | 0.534 | 3.25 | 59.7 |
| `seasons-far` | winter-off | 850 | 0.846 | 0.501 | 2.31 | 53.7 |
| `seasons-far` | winter-on | 892 | 0.792 | 0.520 | 2.75 | 86.6 |
| `seasons-far` | turn-off | 843 | 0.854 | 0.542 | 2.69 | 66.2 |
| `seasons-far` | turn-on | 842 | 0.853 | 0.569 | 3.47 | 88.4 |
| `seasons-mesh` | prime | 978 | 0.647 | 0.339 | 4.03 | 108.4 |
| `seasons-mesh` | flying-off | 998 | 0.671 | 0.298 | 1.94 | 32.4 |
| `seasons-mesh` | flying-on | 995 | 0.665 | 0.318 | 2.88 | 54.8 |
| `seasons-mesh` | turn-off | 852 | 0.844 | 0.384 | 2.67 | 49.0 |
| `seasons-mesh` | turn-on | 852 | 0.841 | 0.430 | 2.08 | 48.9 |
| `shore` | calm-waves | 874 | 0.768 | 0.423 | 2.58 | 67.2 |
| `shore` | calm-off | 914 | 0.750 | 0.428 | 2.52 | 44.2 |
| `shore` | storm-waves | 560 | 1.194 | 0.629 | 5.98 | 57.7 |
| `shore` | storm-off | 664 | 1.043 | 0.530 | 5.15 | 30.3 |
| `snowspouts` | snowspouts-4 | 925 | 0.725 | 0.493 | 3.74 | 59.7 |
| `snowspouts` | snowspouts-off | 1064 | 0.623 | 0.413 | 2.90 | 39.0 |
| `snowspouts` | snowspouts-12 | 742 | 0.921 | 0.580 | 3.66 | 47.7 |
| `swamp-fog` | off | 1014 | 0.673 | 0.402 | 2.17 | 50.6 |
| `swamp-fog` | fast | 850 | 0.850 | 0.442 | 2.29 | 58.0 |
| `swamp-fog` | fancy | 734 | 1.042 | 0.469 | 4.04 | 59.3 |
| `swamp-fog` | fabulous | 442 | 1.931 | 0.491 | 4.32 | 61.2 |
| `waterspouts` | spouts-2 | 830 | 0.843 | 0.471 | 3.56 | 55.8 |
| `waterspouts` | spouts-off | 894 | 0.780 | 0.441 | 2.17 | 66.8 |
| `waterspouts` | spouts-6 | 746 | 0.944 | 0.464 | 4.45 | 64.7 |
| `wisps` | wisps-2 | 671 | 1.116 | 0.499 | 4.07 | 39.5 |
| `wisps` | wisps-off | 675 | 1.107 | 0.467 | 4.63 | 34.5 |
| `wisps` | wisps-6 | 774 | 0.925 | 0.433 | 3.21 | 63.1 |

## Results, 2026-12-12: shared column ring (5.4.0)

The ground fog, heat haze and precipitation columns moved onto one `lib/scanner/ColumnRing`. Precipitation no longer
goes through every slot of its disc each tick, and ground fog no longer goes through every slot when any column is
flagged. NeoForge, the machine above, on `bffa5ee8` with the change and without it, the same session, two repeats of
`precipitation.json` and three of `ground-fog-field.json` each (after: `precipitation-20261212-212232`,
`ground-fog-field-20261212-213841`; before: `precipitation-20261212-214532`, `ground-fog-field-20261212-220141`).

| handler, ms a tick | rain low | rain medium | rain high | snow low | snow medium | snow high | fog still | fog flying |
|--------------------|----------|-------------|-----------|----------|-------------|-----------|-----------|------------|
| before             | 0.085    | 0.118       | 0.208     | 0.074    | 0.106       | 0.179     | 0.018     | 0.069      |
| after              | 0.084    | 0.112       | 0.190     | 0.068    | 0.094       | 0.161     | 0.021     | 0.068      |

Precipitation's handler was cheaper in all six scenes, by up to 0.018 ms at High, where the disc is largest (radius 20).
Ground fog was unchanged within what separates launches: the still scene's 3 microseconds are what the entity effect
handler, which the change doesn't touch, moved between the same two runs. The frame times differed between the sessions in both directions
and say nothing about the change.

What the columns' refresh is of the precipitation handler, standing still (the same session, `precipitation.json` with
one repeat and a temporary timer around `PrecipitationColumns.refresh`, removed after; `precip-columns-20261212-222849`).
Each tick it looks up a tenth of the disc's columns again (`REFRESH_TICKS`), about 0.3 microseconds a column, and
asks what falls in about one in ten of them:

| range | columns a tick | refresh, us a tick | handler, rain / snow, ms a tick | refresh's share, rain / snow |
|-------|----------------|--------------------|---------------------------------|------------------------------|
| 10    | 55             | 18                 | 0.091 / 0.079                   | 20% / 22%                    |
| 14    | 75             | 21-23              | 0.114 / 0.104                   | 18% / 22%                    |
| 20    | 171            | 44-49              | 0.189 / 0.166                   | 23% / 30%                    |

Refreshing only the columns a block change, chunk or light change flags (as the ground fog and heat haze do), with a
slow pass for the rest, would save most of that: 0.02 to 0.05 ms a tick. Not built as of 2026-12-12. It is small beside the
cloud handler's 0.24, and the season turning and the camera's height (what falls and its light are taken there) would need
their own triggers.

## Results, 2026-12-14: NeoForge chain at 35% GPU clock (5.4.0)

What the effects cost on a slower card, for the settings advisor's low-end numbers. The RX 7600's maximum clock was set
to 35% in Adrenalin's global tuning (Performance, Tuning; a game profile does nothing here, as it applies only to its own
`.exe` and bench runs are the JDK's `java.exe`). At 35%, the 4K screen-pass scenes ran about twice as slow
(`clock-check-20261213-123803`), which is a GTX 980's speed on paper. Memory clock and VRAM stay the RX 7600's, and
nothing of NVIDIA's driver is in it: an approximation, not the card. Compare these runs only with each other, or as
below with the full-speed chain of 2026-12-10, effect against off run.

5.4.0 on NeoForge, OpenGL, commit `3e45f50a` on `OreCruncher/26.3-5.4.0`, a clean tree, the same world (seed 20261208),
settings and scenarios as the 2026-12-10 chain. `bench-chain.py` overnight: 32 scenarios, 5.6 hours, every one finished
the first time. Left out as before: the scenarios needing sound or for listening and looking, `compat.json`,
`item-dump.json` and `gc.json`. Results in `neoforge/run-bench/bench-results/<scenario>-20261213-<time>` and
`-20261214-<time>`, chain log in `build/bench-chain/20261213-221909`.

### What a slower card pays for each effect

Frame GPU and CPU over the off run in the same chain, ms a frame, means of the two repeats; fps is the effect's run.
Pairs that differ by under 0.03 ms at full speed are within the spread between runs and say little either way.

| Scenario | Run | Against | Full GPU ms | 35% GPU ms | Full CPU ms | 35% CPU ms | Full fps | 35% fps |
|---|---|---|---:|---:|---:|---:|---:|---:|
| `apparitions` | apparitions-1 | apparitions-off | +0.023 | +0.015 | +0.054 | +0.037 | 732 | 506 |
| `aurora` | realistic-fancy | aurora-off | +0.334 | +0.611 | -0.002 | +0.032 | 1080 | 774 |
| `aurora` | realistic-fast | aurora-off | +0.182 | +0.255 | -0.006 | +0.023 | 1268 | 1083 |
| `aurora` | classic-default | aurora-off | +0.028 | +0.060 | +0.148 | +0.107 | 1532 | 1377 |
| `aurora-cinematic` | realistic-fancy | aurora-off | +0.299 | +0.640 | +0.017 | +0.025 | 1195 | 768 |
| `aurora-cinematic` | cinematic-fancy | aurora-off | +5.862 | +13.878 | +0.049 | +0.182 | 154 | 67 |
| `aurora-cinematic` | cinematic-fast | aurora-off | +1.526 | +3.960 | +0.025 | +0.066 | 495 | 220 |
| `aurora-cinematic` | cinematic-overhead | aurora-off | +6.324 | +14.920 | +0.054 | +0.181 | 142 | 62 |
| `boats` | wake | off | +0.053 | +0.008 | +0.040 | +0.029 | 907 | 604 |
| `burning-lights` | burning-default | burning-noflames | +0.074 | +0.154 | +0.069 | +0.063 | 660 | 424 |
| `clouds` | overcast-dynamic | overcast-vanilla | +0.097 | +0.129 | +0.013 | +0.050 | 798 | 778 |
| `clouds` | towers-dynamic | towers-vanilla | +0.066 | +0.082 | +0.031 | +0.019 | 836 | 824 |
| `crowd` | crowd-default | crowd-noprints | +0.040 | -0.008 | +0.097 | +0.049 | 805 | 720 |
| `dust-devils` | devils-4 | devils-off | +0.037 | +0.202 | +0.018 | +0.110 | 956 | 738 |
| `dust-low` | default | low | +0.197 | +1.164 | +0.054 | +0.148 | 829 | 358 |
| `fireflies` | fireflies-default | fireflies-off | +0.244 | +0.577 | +0.083 | +0.171 | 624 | 334 |
| `fireflies` | fireflies-noglow | fireflies-off | +0.222 | +0.556 | +0.055 | +0.059 | 636 | 369 |
| `firefly-bushes` | bushes-mod | bushes-nolights | +0.226 | +0.630 | +0.016 | +0.144 | 640 | 354 |
| `firespouts` | firespouts-2 | firespouts-off | +0.038 | +0.192 | +0.028 | +0.059 | 815 | 575 |
| `frost` | frost-100 | frost-off | +0.049 | +0.272 | +0.046 | +0.052 | 1080 | 639 |
| `gpu-drops` | rain-high-gpu | rain-high-cpu | -0.026 | -0.023 | -0.100 | -0.137 | 562 | 418 |
| `gpu-drops` | snow-high-gpu | snow-high-cpu | -0.168 | -0.034 | -0.517 | -0.552 | 836 | 646 |
| `gpu-drops-wide` | rain-32-gpu | rain-32-cpu | -0.087 | -0.069 | -0.643 | -0.413 | 437 | 340 |
| `gpu-drops-wide` | snow-32-gpu | snow-32-cpu | -0.165 | -0.085 | -1.644 | -1.635 | 718 | 596 |
| `gpu-dust` | dust-20-gpu | dust-20-cpu | -0.226 | +0.329 | -0.051 | +0.004 | 738 | 336 |
| `heat-haze` | on | off | +0.048 | +0.226 | +0.001 | -0.012 | 1089 | 811 |
| `heat-haze` | lava-on | lava-off | +0.222 | +0.554 | -0.014 | +0.034 | 710 | 423 |
| `heat-haze` | lavafall-on | lavafall-off | +0.210 | +0.538 | +0.021 | +0.027 | 746 | 448 |
| `heat-haze` | ceiling-on | ceiling-off | +0.210 | +0.542 | +0.008 | +0.027 | 744 | 447 |
| `lightning` | lightning-on | lightning-off | +0.000 | +0.005 | +0.031 | +0.015 | 807 | 722 |
| `nether-haze` | wastes-on | wastes-off | +0.212 | +0.551 | +0.009 | +0.022 | 756 | 475 |
| `nether-haze` | deltas-on | deltas-off | +0.128 | +0.523 | +0.021 | +0.017 | 992 | 578 |
| `nether-haze` | crimson-on | crimson-off | +0.116 | +0.252 | +0.028 | +0.038 | 714 | 464 |
| `performance-rest` | waterfall-default | waterfall-nomist | +0.131 | +0.197 | +0.092 | +0.084 | 703 | 444 |
| `performance-rest` | dust-range20 | dust-default | +0.348 | -0.437 | +0.016 | -0.049 | 577 | 439 |
| `precipitation` | rain-high | rain-low | +0.087 | +0.009 | -0.040 | -0.108 | 594 | 398 |
| `precipitation` | snow-high | snow-low | +0.050 | +0.010 | -0.020 | +0.000 | 852 | 634 |
| `rainbow` | rainbow-both | rainbow-off | +0.013 | +0.080 | +0.017 | +0.011 | 1120 | 864 |
| `screen-passes` | desert-on | desert-off | +0.081 | +0.264 | +0.014 | +0.018 | 998 | 805 |
| `screen-passes` | desert-on-4k | desert-off-4k | +0.578 | +1.036 | +0.034 | +0.053 | 540 | 318 |
| `screen-passes` | stack-on | stack-off | +0.058 | +0.283 | +0.014 | +0.016 | 610 | 332 |
| `screen-passes` | stack-on-4k | stack-off-4k | +0.602 | +0.958 | +0.035 | +0.043 | 209 | 118 |
| `seasons` | winter-on | winter-off | -0.038 | -0.026 | +0.002 | +0.002 | 873 | 521 |
| `seasons-far` | turn-on | turn-off | -0.001 | +0.003 | +0.027 | +0.111 | 842 | 429 |
| `shore` | calm-waves | calm-off | +0.018 | -0.003 | -0.005 | +0.019 | 874 | 607 |
| `shore` | storm-waves | storm-off | +0.151 | +0.037 | +0.099 | +0.069 | 560 | 484 |
| `snowspouts` | snowspouts-4 | snowspouts-off | +0.102 | +0.019 | +0.080 | +0.011 | 925 | 666 |
| `swamp-fog` | fast | off | +0.177 | +0.481 | +0.040 | +0.028 | 850 | 458 |
| `swamp-fog` | fancy | off | +0.369 | +0.903 | +0.067 | +0.048 | 734 | 375 |
| `swamp-fog` | fabulous | off | +1.258 | +2.745 | +0.089 | +0.072 | 442 | 206 |
| `waterspouts` | spouts-2 | spouts-off | +0.063 | +0.263 | +0.030 | +0.180 | 830 | 386 |
| `wisps` | wisps-2 | wisps-off | +0.009 | +0.123 | +0.032 | +0.052 | 671 | 407 |

- **The game's own frame barely slows.** Vanilla clouds' scenes read 0.60-0.68 ms GPU at full speed and 0.64-0.73 at
  35%. What slows is our fill-heavy passes, 2-6 times: the screen passes, ground fog, the auroras, the firefly lights,
  heat haze. Across all 149 labels the frame GPU went up by a median 1.65 times, frame CPU not at all (0.96).
- **The cinematic aurora** is the one a GTX 980 can't carry: 13.9 ms over its off run at Fancy (67 fps), 4.0 at Fast
  (220 fps), against 5.9 and 1.5 at full speed.
- **Dust made on the GPU turns slower than dust made on the CPU.** `- Dust on the GPU` went from 0.50 to 1.76 ms at
  range 20 and 0.66 to 1.55 at 14, while the CPU-built drops went from 0.76 to 1.50 and 0.73 to 0.98. At full speed the
  GPU path saved 0.23 ms a frame at range 20; at 35% it costs 0.33 more. The dust storm's default against Low,
  0.20 ms at full speed, is 1.16 here (358 fps against 626). The GPU dust is bound by the card's shading, the CPU path
  by the CPU, which this run didn't slow. On a slow card, Low dust (or the CPU path) is the advice.
- **Ground fog**: Fabulous 2.7 ms over off (206 fps), Fancy 0.9, Fast 0.5. **Heat haze and nether haze**, 0.23-0.55 ms.
  The **realistic aurora** at Fancy, 0.61-0.64 ms. **Fireflies** and **firefly bushes** with lights, 0.58-0.63 ms.
- Rain and snow made on the GPU still cost less than on the CPU, and weather, seasons, wakes, beach waves, lightning and
  footprints stay within the spread.
- Longest frames were 10-40 ms this session, against 30-115 in the 2026-12-10 chain: the session's, as noted there.

### The 35% baseline, label by label

Frame GPU and CPU are ms a frame, means of the two repeats; the 2026-12-10 chain's frame GPU beside them for the ratio.

| Scenario | Run | fps | Frame GPU ms | Full GPU ms | Ratio | Frame CPU ms | p95 worst ms | Longest ms |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| `apparitions` | apparitions-1 | 506 | 1.558 | 1.006 | 1.55 | 0.498 | 3.59 | 22.5 |
| `apparitions` | apparitions-off | 514 | 1.543 | 0.983 | 1.57 | 0.461 | 3.53 | 19.6 |
| `apparitions` | apparitions-3 | 644 | 1.162 | 0.767 | 1.51 | 0.435 | 2.19 | 15.9 |
| `aurora` | realistic-fancy | 774 | 0.917 | 0.597 | 1.54 | 0.170 | 1.73 | 26.5 |
| `aurora` | realistic-fast | 1083 | 0.561 | 0.445 | 1.26 | 0.161 | 1.15 | 10.0 |
| `aurora` | classic-default | 1377 | 0.366 | 0.291 | 1.26 | 0.245 | 0.99 | 23.7 |
| `aurora` | classic-bands1 | 1392 | 0.359 | 0.285 | 1.26 | 0.214 | 1.05 | 19.8 |
| `aurora` | aurora-off | 1514 | 0.306 | 0.263 | 1.16 | 0.138 | 0.89 | 20.6 |
| `aurora-cinematic` | realistic-fancy | 768 | 0.999 | 0.557 | 1.79 | 0.171 | 1.66 | 18.1 |
| `aurora-cinematic` | cinematic-fancy | 67 | 14.237 | 6.120 | 2.33 | 0.328 | 17.52 | 22.7 |
| `aurora-cinematic` | cinematic-fast | 220 | 4.319 | 1.784 | 2.42 | 0.212 | 6.12 | 22.2 |
| `aurora-cinematic` | aurora-off | 1476 | 0.359 | 0.258 | 1.39 | 0.146 | 0.98 | 19.9 |
| `aurora-cinematic` | cinematic-overhead | 62 | 15.279 | 6.582 | 2.32 | 0.327 | 18.68 | 25.8 |
| `boats` | wake | 604 | 1.192 | 0.750 | 1.59 | 0.455 | 2.95 | 19.6 |
| `boats` | wake-nofoam | 604 | 1.200 | 0.739 | 1.62 | 0.459 | 4.82 | 15.1 |
| `boats` | off | 619 | 1.184 | 0.697 | 1.70 | 0.426 | 3.44 | 18.3 |
| `burning-lights` | burning-default | 424 | 1.896 | 1.101 | 1.72 | 0.648 | 5.00 | 20.1 |
| `burning-lights` | burning-nolights | 452 | 1.769 | 1.043 | 1.70 | 0.618 | 4.22 | 36.7 |
| `burning-lights` | burning-noflames | 464 | 1.742 | 1.027 | 1.70 | 0.585 | 3.75 | 13.4 |
| `clouds` | fair-dynamic | 975 | 0.663 | 0.611 | 1.09 | 0.304 | 1.29 | 33.6 |
| `clouds` | fair-vanilla | 1009 | 0.642 | 0.601 | 1.07 | 0.292 | 1.13 | 19.6 |
| `clouds` | overcast-dynamic | 778 | 0.855 | 0.774 | 1.10 | 0.388 | 1.89 | 12.9 |
| `clouds` | overcast-vanilla | 910 | 0.726 | 0.677 | 1.07 | 0.338 | 1.36 | 11.7 |
| `clouds` | towers-dynamic | 824 | 0.811 | 0.745 | 1.09 | 0.360 | 1.50 | 8.6 |
| `clouds` | towers-vanilla | 906 | 0.729 | 0.679 | 1.07 | 0.341 | 1.49 | 23.2 |
| `crowd` | crowd-default | 720 | 0.939 | 0.807 | 1.16 | 0.827 | 2.24 | 19.1 |
| `crowd` | crowd-noprints | 716 | 0.947 | 0.767 | 1.23 | 0.778 | 2.77 | 66.3 |
| `crowd` | crowd-nobreath | 783 | 0.835 | 0.784 | 1.07 | 0.807 | 2.09 | 8.6 |
| `dust-devils` | devils-4 | 738 | 0.924 | 0.648 | 1.43 | 0.440 | 1.95 | 17.9 |
| `dust-devils` | devils-off | 911 | 0.722 | 0.611 | 1.18 | 0.330 | 1.42 | 9.2 |
| `dust-devils` | devils-12 | 549 | 1.262 | 0.709 | 1.78 | 0.648 | 4.16 | 21.1 |
| `dust-low` | default | 358 | 2.418 | 0.844 | 2.86 | 0.511 | 5.84 | 37.2 |
| `dust-low` | low | 626 | 1.254 | 0.647 | 1.94 | 0.363 | 3.57 | 24.3 |
| `fireflies` | fireflies-default | 334 | 2.309 | 1.258 | 1.84 | 0.605 | 5.69 | 22.5 |
| `fireflies` | fireflies-nolights | 465 | 1.747 | 1.017 | 1.72 | 0.467 | 3.80 | 11.8 |
| `fireflies` | fireflies-noglow | 369 | 2.288 | 1.236 | 1.85 | 0.493 | 5.06 | 32.4 |
| `fireflies` | fireflies-off | 472 | 1.732 | 1.014 | 1.71 | 0.434 | 3.48 | 8.7 |
| `firefly-bushes` | bushes-mod | 354 | 2.087 | 1.163 | 1.79 | 0.635 | 5.71 | 22.5 |
| `firefly-bushes` | bushes-nolights | 524 | 1.457 | 0.937 | 1.55 | 0.491 | 4.44 | 24.7 |
| `firefly-bushes` | bushes-vanilla | 502 | 1.458 | 1.056 | 1.38 | 0.474 | 4.97 | 28.9 |
| `firespouts` | firespouts-2 | 575 | 1.315 | 0.812 | 1.62 | 0.389 | 4.14 | 32.3 |
| `firespouts` | firespouts-off | 648 | 1.123 | 0.774 | 1.45 | 0.330 | 3.50 | 25.0 |
| `firespouts` | firespouts-6 | 378 | 2.248 | 1.060 | 2.12 | 0.634 | 9.16 | 36.0 |
| `frost` | frost-100 | 639 | 1.161 | 0.617 | 1.88 | 0.403 | 2.62 | 29.6 |
| `frost` | frost-off | 784 | 0.889 | 0.568 | 1.57 | 0.351 | 2.04 | 19.8 |
| `gpu-drops` | rain-medium-cpu | 422 | 1.874 | 1.197 | 1.57 | 0.643 | 6.19 | 20.6 |
| `gpu-drops` | rain-medium-gpu | 428 | 1.867 | 1.127 | 1.66 | 0.583 | 4.88 | 18.1 |
| `gpu-drops` | rain-high-cpu | 414 | 1.908 | 1.294 | 1.47 | 0.746 | 5.33 | 17.2 |
| `gpu-drops` | rain-high-gpu | 418 | 1.885 | 1.268 | 1.49 | 0.609 | 5.20 | 19.3 |
| `gpu-drops` | snow-high-cpu | 628 | 1.175 | 0.968 | 1.21 | 0.935 | 3.08 | 11.7 |
| `gpu-drops` | snow-high-gpu | 646 | 1.141 | 0.800 | 1.43 | 0.383 | 2.44 | 24.5 |
| `gpu-drops-wide` | rain-32-cpu | 327 | 2.048 | 1.697 | 1.21 | 1.355 | 7.75 | 28.7 |
| `gpu-drops-wide` | rain-32-gpu | 340 | 1.979 | 1.610 | 1.23 | 0.942 | 7.37 | 23.0 |
| `gpu-drops-wide` | snow-32-cpu | 401 | 1.266 | 1.098 | 1.15 | 2.108 | 5.44 | 14.6 |
| `gpu-drops-wide` | snow-32-gpu | 596 | 1.181 | 0.933 | 1.27 | 0.473 | 3.46 | 27.3 |
| `gpu-dust` | dust-14-cpu | 462 | 1.736 | 1.202 | 1.44 | 0.445 | 4.90 | 20.3 |
| `gpu-dust` | dust-14-gpu | 355 | 2.370 | 1.158 | 2.05 | 0.461 | 5.19 | 13.7 |
| `gpu-dust` | dust-20-cpu | 380 | 2.250 | 1.236 | 1.82 | 0.477 | 5.38 | 35.0 |
| `gpu-dust` | dust-20-gpu | 336 | 2.579 | 1.010 | 2.55 | 0.481 | 5.75 | 10.1 |
| `ground-fog-field` | still | 354 | 2.253 | 1.206 | 1.87 | 0.607 | 5.19 | 25.5 |
| `ground-fog-field` | flying | 623 | 1.211 | 0.701 | 1.73 | 0.373 | 2.40 | 25.1 |
| `heat-haze` | off | 998 | 0.621 | 0.551 | 1.13 | 0.337 | 1.89 | 17.8 |
| `heat-haze` | on | 811 | 0.847 | 0.599 | 1.41 | 0.325 | 1.58 | 13.2 |
| `heat-haze` | strong | 794 | 0.875 | 0.601 | 1.46 | 0.333 | 1.64 | 27.3 |
| `heat-haze` | desert-sun | 770 | 0.911 | 0.591 | 1.54 | 0.336 | 2.75 | 19.6 |
| `heat-haze` | desert-afternoon | 770 | 0.918 | 0.617 | 1.49 | 0.336 | 1.65 | 21.4 |
| `heat-haze` | savanna-sun | 531 | 1.493 | 0.817 | 1.83 | 0.314 | 2.54 | 11.0 |
| `heat-haze` | lava-off | 560 | 1.355 | 0.812 | 1.67 | 0.614 | 3.96 | 24.9 |
| `heat-haze` | lava-on | 423 | 1.909 | 1.034 | 1.85 | 0.648 | 4.27 | 16.1 |
| `heat-haze` | lavafall-off | 600 | 1.254 | 0.766 | 1.64 | 0.564 | 3.31 | 18.6 |
| `heat-haze` | lavafall-on | 448 | 1.792 | 0.976 | 1.84 | 0.591 | 3.73 | 7.4 |
| `heat-haze` | ceiling-off | 598 | 1.260 | 0.776 | 1.62 | 0.565 | 2.55 | 8.1 |
| `heat-haze` | ceiling-on | 447 | 1.802 | 0.986 | 1.83 | 0.592 | 4.21 | 9.1 |
| `lightning` | lightning-on | 722 | 0.895 | 0.798 | 1.12 | 0.519 | 2.69 | 28.7 |
| `lightning` | lightning-off | 730 | 0.890 | 0.798 | 1.12 | 0.504 | 3.33 | 15.8 |
| `lightning` | noclouds-lightning-on | 800 | 0.815 | 0.704 | 1.16 | 0.459 | 3.98 | 39.1 |
| `lightning` | noclouds-lightning-off | 798 | 0.821 | 0.697 | 1.18 | 0.458 | 1.77 | 29.0 |
| `nether-haze` | wastes-off | 656 | 1.121 | 0.772 | 1.45 | 0.855 | 2.42 | 20.0 |
| `nether-haze` | wastes-on | 475 | 1.672 | 0.984 | 1.70 | 0.877 | 3.28 | 24.4 |
| `nether-haze` | deltas-off | 846 | 0.812 | 0.573 | 1.42 | 0.299 | 2.86 | 10.9 |
| `nether-haze` | deltas-on | 578 | 1.335 | 0.701 | 1.90 | 0.316 | 3.11 | 11.8 |
| `nether-haze` | crimson-off | 525 | 1.517 | 0.974 | 1.56 | 0.482 | 3.28 | 9.3 |
| `nether-haze` | crimson-on | 464 | 1.769 | 1.090 | 1.62 | 0.520 | 3.80 | 18.8 |
| `performance-rest` | waterfall-default | 444 | 1.780 | 1.010 | 1.76 | 0.552 | 6.52 | 21.1 |
| `performance-rest` | waterfall-range32 | 446 | 1.786 | 0.992 | 1.80 | 0.531 | 4.90 | 15.7 |
| `performance-rest` | waterfall-range64 | 442 | 1.790 | 1.010 | 1.77 | 0.530 | 5.26 | 14.3 |
| `performance-rest` | waterfall-nolights | 449 | 1.772 | 0.965 | 1.84 | 0.528 | 4.23 | 15.8 |
| `performance-rest` | waterfall-nomist | 500 | 1.583 | 0.879 | 1.80 | 0.468 | 3.01 | 11.7 |
| `performance-rest` | crowd-range16 | 464 | 1.740 | 0.967 | 1.80 | 0.665 | 3.99 | 19.8 |
| `performance-rest` | crowd-range32 | 464 | 1.747 | 0.974 | 1.79 | 0.663 | 3.98 | 31.9 |
| `performance-rest` | crowd-range48 | 461 | 1.759 | 0.974 | 1.81 | 0.675 | 3.90 | 13.9 |
| `performance-rest` | dust-default | 364 | 2.314 | 1.012 | 2.29 | 0.475 | 4.99 | 37.8 |
| `performance-rest` | dust-range20 | 439 | 1.877 | 1.360 | 1.38 | 0.426 | 4.63 | 17.3 |
| `precipitation` | rain-low | 375 | 1.893 | 1.105 | 1.71 | 0.951 | 6.46 | 25.2 |
| `precipitation` | rain-medium | 386 | 1.902 | 1.122 | 1.70 | 0.865 | 6.04 | 24.9 |
| `precipitation` | rain-high | 398 | 1.902 | 1.192 | 1.60 | 0.843 | 6.06 | 14.4 |
| `precipitation` | snow-low | 648 | 1.120 | 0.734 | 1.53 | 0.433 | 4.90 | 14.1 |
| `precipitation` | snow-medium | 642 | 1.123 | 0.746 | 1.51 | 0.420 | 2.75 | 19.5 |
| `precipitation` | snow-high | 634 | 1.130 | 0.784 | 1.44 | 0.433 | 2.77 | 14.8 |
| `rainbow` | rainbow-both | 864 | 0.798 | 0.575 | 1.39 | 0.302 | 2.42 | 18.4 |
| `rainbow` | rainbow-blocky | 853 | 0.818 | 0.573 | 1.43 | 0.300 | 1.51 | 11.8 |
| `rainbow` | rainbow-off | 932 | 0.718 | 0.562 | 1.28 | 0.291 | 1.32 | 30.5 |
| `rainbow` | rainbow-primary | 864 | 0.796 | 0.571 | 1.39 | 0.307 | 2.05 | 47.2 |
| `screen-passes` | desert-off | 1024 | 0.623 | 0.572 | 1.09 | 0.262 | 1.56 | 19.9 |
| `screen-passes` | desert-on | 805 | 0.887 | 0.653 | 1.36 | 0.280 | 1.46 | 17.1 |
| `screen-passes` | desert-off-4k | 508 | 1.349 | 0.824 | 1.64 | 0.285 | 3.00 | 22.2 |
| `screen-passes` | desert-on-4k | 318 | 2.385 | 1.402 | 1.70 | 0.338 | 5.36 | 23.3 |
| `screen-passes` | stack-off | 358 | 2.106 | 1.160 | 1.82 | 0.488 | 5.67 | 21.1 |
| `screen-passes` | stack-on | 332 | 2.389 | 1.218 | 1.96 | 0.504 | 5.94 | 22.6 |
| `screen-passes` | stack-off-4k | 131 | 6.498 | 3.354 | 1.94 | 0.620 | 11.08 | 27.0 |
| `screen-passes` | stack-on-4k | 118 | 7.456 | 3.956 | 1.88 | 0.663 | 11.83 | 35.9 |
| `seasons` | summer-off | 444 | 1.578 | 0.852 | 1.85 | 0.587 | 4.47 | 19.4 |
| `seasons` | summer-on | 506 | 1.546 | 0.865 | 1.79 | 0.514 | 3.22 | 13.0 |
| `seasons` | autumn-off | 510 | 1.542 | 0.855 | 1.80 | 0.506 | 3.29 | 17.2 |
| `seasons` | autumn-on | 462 | 1.564 | 0.849 | 1.84 | 0.566 | 3.99 | 40.2 |
| `seasons` | winter-off | 502 | 1.545 | 0.853 | 1.81 | 0.512 | 3.39 | 19.2 |
| `seasons` | winter-on | 521 | 1.519 | 0.815 | 1.86 | 0.514 | 3.26 | 15.5 |
| `seasons` | winter-unthinned | 480 | 1.681 | 0.865 | 1.94 | 0.504 | 3.72 | 8.4 |
| `seasons` | dark-winter-off | 398 | 2.118 | 1.172 | 1.81 | 0.459 | 4.03 | 13.1 |
| `seasons` | dark-winter-on | 384 | 2.202 | 1.173 | 1.88 | 0.465 | 4.18 | 20.3 |
| `seasons` | gale-no-falling | 502 | 1.591 | 0.879 | 1.81 | 0.487 | 3.34 | 24.0 |
| `seasons` | gale-on | 498 | 1.583 | 0.879 | 1.80 | 0.481 | 4.49 | 15.3 |
| `seasons-far` | prime | 504 | 1.542 | 0.884 | 1.74 | 0.520 | 4.90 | 30.9 |
| `seasons-far` | winter-off | 434 | 1.557 | 0.846 | 1.84 | 0.684 | 4.62 | 25.6 |
| `seasons-far` | winter-on | 502 | 1.521 | 0.792 | 1.92 | 0.534 | 4.23 | 15.8 |
| `seasons-far` | turn-off | 446 | 1.552 | 0.854 | 1.82 | 0.623 | 4.63 | 18.8 |
| `seasons-far` | turn-on | 429 | 1.555 | 0.853 | 1.82 | 0.734 | 5.45 | 66.4 |
| `seasons-mesh` | prime | 756 | 0.908 | 0.647 | 1.40 | 0.398 | 4.15 | 34.7 |
| `seasons-mesh` | flying-off | 706 | 1.014 | 0.671 | 1.51 | 0.333 | 2.51 | 24.3 |
| `seasons-mesh` | flying-on | 696 | 1.032 | 0.665 | 1.55 | 0.332 | 2.35 | 23.1 |
| `seasons-mesh` | turn-off | 472 | 1.496 | 0.844 | 1.77 | 0.514 | 5.02 | 41.9 |
| `seasons-mesh` | turn-on | 518 | 1.493 | 0.841 | 1.78 | 0.481 | 3.49 | 16.3 |
| `shore` | calm-waves | 607 | 1.163 | 0.768 | 1.51 | 0.445 | 4.45 | 51.9 |
| `shore` | calm-off | 605 | 1.166 | 0.750 | 1.55 | 0.426 | 4.28 | 29.1 |
| `shore` | storm-waves | 484 | 1.380 | 1.194 | 1.16 | 0.652 | 6.02 | 33.5 |
| `shore` | storm-off | 512 | 1.343 | 1.043 | 1.29 | 0.583 | 5.02 | 11.4 |
| `snowspouts` | snowspouts-4 | 666 | 1.089 | 0.725 | 1.50 | 0.355 | 2.05 | 18.0 |
| `snowspouts` | snowspouts-off | 668 | 1.070 | 0.623 | 1.72 | 0.344 | 2.63 | 28.9 |
| `snowspouts` | snowspouts-12 | 622 | 1.123 | 0.921 | 1.22 | 0.389 | 4.85 | 56.6 |
| `swamp-fog` | off | 630 | 1.151 | 0.673 | 1.71 | 0.336 | 3.54 | 44.5 |
| `swamp-fog` | fast | 458 | 1.632 | 0.850 | 1.92 | 0.364 | 4.05 | 19.7 |
| `swamp-fog` | fancy | 375 | 2.054 | 1.042 | 1.97 | 0.384 | 4.88 | 20.4 |
| `swamp-fog` | fabulous | 206 | 3.896 | 1.931 | 2.02 | 0.408 | 6.91 | 40.8 |
| `waterspouts` | spouts-2 | 386 | 1.633 | 0.843 | 1.94 | 0.677 | 7.64 | 25.3 |
| `waterspouts` | spouts-off | 532 | 1.370 | 0.780 | 1.76 | 0.497 | 3.64 | 22.3 |
| `waterspouts` | spouts-6 | 370 | 1.938 | 0.944 | 2.05 | 0.652 | 6.76 | 26.5 |
| `wisps` | wisps-2 | 407 | 1.846 | 1.116 | 1.65 | 0.432 | 4.66 | 26.0 |
| `wisps` | wisps-off | 477 | 1.723 | 1.107 | 1.56 | 0.380 | 2.83 | 14.7 |
| `wisps` | wisps-6 | 512 | 1.582 | 0.925 | 1.71 | 0.354 | 3.35 | 16.2 |


## Measured, 2026-12-14: reverb tail length against Sound Physics

Reverb Tail Length and Reverb Level (`enhancedSounds.reverbTailLength`, `reverbLevel`, 50-400%) multiply every
reverb's decay time (at least OpenAL's 0.1 s) and gain (at most 1) (`Efx.decayTime`, `Efx.gain`). Impulse responses
rendered through OpenAL Soft 1.25.2 (LWJGL 3.4.3's) with the 1.12.2 repository's `scripts/reverb-ir` (`render_ir.py`,
`compare.py`), decay from -5 to -25 dB x3, against Sound Physics Remastered's EAX settings as it sets them (density,
diffusion, HF ratio, reflections and late gains; no echo):

| Reverb (ours) | Sound Physics Remastered | Ours 100% | 110% | 125% | 150% | 200% |
|---|---|---|---|---|---|---|
| 4.142 s | 3.50 s | 3.50 s | 3.85 | 4.38 | 5.31 | 7.16 |
| 1.68 s | 1.37 s | 1.29 s | 1.45 | 1.66 | 2.03 | 2.77 |
| 0.55 s | 0.44 s | 0.37 s | 0.42 | 0.50 | 0.59 | 0.80 |
| 0.15 s | 0.08 s | 0.25 s | 0.25 | 0.25 | 0.25 | 0.26 |

- At 100% the tails already match Sound Physics' (the longest exactly), and the three long reverbs' levels are within
  1.6 dB; its shortest is about 9 dB louder (reflections gain 2.5, an early slap neither option gives), and it fades the
  reverb with distance. 1.12.2 needs 115% to match it: there the decays are scaled for OpenAL Soft 1.15.1, which Sound
  Physics plays unscaled.
- Sound Filters (1.12 only) reaches about 7 s in a large closed stone cave, our 200% (measured on 1.15.1, 1.12.2's
  BENCHMARKS.md).

## Results, 2026-12-15: dust as motes against puffs (`dust-motes.json`)

Dust Style's motes (16 grains a mote, up to 0.8 blocks from it) against the puffs, each on the GPU and the CPU, in
`gpu-dust.json`'s storm (desert, noon, midsummer, a full storm held), the default range. NeoForge, OpenGL, 1920x1080,
RX 7600, 2 repeats of 45 s; built on 9c13f29c with the motes uncommitted.

| label | fps | GPU ms | CPU ms | p95 worst | Precipitation GPU/CPU | - Waiting for Quads CPU |
|---|---|---|---|---|---|---|
| puffs-gpu | 782 | 1.002 | 0.334 | 3.17 | 0.558/0.018 | 0.000 |
| motes-gpu | 1012 | 0.641 | 0.321 | 2.08 | 0.097/0.015 | 0.001 |
| puffs-cpu | 774 | 0.984 | 0.343 | 3.15 | 0.544/0.024 | 0.002 |
| motes-cpu | 340 | 0.875 | 2.806 | 8.70 | 0.030/2.328 | 1.737 |

- On the GPU, motes cost a sixth of the puffs' GPU time (0.10 ms against 0.56): small hard squares, where the puffs
  are large soft quads piled up on the screen. The frame is 0.36 ms cheaper.
- On the CPU (gpuDrops off) each grain is written as its own quad, 16 a mote: 2.3 ms of CPU a frame, most of it the
  render thread waiting for the quads thread. The GPU barely notices them (0.03 ms).
- The tick is the same either way (Precipitation Handler 0.08-0.09 ms): a mote is one drop to move, whatever it draws.
- motes-cpu's clouds read 0.28 ms of GPU against 0.06-0.09 in the others; not looked into (gone in the rerun below).

The CPU then drew 4 grains a mote (`DustMotes.CPU_GRAINS`), the GPU still 16; the same scenario again, right after:

| label | fps | GPU ms | CPU ms | p95 worst | Precipitation GPU/CPU | - Waiting for Quads CPU |
|---|---|---|---|---|---|---|
| puffs-gpu | 740 | 1.016 | 0.352 | 4.19 | 0.574/0.019 | 0.000 |
| motes-gpu | 1070 | 0.553 | 0.342 | 2.50 | 0.077/0.017 | 0.000 |
| puffs-cpu | 743 | 1.008 | 0.352 | 5.35 | 0.563/0.026 | 0.001 |
| motes-cpu | 1048 | 0.556 | 0.579 | 2.04 | 0.004/0.222 | 0.155 |

- A quarter of the grains took a tenth of the CPU (2.33 ms to 0.22): the render thread had been waiting past the quads
  thread's 2 ms (`DropMeshes.WAIT_NANOS`) and writing them itself. The CPU fallback is now 0.2 ms dearer than the
  puffs' and its frame no slower than the GPU's.

## Results, 2026-12-15: wind blown debris (`wind-debris.json`)

NeoForge, OpenGL, 1920x1080, RX 7600, two repeats a label (`neoforge/run-bench/bench-results/wind-debris-20261215-123858`).
A full storm's wind held with `/dsweather`, blowing toward the camera's view, on a clear day. The flowers scene was then
a flower forest with the camera standing inside a tree (the scene is a meadow since), so its frames saw little of the
debris; the counts and particle times (from the recordings' `dsurround.Particles`) are still the whole of it.

| Label | fps | GPU ms | CPU ms | Wind Debris handler, ms a tick | pieces alive | their tick, ms a tick | their drawing, ms a frame |
|---|---|---|---|---|---|---|---|
| flowers-on | 944 | 0.728 | 0.325 | 0.029 | 420-426 | 0.54-0.56 | 0.052-0.054 |
| flowers-half | 984 | 0.694 | 0.309 | 0.014 | 256 | 0.34 | 0.033 |
| flowers-off | 977 | 0.695 | 0.323 | 0.013 | 0 | | |
| cherry-on | 892 | 0.769 | 0.403 | 0.030 | 446 | 0.58 | 0.034 |
| cherry-off | 940 | 0.738 | 0.357 | 0.004 | 0 | | |

- About 1.3 us a piece a tick (its own collisions) and 0.17 us a piece drawn. At the most, half a millisecond a tick,
  20 ticks a second: about 0.2 ms of a 60 fps frame's time. Cheap enough to leave on in Medium.
- More pieces than the 300 the setting names: up to half as many more fading while the oldest make room. To look at
  in the optimization pass, with `moveThrough`'s allocation (180 MB over the 30 s recording: a `Vec3` and the
  collision lists a piece a tick).
- After the optimization pass (`wind-debris-20261215-130058`, the flowers scene now a meadow, so compare per piece
  and the cherry grove): the cap holds (287-298 alive, fading ones counted); a piece's tick 0.89-1.01 us (was 1.3),
  drawn 0.13-0.15 us (was 0.17); the cherry grove's ticks 0.27 ms a tick (was 0.58) and its frames 912 fps on, 920
  off (were 892 and 940); `moveThrough` allocating 80 MB over the recording (was 180). From skipping the game's
  collisions where the way is all air or liquid, working the tumble's axis out once and keeping a still piece's turn.

## Results, 2026-12-16: the CPU fallback's quads in shares (`quads-split.json`)

The weather's CPU fallback (`gpuDrops` off), whose quads `DropMeshes` builds ahead while the level is extracted and
drawn: a dust storm of motes, and rain and snow at High's range (20) and the most (32). Built in one piece on one
thread, the render thread waited for it (`- Waiting for Quads`) up to the 2 ms of `DropMeshes.WAIT_NANOS`, then wrote
what wasn't done itself. Three changes, measured one after another: the rain, snow and motes built in shares on up to
three threads (`DropMeshes.PARTS`, one less a share for each CPU under five), drawn as one; the motes' grains written
as 1.12.2's line writes them (a mote's shade colors once, the fade near the eye only for motes near it, grains under
half a pixel left out first); and a share the render thread writes itself, or a frame given up, telling its thread to
stop. Before the last, a late share's thread built on into the next frame, whose start waited for it, so once behind
the shares stayed behind. NeoForge, OpenGL, 1920x1080, RX 7600 at full clock, 2 repeats of 45 s, built on 193a7e41
with the changes uncommitted.

The render thread's precipitation CPU time a frame (`Precipitation`, in it `- Waiting for Quads`), and the frame:

| label | one thread | three shares | three shares, stopping | fps (one / three / stopping) |
|---|---|---|---|---|
| rain-20 | 0.103 (wait 0.011) | 0.090 (0.000) | 0.092 (0.000) | 618 / 630 / 532 |
| rain-32 | 0.598 (0.397) | 0.233 (0.015) | 0.223 (0.001) | 402 / 486 / 384 |
| snow-20 | 0.570 (0.451) | 0.287 (0.171) | 0.143 (0.033) | 816 / 940 / 818 |
| snow-32 | 1.878 (1.569) | 1.122 (0.831) | 0.771 (0.469) | 360 / 530 / 542 |

- Snow at range 32, the dearest, from 1.88 ms on the render thread to 0.77; rain stops waiting with the shares alone.
- The stopping run's rain frames are slower for reasons of the GPU, not ours: heat haze 0.28 to 0.38 ms and clouds
  0.15 to 0.17 at range 32, effects the change doesn't touch. Compare the render thread's timers, not the fps.
- Results: `quads-split-20261216-064130` (one thread), `-071630` (three shares), `-080344` (stopping).

The motes, drawn with 16 grains on the CPU for these runs (`DustMotes.CPU_GRAINS`, otherwise 4). The dust scene then
had no yaw or pitch, so the camera kept the run before's and saw a different share of the storm (10,000 quads drawn on
one repeat, 37,000 on another); only the second repeats, which followed the rain's stage facing south, compare:

| motes, 16 grains | quads drawn | Precipitation CPU | - Waiting for Quads | - Drops (upload and draw) |
|---|---|---|---|---|
| one thread | 27,900 | 2.22 | 1.67 | 0.54 |
| three shares | 37,000 | 1.82 | 1.22 | 0.60 |
| three shares, 1.12.2's grain loop | 36,300 | 1.21 | 0.62 | 0.58 |

- 1.12.2's loop halved the wait at the same quads: most of a grain's work was its color worked out again, and its
  fade near the eye; the half-pixel cutoff left out about 2% at 1080. Still 1.2 ms where 4 grains cost 0.10 (the
  stopping run, 896 fps), and about 0.6 of it uploading 4 MB of vertices a frame, so the CPU keeps 4 grains; the GPU
  draws 16 from a 20-float record a mote. Results `quads-motes-20261216-074833` (a scenario of the motes alone).
- Even with the scene's yaw and pitch set since, its two repeats drew 3,524 and 6,540 quads at 4 grains: something
  else differs between them, not yet looked into.

On 4 CPUs (`runClientBenchPotatoCpu`, two shares), one share against two, stopping in both:

| label | Precipitation CPU, one share | two shares | - Waiting for Quads | fps |
|---|---|---|---|---|
| motes (4 grains) | 0.167 | 0.056 | 0.066 / 0.002 | 816 / 878 |
| rain-20 | 0.095 | 0.091 | 0.000 / 0.001 | 422 / 432 |
| rain-32 | 0.246 | 0.282 | 0.034 / 0.013 | 332 / 322 |
| snow-20 | 0.279 | 0.120 | 0.174 / 0.022 | 678 / 676 |
| snow-32 | 1.425 | 0.843 | 1.135 / 0.520 | 348 / 464 |

- The shares pay on 4 CPUs too (snow at 32, 348 fps to 464), but for rain at range 32, even within the spread. The
  game's own threads don't show it: the other handlers' ticks are the same in both.
- Results: `quads-split-20261216-082314` (one share), `-083715` (two).

## Results, 2026-12-17: frost breath drawn plain

The player's frost breath (`FrostBreathParticle`) was drawn in the soft mist layer and asked for the scene's depth
copy as it ticked, so with Improved Transparency off a breath alone had the whole frame's depth copied each frame
(`Scene Depth`), as on 1.12.2 (its 72d8ddb1). It is now drawn plain: vanilla's particle shader in the mist's layer
(`SoftParticles.WATERFALL_MIST_FALLBACK`: depth tested, none written, drawn after the other particles, so the frost on
a window behind it still shows), and asks for no copy. A probe, not kept: a snow platform at y 200 over snowy plains,
noon, clear, waterfalls off in both runs (out of view, their mist kept the copy up: a first try near water had
`Scene Depth` 0.03 ms with breath off too), breath on against off in one launch. NeoForge, OpenGL, 1920x1080, RX 7600,
3 repeats of 30 s; the soft build was HEAD (b88e607d), the plain one the change, launched back to back.

| build | breath-on GPU / CPU | breath-off GPU / CPU | on over off, GPU | Scene Depth | Particles: Mist |
|---|---|---|---|---|---|
| soft | 0.375 / 0.339 | 0.342 / 0.294 | +0.033 | 0.028 | 0.012 |
| plain | 0.352 / 0.313 | 0.333 / 0.293 | +0.019 | — | 0.008 |

- The copy is gone, and the drawing itself is cheaper without the soft shader. Clouds moved by 0.01-0.02 ms between
  runs in both builds the other way (0.017 against 0.030 in the soft launch, 0.033 against 0.022 in the plain): set
  aside, breath cost about 0.046 GPU ms a frame soft and 0.008 plain.
- Breath is now cut off where it meets a block rather than fading, as vanilla's cloud particle is.
- Results: `breath-probe-26-20261217-114209` (soft), `-114826` (plain); the near-water try `-105858`.

## Results, 2026-12-17: the clouds' sections uploaded in slots

The field's tick (`- Field *`, 0.2 ms a tick in every scene) isn't what made storms uneven: the rebuild of the cells'
quads is. A new timer, `- Sections` under `Clouds` (now building and drawing), and a log, not kept, showed it. In a
storm most cells change by a block each 20-tick turn, and again as the fade ends, so every rebuild (every
`SECTION_TICKS`, 3) built about 340 of the 625 sections, up to about 590: 2.3 ms, 6.8 at worst (11 seen), then laid
every section's vertices out again (0.4-1 ms for about 140k vertices) and uploaded the whole 3.4 MB. A frame in 200 at
1200 fps, so the averages hid it; at 60 fps it is a hitch several times a second.

Now each section keeps its vertices in slots of its own (`CloudArena`), so a rebuild copies and uploads only the
sections it built, and the mesh writes vertices straight into memory. What a slot doesn't use is zeros (quads with no
area), so each part is still one draw: in a storm the settled part draws about 1.4 times the vertices it holds (room
in slots and free slots; packed once a third is free, every 6-7 s in a storm). `clouds.json`'s dynamic runs,
NeoForge, OpenGL, 1920x1080, RX 7600, 2 repeats of 60 s; the old code with the new timers, then the new, launched
back to back. Worst frame each second is the `- Sections` timer's peak, over each recording's seconds:

| scene | build | frame GPU / CPU | Clouds GPU / CPU | - Sections CPU | worst frame each second, median / p90 / max |
|---|---|---|---|---|---|
| overcast | before | 0.578 / 0.552 | 0.089 / 0.042 | 0.025 | 3.6, 2.8 / 8.3, 5.0 / 9.4, 8.0 |
| overcast | after | 0.532 / 0.487 | 0.094 / 0.026 | 0.009 | 2.1, 0.7 / 5.3, 4.6 / 5.9, 5.8 |
| towers | before | 0.554 / 0.548 | 0.074 / 0.030 | 0.013 | 2.0, 1.4 / 2.3, 2.1 / 2.8, 14.2 |
| towers | after | 0.512 / 0.500 | 0.057 / 0.021 | 0.005 | 0.8, 0.9 / 1.0, 1.2 / 1.4, 3.3 |

- The building itself (`CloudMesh`, the cells and their sides) is most of what is left: a section is still built
  whole for one cell changed. Spreading builds over frames is the next step, if storms still hitch.
- The padding's GPU cost is within the runs' spread: an earlier version drawing 1.5 and 4.8 times the vertices (half
  octave slots, holes reused only by their own size) showed +0.01-0.015 ms against before.
- Results: `clouds-probe-20261217-150234` (before), `-151206` (after); the first A/B `-143805`/`-144739`; the timers
  alone `-135829`; the log `-141038`.

### Drawn as runs

On 1.12.2 the padding doubled the clouds' GPU time in a storm, so there each slot's used part is drawn as a run of its
own. Here too, with `RenderPass.multiDrawIndexed`, the padded draw (284b1e1d) against the runs, back to back, Clouds
GPU / CPU ms, the two repeats:

| scene | OpenGL padded | OpenGL runs | Vulkan padded | Vulkan, a draw a slot | Vulkan, padded fallback |
|---|---|---|---|---|---|
| overcast | 0.110, 0.099 / 0.034, 0.029 | 0.074, 0.071 / 0.027, 0.021 | 0.164, 0.145 / 0.040, 0.027 | 0.139, 0.132 / 0.207, 0.195 | 0.156, 0.156 / 0.040, 0.032 |
| towers | 0.075, 0.076 / 0.020, 0.020 | 0.055, 0.058 / 0.019, 0.022 | 0.113, 0.105 / 0.028, 0.027 | 0.106, 0.111 / 0.148, 0.144 | 0.113, 0.117 / 0.029, 0.028 |

- OpenGL: this pair overstates it. The padded draw ran first, and in every pair that evening the second launch read
  faster, GPU timers too (the frames gained far more than the clouds could give, overcast 1006 to 1204 fps). Run again
  the next morning the other way round, runs, padded, runs (`clouds-probe-20261218-045353`, `-050325`, `-051300`),
  Clouds GPU / CPU ms:

  | scene | runs | padded | runs again |
  |---|---|---|---|
  | fair | 0.022 / 0.017 | 0.024 / 0.013 | 0.019 / 0.017 |
  | overcast | 0.073 / 0.028 | 0.091 / 0.024 | 0.073 / 0.029 |
  | towers | 0.053 / 0.020 | 0.061 / 0.015 | 0.057 / 0.021 |

  The two runs launches agree, so the runs take about a fifth off the clouds' GPU time in a storm (0.018 ms overcast),
  a tenth in towers and nothing in fair weather, for about 0.005 ms more CPU. The frame's GPU follows it (overcast
  0.479 and 0.483 against 0.506 ms).
- AMD's Vulkan driver has no multi-draw (`multiDrawDirectSeparate` and `Interleaved` both false). A draw a slot (about
  400 a part, three passes) took 0.15-0.2 ms of CPU for 0.01-0.025 of GPU, so without a multi-draw every slot is drawn
  whole, as before. The interleaved path (Vulkan's `VK_EXT_multi_draw`) is untried: no card here has it.
- Results: OpenGL `clouds-probe-20261217-173010` (padded), `-173946` (runs); Vulkan `-180343` (padded), `-181314` (a
  draw a slot), `-182607` (the fallback).

### Built over frames

Each rebuild still built every changed section at once, over half of them in a storm, 1-5 ms in one frame. Now the
sections found changed every 3 ticks are queued, nearest the camera first, and built over the next 2 ticks, a share
each frame. A temporary log of every frame over 1 ms then showed what was left: the frame queuing them built up to half
(the share counted from the tick, not the frame's partial tick: fixed), and packs, 1-3.4 ms each, many a minute, most of
it allocating a new buffer of the arena's size (megabytes, zeroed by Java) each time: packs now go back and forth
between the buffer and a kept spare. Same scenes, HEAD (407a7092) then the change, back to back; worst `- Sections`
frame each second, median, p90 and max over the recording's seconds, ms:

| scene | before | after |
|---|---|---|
| fair | 0.38 / 0.67 / 1.05, 0.38 / 3.28 / 4.38 | 0.08 / 0.11 / 0.17, 0.10 / 0.35 / 0.67 |
| overcast | 2.00 / 5.08 / 8.56, 1.20 / 3.79 / 6.20 | 0.20 / 1.36 / 2.70, 0.12 / 0.49 / 0.75 |
| towers | 1.25 / 1.66 / 32.9, 0.80 / 1.25 / 1.46 | 0.11 / 0.19 / 1.34, 0.11 / 0.17 / 1.00 |

- `- Sections` per frame on average is unchanged (0.015, 0.008 overcast): the same work, spread.
- The second launch of a pair read faster all evening, frames and GPU timers too (Clouds GPU 0.105 to 0.075 here, with
  nothing changed on the GPU side), so the frame rates of these pairs aren't the change's.
- Results: `clouds-probe-20261217-224130` (before), `-225102` (after); the first try `-214510`/`-215444`, with the
  share's fix `-220841`.

## Results, 2026-12-22: seasons under Sodium (`seasons.json`, `seasons-mesh.json`)

Sodium 0.9.4 builds sections itself, so until now the seasonal colors and leaf thinning didn't reach its chunks:
leaves stayed green and full, and its builds weren't timed. With the `mixins/sodium` hooks (AGENTS.md, Seasons), the
pack runs `runClientPack -Ppack=sodium` on NeoForge (`neoforge/run-pack/sodium`) and Fabric (`fabric/run-pack/sodium`),
render distance 16, RX 7600. The screenshots show the colors (autumn) and the thinning (bare winter crowns against
`winter-unthinned`'s full ones) on both loaders, with the falling leaves the chunks' colors.

Section builds (`dsurround.SectionBuilds`, now timed around Sodium's meshing task), µs a section:

| | NeoForge off | NeoForge on | Fabric off | Fabric on |
|---|---|---|---|---|
| flying over forest, late autumn | 1928 / 1853 | 2229 / 2317 | 1802 / 1758 | 2214 / 2123 |
| the season changed (`turn`) | (nothing built) | 2721 / 2643 | (nothing built) | 2525 / 2478 |

- Seasons cost Sodium's builds some 0.38 ms a section flying (about 20%), on both loaders; the colors' share of the
  sampled builds 7-11% (about 440 ns a corner), the thinning's stage 2-3% (about 210 ns a leaf block). The prototype
  without thinning (2026-12-21) read +0.30 ms, its off runs 70 µs lower: within drift.
- A season change rebuilds at about 2.5-2.7 ms a section, 172-178 sections a second over the builder threads.
- Frames are untouched: `seasons.json` under NeoForge's Sodium reads 0.585-0.593 GPU ms in the forest with seasons
  off or on, and thinned winter leaves draw faster (0.533 against 0.589; the roofed forest 0.510 against 0.537), as
  without Sodium. Frame CPU 0.21-0.23 ms throughout.

## Results, 2026-12-23: NeoForge chain with Sodium (5.4.0)

Every measuring scenario with Sodium 0.9.4 in the dev client (`python scripts/bench-chain.py --gradle-arg=-Psodium`),
commit ff2dfc66, NeoForge, OpenGL, 1920x1080, RX 7600 at full clock, render distance 16: 36 scenarios, 6.3 hours,
all finished first time (`build/bench-chain/20261222-223642`). Set against the last full-clock chain without it
(2026-12-09, 8df6e776), and for five scenarios against plain runs made after it on the same commit
(`--only dust-devils waterspouts dust-motes quads-split dust-low`, 2026-12-23 05:31-06:13). Report page:
https://claude.ai/artifact/GoK37q1SQwgEYodeTZ8MwH.

| Over 164 settings | Median change with Sodium | Better in |
|---|---|---|
| Frame GPU | -0.31 ms | 162 |
| Frame CPU | -0.20 ms | 152 |
| Worst second's p95 | -1.7 ms | 155 |
| fps | 1.43x | |

- Our effects cost the same or less: cinematic aurora 5.95 against 6.05 ms (Fancy), ground fog Fabulous 1.24 both,
  heat haze over lava 0.244 against 0.255, dust puffs 0.540 against 0.538 and range-32 CPU snow 0.149 against 0.151
  (both paired), waterspout mist 0.220 against 0.268 (paired). The older baseline's lower Mist and Precipitation
  readings in the dust and spout scenes were our own changes since (`0656894b` depth demand, `fca3d872` quads in
  shares): the paired runs read the same as Sodium's.
- Sky-facing scenes (the aurora scenarios) read 0.03-0.10 ms higher frame CPU with Sodium, aurora off as well: the
  frame, not the aurora (unpaired).
- quads-split rain-32 +0.07 ms GPU against its paired run (heat haze timer 0.29 against 0.20); the same settings in
  gpu-drops-wide were 0.6-0.8 ms cheaper. One setting; not followed up.
- `dust-devils.json` doesn't repeat: under Sodium the twelve stood ahead of the camera (about 3,650 puffs drawn a
  frame), in the paired plain run they had drifted out of view (about 50), on 2026-12-13 off to the left, though each
  is summoned with a fixed seed. Its devils-12 numbers (+0.51 GPU over none with Sodium, +0.23 without) compare puffs
  in view, not the loaders. Check its screenshots, or fix where the devils go, before using it again.
- `leak-check` failed in the chain: the integrated server's three levels held after leaving, by Serene Seasons' static
  `SeasonHandler.lastDayTimes` (`HprofPaths`), which bench runs load for the season scenarios. `clientLeakCheck`
  runs with no seasons mod and passes. No client level was left after the dimension changes: ours is clean.

Followed up the same morning, after the devils were fixed (29be4951: `/dsactor` takes a bearing, the scenes give 90, so
the devils go the same way every launch) and the bench made quiet by default (899d8430, which changes nothing
measured): `dust-devils.json` and `aurora.json` with and without Sodium back to back, on 899d8430.

| | With Sodium: fps / GPU / CPU ms | Without: fps / GPU / CPU ms |
|---|---|---|
| devils-off | 1800 / 0.277 / 0.172 | 1395 / 0.445 / 0.282 |
| devils-12 | 826 / 0.641 / 0.428 | 766 / 0.782 / 0.546 |
| what 12 devils add | +0.36 GPU, +0.26 CPU | +0.34 GPU, +0.26 CPU |
| aurora realistic-fancy | 1734 / 0.314 / 0.132 | 1661 / 0.333 / 0.135 |
| aurora classic-default | 2092 / 0.191 / 0.265 | 2082 / 0.193 / 0.265 |
| aurora-off | 2234 / 0.162 / 0.131 | 2245 / 0.158 / 0.139 |

- No gap is left: the devils cost the same with Sodium (four add +0.09 GPU and +0.11 CPU on both), Mist 0.182 against
  0.179 ms GPU, and the aurora scenes' frame CPU is the same (classic 0.265 both, the aurora's own 0.088 CPU both). The
  chain's +0.51 / +0.42 for twelve devils and the sky scenes' higher CPU came from comparing sessions hours or weeks
  apart.

`quads-split.json` paired the same way an hour later (dace47ee), the chain's one difference left (rain-32 +0.07 GPU
under Sodium):

| | With Sodium: fps / GPU / CPU ms / p95 | Without: fps / GPU / CPU ms / p95 |
|---|---|---|
| motes | 1496 / 0.314 / 0.558 / 1.67 | 1064 / 0.533 / 0.607 / 1.75 |
| rain-20 | 848 / 0.830 / 0.530 / 2.02 | 612 / 1.070 / 1.023 / 6.82 |
| rain-32 | 650 / 0.960 / 0.910 / 2.76 | 410 / 1.526 / 1.409 / 7.58 |
| snow-20 | 1358 / 0.433 / 0.556 / 1.16 | 1044 / 0.556 / 0.637 / 1.56 |
| snow-32 | 560 / 0.933 / 1.579 / 3.71 | 538 / 1.027 / 1.505 / 4.19 |

- Sodium is cheaper in every setting, rain-32 too; each label's repeats agree within 0.04 ms GPU. The +0.07 was the
  rain-32 scene itself, which varies between launches: the plain run that morning read 1.149 GPU, this one 1.526,
  heat haze 0.200 then and 0.319 now, and this plain run has Streaks and Flames timers the Sodium run lacks (the storm
  playing out differently).
- Ours in rain-32, with Sodium and without: Precipitation 0.135 / 0.163 GPU, Drops 0.044 / 0.069, Damp Spots 0.091 /
  0.094. Precipitation's CPU is higher under Sodium (0.366 / 0.262), almost all its Waiting for Quads (0.150 /
  0.002): the render thread waiting on the frame's rain quads from the precipitation thread, likely because Sodium's
  frames come round sooner (650 fps against 410); not profiled. The frame's CPU is still 0.50 ms lower.
- Every difference from the Sodium chain has now been run in a pair, and none is a cost Sodium adds.

## Results, 2026-12-25: Sodium on Vulkan, and the Fabric chain with Sodium

Commit 8359549d, RX 7600 at full clock (AMD 26.12.1), 1920x1080, render distance 16. Report page:
https://claude.ai/artifact/WFbsytJhMFxVwkUjmrnCYP.

**Sodium on Vulkan.** Every Sodium run before was OpenGL. Six scenarios on NeoForge with
`--gradle-arg=-PgraphicsBackend=vulkan` (`earlyWindowControl = false`), with `-Psodium` and without, back to back:
`--only seasons seasons-mesh screen-passes precipitation gpu-drops leak-check`, 1.2 hours each
(`build/bench-chain/20261224-215219`, `20261224-230719`). With Sodium the frame is cheaper in all 37 labels: GPU
-0.279 ms, CPU -0.206, worst second's p95 -0.67 (medians). Medians of each scenario's labels, with Sodium / without:

| Scenario | Labels | Frame GPU ms | Frame CPU ms | p95 ms | fps |
|---|---|---|---|---|---|
| `gpu-drops` | 6 | 0.934 / 1.228 | 0.611 / 0.962 | 3.53 / 5.49 | 689 / 515 |
| `leak-check` | 1 | 0.541 / 0.868 | 0.339 / 0.680 | 1.72 / 2.93 | 1043 / 689 |
| `precipitation` | 6 | 0.740 / 0.946 | 0.493 / 0.720 | 2.79 / 3.86 | 888 / 700 |
| `screen-passes` | 8 | 0.957 / 1.223 | 0.415 / 0.611 | 3.74 / 4.78 | 716 / 557 |
| `seasons` | 11 | 0.609 / 0.888 | 0.377 / 0.597 | 1.89 / 2.63 | 1028 / 784 |
| `seasons-mesh` | 5 | 0.415 / 0.681 | 0.276 / 0.438 | 1.82 / 2.29 | 1113 / 873 |

- Our effects' timers read the same with and without (heat haze 0.204 / 0.211 in rain, ground fog 0.37 both in the
  swamp stack, 1.75 / 1.72 at 4K, window frost 0.059 both); the gain is the game's terrain under Sodium.
- As on OpenGL, CPU-built rain and snow quads keep the render thread waiting under Sodium: Waiting for Quads 0.056 ms
  in `snow-high-cpu` against 0.011 (Precipitation CPU 0.141 / 0.074), the frame's CPU still 0.33 ms lower there. The
  GPU-built drops (the default) don't wait.
- The leak check finished clean on both (`leftAfterLeaving: none`).

**Fabric with Sodium.** Every measuring scenario on Fabric with `-Psodium`, 36 of 36, 6.2 hours
(`build/bench-chain/20261225-002208`), set against the NeoForge Sodium chain above (`20261222-223642`, ff2dfc66,
OpenGL): two loaders, seven commits apart. Where scene and settings match (149 of 166 labels), the two are even:
frame GPU +0.000 ms, CPU -0.013 (medians, Fabric minus NeoForge), but the worst second's p95 is 0.42 ms higher on
Fabric in most labels. The leak check finished clean. What else differs:
- **Dust style.** Fabric's `run-bench` config has `dustStyle` MOTES, NeoForge's PUFFS, and `gpu-dust.json`,
  `dust-low.json` and `performance-rest.json` don't set it (`dust-motes.json` does). So their dust labels compared
  motes with puffs: Precipitation 0.14 GPU on Fabric against 0.65. Since then each sets the style it measures
  (puffs in `gpu-dust` and `dust-low`, following on from their earlier numbers, motes in `performance-rest`).
- **Scenes in other places.** Each loader's bench world found its own: `dark-forest-winter` stands 8 blocks higher on
  Fabric (frame 1.22 GPU against 0.72, ground fog 0.45 against 0.34), `flowers` is a meadow on Fabric and a flower
  forest on NeoForge, `wisps-marsh-many` and `apparitions-many` are at y 245 on Fabric and 108 on NeoForge, and
  `basalt-deltas` moved too. Compare a scene's position in both `dsurround-bench.json` files before comparing loaders.
- **`wisps-marsh`** is in the same place on both, our timers alike (the wisps add 0.045 GPU on both), yet the frame
  is 0.14-0.28 ms dearer on Fabric, p95 3.5 against 1.1: the game's side of the frame.
  Paired the same day (`--only wisps --gradle-arg=-Psodium`, Fabric, NeoForge, Fabric, back to back on 8359549d)
  it doesn't hold: `wisps-2` 0.416 / 0.407 / 0.409 GPU ms, `wisps-off` 0.361 / 0.351 / 0.365, Fabric's CPU 0.02-0.04
  lower, p95 2.62 / 1.77 / 1.68 (no gap). The chain's run, five hours in, was a slow spell on the machine's side, as
  was its heat haze handler's 0.445 ms a tick in `wisps-off` (0.02 in all three paired runs).

## Results, 2026-12-25: OpenGL against Vulkan, with Sodium and without

The same six scenarios as the Vulkan pair above, on NeoForge and OpenGL, plain and with `-Psodium`, back to back on
the same commit (`build/bench-chain/20261225-083537`, `20261225-095037`, 1.2 and 1.3 hours), so the four setups can
be set side by side. The Vulkan pair ran the evening before. Report page:
https://claude.ai/artifact/KB4U2QJp1U2u3yTcwwptcH. 36 labels are in all four (the leak check aside). Medians of
each scenario's labels, plain OpenGL / Sodium OpenGL / plain Vulkan / Sodium Vulkan:

| Scenario | Labels | Frame GPU ms | Frame CPU ms | p95 ms | fps |
|---|---|---|---|---|---|
| `gpu-drops` | 6 | 1.03 / 0.80 / 1.23 / 0.93 | 0.91 / 0.59 / 0.96 / 0.61 | 4.18 / 2.81 / 5.49 / 3.53 | 663 / 836 / 515 / 689 |
| `precipitation` | 6 | 0.78 / 0.60 / 0.95 / 0.74 | 0.65 / 0.46 / 0.72 / 0.49 | 3.31 / 2.59 / 3.86 / 2.79 | 910 / 1102 / 700 / 888 |
| `screen-passes` | 8 | 1.08 / 0.74 / 1.22 / 0.96 | 0.38 / 0.32 / 0.61 / 0.42 | 2.75 / 2.67 / 4.78 / 3.74 | 694 / 890 / 557 / 716 |
| `seasons` | 11 | 0.79 / 0.54 / 0.89 / 0.61 | 0.52 / 0.29 / 0.60 / 0.38 | 2.46 / 1.46 / 2.63 / 1.89 | 873 / 1172 / 784 / 1028 |
| `seasons-mesh` | 5 | 0.57 / 0.28 / 0.68 / 0.41 | 0.37 / 0.26 / 0.44 / 0.28 | 1.67 / 1.62 / 2.29 / 1.82 | 1068 / 1557 / 873 / 1113 |

- Sodium on OpenGL is the cheapest in every label and plain Vulkan the dearest. Against plain OpenGL: Sodium GPU
  -0.243 ms (36 of 36), CPU -0.192 (35), p95 -0.51 (28); plain Vulkan GPU +0.151 (36 of 36 worse), CPU +0.076, p95
  +0.61; Sodium on Vulkan GPU -0.117 (better in 26), CPU -0.101, p95 even. Sodium on Vulkan against Sodium on OpenGL:
  GPU +0.133, worse in all 36.
- Sodium's gain is the game's terrain: our timers read the same with it and without on either backend (rain-high's
  Precipitation 0.035/0.046 against 0.033/0.043 on OpenGL, the swamp stack's ground fog 0.370 against 0.367 GPU,
  heat haze at 4K 0.52 against 0.54). The forest scenes gain most; the 4K screen passes, mostly our fog and haze,
  least.
- Vulkan makes our effects a little dearer, in step with the frame: GPU-built rain 0.035 to 0.056 GPU and 0.049 to
  0.073 CPU, clouds 0.037 to 0.067 GPU (averaged over the labels), heat haze at 4K 0.52 to 0.65, ground fog at 4K
  1.63 to 1.72, and the fog's CPU 0.022 to 0.064.
- Waiting for Quads shows only in `snow-high-cpu` (drops built on the CPU), and only with Sodium: 0.004 to 0.028 ms on
  OpenGL, 0.011 to 0.056 on Vulkan. The GPU-built drops (the default) don't wait on any setup.
- Both leak checks finished clean (`leftAfterDimensionChanges` and `leftAfterLeaving` empty).
- Vulkan's extra GPU time grows with the pixels: 0.07-0.2 ms a frame at 1080p in every scene, 0.5-0.8 ms at 4K, with
  Sodium or without (Sodium cuts the terrain, which costs the same on both). RenderDoc frames of `desert-off-4k` on
  Fabric, one each (`renderdoc-frame.py capture`, the label alone): the same passes on both (13 on Vulkan, dynamic
  rendering, every one loading its targets), the same terrain (2.46 and 2.50 M vertices), one blit to the window
  (0.13 and 0.18 ms in replay). What differs is the game's clears: OpenGL's `glClear` of the 4K depth took 0.005 ms in
  replay, Vulkan's four `vkCmdClearDepthStencilImage` 0.12-0.17 ms each, its two color clears 0.05 (about 0.7 ms
  against 0.08). `VulkanCommandEncoder.clearDepthTextureUnsynced` and `clearColorTextureUnsynced` clear the whole
  image outside any pass rather than as a pass's load. Replay times aren't the game's, but a full-image clear writing
  every pixel scales as the gap does, a quarter of it at 1080p. The game's, not ours: none of the clears is our
  effects'. **Tried and ruled out the same day:** an experimental mixin (not kept) on `FrontendCommandEncoder` made
  each whole-texture clear of a render target on Vulkan an empty pass clearing on load (a capture showed all four as
  `vkCmdBeginRendering(C=Clear, D=Clear)` / `(D=Clear)`, no `vkCmdClear*Image` left). `screen-passes` on NeoForge and
  Vulkan, without and with, twice each in turn (`build/bench-chain/20261225-121118` to `-125121`): at 1080p no change
  (frame GPU within 0.007 ms), at 4K 0.04 ms better to 0.14 worse (`desert-off-4k` +0.095, `stack-off-4k` +0.137, CPU
  up to +0.17), the two baselines within 0.01 ms of each other but in `desert-on-4k`. So the clears' replay times
  misled, as RenderDoc's can, or so it seemed. **Radeon GPU Profiler** (one capture of `desert-off-4k` on Fabric and
  Vulkan, held 10 minutes by a scratch scenario, captured from the Developer Panel by hand) put it right: the frame's
  main command buffer ran 1,259 µs on the GPU (the bench's 1.19 ms), and the clears themselves took about 420 µs of
  it (150 and 140 µs at the start of the frame, in a compute pass before anything is drawn, and 65 µs for each depth
  clear before the hand and the GUI), writing memory with no shader work. Barriers: 19, all the game's full flushes,
  2.1% of the frame, about 75 µs of drain, no decompress, fast clear eliminate or init mask work. The 4K color and
  depth targets have compression on. The reason the clears cost so much: 26.3's Vulkan backend moves every image to
  `VK_IMAGE_LAYOUT_GENERAL` at creation (`VulkanGpuTexture`) and renders to and samples it there
  (`VulkanCommandEncoder`, `VulkanRenderPass`); the optimal layouts are used only for the window's own image
  (`VulkanGpuSurface`). AMD's fast clear (metadata only) isn't available in GENERAL, so a clear writes every pixel,
  however it is made, which is why clearing on load changed nothing. OpenGL's driver keeps its own layouts and fast
  clears. About 0.4 ms of the 0.5-0.66 ms gap at 4K, and a quarter of it at 1080p; the rest is the terrain draws.
  26.4.1 is the same (its `RenderPassCache` starts an unloaded attachment UNDEFINED, but ends every one in GENERAL).
  The game's to fix, not ours. Tried the same day with `MixinVulkanCommandEncoderExperiment` (uncommitted, kept;
  a flag file's word picks the variant), each checked with an RGP capture of the same scene:
  - The clears in `TRANSFER_DST_OPTIMAL` (from UNDEFINED, back to GENERAL after): the depth clears still wrote every
    pixel (131, 96, 60, 60 µs against 143, 135, 63, 64), no fast clear and nothing for the driver to resolve
    after; `screen-passes` on NeoForge Vulkan (base/fix/base/fix) no better, 4K a little worse (GPU +0.04 to +0.08 ms).
    The baseline's split: depth 405 µs a frame at 4K, color 67 µs (the color clears are mostly fast already).
  - Depth cleared on load by an empty pass in `DEPTH_STENCIL_ATTACHMENT_OPTIMAL` (`depthpass`): the clears became
    AMD's fast clear (`CmdRenderPassDepthStencilClear`, about 2 µs each, 11 µs for the four), but moving the image
    back to GENERAL then took a depth decompress (140, 117, 65, 65 µs): the same full write, moved into the barrier.
  So it is GENERAL itself: AMD keeps depth in GENERAL decompressed, and every clear in or return to it writes the
  whole 4K image (about 0.4 ms a frame). The fix is the backend tracking each image's layout and keeping depth
  targets in the depth attachment layout (read-only ones while sampled), which is Mojang's to do; nothing a mod
  can wrap around one call. 26.4.1 still ends every attachment in GENERAL. Vulkan's block atlas animation (270 draws in 5 passes) read 2.0 ms in replay against OpenGL's 0.19, but
  rising draw by draw, likely the replay's own doing; it doesn't scale with the screen.

## Rerunning

- Run every scenario from a clean tree, the machine otherwise idle, and note the commit. On 26.3 `sound.json` once
  and every other scenario on OpenGL and Vulkan took four and a half hours. `compat.json` is a visual check, not a
  measurement.
  `sound.json` needs a sound device (each run's manifest says `enhancedSounds: true`) and plays its clicks aloud,
  quietly. The session finishes normally without one, so check the manifest as soon as it ends. Run it first in a long
  set, while someone is there: a device that sleeps when the machine is idle (wireless headphones) can be gone by the
  end, or before it starts.
- Idle means idle: summarizing one scenario's recordings while the next records showed in that run's CPU timers.
- The first run of a session reads high (its world settling: longer GC pauses, slower frames); in an A B C, C B A set
  it lands on the first label. Compare that label's two repeats before trusting it.
- On the 1.21.11 bench about one recording in twenty had a stall of 2-2.8 seconds: every thread waits on the render
  thread, which has no Java samples through it (stuck in native code: the driver or the system, not ours). It isn't
  tied to an effect or a platform and the logs say nothing. One such frame can lift a recording's frame GPU mean by up
  to 0.9 ms: check the longest frame (`jfr-summary.py`) of any repeat that disagrees with its twin.
- Check each scenario's screenshots before trusting its numbers: the camera must be where the scenario means it to be
  (in the mist, facing the glass).
- Read `--spread`: when a label's repeats are further apart than the differences between labels, look for a hitch in
  that run (`python scripts/jfr-summary.py <zip>`: the longest frame, GC) and rerun it rather than averaging it in.
- Scenes of a biome share a spot, and what they build or summon stays, as does a season set by the last scenario. Give
  a scene that needs a clean spot a biome of its own, and set the season in any scene it matters to. A scene is
  remembered by name, biome change or not: moving one means renaming it.
- Have each run set what it compares explicitly, the default included: the bench folder's config
  (`fabric/run-bench/config/dsurround/dsurround.json`) is not guaranteed to be at the defaults.
- A scenario's `seed` only makes its world; an existing world of that name is used whatever its seed (the 5.4.0
  chain ran in 20261208's, made by `heat-haze.json`). Check the seed in a run's `manifest.json` before comparing it
  with another worktree's or an older chain.
- Absolute numbers drift between sessions (the waterfall scene by about a third of its frame time in one day), so
  compare labels from the same session. To compare a change, run the old and the new build back to back.
- Add a dated section for a new baseline rather than overwriting this one, so the history stays comparable. Update the
  machine table if the hardware or driver changed.
