// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config;

import org.orecruncher.dsurround.lib.config.ITranslatedEnum;

/**
 * How puffs of steam and waterfall mist look: soft mist that fades into the blocks it meets, or puffs of the game's
 * own smoke, for a more vanilla look. Both move the same way.
 */
public enum PuffStyle implements ITranslatedEnum {
    MIST("dsurround.config.puffStyle.mist"),
    VANILLA("dsurround.config.puffStyle.vanilla");

    private final String translationKey;

    PuffStyle(String translationKey) {
        this.translationKey = translationKey;
    }

    @Override
    public String translationKey() {
        return this.translationKey;
    }
}
