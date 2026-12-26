// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.sodium;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.orecruncher.dsurround.effects.seasons.ThinnedLeaves;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Leaf thinning under Sodium, which builds sections itself: its block renderer notes each block as it is drawn, as
 * MixinSectionCompiler does for the game's compiler. The quads themselves are still swapped where the model hands them
 * out (MixinSimpleModelWrapper): Sodium reads a model part's quads through {@code BlockStateModelPart.getQuads}. A
 * section's level (Sodium's slice of it) is taken as the renderer is prepared for the section, and let go as it is
 * released. Applied only with Sodium (see DSurroundMixinPlugin); its classes are named, not compiled against.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer")
public class MixinSodiumBlockRenderer {

    // Whether this renderer draws leaves as cutout (Fancy leaves), set as Sodium makes it: Fast leaves are drawn solid
    @Shadow
    @Final
    private boolean cutoutLeaves;

    // The section's level, from prepare to release
    @Unique
    @Nullable
    private BlockAndTintGetter dsurround$level;

    @Inject(method = "prepare", at = @At("HEAD"), require = 0)
    private void dsurround$sectionStarted(@Coerce Object buffers, @Coerce BlockAndTintGetter level, @Coerce Object collector,
                                          CallbackInfo ci) {
        this.dsurround$level = level;
    }

    @Inject(method = "renderModel", at = @At("HEAD"), require = 0)
    private void dsurround$meshing(BlockStateModel model, BlockState state, BlockPos pos, BlockPos origin, CallbackInfo ci) {
        var level = this.dsurround$level;
        if (level != null)
            ThinnedLeaves.meshing(level, state, pos, this.cutoutLeaves);
    }

    @Inject(method = "release", at = @At("HEAD"), require = 0)
    private void dsurround$sectionEnded(CallbackInfo ci) {
        this.dsurround$level = null;
        ThinnedLeaves.meshed();
    }
}
