// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * An integer setting in a group of them that may not all be 0 (the seasons' lengths): the config screen marks them
 * and won't save while they are. Only the screen checks; whatever reads them must still cope with all of them at 0,
 * from a hand-edited file or a preset.
 */
@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
public @interface NotAllZero {
    /**
     * Names the group: the settings in one config group with the same name
     */
    String value();

    /**
     * The translation key of the message shown while all of them are 0
     */
    String message();
}
