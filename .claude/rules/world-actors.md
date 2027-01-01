---
paths:
  - "**/effects/actors/**"
  - "**/processing/WorldActorHandler.java"
  - "**/commands/ActorCommand.java"
  - "**/shaders/core/apparition.*"
  - "scripts/bench/apparitions.json"
  - "scripts/bench/dust-devils.json"
  - "scripts/bench/firespouts.json"
  - "scripts/bench/snowspouts.json"
  - "scripts/bench/waterspouts.json"
  - "scripts/bench/wisps.json"
---

# World actors: dust devils, spouts, wisps, apparitions

(Split from AGENTS.md; loaded when Claude reads a matching file.)

## World actors
- World actors (`effects/actors`, run by `processing/WorldActorHandler`; dust devils, snowspouts (both `GroundVortex`, a
  `Style` each), waterspouts, firespouts, wisps and apparitions so far):
  client-side things that move through the world, no entities. Every player in a world sees the same ones:
  `ActorSpawns` gives each 128-block cell one chance per kind every 1200-tick slot, hashed from the world's
  `BiomeManager.biomeZoomSeed` (class tweaker), and an actor's whole life is worked out from its seed (`VortexPath`, a
  `Shape` per kind), so one met part way through is where it is for everyone. One dropped as the player leaves it behind
  forgets that its chance was looked at, so coming back finds it again (not one that is over or broke up). Biomes give
  them through `actors` in `biomes.json` (`actor`, `conditions`, `chance`: a number or a script giving one; a later
  rule replaces, a plain 0 removes), dimensions through `worldActors` in `dimensions.json`. A sound that follows one
  needs a range to match its size: a factory volume over 1 carries it further without making it louder (a waterspout
  drifting past 22 blocks was silent). Conditions are evaluated at the
  player, so a script on the player's own state would make players disagree. `/dsactor [kind] [seed] [bearing]` summons one ahead (a seed gives the same one every time; without one, the reply names the seed picked). A bearing (compass degrees) has a vortex drift that way rather than with the day's wind, whose day is the level's game time: it goes on while the time of day is held, so a bench scene that left it out saw its vortices go another way each launch.
  Apparitions are the one kind not made of particles: the game's villager model posed by us and written into a
  `QuadWriter` through `ApparitionRenderer`'s own `VertexConsumer` (depth pass, then color), its textures a
  villager's of its biome and a seeded profession, layered in the shader (`ApparitionLook`), drawn from
  `WorldActorHandler` in the default `IWorldRender` phase; gated by Scary Content, up to three at once (a cell has
  three chances a slot, at 1, 0.5 and 0.25 of the biome's: `Type.shares`, `ActorSpawns.plan`'s `index`), met within 48 blocks
  (dropped past 64, `Type.range`/`keepRange`), so a far one behind trees never holds a place. Two
  that meet are nudged apart as mobs are (`Apparition.makeRoom`, only onto ground it can stand on). Their
  chances triple in the week either side of Halloween (`platform.isCurrentDateInRangeOf` in `biomes.json`). They walk around
  what is in the way (`ApparitionRoute`, A* over loaded blocks), so the way between haunts is each player's own.
  Under a roof (the Nether's) the heightmap is the roof, so ground is looked for nearest a height (`RoofedGround`): the
  player's for one starting, a wisp light's own last ground after; and wisps are met within 64 blocks there
  (`Type.roofedRange`), as cliffs hide farther ones. The Nether has no night (`diurnal.isNight()` is false), so its rules
  have no night condition.
  A new kind is an `ActorKind`, a row in `WorldActorHandler`'s `types` (shape, sound, config switch, where it can
  start, the ground its biome is read at, how one is made) and its class: a whirl extends `VortexActor` (life, break-up,
  sound) and gives what is under its foot and what it shows; its particles follow the funnel with a `FunnelOrbit`.
