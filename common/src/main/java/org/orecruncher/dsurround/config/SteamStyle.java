// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config;

import org.orecruncher.dsurround.lib.config.ITranslatedEnum;

/**
 * How steam rising from heated water looks: soft mist that fades into the blocks it meets, or puffs of the game's own
 * smoke, for a more vanilla look. Both move the same way.
 */
public enum SteamStyle implements ITranslatedEnum {
    MIST("dsurround.config.steamStyle.mist"),
    VANILLA("dsurround.config.steamStyle.vanilla");

    private final String translationKey;

    SteamStyle(String translationKey) {
        this.translationKey = translationKey;
    }

    @Override
    public String translationKey() {
        return this.translationKey;
    }
}
