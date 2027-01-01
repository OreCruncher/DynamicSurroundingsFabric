---
paths:
  - "**/lib/seasons/**"
  - "**/effects/seasons/**"
  - "**/processing/SeasonalTintHandler.java"
  - "**/commands/SeasonCommand.java"
  - "**/runtime/weather/Windstorms.java"
  - "**/mixins/sodium/**"
  - "**/mixins/core/MixinBlockColors.java"
  - "**/mixins/core/MixinSectionCompiler.java"
  - "**/mixins/core/MixinSimpleModelWrapper.java"
  - "**/mixins/core/MixinSpriteLoader.java"
  - "**/mixins/core/MixinBlockModelLighterCache.java"
  - "**/mixins/core/MixinFallingParticlesLeavesBlock.java"
  - "**/mixins/core/MixinClientLevel.java"
  - "**/dsconfigs/seasonal_leaves.json"
  - "scripts/bench/seasons.json"
  - "scripts/bench/seasons-mesh.json"
  - "scripts/bench/seasons-far.json"
---

# Simulated seasons, seasonal colors, leaf thinning, falling leaves, windstorms, Sodium

(Split from AGENTS.md; loaded when Claude reads a matching file.)

## Seasons
- Without either, `SeasonManager` picks `SimulatedSeasons` (5.4.0), which answers as vanilla while
  `seasonOptions.simulated.enableSimulatedSeasons` is off (no restart). Its calendar (`lib/seasons/SeasonCalendar`, `SubSeason`)
  is the overworld clock's day: 12 sub-seasons, three a season of its own `springDays`...`winterDays`, early spring on
  day 0, worked out once a day, days turning at midnight (`SeasonCalendar.day`: clock + 6000); a season at 0 is skipped, the look eased toward the next season over the last
  `SeasonCalendar.EASE_DAYS` before the gap (`Place.blended`: colors, thinning, falling leaves and temperature work
  out both and blend), and with all four at 0 the year stands still in mid spring (the config screen refuses that,
  through `lib/config/NotAllZero`, but a file or preset can't be stopped);
  `/time set <ticks>` starts the year again, a named time (`/time set day`) only moves forward. Temperature offsets are
  eased between sub-seasons' middles, only for biomes from 0.15 to 0.8 in dimensions with sky, days and no roof.
  Vanilla's rain or snow follows through `MixinClientLevel`'s return hook on `ClientLevel.getPrecipitationAt` (also what
  `GroundWetness` and the player's `biome.*` precipitation ask). `/dsseason [sub_season|clear]` holds one; the bench
  lets it go. Run with `-Pseasons=none` to try it.
- Seasonal colors (`effects/seasons`, `processing/SeasonalTintHandler`): `MixinBlockColors` wraps every tint source as
  it is registered (`SeasonalTintSource`), and the wrapper learns what a block is from which biome color it asked
  `ClientLevel.getBlockTint` for (noted by `MixinClientLevel`): grass, foliage (leaves, vines) or dry foliage (leaf
  litter); fixed-tint leaves (birch) by `#minecraft:leaves`. So chunks, breaking particles and falling leaves all
  follow, mods' blocks too. The change is scaled by how green the game's color is (`SeasonalColors.greenness`: an
  autumnal biome keeps its own) and whether the biome has seasons (`#dsurround:no_seasonal_tint` opts out). Autumn
  colors come from tree-sized Voronoi patches (`LeafPatches`, position only) picking from the leaf block's palette in
  `dsconfigs/seasonal_leaves.json` (`SeasonalLeaves`), each patch turning on its own day; `effects/evergreen_leaves`
  never turn. The handler hands a new `Look` over once a day (or on a setting, hold or reload) and marks the sections
  in view dirty (`setSectionRangeDirty`), so they rebuild keeping their old look until then, a ring of columns at a
  time from the camera outward over 5 seconds (`effects/seasons/RingRebuild`): all at once held one frame 36-122 ms at
  each change, the game's next buffer waiting behind thousands of mesh uploads (`seasons-mesh.json`, 2026-12-09).
- Leaf thinning (`effects/seasons/ThinnedLeaves`, `LeafThinning`): `MixinSpriteLoader` stitches the block atlas with
  three thinned copies of each leaf texture (named `leaves`, with gaps, not translucent: 25/45/65% of its pixels gone,
  in 2x2 blobs from its gaps, nested, so holes survive mipmaps), and a leaf block's quads are swapped for a copy's
  while its chunk is built; past 40% bare some blocks lose their leaf quads altogether, inside the crown first
  (neighbors read from the section's region), as thinned faces alone left crowns solid at range.
  Thinning leaves also shade their neighbors' corners less (`MixinBlockModelLighterCache`, where vanilla's lighter and
  Indigo both read ambient occlusion), or a trunk inside a bare crown stayed nearly black.
- Settings: Season Options holds what follows any provider (thinning, falling leaves, windstorms); its `simulated`
  group (`SimulatedSeasonOptions`) the calendar, lengths, temperature and colors, which the seasons mods do
  themselves. Thinning and falling leaves need a place in the year: `ISeasonalInformation.yearPlace()` (simulated's
  `Place`; Serene's cycle ticks, `SeasonCalendar.fromCycle`; Ecliptic's solar term and day in it, `fromSolarTerm`),
  at a day's resolution so chunks rebuild once a day (`SeasonalTintHandler`).
- Falling leaves (`effects/seasons/LeafFall`, `MixinFallingParticlesLeavesBlock` on the game's chance a display tick
  drops one): up to about 4.6x while a patch thins, 0.2x once bare (`seasonOptions.seasonalFallingLeaves`), times
  `1 + 3 * wind²` (the wind's strength at the block as a share of a full storm's, `SceneWind.strength`, with Wind
  Blows Particles), capped at 30% a sample (a late autumn gale reaches it). `tinted_leaves` and `pale_oak_leaves` are in `wind_blown`, so they drift.
- Windstorms (`runtime/weather/Windstorms`, `seasonOptions.enableWindstorms`): 30% of autumn days and 35/15/3% of early/mid/late spring's, a
  dry storm's wind for 3-8 game hours from the clock alone (shared), with any seasons provider, and on 8% of any days
  with none (`NO_SEASONS_CHANCE`: before, players with no seasons never had one);
  `Wind.tick` takes the larger of it and the rain's wind, and gusts come closer together. The
  block comes from `SectionCompiler.compile`'s loop (`MixinSectionCompiler`, both of NeoForge's overloads) and the
  quads from `SimpleModelWrapper.getQuads` (`MixinSimpleModelWrapper`), not `ModelBlockRenderer`: Fabric API's renderer
  redirects `tesselateBlock` to its own, which reads quads there too. Mods building chunks themselves or with
  models of their own keep full leaves. Cutout quads only, and only with Fancy leaves (Fast draws leaves solid).
- Sodium (`mixins/sodium`, `@Pseudo` mixins applied only with it installed, `DSurroundMixinPlugin.OPTIONAL`, handlers
  taking only the game's types: nothing is compiled against Sodium): it colors grass and the biome-tinted leaves (oak,
  jungle, acacia, dark oak, mangrove, vines) with providers of its own that never ask a tint source, so the season's
  change is made to each corner's color once Sodium has blended it (`MixinSodiumBlendedColorProvider`: once a sample
  was 16 calls a quad, a forest section 60% dearer); it copies each block's tint sources at the head of
  `BlockColors.register`, before ours wraps them, so its adapter of them gets them wrapped (`MixinSodiumColorProviders`:
  birch, spruce and mods' leaves stayed green); its level slice answers biome colors itself, so it notes the resolver
  as `MixinClientLevel` does (`MixinSodiumLevelSlice`). Thinning: Sodium reads a model's quads through
  `SimpleModelWrapper.getQuads` too, so only the block being built is noted, from its block renderer
  (`MixinSodiumBlockRenderer`: the section's level as it is prepared, each block in `renderModel`, let go at release
  and before the loader's mesh appenders), with its own Fancy/Fast flag; the leaf shade is lifted in its light data
  (`MixinSodiumLightDataAccess`, the same `BlockState.getShadeBrightness` call). Its hooks are optional
  (`OptionalHook.SODIUM_*`), its classes loaded at the hook check so a Sodium that changed them shows; checked with
  Sodium 0.9.4 on both loaders (`neoforge/run-pack/sodium`, `fabric/run-pack/sodium`, `runClientPack -Ppack=sodium`;
  BENCHMARKS.md, 2026-12-22). Grass stays per block: a grass
  color resolver (as Serene Seasons does) cost the same under Sodium, which refills its color cache each build, and made
  vanilla's season change dearer, its tint cache cleared (2026-12-21).
