// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.sodium;

import org.orecruncher.dsurround.effects.seasons.ThinnedLeaves;
import org.orecruncher.dsurround.profiling.SectionBuildSamples;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Times Sodium's section builds while /dsprofile records (SectionBuildSamples), as MixinSectionCompiler times the
 * game's: Sodium builds sections itself, and they went untimed. A build that throws isn't ended (no finally without
 * its types to wrap the method with): Sodium ends the game then. Applied only with Sodium (see DSurroundMixinPlugin).
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask")
public class MixinSodiumMeshingTask {

    // The method itself, not the bridge to it that returns the task's general output type
    private static final String EXECUTE = "execute(Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildContext;Lnet/caffeinemc/mods/sodium/client/util/task/CancellationToken;)Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;";

    @Inject(method = EXECUTE, at = @At("HEAD"), require = 0)
    private void dsurround$buildStarted(CallbackInfoReturnable<?> cir) {
        SectionBuildSamples.buildStarted();
    }

    @Inject(method = EXECUTE, at = @At("RETURN"), require = 0)
    private void dsurround$buildEnded(CallbackInfoReturnable<?> cir) {
        SectionBuildSamples.buildEnded();
    }

    /**
     * The loader's mesh appenders (other mods' geometry) draw after the block loop, before the block renderer is
     * released: they would take the last block's thinning for their own cutout leaves (see MixinSodiumBlockRenderer)
     */
    @Inject(method = EXECUTE, at = @At(value = "INVOKE", target = "Lnet/caffeinemc/mods/sodium/client/services/PlatformLevelRenderHooks;runChunkMeshAppenders(Ljava/util/List;Ljava/util/function/Function;Lnet/caffeinemc/mods/sodium/client/world/LevelSlice;Lnet/minecraft/core/BlockPos;)V"), require = 0)
    private void dsurround$blocksMeshed(CallbackInfoReturnable<?> cir) {
        ThinnedLeaves.meshed();
    }
}
