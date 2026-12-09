// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.resources.Identifier;
import org.orecruncher.dsurround.effects.seasons.ThinnedLeaves;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

@Mixin(SpriteLoader.class)
public class MixinSpriteLoader {

    @Shadow
    @Final
    private Identifier location;

    /**
     * The block atlas is stitched with thinned copies of each leaf texture, for seasonal leaf thinning
     */
    @ModifyVariable(method = "stitch", at = @At("HEAD"), argsOnly = true)
    private List<SpriteContents> dsurround$thinnedLeaves(List<SpriteContents> sprites) {
        return ThinnedLeaves.withThinned(this.location, sprites);
    }

    /**
     * Where the copies went
     */
    @ModifyReturnValue(method = "stitch", at = @At("RETURN"))
    private SpriteLoader.Preparations dsurround$stitched(SpriteLoader.Preparations preparations) {
        ThinnedLeaves.stitched(this.location, preparations);
        return preparations;
    }
}
