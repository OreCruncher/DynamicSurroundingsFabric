---
paths:
  - "**/sound/**"
  - "**/runtime/audio/**"
  - "**/mixins/audio/**"
  - "**/gui/sound/**"
  - "**/processing/RecordDuckingHandler.java"
  - "**/processing/BiomeSound*.java"
  - "**/processing/StepAccentGenerator.java"
  - "**/lib/block/RayWalk.java"
  - "**/lib/block/ChunkCachingView.java"
  - "**/lib/compat/AmbientSoundsCompat.java"
  - "**/mixins/core/MixinSoundOptionsScreen.java"
  - "**/dsconfigs/sound_factories.json"
  - "**/dsconfigs/sound_mappings.json"
  - "**/assets/dsurround/sounds.json"
  - "scripts/bench/sound.json"
  - "scripts/bench/sound-rain.json"
  - "scripts/bench/rain-surfaces.json"
  - "scripts/bench/record-ducking.json"
---

# Sound system: enhanced sounds, fixed filters, category volumes, record ducking, voice chats

(Split from AGENTS.md; loaded when Claude reads a matching file.)

## Enhanced sounds
- Enhanced sounds: a `SourceContext` per playing source, built from an `ISoundEmitter` (a game sound's
  `InstanceEmitter`, or a voice) and its OpenAL context's `Efx`. Uploads happen on the thread where that context is
  current (`Efx.isCurrent`, asserted). The worker recalculates whatever the `ISourceProvider`s registered with
  `SourceProviders` hand it. Worker threads read the world only through `WorldContext.blocks`
  (`lib/block/NoBlockEntityView`), or, for the traces, each thread's `lib/block/ChunkCachingView` (keeps the chunk in
  hand between reads; a quarter of a trace was the level looking chunks up). Its `clip` is `lib/block/RayWalk`: the
  same blocks in the same order as vanilla's, each tested the same way (`RayWalkTests` compares them ray for ray), but
  nothing read in a section that holds only air; that halved traces in open air (`sound.json`, 2026-11-07): on the client `Level.getBlockEntity` can
  create a block entity from any thread, and mod blocks call it from shape methods, which corrupted chunk maps (#166).
  Nor may they call a `SoundInstance`'s
  `getVolume()`/`getPitch()`: each draws on the instance's `LegacyRandomSource`, which the sound engine also uses on the
  client thread and which throws when two threads meet in it; take what the worker needs when the sound starts
  (`InstanceEmitter.hearingRangeSq`). A sound's first calculation runs as it starts, on the thread playing it (the
  sound engine's, which waits), within `StartBudget` (2 ms every 50 ms, in `SourceContext`); past it the sound starts
  without effects and the workers' next pass calculates it. `sound.json`'s `burst` scene goes past it.

## Fixed filters and rain on surfaces
- Fixed filters (`runtime/audio/FixedFilter`): a sound that is a `FixedFilter.Carrier` gets a low-, high- or band-pass
  set on its direct path once, as it starts (queued on its channel after the game's start, `Efx.uploadFixed`), and no
  `SourceContext`: no reverb, no occlusion. Rain on surfaces (`runtime/weather/RainSurface`, `RainSoundInstance`, from
  `MixinClientLevel`'s rain sound) uses it, falling back to volume and pitch without `Efx` (Enhanced Sounds off).
  Filters beat pitch by ear (2026-11-21): pitch past about 1.5 sounds sped up, and a roof's rain is already at the
  game's lowest pitch, 0.5. Each channel gets a fresh OpenAL source, so a filter never carries over to the next sound.
  `scripts/bench/rain-surfaces.json` is a stage of each material to listen to (run captions, music off).
  Each rain sound plays where `RainSoundSpots` puts it, not on the rain tick's last splash: vanilla's spot is anywhere
  in the Weather Radius square (3% within 2 blocks), so a few blocks of glass underfoot got few sounds and their own
  rain came and went. Now it's `radius * roll^2` out, any way round (45% within 2), open or above decided again
  there, from the 1.12.2 line (its 20ab33f7, where a 5x5 patch went from 17 dB of swing to 3).
  `/dsdump blocks` gives each block's sound type and rain surface with what sorted it (a `rain_on_*` tag, the sound
  type, or neither), for fitting a pack's blocks: a metal block that sounds like stone needs `rain_on_metal`.

## Category volumes
- Category volumes (`soundOptions.categoryVolumes`, `sound/VolumeCategory`): groups of sounds the game's sliders don't
  set apart, each a 0-400% volume multiplying the sliders a sound already has, applied in
  `SoundVolumeEvaluator.scaleGain` (which runs as a sound starts, every tick for a ticking one, and as a slider moves).
  Footsteps, Biomes, Animals and Block Ambience (the enum's order is the sliders'; a sounds.json names Block Ambience
  `block_ambience`, its property is `blockAmbience`). They replaced `soundOptions.ambientVolumeScaling` (5.3.0, carried over
  into the three ambient ones by `@MovedFrom`); every sound `blocks.json` plays, and the waterfalls, has a category too. A sound's category is its `sounds.json` tag
  (`sound/VolumeCategories`); every sound `biomes.json` plays has one (a test checks), the player's own aside, which
  play on the Players slider (their factories). At 0, `BiomeSoundHandler` doesn't play a category's loops and calls at all
  (`VolumeCategories.isSilenced`), as footstep accents aren't worked out. Biome Tracks (`soundOptions.enableBiomeTracks`)
  turns the scanned biomes' loops off (`generateBiomeSounds`), the calls and the PLAYER and VILLAGE sounds staying;
  they stand aside for AmbientSounds (`FeatureConflict.BIOME_TRACKS`) in the dimensions it plays in only:
  `lib/compat/AmbientSoundsCompat` asks its engine's `getDimension(level)` by reflection each scan (its `silent`
  fallback, a `mute` dimension, a dimension or its own volume at 0, no engine: silent, ours play); its setting has no
  `[Off]` mark (`settings()` leaves it out), as they still play there. From 1.12.2. Footsteps also gather untagged steps (`sound/FootstepSounds`): every block's step sound (gathered in `SoundLibrary.reload`),
  `entity.*.step`, sounds a `sounds.json` gives `"ds_volume_category": "footsteps"`, and the accents
  `StepAccentGenerator` marks (armor accents play equip sounds). Each has a slider on the game's Music & Sounds page
  (`MixinSoundOptionsScreen`). No `SoundSource` constant: the class tweaker's `extend-enum` works on Fabric only, as
  NeoForge's `SoundSource` isn't an `IExtensibleEnum`. A sound's category is its factory's (`sound_factories.json`); the
  settings screen asks `ISoundLibrary.getSoundCategory` (the first configured factory, else a guess from the ID).
  `ds_category` in `sounds.json` is no longer read (removed 2026-11-28). A remapped sound (`sound_mappings.json`) plays in
  the category of the sound it replaces, not its factory's.

## Record ducking
- Record ducking (`sound/RecordDucking`, `processing/RecordDuckingHandler`, `soundOptions.recordDucking`): while a jukebox
  record plays nearby, Biomes, Animals and the mod's weather sounds (its own, and the game's rain while its storm
  sounds play it) drop to the setting, music to its square; whole within 8 blocks, none at 64, times the game's Records
  slider (not Master, which lowers the record and the ducked sounds alike), in over 1 s, out over 3 s. The records come from `LevelEventHandler.playingJukeboxSongs` (accessors `MixinClientLevelAccessor`,
  `MixinLevelEventHandlerAccessor`); applied in `scaleGain`, music refreshed while it moves (it doesn't tick). Vanilla
  26.3 doesn't stop music for a record. `scripts/bench/record-ducking.json` is a jukebox in a forest to listen to.

## Voice chat mods
- Simple Voice Chat (`runtime/audio/voicechat`): voices play in its own OpenAL context, so they get their own `Efx`
  (made in its `CreateOpenALContextEvent`). `VoiceSounds` keeps the channels (tested with a fake `Backend`);
  `OpenALBackend` does the OpenAL side. `VoiceChatPlugin` is the only class using its API (compile-only; loaded by the
  `voicechat` entrypoint / NeoForge annotation), so nothing else may reference it.
  The dev clients load it only when asked: `-PvoiceChat` on a run, or `voiceChat=true` in `dev.properties` (the IDE's runs
  after a Gradle reload; `voiceChatOf` in `build.gradle`). Its `disabled=true` still
  connects and opens its OpenAL context on joining a world: with it in, the waterfalls' volume rose over 10-15 s after
  joining though the game's gain was flat (traced, 2026-11-29); without it, no rise. Voice chat's own doing: Enhanced
  Sounds off (so none of our hook runs) still rose.
- Plasmo Voice (same package, the same `VoiceSounds` and `OpenALBackend`): `PlasmoVoiceAddon` is the only class using
  its API (`su.plo.voice.api:client`, compile-only, from repo.plasmoverse.com; LGPL-3.0, never shipped). No entrypoint:
  `Client.initializeClient` hands it to `ClientAddonsLoader.INSTANCE.load` when `KnownMod.PLASMO_VOICE` is installed,
  which holds addons until Plasmo Voice starts, so the order doesn't matter. Plasmo Voice also has its own OpenAL device
  and context, current on one thread ("Al Output Device ..."): `DeviceOpenEvent` comes there with it current (the
  input device raises it too: only `AlContextOutputDevice`), `DeviceClosedEvent` after the context is destroyed.
  `AlSourceWriteEvent` comes on the source's own thread, so the addon reads the source on the device's
  (`runInContextAsync`). Sources have no channel or position in the API: keyed by their OpenAL name (`getPointer()`),
  position read from `AL_POSITION`, which Plasmo Voice sets just before each write; a relative source isn't positional.
  `AlSourceClosedEvent` (before the source is deleted) drops the channel, as OpenAL reuses names. Its own occlusion
  (a volume drop) is held off while ours runs, with `setDisabled`, which is never saved to its config. Singleplayer
  works for testing (it starts its voice server in the world); Hear Own Voice plays through a loopback source at the
  eyes. Dev clients load it with `-PplasmoVoice` or `plasmoVoice=true` in `dev.properties` (`devFlagOf`); it opens
  the microphone on joining. Only betas (2.2.0-beta.x) are on 26.3 so far; `pv-addon-soundphysics` (MIT) is
  Plasmo's own example of hooking in.
