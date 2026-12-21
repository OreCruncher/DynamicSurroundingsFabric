// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.orecruncher.dsurround.lib.Lifetime;

import java.lang.ref.WeakReference;

/**
 * The surface of water as the game draws it, for what floats on it ({@link WaterFoam}, wind-blown debris) to ride its
 * height, lie along its slope and drift with its current; worked out a block at a time and shared for a moment, as
 * many float on the same few blocks.
 */
public final class WaterSurface {

    private WaterSurface() {
    }

    /**
     * What something floating needs to know of a block of water: the current, and the surface as it is drawn, as of the tick they
     * were worked out. The game draws the top of water as a quad between four corner heights, each worked out from the
     * blocks around that corner (see {@link #corner}), so the surface slopes down a cascade continuously, across the
     * steps; foam lies on that quad, at its height and tilt where the foam is. Foam used to take the block's own height
     * at its middle and a slope from the blocks either side, which on a cascade (stone beside every step) came out
     * nearly level while the drawn water ran steeply down (seen on 1.12.2, where this came from).
     * <p>
     * The corners' heights are in the world: at the block's (x, z), (x + 1, z), (x, z + 1) and (x + 1, z + 1).
     */
    public record Surface(double flowX, double flowZ, double c00, double c10, double c01, double c11, long tick) {

        /**
         * The surface's height at {@code u}, {@code v} across the block (0 to 1, east and south)
         */
        public double heightAt(double u, double v) {
            return Mth.lerp(v, Mth.lerp(u, this.c00, this.c10), Mth.lerp(u, this.c01, this.c11));
        }

        /**
         * Its rise per block east, at {@code v} across the block south
         */
        public double slopeXAt(double v) {
            return Mth.lerp(v, this.c10 - this.c00, this.c11 - this.c01);
        }

        /**
         * Its rise per block south, at {@code u} across the block east
         */
        public double slopeZAt(double u) {
            return Mth.lerp(u, this.c01 - this.c00, this.c11 - this.c10);
        }
    }

    // Worked out for a block and shared: a waterfall keeps dozens of foam patches on the same few blocks, for as long as it
    // runs. Kept for SURFACE_TICKS before being worked out again, so water that starts or stops flowing is followed
    // within half a second; entries that old are swept out as often. Guarded by itself, along with surfacesLevel and
    // lastSweep: particles aren't only ticked on the client thread, as Particle Core ticks them on several at once, and
    // its threads met here (#213). The level is held weakly, so a world left isn't kept in memory.
    static final int SURFACE_TICKS = 10;
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "entries older than SURFACE_TICKS swept out as it is asked; cleared when asked in another level")
    private static final Long2ObjectOpenHashMap<Surface> SURFACES = new Long2ObjectOpenHashMap<>();
    private static WeakReference<Level> surfacesLevel = new WeakReference<>(null);
    private static long lastSweep = Long.MIN_VALUE;

    /**
     * The current and the surface of the water at {@code pos}: worked out when something floating first asks, then shared for
     * {@link #SURFACE_TICKS}
     */
    public static Surface at(Level level, BlockPos pos, FluidState fluid) {
        long tick = level.getGameTime();
        long key = pos.asLong();
        synchronized (SURFACES) {
            if (surfacesLevel.get() != level) {
                SURFACES.clear();
                surfacesLevel = new WeakReference<>(level);
                lastSweep = tick;
            } else if (isStale(lastSweep, tick)) {
                SURFACES.values().removeIf(s -> isStale(s.tick(), tick));
                lastSweep = tick;
            }
            var surface = SURFACES.get(key);
            if (surface != null && !isStale(surface.tick(), tick))
                return surface;
        }
        // Worked out outside the lock, as it reads the world: at worst two threads work out the same answer
        var surface = surface(level, pos, fluid, tick);
        synchronized (SURFACES) {
            SURFACES.put(key, surface);
        }
        return surface;
    }

    /**
     * Whether something worked out at tick {@code then} is too old to use at {@code now}: {@link #SURFACE_TICKS} or
     * more ago, or from a later tick (the clock went back, as on joining another world)
     */
    static boolean isStale(long then, long now) {
        return now - then >= SURFACE_TICKS || now < then;
    }

    private static Surface surface(Level level, BlockPos pos, FluidState fluid, long tick) {
        var flow = fluid.getFlow(level, pos);
        var type = fluid.getType();
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        var probe = new BlockPos.MutableBlockPos();

        // As the game's FluidRenderer.tesselate works out the corners: full all round under the same fluid, else
        // each corner from this block, the two beside it toward the corner and, where either has some, the one across
        float own = drawnHeight(level, type, probe.set(x, y, z));
        float nw, ne, sw, se;
        if (own >= 1F) {
            nw = ne = sw = se = 1F;
        } else {
            float north = drawnHeight(level, type, probe.set(x, y, z - 1));
            float south = drawnHeight(level, type, probe.set(x, y, z + 1));
            float east = drawnHeight(level, type, probe.set(x + 1, y, z));
            float west = drawnHeight(level, type, probe.set(x - 1, y, z));
            nw = corner(own, north, west, level, type, probe.set(x - 1, y, z - 1));
            ne = corner(own, north, east, level, type, probe.set(x + 1, y, z - 1));
            sw = corner(own, south, west, level, type, probe.set(x - 1, y, z + 1));
            se = corner(own, south, east, level, type, probe.set(x + 1, y, z + 1));
        }
        return new Surface(flow.x, flow.z, y + nw, y + ne, y + sw, y + se, tick);
    }

    /**
     * The height a block counts for in the corners of drawn fluid, as FluidRenderer.getHeight (private) has it: full
     * under the same fluid, its own height if it is the fluid, nothing if it is open, and -1 (left out) if it is solid
     */
    private static float drawnHeight(Level level, Fluid type, BlockPos pos) {
        var state = level.getBlockState(pos);
        var fluid = state.getFluidState();
        if (type.isSame(fluid.getType()))
            return type.isSame(level.getFluidState(pos.above()).getType()) ? 1F : fluid.getOwnHeight();
        return state.isSolid() ? -1F : 0F;
    }

    private static float corner(float own, float side1, float side2, Level level, Fluid type, BlockPos across) {
        // The block across only counts where either side has some fluid: not read otherwise, as the game doesn't
        float diagonal = side1 > 0F || side2 > 0F ? drawnHeight(level, type, across) : Float.NaN;
        return corner(own, side1, side2, diagonal);
    }

    /**
     * The height of a corner of drawn fluid, as FluidRenderer.calculateAverageHeight (private) works it out: full if
     * either side or the block across is; otherwise the average of the four, those 0.8 or more counting ten times and
     * solid ones (below 0) left out. The block across ({@code diagonal}) only counts where either side has some fluid.
     */
    static float corner(float own, float side1, float side2, float diagonal) {
        if (side1 >= 1F || side2 >= 1F)
            return 1F;
        boolean withDiagonal = side1 > 0F || side2 > 0F;
        if (withDiagonal && diagonal >= 1F)
            return 1F;
        float sum = weighted(own) + weighted(side1) + weighted(side2);
        float weight = weight(own) + weight(side1) + weight(side2);
        if (withDiagonal) {
            sum += weighted(diagonal);
            weight += weight(diagonal);
        }
        return sum / weight;
    }

    // A height's part in a corner's average, and its weight: ten times over at 0.8 or more, none if solid (below 0)
    private static float weight(float h) {
        return h >= 0.8F ? 10F : h >= 0F ? 1F : 0F;
    }

    private static float weighted(float h) {
        return h * weight(h);
    }

    /**
     * The rotation that lays the quad on a surface with the given slope (rise per block east and south), turned by
     * {@code spin} about the surface's normal. Read right to left: the quad faces +Z, so tip it back onto its face
     * (facing up), turn it about the vertical, then tilt it from facing straight up to facing out of the surface.
     */
    static Quaternionf orientation(float slopeX, float slopeZ, float spin) {
        return orientation(slopeX, slopeZ, spin, new Quaternionf());
    }

    /**
     * Between two orientations a tick apart, {@code partialTick} of the way, set in {@code into} and returned: a
     * normalized blend, which for the degree or two foam turns in a tick is as good as working the orientation out
     * from the blended slope and spin
     */
    public static Quaternionf blend(Quaternionfc from, Quaternionfc to, float partialTick, Quaternionf into) {
        return into.set(from).nlerp(to, partialTick);
    }

    /**
     * As {@link #orientation(float, float, float)}, set in {@code into} and returned
     */
    public static Quaternionf orientation(float slopeX, float slopeZ, float spin, Quaternionf into) {
        float scale = (float) (1D / Math.sqrt(slopeX * slopeX + 1F + slopeZ * slopeZ));
        return into.identity()
                .rotateTo(0F, 1F, 0F, -slopeX * scale, scale, -slopeZ * scale)
                .rotateY(spin)
                .rotateX(-Mth.HALF_PI);
    }
}
