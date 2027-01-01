// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.platform;

import net.minecraft.network.chat.Component;
import org.orecruncher.dsurround.lib.config.IToggleChoices;

import java.util.ArrayList;
import java.util.List;

/**
 * The config screen's toggles for the list of overridden conflicts: one for each feature standing aside for a mod
 * installed now, but those that can't be overridden ({@link FeatureConflict.Overriding#NEVER}).
 */
public class ConflictOverrideChoices implements IToggleChoices {

    @Override
    public List<Choice> choices() {
        var choices = new ArrayList<Choice>();
        for (var conflict : FeatureConflict.values()) {
            if (conflict.overriding() == FeatureConflict.Overriding.NEVER)
                continue;
            conflict.blockingMod().ifPresent(mod -> choices.add(new Choice(
                    conflict.id(),
                    Component.translatable(conflict.translationKey()),
                    Component.translatable("dsurround.conflict.override.tooltip", mod.installedId().orElseThrow()),
                    conflict.overriding() == FeatureConflict.Overriding.RESTART)));
        }
        return choices;
    }

    @Override
    public Component noChoices() {
        return Component.translatable("dsurround.conflict.override.none");
    }
}
