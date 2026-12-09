// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.orecruncher.dsurround.effects.seasons.ThinnedLeaves;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SectionCompiler.class)
public class MixinSectionCompiler {

    // Vanilla's, and NeoForge's with its extra renderers, which has the body (the other only forwards to it)
    private static final String COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";
    private static final String COMPILE_NEOFORGE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";

    /**
     * Notes each block as the section is built, for seasonal leaf thinning (see ThinnedLeaves)
     */
    @WrapOperation(method = {COMPILE, COMPILE_NEOFORGE}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState dsurround$meshing(RenderSectionRegion region, BlockPos pos, Operation<BlockState> original) {
        var state = original.call(region, pos);
        ThinnedLeaves.meshing(region, state, pos);
        return state;
    }

    @Inject(method = {COMPILE, COMPILE_NEOFORGE}, at = @At("RETURN"))
    private void dsurround$meshed(CallbackInfoReturnable<SectionCompiler.Results> cir) {
        ThinnedLeaves.meshed();
    }
}
