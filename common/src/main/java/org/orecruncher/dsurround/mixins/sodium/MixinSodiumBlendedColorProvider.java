// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.sodium;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.effects.seasons.SeasonalTints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sodium colors grass (grass blocks, ferns, short and tall grass, sugar cane, pink petals) and the leaves the game tints
 * by biome (oak, jungle, acacia, dark oak, mangrove, and vines) with providers of its own, from the biome's colors: the
 * block's tint source, which carries our seasonal colors (MixinBlockColors), is never asked. With the game's Biome
 * Blend on, each corner of a quad is a blend of four samples around it; off, the quad is one color. The season's change
 * is made to each corner's color once blended (four a quad, one when they are the same), not to each sample: a sample
 * at a time was 16 calls a quad, about 3,100 a forest section. The water provider, also one of these, is left alone.
 * Applied only with Sodium (see DSurroundMixinPlugin); its classes are named, not compiled against.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.model.quad.blender.BlendedColorProvider")
public class MixinSodiumBlendedColorProvider {

    private static final String GRASS = "net.caffeinemc.mods.sodium.client.model.color.DefaultColorProviders$GrassColorProvider";
    private static final String FOLIAGE = "net.caffeinemc.mods.sodium.client.model.color.DefaultColorProviders$FoliageColorProvider";
    // The providers' classes, once seen, so a quad compares classes rather than names
    @Nullable
    private static volatile Class<?> grassClass;
    @Nullable
    private static volatile Class<?> foliageClass;

    @Inject(method = "getColors", at = @At("RETURN"), require = 0)
    private void dsurround$seasonal(CallbackInfo ci, @Local(argsOnly = true, ordinal = 0) BlockPos pos,
                                    @Local(argsOnly = true) Object state, @Local(argsOnly = true) int[] output) {
        if (!(state instanceof BlockState blockState))
            return;
        var resolver = dsurround$resolver(this.getClass());
        if (resolver == null)
            return;
        int lastIn = output[0];
        int lastOut = SeasonalTints.withSeason(resolver, blockState, pos, lastIn);
        output[0] = lastOut;
        for (int i = 1; i < output.length; i++) {
            int in = output[i];
            if (in != lastIn) {
                lastIn = in;
                lastOut = SeasonalTints.withSeason(resolver, blockState, pos, in);
            }
            output[i] = lastOut;
        }
    }

    @Nullable
    private static ColorResolver dsurround$resolver(Class<?> provider) {
        if (provider == grassClass)
            return BiomeColors.GRASS_COLOR_RESOLVER;
        if (provider == foliageClass)
            return BiomeColors.FOLIAGE_COLOR_RESOLVER;
        var name = provider.getName();
        if (GRASS.equals(name)) {
            grassClass = provider;
            return BiomeColors.GRASS_COLOR_RESOLVER;
        }
        if (FOLIAGE.equals(name)) {
            foliageClass = provider;
            return BiomeColors.FOLIAGE_COLOR_RESOLVER;
        }
        return null;
    }
}
