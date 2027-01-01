// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.effects.particles;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.orecruncher.dsurround.effects.debris.DebrisTumble;
import org.orecruncher.dsurround.effects.debris.TumbleweedMotion;
import org.orecruncher.dsurround.lib.Lifetime;
import org.orecruncher.dsurround.lib.collections.BoundedQueue;
import org.orecruncher.dsurround.runtime.weather.SceneWind;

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
 * in it touches shared state but that queue, and it draws no random numbers (see {@link DebrisParticle}).
 */
public class Tumbleweed extends DebrisParticle {

    private static final float HALF_SQRT2 = (float) Math.sqrt(0.5D);
    // The planes after the first: a quarter turn about up, and about east
    private static final float[][] PLANES = {
            {0F, HALF_SQRT2, 0F, HALF_SQRT2},
            {HALF_SQRT2, 0F, 0F, HALF_SQRT2}
    };
    // Its box, as a share of its width: a bramble is mostly gaps, so it settles into the ground a little
    private static final float BOX = 0.8F;
    // Those broken apart waiting for the client thread: past these many, more are dropped
    @Lifetime(value = Lifetime.Scope.BOUNDED, note = "at most 32; drained each tick by WindDebrisHandler, emptied as the world ends")
    private static final BoundedQueue<Breakup> BREAKUPS = new BoundedQueue<>(32);

    /**
     * Where one broke apart, for its twigs to be made on the client thread
     *
     * @param bush     the bush it was, for the twigs' look
     * @param exposure how open to the wind it was where it was made
     */
    public record Breakup(double x, double y, double z, BlockState bush, float xd, float zd, float exposure) {
    }

    private final TumbleweedMotion motion;
    private final BlockState bush;
    private final float[] turn = new float[4];
    private final float[] plane = new float[4];
    private final Quaternionf rotation = new Quaternionf();

    /**
     * @param look     the bush's whole texture
     * @param bush     the bush it was
     * @param seed     for everything random about how it moves
     * @param exposure how open to the wind it is where it starts (kept up by the handler after)
     */
    public Tumbleweed(ClientLevel level, double x, double y, double z, DebrisLook look, BlockState bush, long seed,
                      float xd, float yd, float zd, float exposure) {
        super(level, x, y, z, look, seed, exposure);
        this.motion = new TumbleweedMotion(seed, xd, yd, zd);
        this.bush = bush;
        float width = this.motion.radius() * 2F * BOX;
        this.setSize(width, width);
        this.quadSize = this.motion.radius();
    }

    /**
     * Hands each place one broke apart, to make its twigs; client thread
     */
    public static void drainBreakups(Consumer<Breakup> breakup) {
        BREAKUPS.drain(breakup);
    }

    @Override
    protected void step() {
        if (this.isFadeRequested())
            this.motion.fadeNow();
        if (this.motion.isDone() || this.y < this.level.getMinY() - 8) {
            this.remove();
            return;
        }
        this.motion.step(SceneWind.carriedX(this.x, this.z), SceneWind.carriedZ(this.x, this.z), SceneWind.strength(this.x, this.z), this.exposure());
        if (!this.motion.isBroken() && this.motion.state() != TumbleweedMotion.State.STOPPED)
            this.moveThrough();
        if (this.motion.isBroken()) {
            BREAKUPS.offer(new Breakup(this.x, this.y + this.bbHeight * 0.5D, this.z, this.bush, this.motion.xd(), this.motion.zd(), this.exposure()));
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
}
