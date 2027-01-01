// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.heathaze;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for the values the heat haze's pass is given each frame. Plain Java: no GPU needed.
 */
public class HeatHazeFrameTests {

    private static final float EPSILON = 1.0e-4F;

    /**
     * A pool of lava, a source, at y 60 around (0, 0)
     */
    private static HeatField pool() {
        var field = new HeatField(8);
        IHeatSource source = (x, z, top, bottom, into) -> {
            if (Math.abs(x) > 2 || Math.abs(z) > 2)
                return false;
            into[0] = 60.875F;
            into[1] = 1F;
            into[2] = 60.875F;
            return true;
        };
        field.update(source, 0.5, 64.6, 0.5);
        return field;
    }

    private static HeatHazeFrame frame(HeatField field, double camX, double camY, double camZ, int baseY) {
        return HeatHazeFrame.of(field, camX, camY, camZ, baseY, new Matrix4f().perspective(1.2F, 1.5F, 0.05F, 1000F),
                new Matrix4f(), 1920, 1080, 12.5F, 0.0012F, 0.3F, true);
    }

    @Test
    void theGridAndTheHotAirAreRelativeToTheCamera() {
        var field = pool();
        int baseY = HeatGrid.baseY(field);
        var v = frame(field, 100.25, 70.5, -40.75, baseY).vec4s();
        assertEquals(field.originX() - 100.25F, v[HeatHazeFrame.GRID_CORNER], EPSILON);
        assertEquals(field.originZ() + 40.75F, v[HeatHazeFrame.GRID_CORNER + 1], EPSILON);
        assertEquals(field.size(), v[HeatHazeFrame.GRID_CORNER + 2], EPSILON);
        assertEquals(field.radius(), v[HeatHazeFrame.GRID_CORNER + 3], EPSILON);
        assertEquals(baseY - 70.5F, v[HeatHazeFrame.SLAB - 1], EPSILON);
        // From the surface (its own bottom) to the hot air's top over it
        assertEquals(60.875F - 70.5F, v[HeatHazeFrame.SLAB], EPSILON);
        assertEquals(60.875F + HeatGrid.LAYER - 70.5F, v[HeatHazeFrame.SLAB + 1], EPSILON);
        assertEquals(1F, v[HeatHazeFrame.HAS_SURFACES], EPSILON);
    }

    @Test
    void withoutSurfacesOnlyTheHazeEverywhereIsDrawn() {
        var v = frame(new HeatField(8), 0, 64, 0, 0).vec4s();
        assertEquals(0F, v[HeatHazeFrame.HAS_SURFACES], EPSILON);
        assertEquals(0.3F, v[HeatHazeFrame.HAS_SURFACES - 1], EPSILON);
        assertEquals(0.0012F, v[HeatHazeFrame.AMPLITUDE], EPSILON);
        // No grid to divide by nothing
        assertEquals(1F, v[HeatHazeFrame.GRID_CORNER + 2], EPSILON);
    }

    @Test
    void itFitsItsBlock() {
        assertEquals(HeatHazeFrame.VECTORS * 4, frame(pool(), 0, 64, 0, 50).vec4s().length);
    }
}
