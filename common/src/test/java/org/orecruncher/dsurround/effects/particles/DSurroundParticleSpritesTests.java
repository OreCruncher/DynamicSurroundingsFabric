// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The particle atlas stitches whatever is in {@code textures/particle}, and a name without an image there draws the
 * missing texture rather than failing. So check the names against the images.
 */
public class DSurroundParticleSpritesTests {

    static {
        // The mod's sprite ids go through Constants, which reads Blocks
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void everySpriteHasATexture() {
        // The game's geyser puffs as well, for the vanilla styles: their frames could be renamed in a new version
        var sets = new java.util.ArrayList<>(DSurroundParticleSprites.ALL);
        sets.add(DSurroundParticleSprites.VANILLA_STEAM);
        sets.add(DSurroundParticleSprites.VANILLA_MIST);
        for (var set : sets) {
            assertFalse(set.ids().isEmpty());
            for (var id : set.ids()) {
                var path = "/assets/%s/textures/particle/%s.png".formatted(id.getNamespace(), id.getPath());
                assertNotNull(DSurroundParticleSpritesTests.class.getResource(path), path);
            }
        }
    }
}
