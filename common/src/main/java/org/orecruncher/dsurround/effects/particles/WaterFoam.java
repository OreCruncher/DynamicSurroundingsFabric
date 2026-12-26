// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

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
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.orecruncher.dsurround.lib.gui.ColorPalette;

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
        WaterSurface.orientation(this.slopeX, this.slopeZ, this.roll, this.orientation);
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
        WaterSurface.orientation(this.slopeX, this.slopeZ, this.roll, this.orientation);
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

        var surface = WaterSurface.at(this.level, pos, fluid);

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

        var rotation = WaterSurface.blend(this.oOrientation, this.orientation, partialTick, this.rotation);
        this.extractRotatedQuad(state, camera, rotation, partialTick);
    }

    @Override
    public int getLightCoords(float partialTick) {
        return this.light;
    }

}
