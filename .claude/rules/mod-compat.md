---
paths:
  - "**/lib/platform/**"
  - "**/lib/compat/**"
  - "**/lib/logging/FailSafes.java"
  - "**/lib/config/compat/**"
  - "**/mixinutils/**"
  - "**/commands/ConflictsCommand.java"
  - "scripts/bench/compat.json"
---

# Other mods: features that stand aside, shader packs, fail-safe reports

(Split from AGENTS.md; loaded when Claude reads a matching file.)

## Standing aside
- Mixin plugin (`mixinutils/DSurroundMixinPlugin`) skips mixins whose target belongs to a mod that isn't installed
  (currently Cloth Config).
- Features that turn themselves off for another mod are listed in `lib/platform/FeatureConflict` (checked with
  `isBlocked()`), not by skipping mixins: it logs them at startup and feeds the diagnostics overlay and `/dsconflicts`.
  A new one needs a `dsurround.conflict.<name>` entry in `en_us` (a test checks).
  The player can have one not stand aside (the other mod's own turned off; the feature's own setting then decides): its id (`beach_waves`) in
  `compatibilityOptions.useOursAnyway`, a `List<String>` property (the config's one list type, `StringListValue`)
  shown as a toggle for each conflict whose mod is installed (`@ToggleList(ConflictOverrideChoices.class)`), or
  `/dsconflicts override <id> true`; presets set the whole list. `isBlocked()` follows the list at once, so ask it each
  time rather than keeping its answer. A conflict read once at start is `Overriding.RESTART` (the list as it was at
  start); one where both at once break something (two sound processors, a crashing draw, two calendars) is `NEVER`.
  The setting's `@Comment` names every conflict that isn't `LIVE` (a test checks). `FeatureConflict.settings()` lists
  the config paths a conflict turns off; the config screen (`ClothAPIFactory`, which tracks each property's path)
  puts a red `[Off: <mod>]` after their names and a line in their tooltips (a test checks the paths are booleans).
  Both follow the Use Ours Anyway toggle as it is flipped, before saving: Cloth asks each entry's requirement as it
  draws the name every frame, and the marked entries' always-true requirement brings the name's mark up to date. Profiles leave the list out, as they
  do text: their conflicts show what it did.
  Effects a shader pack keeps off are listed in `lib/compat/ShaderPackFeature`, which `/dsconflicts` reports while one
  is in use (those switched on in the config); a new one needs a `dsurround.shader_pack.<name>` entry (a test checks).
  It also lists what the fail-safes did this session (`lib/logging/FailSafes`, from 1.12.2): what a `RenderFailSafe`
  turned off (taken out again by its `reset`), and every error a `LogThrottle` lets through (so `Guard`s, rule
  failures, handler and entity effect errors), in the log's words, the first 10 kept. A new fail-safe that turns a
  feature off records it with `FailSafes.turnedOff`; one logging through a `LogThrottle` is recorded already.
