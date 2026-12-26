// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.config.compat;

import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.gui.entries.SubCategoryListEntry;
import me.shedaniel.clothconfig2.impl.builders.SubCategoryBuilder;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Cloth's sub-category, asking for a restart only when a setting in it that needs one was changed.
 * <p>
 * Cloth's screen asks each top-level entry whether it was edited and whether it needs a restart, and a sub-category
 * answers each for its settings apart: yes to both when one setting needs a restart and another was changed. So
 * changing any setting in a group holding one that needs a restart (Reverb Tail Length beside Reverb Rays, Occlusion
 * Processing) asked to restart Minecraft. Here a group needs a restart only if one of its settings that needs one was
 * changed; a group within it answers the same way.
 * <p>
 * And keeps its focus on a child focused again, as vanilla's containers do: Cloth's entries unfocus the child first,
 * which clears the focus down through it, so a slider in a group within a group took a click but never the drag (each
 * click ends with the outer group focusing the inner one again).
 */
final class ExactRestartSubCategory extends SubCategoryListEntry {

    private ExactRestartSubCategory(Component name, List<AbstractConfigListEntry> entries) {
        super(name, entries, false);
    }

    @Override
    public void setFocused(@Nullable GuiEventListener listener) {
        if (listener != null && listener == this.getFocused())
            return;
        super.setFocused(listener);
    }

    @Override
    public boolean isRequiresRestart() {
        return needsRestart(this.getValue());
    }

    /**
     * Whether any of the entries needs a restart for a change made to it
     */
    static boolean needsRestart(List<? extends AbstractConfigListEntry> entries) {
        for (var entry : entries)
            if (entry.isRequiresRestart() && entry.isEdited())
                return true;
        return false;
    }

    /**
     * Builds an {@link ExactRestartSubCategory} as Cloth's builder builds its own: the settings added, the tooltip,
     * collapsed.
     */
    static final class Builder extends SubCategoryBuilder {
        private Supplier<Optional<Component[]>> tooltip = Optional::empty;

        Builder(Component resetButtonKey, Component name) {
            super(resetButtonKey, name);
        }

        @Override
        public SubCategoryBuilder setTooltipSupplier(Supplier<Optional<Component[]>> tooltipSupplier) {
            this.tooltip = tooltipSupplier;
            return this;
        }

        @Override
        public SubCategoryListEntry build() {
            var entry = new ExactRestartSubCategory(this.getFieldNameKey(), new ArrayList<>(this));
            entry.setTooltipSupplier(this.tooltip);
            return this.finishBuilding(entry);
        }
    }
}
