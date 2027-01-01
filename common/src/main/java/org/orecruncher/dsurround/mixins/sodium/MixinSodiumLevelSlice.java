// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.sodium;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import org.orecruncher.dsurround.effects.seasons.SeasonalTints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Sodium's chunk builders read the level through a slice of their own, which answers a block's biome color from its
 * cache rather than the level's: a tint source asking for one (any block Sodium leaves to the game's tinting, a mod's
 * grass) is noted as the level does (MixinClientLevel), so its seasonal change is the right kind. Applied only with
 * Sodium (see DSurroundMixinPlugin).
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice")
public class MixinSodiumLevelSlice {

    @Inject(method = "getBlockTint(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/ColorResolver;)I", at = @At("HEAD"), require = 0)
    private void dsurround$resolverAsked(BlockPos pos, ColorResolver resolver, CallbackInfoReturnable<Integer> cir) {
        SeasonalTints.resolverAsked(resolver);
    }
}
