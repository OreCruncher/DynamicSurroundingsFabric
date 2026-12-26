// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.mixins.core;

import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * How a falling leaf looks, for the debris it settles as (see MixinParticle)
 */
@Mixin(SingleQuadParticle.class)
public interface MixinSingleQuadParticleAccessor {

    @Accessor("sprite")
    TextureAtlasSprite dsurround$sprite();

    @Accessor("rCol")
    float dsurround$red();

    @Accessor("gCol")
    float dsurround$green();

    @Accessor("bCol")
    float dsurround$blue();

    @Accessor("quadSize")
    float dsurround$quadSize();
}
