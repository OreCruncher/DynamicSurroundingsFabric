---
paths:
  - "**/effects/aurora/**"
  - "**/effects/lightning/**"
  - "**/effects/clouds/**"
  - "**/effects/groundfog/**"
  - "**/effects/heathaze/**"
  - "**/effects/halo/**"
  - "**/effects/rainbow/**"
  - "**/processing/fog/**"
  - "**/processing/FogHandler.java"
  - "**/processing/GroundFogHandler.java"
  - "**/processing/HeatHazeHandler.java"
  - "**/processing/CloudHandler.java"
  - "**/processing/LightningHandler.java"
  - "**/processing/AuroraHandler.java"
  - "**/processing/HaloHandler.java"
  - "**/processing/RainbowHandler.java"
  - "**/processing/SkyEffects.java"
  - "**/commands/AuroraCommand.java"
  - "**/commands/WeatherCommand.java"
  - "**/mixins/core/MixinFogRenderer.java"
  - "**/mixins/core/MixinCloudRenderer.java"
  - "**/shaders/**/aurora*"
  - "**/shaders/core/clouds.*"
  - "**/shaders/**/ground_fog*"
  - "**/shaders/core/lightning.*"
  - "**/shaders/include/heat_haze.glsl"
  - "**/shaders/core/heat_haze.fsh"
  - "scripts/bench/aurora.json"
  - "scripts/bench/aurora-cinematic.json"
  - "scripts/bench/lightning.json"
  - "scripts/bench/clouds.json"
  - "scripts/bench/ground-fog-field.json"
  - "scripts/bench/swamp-fog.json"
  - "scripts/bench/heat-haze.json"
  - "scripts/bench/nether-haze.json"
---

# Sky and fog: realistic aurora, lightning, dynamic clouds, fog past the render distance, ground fog, heat haze

(Split from AGENTS.md; loaded when Claude reads a matching file.)

## Realistic aurora
- Realistic aurora (`effects/aurora/RealisticAurora*`, `shaders/core/aurora_realistic.*`; the package's
  `package-info.java` has the whole): the Java model mirrors the shader (`Arc.northAt` is `arc_north`, constants such as `FIELD_CELL`), and tests
  check the shader's text and constants against it, so change both. Its uniform block is in
  `shaders/include/aurora_realistic.glsl`. Anything that
  moves at a speed that changes goes through `RealisticAuroraMotion`, never `time × speed`. `/dsaurora activity|phase|
  colour` holds a look to check it; a GLSL error (a redeclared name, say) turns the whole effect off, so check the log
  for `Loaded the dsurround:pipeline/aurora_realistic shader` after any shader change.

## Lightning
- Lightning (`effects/lightning`, run by `processing/LightningHandler`): branching bolts in place of vanilla's (from
  `ClientLevel.addEntity`, shaped from the bolt's seed; vanilla's submit skipped for those seeds, both
  `OptionalHook.LIGHTNING_BOLTS`) and the sky's own strikes through a thunderstorm, mostly upwind
  (`Strikes.strikeAngle`, from `WindService`), with distance-delayed thunder. Drawn in `IWorldRender.LIGHTNING`,
  after the weather and the ground fog. Gated by `Configuration.ScaryContent` (`allowScaryContent` && `enableLightning`; script
  `global.allowLightning()`) and vanilla's Hide Lightning Flashes (no sky strikes, no flicker).
  `/dsweather lightning [ground|spider|sheet]`.
  With dynamic clouds drawn, a strike's cloud glow lights the clouds from inside (`CloudLights`, up to 8 points a
  frame, passed by `LightningHandler` to `CloudHandler`) instead of being drawn as patches. Strikes dim with distance
  against the fog's reach (`Strikes.visibility`, with `FogHandler.viewReach`: the nearer of the weather's fog and the
  render distance's).

## Dynamic clouds
- Dynamic clouds (`effects/clouds`, run by `processing/CloudHandler`): blocky columns on vanilla's 12-block cells,
  each with its own base and top, in place of vanilla's (`MixinCloudRenderer` cancels `CloudRenderer.render` when
  ours draw; `OptionalHook.DYNAMIC_CLOUDS`; off for Distant Horizons, which turns vanilla's clouds off and draws its
  own: `FeatureConflict.DYNAMIC_CLOUDS`). Three pipelines in one pass to the main target, in `IWorldRender.CLOUDS`, vanilla's `prepare`, `render` and `renderOit` canceled:
  the settled part's depth, then its color, then the changing part fading, no depth. The grid follows the Cloud
  Distance option; the light on them is vanilla's cloud color (the environment's). `runtime/weather/CloudCover` is
  what the weather calls for: fair puffs that build up in the afternoon, a storm's lowered, thickened deck, thunder
  towers, high streaks. Lightning strikes start from `CloudHandler.cloudBase()` when ours are drawn. Every player sees
  the same clouds: they drift with `runtime/weather/UpperWind` and change shape by the game time alone (never a
  session's ticks or the player's wind), and each cell's cover follows the biome under it. Quads are kept in 4x4-cell
  `CloudSections`, rebuilt only where cells changed (at most every `SECTION_TICKS`), positions from an anchor cell so
  they survive the grid moving, each section in slots of its own (`CloudArena`, a settled and a changing one: a
  rebuild copies and uploads only the sections built; packed once a third is free), as `POSITION_TEX_COLOR`. Each
  slot's used part is drawn as a run of its own in one `multiDrawIndexed` (OpenGL has it); without a multi-draw
  (Vulkan on AMD's driver) every slot is drawn whole in one draw, the room zeros that draw nothing, as a draw a slot
  cost 0.2 ms of CPU. In a storm most cells change each turn, so the changed sections found every `SECTION_TICKS`
  are over half of them: they are queued nearest the camera first and built over the next `SPREAD_TICKS`, a share
  each frame (`CloudSections.queue`/`drain`, the share counted from the queuing frame's partial tick), and a pack
  reuses a spare buffer (allocating one each time was its 1-3 ms). Only a new grid is built at once. Timer
  `- Sections`, under `Clouds`, which times building and drawing.
  1.21.1's Cloud Distance option
  (`weatherOptions.cloudDistance`) isn't here: vanilla's is.

## Fog range
- Fog with a mod that draws terrain past the render distance (one tried multiplies the environmental fog's range
  only while it ends past 0.9 of the render distance): `FogHandler` holds our fog back and puts it in at the return
  of `FogRenderer.setupFog` (`MixinFogRenderer`, priority 1100 to run after such a mod's handler there; on NeoForge
  one may use `ViewportEvent.RenderFog`, fired before it), stretched by `processing/fog/ExtendedViewFog`. It keys off
  `renderDistanceEnd` past the render distance, not the mod. Before this a dust storm snapped the view from 2 km to
  230 blocks at 25% (seen in game, 2026-11-08).

## Ground fog
- Ground fog (`effects/groundfog`, run by `processing/GroundFogHandler`): mist in biomes with `groundFog` in
  `biomes.json`, drawn by a ray-marched screen pass (`GroundFogVolume`) over a per-column grid (`GroundFogField`),
  scaled by `GroundFogConditions` (time of day, wind, rain, shelter). Ground heights come from the client's
  `MOTION_BLOCKING` heightmap: the server never sends `MOTION_BLOCKING_NO_LEAVES`, so on the client it is empty.
  Noise positions wrap at `GroundFogVolume.NOISE_WRAP`, a whole number of every noise's cells (a test checks), or a
  wrap shows as a jump. Three fullscreen passes (march, smooth, composite) share `shaders/include/ground_fog.glsl`;
  the matrices the world was drawn with (view bobbing is in the projection) reach them through their block. Drawn in
  `IWorldRender.GROUND_FOG`, before the rain.

## Heat haze
- Heat haze (`effects/heathaze`, run by `processing/HeatHazeHandler`, ported from the 1.12.2 line; the package's
  `package-info.java` has the whole): the scene copied and redrawn over itself bent by rising noise, one screen pass
  drawn last of our effects (`IWorldRender.HEAT_HAZE`), so weather, fog and particles waver too. Everywhere, the
  stronger of `heatHaze` in `dimensions.json` (the Nether's 1) and in `biomes.json` (deserts and badlands 1, lush
  ones 0.6, savannas 0.4), averaged over 41x41 columns and scaled by sun, storm, clouds and sky light
  (`HeatHazeConditions`, with `ISeasonalInformation.getWetSeason`: Serene Seasons' tropical wet season); and over
  lava, fluids at 1000 K or more (`lib/platform/FluidTemperature`, which each platform sets: NeoForge's `FluidType`,
  Fabric API's `FluidVariantAttributes`) and magma near the camera in any dimension (`HeatField`, kept up from
  `IBlockUpdates` and `IChunkLoad`, handed to the shader as a texture, `HeatGrid`). Off under water or lava, with a
  shader pack, and in the Low preset. `/dsweather haze 0-100|clear`; `scripts/bench/heat-haze.json`.
  Each hot column also keeps whether its hot air is under the sky (`HotColumns`: any sky light over the surface, or
  beside a fall's foot); with the camera out in the open (sky light 8 or more at the eyes,
  `HeatHazeHandler.OPEN_SKY_LIGHT`) the pass is drawn for those only (`HeatField.hasSurfaces`), in a cave, a closed
  building or the Nether for any. The field's band reaches 32 to 39 blocks under the eyes, so cave lava under the
  ground drew the pass over the whole screen for nothing (found on 1.12.2's seasons bench, 2026-12-10; here the plains
  at night: 0.25 ms of GPU at 1080, 1.3 at 4K). Lava deeper in a cave isn't hazed seen from its mouth.
