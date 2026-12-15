// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.orecruncher.dsurround.effects.debris.DebrisKind;
import org.orecruncher.dsurround.effects.debris.DebrisMotion;
import org.orecruncher.dsurround.effects.debris.DebrisTumble;
import org.orecruncher.dsurround.runtime.weather.SceneWind;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.LongAdder;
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
 * the ripple queue, and it draws no random numbers.
 */
public class WindDebris extends SingleQuadParticle {

    // How far above water it floats, so it isn't hidden by the surface, and how quickly it settles to the surface
    private static final double LIFT = 0.02D;
    private static final double SETTLE = 0.3D;
    // How far above what it lies on it is drawn lying flat, so it isn't lost in the surface
    private static final float FLAT_LIFT = 0.01F;
    // How often it reads its light, in ticks
    private static final int LIGHT_TICKS = 4;
    // The most rings and falling leaves waiting for the client thread: past it, more are dropped
    private static final int MAX_RIPPLES = 64;
    private static final int MAX_HANDOFFS = 256;
    private static final Queue<double[]> RIPPLES = new ConcurrentLinkedQueue<>();
    private static final Queue<Handoff> HANDOFFS = new ConcurrentLinkedQueue<>();
    // The pieces' ticks' time since the handler last took it, for the overlay's Wind Debris row: any thread
    private static final LongAdder TICK_NANOS = new LongAdder();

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
    private final DebrisLook look;
    private final Layer layer;
    private final float exposure;
    private final float size;
    private final int lightPhase;
    private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
    private final Quaternionf rotation = new Quaternionf();
    private final float[] turn = new float[4];
    private final double[] moved = new double[3];
    // Its turn before it is turned to the camera, and the spin and flatness it was worked out for: kept while it lies
    // still, which most of them do
    private final float[] baseTurn = new float[4];
    private float turnSpin = Float.NaN;
    private float turnFlatness = Float.NaN;
    // Where it last left the ground: how high it is held up is from there
    private double groundY;
    private int light;
    // Set from the client thread when there are too many: it starts its fade on its next tick
    private volatile boolean fadeRequested;

    /**
     * @param look     how it looks
     * @param state    where it starts: lifted into the air, or on the ground or water
     * @param seed     for everything random about how it moves
     * @param size     half its width, as a quad's size
     * @param exposure how open to the wind it is, where it starts (Shelter.exposure: client thread only, so read
     *                 once)
     * @param groundY  the ground it was lifted from
     */
    public WindDebris(ClientLevel level, double x, double y, double z, DebrisLook look, DebrisKind kind, DebrisMotion.State state,
                      long seed, float size, float xd, float yd, float zd, float exposure, double groundY) {
        super(level, x, y, z, look.sprite());
        this.motion = new DebrisMotion(kind, state, seed, xd, yd, zd);
        this.look = look;
        this.layer = look.layer();
        this.exposure = exposure;
        this.groundY = groundY;
        this.size = size;
        this.quadSize = this.size;
        this.setSize(this.size, this.size * 0.5F);
        this.setColor(look.red(), look.green(), look.blue());
        this.hasPhysics = false;
        this.gravity = 0F;
        this.friction = 1F;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        // Its life is the motion's: it ends when its fade is over
        this.lifetime = Integer.MAX_VALUE;
        this.lightPhase = (int) Math.floorMod(seed, (long) LIGHT_TICKS);
        this.light = super.getLightCoords(0F);
    }

    @Override
    public @NotNull Layer getLayer() {
        return this.layer;
    }

    /**
     * Starts it fading, from the client thread: there are too many, or it was carried too far
     */
    public void requestFade() {
        this.fadeRequested = true;
    }

    public boolean isFadeRequested() {
        return this.fadeRequested;
    }

    /**
     * Whether it is lying still or floating: the first to go when there are too many
     */
    public boolean isSettled() {
        var state = this.motion.state();
        return state == DebrisMotion.State.RESTING || state == DebrisMotion.State.FLOATING;
    }

    public double x() {
        return this.x;
    }

    public double z() {
        return this.z;
    }

    /**
     * Hands each ring waiting to be made, where pieces came down on water, as x, the surface's height and z; client
     * thread
     */
    public static void drainRipples(Consumer<double[]> ripple) {
        double[] next;
        while ((next = RIPPLES.poll()) != null)
            ripple.accept(next);
    }

    /**
     * Hands a falling leaf over, from its tick, on any thread
     */
    public static void handOff(Handoff leaf) {
        if (HANDOFFS.size() < MAX_HANDOFFS)
            HANDOFFS.add(leaf);
    }

    /**
     * Hands each falling leaf waiting to be made into a piece; client thread
     */
    public static void drainHandoffs(Consumer<Handoff> leaf) {
        Handoff next;
        while ((next = HANDOFFS.poll()) != null)
            leaf.accept(next);
    }

    /**
     * The time the pieces' ticks took since last asked; client thread
     */
    public static long takeTickNanos() {
        return TICK_NANOS.sumThenReset();
    }

    /**
     * Adds a tick's time to the pieces' (a tumbleweed's: they show in the same row)
     */
    static void addTickNanos(long nanos) {
        TICK_NANOS.add(nanos);
    }

    @Override
    public void tick() {
        long start = System.nanoTime();
        this.step();
        TICK_NANOS.add(System.nanoTime() - start);
    }

    private void step() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        this.age++;
        if (this.fadeRequested)
            this.motion.fadeNow();
        if (this.motion.isDone() || this.y < this.level.getMinY() - 8) {
            this.remove();
            return;
        }
        if ((this.age + this.lightPhase) % LIGHT_TICKS == 0)
            this.light = super.getLightCoords(0F);

        float windX = SceneWind.x(this.x, this.z);
        float windZ = SceneWind.z(this.x, this.z);
        float strength = SceneWind.strength(this.x, this.z);
        this.motion.step(windX, windZ, strength, this.exposure, (float) (this.y - this.groundY));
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
        double top = surface.heightAt(Mth.clamp(this.x - pos.getX(), 0D, 1D), Mth.clamp(this.z - pos.getZ(), 0D, 1D));
        if (this.y > top + LIFT)
            return;
        if (this.motion.onWater((float) surface.flowX(), (float) surface.flowZ()) && RIPPLES.size() < MAX_RIPPLES)
            RIPPLES.add(new double[]{this.x, top, this.z});
        this.setPos(this.x, top + LIFT, this.z);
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
        double top = surface.heightAt(Mth.clamp(x - pos.getX(), 0D, 1D), Mth.clamp(z - pos.getZ(), 0D, 1D));
        this.setPos(x, Mth.lerp(SETTLE, this.y, top + LIFT), z);
    }

    @Override
    public float getQuadSize(float partialTick) {
        return this.size * DebrisMotion.size(this.motion.fade(partialTick));
    }

    @Override
    public void extract(@NotNull QuadParticleRenderState state, @NotNull Camera camera, float partialTick) {
        this.alpha = DebrisMotion.alpha(this.motion.fade(partialTick));
        var camPos = camera.position();
        float size = this.getQuadSize(partialTick);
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

    @Override
    protected float getU0() {
        return this.look.u0();
    }

    @Override
    protected float getU1() {
        return this.look.u1();
    }

    @Override
    protected float getV0() {
        return this.look.v0();
    }

    @Override
    protected float getV1() {
        return this.look.v1();
    }

    @Override
    public int getLightCoords(float partialTick) {
        return this.light;
    }
}
