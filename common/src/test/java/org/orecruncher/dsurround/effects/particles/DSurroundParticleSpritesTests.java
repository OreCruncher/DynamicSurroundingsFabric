// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The particle atlas stitches whatever is in {@code textures/particle}, and a name without an image there draws the
 * missing texture rather than failing. So check the names against the images.
 */
public class DSurroundParticleSpritesTests {

    @Test
    void everySpriteHasATexture() {
        // The game's smoke as well, for the vanilla steam style: its frames could be renamed in a new version
        var sets = new java.util.ArrayList<>(DSurroundParticleSprites.ALL);
        sets.add(DSurroundParticleSprites.VANILLA_SMOKE);
        for (var set : sets) {
            assertFalse(set.ids().isEmpty());
            for (var id : set.ids()) {
                var path = "/assets/%s/textures/particle/%s.png".formatted(id.getNamespace(), id.getPath());
                assertNotNull(DSurroundParticleSpritesTests.class.getResource(path), path);
            }
        }
    }
}
