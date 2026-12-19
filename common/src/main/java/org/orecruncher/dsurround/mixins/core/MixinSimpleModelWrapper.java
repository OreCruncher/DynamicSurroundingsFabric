// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.orecruncher.dsurround.effects.seasons.ThinnedLeaves;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(SimpleModelWrapper.class)
public class MixinSimpleModelWrapper {

    /**
     * A leaf block's quads as its season draws them, thinned in winter, while a chunk is built: vanilla's mesher and
     * Fabric API's renderer both read them here
     */
    @ModifyReturnValue(method = "getQuads(Lnet/minecraft/core/Direction;)Ljava/util/List;", at = @At("RETURN"))
    private List<BakedQuad> dsurround$thinnedLeaves(List<BakedQuad> quads) {
        return ThinnedLeaves.quads(quads);
    }
}
