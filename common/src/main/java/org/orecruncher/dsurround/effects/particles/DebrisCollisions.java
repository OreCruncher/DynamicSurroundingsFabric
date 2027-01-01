// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.List;

/**
 * Moving wind debris and tumbleweeds through the world, stopped by blocks: the game's collisions, but only where there
 * may be something to run into. They do their own, as the game's {@code Particle.move} stops a particle for good the
 * first time its fall is stopped.
 */
final class DebrisCollisions {

    private DebrisCollisions() {
    }

    /**
     * How far a box can move of the way asked, into {@code out} as x, y, z
     *
     * @param probe a position to work with, the caller's own (ticks may run on several threads)
     */
    static void collide(Level level, AABB box, double dx, double dy, double dz, BlockPos.MutableBlockPos probe, double[] out) {
        // Most of the way is through air, where there is nothing to run into
        if (clearOfBlocks(level, box, dx, dy, dz, probe)) {
            out[0] = dx;
            out[1] = dy;
            out[2] = dz;
            return;
        }
        var moved = Entity.collideBoundingBox(CollisionContext.positionContext(box.minY), new Vec3(dx, dy, dz), box, level, List.of());
        out[0] = moved.x;
        out[1] = moved.y;
        out[2] = moved.z;
    }

    /**
     * Whether every block the box passes through on its way is air or a liquid (no shape for anything but an entity
     * standing on it), and none under them reaches up into it (a fence, a wall): nothing it could run into. The game's
     * own collisions also look one block out to the sides for a shape reaching past its block; few do, and debris
     * passing through one is no matter.
     */
    static boolean clearOfBlocks(Level level, AABB box, double dx, double dy, double dz, BlockPos.MutableBlockPos probe) {
        int x0 = Mth.floor(Math.min(box.minX, box.minX + dx) - 1.0E-7D);
        int x1 = Mth.floor(Math.max(box.maxX, box.maxX + dx) + 1.0E-7D);
        int y0 = Mth.floor(Math.min(box.minY, box.minY + dy) - 1.0E-7D);
        int y1 = Mth.floor(Math.max(box.maxY, box.maxY + dy) + 1.0E-7D);
        int z0 = Mth.floor(Math.min(box.minZ, box.minZ + dz) - 1.0E-7D);
        int z1 = Mth.floor(Math.max(box.maxZ, box.maxZ + dz) + 1.0E-7D);
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                var below = level.getBlockState(probe.set(x, y0 - 1, z));
                if (!below.isAir() && below.hasLargeCollisionShape())
                    return false;
                for (int y = y0; y <= y1; y++)
                    if (!passable(level.getBlockState(probe.set(x, y, z))))
                        return false;
            }
        return true;
    }

    private static boolean passable(BlockState state) {
        return state.isAir() || state.getBlock() instanceof LiquidBlock;
    }
}
