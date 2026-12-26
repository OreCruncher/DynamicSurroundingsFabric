// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Shows a list of names as a toggle for each of the choices a provider gives, rather than as text to edit: a choice
 * switched on is in the list. Names in the list that aren't among the choices offered (a mod that isn't installed
 * now) are kept as they are.
 */
@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
public @interface ToggleList {
    /**
     * The choices, made with its no-argument constructor each time the config screen is built
     */
    Class<? extends IToggleChoices> value();
}
