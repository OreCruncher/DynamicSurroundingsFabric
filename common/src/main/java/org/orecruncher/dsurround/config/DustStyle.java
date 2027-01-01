// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config;

import org.orecruncher.dsurround.lib.config.ITranslatedEnum;

/**
 * How a dust storm's dust is drawn: large faint puffs, a haze, or motes, fine grains in shades of the dust's color
 * filling the air and blowing with the wind, thicker as the storm grows, as the 1.12.2 line's dust sheets looked.
 */
public enum DustStyle implements ITranslatedEnum {
    PUFFS("dsurround.config.dustStyle.puffs"),
    MOTES("dsurround.config.dustStyle.motes");

    private final String translationKey;

    DustStyle(String translationKey) {
        this.translationKey = translationKey;
    }

    @Override
    public String translationKey() {
        return this.translationKey;
    }
}
