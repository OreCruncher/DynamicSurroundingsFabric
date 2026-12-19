// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.config;

import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * The choices a {@link ToggleList} shows a toggle for.
 */
public interface IToggleChoices {

    /**
     * One choice: in the list as {@code id} while its toggle is on
     *
     * @param restart whether a change takes effect only after Minecraft restarts
     */
    record Choice(String id, Component name, Component description, boolean restart) {
    }

    /**
     * The choices to offer now, in the order shown; may be none
     */
    List<Choice> choices();

    /**
     * What to show in place of the toggles when there are no choices
     */
    Component noChoices();
}
