// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import org.orecruncher.dsurround.effects.seasons.ThinnedLeaves;
import org.orecruncher.dsurround.profiling.SectionBuildSamples;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(SectionCompiler.class)
public class MixinSectionCompiler {

    // Vanilla's, and NeoForge's with its extra renderers, which has the body (the other only forwards to it)
    private static final String COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";
    private static final String COMPILE_NEOFORGE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";

    // Whether this compiler draws leaves as cutout (Fancy leaves), set as it is made: a change of the setting makes a
    // new compiler at once, while the look learns of it a tick later
    @Shadow
    @Final
    private boolean cutoutLeaves;

    /**
     * Notes each block as the section is built, for seasonal leaf thinning (see ThinnedLeaves)
     */
    @WrapOperation(method = {COMPILE, COMPILE_NEOFORGE}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState dsurround$meshing(RenderSectionRegion region, BlockPos pos, Operation<BlockState> original) {
        var state = original.call(region, pos);
        ThinnedLeaves.meshing(region, state, pos, this.cutoutLeaves);
        return state;
    }

    /**
     * NeoForge's additional section renderers draw after the block loop, before the return: other mods' geometry, which
     * took the last block's thinning (its stage cached) for its own cutout leaves. Not there on Fabric
     */
    @Inject(method = COMPILE_NEOFORGE, at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/client/ClientHooks;addAdditionalGeometry(Ljava/util/List;Ljava/util/function/Function;Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;Lnet/minecraft/client/renderer/block/ModelBlockRenderer;)V"), require = 0)
    private void dsurround$blocksMeshed(CallbackInfoReturnable<SectionCompiler.Results> cir) {
        ThinnedLeaves.meshed();
    }

    /**
     * Times the section's build while /dsprofile records (SectionBuildSamples); one that throws still ends its timing
     */
    @WrapMethod(method = COMPILE)
    private SectionCompiler.Results dsurround$timed(SectionPos pos, RenderSectionRegion region, VertexSorting sorting,
                                                    SectionBufferBuilderPack pack, Operation<SectionCompiler.Results> original) {
        SectionBuildSamples.buildStarted();
        try {
            return original.call(pos, region, sorting, pack);
        } finally {
            // A build that throws lets go of its region too: the builder thread kept it until its next build
            ThinnedLeaves.meshed();
            SectionBuildSamples.buildEnded();
        }
    }

    /**
     * NeoForge's overload, which the vanilla one forwards to and its own chunk building calls directly; a build counts
     * once either way. Not there on Fabric, hence not required: it feeds a recording, which then shows no builds, and
     * lets go of the thinning's block (else held by the builder thread until its next section)
     */
    @WrapMethod(method = COMPILE_NEOFORGE, require = 0)
    private SectionCompiler.Results dsurround$timedNeoForge(SectionPos pos, RenderSectionRegion region, VertexSorting sorting,
                                                            SectionBufferBuilderPack pack, List<?> renderers,
                                                            Operation<SectionCompiler.Results> original) {
        SectionBuildSamples.buildStarted();
        try {
            return original.call(pos, region, sorting, pack, renderers);
        } finally {
            ThinnedLeaves.meshed();
            SectionBuildSamples.buildEnded();
        }
    }
}
