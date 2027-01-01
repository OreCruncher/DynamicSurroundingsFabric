// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.orecruncher.dsurround.effects.debris.DebrisCap;
import org.orecruncher.dsurround.effects.debris.DebrisKind;
import org.orecruncher.dsurround.effects.debris.DebrisMotion;
import org.orecruncher.dsurround.effects.debris.DebrisTumble;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.collections.BoundedQueue;
import org.orecruncher.dsurround.runtime.weather.SceneWind;

import java.util.function.Consumer;

/**
 * A piece of debris the wind has picked up: a scrap of a plant, or a falling leaf come down. {@link DebrisMotion} says
 * how it moves, from the wind where it is; this hands it the wind, moves it through the world, and tells it what it
 * ran into: the ground, a wall, water.
 * <p>
 * It does its own collisions: the game's {@code Particle.move} stops a particle for good the first time its fall is
 * stopped, and a piece lands and then slides on. On water it rides the surface as {@link WaterFoam} does, with a ring
 * where it comes down (handed to the client thread, see {@link #drainRipples}); in lava it is gone.
 * <p>
 * It tumbles about an axis of its own as it goes, and lies flat when it settles ({@link DebrisTumble}).
 * <p>
 * Its tick may run off the client thread (Particle Core, Async Particles), so nothing in it touches shared state but
 * the ripple queue, and it draws no random numbers (see {@link DebrisParticle}).
 */
public class WindDebris extends DebrisParticle implements DebrisCap.Piece {

    // How far above water it floats, so it isn't hidden by the surface, and how quickly it settles to the surface
    private static final double LIFT = 0.02D;
    private static final double SETTLE = 0.3D;
    // How far above what it lies on it is drawn lying flat, so it isn't lost in the surface
    private static final float FLAT_LIFT = 0.01F;
    // The rings and falling leaves waiting for the client thread: past these many, more are dropped
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "at most 64; drained each tick by WindDebrisHandler, emptied as the world ends")
    private static final BoundedQueue<double[]> RIPPLES = new BoundedQueue<>(64);
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "at most 256; drained each tick by WindDebrisHandler, emptied as the world ends")
    private static final BoundedQueue<Handoff> HANDOFFS = new BoundedQueue<>(256);

    /**
     * A falling leaf of the game's handed over where it landed, to be made into a piece on the client thread
     *
     * @param size     its quad's size
     * @param state    lying on the ground, against a wall (falling), or floating
     * @param xd       how fast it was going, east
     * @param exposure how open to the wind it was where it was made
     */
    public record Handoff(double x, double y, double z, TextureAtlasSprite sprite, float red, float green, float blue,
                          float size, DebrisMotion.State state, float xd, float zd, float exposure) {
    }

    private final DebrisMotion motion;
    private final float size;
    private final Quaternionf rotation = new Quaternionf();
    private final float[] turn = new float[4];
    // Its turn before it is turned to the camera, and the spin and flatness it was worked out for: kept while it lies
    // still, which most of them do
    private final float[] baseTurn = new float[4];
    private float turnSpin = Float.NaN;
    private float turnFlatness = Float.NaN;
    // Its size as it is drawn this frame, shrinking as it fades
    private float drawnSize;
    // Where it last left the ground: how high it is held up is from there
    private double groundY;

    /**
     * @param look     how it looks
     * @param state    where it starts: lifted into the air, or on the ground or water
     * @param seed     for everything random about how it moves
     * @param size     half its width, as a quad's size
     * @param exposure how open to the wind it is where it starts (kept up by the handler after)
     * @param groundY  the ground it was lifted from
     */
    public WindDebris(ClientLevel level, double x, double y, double z, DebrisLook look, DebrisKind kind, DebrisMotion.State state,
                      long seed, float size, float xd, float yd, float zd, float exposure, double groundY) {
        super(level, x, y, z, look, seed, exposure);
        this.motion = new DebrisMotion(kind, state, seed, xd, yd, zd);
        this.groundY = groundY;
        this.size = size;
        this.quadSize = this.drawnSize = this.size;
        this.setSize(this.size, this.size * 0.5F);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
    }

    @Override
    public boolean isSettled() {
        var state = this.motion.state();
        return state == DebrisMotion.State.RESTING || state == DebrisMotion.State.FLOATING;
    }

    /**
     * Hands each ring waiting to be made, where pieces came down on water, as x, the surface's height and z; client
     * thread
     */
    public static void drainRipples(Consumer<double[]> ripple) {
        RIPPLES.drain(ripple);
    }

    /**
     * Hands a falling leaf over, from its tick, on any thread
     */
    public static void handOff(Handoff leaf) {
        HANDOFFS.offer(leaf);
    }

    /**
     * Hands each falling leaf waiting to be made into a piece; client thread
     */
    public static void drainHandoffs(Consumer<Handoff> leaf) {
        HANDOFFS.drain(leaf);
    }

    /**
     * The height something floating lies at, if it is at or under the surface of water at x, y, z with nothing over
     * the water: NaN if not. The debris and the falling leaves it takes over (MixinParticle) both ask here, so
     * one comes down on the water where the other would.
     */
    public static double floatsAt(Level level, BlockPos pos, double x, double y, double z) {
        var fluid = level.getFluidState(pos);
        if (fluid.isEmpty() || !fluid.is(FluidTags.WATER) || !level.getFluidState(pos.above()).isEmpty())
            return Double.NaN;
        double height = floatHeight(WaterSurface.at(level, pos, fluid), pos, x, z);
        return y <= height ? height : Double.NaN;
    }

    // Where it floats on the water of this block at x, z
    private static double floatHeight(WaterSurface.Surface surface, BlockPos pos, double x, double z) {
        return surface.heightAt(Mth.clamp(x - pos.getX(), 0D, 1D), Mth.clamp(z - pos.getZ(), 0D, 1D)) + LIFT;
    }

    @Override
    protected void step() {
        if (this.isFadeRequested())
            this.motion.fadeNow();
        if (this.motion.isDone() || this.y < this.level.getMinY() - 8) {
            this.remove();
            return;
        }
        float windX = SceneWind.carriedX(this.x, this.z);
        float windZ = SceneWind.carriedZ(this.x, this.z);
        float strength = SceneWind.strength(this.x, this.z);
        this.motion.step(windX, windZ, strength, this.exposure(), (float) (this.y - this.groundY));
        if (this.motion.state() == DebrisMotion.State.FLOATING)
            this.floatOn();
        else if (this.motion.state() != DebrisMotion.State.RESTING)
            this.moveThrough();
        this.xd = this.motion.xd();
        this.yd = this.motion.yd();
        this.zd = this.motion.zd();
    }

    /**
     * Moves it by its speed, stopped by what is in the way, and tells its motion what it ran into; then whether it has
     * come down on water, or into lava
     */
    private void moveThrough() {
        double dx = this.motion.xd(), dy = this.motion.yd(), dz = this.motion.zd();
        var box = this.getBoundingBox();
        DebrisCollisions.collide(this.level, box, dx, dy, dz, this.probe, this.moved);
        double mx = this.moved[0], my = this.moved[1], mz = this.moved[2];
        if (mx != 0D || my != 0D || mz != 0D) {
            this.setBoundingBox(box.move(mx, my, mz));
            this.setLocationFromBoundingbox();
        }
        boolean onGround = dy < 0D && my != dy;
        var before = this.motion.state();
        this.motion.moved(onGround, mx != dx, mz != dz);
        // Lifted again from where it lies: held up from there
        if (before != DebrisMotion.State.AIRBORNE && this.motion.state() == DebrisMotion.State.AIRBORNE)
            this.groundY = this.y;

        var pos = this.probe.set(this.x, this.y, this.z);
        var fluid = this.level.getFluidState(pos);
        if (fluid.isEmpty())
            return;
        if (fluid.is(FluidTags.LAVA)) {
            this.remove();
            return;
        }
        // Water with a surface to lie on, not more water over it: anything else, it sinks out of sight
        if (!fluid.is(FluidTags.WATER) || !this.level.getFluidState(pos.above()).isEmpty()) {
            this.motion.fadeNow();
            return;
        }
        var surface = WaterSurface.at(this.level, pos, fluid);
        double height = floatHeight(surface, pos, this.x, this.z);
        if (this.y > height)
            return;
        if (this.motion.onWater((float) surface.flowX(), (float) surface.flowZ()))
            RIPPLES.offer(new double[]{this.x, height - LIFT, this.z});
        this.setPos(this.x, height, this.z);
    }

    /**
     * Rides the water, carried by the wind and current and stopped by its banks; off the water, it falls or lies
     * where it was washed up
     */
    private void floatOn() {
        var pos = this.probe.set(this.x, this.y - LIFT - 0.05D, this.z);
        var fluid = this.level.getFluidState(pos);
        if (fluid.isEmpty() || !fluid.is(FluidTags.WATER)) {
            this.motion.offWater(this.level.getBlockState(pos).getCollisionShape(this.level, pos).isEmpty());
            this.groundY = this.y;
            return;
        }
        // The water rose over it
        if (!this.level.getFluidState(pos.above()).isEmpty())
            this.motion.fadeNow();
        var surface = WaterSurface.at(this.level, pos, fluid);
        this.motion.onWater((float) surface.flowX(), (float) surface.flowZ());

        double dx = this.motion.xd(), dz = this.motion.zd();
        DebrisCollisions.collide(this.level, this.getBoundingBox(), dx, 0D, dz, this.probe, this.moved);
        double mx = this.moved[0], mz = this.moved[2];
        this.motion.moved(false, mx != dx, mz != dz);
        double x = this.x + mx, z = this.z + mz;
        this.setPos(x, Mth.lerp(SETTLE, this.y, floatHeight(surface, pos, x, z)), z);
    }

    @Override
    public float getQuadSize(float partialTick) {
        return this.drawnSize;
    }

    @Override
    public void extract(@NotNull QuadParticleRenderState state, @NotNull Camera camera, float partialTick) {
        // Its fade worked out once: the quad's size is asked for again as it is drawn
        float fade = this.motion.fade(partialTick);
        this.alpha = DebrisMotion.alpha(fade);
        float size = this.drawnSize = this.size * DebrisMotion.size(fade);
        var camPos = camera.position();
        float flatness = this.motion.flatness(partialTick);
        float x = (float) (Mth.lerp(partialTick, this.xo, this.x) - camPos.x());
        // Tumbling, its middle is drawn a half width up, so it turns over what it is on rather than through it; lying
        // flat, just above it
        float y = (float) (Mth.lerp(partialTick, this.yo, this.y) - camPos.y()) + size * (1F - flatness) + FLAT_LIFT * flatness;
        float z = (float) (Mth.lerp(partialTick, this.zo, this.z) - camPos.z());
        // Tumbling about its axis, eased to lying flat as it settles; its front turned to the camera, as the back isn't
        // drawn. x, y, z are from the camera to it
        float spin = this.motion.spin(partialTick);
        if (spin != this.turnSpin || flatness != this.turnFlatness) {
            DebrisTumble.orientation(this.motion.axis(), spin, flatness, this.baseTurn);
            this.turnSpin = spin;
            this.turnFlatness = flatness;
        }
        System.arraycopy(this.baseTurn, 0, this.turn, 0, 4);
        DebrisTumble.turnOverToFace(this.turn, -x, -y, -z);
        this.rotation.set(this.turn[0], this.turn[1], this.turn[2], this.turn[3]);
        this.extractRotatedQuad(state, this.rotation, x, y, z, partialTick);
    }
}
