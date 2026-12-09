// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import org.orecruncher.dsurround.effects.seasons.SeasonalTintSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

@Mixin(BlockColors.class)
public class MixinBlockColors {

    /**
     * Every block's tint sources are wrapped as they are registered (vanilla's, and the loaders' registrations for
     * mods, which come here), so simulated seasons can change their colors in the world. A wrapped source passes
     * everything on unchanged while seasonal colors are off.
     */
    @ModifyVariable(method = "register(Ljava/util/List;[Lnet/minecraft/world/level/block/Block;)V", at = @At("HEAD"), argsOnly = true)
    private List<BlockTintSource> dsurround$seasonalTints(List<BlockTintSource> layers) {
        return SeasonalTintSource.wrap(layers);
    }
}
