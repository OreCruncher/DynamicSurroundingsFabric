// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.orecruncher.dsurround.lib.gui.ColorPalette;

import java.lang.ref.WeakReference;
import java.util.function.Consumer;

/**
 * A patch of foam on the surface of moving water, where flowing water drops a step. It lies flat on the water, rides
 * the surface as the water's height changes, and is carried along by the current, turning slowly as it goes; it fades
 * in quickly and out more slowly. If it drifts off the water it fades out at once.
 * <p>
 * Drawn as an ordinary translucent particle, not soft (see {@link SoftParticles}): it rests just above the water, and
 * the soft shader would fade anything that close to the surface behind it to nothing.
 * <p>
 * Uses the water_foam sprites (textures/particle/water_foam_0 to 5): clusters of small bubbles, one picked at random.
 */
public class WaterFoam extends SingleQuadParticle {

    // How far above the water's surface it rests, so it isn't hidden by it
    private static final double LIFT = 0.02D;
    // The speed the current carries it at, in blocks per tick (about 2.4 blocks a second), and how quickly it turns
    // to follow the current
    private static final double CURRENT_SPEED = 0.12D;
    private static final double STEER = 0.25D;
    // How far it can drop to follow the water down, in blocks: off a step onto the water below
    private static final int MAX_DROP = 2;
    // How quickly it settles to the surface's height as the height changes
    private static final double SETTLE = 0.3D;
    // How fast it falls once it is off the water over a drop, in blocks per tick per tick (a particle's)
    private static final double OFF_EDGE_GRAVITY = 0.04D;
    // Fractions of its life spent fading in at the start and out at the end
    private static final float FADE_IN = 0.1F;
    private static final float FADE_OUT = 0.4F;
    // How much it grows as it spreads: 0.4 makes it 1.4 times its starting size by the end
    private static final float GROWTH = 0.4F;
    // How far toward white the biome's water color is shifted: foam is nearly white
    private static final float WHITENESS = 0.85F;

    // Tilting with the water's surface: how quickly it eases to a new slope, and the steepest it follows, as the
    // tangent of the angle (60 degrees), so it never stands on edge
    private static final float TILT_EASE = 0.3F;
    private static final double MAX_SLOPE = Math.tan(Math.toRadians(60D));

    private final float startSize;
    private final float peakAlpha;
    private final float rollSpeed;

    // The slope of the water's surface it is lying on, as the rise per block east (x) and south (z)
    private float slopeX;
    private float slopeZ;
    // The block of water under it, found each tick
    private final BlockPos.MutableBlockPos waterPos = new BlockPos.MutableBlockPos();
    // Its light, read every LIGHT_TICKS rather than every frame: it drifts slowly
    private int light;
    private final int lightPhase;
    // How it lies (its slope and spin): worked out once a tick, now and as it was last tick, and blended between while
    // drawing. Working it out every frame (a square root and two turns' worth of sines and cosines) was 6% of the
    // render thread by a large waterfall; between ticks it turns by a degree or two, which a blend follows closely
    private final Quaternionf orientation = new Quaternionf();
    private final Quaternionf oOrientation = new Quaternionf();
    // Kept to be set again each frame, rather than made anew
    private final Quaternionf rotation = new Quaternionf();

    /**
     * What foam needs to know of a block of water: the current, and the surface as it is drawn, as of the tick they
     * were worked out. The game draws the top of water as a quad between four corner heights, each worked out from the
     * blocks around that corner (see {@link #corner}), so the surface slopes down a cascade continuously, across the
     * steps; foam lies on that quad, at its height and tilt where the foam is. Foam used to take the block's own height
     * at its middle and a slope from the blocks either side, which on a cascade (stone beside every step) came out
     * nearly level while the drawn water ran steeply down (seen on 1.12.2, where this came from).
     * <p>
     * The corners' heights are in the world: at the block's (x, z), (x + 1, z), (x, z + 1) and (x + 1, z + 1).
     */
    record Surface(double flowX, double flowZ, double c00, double c10, double c01, double c11, long tick) {

        /**
         * The surface's height at {@code u}, {@code v} across the block (0 to 1, east and south)
         */
        double heightAt(double u, double v) {
            return Mth.lerp(v, Mth.lerp(u, this.c00, this.c10), Mth.lerp(u, this.c01, this.c11));
        }

        /**
         * Its rise per block east, at {@code v} across the block south
         */
        double slopeXAt(double v) {
            return Mth.lerp(v, this.c10 - this.c00, this.c11 - this.c01);
        }

        /**
         * Its rise per block south, at {@code u} across the block east
         */
        double slopeZAt(double u) {
            return Mth.lerp(u, this.c01 - this.c00, this.c11 - this.c10);
        }
    }

    // Worked out for a block and shared: a waterfall keeps dozens of patches on the same few blocks, for as long as it
    // runs. Kept for SURFACE_TICKS before being worked out again, so water that starts or stops flowing is followed
    // within half a second; entries that old are swept out as often. Guarded by itself, along with surfacesLevel and
    // lastSweep: particles aren't only ticked on the client thread, as Particle Core ticks them on several at once, and
    // its threads met here (#213). The level is held weakly, so a world left isn't kept in memory.
    static final int SURFACE_TICKS = 10;
    private static final Long2ObjectOpenHashMap<Surface> SURFACES = new Long2ObjectOpenHashMap<>();
    private static WeakReference<Level> surfacesLevel = new WeakReference<>(null);
    private static long lastSweep = Long.MIN_VALUE;

    // How often a patch reads its light, in ticks: it drifts about a block in that time, and light seldom changes.
    // Patches take turns, by when each started, so they don't all read on the same tick.
    static final int LIGHT_TICKS = 8;

    /**
     * Adds foam patches around falling water landing at {@code pos} (a waterfall, or a step): each starts on the water
     * at the edge of a side of that block, a random side that has water, heading away from it at {@code minSpeed} to
     * {@code maxSpeed} blocks a tick. The current then takes over, or on still water it coasts out across it. Sides
     * without water are skipped, so fewer than {@code count} may be added.
     */
    public static void spawnAround(ClientLevel level, BlockPos pos, int count, double minSpeed, double maxSpeed,
                                   RandomSource random, Consumer<Particle> particles) {
        var neighbor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < count; i++) {
            var side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            neighbor.setWithOffset(pos, side);
            var fluid = level.getFluidState(neighbor);
            // Not under more water, which has no surface to lie on
            if (fluid.isEmpty() || !level.getFluidState(neighbor.above()).isEmpty())
                continue;

            double across = random.nextDouble() * 0.8D - 0.4D;
            double x = pos.getX() + 0.5D + side.getStepX() * 0.55D + side.getStepZ() * across;
            double z = pos.getZ() + 0.5D + side.getStepZ() * 0.55D + side.getStepX() * across;
            double y = neighbor.getY() + fluid.getHeight(level, neighbor) + LIFT;
            double speed = minSpeed + random.nextDouble() * (maxSpeed - minSpeed);

            var foam = create(level, x, y, z, side.getStepX() * speed, side.getStepZ() * speed);
            particles.accept(foam);
        }
    }

    /**
     * A foam patch on the water at {@code x}, {@code z}. It starts on the surface of the water there.
     *
     * @param xd starting velocity across the water, in blocks per tick; the current then takes over
     */
    public static Particle create(ClientLevel level, double x, double y, double z, double xd, double zd) {
        return create(level, x, y, z, xd, zd, 1F);
    }

    /**
     * A foam patch on the water, this many times the usual size
     *
     * @param xd starting velocity across the water, in blocks per tick; the current then takes over
     */
    public static Particle create(ClientLevel level, double x, double y, double z, double xd, double zd, float scale) {
        return new WaterFoam(level, x, y, z, xd, zd, scale, DSurroundParticleSprites.WATER_FOAM);
    }

    protected WaterFoam(ClientLevel level, double x, double y, double z, double xd, double zd, float scale, SpriteSet sprites) {
        // The constructor without velocity: the one with it adds a random velocity of its own
        super(level, x, y, z, sprites.get(level.getRandom()));
        this.xd = xd;
        this.yd = 0D;
        this.zd = zd;

        var random = level.getRandom();
        this.lifetime = 20 + random.nextInt(30);
        // Half its width, as quadSize is: 0.16 to 0.36 blocks across
        this.startSize = (0.08F + random.nextFloat() * 0.1F) * scale;
        this.quadSize = this.startSize;
        this.peakAlpha = 0.55F + random.nextFloat() * 0.3F;
        this.alpha = 0F;

        // Moved by the current (see tick), not by physics
        this.hasPhysics = false;
        this.gravity = 0F;
        this.friction = 0.96F;
        this.roll = this.oRoll = random.nextFloat() * Mth.TWO_PI;
        this.rollSpeed = (random.nextFloat() - 0.5F) * 0.06F;
        orientation(this.slopeX, this.slopeZ, this.roll, this.orientation);
        this.oOrientation.set(this.orientation);

        this.light = super.getLightCoords(0F);
        this.lightPhase = random.nextInt(LIGHT_TICKS);

        var biomeColor = level.getBiome(BlockPos.containing(x, y, z)).value().getWaterColor();
        var colorRgb = ARGB.srgbLerp(WHITENESS, biomeColor, ColorPalette.MC_WHITE.getValue());
        this.rCol = ColorPalette.getRed(colorRgb) / 255F;
        this.gCol = ColorPalette.getGreen(colorRgb) / 255F;
        this.bCol = ColorPalette.getBlue(colorRgb) / 255F;
    }

    @Override
    public @NotNull SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    @Override
    public void tick() {
        this.oOrientation.set(this.orientation);
        this.tickOnWater();
        orientation(this.slopeX, this.slopeZ, this.roll, this.orientation);
    }

    private void tickOnWater() {
        // Ages it (removing it at the end of its life) and moves it
        super.tick();
        this.oRoll = this.roll;
        this.roll += this.rollSpeed;
        if (this.removed)
            return;
        if ((this.age + this.lightPhase) % LIGHT_TICKS == 0)
            this.light = super.getLightCoords(0F);

        // The water it is floating on: just under it, as it rests a little above the surface
        var pos = this.waterPos.set(this.x, this.y - LIFT - 0.05D, this.z);
        var fluid = this.level.getFluidState(pos);

        // Carried over the edge of a step, the water drops away: there is only air under it. Look down through the
        // air for the water below, and settling to its surface (below) takes the foam down with it.
        for (int drop = 0; fluid.isEmpty() && drop < MAX_DROP && this.level.getBlockState(pos).isAir(); drop++) {
            pos.move(Direction.DOWN);
            fluid = this.level.getFluidState(pos);
        }

        // Under more water (carried into a pool's side where it is deeper, or the water rose over it), where there is
        // no surface: it goes as it would off the water, without falling
        if (!fluid.isEmpty() && !this.level.getFluidState(pos.above()).isEmpty()) {
            this.lifetime = Math.min(this.lifetime, this.age + 5);
            this.xd = 0D;
            this.zd = 0D;
            return;
        }

        if (fluid.isEmpty()) {
            // Drifted off the water, onto the bank or over a drop too deep to follow: fade out over the next few ticks
            this.lifetime = Math.min(this.lifetime, this.age + 5);
            // Not carried on meanwhile: at its speed it sailed half a block or more out from the edge, hanging in the
            // air beside the block as it faded. Over a drop it falls; at a bank it stops.
            if (this.level.getBlockState(pos).isAir()) {
                this.yd -= OFF_EDGE_GRAVITY;
            } else {
                this.xd = 0D;
                this.zd = 0D;
            }
            return;
        }

        var surface = surfaceAt(this.level, pos, fluid);

        // Turn toward the current, which carries it downstream (and pours it off the next step). Still water (a pool)
        // has no current: there it coasts on, slowing by drag alone, so foam thrown out from an impact spreads
        // across the pool rather than stopping where it started.
        if (surface.flowX() * surface.flowX() + surface.flowZ() * surface.flowZ() > 1.0E-6D) {
            this.xd += (surface.flowX() * CURRENT_SPEED - this.xd) * STEER;
            this.zd += (surface.flowZ() * CURRENT_SPEED - this.zd) * STEER;
        }

        // Settle to the surface as it is drawn, where it is in the block: flowing water gets shallower as it spreads,
        // and runs down a step
        double u = Mth.clamp(this.x - pos.getX(), 0D, 1D);
        double v = Mth.clamp(this.z - pos.getZ(), 0D, 1D);
        this.yd = 0D;
        this.setPos(this.x, Mth.lerp(SETTLE, this.y, surface.heightAt(u, v) + LIFT), this.z);

        // And tilt to lie along it, easing round rather than snapping, no steeper than MAX_SLOPE
        double slopeX = surface.slopeXAt(v);
        double slopeZ = surface.slopeZAt(u);
        double steepness = Math.sqrt(slopeX * slopeX + slopeZ * slopeZ);
        if (steepness > MAX_SLOPE) {
            slopeX *= MAX_SLOPE / steepness;
            slopeZ *= MAX_SLOPE / steepness;
        }
        this.slopeX += ((float) slopeX - this.slopeX) * TILT_EASE;
        this.slopeZ += ((float) slopeZ - this.slopeZ) * TILT_EASE;
    }

    /**
     * The current and the surface of the water at {@code pos}: worked out when foam first asks, then shared for
     * {@link #SURFACE_TICKS}
     */
    private static Surface surfaceAt(Level level, BlockPos pos, FluidState fluid) {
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
     * How far through its life it is, 0 to 1, between ticks.
     */
    private float lifeFraction(float partialTick) {
        return Mth.clamp((this.age + partialTick) / this.lifetime, 0F, 1F);
    }

    @Override
    public float getQuadSize(float partialTick) {
        return this.startSize * (1F + GROWTH * this.lifeFraction(partialTick));
    }

    @Override
    public void extract(@NotNull QuadParticleRenderState state, @NotNull Camera camera, float partialTick) {
        // Set each frame, so the fades are smooth rather than stepping once a tick
        float life = this.lifeFraction(partialTick);
        float fade = Math.min(life / FADE_IN, (1F - life) / FADE_OUT);
        this.alpha = this.peakAlpha * Mth.clamp(fade, 0F, 1F);

        var rotation = blend(this.oOrientation, this.orientation, partialTick, this.rotation);
        this.extractRotatedQuad(state, camera, rotation, partialTick);
    }

    @Override
    public int getLightCoords(float partialTick) {
        return this.light;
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
    static Quaternionf blend(Quaternionfc from, Quaternionfc to, float partialTick, Quaternionf into) {
        return into.set(from).nlerp(to, partialTick);
    }

    /**
     * As {@link #orientation(float, float, float)}, set in {@code into} and returned
     */
    static Quaternionf orientation(float slopeX, float slopeZ, float spin, Quaternionf into) {
        float scale = (float) (1D / Math.sqrt(slopeX * slopeX + 1F + slopeZ * slopeZ));
        return into.identity()
                .rotateTo(0F, 1F, 0F, -slopeX * scale, scale, -slopeZ * scale)
                .rotateY(spin)
                .rotateX(-Mth.HALF_PI);
    }
}
