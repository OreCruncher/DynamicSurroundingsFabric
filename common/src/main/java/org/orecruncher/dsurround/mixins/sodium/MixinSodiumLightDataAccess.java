// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.sodium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.orecruncher.dsurround.effects.seasons.SeasonalTints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Thinning leaves shade the blocks around them less under Sodium too, which works out ambient occlusion from light data
 * of its own rather than the game's lighter cache (MixinBlockModelLighterCache): the shade is lifted as Sodium reads
 * it for a position, before it is packed and cached for the section. Applied only with Sodium (see
 * DSurroundMixinPlugin); its classes are named, not compiled against.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.model.light.data.LightDataAccess")
public class MixinSodiumLightDataAccess {

    @WrapOperation(method = "compute(III)I", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getShadeBrightness(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"), require = 0)
    private float dsurround$leafShade(BlockState state, BlockGetter level, BlockPos pos, Operation<Float> original) {
        return SeasonalTints.shadeBrightness(state, pos, original.call(state, level, pos));
    }
}
