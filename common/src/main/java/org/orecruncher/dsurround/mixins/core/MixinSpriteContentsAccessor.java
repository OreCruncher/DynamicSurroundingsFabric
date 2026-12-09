// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * A sprite's pixels and mipmapping, for making thinned leaves from it (see ThinnedLeaves)
 */
@Mixin(SpriteContents.class)
public interface MixinSpriteContentsAccessor {

    @Accessor("originalImage")
    NativeImage dsurround$originalImage();

    @Accessor("mipmapStrategy")
    MipmapStrategy dsurround$mipmapStrategy();

    @Accessor("alphaCutoffBias")
    float dsurround$alphaCutoffBias();
}
