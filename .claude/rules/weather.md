---
paths:
  - "**/effects/precipitation/**"
  - "**/effects/frost/**"
  - "**/effects/debris/**"
  - "**/runtime/weather/**"
  - "**/processing/PrecipitationHandler.java"
  - "**/processing/WindowFrostHandler.java"
  - "**/processing/WindDebrisHandler.java"
  - "**/effects/particles/*Debris*.java"
  - "**/effects/particles/Tumbleweed.java"
  - "**/runtime/variables/WeatherVariables.java"
  - "**/commands/WeatherCommand.java"
  - "**/mixinutils/StormWeatherAccess.java"
  - "**/mixins/core/MixinWeatherEffectRenderer.java"
  - "**/mixins/core/MixinClientLevel.java"
  - "**/mixins/core/MixinLevelExtractor.java"
  - "**/mixins/core/MixinParticle.java"
  - "**/mixins/core/MixinParticleEngine.java"
  - "**/dsconfigs/dimensions.json"
  - "**/shaders/core/precipitation*"
  - "**/shaders/core/damp_spot.*"
  - "**/shaders/core/window_frost.*"
  - "scripts/bench/precipitation.json"
  - "scripts/bench/frost.json"
  - "scripts/bench/wind-debris.json"
  - "scripts/bench/storm-sky.json"
  - "scripts/bench/dust-motes.json"
  - "scripts/bench/gpu-drops.json"
  - "scripts/bench/quads-split.json"
---

# Weather: storm strength, wind, roofs and shelter, particle weather, window frost, wind blown debris

(Split from AGENTS.md; loaded when Claude reads a matching file.)

## Weather
- Weather. `runtime/weather` is what the weather is (nothing there draws); `effects/precipitation` draws it; each has
  a `package-info.java` map.
- `WeatherSimulation.rainLevel(vanilla)` is the storm's strength: use it, not the world's rain level, for anything
  that should follow the storm (fog, sounds, scripts, particles, aurora). Mixins feed it into vanilla's weather:
  drawn (`MixinWeatherEffectRenderer`), ticked with its splashes and sounds (`ClientLevel.tickWeatherEffects`), and
  its rain fog (`MixinAtmosphericFogEnvironment`). The darkening of the sky, fog color, clouds, stars, sunset and
  lightmap follows it too (`OptionalHook.STORM_SKY`): 26.3 does all of that in the environment attributes' weather
  layers (`WeatherAttributes`), which read the level through one `WeatherAccess`; a client level's is
  `mixinutils/StormWeatherAccess` (as much as falls, and the thunder's share laid over it, `StormSky`), but for
  `SKY_LIGHT_LEVEL` (`Level.skyDarken`: the server's spawning light, which the light level overlay predicts), and
  the two places that read the level directly (`AtmosphericFogEnvironment.applyWeatherDarken`, the sky's
  `rainBrightness`) are redirected the same way. `isRaining()` and the server stay the world's. Shots of each in
  `scripts/bench/storm-sky.json`. The mod's weather fog adds only a dust storm's. The tick is hooked
  around the method (`@WrapMethod`, `MixinHelpers.rainTickThread`) and on what it calls (`Level.getRainLevel`,
  `ClientLevel.addParticle` and `playLocalSound`), not inside it: a mod wrapping the method (as Iris 1.10 does to
  1.21.11's `tickRainParticles`) leaves hooks inside it nothing to attach to. The wrapper has an early `order` so that
  it is the innermost. Wrappers chain, the first applied inside, and Async Particles' `tickWeatherAsync` hands the
  method on to a worker from a `@WrapMethod` of its own: with ours outside it, or around the call, the mark was made on
  the client thread and gone by then, so vanilla's splashes came through on grass, with vanilla's rain sounds and
  level, and `OptionalHook` saw nothing wrong. That setting takes effect at once, no world restart, so it's a quick
  way to compare. To see the order, run with `-Dmixin.debug.export=true` and read `.mixin.out` in the run folder.
- `WindService` ticks `Wind` and publishes it via static `SceneWind` for particles to drift; `WindSounds` scales
  sound factories marked `followsWind`. `DustStorms` decides where storms raise dust.
- Roofs (`runtime/weather/Roofs`): one shape test for the weather (`isRoof`, used by `Shelter`) and for being inside
  (`makesInside`, the ceiling scanner), with two block tags: `effects/not_roofs` (neither: leaves, fences, fence gates,
  walls) and `effects/open_roofs` (a roof for the weather, not for being inside: `#c:glass_blocks`, so a glass dome
  keeps the biome's ambience; 1.12.2's #547). A block in both is a roof for the weather.
- `Shelter.exposure` is how open to the weather a place is (sky light, and a roof from the `MOTION_BLOCKING`
  heightmap: glass counts, leaves and fluids don't). Wind, wind sounds, the weather's fog and ground fog all use it;
  don't gate weather on sky light alone, which leaks through windows and glass roofs.
- On 1.21.1 our weather and ground fog replaced `renderSnowAndRain` only when `renderLevel` called it, as other mods
  call it themselves (Ars Nouveau, into its sky texture). The same holds: particle weather cancels
  `WeatherEffectRenderer.render` and `renderOit` only inside the level's main pass (`MixinLevelRenderer`), and draws in
  `IWorldRender.WEATHER`. Vanilla's preparation of its columns is skipped too, at the level's own call in
  `LevelExtractor.extract` (`MixinLevelExtractor`, `OptionalHook.VANILLA_WEATHER_SKIPPED`): it was a quarter of the
  render thread in heavy rain, and Serene Seasons' temperature lookup for each column with it. A mod preparing the
  weather itself still gets vanilla's; one reusing the level's prepared state finds it empty (no 26.x Ars Nouveau to
  check as of 2026-11-09).
- `processing/PrecipitationHandler` runs particle weather (`PrecipitationField`, `LevelColumns`, `Landings`) and
  stands aside for shader packs, a failed shader, mods that draw weather as particles (`FeatureConflict`, the table of features that stand aside for other mods) and dimensions that draw their
  own weather. The drops' tick runs on the `dsurround-Precipitation` thread, a tick behind: `PrecipitationField.finish`
  at the start of the handler's tick, `start` at its end, with two sets of the drops (`Drops`). Each frame's quads (`DropMeshes.Kind`: drops, dust, snow flecks, window streaks, damp spots) are
  written into `QuadWriter`s on a thread of their own (`dsurround-PrecipitationQuads`, apart from the step's, which a frame's build waited behind
  at High's range) as soon as the frame's camera is set (`DropMeshes`, from `MixinGameRenderer` in
  `GameRenderer.extract`, before `LevelExtractor.extract`, `OptionalHook.PRECIPITATION_AHEAD`; started at the head of
  `renderLevel`, the render thread waited for it), for that camera and partial tick, read from the drops packed once a
  tick (`PackedDrops`) and only those inside the view's edges (`PrecipitationRenderer.Sides`); the `IWorldRender` handler uploads and draws them, or writes them on the
  render thread when the camera differs (a mod drawing the level again) or the build isn't done after
  `DropMeshes.WAIT_NANOS` (2 ms; a starved thread made frames wait 10-30 ms; timed as "- Waiting for Quads"). The
  rain, snow and motes are built in shares (`DropMeshes.PARTS`: 3, one fewer for each CPU under five; split by work,
  a mote counted as its grains, `PrecipitationRenderer.shareStart`) on as many `dsurround-PrecipitationQuads` threads
  and drawn as one (`MeshDraw`'s array `draw`); a share not done in time is written on the render thread alone, and its
  thread told to stop (checked every 64 drops; a stopped share is never drawn), or it built on into the next frame,
  whose start waited for it. The tick discards a build before the drops, or what they left, change, stopping every
  share first. The CPU draws a mote 4 grains (`DustMotes.CPU_GRAINS`; 16 cost 1.2 ms even in shares, BENCHMARKS.md
  2026-12-16), written as 1.12.2's line writes them. Dust (puffs and motes) and snow blown out of the cylinder come back in on
  the far side, as high over the ground there as they were (`PrecipitationField.WRAP_INSIDE`): removed and made anew,
  up to 78% gathered downwind, and a storm looked into was a quarter to half as thick. Rain lands before it is blown
  out (53% downwind at most), so it isn't wrapped. Anything that would come back in out of the top or bottom of the
  cylinder goes, and rain and snow above its top go as dust does: held at the edge, or kept, they made a sheet of
  flakes overhead as the camera came down (seen in game, 2026-12-16). The step may read only
  the columns and `Wind.Snapshot`; what needs the world it leaves as questions that `finish` answers. Tests use
  `tick`, which is both at once.
- Drops stop at `LevelColumns.groundHeight`: the `MOTION_BLOCKING` heightmap, raised where a block above it is solid as
  it stands but not marked solid (a mod's dynamic-shape block without `forceSolidOn`, e.g. Mekanism's energy cube, which
  the heightmap leaves out). Shelter, ground fog and frost still read the plain heightmap.
- Per dimension (`dimensions.json`): `particleWeather`, `simulateWind`, `groundFog` and `dynamicClouds`, guessed when
  absent (`DimensionInfo.drawsOwnWeather`/`drawsOwnClouds`: NeoForge's custom weather and clouds renderers for the
  dimension; sky light). The sea level is the server's (sent in `CommonPlayerSpawnInfo` since 1.21.2), and below it
  by 8 blocks is underground (`BiomeScanner`), so a `seaLevel` rule is needed only where a dimension's noise settings
  give one that doesn't fit its ground. Up to 1.21.1 the client always had 63, and a low-lying modded dimension
  played cave sounds everywhere (#118). `sunAngle` (degrees, noon 0, midnight 180) holds the sun for a dimension whose
  sun never moves, for every effect of ours: they all read it through `DayCycle.getCelestialAngle` (the day cycle, so
  the `diurnal.*` variables and the clock, fog, frost, heat haze, clouds, halos, rainbows, the aurora), which asks
  `DayCycle.fixedSunAngle` (set by `DimensionOracle`) first; the clock's hours and minutes come from it too
  (`MinecraftClock.timeOfDay`), its days from the game's time. The Twilight Forest never sets the game's sun angle,
  whose default is noon, and draws a dark starry sky with no sun or moon: it is held at 180 (1.12.2's fixed 81 read
  as sunset forever). Nothing of the game's reads it. `halos: false` turns the sun's halo and sun dogs off in a
  dimension whose sky has no sun drawn (the Twilight Forest's; held at midnight the diagnostics said "sun down", but
  a mod's sun angle could put it up), as on 1.12.2.
- `/dsweather` holds the storm strength, the wind's speed and direction, a ground fog thickness, and the clouds'
  coverage and thickness (`clouds 0-100 [thickness]`) for testing;
  disconnecting clears them.
- Weather script variables live in `runtime/variables/WeatherVariables` (`weather.*`).

## Window frost
- Window frost (`effects/frost`, run by `processing/WindowFrostHandler`): on the outside of glass
  (`effects/frosted_windows` tag; `effects/windows` is all glass, for rain streaks), independent of particle weather.
  Drawn in `IWorldRender.WINDOW_FROST`, its depth tested in the shader against a copy of what the main pass left.
  "Outside" asks `Shelter.hasRoof` (the heightmap, then `Roofs`: a tree over the window isn't a roof); under a roof,
  the side the open sky is nearer straight out from, within `FrostFaces.SKY_REACH` (4), through open blocks; only
  then sky light on either side, which glass doesn't dim, so a hut lit through its other windows reads as bright as
  its eaves (`canSeeSky` is only sky light 15, which a glass roof doesn't reduce either). Two styles (`weatherOptions.windowFrostStyle`): Overall, grown in from the
  edges over the whole pane (`FrostRenderer.grown`), and Frame (the default; `FrameFrost`, pure, tested): a band along the window's
  edges from a soft minimum of their distances (rounded corners), the middle never frosting, and snow on the sill,
  whose line the shader works out from the vertex color's channels (sides, height over the bottom, packing).
  `/dsweather frost 0-100` holds an amount to look at either.

## Wind blown debris
- Wind blown debris (2026-12-15): `processing/WindDebrisHandler` lifts pieces from plants tagged
  `wind_debris_{petals,litter,blades,twigs}` (`BlockEffectTags`) in a disc upwind of the player, as often as the wind
  there lifts the kind (`effects/debris/DebrisKind`: per-kind thresholds on `SceneWind.strength`; a breeze lifts
  nothing, its strongest gusts only petals), up to 300 at once (`weatherOptions.windDebrisDensity`), the oldest lying
  ones faded first. How a piece moves (`DebrisMotion`: flying, sliding, lying, floating, fading; a wall takes the wind
  from it, so it slides down and rests at the foot) and turns (`DebrisTumble`) are pure, seeded and Java 8 style for the
  1.12.2 port; `effects/particles/WindDebris` only hands them the wind and the world. It does its own collisions:
  `Particle.move` sets a private `stoppedByCollision` the first time a fall is stopped and never moves it again. On
  water it rides `WaterSurface` (shared with `WaterFoam`). Rings and leaves handed over are queued for the handler's
  tick, as a particle's tick may be off the client thread. Falling leaves in the `effects/settles` particle tag are
  marked in `MixinParticleEngine` and handed over by `MixinParticle` (any particle class whose tick is like vanilla's `FallingParticle`, Biomes O' Plenty's too) where they land or touch water
  (`OptionalHook.LEAVES_SETTLE`, `particleTweaks.leavesSettle`). Drawn in vanilla's translucent layers, so the overlay's
  Wind Debris row is the handler's tick and the pieces' ticks (`DebrisParticle.takeTickNanos`, through
  `AbstractClientHandler.otherNanos`), not their drawing: an own pipeline's GPU row would time a few hundred quads,
  nothing, and timing each piece's extract would cost about what it measures (`/dsprofile` has them by kind). Tumbleweeds break off dead bushes (`tumbleweeds` block tag) from
  `TumbleweedMotion.START` (0.35), up to 8 (`MAX_TUMBLEWEEDS`, by density, never none), each player's own like the
  debris: `effects/debris/TumbleweedMotion` (pure, as `DebrisMotion`: rolling, bumping, hopping a ledge, bouncing,
  stopping in a lull; broken against a wall, on water or after 45-75 s), `effects/particles/Tumbleweed` (three crossed
  planes of the bush's texture, each turned to face the camera) hands its break-up to the handler, which makes its
  twigs as debris. Plant scraps a dust devil or waterspout throws out (`VortexDebris`) are offered the same way
  (`drainThrown`): taken while there is room, they go on as debris from where they are and the scrap is removed; not
  taken, they fall as before. `DebrisCap` (pure, tested) holds the cap: fading pieces counted, room kept for each
  tumbleweed's twigs, the oldest settled faded first. Both kinds extend `effects/particles/DebrisParticle` (look, light,
  fade, tick timing, exposure the handler reads again a few a tick, as `Shelter` is client thread only), hand things
  over through `lib/collections/BoundedQueue`s, and share `DebrisCollisions` (the game's collisions only where the way isn't all air or liquid).
  `scripts/bench/wind-debris.json` holds a gale over a meadow, a cherry grove and a desert.
