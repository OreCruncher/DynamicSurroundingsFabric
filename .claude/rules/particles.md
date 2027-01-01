---
paths:
  - "**/effects/particles/**"
  - "**/effects/systems/**"
  - "**/effects/blocks/**"
  - "**/effects/entity/**"
  - "**/processing/AreaBlockEffects.java"
  - "**/processing/EntityEffectHandler.java"
  - "scripts/bench/waterfall-mist.json"
  - "scripts/bench/fireflies.json"
  - "scripts/bench/firefly-bushes.json"
  - "scripts/bench/steam.json"
  - "scripts/bench/burning-lights.json"
---

# Particles and random block effects

(Split from AGENTS.md; loaded when Claude reads a matching file.)

## Our particles
- Our particles (`effects/particles`) stay the game's own particles, not a system like the weather's drops: the
  package's `package-info.java` says why, and what to measure before converting one (waterfall mist the likely one).
  A particle's `tick` isn't always on the client thread: Particle Core ticks particles on several threads at once, and
  Async Particles on a worker. So `tick` touches no shared state unguarded, and no `level.getRandom()` (fine in a
  constructor): an unguarded map in `WaterFoam` crashed with Particle Core (#213).

## Random block effects
- Random block effects: one `effects/systems/RandomBlockEffectSystem` (one effect per block), sampling where
  `RandomBlockSampler` says: vanilla's near (16) and far (32) triangular spreads, 667 each a tick, which also play the
  blocks' sounds; past 32, an effects-only tail out to `blockEffectRange`, kept only where the inner spreads fall short
  of it, so the rate a block falls smoothly with distance (`RandomBlockSamplerTests`). `/dsprofile` recordings carry
  the rate by distance for `jfr-summary.py` to compare.
  The near and far samples are the game's own: `MixinClientLevel` (an argument change at `doAnimateTick`'s call to
  `Block.animateTick`, `OptionalHook.DISPLAY_TICK_SAMPLES`) hands each block vanilla's display tick reads, the same
  spreads around the same block, to `DisplayTickSamples`, and the system takes them the next tick instead of reading
  them again (from 1.12.2's 025749ce). Where none came (the hook missing, another mod replacing the loop, the game
  paused) it draws its own; the diagnostics overlay's `[Random]` line says whose.
