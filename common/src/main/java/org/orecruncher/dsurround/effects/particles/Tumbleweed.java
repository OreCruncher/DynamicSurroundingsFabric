// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.orecruncher.dsurround.effects.debris.DebrisTumble;
import org.orecruncher.dsurround.effects.debris.TumbleweedMotion;
import org.orecruncher.dsurround.runtime.weather.SceneWind;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

/**
 * A tumbleweed: a dead bush broken off by the wind, rolling and bouncing along with it. {@link TumbleweedMotion} says
 * how it moves; this hands it the wind, moves it through the world and tells it what it ran into, as
 * {@link WindDebris} does for a piece of debris.
 * <p>
 * Drawn as three crossed planes of the bush's texture, a ball turning as it rolls, each plane turned to show its
 * front to the camera (the back of a particle quad isn't drawn).
 * <p>
 * Broken apart (against a wall, on water, after a long roll), it hands its place to the client thread
 * ({@link #drainBreakups}), where its twigs are made, and is gone. Its tick may run off the client thread, so nothing
 * in it touches shared state but that queue, and it draws no random numbers.
 */
public class Tumbleweed extends SingleQuadParticle {

    private static final float HALF_SQRT2 = (float) Math.sqrt(0.5D);
    // The planes after the first: a quarter turn about up, and about east
    private static final float[][] PLANES = {
            {0F, HALF_SQRT2, 0F, HALF_SQRT2},
            {HALF_SQRT2, 0F, 0F, HALF_SQRT2}
    };
    // Its box, as a share of its width: a bramble is mostly gaps, so it settles into the ground a little
    private static final float BOX = 0.8F;
    private static final int LIGHT_TICKS = 4;
    private static final int MAX_BREAKUPS = 32;
    private static final Queue<Breakup> BREAKUPS = new ConcurrentLinkedQueue<>();

    /**
     * Where one broke apart, for its twigs to be made on the client thread
     *
     * @param bush     the bush it was, for the twigs' look
     * @param exposure how open to the wind it was where it was made
     */
    public record Breakup(double x, double y, double z, BlockState bush, float xd, float zd, float exposure) {
    }

    private final TumbleweedMotion motion;
    private final DebrisLook look;
    private final BlockState bush;
    private final float exposure;
    private final int lightPhase;
    private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
    private final double[] moved = new double[3];
    private final float[] turn = new float[4];
    private final float[] plane = new float[4];
    private final Quaternionf rotation = new Quaternionf();
    private int light;
    // Set from the client thread when it was carried too far: it starts its fade on its next tick
    private volatile boolean fadeRequested;

    /**
     * @param look     the bush's whole texture
     * @param bush     the bush it was
     * @param seed     for everything random about how it moves
     * @param exposure how open to the wind it is where it starts (Shelter.exposure: client thread only, so read once)
     */
    public Tumbleweed(ClientLevel level, double x, double y, double z, DebrisLook look, BlockState bush, long seed,
                      float xd, float yd, float zd, float exposure) {
        super(level, x, y, z, look.sprite());
        this.motion = new TumbleweedMotion(seed, xd, yd, zd);
        this.look = look;
        this.bush = bush;
        this.exposure = exposure;
        float width = this.motion.radius() * 2F * BOX;
        this.setSize(width, width);
        this.quadSize = this.motion.radius();
        this.setColor(look.red(), look.green(), look.blue());
        this.hasPhysics = false;
        this.gravity = 0F;
        this.friction = 1F;
        this.lifetime = Integer.MAX_VALUE;
        this.lightPhase = (int) Math.floorMod(seed, (long) LIGHT_TICKS);
        this.light = super.getLightCoords(0F);
    }

    @Override
    public @NotNull Layer getLayer() {
        return this.look.layer();
    }

    /**
     * Starts it fading, from the client thread: it was carried too far
     */
    public void requestFade() {
        this.fadeRequested = true;
    }

    public double x() {
        return this.x;
    }

    public double z() {
        return this.z;
    }

    /**
     * Hands each place one broke apart, to make its twigs; client thread
     */
    public static void drainBreakups(Consumer<Breakup> breakup) {
        Breakup next;
        while ((next = BREAKUPS.poll()) != null)
            breakup.accept(next);
    }

    @Override
    public void tick() {
        long start = System.nanoTime();
        this.step();
        WindDebris.addTickNanos(System.nanoTime() - start);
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

        this.motion.step(SceneWind.x(this.x, this.z), SceneWind.z(this.x, this.z), SceneWind.strength(this.x, this.z), this.exposure);
        if (!this.motion.isBroken() && this.motion.state() != TumbleweedMotion.State.STOPPED)
            this.moveThrough();
        if (this.motion.isBroken()) {
            if (BREAKUPS.size() < MAX_BREAKUPS)
                BREAKUPS.add(new Breakup(this.x, this.y + this.bbHeight * 0.5D, this.z, this.bush, this.motion.xd(), this.motion.zd(), this.exposure));
            this.remove();
            return;
        }
        this.xd = this.motion.xd();
        this.yd = this.motion.yd();
        this.zd = this.motion.zd();
    }

    private void moveThrough() {
        double dx = this.motion.xd(), dy = this.motion.yd(), dz = this.motion.zd();
        var box = this.getBoundingBox();
        DebrisCollisions.collide(this.level, box, dx, dy, dz, this.probe, this.moved);
        double mx = this.moved[0], my = this.moved[1], mz = this.moved[2];
        if (mx != 0D || my != 0D || mz != 0D) {
            this.setBoundingBox(box.move(mx, my, mz));
            this.setLocationFromBoundingbox();
        }
        this.motion.moved(dy < 0D && my != dy, mx != dx, mz != dz);

        var fluid = this.level.getFluidState(this.probe.set(this.x, this.y + this.bbHeight * 0.3D, this.z));
        if (fluid.isEmpty())
            return;
        if (fluid.is(FluidTags.WATER))
            this.motion.onWater();
        else
            this.remove();
    }

    @Override
    public float getQuadSize(float partialTick) {
        return this.motion.radius();
    }

    @Override
    public void extract(@NotNull QuadParticleRenderState state, @NotNull Camera camera, float partialTick) {
        this.alpha = this.motion.alpha(partialTick);
        var camPos = camera.position();
        float x = (float) (Mth.lerp(partialTick, this.xo, this.x) - camPos.x());
        float y = (float) (Mth.lerp(partialTick, this.yo, this.y) - camPos.y()) + this.bbHeight * 0.5F;
        float z = (float) (Mth.lerp(partialTick, this.zo, this.z) - camPos.z());
        this.motion.rotation(partialTick, this.turn);
        // Each plane turned over on its own, the ball's turn kept as it is
        System.arraycopy(this.turn, 0, this.plane, 0, 4);
        this.extractPlane(state, this.plane, x, y, z, partialTick);
        for (var turnTo : PLANES) {
            multiply(this.turn, turnTo, this.plane);
            this.extractPlane(state, this.plane, x, y, z, partialTick);
        }
    }

    // One plane, its front turned to the camera; x, y, z from the camera to it
    private void extractPlane(QuadParticleRenderState state, float[] q, float x, float y, float z, float partialTick) {
        DebrisTumble.turnOverToFace(q, -x, -y, -z);
        this.rotation.set(q[0], q[1], q[2], q[3]);
        this.extractRotatedQuad(state, this.rotation, x, y, z, partialTick);
    }

    // a times b, into out
    private static void multiply(float[] a, float[] b, float[] out) {
        float ax = a[0], ay = a[1], az = a[2], aw = a[3];
        float bx = b[0], by = b[1], bz = b[2], bw = b[3];
        out[0] = aw * bx + ax * bw + ay * bz - az * by;
        out[1] = aw * by - ax * bz + ay * bw + az * bx;
        out[2] = aw * bz + ax * by - ay * bx + az * bw;
        out[3] = aw * bw - ax * bx - ay * by - az * bz;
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
