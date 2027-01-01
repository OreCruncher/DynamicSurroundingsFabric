---
name: sound-sourcing
description: >-
  Find, judge, clean, cut, synthesize or credit sound files (OGG clips, loops, ambience) for the mod: searching Freesound, matching a clip to its source, sound-cut recipes, loudness survey, CREDITS.md sync. Use before adding or replacing any sound, or when asked about a sound's level, source or license.
---

# Sourcing, cutting and crediting sounds

Read `SOUND_REWORK.md` first: it records every sound's source and what was already searched and ruled out. How sounds
are played (volumes, filters, categories) is in `.claude/rules/sound-system.md`.

## Loudness survey
- Sound loudness survey (needs ffmpeg): `python scripts/sound-survey.py [--csv out.csv]` — level per OGG, events
  whose variants differ, stereo files, clipping, leading silence, files `sounds.json` doesn't use.

## Finding and judging sources
- Finding and judging sources (numpy and ffmpeg, but for the search): `python scripts/freesound-search.py "query"...
  [--license cc0|by] [--user NAME --previews DIR]` shortlists Freesound from its pages (read each description: a
  remix, someone else's recording or a vintage transfer can carry CC0); `sound-calls.py FILE [GAP]` maps a
  recording's calls (where to cut, how far over the floor); `sound-ambience.py FILE` shows an ambience's level over
  time and its events (where to loop, what intrudes); `sound-match.py SOUND CANDIDATE... [--speeds] [--contour]` asks
  whether a sound was cut from a candidate (strict r on every sample: a cut scores 0.9-1.0, unrelated 0.1-0.4; tonal
  calls need `--contour`). `SOUND_REWORK.md` is the record of the 2026-11 sound rework: every sound's source, what was
  searched and ruled out, and why each change was made.

## Cleaning a source
- Cleaning a source before it is cut (needs numpy and ffmpeg): `python scripts/sound-clean.py IN OUT [--highpass HZ]
  [--lowpass HZ] [--denoise FLOOR_DB [--noise-pct P] [--over X]] [--dereverb T60 FLOOR_DB] [--tempo X]`, to a float
  WAV outside the repository; the recipe's `prepare` gives the command. Filter rumble and hiss away first: spectral
  denoising also takes down quiet calls it mistakes for noise (a pack's chorus lost as much as its background). Noise
  that swells (surf) needs a higher profile percentile, `--noise-pct 70 --over 2`, where calls are a small part of
  the recording (the owls, `--denoise -15`: 10 dB more off the surf, the hoots whole; a lower floor left the rest of it warbling). `--match REF START` gives a
  longer or cleaner cut the tone of the old file cut from the same recording (REF, found at START by `sound-match.py`).
  `sound-cut.py` also takes `"bass": [dB, Hz]` (a low shelf), `"channel": "stereo"` (an ambience kept stereo) and
  `"gate"` (background left between calls after a gentle denoise, turned down at most `range` dB: the barred owl);
  level a loop whose rumble or hiss changed by loudness (`ebur128`), not by RMS.

## Cutting clips
- Cutting a sound's clips from a source recording (needs ffmpeg with libvorbis): `python scripts/sound-cut.py
  scripts/sound-recipes/<name>.json --source <file> [--install]`. The recipe names the source (link, author, license)
  and each clip's start and end; clips are cut in float, made mono, faded, brought to the recipe's level (the loudest
  50 ms window, as the survey measures it) under a -1 dBTP ceiling, and encoded once, into `build/sound-rework/<name>/`
  with a report against the files they replace; `--install` copies them over. Sources stay outside the repository.
  A click far over a clip's level only reaches the level by limiting (it says so, and dulls the snap): pick calmer
  stretches instead. A biome's looping ambience is a clip with `"loop": <seconds>` (the recording after its end
  crossfaded into its start, so it repeats without a seam) and `"target_rms"` in the settings (the whole clip's level:
  its loudest moment is only a bird close by). A call bright in the ear's most sensitive range takes `"treble": [dB, Hz]`, a high shelf (the eagle: -10 dB above 2 kHz). Longer loops are welcome (less repetition); keep them small with
  `"rate"` and `"quality"` (24000 and 2 kept a 130 s cricket loop at 555 kB). The report gives each file's size.

## Made sounds
- A droning ambience made from noise, the mod's own with nothing to credit (needs numpy and ffmpeg): `python
  scripts/drone-synth.py OUT.ogg [--center HZ] [--width OCT] [--resonance DB] [--rumble DB] [--drift DB] [--pulse HZ
  DB] [--lufs L]`: a band of noise with a hum on its center, drifting in color, made over the whole loop so it repeats
  without a seam. Give the command in the notes beside what it made; the same arguments and seed give the same file.
- A short click, the mod's own (needs numpy and ffmpeg): `python scripts/click-synth.py OUT.ogg [--slide MS] [--tock
  HZ] [--ring MS] [--latch MS] [--level DB] [--seed N]`: a snap and a ringing tone, an optional second catch and slide.
  A crisp double click: `--slide 0 --tock 1700 --ring 8 --latch 45` (tried for the hotbar's utility equip, which
  became a softened recorded click instead).

## Credits
- After changing `CREDITS.md`, `python scripts/credits-sync.py [--write]` brings `sounds.json`'s `ds_credits` (shown in
  the sound settings and the now-playing toast) in line with it; `CREDITS.md` is the one to trust.
