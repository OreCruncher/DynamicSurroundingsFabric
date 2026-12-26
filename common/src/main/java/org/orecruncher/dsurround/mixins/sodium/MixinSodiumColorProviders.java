// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.sodium;

import net.minecraft.client.color.block.BlockTintSource;
import org.orecruncher.dsurround.effects.seasons.SeasonalTintSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Arrays;

/**
 * Sodium keeps its own copy of each block's tint sources, taken at the head of BlockColors.register, where ours are
 * wrapped too (MixinBlockColors): its copy was taken first, so every block Sodium colors through the game's sources
 * (birch and spruce leaves, mods' leaves and grass) kept the season's colors off. Its adapter of those sources gets
 * them wrapped here, whichever ran first (one already wrapped is left as it is). Applied only with Sodium (see
 * DSurroundMixinPlugin).
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.model.color.DefaultColorProviders")
public class MixinSodiumColorProviders {

    @ModifyVariable(method = "adapt([Lnet/minecraft/client/color/block/BlockTintSource;)Lnet/caffeinemc/mods/sodium/client/model/color/ColorProvider;",
            at = @At("HEAD"), argsOnly = true, require = 0)
    private static BlockTintSource[] dsurround$seasonal(BlockTintSource[] sources) {
        return SeasonalTintSource.wrap(Arrays.asList(sources)).toArray(BlockTintSource[]::new);
    }
}
