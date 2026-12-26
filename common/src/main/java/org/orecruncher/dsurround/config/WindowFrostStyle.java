// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.config;

import org.orecruncher.dsurround.lib.config.ITranslatedEnum;

/**
 * How frost covers a window: all over, in from its edges until the whole pane is frosted, or along its frame, thick
 * where the glass meets it and deepest in the corners, the middle staying clear however cold it gets, with snow
 * banked on the sill.
 */
public enum WindowFrostStyle implements ITranslatedEnum {
    OVERALL("dsurround.config.windowFrostStyle.overall"),
    FRAME("dsurround.config.windowFrostStyle.frame");

    private final String translationKey;

    WindowFrostStyle(String translationKey) {
        this.translationKey = translationKey;
    }

    @Override
    public String translationKey() {
        return this.translationKey;
    }
}
