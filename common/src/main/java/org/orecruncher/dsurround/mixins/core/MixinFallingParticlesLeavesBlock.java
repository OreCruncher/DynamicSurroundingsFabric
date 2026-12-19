// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingParticlesLeavesBlock;
import org.orecruncher.dsurround.effects.seasons.LeafFall;
import org.orecruncher.dsurround.effects.seasons.SeasonalTints;
import org.orecruncher.dsurround.mixinutils.MixinHelpers;
import org.orecruncher.dsurround.runtime.weather.SceneWind;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FallingParticlesLeavesBlock.class)
public class MixinFallingParticlesLeavesBlock {

    /**
     * The chance a display tick drops a leaf: more as the trees thin in autumn, fewer from bare ones, and far more in
     * a strong wind (see {@link LeafFall})
     */
    @ModifyExpressionValue(method = "makeFallingLeavesParticles(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V", at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/block/FallingParticlesLeavesBlock;leafParticleChance:F"))
    private float dsurround$leafChance(float chance, @Local(argsOnly = true) BlockPos pos) {
        try {
            float factor = SeasonalTints.leafFall((Block) (Object) this, pos);
            if (MixinHelpers.particleTweaksConfig.windBlowsParticles)
                factor *= LeafFall.wind(SceneWind.strength(pos.getX() + 0.5D, pos.getZ() + 0.5D));
            return LeafFall.chance(chance, factor);
        } catch (Throwable t) {
            MixinHelpers.LEAF_FALL_GUARD.failed(t);
            return chance;
        }
    }
}
