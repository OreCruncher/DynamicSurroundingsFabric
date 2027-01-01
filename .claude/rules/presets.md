---
paths:
  - "**/dsconfigs/presets.json"
  - "**/lib/config/ConfigPreset.java"
  - "**/config/PresetLoader.java"
  - "**/lib/config/compat/Preset*.java"
  - "**/commands/ConfigCommand.java"
---

# Config presets

(Split from AGENTS.md; loaded when Claude reads a matching file.)

## Presets
- Presets (`dsconfigs/presets.json`, `lib/config/ConfigPreset`, loaded on reload by `config/PresetLoader` into
  `ConfigurationData.setPresets`; a row of buttons from `compat/PresetButtonsEntry` per `group`, 5 a row: features (the
  default) and performance (Low/Medium/High, values measured with the bench); `/dsconfig preset [name]`): one-shot
  partial sets of property values; they add up, and nothing remembers which was applied. Cloth's entries keep their own
  copies of values, so applying one saves and rebuilds the screen. Its confirmation (`compat/PresetConfirmScreen`) lists
  what would change (`ConfigPreset.changes`), by group, scrolling. Modpacks add presets in any namespace's
  `dsconfigs/presets.json` (resource pack or `config/dsurround/configs/<ns>/`): ours are read first, a same id replaces,
  `"hidden": true` removes, inline `name`/`description` beat the lang keys. Bad values, Scary Content and
  restart-needing settings are dropped and logged at load. Feature presets never touch the HUD (but for the target portrait, in RPG), quality or ranges;
  performance presets also set waterfall mist/froth/rings, dynamic clouds and flame/firefly lights, features too, so a feature
  preset after Low turns them back on (accepted) (`PresetLoaderTests`; `DsConfigFuzzTests` skips the file, which has no
  codec).
