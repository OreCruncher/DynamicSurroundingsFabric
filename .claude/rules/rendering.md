---
paths:
  - "**/effects/**"
  - "**/shaders/**"
  - "**/eventing/IWorldRender.java"
  - "**/eventing/ISkyRender.java"
  - "**/mixins/core/MixinLevelRenderer.java"
  - "**/mixins/core/MixinShaderManager.java"
  - "**/mixins/core/MixinGameRenderer.java"
  - "**/mixins/core/MixinQuadParticleGroup.java"
  - "**/lib/compat/IrisCompat.java"
  - "**/profiling/RenderTimer*.java"
  - "**/processing/GroundFogHandler.java"
  - "**/processing/CloudHandler.java"
  - "scripts/bench/screen-passes.json"
---

# Rendering: shaders and pipelines, uniform blocks, Vulkan, how 26.3 draws a level

(Split from AGENTS.md; loaded when Claude reads a matching file.)

## Shaders, pipelines and buffers
- Shaders: one `effects/ModShader` per `RenderPipeline` (`SoftParticles.SHADER` and `FLAME_SHADER`,
  `AuroraRenderer.SHADER`, `RealisticAuroraRenderer.SHADER`, `CinematicAuroraRenderer.SHADER`, `PointLights.SHADER`, `PrecipitationShaders.SHADERS`, `FrostRenderer.SHADERS`,
  `GroundFogVolume.SHADERS`), listed in `ModShaders.SHADERS`. Not added to vanilla's `RenderPipelines` (a failure there
  rejects the reload); `MixinShaderManager` compiles them after each shader reload. Drawing goes through
  `ModShader.run` / `RenderFailSafe`: a failure is logged once and the effect turned off until resources reload.
  With an Iris shader pack every `ModShader` is unusable; a pipeline of ours that still draws then (the soft particles'
  vanilla-shader fallbacks, fireflies) must be given one of the pack's programs with `IrisCompat.assignPipeline`, or
  Iris draws it with none and it vanishes ("Missing program ... in override list" in the log).
- Uniform blocks: `Std140Builder.putVec3` always takes 16 bytes, but std140 puts a following `float` in a `vec3`'s
  fourth slot. Write a `vec3` and the `float` after it as one `putVec4` (and `putVec4()` in the size), or every value
  after it is read 4 bytes off (ground fog drew nothing until this was found).
  Our uniform blocks are plain `GpuBuffer`s (`USAGE_UNIFORM | USAGE_COPY_DST`, written each frame with `writeToBuffer`
  from `Std140Builder.onStack`; made once with their data where it doesn't change while the device lives), not
  `MappableRingBuffer`s: its `rotate()` sets a fence, and the one after the aurora held the GPU idle 2.2 ms a frame on
  1.21.11 (AMD). 26.2's recordings didn't show it, but other drivers might.
- Vulkan: never pass a matrix or array between shader stages. `IntermediaryShaderModule.rebind` gives each fragment
  input one location, but a `mat4` takes four, so they overlap and don't match the vertex side: that crashed AMD's driver
  (26.10.1, RX 7600) in `vkCreateGraphicsPipelines` at startup. A fragment shader must also declare every output of its
  vertex shader, in order, as locations are counted over the ones it declares. With two color targets, write
  `location = 0` first: ground fog wrote its `sceneDistance` before `fragColor`, and the color was lost, with the
  timers looking healthy. Vanilla does none of these, so none of it shows there. Work matrices out in Java and put them
  in the effect's own block;
  `effects/LevelProjection` holds the frame's projection, view bobbing included, which `RenderSystem` only has as a
  GPU buffer. Timestamps are ticks: `RenderTimer` scales them by `DeviceInfo.timestampPeriod`. NeoForge's early window
  is OpenGL, so Vulkan needs `earlyWindowControl = false` in `config/fml.toml`. A failed start resets the game's
  Vulkan option to default: `-PgraphicsBackend=vulkan`, on any run, is a launch argument, which holds.
- View bobbing is in the projection matrix, and moves the camera a little as well as turning it. A screen pass that
  turns pixels back into directions (the realistic aurora) takes each one between two unprojected points along the
  pixel's line, not from the camera to one point near it, or every direction swings as the player walks.
- `RenderPipeline.Builder` defaults to no depth state: no test and no writes. Set one on every pipeline that should
  test or write depth (`ModShaderTests` checks the clouds' depth pass).
- Particle pipelines cull back faces: wind quads counter-clockwise as the camera sees them.
- Effects write their geometry with `effects/QuadWriter` (particle or position-texture-color quads, straight into
  memory) and draw it with `effects/MeshDraw`, which checks the writer's format against the pipeline's: those two are
  the only places an effect meets the game's buffer types, so a render API change lands there. `BufferBuilder` and
  `VertexConsumer` remain only where geometry is handed to vanilla's own drawing (footprints, the light level overlay,
  lightning for shader packs).
  A shader effect's per-frame values are worked out with no GPU into a frame record (`GroundFogFrame`, `AuroraFrame`,
  `RealisticAuroraFrame`, `PointLightFrame`), unit-tested; the renderer only packs it into its uniform block (the
  matrix, then the record's vec4s in order: `effects/FrameBlock`, which the screen effects' records implement, or a
  `pack` method where the block differs), so that packing is all a render API change touches. A new value goes in the
  record, in the block's order, and in its shader include.
  Passes over the whole screen (ground fog's three, the realistic aurora and its composite) go through
  `effects/ScreenPasses`: `pipeline` starts their pipelines (one triangle from the vertex index, no vertex buffer, no
  culling), `draw` opens the pass, sets the pipeline, binds and draws, and `Reduced` keeps a target at a share of the
  screen's size.
- Rendering is 26.3's: pipelines (`com.mojang.renderpearl.api`), `RenderPass`, GPU buffers, uniform blocks (std140, `MappableRingBuffer`), particle
  layers and extraction. Depth is reverse-Z (cleared to 0). "How 26.3 draws a level" below has how the aurora, soft
  particles and point lights hook in. GPU timings (`RenderTimer`) go through the device's timestamp queries: no raw OpenGL, as 26.3
  can run on Vulkan.

## How 26.3 draws a level
- How 26.3 draws a level (`LevelRenderer.addMainPass`): there is no weather pass and no separate weather, translucent,
  particles or clouds target (`OutputTarget` is gone, and Fabulous is only a graphics preset). With Improved Transparency
  off, translucent things, clouds, weather and the world border all draw inside the one render pass the solid world
  opened, on the main target; opening a second pass, or copying or uploading anything, throws "Close the existing render
  pass" (a texture made on first use has to be made before the pass). With it on, they go through order-independent
  transparency (`executeOit`: three `OitStage`s and a composite).
  So everything of ours that needs its own pass goes through `eventing/IWorldRender`, fired from `MixinLevelRenderer`
  before `executeOutline`, outside any pass, with phases for the order of the layers (particle lights, frost, clouds,
  ground fog, weather, default, lightning). A new effect registers with a phase; one with no phase runs in default.
  The aurora's `ISkyRender` comes once the sky's pass is closed, for the same reason. What follows from drawing after the
  pass:
  - Soft particles are drawn inside the open pass, so they read the previous frame's depth, copied in the particle lights
    phase: there is no gap to copy this frame's in, with Improved Transparency off. The copy is one frame old in a fast
    turn; the fade hides most of it. It is made only while something reads it: soft particles about, in view or not
    (`DepthDemand`: each says so as it ticks, or turning toward one would show a frame of hard edges; a new one that
    isn't a `SoftPuffParticle` calls `SoftParticles.keepDepth()` in its `tick`), or lights or streaks that frame (timer
    `Scene Depth`). With it on they read this frame's, copied before its stages
    (`SoftParticles.captureBeforeTransparency`), and so does everything else that reads the copy: point lights, ground
    fog, dust. That copy also goes back to the main target before our effects draw, or mist in the depth hides clouds and
    weather behind it in a hole of its shape. So all of them see solid things only: with it on, clouds, rain and fog
    behind glass or water are drawn over it, untinted by stained glass, and point lights fall on what is behind it (seen
    in game, 2026-11-05; accepted, as the depth can't tell glass from particles once the stages have run).
  - Frost tests against the depth the main pass left, translucent blocks in it, so water or stained glass in front of
    frost hides it.
  - With Improved Transparency off, our rain and clouds behind stained or tinted glass aren't seen, as vanilla's aren't
    (seen in game, 2026-11-04): that glass leaves its depth; through clear glass they are.
  - Point lights and streaks are drawn after the translucent particles, not before them; rain over the world border.
  - With Improved Transparency on, the main target's depth holds only solid things until its composite, which writes
    the nearest translucent thing wherever anything was drawn, a particle's faintest edge included: seen with
    RenderDoc, those edges lit up as rings of specks under the point lights, and ground fog stopped at them. So a depth
    copy is made before the stages, or a particle fades out against where it just was. All three stages
    must drop the same pixels: one only the depth bounds stage drops (under 0.01 alpha) gets the far plane from the
    composite, a hole in the depth that clouds show through (seen as rings at the edge of mist). Particle layers need a set for the stages (or `drawLayers`
    throws): `RenderPipelines.OIT_PARTICLE`, or ours in `SoftParticles`, the same shader with `OIT` and, for added
    light, `OIT_ADDITIVE`. Vanilla's weather and clouds have theirs (`renderOit`, canceled for ours).
- Shaders: every stage is compiled to SPIR-V, so `#version 330`, `#extension GL_ARB_separate_shader_objects : require`,
  `#include` (not `#moj_import`), `layout(location = N)` on every input and output (a vertex shader's attributes in the
  vertex format's order), `gl_VertexIndex`. An include has no `#version`. Pipelines are compiled on demand through
  `RenderSystem.getCompiledPipeline`, and `RenderPass.setPipeline` takes the compiled one. `ShaderRulesTests` holds
  every pipeline of ours to these (and the Vulkan rules above: what a vertex shader hands its fragment shader, by
  location and type, after the pipeline's defines; the screen effects' blocks against their frames), with
  `testing/ShaderSources.program` and `blockSize` for a new check.
  - Blend alpha as "over" (`ONE, ONE_MINUS_SRC_ALPHA`), not the default's `ONE, ZERO`, or piled-up color outgrows its
    alpha.
